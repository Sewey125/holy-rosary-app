package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MalayalamAkhandaTest {

    private val ml = RosarySequence.build(MysterySet.JOYFUL, Lang.ML)

    @Test
    fun malayalamRosaryHasTheSamePrayersInMalayalam() {
        assertEquals(80, ml.size)
        assertEquals("കുരിശുവര", ml.first().prayerName)
        assertEquals(53, ml.count { it.prayerName == "നന്മ നിറഞ്ഞ മറിയമേ" })
        assertEquals("ഒന്നാം സന്തോഷ രഹസ്യം", ml.first { it.isAnnouncement }.prayerName)
        assertTrue(ml.none { it.text.contains("Hail Mary") })
    }

    @Test
    fun everyMalayalamPrayerCanBeHeard() {
        ml.forEach { step ->
            val keys = PrayerMatcher.words(step.text).map(PrayerMatcher::key)
            assertTrue("${step.prayerName}: no trigger in text",
                step.triggers.map(PrayerMatcher::key).any { it in keys })
        }
    }

    @Test
    fun malayalamTriggersOnlyAppearAtTheEndOfEachPrayer() {
        ml.filter { !it.isAnnouncement }.forEach { step ->
            val keys = PrayerMatcher.words(step.text).map(PrayerMatcher::key)
            val triggerKeys = step.triggers.map(PrayerMatcher::key).toSet()
            val first = keys.indexOfFirst { it in triggerKeys }
            assertTrue("${step.prayerName}: trigger too early ($first of ${keys.size})", first >= keys.size - 6)
        }
    }

    @Test
    fun malayalamHailMarysAreCountedByVoice() {
        val decadeStart = ml.indexOfFirst { it.decade == 0 && it.hailMaryNumber == 1 }
        val matcher = PrayerMatcher(ml)
        val hailMary = "പരിശുദ്ധ മറിയമേ തമ്പുരാന്റെ അമ്മേ പാപികളായ ഞങ്ങൾക്കുവേണ്ടി ഇപ്പോഴും " +
            "ഞങ്ങളുടെ മരണസമയത്തും തമ്പുരാനോട് അപേക്ഷിക്കണമേ ആമേൻ"
        assertEquals(1, matcher.process(hailMary, decadeStart, isFinal = true))
        // Spelled differently by the recognizer (short vowel, old-style chillu): still counts.
        val variant = "തമ്പുരാനോട് അപേക്ഷിക്കണമെ ആമ്മേന്‍"
        assertEquals(1, matcher.process(variant, decadeStart + 1, isFinal = true))
    }

    @Test
    fun malayalamWordsAreKept() {
        assertEquals(listOf("നന്മ", "നിറഞ്ഞ", "മറിയമേ", "സ്വസ്തി"), PrayerMatcher.words("നന്മ നിറഞ്ഞ മറിയമേ സ്വസ്തി!"))
        assertEquals(PrayerMatcher.key("ആമ്മേൻ"), PrayerMatcher.key("ആമേൻ"))
        assertEquals(listOf("hail", "mary"), PrayerMatcher.words("Hail, Mary!"))
    }

    @Test
    fun akhandaJapamalaHasFiftyHailMarysPerMystery() {
        val steps = RosarySequence.build(MysterySet.SORROWFUL, hailMarysPerDecade = RosarySequence.AKHANDA)
        for (d in 0..4) {
            val hailMarys = steps.filter { it.decade == d && it.hailMaryNumber > 0 }
            assertEquals(50, hailMarys.size)
            assertEquals((1..50).toList(), hailMarys.map { it.hailMaryNumber })
            assertTrue(hailMarys.all { it.hailMaryTotal == 50 })
        }
        val alerts = steps.filter { it.completesDecade }
        assertEquals(5, alerts.size)
        assertTrue(alerts.all { it.hailMaryNumber == 50 })
        assertEquals(3 + 5 * 50, steps.count { it.hailMaryNumber > 0 })
    }

    @Test
    fun continuingSkipsTheOpeningPrayers() {
        val steps = RosarySequence.build(MysterySet.LUMINOUS, includeOpening = false)
        assertEquals(80 - 7, steps.size) // no opening prayers
        assertTrue(steps.first().isAnnouncement)
        assertEquals("First Luminous Mystery", steps.first().prayerName)
        assertTrue(steps.none { it.decade == RosarySequence.OPENING })
        assertEquals("Sign of the Cross", steps.last().prayerName)
    }

    @Test
    fun everyMysteryHasMalayalamText() {
        MysterySet.values().forEach { set ->
            assertTrue(set.displayName(Lang.ML).isNotBlank())
            set.mysteries.forEach { m ->
                assertTrue(m.title(Lang.ML).any { it in 'ഀ'..'ൿ' })
                assertTrue(m.fruit(Lang.ML).any { it in 'ഀ'..'ൿ' })
            }
        }
    }
}
