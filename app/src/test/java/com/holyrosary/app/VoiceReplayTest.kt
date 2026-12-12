package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Replays what the real Vosk model heard (with the app's grammar) while a full decade was
 * spoken: Joyful mystery announcement, Our Father, 10 Hail Marys, Glory Be, O My Jesus.
 * Recorded with three different English voices; two with a quiet, noisy microphone.
 * Lines are "P|partial transcript" or "F|final transcript", as the phone receives them.
 */
class VoiceReplayTest {

    private val steps = RosarySequence.build(MysterySet.JOYFUL)
    private val firstAnnouncement = steps.indexOfFirst { it.decade == 0 }
    private val secondAnnouncement = steps.indexOfFirst { it.decade == 1 }

    private fun replay(name: String): List<Int> {
        val lines = javaClass.getResource("/voice/$name")!!.readText().lines().filter { it.isNotEmpty() }
        val matcher = PrayerMatcher(steps)
        var index = firstAnnouncement
        val visited = mutableListOf<Int>()
        for (line in lines) {
            val final = line.startsWith("F|")
            val n = matcher.process(line.substring(2), index, final)
            repeat(n) {
                index++
                visited += index
            }
        }
        return visited
    }

    private fun assertWholeDecadeCounted(name: String) {
        val visited = replay(name)
        // Every prayer of the decade counted exactly once, in order, landing on the next mystery.
        assertEquals("$name: steps passed", (firstAnnouncement + 1..secondAnnouncement).toList(), visited)
        // The 10th Hail Mary (which fires the alert) was reached.
        val tenth = steps.indexOfFirst { it.decade == 0 && it.completesDecade }
        assertTrue("$name: alert after 10", (tenth + 1) in visited)
    }

    @Test
    fun clearAmericanVoice() = assertWholeDecadeCounted("decade_samantha.txt")

    @Test
    fun noisyIndianEnglishVoice() = assertWholeDecadeCounted("decade_rishi_noisy.txt")

    @Test
    fun noisyBritishVoice() = assertWholeDecadeCounted("decade_daniel_noisy.txt")
}
