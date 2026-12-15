package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class HistoryBudgetTest {

    @Test
    fun budget_default_when_unknown_context() {
        assertEquals(MAX_HISTORY_CHARS, resolveHistoryBudgetChars(null, systemChars = 10_000))
        assertEquals(MAX_HISTORY_CHARS, resolveHistoryBudgetChars(0, systemChars = 10_000))
    }

    @Test
    fun budget_shrinks_for_small_context() {
        val b = resolveHistoryBudgetChars(128_000, systemChars = 10_000)
        assertEquals(72_432, b)
        assertTrue(b < MAX_HISTORY_CHARS)
    }

    @Test
    fun budget_never_below_floor() {
        assertEquals(32_000, resolveHistoryBudgetChars(40_000, systemChars = 30_000))
    }

    @Test
    fun loop_guard_detects_repeated_same_call() {
        val read = "Смотрю файл\n<fs_read path=\"app/src/main/java/com/garickbox/deepapk/ChatScreen.kt\" start=\"1\" end=\"180\"/>"
        val msgs = listOf(
            Message(role = "assistant", content = read),
            Message(role = "assistant", content = read),
            Message(role = "assistant", content = read)
        )
        assertNotNull(detectRepeatedToolLoop(msgs))
    }

    @Test
    fun loop_guard_ignores_different_calls() {
        val msgs = listOf(
            Message(role = "assistant", content = "<fs_read path=\"A.kt\"/>"),
            Message(role = "assistant", content = "<fs_read path=\"B.kt\"/>"),
            Message(role = "assistant", content = "<fs_grep pattern=\"x\" path=\"app/src\"/>")
        )
        assertNull(detectRepeatedToolLoop(msgs))
    }
}