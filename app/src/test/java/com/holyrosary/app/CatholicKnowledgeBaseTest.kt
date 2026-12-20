package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatholicKnowledgeBaseTest {

    private val entries by lazy {
        CatholicSearchIndex.parseJson(File("src/main/assets/catholic_kb.json").readText())
    }

    @Test
    fun allKnowledgeBaseEntriesAreValidAndCited() {
        assertTrue(entries.size >= 40)
        val ids = entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        entries.forEach { entry ->
            assertTrue("Empty question for ${entry.id}", entry.question.isNotBlank())
            assertTrue("Empty answer for ${entry.id}", entry.answer.isNotBlank())
            assertTrue("Empty references for ${entry.id}", entry.references.isNotBlank())
        }
    }

    @Test
    fun ranksKeyCatholicQuestionsAccurately() {
        val eucharist = CatholicSearchIndex.rank(entries, "Why do Catholics believe bread becomes the body of Jesus?")
        assertTrue(eucharist.isNotEmpty())
        assertTrue(eucharist.first().entry.id.startsWith("eucharist"))

        val confession = CatholicSearchIndex.rank(entries, "Why do Catholics confess sins to a priest?")
        assertEquals("confession_priest", confession.first().entry.id)

        val mary = CatholicSearchIndex.rank(entries, "Do Catholics worship Mary?")
        assertEquals("mary_worship", mary.first().entry.id)

        val purgatory = CatholicSearchIndex.rank(entries, "Where is Purgatory in the Bible?")
        assertEquals("purgatory_explained", purgatory.first().entry.id)

        val syro = CatholicSearchIndex.rank(entries, "Tell me about Syro-Malabar in Kerala")
        assertEquals("syro_malabar_rite", syro.first().entry.id)
    }

    @Test
    fun buildsSafeFtsQueryAndPrompt() {
        val fts = CatholicSearchIndex.buildFtsQuery("What is the Holy Rosary?!")
        assertTrue(fts.contains("rosary*"))
        assertTrue(!fts.contains("?"))

        val matches = CatholicSearchIndex.rank(entries, "What is Transubstantiation?", limit = 2)
        val prompt = CatholicAiEngine.buildPrompt("What is Transubstantiation?", matches)
        assertTrue(prompt.contains("<|im_start|>system"))
        assertTrue(prompt.contains("Transubstantiation"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
    }
}
