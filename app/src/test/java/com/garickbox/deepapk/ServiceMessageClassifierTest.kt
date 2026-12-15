package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class ServiceMessageClassifierTest {

    private val laptop = String(Character.toChars(0x1F4BB))

    @Test
    fun auto_tool_extracts_step() {
        val info = classifyServiceMessage(
            Message(role = "user", content = "[AUTO-TOOL шаг 3/40] Это автоматический вывод.\nтело")
        )
        assertNotNull(info)
        assertEquals(ServiceKind.AUTO_TOOL, info!!.kind)
        assertEquals("Инструменты", info.title)
        assertEquals("Шаг 3/40", info.subtitle)
        assertTrue(info.preview.isNotBlank())
    }

    @Test
    fun saf_read_title_and_subtitle() {
        val info = classifyServiceMessage(
            "[Файл: Прочитан: ChatScreen.kt (1..180)]\n=== app/src/main/java/com/garickbox/deepapk/ChatScreen.kt (1..180 из 1579) ===\nкод"
        )
        assertNotNull(info)
        assertEquals(ServiceKind.SAF_READ, info!!.kind)
        assertEquals("Чтение проекта", info.title)
        assertTrue(info.subtitle.contains("ChatScreen.kt"))
        assertTrue(info.preview.contains("ChatScreen.kt (1..180"))
    }

    @Test
    fun termux_extracts_exit_and_duration() {
        val info = classifyServiceMessage(
            "[Файл: $laptop termux · bash ⚠️ exit=1 · 4с]\nошибка сборки"
        )
        assertNotNull(info)
        assertEquals(ServiceKind.TERMUX, info!!.kind)
        assertEquals("exit=1 · 4с", info.subtitle)
    }

    @Test
    fun subagents_report_counts_workers() {
        val text = "[SUBAGENTS REPORT]\n### [1] scout (role=scout)\nфакты\n\n### [2] reader (role=reader)\nфакты"
        val info = classifyServiceMessage(text)
        assertNotNull(info)
        assertEquals(ServiceKind.SUBAGENT_REPORT, info!!.kind)
        assertEquals("2 воркеров", info.subtitle)
    }

    @Test
    fun skipped_and_write_kinds() {
        assertEquals(
            ServiceKind.SAF_WRITE,
            classifyServiceMessage("[SAF WRITE OK] Применено")!!.kind
        )
        assertEquals(
            ServiceKind.TERMUX_SKIPPED,
            classifyServiceMessage("[TERMUX SKIPPED] Патч не применился")!!.kind
        )
        assertEquals(
            ServiceKind.SAF_READ_SKIPPED,
            classifyServiceMessage("[SAF READ SKIPPED] Папка не подключена")!!.kind
        )
        assertEquals(
            ServiceKind.SUBAGENT_SKIPPED,
            classifyServiceMessage("[SUBAGENTS SKIPPED] Патч не применился")!!.kind
        )
        assertEquals(
            ServiceKind.AUTO_NUDGE,
            classifyServiceMessage("[AUTO-NUDGE 1/2] Выведи тег")!!.kind
        )
    }

    @Test
    fun ordinary_user_text_is_null() {
        assertNull(classifyServiceMessage("Привет, проверь код"))
        assertNull(classifyServiceMessage(Message(role = "user", content = "Обычное сообщение")))
    }

    @Test
    fun assistant_message_is_null_even_with_prefix() {
        assertNull(
            classifyServiceMessage(
                Message(role = "assistant", content = "[AUTO-TOOL шаг 1/40] текст")
            )
        )
    }

    @Test
    fun shared_prefixes_match_tool_dumps() {
        assertEquals(
            listOf("[AUTO-TOOL", "[Файл: Прочитан:", "[Файл: $laptop termux"),
            SERVICE_TOOL_DUMP_PREFIXES
        )
    }
}