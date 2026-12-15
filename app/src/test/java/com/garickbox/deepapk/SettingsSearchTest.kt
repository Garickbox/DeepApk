package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class SettingsSearchTest {

    private fun ids(query: String, provider: String = "deepseek"): List<String> =
        SettingsSearch.filter(query, provider).map { it.id }

    @Test
    fun blank_query_returns_empty() {
        assertTrue(ids("").isEmpty())
        assertTrue(ids("   ").isEmpty())
    }

    @Test
    fun finds_by_title_and_keywords() {
        assertTrue(ids("ключ").contains("key"))
        assertTrue(ids("шрифт").contains("font"))
        assertTrue(ids("TERMUX").containsAll(listOf("termuxPerm", "termuxTest")))
        assertTrue(ids("палитра").contains("palette"))
        assertTrue(ids("обновления").contains("updateCheck"))
    }

    @Test
    fun multi_token_requires_all_tokens() {
        assertEquals(listOf("termuxTest"), ids("termux тест"))
        assertEquals(listOf("font"), ids("размер шрифта"))
        assertTrue(ids("размер баланс").isEmpty())
    }

    @Test
    fun provider_gated_entries_hidden_for_other_providers() {
        assertTrue(ids("баланс", "deepseek").contains("balance"))
        assertFalse(ids("баланс", "kilo").contains("balance"))
        assertTrue(ids("url", "custom").contains("baseUrl"))
        assertFalse(ids("url", "deepseek").contains("baseUrl"))
        // Негейченные записи видны при любом провайдере
        assertTrue(ids("ключ", "kilo").contains("key"))
        assertTrue(ids("ключ", "custom").contains("key"))
    }

    @Test
    fun no_match_returns_empty() {
        assertTrue(ids("zzzzнесуществующее").isEmpty())
    }

    @Test
    fun registry_ids_unique_and_searchable_by_section() {
        val allIds = SettingsSearch.ALL.map { it.id }
        assertEquals(allIds.size, allIds.toSet().size)
        assertTrue(ids("приложение").size >= 5)
        assertTrue(ids("termux").size == 2)
    }
}
