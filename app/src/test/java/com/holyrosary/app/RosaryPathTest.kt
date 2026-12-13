package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RosaryPathTest {

    @Test
    fun aWholeRosaryWalksEveryBeadInOrder() {
        val positions = RosarySequence.build(MysterySet.JOYFUL).map(RosaryPath::of)
        assertTrue("never goes backwards", positions.zipWithNext().all { (a, b) -> b >= a })
        assertEquals((0 until RosaryPath.SIZE).toSet(), positions.toSet())
        assertEquals(RosaryPath.CRUCIFIX_START, positions.first())
        assertEquals(RosaryPath.CRUCIFIX_END, positions.last())
    }

    @Test
    fun eachHailMaryHasItsOwnBead() {
        val steps = RosarySequence.build(MysterySet.SORROWFUL)
        val beads = steps.filter { it.kind == PrayerKind.HAIL_MARY }.map(RosaryPath::of)
        assertEquals(53, beads.toSet().size)
    }

    @Test
    fun eachMysteryIsAnnouncedOnALargeBead() {
        val steps = RosarySequence.build(MysterySet.GLORIOUS)
        for (d in 0..4) {
            val announce = steps.first { it.decade == d && it.isAnnouncement }
            val ourFather = steps.first { it.decade == d && it.kind == PrayerKind.OUR_FATHER }
            assertEquals(RosaryPath.ourFather(d), RosaryPath.of(announce))
            assertEquals(RosaryPath.ourFather(d), RosaryPath.of(ourFather))
            val first = steps.first { it.decade == d && it.hailMaryNumber == 1 }
            assertEquals(RosaryPath.ourFather(d) + 1, RosaryPath.of(first))
        }
    }

    @Test
    fun akhandaGoesRoundTheTenBeadsFiveTimes() {
        val steps = RosarySequence.build(MysterySet.LUMINOUS, hailMarysPerDecade = RosarySequence.AKHANDA)
        val decade = steps.filter { it.decade == 2 && it.kind == PrayerKind.HAIL_MARY }
        assertEquals(50, decade.size)
        decade.forEach { step ->
            assertEquals(RosaryPath.hailMary(2, (step.hailMaryNumber - 1) % 10 + 1), RosaryPath.of(step))
        }
    }

    @Test
    fun continuingStartsAtTheFirstMysteryBead() {
        val steps = RosarySequence.build(MysterySet.JOYFUL, includeOpening = false)
        assertEquals(RosaryPath.PENDANT_LAST, RosaryPath.of(steps.first()))
    }

    @Test
    fun everyStepKnowsWhichPrayerItIs() {
        Lang.values().forEach { lang ->
            assertTrue(RosarySequence.build(MysterySet.JOYFUL, lang).none { it.kind == PrayerKind.OTHER })
        }
    }

    @Test
    fun everyMysteryHasItsOwnPicture() {
        val pictures = MysterySet.values().flatMap { set -> (0..4).map(set::picture) }
        assertEquals(20, pictures.toSet().size)
    }
}
