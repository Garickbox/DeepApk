package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class OnboardingPolicyTest {

    @Test
    fun needs_onboarding_without_key_except_kilo() {
        assertTrue(OnboardingPolicy.needsOnboarding(AppSettings()))
        assertTrue(OnboardingPolicy.needsOnboarding(AppSettings(provider = "deepseek")))
        assertFalse(OnboardingPolicy.needsOnboarding(AppSettings(provider = "kilo")))
        assertFalse(OnboardingPolicy.needsOnboarding(AppSettings(provider = "deepseek", apiKey = "sk-1")))
        assertFalse(OnboardingPolicy.needsOnboarding(AppSettings(provider = "custom", customApiKey = "sk-2")))
    }

    @Test
    fun key_required_only_for_keyed_providers() {
        assertFalse(OnboardingPolicy.keyRequired("kilo"))
        assertTrue(OnboardingPolicy.keyRequired("deepseek"))
        assertTrue(OnboardingPolicy.keyRequired("custom"))
        assertTrue(OnboardingPolicy.keyRequired("gemini"))
    }

    @Test
    fun can_finish_gating() {
        assertFalse(OnboardingPolicy.canFinish("deepseek", ""))
        assertFalse(OnboardingPolicy.canFinish("deepseek", "   "))
        assertTrue(OnboardingPolicy.canFinish("deepseek", " sk-1 "))
        assertTrue(OnboardingPolicy.canFinish("kilo", ""))
        assertTrue(OnboardingPolicy.canFinish("kilo", "key"))
    }

    @Test
    fun apply_to_sets_provider_key_and_model() {
        val next = OnboardingPolicy.applyTo(AppSettings(), "deepseek", "deepseek-reasoner", " sk-x ")
        assertEquals("deepseek", next.provider)
        assertEquals("sk-x", next.apiKey)
        assertEquals("deepseek-reasoner", next.activeModelLabel())
        assertFalse(OnboardingPolicy.needsOnboarding(next))
    }

    @Test
    fun apply_to_custom_writes_custom_key_field_only() {
        val next = OnboardingPolicy.applyTo(AppSettings(), "custom", null, "proxy-key")
        assertEquals("custom", next.provider)
        assertEquals("proxy-key", next.customApiKey)
        assertEquals("", next.apiKey)
        // модель не выбрана — дефолтная customModel сохраняется
        assertEquals("deepseek/deepseek-v4.1-flash-1017", next.activeModelLabel())
    }

    @Test
    fun apply_to_kilo_blank_key_and_model_keeps_defaults() {
        val next = OnboardingPolicy.applyTo(AppSettings(), "kilo", "", "  ")
        assertEquals("kilo", next.provider)
        assertEquals("", next.kiloApiKey)
        assertEquals("kilo-auto/free", next.activeModelLabel())
    }
}
