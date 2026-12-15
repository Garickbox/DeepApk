package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class SubagentRunnerTest {

    private val open = "<sub" + "agent"
    private val close = "</" + "subagent>"

    @Test
    fun extractSubagentTasks_paired_tags() {
        val text = open + " name=\"ui\" role=\"scout\">найди кнопки" + close
        val tasks = SubagentRunner.extractSubagentTasks(text)
        assertEquals(1, tasks.size)
        assertEquals("ui", tasks[0].name)
        assertEquals("scout", tasks[0].role)
        assertEquals("найди кнопки", tasks[0].task)
    }

    @Test
    fun extractSubagentTasks_self_closing() {
        val text = open + " name=\"ocr\" role=\"reader\" task=\"прочитай PDF\"/>"
        val tasks = SubagentRunner.extractSubagentTasks(text)
        assertEquals(1, tasks.size)
        assertEquals("ocr", tasks[0].name)
        assertEquals("reader", tasks[0].role)
        assertEquals("прочитай PDF", tasks[0].task)
    }

    @Test
    fun extractSubagentTasks_multiple_up_to_limit() {
        val text = buildString {
            for (n in listOf("a" to "r1", "b" to "r2", "c" to "r3", "d" to "r4")) {
                append(open).append(" name=\"").append(n.first).append("\" role=\"")
                    .append(n.second).append("\">").append(n.first).append(close).append("\n")
            }
        }
        val tasks = SubagentRunner.extractSubagentTasks(text)
        assertEquals(3, tasks.size)
        assertEquals("a", tasks[0].name)
        assertEquals("b", tasks[1].name)
        assertEquals("c", tasks[2].name)
    }

    @Test
    fun extractSubagentTasks_empty_task_ignored() {
        val text = open + " name=\"x\" role=\"y\">" + close
        val tasks = SubagentRunner.extractSubagentTasks(text)
        assertTrue(tasks.isEmpty())
    }

    @Test
    fun stripSubagentTags_removes_tags() {
        val text = "prefix\n" + open + " name=\"a\" role=\"r\">задача" + close + "\nsuffix"
        val stripped = SubagentRunner.stripSubagentTags(text, "done")
        assertFalse(stripped.contains(open))
        assertTrue(stripped.contains("prefix"))
        assertTrue(stripped.contains("suffix"))
    }

    @Test
    fun stripSubagentTags_empty_returns_summary() {
        val text = open + " name=\"a\" role=\"r\">задача" + close
        val stripped = SubagentRunner.stripSubagentTags(text, "субагенты завершены")
        assertEquals("— субагенты: субагенты завершены", stripped)
    }

    @Test
    fun stripSubagentTags_self_closing() {
        val text = "before " + open + " name=\"x\" role=\"y\" task=\"t\"/> after"
        val stripped = SubagentRunner.stripSubagentTags(text, "done")
        assertFalse(stripped.contains(open))
        assertTrue(stripped.contains("before"))
        assertTrue(stripped.contains("after"))
    }

    @Test
    fun transient_errors_are_retried() {
        assertTrue(SubagentRunner.isTransientStreamError("HTTP 429 Too Many Requests"))
        assertTrue(SubagentRunner.isTransientStreamError("read timeout"))
        assertTrue(SubagentRunner.isTransientStreamError("Connection reset by peer"))
        assertTrue(SubagentRunner.isTransientStreamError("503 Service Unavailable"))
        assertTrue(SubagentRunner.isTransientStreamError("502 Bad Gateway"))
    }

    @Test
    fun non_transient_errors_are_not_retried() {
        assertFalse(SubagentRunner.isTransientStreamError(""))
        assertFalse(SubagentRunner.isTransientStreamError("HTTP 401 Unauthorized"))
        assertFalse(SubagentRunner.isTransientStreamError("cancelled"))
        assertFalse(SubagentRunner.isTransientStreamError("400 Bad Request"))
    }
}