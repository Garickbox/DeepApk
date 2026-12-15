package com.garickbox.deepapk

/** Вызов браузерного инструмента из текста ответа модели (стадия 3). */
internal sealed class WebToolCall {
    data class Search(val query: String) : WebToolCall()
    data class Read(val url: String) : WebToolCall()
}

/**
 * Браузерные инструменты агента: теги <web_search query="…"/> и <web_read url="…"/>
 * для всех провайдеров (в дополнение к нативному web_search у DeepSeek/Gemini).
 * Чистый парсинг/текст без Android API; сеть — WebTools.
 */
internal object WebToolsPolicy {

    private fun attrValue(tagBody: String, name: String): String? {
        val dq = Regex("""$name\s*=\s*"([^"]*)"""").find(tagBody)
        if (dq != null) return dq.groupValues[1].trim().takeIf { it.isNotBlank() }
        val sq = Regex("""$name\s*=\s*'([^']*)'""").find(tagBody)
        return sq?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun extractWebCalls(content: String): List<WebToolCall> {
        val calls = mutableListOf<Pair<Int, WebToolCall>>()
        Regex("""<web_search\b([^>]*)>""").findAll(content).forEach { m ->
            attrValue(m.groupValues[1], "query")?.let { calls.add(m.range.first to WebToolCall.Search(it)) }
        }
        Regex("""<web_read\b([^>]*)>""").findAll(content).forEach { m ->
            attrValue(m.groupValues[1], "url")?.let { calls.add(m.range.first to WebToolCall.Read(it)) }
        }
        return calls.sortedBy { it.first }.map { it.second }
    }

    fun stripWebTags(content: String, replacement: String = ""): String {
        var s = Regex("""<web_search\b[^>]*/\s*>""").replace(content, replacement)
        s = Regex("""<web_search\b[^>]*>[\s\S]*?</web_search>""").replace(s, replacement)
        s = Regex("""<web_read\b[^>]*/\s*>""").replace(s, replacement)
        s = Regex("""<web_read\b[^>]*>[\s\S]*?</web_read>""").replace(s, replacement)
        return s
    }

    fun isHttpUrl(url: String): Boolean {
        val u = url.trim().lowercase()
        return u.startsWith("http://") || u.startsWith("https://")
    }

    fun htmlToText(html: String): String {
        var s = html
        s = Regex("(?is)<script[\\s\\S]*?</script>").replace(s, " ")
        s = Regex("(?is)<style[\\s\\S]*?</style>").replace(s, " ")
        s = Regex("(?i)<br[^>]*>").replace(s, "\n")
        s = Regex("(?i)</(p|div|li|tr|h[1-6])\\s*>").replace(s, "\n")
        s = Regex("<[^>]+>").replace(s, " ")
        s = decodeBasicEntities(s)
        s = s.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        return Regex("\n{3,}").replace(s, "\n\n").trim()
    }

    fun decodeBasicEntities(text: String): String {
        var s = text
        s = s.replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
        s = Regex("&#(\\d+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.let { it.toChar().toString() } ?: m.value
        }
        return s
    }
}
