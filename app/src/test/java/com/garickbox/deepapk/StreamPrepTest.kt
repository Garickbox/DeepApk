package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class StreamPrepTest {

    private fun msg(role: String, content: String, images: List<MessageImage> = emptyList()) =
        Message(role = role, content = content, images = images)

    // --- P1: динамический хвост ---

    @Test
    fun extra_global_prompt_empty_when_default() {
        assertEquals("", StreamPrep.extraGlobalPrompt("  ДЕФОЛТ  ", "ДЕФОЛТ"))
        assertEquals("", StreamPrep.extraGlobalPrompt("", "ДЕФОЛТ"))
        assertEquals("мой промпт", StreamPrep.extraGlobalPrompt("  мой промпт ", "ДЕФОЛТ"))
    }

    @Test
    fun write_confirm_note_only_when_enabled_and_nonblank() {
        assertEquals("SAF", StreamPrep.withWriteConfirmNote("SAF", writeConfirm = false))
        assertEquals("", StreamPrep.withWriteConfirmNote("", writeConfirm = true))
        val noted = StreamPrep.withWriteConfirmNote("SAF", writeConfirm = true)
        assertTrue(noted.startsWith("SAF\nРЕЖИМ ПОДТВЕРЖДЕНИЯ ПРАВОК:"))
        assertTrue(noted.contains("«Применить»"))
    }

    @Test
    fun combined_dynamic_extra_filters_blanks() {
        assertEquals("", StreamPrep.combinedDynamicExtra("", ""))
        assertEquals("A", StreamPrep.combinedDynamicExtra("A", ""))
        assertEquals("B", StreamPrep.combinedDynamicExtra(" ", "B"))
        assertEquals("A\n\nB", StreamPrep.combinedDynamicExtra("A", "B"))
    }

    @Test
    fun request_history_continuation_drops_trailing_assistant() {
        val slice = listOf(msg("user", "q"), msg("assistant", "a1"))
        assertEquals(listOf("q"), StreamPrep.requestHistory(slice, "", continuation = true).map { it.content })
        assertEquals(2, StreamPrep.requestHistory(slice, "", continuation = false).size)
        assertEquals(listOf("q"), StreamPrep.requestHistory(listOf(msg("user", "q")), "", continuation = true).map { it.content })
        assertEquals(0, StreamPrep.requestHistory(emptyList(), "", continuation = true).size)
    }

    @Test
    fun request_history_appends_dynamic_tail_as_last_user_message() {
        val slice = listOf(msg("user", "q"), msg("assistant", "a1"))
        val nonCont = StreamPrep.requestHistory(slice, "хвост", continuation = false)
        assertEquals(3, nonCont.size)
        assertEquals("user", nonCont.last().role)
        assertEquals(
            "[Служебные подсказки текущего хода — не повторяй их дословно пользователю]\nхвост",
            nonCont.last().content
        )
        val cont = StreamPrep.requestHistory(slice, "хвост", continuation = true)
        assertEquals(2, cont.size)
        assertEquals("q", cont.first().content)
        assertEquals("user", cont.last().role)
    }

    // --- P3: авто-компакция ---

    @Test
    fun compaction_stale_only_when_rolled_back_before_covered() {
        assertFalse(StreamPrep.compactionStale(5, null))
        assertTrue(StreamPrep.compactionStale(5, 4))
        assertFalse(StreamPrep.compactionStale(4, 4))
        assertFalse(StreamPrep.compactionStale(4, 5))
        assertFalse(StreamPrep.compactionStale(0, 0))
    }

    @Test
    fun base_history_with_and_without_summary() {
        val raw = listOf(msg("user", "1"), msg("assistant", "2"), msg("user", "3"), msg("assistant", "4"))
        assertEquals(raw, StreamPrep.baseHistory(raw, "", compactionCoveredCount = 2))

        val withSummary = StreamPrep.baseHistory(raw, "итог", compactionCoveredCount = 2)
        assertEquals(3, withSummary.size)
        assertTrue(withSummary.first().content.startsWith(ContextHygiene.COMPACTION_PREFIX))
        assertTrue(withSummary.first().content.contains("итог"))
        assertEquals(listOf("3", "4"), withSummary.drop(1).map { it.content })

        assertEquals(1, StreamPrep.baseHistory(raw, "итог", compactionCoveredCount = 99).size)
        assertEquals(5, StreamPrep.baseHistory(raw, "итог", compactionCoveredCount = -3).size)
    }

    @Test
    fun compaction_plan_null_below_threshold() {
        val msgs = (1..4).map { msg("user", "x".repeat(100)) }
        assertNull(StreamPrep.compactionPlan(msgs, historyBudget = 1000, compactionSummary = ""))
    }

    @Test
    fun compaction_plan_tail55_transcript_and_covered() {
        val msgs = listOf(
            msg("user", "меткаA-" + "x".repeat(300)),
            msg("assistant", "меткаB-" + "x".repeat(300)),
            msg("user", "меткаC-" + "x".repeat(300)),
            msg("assistant", "меткаD-" + "x".repeat(300))
        )
        val plan = StreamPrep.compactionPlan(msgs, historyBudget = 1000, compactionSummary = "")
        assertNotNull(plan)
        plan!!
        assertEquals(1, plan.tail.size)
        assertTrue(plan.tail.last().content.startsWith("меткаD-"))
        assertTrue(plan.transcript.contains("меткаA-"))
        assertTrue(plan.transcript.contains("меткаB-"))
        assertTrue(plan.transcript.contains("меткаC-"))
        assertFalse(plan.transcript.contains("меткаD-"))
        assertEquals(3, plan.coveredCount(rawHistorySize = 4))
        assertEquals(0, plan.coveredCount(rawHistorySize = 0))

        val compacted = plan.compactedHistory("новый итог")
        assertEquals(2, compacted.size)
        assertTrue(compacted.first().content.startsWith(ContextHygiene.COMPACTION_PREFIX))
        assertTrue(compacted.first().content.contains("новый итог"))
        assertEquals(msgs.last().content, compacted.last().content)
    }

    @Test
    fun compaction_plan_strips_leading_summary_from_transcript() {
        val msgs = listOf(
            ContextHygiene.makeSummaryMessage("ДАВНИЙИТОГ"),
            msg("user", "метка1-" + "y".repeat(300)),
            msg("assistant", "метка2-" + "y".repeat(300)),
            msg("user", "метка3-" + "y".repeat(300))
        )
        val plan = StreamPrep.compactionPlan(msgs, historyBudget = 1000, compactionSummary = "")
        assertNotNull(plan)
        assertFalse(plan!!.transcript.contains("ДАВНИЙИТОГ"))
        assertTrue(plan.transcript.contains("метка1-"))
        assertTrue(plan.transcript.contains("метка2-"))
        assertFalse(plan.transcript.contains("метка3-"))
    }

    @Test
    fun compaction_plan_prepends_previous_summary() {
        val msgs = listOf(
            msg("user", "меткаA-" + "x".repeat(300)),
            msg("assistant", "меткаB-" + "x".repeat(300)),
            msg("user", "меткаC-" + "x".repeat(300)),
            msg("assistant", "меткаD-" + "x".repeat(300))
        )
        val plan = StreamPrep.compactionPlan(msgs, historyBudget = 1000, compactionSummary = "РАНЕЕСЖАТОЕ")
        assertNotNull(plan)
        assertTrue(plan!!.transcript.contains("user: РАНЕЕСЖАТОЕ"))
        assertTrue(plan.transcript.contains("меткаA-"))
    }

    @Test
    fun compaction_plan_force_below_threshold() {
        val msgs = listOf(
            msg("user", "меткаA-" + "x".repeat(300)),
            msg("assistant", "меткаB-" + "x".repeat(300)),
            msg("user", "меткаC-" + "x".repeat(300)),
            msg("assistant", "меткаD-" + "x".repeat(300))
        )
        // 1200 симв. при бюджете 2000 — порог 90% не превышен (1800)
        assertNull(StreamPrep.compactionPlan(msgs, historyBudget = 2000, compactionSummary = ""))
        val plan = StreamPrep.compactionPlan(msgs, historyBudget = 2000, compactionSummary = "", force = true)
        assertNotNull(plan)
        assertTrue(plan!!.transcript.contains("меткаA-"))
        assertEquals(1, plan.coveredCount(rawHistorySize = 4))
    }

    @Test
    fun compaction_plan_null_when_transcript_blank() {
        val msgs = listOf(msg("user", ""), msg("assistant", "x".repeat(1000)))
        assertNull(StreamPrep.compactionPlan(msgs, historyBudget = 1000, compactionSummary = ""))
    }

    // --- Fleet-снапшот ---

    @Test
    fun fleet_snapshot_sums_chars_and_images() {
        val img = MessageImage(base64 = "AAAA", mime = "image/png")
        val slice = listOf(
            msg("user", "abc", images = listOf(img)),
            msg("assistant", "defg")
        )
        val snap = StreamPrep.fleetSnapshot(
            staticSystemChars = 10,
            combinedExtraChars = 5,
            historySlice = slice,
            prevUsage = "usage-1"
        )
        assertEquals(10, snap.systemChars)
        assertEquals(5, snap.dynamicChars)
        assertEquals(7, snap.historyChars)
        assertEquals(img.toString().length, snap.attachmentsChars)
        assertEquals("usage-1", snap.usage)
        assertEquals(10 + 5 + 7 + img.toString().length, snap.totalChars)
    }
}
