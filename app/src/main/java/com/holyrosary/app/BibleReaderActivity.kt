package com.holyrosary.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/** Displays a Bible chapter and autosaves reading position for Continue Reading + Cloud Sync. */
class BibleReaderActivity : AppCompatActivity() {

    private var book: String = "John"
    private var chapter: Int = 1
    private var totalChapters: Int = 1
    private var pendingScrollY: Int = 0

    private lateinit var ui: UiText
    private lateinit var header: TextView
    private lateinit var body: TextView
    private lateinit var scroll: ScrollView
    private lateinit var prevButton: Button
    private lateinit var nextButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bible_reader)
        SeasonTheme.today(this).apply(this)

        ui = Ui.of(Settings.lang(this))
        book = intent.getStringExtra(EXTRA_BOOK) ?: "John"
        chapter = intent.getIntExtra(EXTRA_CHAPTER, 1).coerceAtLeast(1)
        pendingScrollY = intent.getIntExtra(EXTRA_SCROLL_Y, 0).coerceAtLeast(0)

        header = findViewById(R.id.bibleReaderHeader)
        body = findViewById(R.id.bibleReaderText)
        scroll = findViewById(R.id.bibleReaderScroll)
        prevButton = findViewById(R.id.biblePrevChapter)
        nextButton = findViewById(R.id.bibleNextChapter)

        findViewById<Button>(R.id.bibleBackButton).apply {
            text = ui.back
            setOnClickListener { finish() }
        }
        prevButton.text = ui.prevChapter
        nextButton.text = ui.nextChapter

        prevButton.setOnClickListener {
            if (chapter > 1) {
                chapter--
                pendingScrollY = 0
                renderChapter()
            }
        }
        nextButton.setOnClickListener {
            if (chapter < totalChapters) {
                chapter++
                pendingScrollY = 0
                renderChapter()
            }
        }

        renderChapter()
    }

    override fun onPause() {
        super.onPause()
        BibleProgress.save(
            this,
            SavedBibleReading(book, chapter, scroll.scrollY, System.currentTimeMillis()),
        )
    }

    private fun renderChapter() {
        val books = BibleRepository.books(this)
        totalChapters = books.firstOrNull { it.name == book }?.chapters ?: 1
        chapter = chapter.coerceIn(1, totalChapters)
        header.text = ui.chapterOf(book, chapter, totalChapters)

        val verses = BibleRepository.chapterVerses(this, book, chapter)
        val goldColor = ContextCompat.getColor(this, R.color.rosary_gold_dark)
        val sb = SpannableStringBuilder()
        verses.forEachIndexed { idx, v ->
            val start = sb.length
            val prefix = "${v.verse}  "
            sb.append(prefix)
            sb.setSpan(ForegroundColorSpan(goldColor), start, start + prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(StyleSpan(android.graphics.Typeface.BOLD), start, start + prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.setSpan(RelativeSizeSpan(0.82f), start, start + prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sb.append(v.text)
            if (idx < verses.lastIndex) sb.append("\n\n")
        }
        body.text = sb

        prevButton.isEnabled = chapter > 1
        nextButton.isEnabled = chapter < totalChapters

        scroll.post { scroll.scrollTo(0, pendingScrollY) }
        BibleProgress.save(
            this,
            SavedBibleReading(book, chapter, pendingScrollY, System.currentTimeMillis()),
        )
    }

    companion object {
        private const val EXTRA_BOOK = "book"
        private const val EXTRA_CHAPTER = "chapter"
        private const val EXTRA_SCROLL_Y = "scroll_y"

        fun intent(context: Context, book: String, chapter: Int, scrollY: Int = 0): Intent =
            Intent(context, BibleReaderActivity::class.java)
                .putExtra(EXTRA_BOOK, book)
                .putExtra(EXTRA_CHAPTER, chapter)
                .putExtra(EXTRA_SCROLL_Y, scrollY)
    }
}
