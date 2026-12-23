package com.holyrosary.app

import android.content.Context
import org.json.JSONObject
import java.io.InputStream
import java.util.zip.GZIPInputStream

enum class Testament { OLD, DEUTEROCANON, NEW }

data class BibleBook(
    val name: String,
    val testament: Testament,
    val chapters: Int,
)

data class BibleVerse(
    val verse: Int,
    val text: String,
)

data class BibleSearchHit(
    val book: String,
    val chapter: Int,
    val verse: Int,
    val text: String,
)

/**
 * Loads and searches the bundled 73-book public-domain English Catholic Bible (Douay-Rheims)
 * from `assets/catholic_bible_en.json.gz`.
 */
object BibleRepository {

    private val CANONICAL_BOOKS = listOf(
        "Genesis", "Exodus", "Leviticus", "Numbers", "Deuteronomy", "Josue", "Judges", "Ruth",
        "1 Kings", "2 Kings", "3 Kings", "4 Kings", "1 Paralipomenon", "2 Paralipomenon",
        "1 Esdras", "2 Esdras", "Tobias", "Judith", "Esther", "Job", "Psalms", "Proverbs",
        "Ecclesiastes", "Canticles", "Wisdom", "Ecclesiasticus", "Isaias", "Jeremias",
        "Lamentations", "Baruch", "Ezechiel", "Daniel", "Osee", "Joel", "Amos", "Abdias",
        "Jonas", "Micheas", "Nahum", "Habacuc", "Sophonias", "Aggeus", "Zacharias",
        "Malachias", "1 Machabees", "2 Machabees",
        "Matthew", "Mark", "Luke", "John", "Acts", "Romans", "1 Corinthians", "2 Corinthians",
        "Galatians", "Ephesians", "Philippians", "Colossians", "1 Thessalonians",
        "2 Thessalonians", "1 Timothy", "2 Timothy", "Titus", "Philemon", "Hebrews", "James",
        "1 Peter", "2 Peter", "1 John", "2 John", "3 John", "Jude", "Apocalypse",
    )

    private val DEUTEROCANON_BOOKS = setOf(
        "Tobias", "Tobit", "Judith", "Wisdom", "Ecclesiasticus", "Sirach",
        "Baruch", "1 Machabees", "2 Machabees", "1 Maccabees", "2 Maccabees",
    )

    private val NEW_TESTAMENT_START = "Matthew"

    @Volatile
    private var cached: LinkedHashMap<String, JSONObject>? = null

    fun parseGzipStream(input: InputStream): LinkedHashMap<String, JSONObject> {
        val jsonText = GZIPInputStream(input).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(jsonText)
        val map = LinkedHashMap<String, JSONObject>(73)
        for (book in CANONICAL_BOOKS) {
            if (root.has(book)) {
                map[book] = root.getJSONObject(book)
            }
        }
        val keys = root.keys()
        while (keys.hasNext()) {
            val book = keys.next()
            if (!map.containsKey(book)) {
                map[book] = root.getJSONObject(book)
            }
        }
        return map
    }

    private fun ensureLoaded(context: Context): LinkedHashMap<String, JSONObject> {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val loaded = context.applicationContext.assets
                .open("catholic_bible_en.json.gz")
                .use { parseGzipStream(it) }
            cached = loaded
            return loaded
        }
    }

    fun books(context: Context): List<BibleBook> = booksFromMap(ensureLoaded(context))

    fun booksFromMap(map: Map<String, JSONObject>): List<BibleBook> {
        var inNt = false
        return map.entries.map { (name, obj) ->
            if (name == NEW_TESTAMENT_START) inNt = true
            val testament = when {
                inNt -> Testament.NEW
                name in DEUTEROCANON_BOOKS -> Testament.DEUTEROCANON
                else -> Testament.OLD
            }
            BibleBook(name = name, testament = testament, chapters = obj.length())
        }
    }

    fun chapterVerses(context: Context, book: String, chapter: Int): List<BibleVerse> =
        chapterVersesFromMap(ensureLoaded(context), book, chapter)

    fun chapterVersesFromMap(map: Map<String, JSONObject>, book: String, chapter: Int): List<BibleVerse> {
        val bookObj = map[book] ?: return emptyList()
        val chObj = bookObj.optJSONObject(chapter.toString()) ?: return emptyList()
        val verses = mutableListOf<BibleVerse>()
        val keys = chObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val num = k.toIntOrNull() ?: continue
            verses += BibleVerse(num, chObj.getString(k))
        }
        return verses.sortedBy { it.verse }
    }

    fun search(context: Context, query: String, limit: Int = 30): List<BibleSearchHit> =
        searchInMap(ensureLoaded(context), query, limit)

    fun searchInMap(map: Map<String, JSONObject>, query: String, limit: Int = 30): List<BibleSearchHit> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        val hits = mutableListOf<BibleSearchHit>()
        for ((book, bookObj) in map) {
            val chKeys = bookObj.keys()
            val chapters = mutableListOf<Int>()
            while (chKeys.hasNext()) chKeys.next().toIntOrNull()?.let { chapters += it }
            chapters.sort()
            for (ch in chapters) {
                val chObj = bookObj.getJSONObject(ch.toString())
                val vKeys = chObj.keys()
                val verses = mutableListOf<Int>()
                while (vKeys.hasNext()) vKeys.next().toIntOrNull()?.let { verses += it }
                verses.sort()
                for (v in verses) {
                    val text = chObj.getString(v.toString())
                    if (text.lowercase().contains(q)) {
                        hits += BibleSearchHit(book, ch, v, text)
                        if (hits.size >= limit) return hits
                    }
                }
            }
        }
        return hits
    }
}
