package com.garickbox.deepapk

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Сетевой слой браузерных инструментов (стадия 3): поиск DuckDuckGo (html-версия)
 * и чтение страниц с очисткой HTML. Без новых зависимостей (только HttpURLConnection).
 */
internal object WebTools {
    private const val UA = "Mozilla/5.0 (Linux; Android 14) DeepApk/1.0"
    private const val MAX_BODY_CHARS = 12_000
    private const val MAX_RESULTS = 8

    private data class SearchResult(val title: String, val url: String, val snippet: String)

    fun search(query: String): String {
        val q = query.trim()
        if (q.isEmpty()) return "[WEB ERROR] Пустой поисковый запрос"
        return try {
            val url = "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(q, "UTF-8")
            val html = fetchText(url) ?: return "[WEB ERROR] Поиск не дал результата (сеть недоступна)"
            val results = parseSearchResults(html)
            if (results.isEmpty()) {
                "[WEB SEARCH] \"$q\": ничего не нашлось"
            } else {
                buildString {
                    append("[WEB SEARCH] \"").append(q).append("\":\n")
                    results.forEachIndexed { i, r ->
                        append("${i + 1}. ${r.title} — ${r.url}\n")
                        if (r.snippet.isNotBlank()) append("   ${r.snippet}\n")
                    }
                }.trim()
            }
        } catch (e: Exception) {
            "[WEB ERROR] Поиск: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    fun readUrl(rawUrl: String): String {
        val url = rawUrl.trim()
        if (!WebToolsPolicy.isHttpUrl(url)) return "[WEB ERROR] Нужен http(s) URL: $url"
        return try {
            val page = fetchText(url) ?: return "[WEB ERROR] Не удалось загрузить: $url"
            val text = WebToolsPolicy.htmlToText(page)
            val capped = if (text.length > MAX_BODY_CHARS) text.take(MAX_BODY_CHARS) + "\n…[обрезано]" else text
            "[WEB READ] $url\n\n$capped"
        } catch (e: Exception) {
            "[WEB ERROR] Чтение $url: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun fetchText(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept-Encoding", "identity")
            setRequestProperty("Accept", "text/html, text/plain, */*")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun parseSearchResults(html: String): List<SearchResult> {
        val snippetRe = Regex("""result__snippet[^>]*>([\s\S]*?)<""")
        val snippets = snippetRe.findAll(html)
            .map { WebToolsPolicy.htmlToText(it.groupValues[1]).replace("\n", " ").trim() }
            .toList()
        val anchorRe = Regex("""<a\b([^>]*)>([\s\S]*?)</a>""")
        val out = mutableListOf<SearchResult>()
        for ((idx, m) in anchorRe.findAll(html).withIndex()) {
            val attrs = m.groupValues[1]
            if (!attrs.contains("result__a")) continue
            val href = Regex("""href="([^"]*)"""").find(attrs)?.groupValues?.getOrNull(1) ?: continue
            val url = decodeResultUrl(href) ?: continue
            val title = WebToolsPolicy.htmlToText(m.groupValues[2]).replace("\n", " ").trim()
            if (title.isBlank()) continue
            out.add(SearchResult(title, url, snippets.getOrNull(out.size).orEmpty().take(300)))
            if (out.size >= MAX_RESULTS) break
        }
        return out
    }

    private fun decodeResultUrl(href: String): String? {
        if (href.startsWith("http://") || href.startsWith("https://")) return href
        if (!href.contains("uddg=")) return null
        val raw = href.substringAfter("uddg=").substringBefore("&")
        if (raw.isBlank()) return null
        return try {
            URLDecoder.decode(raw, "UTF-8")
        } catch (_: Exception) {
            raw
        }
    }
}
