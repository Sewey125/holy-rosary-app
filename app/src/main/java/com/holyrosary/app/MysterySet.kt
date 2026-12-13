package com.holyrosary.app

import java.util.Calendar

data class Mystery(
    val title: String,
    val fruit: String,
    val scripture: String,
    val reflection: String,
    val titleMl: String,
    val fruitMl: String,
) {
    fun title(lang: Lang) = if (lang == Lang.ML) titleMl else title
    fun fruit(lang: Lang) = if (lang == Lang.ML) fruitMl else fruit
}

/** The four sets of mysteries and the days of the week they are traditionally prayed. */
enum class MysterySet(
    val displayName: String,
    val singular: String,
    val days: String,
    val displayNameMl: String,
    val singularMl: String,
    val daysMl: String,
    val mysteries: List<Mystery>,
) {
    JOYFUL(
        "The Joyful Mysteries", "Joyful", "Prayed on Mondays and Saturdays",
        "സന്തോഷത്തിന്റെ രഹസ്യങ്ങൾ", "സന്തോഷ", "തിങ്കൾ, ശനി ദിവസങ്ങളിൽ ചൊല്ലുന്നു",
        listOf(
            Mystery("The Annunciation", "Humility", "Luke 1:26–38",
                "The angel Gabriel tells Mary she will bear the Son of God, and she answers yes.",
                "ഗബ്രിയേൽ മാലാഖ പരിശുദ്ധ കന്യകാമറിയത്തോടു മംഗളവാർത്ത അറിയിക്കുന്നു", "എളിമ"),
            Mystery("The Visitation", "Love of neighbor", "Luke 1:39–56",
                "Mary hurries to help her cousin Elizabeth, who greets her as the mother of the Lord.",
                "പരിശുദ്ധ കന്യകാമറിയം എലിസബത്തിനെ സന്ദർശിക്കുന്നു", "പരസ്നേഹം"),
            Mystery("The Nativity", "Poverty of spirit", "Luke 2:1–20",
                "Jesus is born in a stable in Bethlehem and laid in a manger.",
                "ഈശോമിശിഹാ ബേത്‌ലഹേമിൽ ജനിക്കുന്നു", "ആത്മീയ ദാരിദ്ര്യം"),
            Mystery("The Presentation in the Temple", "Obedience", "Luke 2:22–38",
                "Mary and Joseph present the child Jesus in the Temple, where Simeon recognizes him.",
                "ഉണ്ണീശോയെ ദേവാലയത്തിൽ കാഴ്ചവയ്ക്കുന്നു", "അനുസരണം"),
            Mystery("The Finding of Jesus in the Temple", "Joy in finding Jesus", "Luke 2:41–52",
                "After three days of searching, Mary and Joseph find Jesus in his Father's house.",
                "ഉണ്ണീശോയെ ദേവാലയത്തിൽ കണ്ടെത്തുന്നു", "ഈശോയെ കണ്ടെത്തുന്നതിലെ സന്തോഷം"),
        ),
    ),
    SORROWFUL(
        "The Sorrowful Mysteries", "Sorrowful", "Prayed on Tuesdays and Fridays",
        "ദുഃഖത്തിന്റെ രഹസ്യങ്ങൾ", "ദുഃഖ", "ചൊവ്വ, വെള്ളി ദിവസങ്ങളിൽ ചൊല്ലുന്നു",
        listOf(
            Mystery("The Agony in the Garden", "Sorrow for sin", "Matthew 26:36–46",
                "Jesus prays in Gethsemane: not my will, but yours be done.",
                "ഈശോ ഗദ്സമേൻ തോട്ടത്തിൽ രക്തം വിയർക്കുന്നു", "പാപത്തെക്കുറിച്ചുള്ള മനസ്താപം"),
            Mystery("The Scourging at the Pillar", "Purity", "Mark 15:15",
                "Jesus is bound and scourged for our sins.",
                "ഈശോയെ ചമ്മട്ടികൊണ്ട് അടിക്കുന്നു", "വിശുദ്ധി"),
            Mystery("The Crowning with Thorns", "Courage", "Matthew 27:27–31",
                "The soldiers mock Jesus as a king and press a crown of thorns onto his head.",
                "ഈശോയെ മുൾമുടി ധരിപ്പിക്കുന്നു", "ധൈര്യം"),
            Mystery("The Carrying of the Cross", "Patience", "Luke 23:26–32",
                "Jesus carries his cross to Calvary, helped by Simon of Cyrene.",
                "ഈശോ കുരിശു ചുമക്കുന്നു", "ക്ഷമ"),
            Mystery("The Crucifixion", "Perseverance", "Luke 23:33–46",
                "Jesus dies on the cross, forgiving those who crucified him.",
                "ഈശോ കുരിശിൽ തറയ്ക്കപ്പെട്ടു മരിക്കുന്നു", "സ്ഥിരോത്സാഹം"),
        ),
    ),
    GLORIOUS(
        "The Glorious Mysteries", "Glorious", "Prayed on Wednesdays and Sundays",
        "മഹിമയുടെ രഹസ്യങ്ങൾ", "മഹിമ", "ബുധൻ, ഞായർ ദിവസങ്ങളിൽ ചൊല്ലുന്നു",
        listOf(
            Mystery("The Resurrection", "Faith", "Mark 16:1–8",
                "On the third day Jesus rises from the dead, and the tomb is found empty.",
                "ഈശോ മരിച്ചവരിൽ നിന്ന് ഉയിർക്കുന്നു", "വിശ്വാസം"),
            Mystery("The Ascension", "Hope", "Luke 24:50–53",
                "Jesus blesses his disciples and is taken up into heaven.",
                "ഈശോ സ്വർഗ്ഗാരോഹണം ചെയ്യുന്നു", "പ്രത്യാശ"),
            Mystery("The Descent of the Holy Spirit", "Love of God", "Acts 2:1–4",
                "The Holy Spirit comes upon Mary and the apostles at Pentecost.",
                "പരിശുദ്ധാത്മാവ് ശ്ലീഹന്മാരുടെ മേൽ എഴുന്നള്ളുന്നു", "ദൈവസ്നേഹം"),
            Mystery("The Assumption of Mary", "Grace of a happy death", "Revelation 12:1",
                "Mary is taken body and soul into heaven.",
                "പരിശുദ്ധ കന്യകാമറിയം സ്വർഗ്ഗത്തിലേക്ക് ആരോപിക്കപ്പെടുന്നു", "നല്ല മരണം"),
            Mystery("The Coronation of Mary", "Trust in Mary's intercession", "Revelation 12:1",
                "Mary is crowned Queen of Heaven and Earth.",
                "പരിശുദ്ധ കന്യകാമറിയത്തെ സ്വർഗ്ഗരാജ്ഞിയായി മുടി ധരിപ്പിക്കുന്നു", "മാതാവിന്റെ മാദ്ധ്യസ്ഥ്യത്തിൽ ആശ്രയം"),
        ),
    ),
    LUMINOUS(
        "The Luminous Mysteries", "Luminous", "Prayed on Thursdays",
        "പ്രകാശത്തിന്റെ രഹസ്യങ്ങൾ", "പ്രകാശ", "വ്യാഴാഴ്ചകളിൽ ചൊല്ലുന്നു",
        listOf(
            Mystery("The Baptism of Jesus", "Openness to the Holy Spirit", "Matthew 3:13–17",
                "Jesus is baptized in the Jordan, and the Father calls him his beloved Son.",
                "ഈശോ യോർദ്ദാനിൽ ജ്ഞാനസ്നാനം സ്വീകരിക്കുന്നു", "പരിശുദ്ധാത്മാവിനോടുള്ള തുറവി"),
            Mystery("The Wedding at Cana", "To Jesus through Mary", "John 2:1–11",
                "At Mary's request, Jesus turns water into wine: do whatever he tells you.",
                "ഈശോ കാനായിലെ കല്യാണവിരുന്നിൽ വെള്ളം വീഞ്ഞാക്കുന്നു", "മറിയം വഴി ഈശോയിലേക്ക്"),
            Mystery("The Proclamation of the Kingdom", "Repentance and trust in God", "Mark 1:14–15",
                "Jesus announces that the Kingdom of God is at hand and calls all to conversion.",
                "ഈശോ ദൈവരാജ്യം പ്രഘോഷിക്കുന്നു", "മാനസാന്തരം"),
            Mystery("The Transfiguration", "Desire for holiness", "Matthew 17:1–8",
                "On the mountain, Jesus shines with glory before Peter, James and John.",
                "ഈശോ താബോർ മലയിൽ രൂപാന്തരപ്പെടുന്നു", "വിശുദ്ധിക്കായുള്ള ആഗ്രഹം"),
            Mystery("The Institution of the Eucharist", "Adoration", "Matthew 26:26–28",
                "At the Last Supper, Jesus gives us his Body and Blood.",
                "ഈശോ പരിശുദ്ധ കുർബാന സ്ഥാപിക്കുന്നു", "ആരാധന"),
        ),
    );

    /** The painting on this set's card on the Today screen. */
    val cover: Int
        get() = when (this) {
            JOYFUL -> R.drawable.mystery_annunciation
            SORROWFUL -> R.drawable.mystery_crucifixion
            GLORIOUS -> R.drawable.mystery_resurrection
            LUMINOUS -> R.drawable.mystery_eucharist
        }

    /** Painting for the mystery at [index] (see PAINTING_CREDITS.md). */
    fun picture(index: Int): Int = PICTURES.getValue(this)[index]

    fun displayName(lang: Lang) = if (lang == Lang.ML) displayNameMl else displayName
    fun singular(lang: Lang) = if (lang == Lang.ML) singularMl else singular
    fun days(lang: Lang) = if (lang == Lang.ML) daysMl else days

    /** "First Joyful Mystery" / "ഒന്നാം സന്തോഷ രഹസ്യം" */
    fun mysteryLabel(index: Int, lang: Lang) =
        "${ordinal(index, lang)} ${singular(lang)} ${Ui.of(lang).mysteryWord}"

    companion object {
        private val PICTURES by lazy {
            mapOf(
                JOYFUL to listOf(
                    R.drawable.mystery_annunciation, R.drawable.mystery_visitation, R.drawable.mystery_nativity,
                    R.drawable.mystery_presentation, R.drawable.mystery_finding,
                ),
                SORROWFUL to listOf(
                    R.drawable.mystery_agony, R.drawable.mystery_scourging, R.drawable.mystery_crowning,
                    R.drawable.mystery_carrying, R.drawable.mystery_crucifixion,
                ),
                GLORIOUS to listOf(
                    R.drawable.mystery_resurrection, R.drawable.mystery_ascension, R.drawable.mystery_pentecost,
                    R.drawable.mystery_assumption, R.drawable.mystery_coronation,
                ),
                LUMINOUS to listOf(
                    R.drawable.mystery_baptism, R.drawable.mystery_cana, R.drawable.mystery_proclamation,
                    R.drawable.mystery_transfiguration, R.drawable.mystery_eucharist,
                ),
            )
        }

        fun forToday(): MysterySet = forDay(Calendar.getInstance().get(Calendar.DAY_OF_WEEK))

        fun forDay(dayOfWeek: Int): MysterySet = when (dayOfWeek) {
            Calendar.MONDAY, Calendar.SATURDAY -> JOYFUL
            Calendar.TUESDAY, Calendar.FRIDAY -> SORROWFUL
            Calendar.THURSDAY -> LUMINOUS
            else -> GLORIOUS // Wednesday and Sunday
        }

        fun ordinal(index: Int): String =
            listOf("First", "Second", "Third", "Fourth", "Fifth").getOrElse(index) { "${index + 1}th" }

        fun ordinal(index: Int, lang: Lang): String =
            Ui.of(lang).ordinals.getOrElse(index) { "${index + 1}" }
    }
}
