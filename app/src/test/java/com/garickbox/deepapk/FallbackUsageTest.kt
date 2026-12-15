package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class FallbackUsageTest {

    @Test
    fun parses_fallback_model_from_usage() {
        assertEquals(
            "kilo-auto/free",
            AgentFleet.fallbackModelFromUsage("⚡98% · 1.2K tok · fallback: kilo-auto/free")
        )
        assertEquals(
            "z-ai/glm-5.3:free",
            AgentFleet.fallbackModelFromUsage("tok · fallback: z-ai/glm-5.3:free · ещё текст")
        )
        assertEquals("m1", AgentFleet.fallbackModelFromUsage("fallback: m1"))
    }

    @Test
    fun no_fallback_returns_null() {
        assertNull(AgentFleet.fallbackModelFromUsage("⚡98% · 1.2K tok"))
        assertNull(AgentFleet.fallbackModelFromUsage(""))
        assertNull(AgentFleet.fallbackModelFromUsage("fallback:"))
        assertNull(AgentFleet.fallbackModelFromUsage("fallback:   "))
    }

    @Test
    fun takes_last_fallback_marker() {
        assertEquals(
            "second",
            AgentFleet.fallbackModelFromUsage("fallback: first · fallback: second")
        )
    }

    private fun msg(usage: String) = Message(role = "assistant", content = "x", usage = usage)

    @Test
    fun last_fallback_model_scans_from_tail() {
        val messages = listOf(
            msg("⚡90% · fallback: old-model"),
            msg("⚡95% · 2K tok"),
            msg("⚡99% · fallback: new-model"),
            msg("⚡100% · 3K tok")
        )
        assertEquals("new-model", AgentFleet.lastFallbackModel(messages))
    }

    @Test
    fun last_fallback_model_none() {
        assertNull(AgentFleet.lastFallbackModel(emptyList()))
        assertNull(AgentFleet.lastFallbackModel(listOf(msg(""), msg("⚡50%"))))
    }
}
