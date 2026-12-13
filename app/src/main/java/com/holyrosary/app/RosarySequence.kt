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
    /** The last Hail Mary of a mystery (10th, or 50th in Akhanda Japamala): fires the alert. */
    val completesDecade: Boolean = false,
    val isAnnouncement: Boolean = false,
    val kind: PrayerKind = PrayerKind.OTHER,
)

/** Which prayer a step is, independent of language (used to place it on the rosary). */
enum class PrayerKind { SIGN, CREED, OUR_FATHER, HAIL_MARY, GLORY_BE, FATIMA, ANNOUNCEMENT, HAIL_HOLY_QUEEN, CLOSING_PRAYER, OTHER }

object RosarySequence {
    const val OPENING = -1
    const val CLOSING = 5

    const val STANDARD = 10
    const val AKHANDA = 50

    private val AMEN_ML = setOf("ആമ്മേൻ", "ആമേൻ")

    /** Prayer texts and the words that end each prayer, per language. */
    private class Texts(
        val sign: String, val signEnd: Set<String>,
        val creed: String, val creedEnd: Set<String>,
        val ourFather: String, val ourFatherEnd: Set<String>,
        val hailMary: String, val hailMaryEnd: Set<String>,
        val gloryBe: String, val gloryBeEnd: Set<String>,
        val fatima: String, val fatimaEnd: Set<String>,
        val queen: String, val queenEnd: Set<String>,
        val closing: String, val closingEnd: Set<String>,
    )

    // "amen" is a backup for when the word before it is misheard (e.g. "death" heard as "day").
    private val EN = Texts(
        Prayers.SIGN_OF_THE_CROSS, setOf("spirit", "amen"),
        Prayers.APOSTLES_CREED, setOf("everlasting", "amen"),
        Prayers.OUR_FATHER, setOf("evil", "amen"),
        Prayers.HAIL_MARY, setOf("death", "amen"),
        Prayers.GLORY_BE, setOf("end", "amen"),
        Prayers.FATIMA_PRAYER, setOf("mercy"),
        Prayers.HAIL_HOLY_QUEEN, setOf("promises", "christ"),
        Prayers.CLOSING_PRAYER, setOf("lord", "amen"),
    )

    private val ML = Texts(
        PrayersMl.SIGN_OF_THE_CROSS, setOf("നാമത്തിൽ") + AMEN_ML,
        PrayersMl.APOSTLES_CREED, setOf("ജീവിതത്തിലും") + AMEN_ML,
        PrayersMl.OUR_FATHER, setOf("രക്ഷിക്കണമേ") + AMEN_ML,
        PrayersMl.HAIL_MARY, setOf("അപേക്ഷിക്കണമേ") + AMEN_ML,
        PrayersMl.GLORY_BE, setOf("എന്നേക്കും") + AMEN_ML,
        PrayersMl.FATIMA_PRAYER, setOf("നയിക്കണമേ"),
        PrayersMl.HAIL_HOLY_QUEEN, setOf("വാഗ്ദാനങ്ങൾക്കു", "യോഗ്യരാകുവാൻ"),
        PrayersMl.CLOSING_PRAYER, setOf("നൽകണമേ") + AMEN_ML,
    )

    /**
     * @param hailMarysPerDecade 10, or 50 for Akhanda Japamala
     * @param includeOpening false when continuing with another set of mysteries
     */
    fun build(
        set: MysterySet,
        lang: Lang = Lang.EN,
        hailMarysPerDecade: Int = STANDARD,
        includeOpening: Boolean = true,
    ): List<RosaryStep> {
        val t = if (lang == Lang.ML) ML else EN
        val ui = Ui.of(lang)
        val steps = mutableListOf<RosaryStep>()

        // Opening prayers on the crucifix and first beads
        if (includeOpening) {
            steps += RosaryStep(ui.signOfTheCross, t.sign, OPENING, t.signEnd, kind = PrayerKind.SIGN)
            steps += RosaryStep(ui.creed, t.creed, OPENING, t.creedEnd, kind = PrayerKind.CREED)
            steps += RosaryStep(ui.ourFather, t.ourFather, OPENING, t.ourFatherEnd, kind = PrayerKind.OUR_FATHER)
            ui.openingIntentions.forEachIndexed { i, intention ->
                steps += RosaryStep(
                    ui.hailMary,
                    "$intention\n\n${t.hailMary}",
                    OPENING,
                    t.hailMaryEnd,
                    hailMaryNumber = i + 1,
                    hailMaryTotal = 3,
                    kind = PrayerKind.HAIL_MARY,
                )
            }
            steps += RosaryStep(ui.gloryBe, t.gloryBe, OPENING, t.gloryBeEnd, kind = PrayerKind.GLORY_BE)
        }

        // The five mysteries
        set.mysteries.forEachIndexed { d, mystery ->
            val title = mystery.title(lang)
            val body = if (lang == Lang.ML) {
                "$title\n\n${ui.fruit}: ${mystery.fruit(lang)}\n${mystery.scripture}"
            } else {
                "$title\n\n${mystery.reflection}\n\nFruit of the mystery: ${mystery.fruit}\n${mystery.scripture}"
            }
            steps += RosaryStep(
                set.mysteryLabel(d, lang),
                body,
                d,
                setOf(ui.mysteryWord.lowercase(), PrayerMatcher.words(title).last()),
                isAnnouncement = true,
                kind = PrayerKind.ANNOUNCEMENT,
            )
            steps += RosaryStep(ui.ourFather, t.ourFather, d, t.ourFatherEnd, kind = PrayerKind.OUR_FATHER)
            for (i in 1..hailMarysPerDecade) {
                steps += RosaryStep(
                    ui.hailMary, t.hailMary, d, t.hailMaryEnd,
                    hailMaryNumber = i,
                    hailMaryTotal = hailMarysPerDecade,
                    completesDecade = i == hailMarysPerDecade,
                    kind = PrayerKind.HAIL_MARY,
                )
            }
            steps += RosaryStep(ui.gloryBe, t.gloryBe, d, t.gloryBeEnd, kind = PrayerKind.GLORY_BE)
            steps += RosaryStep(ui.fatima, t.fatima, d, t.fatimaEnd, kind = PrayerKind.FATIMA)
        }

        // Closing prayers
        steps += RosaryStep(ui.hailHolyQueen, t.queen, CLOSING, t.queenEnd, kind = PrayerKind.HAIL_HOLY_QUEEN)
        steps += RosaryStep(ui.closingPrayer, t.closing, CLOSING, t.closingEnd, kind = PrayerKind.CLOSING_PRAYER)
        steps += RosaryStep(ui.signOfTheCross, t.sign, CLOSING, t.signEnd, kind = PrayerKind.SIGN)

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
