package com.holyrosary.app

import java.text.Normalizer

/**
 * Turns what the speech recognizer hears into "prayers said".
 *
 * Vosk reports a growing (and sometimes revised) partial transcript for the current
 * utterance, then a final result, after which a new utterance starts. Instead of tracking
 * word positions, each update re-walks the whole utterance from the prayer it started on
 * and only ever moves forward, so revisions can't make a prayer count twice.
 *
 * A prayer counts when one of its ending words is heard ("death" or "amen" for a Hail Mary).
 * Ending words right after each other ("death amen") count once, even across utterances.
 * If a prayer's ending was missed but the next prayer's ending is heard (a word that does
 * not occur in the current prayer at all), both count, so one misheard "Amen" can't stall
 * the Rosary. This also covers skipping the mystery announcement.
 */
class PrayerMatcher(private val steps: List<RosaryStep>) {

    /** Every word of each prayer, to know when a word can only belong to the next one. */
    private val stepWords: List<Set<String>> = steps.map { step -> words(step.text).map(::key).toSet() }
    private val stepTriggers: List<Set<String>> = steps.map { step -> step.triggers.map(::key).toSet() }

    /** Step index the current utterance started on, or -1 between utterances. */
    private var utteranceStart = -1
    /** Words at the start of the utterance to ignore (heard before a Next/Back tap). */
    private var wordOffset = 0
    private var lastWords: List<String> = emptyList()
    /** Ending words to skip at the start of the next utterance ("death" | "amen"). */
    private var carryGuard: Set<String> = emptySet()
    private var endGuard: Set<String> = emptySet()

    /**
     * Feed the recognizer's current transcript. Returns how many prayers were completed
     * beyond [currentIndex].
     */
    fun process(text: String, currentIndex: Int, isFinal: Boolean): Int {
        if (utteranceStart < 0) utteranceStart = currentIndex
        val heard = words(text)
        lastWords = heard
        val reached = walk(utteranceStart, heard.drop(minOf(wordOffset, heard.size)))
        val advanced = (reached - currentIndex).coerceAtLeast(0)
        if (isFinal) {
            utteranceStart = -1
            wordOffset = 0
            lastWords = emptyList()
            carryGuard = endGuard
        }
        return advanced
    }

    private fun walk(start: Int, heard: List<String>): Int {
        var index = start
        var guard = carryGuard
        for (word in heard.map(::key)) {
            if (index > steps.lastIndex) break
            if (word in guard) continue
            val triggers = stepTriggers[index]
            val nextTriggers = stepTriggers.getOrNull(index + 1)
            guard = when {
                word in triggers -> {
                    index += 1
                    triggers
                }
                // The current prayer's ending was missed (or the mystery wasn't announced).
                nextTriggers != null && word in nextTriggers && word !in stepWords[index] -> {
                    index += 2
                    nextTriggers
                }
                else -> emptySet()
            }
        }
        endGuard = guard
        return index
    }

    /** Ignore everything heard so far (used when the user taps Next or Back). */
    fun skipHeard() {
        wordOffset = lastWords.size
        utteranceStart = -1
        carryGuard = emptySet()
    }

    companion object {
        /** Splits text into lowercase words; works for English and Malayalam. */
        fun words(text: String): List<String> {
            var t = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase()
            // Old-style Malayalam chillu letters (consonant + virama + ZWJ) -> atomic chillu.
            CHILLU.forEach { (old, atomic) -> t = t.replace(old, atomic) }
            t = t.replace("\u200C", "").replace("\u200D", "")
            return t.replace(Regex("[^\\p{L}\\p{M}']+"), " ")
                .split(" ")
                .map { it.trim('\'') }
                .filter { it.isNotEmpty() }
        }

        /**
         * Spelling-tolerant form used for matching: drops vowel signs and virama and
         * collapses doubled letters, so "ആമ്മേൻ" and "ആമേൻ", or "അപേക്ഷിക്കണമേ" and
         * "അപേക്ഷിക്കണമെ", match. English words only lose doubled letters.
         */
        fun key(word: String): String {
            val stripped = word.filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() &&
                Character.getType(it) != Character.COMBINING_SPACING_MARK.toInt() }
            val sb = StringBuilder()
            for (c in stripped) if (sb.isEmpty() || sb.last() != c) sb.append(c)
            return sb.toString()
        }

        private val CHILLU = listOf(
            "\u0D23\u0D4D\u200D" to "\u0D7A", // ണ്‍ -> ൺ
            "\u0D28\u0D4D\u200D" to "\u0D7B", // ന്‍ -> ൻ
            "\u0D30\u0D4D\u200D" to "\u0D7C", // ര്‍ -> ർ
            "\u0D32\u0D4D\u200D" to "\u0D7D", // ല്‍ -> ൽ
            "\u0D33\u0D4D\u200D" to "\u0D7E", // ള്‍ -> ൾ
            "\u0D15\u0D4D\u200D" to "\u0D7F", // ക്‍ -> ൿ
        )
    }
}
