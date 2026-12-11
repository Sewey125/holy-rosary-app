package com.holyrosary.app

import java.util.Calendar

data class Mystery(
    val title: String,
    val fruit: String,
    val scripture: String,
    val reflection: String,
)

/** The four sets of mysteries and the days of the week they are traditionally prayed. */
enum class MysterySet(
    val displayName: String,
    val singular: String,
    val days: String,
    val mysteries: List<Mystery>,
) {
    JOYFUL(
        "The Joyful Mysteries", "Joyful", "Prayed on Mondays and Saturdays",
        listOf(
            Mystery("The Annunciation", "Humility", "Luke 1:26–38",
                "The angel Gabriel tells Mary she will bear the Son of God, and she answers yes."),
            Mystery("The Visitation", "Love of neighbor", "Luke 1:39–56",
                "Mary hurries to help her cousin Elizabeth, who greets her as the mother of the Lord."),
            Mystery("The Nativity", "Poverty of spirit", "Luke 2:1–20",
                "Jesus is born in a stable in Bethlehem and laid in a manger."),
            Mystery("The Presentation in the Temple", "Obedience", "Luke 2:22–38",
                "Mary and Joseph present the child Jesus in the Temple, where Simeon recognizes him."),
            Mystery("The Finding of Jesus in the Temple", "Joy in finding Jesus", "Luke 2:41–52",
                "After three days of searching, Mary and Joseph find Jesus in his Father's house."),
        ),
    ),
    SORROWFUL(
        "The Sorrowful Mysteries", "Sorrowful", "Prayed on Tuesdays and Fridays",
        listOf(
            Mystery("The Agony in the Garden", "Sorrow for sin", "Matthew 26:36–46",
                "Jesus prays in Gethsemane: not my will, but yours be done."),
            Mystery("The Scourging at the Pillar", "Purity", "Mark 15:15",
                "Jesus is bound and scourged for our sins."),
            Mystery("The Crowning with Thorns", "Courage", "Matthew 27:27–31",
                "The soldiers mock Jesus as a king and press a crown of thorns onto his head."),
            Mystery("The Carrying of the Cross", "Patience", "Luke 23:26–32",
                "Jesus carries his cross to Calvary, helped by Simon of Cyrene."),
            Mystery("The Crucifixion", "Perseverance", "Luke 23:33–46",
                "Jesus dies on the cross, forgiving those who crucified him."),
        ),
    ),
    GLORIOUS(
        "The Glorious Mysteries", "Glorious", "Prayed on Wednesdays and Sundays",
        listOf(
            Mystery("The Resurrection", "Faith", "Mark 16:1–8",
                "On the third day Jesus rises from the dead, and the tomb is found empty."),
            Mystery("The Ascension", "Hope", "Luke 24:50–53",
                "Jesus blesses his disciples and is taken up into heaven."),
            Mystery("The Descent of the Holy Spirit", "Love of God", "Acts 2:1–4",
                "The Holy Spirit comes upon Mary and the apostles at Pentecost."),
            Mystery("The Assumption of Mary", "Grace of a happy death", "Revelation 12:1",
                "Mary is taken body and soul into heaven."),
            Mystery("The Coronation of Mary", "Trust in Mary's intercession", "Revelation 12:1",
                "Mary is crowned Queen of Heaven and Earth."),
        ),
    ),
    LUMINOUS(
        "The Luminous Mysteries", "Luminous", "Prayed on Thursdays",
        listOf(
            Mystery("The Baptism of Jesus", "Openness to the Holy Spirit", "Matthew 3:13–17",
                "Jesus is baptized in the Jordan, and the Father calls him his beloved Son."),
            Mystery("The Wedding at Cana", "To Jesus through Mary", "John 2:1–11",
                "At Mary's request, Jesus turns water into wine: do whatever he tells you."),
            Mystery("The Proclamation of the Kingdom", "Repentance and trust in God", "Mark 1:14–15",
                "Jesus announces that the Kingdom of God is at hand and calls all to conversion."),
            Mystery("The Transfiguration", "Desire for holiness", "Matthew 17:1–8",
                "On the mountain, Jesus shines with glory before Peter, James and John."),
            Mystery("The Institution of the Eucharist", "Adoration", "Matthew 26:26–28",
                "At the Last Supper, Jesus gives us his Body and Blood."),
        ),
    );

    companion object {
        fun forToday(): MysterySet = forDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))

        fun forDay(dayOfWeek: Int): MysterySet = when (dayOfWeek) {
            Calendar.MONDAY, Calendar.SATURDAY -> JOYFUL
            Calendar.TUESDAY, Calendar.FRIDAY -> SORROWFUL
            Calendar.THURSDAY -> LUMINOUS
            else -> GLORIOUS // Wednesday and Sunday
        }

        fun ordinal(index: Int): String =
            listOf("First", "Second", "Third", "Fourth", "Fifth").getOrElse(index) { "${index + 1}th" }
    }
}
