package com.holyrosary.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/** One reading of the day's Mass. [kind] is FR (first reading), PS (psalm), SR (second reading) or GSP (Gospel). */
data class Reading(val kind: String, val source: String, val text: String)

data class DailyReadings(
    val dateKey: String,
    /** e.g. "Monday of the Third week of Advent" */
    val title: String,
    /** Saint of the day, if any */
    val saint: String,
    val readings: List<Reading>,
) {
    val gospel: Reading? get() = readings.firstOrNull { it.kind == "GSP" } ?: readings.lastOrNull()

    fun toJson(): String = JSONObject()
        .put("date", dateKey).put("title", title).put("saint", saint)
        .put("readings", JSONArray(readings.map { JSONObject().put("k", it.kind).put("s", it.source).put("t", it.text) }))
        .toString()

    companion object {
        fun fromJson(json: String): DailyReadings {
            val o = JSONObject(json)
            val arr = o.getJSONArray("readings")
            return DailyReadings(
                o.getString("date"), o.getString("title"), o.getString("saint"),
                (0 until arr.length()).map { i ->
                    arr.getJSONObject(i).let { Reading(it.getString("k"), it.getString("s"), it.getString("t")) }
                },
            )
        }
    }
}

/**
 * Daily Mass readings from Evangelizo (dailygospel.org), English.
 * See https://feed.evangelizo.org for the feed.
 */
object Evangelizo {
    private const val FEED = "https://feed.evangelizo.org/v2/reader.php"
    val KINDS = listOf("FR", "PS", "SR", "GSP")

    fun dateKey(date: Date): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(date)

    private fun url(dateKey: String, type: String, content: String? = null) =
        "$FEED?date=$dateKey&type=$type&lang=AM" + (content?.let { "&content=$it" } ?: "")

    /** Downloads everything for one day. Blocking: call off the main thread. */
    fun fetch(date: Date): DailyReadings {
        val key = dateKey(date)
        val title = cleanText(get(url(key, "liturgic_t")))
        val saint = cleanText(get(url(key, "saint"))).lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val readings = KINDS.mapNotNull { kind ->
            val text = cleanText(get(url(key, "reading", kind)))
            if (text.isBlank()) null else Reading(kind, formatSource(cleanText(get(url(key, "reading_lt", kind)))), text)
        }
        require(readings.isNotEmpty()) { "No readings for $key" }
        return DailyReadings(key, title, saint, readings)
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "HolyRosaryApp")
        try {
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            // The feed answers unknown requests with a full HTML page; treat that as empty.
            return if (body.contains("<html", ignoreCase = true)) "" else body
        } finally {
            conn.disconnect()
        }
    }

    /** Turns the feed's HTML snippets into plain text with line breaks. */
    fun cleanText(html: String): String {
        var t = html.replace(Regex("(?i)<br\\s*/?>"), "\n").replace(Regex("<[^>]+>"), "")
        t = t.replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#039;", "'").replace("&apos;", "'")
            .replace("&lt;", "<").replace("&gt;", ">")
        t = Regex("&#(\\d+);").replace(t) { it.groupValues[1].toInt().toChar().toString() }
        t = t.replace("&amp;", "&")
        return t.lines().joinToString("\n") { it.trim().replace(Regex("\\s+"), " ") }.trim()
    }

    /** "Holy Gospel of Jesus Christ according to Saint Matthew 21,23-27." -> "Matthew 21:23-27" */
    fun formatSource(source: String): String =
        source.removePrefix("Holy Gospel of Jesus Christ according to Saint ")
            .replace(Regex("(\\d+),(\\d)"), "$1:$2")
            .trimEnd('.', ' ')

    /** A short line from the Gospel to show on the Today card. */
    fun headline(text: String, max: Int = 70): String {
        val first = text.replace('\n', ' ').split(Regex("(?<=[.!?:;])\\s")).first().trim()
        if (first.length <= max) return first
        val cut = first.substring(0, max).substringBeforeLast(' ')
        return "$cut…"
    }
}

/** Loads readings in the background and keeps each day on the phone once fetched. */
class ReadingsRepository(context: Context) {
    private val dir = File(context.cacheDir, "readings").apply { mkdirs() }
    private val main = Handler(Looper.getMainLooper())

    fun cached(date: Date): DailyReadings? = File(dir, Evangelizo.dateKey(date) + ".json")
        .takeIf { it.exists() }
        ?.let { runCatching { DailyReadings.fromJson(it.readText()) }.getOrNull() }

    fun load(date: Date, onResult: (DailyReadings?) -> Unit) {
        cached(date)?.let { onResult(it); return }
        executor.execute {
            val result = runCatching { Evangelizo.fetch(date) }.getOrNull()
            result?.let { File(dir, it.dateKey + ".json").writeText(it.toJson()) }
            main.post { onResult(result) }
        }
    }

    companion object {
        private val executor = Executors.newSingleThreadExecutor()
    }
}
