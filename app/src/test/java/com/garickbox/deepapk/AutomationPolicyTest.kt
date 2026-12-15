package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class AutomationPolicyTest {

    private fun task(
        interval: Int = 60,
        enabled: Boolean = true,
        createdAt: Long = 1_000L,
        lastRunAt: Long = 0L
    ) = ScheduledTask(
        id = "42",
        title = "Ежечасный отчёт",
        prompt = "Собери сводку",
        intervalMinutes = interval,
        enabled = enabled,
        createdAtMs = createdAt,
        lastRunAtMs = lastRunAt
    )

    @Test
    fun next_run_from_created_then_from_last_run() {
        assertEquals(1_000L + 3_600_000L, AutomationPolicy.nextRunAtMs(task(), nowMs = 2_000L))
        assertEquals(
            10_000L + 3_600_000L,
            AutomationPolicy.nextRunAtMs(task(lastRunAt = 10_000L), nowMs = 20_000L)
        )
    }

    @Test
    fun due_boundaries() {
        val t = task()
        assertFalse(AutomationPolicy.isDue(t, nowMs = 1_000L + 3_599_999L))
        assertTrue(AutomationPolicy.isDue(t, nowMs = 1_000L + 3_600_000L))
        assertTrue(AutomationPolicy.isDue(t, nowMs = 1_000L + 7_200_000L))
    }

    @Test
    fun disabled_or_bad_interval_never_due() {
        assertFalse(AutomationPolicy.isDue(task(enabled = false), nowMs = 10_000_000L))
        assertFalse(AutomationPolicy.isDue(task(interval = 0), nowMs = 10_000_000L))
    }

    @Test
    fun marked_run_updates_last_and_next() {
        val marked = AutomationPolicy.markedRun(task(), nowMs = 5_000_000L)
        assertEquals(5_000_000L, marked.lastRunAtMs)
        assertEquals(5_000_000L + 3_600_000L, AutomationPolicy.nextRunAtMs(marked, nowMs = 0L))
        assertFalse(AutomationPolicy.isDue(marked, nowMs = 5_000_000L + 1_000L))
    }

    @Test
    fun automation_message_marker() {
        val m = AutomationPolicy.automationMessage(task())
        assertTrue(m.startsWith("[AUTO-TASK:42]"))
        assertTrue(m.contains("Собери сводку"))
        assertTrue(AutomationPolicy.isAutomationMessage(m))
        assertFalse(AutomationPolicy.isAutomationMessage("обычное сообщение"))
        assertFalse(AutomationPolicy.isAutomationMessage(""))
    }

    @Test
    fun parse_interval_minutes() {
        assertEquals(60, AutomationPolicy.parseIntervalMinutes("60"))
        assertEquals(15, AutomationPolicy.parseIntervalMinutes(" 15 "))
        assertNull(AutomationPolicy.parseIntervalMinutes("0"))
        assertNull(AutomationPolicy.parseIntervalMinutes("-5"))
        assertNull(AutomationPolicy.parseIntervalMinutes("abc"))
        assertNull(AutomationPolicy.parseIntervalMinutes(""))
    }
}
