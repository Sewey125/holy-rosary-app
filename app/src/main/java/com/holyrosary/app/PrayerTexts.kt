package com.holyrosary.app

/** Longer prayers and devotions for the prayer book (traditional public-domain texts). */
object PrayerTexts {

    const val HOW_TO_PRAY_THE_ROSARY = """1. On the crucifix, make the Sign of the Cross and pray the Apostles' Creed.
2. On the first large bead, pray the Our Father.
3. On the next three beads, pray a Hail Mary each, for faith, hope and charity.
4. Pray the Glory Be.
5. Announce the first mystery, then pray the Our Father on the large bead.
6. On the ten small beads, pray ten Hail Marys while meditating on the mystery.
7. Pray the Glory Be and "O my Jesus".
8. Pray the second to fifth mysteries in the same way.
9. Close with the Hail, Holy Queen, the closing prayer and the Sign of the Cross.

Joyful Mysteries: Monday and Saturday
Sorrowful Mysteries: Tuesday and Friday
Glorious Mysteries: Wednesday and Sunday
Luminous Mysteries: Thursday"""

    private val LORETO_TITLES = listOf(
        "Holy Mary", "Holy Mother of God", "Holy Virgin of virgins",
        "Mother of Christ", "Mother of the Church", "Mother of mercy", "Mother of divine grace", "Mother of hope",
        "Mother most pure", "Mother most chaste", "Mother inviolate", "Mother undefiled",
        "Mother most amiable", "Mother most admirable", "Mother of good counsel",
        "Mother of our Creator", "Mother of our Saviour",
        "Virgin most prudent", "Virgin most venerable", "Virgin most renowned", "Virgin most powerful",
        "Virgin most merciful", "Virgin most faithful",
        "Mirror of justice", "Seat of wisdom", "Cause of our joy", "Spiritual vessel", "Vessel of honour",
        "Singular vessel of devotion", "Mystical rose", "Tower of David", "Tower of ivory", "House of gold",
        "Ark of the covenant", "Gate of heaven", "Morning star", "Health of the sick", "Refuge of sinners",
        "Solace of migrants", "Comfort of the afflicted", "Help of Christians",
        "Queen of Angels", "Queen of Patriarchs", "Queen of Prophets", "Queen of Apostles", "Queen of Martyrs",
        "Queen of Confessors", "Queen of Virgins", "Queen of all Saints", "Queen conceived without original sin",
        "Queen assumed into heaven", "Queen of the most holy Rosary", "Queen of families", "Queen of peace",
    )

    /** Litany of Loreto, with the titles added in 2018 (Mother of the Church) and 2020. */
    val LITANY_OF_LORETO: String = buildString {
        appendLine("Lord, have mercy.  R. Lord, have mercy.")
        appendLine("Christ, have mercy.  R. Christ, have mercy.")
        appendLine("Lord, have mercy.  R. Lord, have mercy.")
        appendLine("Christ, hear us.  R. Christ, graciously hear us.")
        appendLine()
        appendLine("God the Father of heaven, have mercy on us.")
        appendLine("God the Son, Redeemer of the world, have mercy on us.")
        appendLine("God the Holy Spirit, have mercy on us.")
        appendLine("Holy Trinity, one God, have mercy on us.")
        appendLine()
        LORETO_TITLES.forEach { appendLine("$it, pray for us.") }
        appendLine()
        appendLine("Lamb of God, who take away the sins of the world, spare us, O Lord.")
        appendLine("Lamb of God, who take away the sins of the world, graciously hear us, O Lord.")
        appendLine("Lamb of God, who take away the sins of the world, have mercy on us.")
        appendLine()
        appendLine("V. Pray for us, O holy Mother of God.")
        appendLine("R. That we may be made worthy of the promises of Christ.")
        appendLine()
        append("Let us pray. Grant, we beseech thee, O Lord God, that we thy servants may enjoy perpetual health of mind and body; and by the glorious intercession of the Blessed Mary, ever Virgin, may be delivered from present sorrow, and enter into the joy of eternal happiness. Through Christ our Lord. Amen.")
    }


    /** Pope Leo XIII, Quamquam pluries (1889). */
    const val ST_JOSEPH = """To you, O blessed Joseph, do we come in our tribulation, and having implored the help of your most holy Spouse, we confidently invoke your patronage also.

Through that charity which bound you to the Immaculate Virgin Mother of God and through the paternal love with which you embraced the Child Jesus, we humbly beg you graciously to regard the inheritance which Jesus Christ has purchased by his Blood, and with your power and strength to aid us in our necessities.

O most watchful guardian of the Holy Family, defend the chosen children of Jesus Christ; O most loving father, ward off from us every contagion of error and corrupting influence; O our most mighty protector, be kind to us and from heaven assist us in our struggle with the power of darkness.

As once you rescued the Child Jesus from deadly peril, so now protect God's Holy Church from the snares of the enemy and from all adversity; shield, too, each one of us by your constant protection, so that, supported by your example and your aid, we may be able to live piously, to die in holiness, and to obtain eternal happiness in heaven. Amen."""

    const val ST_JOSEPH_MEMORARE = """Remember, O most chaste spouse of the Virgin Mary, that never was it known that anyone who implored your help and sought your intercession was left unassisted.

Inspired by this confidence, I fly unto you and beg your protection. Despise not, O foster-father of the Redeemer, my humble supplication, but in your bounty hear and answer me. Amen."""

    /** Act of consecration to the Sacred Heart, by St Margaret Mary Alacoque. */
    const val SACRED_HEART = """I give myself and consecrate to the Sacred Heart of our Lord Jesus Christ, my person and my life, my actions, pains and sufferings, so that I may be unwilling to make use of any part of my being other than to honour, love and glorify the Sacred Heart.

This is my unchanging purpose, namely, to be all His, and to do all things for the love of Him, at the same time renouncing with all my heart whatever is displeasing to Him.

I therefore take You, O Sacred Heart, to be the only object of my love, the guardian of my life, my assurance of salvation, the remedy of my weakness and inconstancy, the atonement for all the faults of my life and my sure refuge at the hour of death.

O Heart of love, I put all my confidence in You, for I fear everything from my own weakness, but I hope for all things from Your goodness. Let Your pure love imprint You so deeply upon my heart that I shall never forget You or be separated from You. Amen.

Most Sacred Heart of Jesus, I place all my trust in You.
Sweet Heart of Jesus, be my love."""

    /** How to pray the Chaplet of Divine Mercy on ordinary rosary beads. */
    const val DIVINE_MERCY = """Prayed on ordinary rosary beads.

Begin with the Sign of the Cross, the Our Father, the Hail Mary and the Apostles' Creed.

On each large bead:
Eternal Father, I offer You the Body and Blood, Soul and Divinity of Your dearly beloved Son, our Lord Jesus Christ, in atonement for our sins and those of the whole world.

On each of the ten small beads:
For the sake of His sorrowful Passion, have mercy on us and on the whole world.

Pray five decades in this way.

To conclude, three times:
Holy God, Holy Mighty One, Holy Immortal One, have mercy on us and on the whole world.

Jesus, I trust in You."""
}
