package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

/** Тесты палитр тем ThemePalettes (без Compose/Android зависимостей). */
class ThemePalettesTest {

    @Test
    fun all_has_expected_ids() {
        val ids = ThemePalettes.ALL.map { it.id }
        assertEquals(listOf("ocean", "emerald", "sunset", "violet", "mono"), ids)
    }

    @Test
    fun all_has_expected_titles() {
        val titles = ThemePalettes.ALL.map { it.title }
        assertTrue(titles.all { it.isNotEmpty() })
        assertEquals(5, titles.distinct().size)
    }

    @Test
    fun find_ocean_returns_ocean_palette() {
        val p = ThemePalettes.find("ocean")
        assertEquals("ocean", p.id)
        assertEquals("Океан (синий)", p.title)
        assertEquals(0xFF4D6BFE.toInt(), GlassAccentInt)
    }

    @Test
    fun find_unknown_returns_first_palette_ocean() {
        val first = ThemePalettes.ALL.first()
        val found = ThemePalettes.find("неизвестный-id")
        assertEquals("ocean", found.id)
        assertSame(first, found)
    }
}
