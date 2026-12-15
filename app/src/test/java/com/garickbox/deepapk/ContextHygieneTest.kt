package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class ContextHygieneTest {

    private fun msg(role: String, content: String) = Message(role = role, content = content)

    @Test
    fun slice_from_last_summary_cuts_before_it() {
        val summary = ContextHygiene.makeSummaryMessage("итог раннего диалога")
        val msgs = listOf(
            msg("user", "старое 1"),
            msg("assistant", "старое 2"),
            summary,
            msg("user", "новое"),
            msg("assistant", "ответ")
        )
        val sliced = ContextHygiene.sliceFromLastSummary(msgs)
        assertEquals(3, sliced.size)
        assertEquals(summary.content, sliced.first().content)
        assertEquals("новое", sliced[1].content)
    }

    @Test
    fun slice_without_summary_returns_all() {
        val msgs = listOf(msg("user", "a"), msg("assistant", "b"))
        assertEquals(msgs, ContextHygiene.sliceFromLastSummary(msgs))
    }

    @Test
    fun make_summary_message_has_prefix() {
        val m = ContextHygiene.makeSummaryMessage("  факты и решения  ")
        assertTrue(m.content.startsWith(ContextHygiene.COMPACTION_PREFIX))
        assertTrue(m.content.contains("факты и решения"))
    }

    @Test
    fun transcript_respects_limit_and_includes_roles() {
        val msgs = (1..8).map { msg(if (it % 2 == 0) "assistant" else "user", "x".repeat(5_000) + " хвост-$it") }
        val t = ContextHygiene.buildCompactionTranscript(msgs)
        assertTrue("len=${t.length}", t.length <= ContextHygiene.MAX_TRANSCRIPT_CHARS)
        assertTrue(t.contains("user:"))
        assertTrue(t.contains("assistant:"))
    }

    @Test
    fun transcript_skips_blank_and_reasoning() {
        val msgs = listOf(
            Message(role = "assistant", content = "", reasoning = "секретные рассуждения"),
            msg("user", "видимый текст")
        )
        val t = ContextHygiene.buildCompactionTranscript(msgs)
        assertTrue(t.contains("видимый текст"))
        assertFalse(t.contains("секретные рассуждения"))
    }

    @Test
    fun needs_compaction_threshold() {
        assertTrue(ContextHygiene.needsCompaction(historyChars = 901, budget = 1000))
        assertFalse(ContextHygiene.needsCompaction(historyChars = 900, budget = 1000))
        assertFalse(ContextHygiene.needsCompaction(historyChars = 0, budget = 1000))
        assertFalse(ContextHygiene.needsCompaction(historyChars = 100, budget = 0))
    }

    @Test
    fun retained_tail_keeps_last_within_budget() {
        val msgs = listOf(
            msg("user", "a".repeat(100)),
            msg("assistant", "b".repeat(100)),
            msg("user", "c".repeat(100)),
            msg("assistant", "d".repeat(100))
        )
        val tail = ContextHygiene.retainedTail(msgs, budgetChars = 250)
        assertEquals(2, tail.size)
        assertEquals("d".repeat(100), tail.last().content)
        val tiny = ContextHygiene.retainedTail(msgs, budgetChars = 10)
        assertEquals(1, tiny.size)
        assertEquals("d".repeat(100), tiny.first().content)
    }
}
