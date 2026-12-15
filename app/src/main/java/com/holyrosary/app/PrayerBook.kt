package com.holyrosary.app

/** A prayer in the Prayers tab. Prayers without a Malayalam text show the English one. */
data class BookPrayer(
    val id: String,
    val nameEn: String,
    val nameMl: String,
    val textEn: String,
    val textMl: String? = null,
) {
    fun name(lang: Lang) = if (lang == Lang.ML) nameMl else nameEn
    fun text(lang: Lang) = if (lang == Lang.ML) textMl ?: textEn else textEn
    fun hasText(lang: Lang) = lang == Lang.EN || textMl != null
}

object PrayerBook {
    const val ANGELUS = """V. The Angel of the Lord declared unto Mary,
R. And she conceived of the Holy Spirit.
Hail Mary…

V. Behold the handmaid of the Lord.
R. Be it done unto me according to thy word.
Hail Mary…

V. And the Word was made flesh,
R. And dwelt among us.
Hail Mary…

V. Pray for us, O holy Mother of God,
R. That we may be made worthy of the promises of Christ.

Let us pray. Pour forth, we beseech thee, O Lord, thy grace into our hearts; that we, to whom the Incarnation of Christ, thy Son, was made known by the message of an Angel, may by his Passion and Cross be brought to the glory of his Resurrection. Through the same Christ our Lord. Amen."""

    const val ANIMA_CHRISTI = """Soul of Christ, sanctify me.
Body of Christ, save me.
Blood of Christ, inebriate me.
Water from the side of Christ, wash me.
Passion of Christ, strengthen me.
O good Jesus, hear me.
Within thy wounds hide me.
Suffer me not to be separated from thee.
From the malicious enemy defend me.
In the hour of my death call me,
and bid me come unto thee,
that with thy Saints I may praise thee
for ever and ever. Amen."""

    const val MEMORARE = """Remember, O most gracious Virgin Mary, that never was it known that anyone who fled to thy protection, implored thy help, or sought thy intercession was left unaided. Inspired by this confidence, I fly unto thee, O Virgin of virgins, my Mother; to thee do I come, before thee I stand, sinful and sorrowful. O Mother of the Word Incarnate, despise not my petitions, but in thy mercy hear and answer me. Amen."""

    const val ST_MICHAEL = """Saint Michael the Archangel, defend us in battle. Be our protection against the wickedness and snares of the devil. May God rebuke him, we humbly pray; and do thou, O Prince of the heavenly host, by the power of God, cast into hell Satan and all the evil spirits who prowl about the world seeking the ruin of souls. Amen."""

    const val MORNING_OFFERING = """O Jesus, through the Immaculate Heart of Mary, I offer you my prayers, works, joys and sufferings of this day for all the intentions of your Sacred Heart, in union with the Holy Sacrifice of the Mass throughout the world, in reparation for my sins, for the intentions of all our associates, and in particular for the intentions of the Holy Father. Amen."""

    const val ACT_OF_CONTRITION = """O my God, I am heartily sorry for having offended thee, and I detest all my sins because of thy just punishments, but most of all because they offend thee, my God, who art all good and deserving of all my love. I firmly resolve, with the help of thy grace, to sin no more and to avoid the near occasion of sin. Amen."""

    val ALL = listOf(
        BookPrayer("rosary", "Holy Rosary", "പരിശുദ്ധ ജപമാല", PrayerTexts.HOW_TO_PRAY_THE_ROSARY),
        BookPrayer("litany", "Litany of the Blessed Virgin Mary", "പരിശുദ്ധ കന്യകാമറിയത്തിന്റെ ലുത്തിനിയ", PrayerTexts.LITANY_OF_LORETO),
        BookPrayer("mercy", "Divine Mercy Chaplet", "കരുണക്കൊന്ത", PrayerTexts.DIVINE_MERCY),
        BookPrayer("sacred_heart", "Sacred Heart of Jesus", "ഈശോയുടെ തിരുഹൃദയ പ്രതിഷ്ഠ", PrayerTexts.SACRED_HEART),
        BookPrayer("joseph", "Prayer to St. Joseph", "വിശുദ്ധ യൗസേപ്പിതാവിനോടുള്ള പ്രാർത്ഥന", PrayerTexts.ST_JOSEPH),
        BookPrayer("joseph_memorare", "Memorare to St. Joseph", "വിശുദ്ധ യൗസേപ്പിതാവേ, ഓർക്കണമേ", PrayerTexts.ST_JOSEPH_MEMORARE),
        BookPrayer("angelus", "Angelus", "കർത്താവിന്റെ മാലാഖ", ANGELUS),
        BookPrayer("anima", "Anima Christi", "മിശിഹായുടെ ആത്മാവേ", ANIMA_CHRISTI),
        BookPrayer("creed", "Apostles' Creed", "വിശ്വാസപ്രമാണം", Prayers.APOSTLES_CREED, PrayersMl.APOSTLES_CREED),
        BookPrayer("memorare", "Memorare", "ഓർക്കണമേ", MEMORARE),
        BookPrayer("michael", "St. Michael Prayer", "വിശുദ്ധ മിഖായേൽ", ST_MICHAEL),
        BookPrayer("our_father", "Our Father", "സ്വർഗ്ഗസ്ഥനായ പിതാവേ", Prayers.OUR_FATHER, PrayersMl.OUR_FATHER),
        BookPrayer("hail_mary", "Hail Mary", "നന്മ നിറഞ്ഞ മറിയമേ", Prayers.HAIL_MARY, PrayersMl.HAIL_MARY),
        BookPrayer("glory_be", "Glory Be", "ത്രിത്വസ്തുതി", Prayers.GLORY_BE, PrayersMl.GLORY_BE),
        BookPrayer("hail_holy_queen", "Hail, Holy Queen", "പരിശുദ്ധ രാജ്ഞീ", Prayers.HAIL_HOLY_QUEEN, PrayersMl.HAIL_HOLY_QUEEN),
        BookPrayer("fatima", "O My Jesus", "ഓ എന്റെ ഈശോയേ", Prayers.FATIMA_PRAYER, PrayersMl.FATIMA_PRAYER),
        BookPrayer("morning", "Morning Offering", "പ്രഭാത സമർപ്പണം", MORNING_OFFERING),
        BookPrayer("contrition", "Act of Contrition", "മനസ്താപപ്രകരണം", ACT_OF_CONTRITION),
        BookPrayer("sign", "Sign of the Cross", "കുരിശുവര", Prayers.SIGN_OF_THE_CROSS, PrayersMl.SIGN_OF_THE_CROSS),
    )

    /** The prayers shown as chips on the Today screen. */
    val DAILY = listOf("angelus", "mercy", "litany", "sacred_heart", "joseph", "anima", "memorare", "michael", "creed")

    fun byId(id: String) = ALL.first { it.id == id }
}
