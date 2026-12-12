package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RosarySequenceTest {

    private val steps = RosarySequence.build(MysterySet.JOYFUL)

    @Test
    fun fullRosaryHasEightyPrayers() {
        // 7 opening + 5 decades x 14 + 3 closing
        assertEquals(80, steps.size)
    }

    @Test
    fun fiftyThreeHailMarys() {
        assertEquals(53, steps.count { it.hailMaryNumber > 0 })
        assertEquals(3, steps.count { it.decade == RosarySequence.OPENING && it.hailMaryNumber > 0 })
        for (d in 0..4) {
            val hm = steps.filter { it.decade == d && it.hailMaryNumber > 0 }
            assertEquals((1..10).toList(), hm.map { it.hailMaryNumber })
        }
    }

    @Test
    fun alertFiresOnTenthHailMaryOfEachDecade() {
        val tens = steps.filter { it.completesDecade }
        assertEquals(listOf(0, 1, 2, 3, 4), tens.map { it.decade })
        assertTrue(tens.all { it.hailMaryNumber == 10 })
    }

    @Test
    fun everyStepCanBeHeard() {
        assertTrue(steps.all { it.triggers.isNotEmpty() })
    }

    @Test
    fun triggerWordsOnlyAppearAtTheEndOfEachPrayer() {
        // The trigger must not appear early in the prayer, or a prayer would count too soon.
        steps.filter { !it.isAnnouncement }.forEach { step ->
            val words = PrayerMatcher.words(step.text)
            val firstHit = words.indexOfFirst { it in step.triggers }
            assertTrue("${step.prayerName}: no trigger in text", firstHit >= 0)
            assertTrue(
                "${step.prayerName}: trigger '${words[firstHit]}' heard too early",
                firstHit >= words.size - 6,
            )
        }
    }

    @Test
    fun grammarIsMadeOfWholePrayerPhrases() {
        val phrases = RosarySequence.voicePhrases()
        listOf(
            "hail mary",
            "full of grace",
            "the lord is with thee",
            "now and at the hour of our death",
            "amen",
            "world without end",
            "but deliver us from evil",
            "the first joyful mystery",
            "the annunciation",
        ).forEach { assertTrue("missing phrase '$it'", it in phrases) }
        // No catch-all "[unk]" (it made Vosk drop unclear speech) and no "V."/"R." markers.
        assertTrue(phrases.none { it.contains("unk") || it.length == 1 })
        val grammar = RosarySequence.voiceGrammar()
        assertTrue(grammar.startsWith("[\"") && grammar.endsWith("\"]"))
    }

    @Test
    fun decadeOpensWithMysteryAnnouncement() {
        val firstOfDecade = (0..4).map { d -> steps.first { it.decade == d } }
        firstOfDecade.forEachIndexed { d, step ->
            assertEquals("${MysterySet.ordinal(d)} Joyful Mystery", step.prayerName)
            assertTrue(step.text.startsWith(MysterySet.JOYFUL.mysteries[d].title))
        }
    }

    @Test
    fun startsAndEndsWithSignOfTheCross() {
        assertEquals("Sign of the Cross", steps.first().prayerName)
        assertEquals("Sign of the Cross", steps.last().prayerName)
        assertEquals(RosarySequence.CLOSING, steps.last().decade)
    }

    @Test
    fun mysteriesFollowTheDayOfTheWeek() {
        assertEquals(MysterySet.GLORIOUS, MysterySet.forDay(Calendar.SUNDAY))
        assertEquals(MysterySet.JOYFUL, MysterySet.forDay(Calendar.MONDAY))
        assertEquals(MysterySet.SORROWFUL, MysterySet.forDay(Calendar.TUESDAY))
        assertEquals(MysterySet.GLORIOUS, MysterySet.forDay(Calendar.WEDNESDAY))
        assertEquals(MysterySet.LUMINOUS, MysterySet.forDay(Calendar.THURSDAY))
        assertEquals(MysterySet.SORROWFUL, MysterySet.forDay(Calendar.FRIDAY))
        assertEquals(MysterySet.JOYFUL, MysterySet.forDay(Calendar.SATURDAY))
    }

    @Test
    fun everySetHasFiveMysteries() {
        MysterySet.values().forEach { assertEquals(5, it.mysteries.size) }
    }
}
