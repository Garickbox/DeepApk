package com.garickbox.deepapk

/**
 * Ключ prompt-cache для OpenAI/OpenRouter (P1).
 * Адаптировано из Aether (MIT, Copyright (c) 2026 Sanuu7): llm/PromptCachePolicy.kt —
 * только политика «поддерживаемые хосты + обрезка ключа до 64 символов».
 * DeepSeek и Kilo-гейтвей этого поля не принимают: там работает автоматический prefix-cache,
 * поэтому ключ добавляется строго для api.openai.com и openrouter.ai.
 */
internal object PromptCachePolicy {
    private val HOSTS = setOf("api.openai.com", "openrouter.ai")
    const val MAX_KEY_CHARS = 64

    fun supportsKey(baseUrl: String): Boolean = hostOf(baseUrl) in HOSTS

    fun cacheKeyFor(baseUrl: String, sessionId: String): String? {
        val sid = sessionId.trim()
        if (sid.isEmpty() || !supportsKey(baseUrl)) return null
        return sid.take(MAX_KEY_CHARS)
    }

    internal fun hostOf(url: String): String {
        val noScheme = url.substringAfter("://", url)
        val hostEnd = noScheme.indexOfFirst { it == '/' || it == ':' || it == '?' || it == '#' }
        val host = if (hostEnd >= 0) noScheme.substring(0, hostEnd) else noScheme
        return host.trim().lowercase()
    }
}
