package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class SteeringQueueTest {

    @Test
    fun split_and_join_roundtrip() {
        val queued = "первое уточнение\n---\nвторое уточнение"
        assertEquals(listOf("первое уточнение", "второе уточнение"), SteeringQueue.splitEntries(queued))
        assertEquals(queued, SteeringQueue.joinEntries(SteeringQueue.splitEntries(queued)))
        assertEquals(2, SteeringQueue.count(queued))
    }

    @Test
    fun blank_queue_has_no_entries() {
        assertTrue(SteeringQueue.splitEntries("").isEmpty())
        assertTrue(SteeringQueue.splitEntries("   ").isEmpty())
        assertEquals(0, SteeringQueue.count(""))
        assertEquals("", SteeringQueue.joinEntries(emptyList()))
    }

    @Test
    fun enqueue_appends_trimmed_and_ignores_blank() {
        assertEquals("a", SteeringQueue.enqueue("", " a "))
        assertEquals("a\n---\nb", SteeringQueue.enqueue("a", "b"))
        assertEquals("a", SteeringQueue.enqueue("a", "   "))
        assertEquals("a\n---\nb", SteeringQueue.enqueue("a\n---\n", "b"))
    }

    @Test
    fun remove_at_bounds_and_middle() {
        val queued = "a\n---\nb\n---\nc"
        assertEquals("b\n---\nc", SteeringQueue.removeAt(queued, 0))
        assertEquals("a\n---\nc", SteeringQueue.removeAt(queued, 1))
        assertEquals("a\n---\nb", SteeringQueue.removeAt(queued, 2))
        assertEquals(queued, SteeringQueue.removeAt(queued, 5))
        assertEquals(queued, SteeringQueue.removeAt(queued, -1))
        assertEquals("", SteeringQueue.removeAt("only", 0))
    }

    @Test
    fun preview_collapses_whitespace_and_truncates() {
        assertEquals("коротко", SteeringQueue.previewOf("коротко"))
        assertEquals("a b c", SteeringQueue.previewOf("a\n  b\t c"))
        val long = SteeringQueue.previewOf("x".repeat(100))
        assertEquals(61, long.length)
        assertTrue(long.endsWith("…"))
    }

    @Test
    fun legacy_single_string_compatible() {
        // Прежняя склейка одной строкой без разделителя остаётся одной записью
        assertEquals(listOf("просто текст"), SteeringQueue.splitEntries("просто текст"))
        assertEquals("просто текст", SteeringQueue.enqueue("", "просто текст"))
    }
}
