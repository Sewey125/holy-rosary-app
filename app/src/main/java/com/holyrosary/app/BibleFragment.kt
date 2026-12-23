package com.holyrosary.app

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.concurrent.Executors

/** Bible tab: browse all 73 Catholic books, continue reading, and search verses offline. */
class BibleFragment : Fragment(R.layout.fragment_bible) {

    private lateinit var ui: UiText
    private lateinit var list: LinearLayout
    private lateinit var searchInput: TextInputEditText
    private lateinit var filterGroup: ChipGroup
    private var allBooks: List<BibleBook> = emptyList()
    private val io = Executors.newSingleThreadExecutor()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        val lang = Settings.lang(context)
        ui = Ui.of(lang)

        view.findViewById<TextView>(R.id.bibleTitle).text = ui.holyBible
        view.findViewById<TextView>(R.id.bibleSubtitle).text = ui.bibleSubtitleDefault
        view.findViewById<TextInputLayout>(R.id.bibleSearchLayout).hint = ui.searchBibleHint

        view.findViewById<Chip>(R.id.filterAll).text = ui.allBooks
        view.findViewById<Chip>(R.id.filterOt).text = ui.oldTestament
        view.findViewById<Chip>(R.id.filterDeut).text = ui.deuterocanon
        view.findViewById<Chip>(R.id.filterNt).text = ui.newTestament

        list = view.findViewById(R.id.bibleList)
        searchInput = view.findViewById(R.id.bibleSearchInput)
        filterGroup = view.findViewById(R.id.bibleFilterGroup)

        bindContinueCard(view)

        filterGroup.setOnCheckedStateChangeListener { _, _ -> renderList() }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = renderList()
        })

        io.execute {
            val loaded = BibleRepository.books(context)
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                allBooks = loaded
                renderList()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        view?.let { bindContinueCard(it) }
    }

    private fun bindContinueCard(view: View) {
        val context = context ?: return
        val card = view.findViewById<View>(R.id.bibleContinueCard)
        val saved = BibleProgress.load(context)
        if (saved == null) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        view.findViewById<TextView>(R.id.bibleContinueKicker).text = ui.continueReading
        view.findViewById<TextView>(R.id.bibleContinuePlace).text = "${saved.book} ${saved.chapter}"
        view.findViewById<Button>(R.id.bibleContinueButton).apply {
            text = ui.resumeRosary.split(" ").firstOrNull() ?: "Read"
            setOnClickListener {
                startActivity(BibleReaderActivity.intent(context, saved.book, saved.chapter, saved.scrollY))
            }
        }
    }

    private fun renderList() {
        val context = context ?: return
        if (allBooks.isEmpty()) return
        list.removeAllViews()
        val inflater = LayoutInflater.from(context)
        val query = searchInput.text?.toString()?.trim().orEmpty()

        if (query.length >= 3) {
            val matchingBooks = allBooks.filter { it.name.contains(query, ignoreCase = true) }
            matchingBooks.forEach { addBookRow(inflater, it) }

            val hits = BibleRepository.search(context, query, limit = 25)
            hits.forEach { hit ->
                val row = inflater.inflate(R.layout.item_bible_book, list, false)
                row.findViewById<TextView>(R.id.bookTitle).text = "${hit.book} ${hit.chapter}:${hit.verse}"
                row.findViewById<TextView>(R.id.bookMeta).text = hit.text
                row.findViewById<View>(R.id.bookBadge).visibility = View.GONE
                row.setOnClickListener {
                    startActivity(BibleReaderActivity.intent(context, hit.book, hit.chapter))
                }
                list.addView(row)
            }
            return
        }

        val filter = when (filterGroup.checkedChipId) {
            R.id.filterOt -> Testament.OLD
            R.id.filterDeut -> Testament.DEUTEROCANON
            R.id.filterNt -> Testament.NEW
            else -> null
        }
        val books = allBooks.filter {
            (filter == null || it.testament == filter) &&
                (query.isEmpty() || it.name.contains(query, ignoreCase = true))
        }
        books.forEach { addBookRow(inflater, it) }
    }

    private fun addBookRow(inflater: LayoutInflater, book: BibleBook) {
        val context = requireContext()
        val row = inflater.inflate(R.layout.item_bible_book, list, false)
        row.findViewById<TextView>(R.id.bookTitle).text = book.name
        row.findViewById<TextView>(R.id.bookMeta).text = ui.chaptersLabel(book.chapters)
        row.findViewById<TextView>(R.id.bookBadge).text = when (book.testament) {
            Testament.OLD -> "OT"
            Testament.DEUTEROCANON -> "Deut."
            Testament.NEW -> "NT"
        }
        row.setOnClickListener {
            if (book.chapters == 1) {
                startActivity(BibleReaderActivity.intent(context, book.name, 1))
            } else {
                val chapters = (1..book.chapters).map { "Chapter $it" }.toTypedArray()
                MaterialAlertDialogBuilder(context)
                    .setTitle(book.name)
                    .setItems(chapters) { _, which ->
                        startActivity(BibleReaderActivity.intent(context, book.name, which + 1))
                    }
                    .show()
            }
        }
        list.addView(row)
    }
}
