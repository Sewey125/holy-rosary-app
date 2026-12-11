package com.holyrosary.app

/**
 * One prayer in the Rosary. [decade] is [RosarySequence.OPENING], 0..4 for the five
 * mysteries, or [RosarySequence.CLOSING].
 *
 * [triggers] are words heard near the end of the prayer; when voice tracking hears one,
 * the prayer counts as said.
 */
data class RosaryStep(
    val prayerName: String,
    val text: String,
    val decade: Int,
    val triggers: Set<String>,
    val hailMaryNumber: Int = 0,
    val hailMaryTotal: Int = 0,
    val completesTen: Boolean = false,
    val isAnnouncement: Boolean = false,
)

object RosarySequence {
    const val OPENING = -1
    const val CLOSING = 5

    // Words that only appear at the end of each prayer. "amen" is a backup for when the
    // word before it is misheard (e.g. "death" heard as "day").
    private val SIGN_OF_THE_CROSS = setOf("spirit", "amen")
    private val CREED = setOf("everlasting", "amen")
    private val OUR_FATHER = setOf("evil", "amen")
    private val HAIL_MARY = setOf("death", "amen")
    private val GLORY_BE = setOf("end", "amen")
    private val FATIMA = setOf("mercy")
    private val HAIL_HOLY_QUEEN = setOf("promises", "christ")
    private val CLOSING_PRAYER = setOf("lord", "amen")

    fun build(set: MysterySet): List<RosaryStep> {
        val steps = mutableListOf<RosaryStep>()

        // Opening prayers on the crucifix and first beads
        steps += RosaryStep("Sign of the Cross", Prayers.SIGN_OF_THE_CROSS, OPENING, SIGN_OF_THE_CROSS)
        steps += RosaryStep("Apostles' Creed", Prayers.APOSTLES_CREED, OPENING, CREED)
        steps += RosaryStep("Our Father", Prayers.OUR_FATHER, OPENING, OUR_FATHER)
        listOf("faith", "hope", "charity").forEachIndexed { i, virtue ->
            steps += RosaryStep(
                "Hail Mary",
                "For an increase in $virtue\n\n${Prayers.HAIL_MARY}",
                OPENING,
                HAIL_MARY,
                hailMaryNumber = i + 1,
                hailMaryTotal = 3,
            )
        }
        steps += RosaryStep("Glory Be", Prayers.GLORY_BE, OPENING, GLORY_BE)

        // The five decades
        set.mysteries.forEachIndexed { d, mystery ->
            steps += RosaryStep(
                "${MysterySet.ordinal(d)} ${set.singular} Mystery",
                "${mystery.title}\n\n${mystery.reflection}\n\n" +
                    "Fruit of the mystery: ${mystery.fruit}\n${mystery.scripture}",
                d,
                setOf("mystery", mystery.title.lowercase().split(" ").last()),
                isAnnouncement = true,
            )
            steps += RosaryStep("Our Father", Prayers.OUR_FATHER, d, OUR_FATHER)
            for (i in 1..10) {
                steps += RosaryStep(
                    "Hail Mary", Prayers.HAIL_MARY, d, HAIL_MARY,
                    hailMaryNumber = i, hailMaryTotal = 10, completesTen = i == 10,
                )
            }
            steps += RosaryStep("Glory Be", Prayers.GLORY_BE, d, GLORY_BE)
            steps += RosaryStep("O My Jesus", Prayers.FATIMA_PRAYER, d, FATIMA)
        }

        // Closing prayers
        steps += RosaryStep("Hail, Holy Queen", Prayers.HAIL_HOLY_QUEEN, CLOSING, HAIL_HOLY_QUEEN)
        steps += RosaryStep("Closing Prayer", Prayers.CLOSING_PRAYER, CLOSING, CLOSING_PRAYER)
        steps += RosaryStep("Sign of the Cross", Prayers.SIGN_OF_THE_CROSS, CLOSING, SIGN_OF_THE_CROSS)

        return steps
    }

    /**
     * The phrases the voice recognizer listens for, as a Vosk grammar (JSON array).
     *
     * Whole prayer phrases ("hail mary full of grace", "the lord is with thee", ...) make
     * Vosk snap what it hears onto the real prayer, which is far more reliable with a quiet
     * phone mic and background noise than listening for single words. No "[unk]" entry:
     * with it, unclear speech was dropped and almost nothing was heard.
     */
    fun voiceGrammar(): String = voicePhrases().joinToString(", ", "[", "]") { "\"$it\"" }

    fun voicePhrases(): Set<String> {
        val phrases = sortedSetOf<String>()
        fun addClauses(text: String) {
            text.split(Regex("[.,;:!?\\n]+")).forEach { part ->
                val words = PrayerMatcher.words(part)
                // Skip the "V." / "R." markers in the Hail, Holy Queen.
                if (words.isNotEmpty() && !(words.size == 1 && words[0].length == 1)) {
                    phrases += words.joinToString(" ")
                }
            }
        }
        listOf(
            Prayers.SIGN_OF_THE_CROSS, Prayers.APOSTLES_CREED, Prayers.OUR_FATHER,
            Prayers.HAIL_MARY, Prayers.GLORY_BE, Prayers.FATIMA_PRAYER,
            Prayers.HAIL_HOLY_QUEEN, Prayers.CLOSING_PRAYER,
        ).forEach(::addClauses)
        listOf("faith", "hope", "charity").forEach { phrases += "for an increase in $it" }
        MysterySet.values().forEach { set ->
            set.mysteries.forEachIndexed { d, mystery ->
                addClauses("the ${MysterySet.ordinal(d)} ${set.singular} mystery")
                addClauses(mystery.title)
            }
        }
        return phrases
    }
}
