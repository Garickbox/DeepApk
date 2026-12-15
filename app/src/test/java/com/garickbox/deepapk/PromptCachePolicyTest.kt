package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class PromptCachePolicyTest {

    @Test
    fun supports_only_openai_and_openrouter() {
        assertTrue(PromptCachePolicy.supportsKey("https://api.openai.com/v1/chat/completions"))
        assertTrue(PromptCachePolicy.supportsKey("https://openrouter.ai/api/v1"))
        assertTrue(PromptCachePolicy.supportsKey("openrouter.ai/api"))
        assertFalse(PromptCachePolicy.supportsKey("https://api.deepseek.com/chat/completions"))
        assertFalse(PromptCachePolicy.supportsKey("https://ai-gateway.kilo.ai/api/v1/chat/completions"))
        assertFalse(PromptCachePolicy.supportsKey("https://api.proxyapi.ru/v1/chat/completions"))
        assertFalse(PromptCachePolicy.supportsKey(""))
    }

    @Test
    fun host_extraction_ignores_port_and_case() {
        assertEquals("openrouter.ai", PromptCachePolicy.hostOf("https://OpenRouter.AI:443/api/v1"))
        assertEquals("api.openai.com", PromptCachePolicy.hostOf("api.openai.com/v1?x=1"))
    }

    @Test
    fun cache_key_trimmed_and_blank_session_rejected() {
        assertEquals("sess-1", PromptCachePolicy.cacheKeyFor("https://openrouter.ai/api", "  sess-1  "))
        assertNull(PromptCachePolicy.cacheKeyFor("https://openrouter.ai/api", "   "))
        assertNull(PromptCachePolicy.cacheKeyFor("https://api.deepseek.com", "sess-1"))
        val long = PromptCachePolicy.cacheKeyFor("https://api.openai.com/v1", "s".repeat(100))
        assertEquals(64, long?.length)
    }
}
