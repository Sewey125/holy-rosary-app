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
    fun eachDecadeEndsOnceWithFatimaPrayer() {
        val enders = steps.filter { it.endsDecade }
        assertEquals(listOf(0, 1, 2, 3, 4), enders.map { it.decade })
        assertTrue(enders.all { it.text == Prayers.FATIMA_PRAYER })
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
