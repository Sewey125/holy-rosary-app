package com.holyrosary.app

import android.app.Activity
import android.content.res.ColorStateList
import android.view.View
import java.util.Date

/**
 * The app's colours follow the vestments of the day in the Latin rite: green in Ordinary Time,
 * purple in Advent and Lent, rose on Gaudete and Laetare Sundays, white and gold at Christmas,
 * Easter and feasts of Our Lord and Our Lady, red for Pentecost, the Passion and martyrs.
 */
data class SeasonTheme(val color: String, val bar: Int, val wash: Int, val pill: Int) {

    /** Colours the status bar and, if given, the bottom bar, in the day's colour (flat, no fades). */
    fun apply(activity: Activity, bottomBar: View? = null) {
        activity.window.statusBarColor = bar
        bottomBar?.backgroundTintList = ColorStateList.valueOf(bar)
    }

    companion object {
        /** Lets the UI tests show each season's colours. */
        @Volatile
        var overrideColor: String? = null

        fun forColor(color: String?): SeasonTheme = when (color) {
            "GREEN" -> SeasonTheme("GREEN", 0xFF1F4A33.toInt(), 0xFFDCEBDD.toInt(), 0xFFE7F1E8.toInt())
            "PURPLE" -> SeasonTheme("PURPLE", 0xFF3F1E5C.toInt(), 0xFFE6DAEF.toInt(), 0xFFEFE6F5.toInt())
            "ROSE" -> SeasonTheme("ROSE", 0xFF8C3B5A.toInt(), 0xFFF5DCE6.toInt(), 0xFFF9E7EE.toInt())
            "RED" -> SeasonTheme("RED", 0xFF6E1A26.toInt(), 0xFFF2DAD8.toInt(), 0xFFF7E5E3.toInt())
            "BLACK" -> SeasonTheme("BLACK", 0xFF1E1E1E.toInt(), 0xFFE6E3DE.toInt(), 0xFFEEECE8.toInt())
            else -> SeasonTheme("WHITE", 0xFF6B4F12.toInt(), 0xFFF8EBC4.toInt(), 0xFFFDF4DC.toInt())
        }

        fun today(activity: Activity): SeasonTheme =
            forColor(overrideColor ?: LiturgicalCalendar.dayFor(activity, Date())?.color)
    }
}
