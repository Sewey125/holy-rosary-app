package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PrayerMatcherTest {

    private val steps = RosarySequence.build(MysterySet.JOYFUL)
    private val firstDecadeAnnouncement = steps.indexOfFirst { it.decade == 0 }
    private val firstHailMary = firstDecadeAnnouncement + 2

    private val hailMary = Prayers.HAIL_MARY

    @Test
    fun oneHailMaryCountsOnce() {
        val m = PrayerMatcher(steps)
        assertEquals(1, m.process(hailMary, firstHailMary, isFinal = true))
    }

    @Test
    fun growingPartialResultsDoNotDoubleCount() {
        val m = PrayerMatcher(steps)
        var index = firstHailMary
        val words = PrayerMatcher.words(hailMary)
        // Feed the transcript one word at a time, as Vosk does.
        for (n in 1..words.size) {
            index += m.process(words.take(n).joinToString(" "), index, isFinal = false)
        }
        index += m.process(words.joinToString(" "), index, isFinal = true)
        assertEquals(firstHailMary + 1, index)
    }

    @Test
    fun severalHailMarysInOneBreathAllCount() {
        val m = PrayerMatcher(steps)
        val three = listOf(hailMary, hailMary, hailMary).joinToString(" ")
        assertEquals(3, m.process(three, firstHailMary, isFinal = true))
    }

    @Test
    fun tenHailMarysThenGloryBeAndFatimaFinishTheDecade() {
        val m = PrayerMatcher(steps)
        var index = firstHailMary
        repeat(10) { index += m.process(hailMary, index, isFinal = true) }
        assertEquals("Glory Be", steps[index].prayerName)
        index += m.process(Prayers.GLORY_BE, index, isFinal = true)
        index += m.process(Prayers.FATIMA_PRAYER, index, isFinal = true)
        assertEquals("Second Joyful Mystery", steps[index].prayerName)
    }

    @Test
    fun skippingTheMysteryAnnouncementStillCountsTheOurFather() {
        val m = PrayerMatcher(steps)
        val advanced = m.process(Prayers.OUR_FATHER, firstDecadeAnnouncement, isFinal = true)
        assertEquals(2, advanced)
        assertEquals("Hail Mary", steps[firstDecadeAnnouncement + advanced].prayerName)
    }

    @Test
    fun announcingTheMysteryCountsIt() {
        val m = PrayerMatcher(steps)
        val said = "the first joyful mystery the annunciation"
        assertEquals(1, m.process(said, firstDecadeAnnouncement, isFinal = true))
    }

    @Test
    fun wordsHeardBeforeTappingNextAreIgnored() {
        val m = PrayerMatcher(steps)
        m.process("holy mary mother of god pray for us sinners now and at the hour of our", firstHailMary, false)
        m.skipHeard()
        // Same utterance continues, but nothing new has been said after the tap.
        assertEquals(0, m.process("holy mary mother of god pray for us sinners now and at the hour of our", firstHailMary + 1, false))
    }

    @Test
    fun revisedTranscriptDoesNotRecountTheSameAmen() {
        val m = PrayerMatcher(steps)
        assertEquals(1, m.process("hour of our death", firstHailMary, false))
        // Vosk revises the partial and inserts a word before the trigger.
        assertEquals(0, m.process("the hour of our death", firstHailMary + 1, false))
    }

    @Test
    fun unrelatedTalkCountsNothing() {
        val m = PrayerMatcher(steps)
        assertEquals(0, m.process("hello can you hear me", firstHailMary, isFinal = true))
    }

    @Test
    fun amenCountsWhenDeathIsMisheard() {
        val m = PrayerMatcher(steps)
        assertEquals(1, m.process("pray for us sinners now and at the hour of our day amen", firstHailMary, true))
    }

    @Test
    fun amenInTheNextUtteranceIsNotCountedAgain() {
        val m = PrayerMatcher(steps)
        assertEquals(1, m.process("now and at the hour of our death", firstHailMary, true))
        // Vosk split the utterance right before "amen".
        assertEquals(0, m.process("amen", firstHailMary + 1, true))
        assertEquals(1, m.process("amen hail mary full of grace now and at the hour of our death", firstHailMary + 1, true))
    }

    @Test
    fun finalResultAfterPartialsDoesNotDoubleCount() {
        val m = PrayerMatcher(steps)
        var index = firstHailMary
        index += m.process("holy mary mother of god pray for us sinners now and at the hour of our death", index, false)
        index += m.process("holy mary mother of god pray for us sinners now and at the hour of our death amen", index, false)
        // The final result revises earlier words, shifting the positions.
        index += m.process("mary mother god pray for us sinners now and at the hour of our death amen", index, true)
        assertEquals(firstHailMary + 1, index)
    }

    @Test
    fun missedGloryBeEndingIsCaughtByTheFatimaPrayer() {
        val m = PrayerMatcher(steps)
        val gloryBe = steps.indexOfFirst { it.decade == 0 && it.prayerName == "Glory Be" }
        val said = "glory be to the father and ever shall be world with in heaven " + Prayers.FATIMA_PRAYER
        assertEquals(2, m.process(said, gloryBe, true))
    }
}
