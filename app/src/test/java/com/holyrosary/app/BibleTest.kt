package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BibleTest {

    private fun assetStream() = File("src/main/assets/catholic_bible_en.json.gz").inputStream()

    @Test
    fun bundledCatholicBibleHas73BooksIncludingDeuterocanon() {
        val map = assetStream().use { BibleRepository.parseGzipStream(it) }
        val books = BibleRepository.booksFromMap(map)
        assertEquals(73, books.size)
        assertEquals("Genesis", books.first().name)
        assertEquals("Apocalypse", books.last().name)

        val deutNames = books.filter { it.testament == Testament.DEUTEROCANON }.map { it.name }
        assertEquals(7, deutNames.size)
        assertTrue("Tobias" in deutNames)
        assertTrue("Judith" in deutNames)
        assertTrue("Wisdom" in deutNames)
        assertTrue("Ecclesiasticus" in deutNames)
        assertTrue("Baruch" in deutNames)
        assertTrue("1 Machabees" in deutNames)
        assertTrue("2 Machabees" in deutNames)
    }

    @Test
    fun johnChapter1LoadsInOrder() {
        val map = assetStream().use { BibleRepository.parseGzipStream(it) }
        val verses = BibleRepository.chapterVersesFromMap(map, "John", 1)
        assertTrue(verses.size >= 50)
        assertEquals(1, verses.first().verse)
        assertTrue(verses.first().text.contains("In the beginning was the Word"))
    }

    @Test
    fun searchFindsExpectedVerse() {
        val map = assetStream().use { BibleRepository.parseGzipStream(it) }
        val hits = BibleRepository.searchInMap(map, "full of grace", limit = 10)
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.any { it.book == "Luke" && it.chapter == 1 && it.verse == 28 })
    }

    @Test
    fun bibleProgressRoundTripAndChooseNewer() {
        val older = SavedBibleReading("Genesis", 1, 120, 1000L)
        val newer = SavedBibleReading("John", 3, 450, 2000L)
        val decoded = BibleProgress.fromJson(BibleProgress.toJson(newer))
        assertNotNull(decoded)
        assertEquals(newer, decoded)
        assertEquals(newer, BibleProgress.chooseNewer(older, newer))
        assertEquals(newer, BibleProgress.chooseNewer(newer, older))
        assertEquals(older, BibleProgress.chooseNewer(older, null))
        assertNull(BibleProgress.fromJson(""))
        assertNull(BibleProgress.fromJson("{\"book\":\"\",\"chapter\":0}"))
    }
}
