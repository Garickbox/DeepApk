package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class ContextBreakdownTest {

    private fun snapshot(
        system: Int = 0,
        dynamic: Int = 0,
        history: Int = 0,
        attachments: Int = 0,
        budget: Int = 0
    ) = FleetContextSnapshot(
        systemChars = system,
        dynamicChars = dynamic,
        historyChars = history,
        attachmentsChars = attachments,
        historyBudgetChars = budget
    )

    @Test
    fun percents_of_budget() {
        val b = AgentFleet.contextBreakdown(
            snapshot(system = 100, dynamic = 50, history = 600, attachments = 50, budget = 1000)
        )
        assertNotNull(b)
        b!!
        assertEquals(1000, b.budgetChars)
        assertEquals(10, b.systemPercent)
        assertEquals(5, b.dynamicPercent)
        assertEquals(60, b.historyPercent)
        assertEquals(5, b.attachmentsPercent)
        assertEquals(80, b.totalPercent)
    }

    @Test
    fun no_budget_no_breakdown() {
        assertNull(AgentFleet.contextBreakdown(snapshot(system = 10, history = 20, budget = 0)))
        assertNull(AgentFleet.contextBreakdown(snapshot(system = 10, history = 20, budget = -5)))
    }

    @Test
    fun total_can_exceed_100_and_rounds_down() {
        val over = AgentFleet.contextBreakdown(snapshot(system = 5000, budget = 1000))
        assertEquals(500, over!!.systemPercent)
        assertEquals(500, over.totalPercent)

        val rounded = AgentFleet.contextBreakdown(snapshot(history = 333, budget = 1000))
        assertEquals(33, rounded!!.historyPercent)
        assertEquals(33, rounded.totalPercent)
    }

    @Test
    fun zero_parts_zero_percents() {
        val b = AgentFleet.contextBreakdown(snapshot(budget = 10_000))
        assertNotNull(b)
        assertEquals(0, b!!.totalPercent)
        assertEquals(0, b.historyPercent)
    }
}
