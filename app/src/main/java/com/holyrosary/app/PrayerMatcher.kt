package com.holyrosary.app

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
    private val stepWords: List<Set<String>> = steps.map { words(it.text).toSet() }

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
        for (word in heard) {
            if (index > steps.lastIndex) break
            if (word in guard) continue
            val step = steps[index]
            val next = steps.getOrNull(index + 1)
            guard = when {
                word in step.triggers -> {
                    index += 1
                    step.triggers
                }
                // The current prayer's ending was missed (or the mystery wasn't announced).
                next != null && word in next.triggers && word !in stepWords[index] -> {
                    index += 2
                    next.triggers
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
        fun words(text: String): List<String> =
            text.lowercase()
                .replace(Regex("[^a-z']+"), " ")
                .split(" ")
                .map { it.trim('\'') }
                .filter { it.isNotEmpty() }
    }
}
