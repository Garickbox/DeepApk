package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class ChatExportPolicyTest {

    private fun session(
        title: String = "Тестовый чат",
        messages: List<Message> = emptyList()
    ) = ChatSession(id = "1", title = title, updatedAt = 0L, messages = messages)

    @Test
    fun export_structure_roles_reasoning_usage() {
        val s = session(
            messages = listOf(
                Message(role = "user", content = "Привет"),
                Message(
                    role = "assistant",
                    content = "Ответ **жирный**",
                    reasoning = "строка рассуждения",
                    usage = "⚡90% · 1K tok"
                )
            )
        )
        val md = ChatExportPolicy.exportMarkdown(s, "15.12.2026 21:00")
        assertTrue(md.startsWith("# Тестовый чат"))
        assertTrue(md.contains("сообщений: 2"))
        assertTrue(md.contains("## Вы"))
        assertTrue(md.contains("## DeepApk"))
        assertTrue(md.contains("> строка рассуждения"))
        assertTrue(md.contains("Ответ **жирный**"))
        assertTrue(md.contains("_Usage: ⚡90% · 1K tok_"))
    }

    @Test
    fun export_images_note_count_without_base64() {
        val img = MessageImage(base64 = "AAAASECRET")
        val s = session(messages = listOf(Message(role = "user", content = "фото", images = listOf(img, img))))
        val md = ChatExportPolicy.exportMarkdown(s, "дата")
        assertTrue(md.contains("изображениями: 2"))
        assertFalse(md.contains("AAAASECRET"))
    }

    @Test
    fun export_empty_session() {
        val md = ChatExportPolicy.exportMarkdown(session(messages = emptyList()), "дата")
        assertTrue(md.contains("сообщений: 0"))
        assertFalse(md.contains("## Вы"))
    }

    @Test
    fun safe_file_name_sanitizes() {
        assertEquals("chat.md", ChatExportPolicy.safeFileName(""))
        assertEquals("chat.md", ChatExportPolicy.safeFileName("   "))
        assertEquals("Мой-чат-2026.md", ChatExportPolicy.safeFileName("Мой чат #2026!"))
        assertEquals("abcd.md", ChatExportPolicy.safeFileName("a/b\\c:d"))
        assertTrue(ChatExportPolicy.safeFileName("длинное название ".repeat(10)).length <= 44)
    }
}
