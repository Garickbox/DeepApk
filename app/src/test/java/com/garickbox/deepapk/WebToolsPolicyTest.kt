package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class WebToolsPolicyTest {

    @Test
    fun extract_calls_in_document_order() {
        val content = "Сначала <web_read url=\"https://example.com/a\"/> потом <web_search query=\"новости\"/> и ещё <web_search query='второй запрос'/>"
        val calls = WebToolsPolicy.extractWebCalls(content)
        assertEquals(3, calls.size)
        assertEquals(WebToolCall.Read("https://example.com/a"), calls[0])
        assertEquals(WebToolCall.Search("новости"), calls[1])
        assertEquals(WebToolCall.Search("второй запрос"), calls[2])
    }

    @Test
    fun extract_ignores_calls_without_required_attr() {
        assertTrue(WebToolsPolicy.extractWebCalls("нет тегов").isEmpty())
        assertTrue(WebToolsPolicy.extractWebCalls("<web_search/>").isEmpty())
        assertTrue(WebToolsPolicy.extractWebCalls("<web_search query=\"\"/>").isEmpty())
        assertTrue(WebToolsPolicy.extractWebCalls("<web_read/>").isEmpty())
        assertTrue(WebToolsPolicy.extractWebCalls("<web_other query=\"x\"/>").isEmpty())
    }

    @Test
    fun strip_removes_selfclosing_and_paired_tags() {
        val content = "A <web_search query=\"q\"/> B <web_read url=\"https://x\">inner</web_read> C"
        val stripped = WebToolsPolicy.stripWebTags(content, "")
        assertFalse(stripped.contains("web_search"))
        assertFalse(stripped.contains("web_read"))
        assertFalse(stripped.contains("inner"))
        assertTrue(stripped.contains("A"))
        assertTrue(stripped.contains("C"))
    }

    @Test
    fun strip_with_replacement_marker() {
        val stripped = WebToolsPolicy.stripWebTags("x <web_search query=\"q\"/> y", "[web]")
        assertEquals("x [web] y", stripped)
    }

    @Test
    fun http_url_check() {
        assertTrue(WebToolsPolicy.isHttpUrl("https://example.com"))
        assertTrue(WebToolsPolicy.isHttpUrl(" http://a.b/c "))
        assertFalse(WebToolsPolicy.isHttpUrl("ftp://example.com"))
        assertFalse(WebToolsPolicy.isHttpUrl("example.com"))
        assertFalse(WebToolsPolicy.isHttpUrl(""))
    }

    @Test
    fun html_to_text_basic() {
        val html = "<html><head><style>body{color:red}</style><script>evil()</script></head>" +
            "<body><h1>Заголовок</h1><p>Первый &amp; второй</p><p>Третий<br>строка &#1074; тексте</p></body></html>"
        val text = WebToolsPolicy.htmlToText(html)
        assertTrue(text.contains("Заголовок"))
        assertTrue(text.contains("Первый & второй"))
        assertTrue(text.contains("Третий"))
        assertTrue(text.contains("в тексте"))
        assertFalse(text.contains("evil"))
        assertFalse(text.contains("color:red"))
        assertFalse(text.contains("<p>"))
    }

    @Test
    fun decode_basic_entities() {
        assertEquals("<a> & \"q\" 'x'", WebToolsPolicy.decodeBasicEntities("&lt;a&gt; &amp; &quot;q&quot; &apos;x&apos;"))
        assertEquals("текст", WebToolsPolicy.decodeBasicEntities("текст"))
    }
}
