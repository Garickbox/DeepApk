package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class VoicePolicyTest {

    @Test
    fun clean_removes_fenced_code_keeps_prose() {
        val raw = "Начало ответа.\n```kotlin\nval SECRETCODE = 1\n```\nКонец ответа."
        val clean = VoicePolicy.cleanForSpeech(raw)
        assertTrue(clean.contains("Начало ответа"))
        assertTrue(clean.contains("Конец ответа"))
        assertFalse(clean.contains("SECRETCODE"))
        assertFalse(clean.contains("kotlin"))
    }

    @Test
    fun clean_keeps_inline_code_and_link_text() {
        val clean = VoicePolicy.cleanForSpeech("Используй `val x = 1` и смотри [документацию](https://example.com/a).")
        assertTrue(clean.contains("val x = 1"))
        assertTrue(clean.contains("документацию"))
        assertFalse(clean.contains("example.com"))
        assertFalse(clean.contains("`"))
    }

    @Test
    fun clean_strips_headings_and_bold() {
        val clean = VoicePolicy.cleanForSpeech("## Заголовок\n\n**Жирный** текст.")
        assertFalse(clean.contains("#"))
        assertFalse(clean.contains("**"))
        assertTrue(clean.contains("Заголовок"))
        assertTrue(clean.contains("Жирный"))
    }

    @Test
    fun chunks_short_text_single() {
        assertEquals(listOf("Короткий ответ."), VoicePolicy.speakChunks("Короткий ответ."))
        assertTrue(VoicePolicy.speakChunks("").isEmpty())
        // Только код-блок → произносится плейсхолдер "код"
        assertEquals(listOf("код"), VoicePolicy.speakChunks("```kotlin\nonly code\n```"))
    }

    @Test
    fun chunks_long_text_respect_max_and_keep_content() {
        val sentence = "Это предложение номер тест. "
        val raw = sentence.repeat(40)
        val chunks = VoicePolicy.speakChunks(raw, maxChars = 100)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 100 })
        assertTrue(chunks.joinToString(" ").contains("предложение номер тест"))
    }

    @Test
    fun chunks_hard_split_single_long_sentence() {
        val raw = "а".repeat(250)
        val chunks = VoicePolicy.speakChunks(raw, maxChars = 100)
        assertEquals(3, chunks.size)
        assertTrue(chunks.all { it.length <= 100 })
        assertEquals(250, chunks.sumOf { it.length })
    }
}
