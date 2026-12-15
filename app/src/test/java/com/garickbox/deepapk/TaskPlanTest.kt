package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class TaskPlanTest {

    private val planOpen = "<task_" + "plan>"
    private val planClose = "</task_" + "plan>"
    private val donePrefix = "<task_" + "done:"

    @Test
    fun parse_plan_and_done() {
        val text = "до\n" + planOpen + "\n- Купить молоко\n* Сделать дело\n" + planClose +
            "\n" + donePrefix + "2/>\nпосле"
        val plan = TaskPlanParser.parse(text)
        assertNotNull(plan)
        assertEquals(2, plan!!.items.size)
        assertEquals("Купить молоко", plan.items[0].title)
        assertFalse(plan.items[0].done)
        assertTrue(plan.items[1].done)
        assertEquals("Сделать дело", plan.items[1].title)
    }

    @Test
    fun strip_removes_task_tags() {
        val text = "a\n" + planOpen + "secret\n" + planClose + "\n" + donePrefix + "1/>\nb"
        val stripped = TaskPlanParser.stripTags(text)
        assertFalse(stripped.contains("<task_"))
        assertFalse(stripped.contains("secret"))
        assertTrue(stripped.contains("a"))
        assertTrue(stripped.contains("b"))
    }

    @Test
    fun serialize_roundtrip() {
        val plan = TaskPlan(
            listOf(
                TaskPlanItem(1, "Первый", true),
                TaskPlanItem(2, "Второй с палочкой", false)
            )
        )
        val restored = deserializeTaskPlan(serializeTaskPlan(plan))
        assertNotNull(restored)
        assertEquals(2, restored!!.items.size)
        assertEquals(plan.items[0], restored.items[0])
        assertEquals("Второй с палочкой", restored.items[1].title)
        assertFalse(restored.items[1].done)
    }

    @Test
    fun parse_null_when_absent_or_empty() {
        assertNull(TaskPlanParser.parse("обычный текст"))
        assertNull(TaskPlanParser.parse(planOpen + "\n\n" + planClose))
    }

    @Test
    fun apply_done_only_updates_saved_plan() {
        val current = TaskPlan(listOf(TaskPlanItem(1, "Первый"), TaskPlanItem(2, "Второй")))
        val updated = TaskPlanParser.applyTaskUpdate(donePrefix + "2/>", current)
        assertNotNull(updated)
        assertFalse(updated!!.items[0].done)
        assertTrue(updated.items[1].done)
    }
}