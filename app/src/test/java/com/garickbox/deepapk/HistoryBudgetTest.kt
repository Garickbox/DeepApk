package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class HistoryBudgetTest {

    @Test
    fun budget_default_when_unknown_context() {
        assertEquals(MAX_HISTORY_CHARS, resolveHistoryBudgetChars(null, systemChars = 10_000))
        assertEquals(MAX_HISTORY_CHARS, resolveHistoryBudgetChars(0L, systemChars = 10_000))
    }

    @Test
    fun budget_128k_tokens_formula() {
        // ctxChars = 128_000*2 = 256_000; reserve = min(32_768*2, 32_768) = 32_768; safety = 25_600
        // бюджет = 256_000 - 10_000 - 32_768 - 25_600 = 187_632
        val b = resolveHistoryBudgetChars(128_000L, systemChars = 10_000, maxOutputTokens = 32_768)
        assertEquals(187_632, b)
        assertTrue(b < MAX_HISTORY_CHARS)
    }

    @Test
    fun budget_never_below_floor() {
        assertEquals(32_000, resolveHistoryBudgetChars(20_000L, systemChars = 30_000, maxOutputTokens = 32_768))
    }

    @Test
    fun budget_never_above_ceiling() {
        assertEquals(1_000_000, resolveHistoryBudgetChars(10_000_000L, systemChars = 0, maxOutputTokens = 32_768))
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

    @Test
    fun loop_guard_ignores_different_ranges_of_same_file() {
        val r1 = "<fs_read path=\"A.kt\" start=\"1\" end=\"180\"/>"
        val r2 = "<fs_read path=\"A.kt\" start=\"181\" end=\"360\"/>"
        val r3 = "<fs_read path=\"A.kt\" start=\"361\" end=\"540\"/>"
        val msgs = listOf(
            Message(role = "assistant", content = r1),
            Message(role = "assistant", content = r2),
            Message(role = "assistant", content = r3)
        )
        assertNull(detectRepeatedToolLoop(msgs))
    }
}
