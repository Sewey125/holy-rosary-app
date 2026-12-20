package com.holyrosary.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

/** One verified Catholic Q&A / Catechism entry in the local knowledge base. */
data class KnowledgeEntry(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
    val references: String,
    val tags: String,
)

/** A search result paired with a relevance score. */
data class KnowledgeMatch(
    val entry: KnowledgeEntry,
    val score: Double,
)

/**
 * Pure-Kotlin query processing, Catholic synonym expansion, and weighted relevance scoring.
 * Used directly by JVM tests and as a secondary re-ranker on top of Android SQLite FTS4.
 */
object CatholicSearchIndex {

    private val STOP_WORDS = setOf(
        "a", "an", "and", "are", "as", "at", "be", "but", "by", "can", "do", "does",
        "for", "from", "how", "i", "if", "in", "is", "it", "me", "my", "of", "on", "or",
        "our", "so", "that", "the", "their", "them", "they", "this", "to", "us", "was",
        "we", "what", "when", "where", "which", "who", "why", "will", "with", "you", "your",
        "catholic", "catholics", "church", "teach", "teaching", "believe", "mean",
    )

    private val SYNONYMS: Map<String, List<String>> = mapOf(
        "communion" to listOf("eucharist", "transubstantiation", "host"),
        "bread" to listOf("eucharist", "transubstantiation"),
        "wine" to listOf("eucharist", "blood"),
        "confess" to listOf("confession", "reconciliation", "penance", "absolution"),
        "confession" to listOf("reconciliation", "penance", "priest"),
        "forgive" to listOf("confession", "reconciliation", "absolution"),
        "pope" to listOf("papacy", "peter", "infallibility"),
        "mary" to listOf("virgin", "theotokos", "rosary", "immaculate", "assumption"),
        "rosary" to listOf("mysteries", "hail", "beads", "akhanda"),
        "dead" to listOf("purgatory", "heaven", "hell"),
        "die" to listOf("purgatory", "anointing", "heaven"),
        "bible" to listOf("scripture"),
        "priest" to listOf("orders", "father", "celibacy", "confession"),
        "divorce" to listOf("annulment", "matrimony", "marriage"),
        "remarry" to listOf("annulment", "matrimony", "marriage"),
        "kerala" to listOf("syro", "malabar", "akhanda", "thomas"),
        "qurbana" to listOf("syro", "malabar", "eucharist"),
        "sunday" to listOf("mass", "obligation"),
        "lent" to listOf("fasting", "abstinence", "friday"),
        "fast" to listOf("fasting", "lent", "communion"),
        "idol" to listOf("statues", "images", "worship"),
        "idols" to listOf("statues", "images", "worship"),
        "statue" to listOf("statues", "images", "crucifix"),
        "saved" to listOf("salvation", "faith", "works", "grace"),
        "works" to listOf("salvation", "faith", "james"),
        "angel" to listOf("guardian", "angels"),
        "sin" to listOf("mortal", "venial", "confession"),
    )

    fun parseJson(json: String): List<KnowledgeEntry> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            KnowledgeEntry(
                id = o.getString("id"),
                category = o.getString("category"),
                question = o.getString("question"),
                answer = o.getString("answer"),
                references = o.getString("references"),
                tags = o.optString("tags", ""),
            )
        }
    }

    /** Extracts lowercase alphanumeric tokens (minus generic filler words). */
    fun tokenize(text: String): List<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(" ")
            .filter { it.length >= 2 && it !in STOP_WORDS }

    /** Expands query tokens with Catholic synonyms for broader FTS recall. */
    fun expandTerms(query: String): List<String> {
        val base = tokenize(query).ifEmpty {
            query.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim().split(" ").filter { it.length >= 2 }
        }
        val out = linkedSetOf<String>()
        for (term in base) {
            out += term
            SYNONYMS[term]?.let { out.addAll(it) }
        }
        return out.toList()
    }

    /** Builds an OR-joined FTS4 MATCH expression from safe alphanumeric query terms. */
    fun buildFtsQuery(query: String): String =
        expandTerms(query).joinToString(" OR ") { "$it*" }

    /** Scores and ranks candidate entries using field-weighted term matching (capped per query term). */
    fun rank(entries: List<KnowledgeEntry>, query: String, limit: Int = 4): List<KnowledgeMatch> {
        val baseTerms = tokenize(query).distinct()
        if (baseTerms.isEmpty()) return emptyList()

        return entries.mapNotNull { entry ->
            val qTokens = tokenize(entry.question).toSet()
            val tagTokens = tokenize(entry.tags).toSet()
            val ansTokens = tokenize(entry.answer).toSet()
            val refTokens = tokenize(entry.references).toSet()

            fun scoreTerm(term: String, weight: Double): Double {
                var s = 0.0
                if (qTokens.any { it.startsWith(term) }) s += 3.5 * weight
                if (tagTokens.any { it.startsWith(term) }) s += 3.0 * weight
                if (ansTokens.any { it.startsWith(term) }) s += 1.4 * weight
                if (refTokens.any { it.startsWith(term) }) s += 1.2 * weight
                return s
            }

            var score = 0.0
            for (term in baseTerms) {
                var best = scoreTerm(term, 1.0)
                for (syn in SYNONYMS[term].orEmpty()) {
                    best = maxOf(best, scoreTerm(syn, 0.55))
                }
                score += best
            }
            if (score > 0.0) KnowledgeMatch(entry, score) else null
        }.sortedByDescending { it.score }.take(limit)
    }
}

/**
 * Android SQLite FTS4 store for the Catholic knowledge base.
 * Builds the FTS4 index locally on first open from `assets/catholic_kb.json`.
 */
class CatholicKnowledgeDb(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    private val appContext = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE VIRTUAL TABLE $TABLE_FTS USING fts4(
                entry_id,
                category,
                question,
                answer,
                references_text,
                tags
            )
            """.trimIndent()
        )
        populate(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_FTS")
        onCreate(db)
    }

    private fun populate(db: SQLiteDatabase) {
        val json = appContext.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
        val entries = CatholicSearchIndex.parseJson(json)
        db.beginTransaction()
        try {
            for (e in entries) {
                val cv = ContentValues().apply {
                    put("entry_id", e.id)
                    put("category", e.category)
                    put("question", e.question)
                    put("answer", e.answer)
                    put("references_text", e.references)
                    put("tags", e.tags)
                }
                db.insert(TABLE_FTS, null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Runs FTS4 full-text search, then applies field-weighted ranking over candidates. */
    fun search(query: String, limit: Int = 4): List<KnowledgeMatch> {
        val ftsExpr = CatholicSearchIndex.buildFtsQuery(query)
        if (ftsExpr.isBlank()) return emptyList()

        val candidates = mutableListOf<KnowledgeEntry>()
        readableDatabase.rawQuery(
            "SELECT entry_id, category, question, answer, references_text, tags " +
                "FROM $TABLE_FTS WHERE $TABLE_FTS MATCH ? LIMIT 20",
            arrayOf(ftsExpr),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                candidates += KnowledgeEntry(
                    id = cursor.getString(0),
                    category = cursor.getString(1),
                    question = cursor.getString(2),
                    answer = cursor.getString(3),
                    references = cursor.getString(4),
                    tags = cursor.getString(5),
                )
            }
        }
        return CatholicSearchIndex.rank(candidates, query, limit)
    }

    companion object {
        private const val DB_NAME = "catholic_kb.db"
        private const val DB_VERSION = 1
        private const val TABLE_FTS = "kb_fts"
        private const val ASSET_FILE = "catholic_kb.json"
    }
}
