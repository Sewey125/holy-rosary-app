package com.holyrosary.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Date
import java.util.concurrent.Executors

/** The saint of the day with a picture from their Wikipedia article (Wikimedia Commons images only). */
data class Saint(val name: String, val picture: Bitmap?)

object SaintOfTheDay {

    private val TITLES = Regex("^(Saints?|Blessed|Our Lady)\\b")
    private val STOP_WORDS = setOf("saint", "saints", "blessed", "of", "the", "and", "our", "lady", "st", "sts", "bl", "i", "ii", "iii")

    /**
     * Which saint to show: the saint the Church keeps today (Romcal), or else the first saint in
     * Evangelizo's list. Titles after a comma ("Priest and Doctor") and dates are dropped.
     */
    fun choose(romcalName: String?, evangelizoSaint: String?): String? {
        romcalName?.trim()?.takeIf { TITLES.containsMatchIn(it) }?.let { return shorten(it) }
        val first = evangelizoSaint?.lineSequence()?.firstOrNull { it.isNotBlank() } ?: return null
        val name = shorten(first)
            .replace(Regex("^Sts\\.?\\s+"), "Saints ")
            .replace(Regex("^St\\.?\\s+"), "Saint ")
            .replace(Regex("^Bl\\.?\\s+"), "Blessed ")
        return name.takeIf { it.isNotBlank() }
    }

    private fun shorten(name: String) = name.substringBefore(",").substringBefore("(").substringBefore("†").trim()

    /** True when a Wikipedia article title is about the saint we asked for. */
    fun titleMatches(query: String, title: String): Boolean {
        fun words(s: String) = s.lowercase().split(Regex("[^\\p{L}]+")).filter { it.length > 1 && it !in STOP_WORDS }.toSet()
        val wanted = words(query)
        return wanted.isNotEmpty() && wanted.any { it in words(title) }
    }

    /** Only freely licensed pictures from Wikimedia Commons are used. */
    fun isCommonsImage(url: String) =
        (url.startsWith("https://upload.wikimedia.org/") || url.startsWith("https://thumb.wikimedia.org/")) &&
            "/wikipedia/commons/" in url

    /** Finds the picture at the top of the saint's Wikipedia article. Blocking. */
    fun findImageUrl(name: String): String? {
        val query = listOf(
            "action" to "query", "format" to "json", "formatversion" to "2",
            "generator" to "search", "gsrsearch" to name, "gsrlimit" to "1",
            "prop" to "pageimages", "piprop" to "thumbnail", "pithumbsize" to "600",
        ).joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }
        val body = get("https://en.wikipedia.org/w/api.php?$query").toString(Charsets.UTF_8)
        val page = JSONObject(body).optJSONObject("query")?.optJSONArray("pages")?.optJSONObject(0) ?: return null
        if (!titleMatches(name, page.optString("title"))) return null
        val source = page.optJSONObject("thumbnail")?.optString("source")?.substringBefore("?") ?: return null
        return source.takeIf { isCommonsImage(it) }
    }

    private fun get(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "HolyRosaryApp/1.6 (Android)")
        return try {
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    /** Decodes a picture no larger than about [maxSide] pixels on its long side. */
    private fun decode(file: File, maxSide: Int = 700): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private val executor by lazy { Executors.newSingleThreadExecutor() }
    private val main by lazy { Handler(Looper.getMainLooper()) }

    /**
     * Works out today's saint and loads their picture in the background, keeping it on the phone.
     * [onResult] gets null when there is no saint to show.
     */
    fun load(context: Context, date: Date, evangelizoSaint: String?, onResult: (Saint?) -> Unit) {
        val name = choose(LiturgicalCalendar.dayFor(context, date)?.name, evangelizoSaint)
        if (name == null) { onResult(null); return }
        val dir = File(context.cacheDir, "saints").apply { mkdirs() }
        val file = File(dir, Evangelizo.dateKey(date) + "_" + name.hashCode() + ".img")
        val none = File(dir, Evangelizo.dateKey(date) + "_" + name.hashCode() + ".none")
        executor.execute {
            val picture = runCatching {
                if (!file.exists() && !none.exists()) {
                    val url = findImageUrl(name)
                    if (url == null) none.writeText("") else file.writeBytes(get(url))
                }
                if (file.exists()) decode(file) else null
            }.getOrNull()
            main.post { onResult(Saint(name, picture)) }
        }
    }
}
