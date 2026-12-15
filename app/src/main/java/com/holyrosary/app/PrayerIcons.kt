package com.holyrosary.app

/** A traditional symbol for each prayer in the prayer book. */
object PrayerIcons {
    fun of(id: String): Int = when (id) {
        "angelus" -> R.drawable.ic_bell
        "anima" -> R.drawable.ic_chalice
        "creed" -> R.drawable.ic_cross_ornate
        "memorare", "hail_holy_queen", "hail_mary" -> R.drawable.ic_heart
        "michael" -> R.drawable.ic_sword
        "our_father", "glory_be", "fatima", "contrition" -> R.drawable.ic_candle
        "morning" -> R.drawable.ic_bible
        "sign" -> R.drawable.ic_cross_ornate
        else -> R.drawable.ic_cross_ornate
    }
}
