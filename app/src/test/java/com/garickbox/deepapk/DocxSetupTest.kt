package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class DocxSetupTest {

    @Test
    fun prompt_contains_all_settings() {
        val p = buildDocxPrompt(
            title = "Отчёт по практике",
            type = "Курсовая",
            volume = "Подробно",
            tables = true,
            svg = false,
            notes = "шрифт Times New Roman, 14 пт"
        )
        assertTrue(p.contains("Отчёт по практике"))
        assertTrue(p.contains("Курсовая"))
        assertTrue(p.contains("Подробно"))
        assertTrue(p.contains("Таблицы: да"))
        assertTrue(p.contains("Схемы SVG: не нужны"))
        assertTrue(p.contains("Times New Roman"))
        assertTrue(p.contains("doc_report"))
    }

    @Test
    fun prompt_defaults_blank_title_and_skips_empty_notes() {
        val p = buildDocxPrompt(title = "  ", type = "Отчёт", volume = "Средне", tables = false, svg = true, notes = "")
        assertTrue(p.contains("Название: Отчёт"))
        assertFalse(p.contains("Особые требования"))
        assertTrue(p.contains("Схемы SVG: да"))
    }
}
