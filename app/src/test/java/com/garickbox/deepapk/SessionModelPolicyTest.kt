package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class SessionModelPolicyTest {

    private val base = AppSettings(provider = "deepseek", model = "deepseek-flash", thinkingEnabled = true)

    @Test
    fun effective_model_override_wins_over_global() {
        assertEquals("deepseek-reasoner", SessionModelPolicy.effectiveModel(base, "deepseek-reasoner"))
        assertEquals("deepseek-flash", SessionModelPolicy.effectiveModel(base, null))
        assertEquals("deepseek-flash", SessionModelPolicy.effectiveModel(base, ""))
        assertEquals("deepseek-flash", SessionModelPolicy.effectiveModel(base, "   "))
        assertEquals("deepseek-reasoner", SessionModelPolicy.effectiveModel(base, " deepseek-reasoner "))
    }

    @Test
    fun effective_thinking_override_wins_over_global() {
        assertTrue(SessionModelPolicy.effectiveThinking(base, null))
        assertFalse(SessionModelPolicy.effectiveThinking(base, false))
        assertTrue(SessionModelPolicy.effectiveThinking(base.copy(thinkingEnabled = false), true))
        assertFalse(SessionModelPolicy.effectiveThinking(base.copy(thinkingEnabled = false), null))
    }

    @Test
    fun effective_settings_applies_both_overrides() {
        val eff = SessionModelPolicy.effectiveSettings(base, "deepseek-reasoner", false)
        assertEquals("deepseek-reasoner", eff.activeModelLabel())
        assertFalse(eff.thinkingEnabled)
        // Глобальные настройки не тронуты
        assertEquals("deepseek-flash", base.activeModelLabel())
        assertTrue(base.thinkingEnabled)
    }

    @Test
    fun effective_settings_blank_overrides_keep_global() {
        val eff = SessionModelPolicy.effectiveSettings(base, "", null)
        assertEquals("deepseek-flash", eff.activeModelLabel())
        assertTrue(eff.thinkingEnabled)
    }

    @Test
    fun effective_settings_custom_provider_override() {
        val custom = AppSettings(provider = "custom", customModel = "m1", thinkingEnabled = false)
        val eff = SessionModelPolicy.effectiveSettings(custom, "m2", true)
        assertEquals("m2", eff.activeModelLabel())
        assertTrue(eff.thinkingEnabled)
        assertEquals("m1", custom.activeModelLabel())
    }
}
