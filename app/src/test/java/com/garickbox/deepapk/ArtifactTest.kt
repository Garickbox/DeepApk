package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class ArtifactTest {

    @Test
    fun extractArtifacts_single_html_fence() {
        val content = """
            Вот результат:
            ```html
            <!DOCTYPE html>
            <html>
            <head><title>Test Page</title></head>
            <body><h1>Hello World</h1></body>
            </html>
            ```
        """.trimIndent()

        val artifacts = DocxEngine.extractArtifacts(content)
        assertEquals(1, artifacts.size)
        val a = artifacts[0]
        assertEquals("Test Page", a.title)
        assertTrue(a.html.contains("<title>Test Page</title>"))
        assertTrue(a.html.contains("<h1>Hello World</h1>"))
        assertTrue(a.isComplete)
    }

    @Test
    fun extractArtifacts_html_fence_without_doctype() {
        val content = """
            Результат работы:
            ```html
            <div class="container"><p>Content here</p></div>
            ```
        """.trimIndent()

        val artifacts = DocxEngine.extractArtifacts(content)
        assertEquals(1, artifacts.size)
        val a = artifacts[0]
        assertEquals("Артефакт", a.title)
        assertTrue(a.html.contains("<!DOCTYPE html>"))
        assertTrue(a.html.contains("<div class=\"container\"><p>Content here</p></div>"))
        assertTrue(a.isComplete)
    }

    @Test
    fun extractArtifacts_multiple_html_fences() {
        val content = """
            First:
            ```html
            <html><title>First</title><body>1</body></html>
            ```
            Second:
            ```html
            <html><title>Second</title><body>2</body></html>
            ```
        """.trimIndent()

        val artifacts = DocxEngine.extractArtifacts(content)
        assertEquals(2, artifacts.size)
        assertEquals("First", artifacts[0].title)
        assertEquals("Second", artifacts[1].title)
    }

    @Test
    fun extractArtifacts_no_fences_returns_empty() {
        val content = "Just plain text without any code fences."
        val artifacts = DocxEngine.extractArtifacts(content)
        assertTrue(artifacts.isEmpty())
    }

    @Test
    fun extractArtifacts_ignores_non_html_fences() {
        val content = """
            ```kotlin
            fun main() { println("Hello") }
            ```
            ```html
            <html><title>Real</title><body>Content</body></html>
            ```
        """.trimIndent()

        val artifacts = DocxEngine.extractArtifacts(content)
        assertEquals(1, artifacts.size)
        assertEquals("Real", artifacts[0].title)
    }

    @Test
    fun extractArtifacts_case_insensitive() {
        val content = """
            ```HTML
            <html><title>Upper</title></html>
            ```
            ```htm
            <html><title>Lower</title></html>
            ```
        """.trimIndent()

        val artifacts = DocxEngine.extractArtifacts(content)
        assertEquals(2, artifacts.size)
        assertEquals("Upper", artifacts[0].title)
        assertEquals("Lower", artifacts[1].title)
    }
}
