package com.holyrosary.app

/**
 * One prayer in the Rosary. [decade] is [RosarySequence.OPENING], 0..4 for the five
 * mysteries, or [RosarySequence.CLOSING].
 */
data class RosaryStep(
    val prayerName: String,
    val text: String,
    val decade: Int,
    val hailMaryNumber: Int = 0,
    val hailMaryTotal: Int = 0,
    val endsDecade: Boolean = false,
)

object RosarySequence {
    const val OPENING = -1
    const val CLOSING = 5

    fun build(set: MysterySet): List<RosaryStep> {
        val steps = mutableListOf<RosaryStep>()

        // Opening prayers on the crucifix and first beads
        steps += RosaryStep("Sign of the Cross", Prayers.SIGN_OF_THE_CROSS, OPENING)
        steps += RosaryStep("Apostles' Creed", Prayers.APOSTLES_CREED, OPENING)
        steps += RosaryStep("Our Father", Prayers.OUR_FATHER, OPENING)
        listOf("faith", "hope", "charity").forEachIndexed { i, virtue ->
            steps += RosaryStep(
                "Hail Mary",
                "For an increase in $virtue\n\n${Prayers.HAIL_MARY}",
                OPENING,
                hailMaryNumber = i + 1,
                hailMaryTotal = 3,
            )
        }
        steps += RosaryStep("Glory Be", Prayers.GLORY_BE, OPENING)

        // The five decades
        set.mysteries.forEachIndexed { d, mystery ->
            steps += RosaryStep(
                "${MysterySet.ordinal(d)} ${set.singular} Mystery",
                "${mystery.title}\n\n${mystery.reflection}\n\n" +
                    "Fruit of the mystery: ${mystery.fruit}\n${mystery.scripture}",
                d,
            )
            steps += RosaryStep("Our Father", Prayers.OUR_FATHER, d)
            for (i in 1..10) {
                steps += RosaryStep("Hail Mary", Prayers.HAIL_MARY, d, hailMaryNumber = i, hailMaryTotal = 10)
            }
            steps += RosaryStep("Glory Be", Prayers.GLORY_BE, d)
            steps += RosaryStep("O My Jesus", Prayers.FATIMA_PRAYER, d, endsDecade = true)
        }

        // Closing prayers
        steps += RosaryStep("Hail, Holy Queen", Prayers.HAIL_HOLY_QUEEN, CLOSING)
        steps += RosaryStep("Closing Prayer", Prayers.CLOSING_PRAYER, CLOSING)
        steps += RosaryStep("Sign of the Cross", Prayers.SIGN_OF_THE_CROSS, CLOSING)

        return steps
    }
}
