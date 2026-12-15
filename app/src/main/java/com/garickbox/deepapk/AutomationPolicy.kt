package com.garickbox.deepapk

/** Одна запланированная автоматизация (стадия 3): повторный запуск по интервалу. */
internal data class ScheduledTask(
    val id: String,
    val title: String,
    val prompt: String,
    val intervalMinutes: Int,
    val enabled: Boolean = true,
    val createdAtMs: Long = 0L,
    val lastRunAtMs: Long = 0L
)

/**
 * Чистая политика расписания автоматизаций: следующий запуск, проверка
 * «пора ли», пометка сообщения-маркера в истории активной сессии.
 */
internal object AutomationPolicy {

    fun nextRunAtMs(task: ScheduledTask, nowMs: Long): Long {
        val base = if (task.lastRunAtMs > 0L) task.lastRunAtMs else if (task.createdAtMs > 0L) task.createdAtMs else nowMs
        return base + task.intervalMinutes.coerceAtLeast(1).toLong() * 60_000L
    }

    fun isDue(task: ScheduledTask, nowMs: Long): Boolean =
        task.enabled && task.intervalMinutes >= 1 && nowMs >= nextRunAtMs(task, nowMs)

    fun markedRun(task: ScheduledTask, nowMs: Long): ScheduledTask = task.copy(lastRunAtMs = nowMs)

    /** Сообщение в историю активной сессии — ChatScreen по маркеру автозапускает стрим при открытии. */
    fun automationMessage(task: ScheduledTask): String =
        "[AUTO-TASK:${task.id}] ${task.title}\n${task.prompt}"

    fun isAutomationMessage(content: String): Boolean = content.startsWith("[AUTO-TASK:")

    fun parseIntervalMinutes(text: String): Int? =
        text.trim().toIntOrNull()?.takeIf { it >= 1 }
}
