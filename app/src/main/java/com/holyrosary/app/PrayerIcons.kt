package com.holyrosary.app

/** A traditional symbol for each prayer in the prayer book. */
object PrayerIcons {
    fun of(id: String): Int = when (id) {
        "angelus" -> R.drawable.ic_bell
        "rosary" -> R.drawable.ic_rosary_gold
        "litany", "memorare", "hail_holy_queen" -> R.drawable.ic_crown
        "mercy" -> R.drawable.ic_rays
        "sacred_heart" -> R.drawable.ic_heart
        "joseph", "joseph_memorare" -> R.drawable.ic_lily
        "anima" -> R.drawable.ic_chalice
        "creed" -> R.drawable.ic_cross_ornate
        "hail_mary" -> R.drawable.ic_heart
        "michael" -> R.drawable.ic_sword
        "our_father", "glory_be", "fatima", "contrition" -> R.drawable.ic_candle
        "morning" -> R.drawable.ic_bible
        "sign" -> R.drawable.ic_cross_ornate
        else -> R.drawable.ic_cross_ornate
    }
}
