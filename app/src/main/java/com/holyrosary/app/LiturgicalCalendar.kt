package com.holyrosary.app

import android.content.Context
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One day of the Church's year, from Romcal (India calendar), see tools/romcal. */
data class LiturgicalDay(
    val name: String,
    /** SOLEMNITY, FEAST, MEMORIAL, OPT_MEMORIAL, SUNDAY, FERIA … */
    val rank: String,
    /** WHITE, RED, GREEN, PURPLE, ROSE, BLACK */
    val color: String,
    /** Advent, Christmastide, Lent, Holy Week, Easter, Early/Later Ordinary Time … */
    val season: String,
    /** Latin title as in the Missale Romanum, e.g. "Dominica III Adventus". */
    val latin: String = "",
) {
    /** "3rd Sunday of Advent" -> "Third Sunday of Advent". */
    val displayName: String
        get() = name.replace(Regex("\\b(\\d{1,2})(st|nd|rd|th)\\b")) { m ->
            ORDINALS.getOrNull(m.groupValues[1].toInt()) ?: m.value
        }.replaceFirstChar { it.uppercase() }

    /** The liturgical colour as an ARGB colour for the screen. */
    val colorArgb: Long
        get() = when (color) {
            "RED" -> 0xFFA3283AL
            "GREEN" -> 0xFF2E7D4FL
            "PURPLE" -> 0xFF5B2C83L
            "ROSE" -> 0xFFD987A6L
            "BLACK" -> 0xFF222222L
            else -> 0xFFE5C76BL // white/gold
        }

    /** "Solemnity", "Memorial" … or "" for an ordinary weekday. */
    val rankLabel: String
        get() = when (rank) {
            "SOLEMNITY" -> "Solemnity"
            "FEAST" -> "Feast"
            "MEMORIAL" -> "Memorial"
            "OPT_MEMORIAL" -> "Optional memorial"
            else -> ""
        }

    /** A painting that suits the day (the feast first, otherwise the season). */
    val picture: Int
        get() {
            val n = name.lowercase()
            return when {
                "christmas" in n || "nativity of the lord" in n -> R.drawable.mystery_nativity
                "pentecost" in n -> R.drawable.mystery_pentecost
                "ascension" in n -> R.drawable.mystery_ascension
                "assumption" in n -> R.drawable.mystery_assumption
                "baptism of the lord" in n -> R.drawable.mystery_baptism
                "transfiguration" in n -> R.drawable.mystery_transfiguration
                "presentation of the lord" in n -> R.drawable.mystery_presentation
                "annunciation" in n -> R.drawable.mystery_annunciation
                "visitation" in n -> R.drawable.mystery_visitation
                "body and blood" in n || "corpus christi" in n -> R.drawable.mystery_eucharist
                "good friday" in n || "passion" in n -> R.drawable.mystery_crucifixion
                "queenship" in n || "mother of god" in n -> R.drawable.mystery_coronation
                season == "Advent" -> R.drawable.mystery_annunciation
                season == "Christmastide" -> R.drawable.mystery_nativity
                season == "Lent" -> R.drawable.mystery_agony
                season == "Holy Week" || season == "Paschal Triduum" -> R.drawable.mystery_carrying
                season == "Easter" || season == "Eastertide" -> R.drawable.mystery_resurrection
                else -> R.drawable.mystery_proclamation
            }
        }
}

object LiturgicalCalendar {
    private var days: JSONObject? = null

    fun key(date: Date): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    /** Reads the calendar from its JSON text (exposed for tests). */
    fun parse(json: String): Map<String, LiturgicalDay> {
        val obj = JSONObject(json)
        return obj.keys().asSequence().associateWith { k -> dayFrom(obj.getJSONObject(k)) }
    }

    private fun dayFrom(o: JSONObject) =
        LiturgicalDay(o.optString("n"), o.optString("r"), o.optString("c"), o.optString("s"), o.optString("l"))

    /** The celebration for [date], or null outside the years in the calendar. */
    fun dayFor(context: Context, date: Date): LiturgicalDay? {
        val all = days ?: JSONObject(
            context.assets.open("liturgical_calendar.json").bufferedReader().use { it.readText() }
        ).also { days = it }
        return all.optJSONObject(key(date))?.let(::dayFrom)
    }
}

private val ORDINALS = listOf(
    "", "First", "Second", "Third", "Fourth", "Fifth", "Sixth", "Seventh", "Eighth", "Ninth", "Tenth",
    "Eleventh", "Twelfth", "Thirteenth", "Fourteenth", "Fifteenth", "Sixteenth", "Seventeenth", "Eighteenth",
    "Nineteenth", "Twentieth", "Twenty-first", "Twenty-second", "Twenty-third", "Twenty-fourth", "Twenty-fifth",
    "Twenty-sixth", "Twenty-seventh", "Twenty-eighth", "Twenty-ninth", "Thirtieth", "Thirty-first",
    "Thirty-second", "Thirty-third", "Thirty-fourth",
)
