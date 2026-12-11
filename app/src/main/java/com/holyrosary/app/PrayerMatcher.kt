package com.holyrosary.app

/**
 * Turns what the speech recognizer hears into "prayers said".
 *
 * Vosk reports a growing partial transcript for the current utterance, then a final
 * result, after which a new utterance starts. Words already used to finish a prayer are
 * remembered ([consumed]) so the same "Amen" is never counted twice.
 */
class PrayerMatcher(private val steps: List<RosaryStep>) {

    private var consumed = 0
    private var lastWords: List<String> = emptyList()
    private var lastTrigger: String? = null

    /**
     * Feed the recognizer's current transcript. Returns how many prayers were completed,
     * starting from [currentIndex].
     */
    fun process(text: String, currentIndex: Int, isFinal: Boolean): Int {
        val heard = words(text)
        // The recognizer sometimes revises a partial result to fewer words.
        if (heard.size < consumed) consumed = heard.size
        lastWords = heard

        var advanced = 0
        var i = consumed
        // If a revision shifted the words, the trigger we already counted can reappear
        // right at the cut-off. A trigger word never legitimately repeats back to back.
        if (i < heard.size && heard[i] == lastTrigger) i++
        while (i < heard.size && currentIndex + advanced <= steps.lastIndex) {
            val word = heard[i]
            val step = steps[currentIndex + advanced]
            val next = steps.getOrNull(currentIndex + advanced + 1)
            when {
                word in step.triggers -> {
                    advanced += 1
                    consumed = i + 1
                    lastTrigger = word
                }
                // People often skip announcing the mystery and go straight to the Our Father.
                step.isAnnouncement && next != null && word in next.triggers -> {
                    advanced += 2
                    consumed = i + 1
                    lastTrigger = word
                }
            }
            i++
        }

        if (isFinal) {
            consumed = 0
            lastWords = emptyList()
            lastTrigger = null
        }
        return advanced
    }

    /** Ignore everything heard so far (used when the user taps Next or Back). */
    fun skipHeard() {
        consumed = lastWords.size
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
