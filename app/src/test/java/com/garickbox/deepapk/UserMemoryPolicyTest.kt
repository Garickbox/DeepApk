package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class UserMemoryPolicyTest {

    @Test
    fun extract_fact_request_variants() {
        assertEquals("купить молоко", UserMemoryPolicy.extractFactRequest("Запомни: купить молоко"))
        assertEquals("я люблю чай", UserMemoryPolicy.extractFactRequest("запомни, что я люблю чай"))
        assertEquals("это", UserMemoryPolicy.extractFactRequest("ЗАПОМНИ это"))
        assertEquals("код в папке X", UserMemoryPolicy.extractFactRequest("  запомни код в папке X  "))
        assertEquals("важно", UserMemoryPolicy.extractFactRequest("Запомни,важно"))
    }

    @Test
    fun extract_fact_request_rejects_non_requests() {
        assertNull(UserMemoryPolicy.extractFactRequest("обычный текст"))
        assertNull(UserMemoryPolicy.extractFactRequest("напомни мне про это"))
        assertNull(UserMemoryPolicy.extractFactRequest("запомни"))
        assertNull(UserMemoryPolicy.extractFactRequest("запомни:"))
        assertNull(UserMemoryPolicy.extractFactRequest("запомни   "))
        assertNull(UserMemoryPolicy.extractFactRequest("запомнито слово"))
        assertNull(UserMemoryPolicy.extractFactRequest(""))
    }

    private fun fact(id: String, text: String, at: Long) = MemoryFact(id, text, at)

    @Test
    fun search_facts_tokens_and_blank() {
        val facts = listOf(
            fact("1", "люблю чай без сахара", 1L),
            fact("2", "работаю над проектом DeepApk", 2L),
            fact("3", "чай пью утром", 3L)
        )
        assertEquals(facts, UserMemoryPolicy.searchFacts(facts, ""))
        assertEquals(facts, UserMemoryPolicy.searchFacts(facts, "   "))
        assertEquals(listOf("3"), UserMemoryPolicy.searchFacts(facts, "чай утром").map { it.id })
        assertEquals(listOf("1", "3"), UserMemoryPolicy.searchFacts(facts, "ЧАЙ").map { it.id })
        assertTrue(UserMemoryPolicy.searchFacts(facts, "кофе").isEmpty())
    }

    @Test
    fun dedupe_keeps_newest_and_sorts_by_time() {
        val facts = listOf(
            fact("old", "Люблю чай", 1L),
            fact("other", "код тут", 5L),
            fact("new", "люблю чай ", 9L),
            fact("blank", "  ", 10L)
        )
        val out = UserMemoryPolicy.dedupe(facts)
        assertEquals(listOf("other", "new"), out.map { it.id })
    }

    @Test
    fun fact_prompt_block_format_and_truncation() {
        assertEquals("", UserMemoryPolicy.factPromptBlock(emptyList()))
        val facts = listOf(fact("1", "факт один", 1L), fact("2", "факт два", 2L))
        val block = UserMemoryPolicy.factPromptBlock(facts)
        assertTrue(block.contains("Факты о пользователе"))
        assertTrue(block.contains("- факт один"))
        assertTrue(block.contains("- факт два"))

        val many = (1..50).map { fact("$it", "длинный факт номер $it " + "x".repeat(50), it.toLong()) }
        val truncated = UserMemoryPolicy.factPromptBlock(many, maxChars = 500)
        assertTrue(truncated.length <= 500)
        assertTrue(truncated.contains("факт номер 1"))
    }
}
