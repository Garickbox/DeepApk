package com.garickbox.deepapk

import android.content.Context

internal data class TaskPlanItem(val id: Int, val title: String, val done: Boolean = false)

internal data class TaskPlan(val items: List<TaskPlanItem>) {
    val doneCount: Int get() = items.count { it.done }
    val totalCount: Int get() = items.size
    val nextStep: TaskPlanItem? get() = items.firstOrNull { !it.done }
}

/**
 * Парсер живого трекера задач: модель выводит <task_plan>...</task_plan>
 * (по одной задаче на строку) и отмечает выполненное тегом <task_done:N/>.
 */
internal object TaskPlanParser {
    private val planRe = Regex("""<task_plan>([\s\S]*?)</task_plan>""", RegexOption.IGNORE_CASE)
    private val doneRe = Regex("""<task_done\s*[:=]\s*(\d+)\s*/>""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String): TaskPlan? {
        val planMatch = planRe.findAll(rawText).lastOrNull() ?: return null
        val doneIds = doneRe.findAll(rawText).mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()
        val items = planMatch.groupValues[1].lineSequence()
            .map { it.trim().trimStart('-', '*', '\u2022').trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, line ->
                TaskPlanItem(id = idx + 1, title = line.take(120), done = (idx + 1) in doneIds)
            }
            .toList()
        if (items.isEmpty()) return null
        return TaskPlan(items)
    }

    fun parseDoneIds(rawText: String): Set<Int> =
        doneRe.findAll(rawText).mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()

    /**
     * Применить обновление трекера к сохранённому плану:
     * - если в ответе есть новый блок плана — берём его, но сохраняем ранее отмеченные done;
     * - если есть только одиночные <task_done:N/> — отмечаем их в сохранённом плане.
     */
    fun applyTaskUpdate(rawText: String, current: TaskPlan?): TaskPlan? {
        val parsed = parse(rawText)
        if (parsed != null) {
            if (current == null) return parsed
            val doneIds = parseDoneIds(rawText) + current.items.filter { it.done }.map { it.id }
            return parsed.copy(
                items = parsed.items.map { item ->
                    if (item.id in doneIds) item.copy(done = true) else item
                }
            )
        }
        val doneIds = parseDoneIds(rawText)
        if (doneIds.isEmpty()) return null
        val cur = current ?: return null
        return cur.copy(
            items = cur.items.map { item ->
                if (item.id in doneIds) item.copy(done = true) else item
            }
        )
    }

    fun hasTags(rawText: String): Boolean =
        planRe.containsMatchIn(rawText) || doneRe.containsMatchIn(rawText)

    fun stripTags(rawText: String): String =
        rawText.replace(planRe, "").replace(doneRe, "")
            .replace(Regex("""\n{3,}"""), "\n\n").trim()
}

internal fun serializeTaskPlan(plan: TaskPlan): String =
    plan.items.joinToString("\n") { item ->
        "${item.id}|${if (item.done) 1 else 0}|${item.title.replace("|", "\uFF0F").replace("\n", " ")}"
    }

internal fun deserializeTaskPlan(raw: String): TaskPlan? {
    val items = raw.lineSequence().mapNotNull { line ->
        val parts = line.split('|')
        if (parts.size < 3) return@mapNotNull null
        val id = parts[0].toIntOrNull() ?: return@mapNotNull null
        TaskPlanItem(id = id, title = parts.drop(2).joinToString("|"), done = parts[1] == "1")
    }.toList()
    return if (items.isEmpty()) null else TaskPlan(items)
}

internal object TaskPlanStore {
    private const val PREF = "deepapk_task_plans"

    fun save(ctx: Context, sessionId: String, plan: TaskPlan?) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (plan == null) sp.edit().remove(sessionId).apply()
        else sp.edit().putString(sessionId, serializeTaskPlan(plan)).apply()
    }

    fun load(ctx: Context, sessionId: String): TaskPlan? {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(sessionId, null)
            ?: return null
        return deserializeTaskPlan(raw)
    }
}