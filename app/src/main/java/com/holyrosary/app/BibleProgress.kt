package com.holyrosary.app

import android.content.Context
import org.json.JSONObject

/** Snapshot of the user's last Bible reading position. */
data class SavedBibleReading(
    val book: String,
    val chapter: Int,
    val scrollY: Int,
    val updatedAt: Long,
)

/**
 * Autosaves the user's last read Bible Book, Chapter, and scroll position in SharedPreferences
 * and syncs it to Cloud Firestore when signed in.
 */
object BibleProgress {
    private const val FILE = "bible_progress"
    private const val KEY = "saved"

    fun save(context: Context, saved: SavedBibleReading) {
        if (saved.book.isBlank() || saved.chapter < 1) return
        replaceWithoutSync(context, saved)
        CloudSync.pushIfSignedIn(context)
    }

    fun load(context: Context): SavedBibleReading? =
        fromJson(prefs(context).getString(KEY, null))

    fun clear(context: Context) {
        replaceWithoutSync(context, null)
        CloudSync.pushIfSignedIn(context)
    }

    fun replaceWithoutSync(context: Context, saved: SavedBibleReading?) {
        if (saved == null) {
            prefs(context).edit().remove(KEY).apply()
        } else {
            prefs(context).edit().putString(KEY, toJson(saved)).apply()
        }
    }

    fun chooseNewer(local: SavedBibleReading?, cloud: SavedBibleReading?): SavedBibleReading? = when {
        local == null -> cloud
        cloud == null -> local
        cloud.updatedAt > local.updatedAt -> cloud
        else -> local
    }

    fun toJson(saved: SavedBibleReading): String = JSONObject().apply {
        put("book", saved.book)
        put("chapter", saved.chapter)
        put("scrollY", saved.scrollY)
        put("updatedAt", saved.updatedAt)
    }.toString()

    fun fromJson(json: String?): SavedBibleReading? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            val book = o.optString("book", "").trim()
            val chapter = o.optInt("chapter", 0)
            if (book.isBlank() || chapter < 1) return null
            SavedBibleReading(
                book = book,
                chapter = chapter,
                scrollY = o.optInt("scrollY", 0).coerceAtLeast(0),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        }.getOrNull()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
