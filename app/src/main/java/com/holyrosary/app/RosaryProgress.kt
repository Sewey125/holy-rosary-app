package com.holyrosary.app

import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject

/** Snapshot of an in-progress Rosary session so the user can resume where they left off. */
data class SavedRosary(
    val set: MysterySet,
    val lang: Lang,
    val hailMarysPerDecade: Int,
    val skipOpening: Boolean,
    val prayedSets: List<String>,
    val stepIndex: Int,
    val updatedAt: Long,
)

/**
 * Autosaves and restores an in-progress Rosary in its own SharedPreferences file.
 * Cleared automatically when the Rosary is completed or explicitly discarded.
 */
object RosaryProgress {
    private const val FILE = "rosary_progress"
    private const val KEY = "saved"

    fun save(context: Context, saved: SavedRosary) {
        if (!isResumable(saved)) {
            clear(context)
            return
        }
        replaceWithoutSync(context, saved)
        CloudSync.pushIfSignedIn(context)
    }

    fun load(context: Context): SavedRosary? =
        fromJson(prefs(context).getString(KEY, null))?.takeIf { isResumable(it) }

    fun clear(context: Context) {
        replaceWithoutSync(context, null)
        CloudSync.pushIfSignedIn(context)
    }

    fun replaceWithoutSync(context: Context, saved: SavedRosary?) {
        if (saved == null || !isResumable(saved)) {
            prefs(context).edit().remove(KEY).apply()
        } else {
            prefs(context).edit().putString(KEY, toJson(saved)).apply()
        }
    }

    fun isResumable(saved: SavedRosary): Boolean {
        val steps = RosarySequence.build(
            saved.set,
            saved.lang,
            saved.hailMarysPerDecade,
            includeOpening = !saved.skipOpening,
        )
        if (steps.isEmpty()) return false
        val validIndex = saved.stepIndex in 0..steps.lastIndex
        return validIndex && (saved.stepIndex > 0 || saved.skipOpening)
    }

    fun describe(saved: SavedRosary, uiLang: Lang): String {
        val ui = Ui.of(uiLang)
        val steps = RosarySequence.build(
            saved.set,
            uiLang,
            saved.hailMarysPerDecade,
            includeOpening = !saved.skipOpening,
        )
        val step = steps[saved.stepIndex.coerceIn(0, steps.lastIndex)]
        val stage = when (step.decade) {
            RosarySequence.OPENING -> ui.openingPrayers
            RosarySequence.CLOSING -> ui.closingPrayers
            else -> ui.decadeOf(step.decade + 1)
        }
        val detail = if (step.hailMaryNumber > 0) {
            ui.hailMaryCount(step.hailMaryNumber, step.hailMaryTotal)
        } else {
            step.prayerName
        }
        return "$stage · $detail"
    }

    fun resumeIntent(context: Context, saved: SavedRosary, langOverride: Lang? = null): Intent =
        PrayerActivity.intent(
            context = context,
            set = saved.set,
            lang = langOverride ?: saved.lang,
            hailMarysPerDecade = saved.hailMarysPerDecade,
            skipOpening = saved.skipOpening,
            prayed = ArrayList(saved.prayedSets),
            resumeIndex = saved.stepIndex,
        )

    fun toJson(saved: SavedRosary): String = JSONObject().apply {
        put("set", saved.set.name)
        put("lang", saved.lang.name)
        put("perDecade", saved.hailMarysPerDecade)
        put("skipOpening", saved.skipOpening)
        put("prayed", JSONArray(saved.prayedSets))
        put("stepIndex", saved.stepIndex)
        put("updatedAt", saved.updatedAt)
    }.toString()

    fun fromJson(json: String?): SavedRosary? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            val set = MysterySet.values().firstOrNull { it.name == o.getString("set") } ?: return null
            val lang = Lang.values().firstOrNull { it.name == o.optString("lang") } ?: Lang.EN
            val perDecade = o.optInt("perDecade", RosarySequence.STANDARD)
            val skipOpening = o.optBoolean("skipOpening", false)
            val prayedArr = o.optJSONArray("prayed")
            val prayed = buildList {
                if (prayedArr != null) {
                    for (i in 0 until prayedArr.length()) add(prayedArr.getString(i))
                }
            }
            val stepIndex = o.optInt("stepIndex", 0)
            val updatedAt = o.optLong("updatedAt", 0L)
            SavedRosary(set, lang, perDecade, skipOpening, prayed, stepIndex, updatedAt)
        }.getOrNull()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
