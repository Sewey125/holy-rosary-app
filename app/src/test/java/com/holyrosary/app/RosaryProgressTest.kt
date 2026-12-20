package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RosaryProgressTest {

    @Test
    fun jsonRoundTripPreservesAllFields() {
        val original = SavedRosary(
            set = MysterySet.SORROWFUL,
            lang = Lang.ML,
            hailMarysPerDecade = RosarySequence.AKHANDA,
            skipOpening = true,
            prayedSets = listOf("JOYFUL", "LUMINOUS"),
            stepIndex = 42,
            updatedAt = 1_760_000_000_000L,
        )
        val restored = RosaryProgress.fromJson(RosaryProgress.toJson(original))
        assertEquals(original, restored)
        assertNull(RosaryProgress.fromJson(null))
        assertNull(RosaryProgress.fromJson("{bad json"))
    }

    @Test
    fun resumableChecksBoundsAndMeaningfulProgress() {
        val atZero = SavedRosary(MysterySet.JOYFUL, Lang.EN, RosarySequence.STANDARD, false, emptyList(), 0, 1L)
        assertFalse(RosaryProgress.isResumable(atZero))

        val midRosary = atZero.copy(stepIndex = 12)
        assertTrue(RosaryProgress.isResumable(midRosary))

        val outOfBounds = atZero.copy(stepIndex = 999)
        assertFalse(RosaryProgress.isResumable(outOfBounds))

        val continuedSetAtStart = atZero.copy(skipOpening = true, prayedSets = listOf("JOYFUL"), stepIndex = 0)
        assertTrue(RosaryProgress.isResumable(continuedSetAtStart))
    }

    @Test
    fun describeFormatsStageAndBeadProgress() {
        val steps = RosarySequence.build(MysterySet.JOYFUL, Lang.EN)
        val thirdHailMaryDecade1 = steps.indexOfFirst { it.decade == 0 && it.hailMaryNumber == 3 }
        val saved = SavedRosary(
            set = MysterySet.JOYFUL,
            lang = Lang.EN,
            hailMarysPerDecade = RosarySequence.STANDARD,
            skipOpening = false,
            prayedSets = emptyList(),
            stepIndex = thirdHailMaryDecade1,
            updatedAt = 1L,
        )
        assertEquals("DECADE 1 OF 5 · Hail Mary 3 of 10", RosaryProgress.describe(saved, Lang.EN))
        assertTrue(RosaryProgress.describe(saved, Lang.ML).contains("നന്മ നിറഞ്ഞ മറിയമേ 3 / 10"))
    }
}
