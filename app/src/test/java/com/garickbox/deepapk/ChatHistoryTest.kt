package com.garickbox.deepapk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatHistoryTest {

    private fun msg(role: String, content: String) = Message(role = role, content = content)

    @Test fun empty() {
        assertTrue(capHistory(emptyList()).isEmpty())
    }

    @Test fun under_limit_all() {
        val msgs = listOf(msg("user", "a"), msg("assistant", "b"))
        assertEquals(msgs, capHistory(msgs, maxChars = 100))
    }

    @Test fun exactly_limit_all() {
        val msgs = listOf(msg("user", "a".repeat(100)), msg("assistant", "b".repeat(100)))
        assertEquals(msgs, capHistory(msgs, maxChars = 200))
    }

    @Test fun two_msgs_over_limit_last_only() {
        val msgs = listOf(msg("user", "a".repeat(60)), msg("assistant", "b".repeat(60)))
        val r = capHistory(msgs, maxChars = 50)
        assertEquals(1, r.size)
        assertEquals("b".repeat(60), r[0].content)
    }

    @Test fun last_always_kept() {
        val msgs = (1..5).map { msg("user", "m$it".repeat(30)) }
        val r = capHistory(msgs, maxChars = 150)
        assertTrue(r.isNotEmpty())
        assertEquals(msgs.last().content, r.last().content)
    }


    @Test fun total_under_max_chars_returns_same() {
        val msgs = (1..3).map { msg("user", "x".repeat(50)) }
        assertEquals(msgs, capHistory(msgs, maxChars = 500))
    }

    @Test fun default_limit_constant() {
        assertEquals(500_000, MAX_HISTORY_CHARS)
    }

    @Test fun shrinkStaleToolOutputs_compresses_old_auto_tool() {
        val msgs = listOf(
            msg("user", "первое сообщение"),
            msg("user", "[AUTO-TOOL шаг 1/40] Это автоматический вывод.\n" + "x".repeat(1500)),
            msg("assistant", "ответ"),
            msg("user", "[Файл: Прочитан: app/src/main.kt (1..100)]\n" + "y".repeat(1500)),
            msg("assistant", "ответ2"),
            msg("user", "свежее сообщение"),
            msg("assistant", "ответ3")
        )
        val r = shrinkStaleToolOutputs(msgs, keepRecent = 3, minCharsToShrink = 1200)
        // первые 2 tool-дампа сжаты, последние 3 не трогаем
        assertTrue(r[1].content.contains("Сжато в истории"))
        assertTrue(r[3].content.contains("Сжато в истории"))
        assertFalse(r[5].content.contains("Сжато"))
        assertFalse(r[6].content.contains("Сжато"))
        // обычные короткие сообщения не сжимаем
        assertEquals("первое сообщение", r[0].content)
    }

    @Test fun shrinkStaleToolOutputs_keeps_recent_and_first() {
        val msgs = listOf(
            msg("user", "system prompt"),
            msg("user", "[AUTO-TOOL шаг 1/40] текст".repeat(50)),
            msg("assistant", "a")
        )
        val r = shrinkStaleToolOutputs(msgs, keepRecent = 2, minCharsToShrink = 10)
        // keepRecent=2, всего 3 сообщения -> индекс 1 не сжимается (попадает в хвост keepRecent)
        assertEquals("[AUTO-TOOL шаг 1/40] текст".repeat(50), r[1].content)
    }

    @Test fun discussion_prompt_detected() {
        assertTrue(isDiscussionPrompt("Давай обсудим архитектуру, код не пишем"))
        assertTrue(isDiscussionPrompt("Оцени проект и предложи варианты"))
        assertTrue(isDiscussionPrompt("Как вызывать субагентов?"))
        assertFalse(isDiscussionPrompt("Исправь баг в ChatScreen и запуш"))
    }

    @Test fun auto_nudge_does_not_fire_on_discussion_lists() {
        val longReply = "Вот 3 варианта решения:\n1. Вариант А.\n2. Вариант Б.\nДалее выбери:"
        assertFalse(
            shouldTriggerAutoNudge(
                userPrompt = "Обсуди варианты, не правь код",
                assistantReply = longReply,
                activePresetId = "deepapk_dev",
                toolDepth = 0,
                nudgeCount = 0
            )
        )
    }

    @Test fun auto_nudge_fires_on_stalled_action_without_tags() {
        assertTrue(
            shouldTriggerAutoNudge(
                userPrompt = "Почини сборку в ProjectFs.kt",
                assistantReply = "Сейчас проверю файл и запущу сборку...",
                activePresetId = "deepapk_dev",
                toolDepth = 0,
                nudgeCount = 0
            )
        )
    }

    @Test fun auto_nudge_skips_when_tags_present_or_limit_reached() {
        assertFalse(
            shouldTriggerAutoNudge(
                userPrompt = "Почини сборку",
                assistantReply = "Читаю файл: <fs_read path=\"a.kt\" start=\"1\" end=\"40\"/>",
                activePresetId = "deepapk_dev",
                toolDepth = 0,
                nudgeCount = 0
            )
        )
        assertFalse(
            shouldTriggerAutoNudge(
                userPrompt = "Почини сборку",
                assistantReply = "Сейчас проверю код...",
                activePresetId = "deepapk_dev",
                toolDepth = 0,
                nudgeCount = 2
            )
        )
    }

    @Test fun capHistory_keeps_anchor_and_last() {
        val msgs = listOf(
            msg("system", "SYS"),
            msg("user", "a".repeat(100)),
            msg("assistant", "b".repeat(100)),
            msg("user", "c".repeat(100)),
            msg("assistant", "TAIL")
        )
        val r = capHistory(msgs, maxChars = 250)
        assertEquals("SYS", r.first().content)
        assertEquals("TAIL", r.last().content)
        assertTrue(r.any { it.content.contains("пропущено") })
    }

    @Test fun capHistory_no_marker_when_nothing_dropped() {
        val msgs = listOf(msg("user", "коротко"), msg("assistant", "тоже коротко"))
        val r = capHistory(msgs, maxChars = 500)
        assertFalse(r.any { it.content.contains("пропущено") })
    }
}
