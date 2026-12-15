package com.garickbox.deepapk

enum class FleetWorkerStatus {
    RUNNING,
    DONE,
    ERROR,
    TIMEOUT,
    CANCELLED
}

data class FleetWorkerState(
    val id: Long,
    val name: String,
    val role: String,
    val task: String,
    val status: FleetWorkerStatus = FleetWorkerStatus.RUNNING,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val currentStep: String = "",
    val safSteps: Int = 0,
    val attempts: Int = 0,
    val model: String = "",
    val report: String = "",
    val error: String? = null
)

internal data class ContextBreakdown(
    val systemPercent: Int,
    val dynamicPercent: Int,
    val historyPercent: Int,
    val attachmentsPercent: Int,
    val totalPercent: Int,
    val budgetChars: Int
)

internal data class FleetContextSnapshot(
    val systemChars: Int,
    val dynamicChars: Int = 0,
    val historyChars: Int,
    val attachmentsChars: Int,
    val usage: String = "",
    val historyBudgetChars: Int = 0
) {
    val totalChars: Int get() = systemChars + dynamicChars + historyChars + attachmentsChars
    val estimatedTokens: Int get() = totalChars / 4
}

/** Боковой вопрос /btw (P6): ответ не попадает в основную историю, пока пользователь сам не вставит его в контекст. */
internal data class SideQuestion(
    val question: String,
    val answer: String,
    val atMs: Long
)

internal object AgentFleet {
    const val MAX_WORKERS = 20

    fun started(
        id: Long,
        name: String,
        role: String,
        task: String,
        now: Long,
        model: String = ""
    ): FleetWorkerState = FleetWorkerState(
        id = id,
        name = name,
        role = role,
        task = task,
        startedAt = now,
        currentStep = "запуск",
        model = model
    )

    fun finished(
        w: FleetWorkerState,
        status: FleetWorkerStatus,
        report: String,
        error: String? = null,
        model: String? = w.model,
        attempts: Int = w.attempts,
        safSteps: Int = w.safSteps,
        now: Long
    ): FleetWorkerState = w.copy(
        status = status,
        finishedAt = now,
        report = report,
        error = error,
        model = model ?: w.model,
        attempts = attempts,
        safSteps = safSteps,
        currentStep = ""
    )

    fun durationMs(w: FleetWorkerState, now: Long): Long =
        ((w.finishedAt ?: now) - w.startedAt).coerceAtLeast(0L)

    fun formatDuration(ms: Long): String {
        val v = ms.coerceAtLeast(0L)
        return when {
            v < 1_000L -> "$v мс"
            v < 60_000L -> "${v / 1_000L} с"
            else -> "${v / 60_000L} мин ${(v % 60_000L) / 1_000L} с"
        }
    }

    fun upsert(
        list: List<FleetWorkerState>,
        worker: FleetWorkerState,
        max: Int = MAX_WORKERS
    ): List<FleetWorkerState> {
        val idx = list.indexOfFirst { it.id == worker.id }
        val next = if (idx >= 0) {
            list.toMutableList().also { it[idx] = worker }
        } else {
            list + worker
        }
        return if (next.size > max) next.drop(next.size - max) else next
    }

    fun activeCount(list: List<FleetWorkerState>): Int =
        list.count { it.status == FleetWorkerStatus.RUNNING }

    /**
     * Восстановление после смерти процесса (стадия 2): воркеры, бывшие RUNNING
     * на момент сохранения, честно помечаются ERROR — фоновая работа самочинно
     * не воскрешается, завершённые состояния сохраняются как есть.
     */
    fun restoreAfterProcessDeath(saved: List<FleetWorkerState>, now: Long): List<FleetWorkerState> =
        saved.map { w ->
            if (w.status == FleetWorkerStatus.RUNNING) {
                w.copy(
                    status = FleetWorkerStatus.ERROR,
                    finishedAt = now,
                    currentStep = "",
                    error = w.error ?: "Процесс был завершён — воркер прерван"
                )
            } else {
                w
            }
        }

    fun statusLabel(status: FleetWorkerStatus): String = when (status) {
        FleetWorkerStatus.RUNNING -> "работает"
        FleetWorkerStatus.DONE -> "готово"
        FleetWorkerStatus.ERROR -> "ошибка"
        FleetWorkerStatus.TIMEOUT -> "таймаут"
        FleetWorkerStatus.CANCELLED -> "отменено"
    }

    fun cachePercent(usage: String): Int? {
        val m = Regex("""⚡(\d+)%""").find(usage) ?: return null
        return m.groupValues[1].toIntOrNull()
    }

    /** Разбивка контекста по частям в % от бюджета истории (ContextBreakdown-подобно, стадия 2). */
    fun contextBreakdown(snapshot: FleetContextSnapshot): ContextBreakdown? {
        val budget = snapshot.historyBudgetChars
        if (budget <= 0) return null
        fun pct(part: Int): Int = (part.toLong() * 100L / budget.toLong()).toInt()
        return ContextBreakdown(
            systemPercent = pct(snapshot.systemChars),
            dynamicPercent = pct(snapshot.dynamicChars),
            historyPercent = pct(snapshot.historyChars),
            attachmentsPercent = pct(snapshot.attachmentsChars),
            totalPercent = pct(snapshot.totalChars),
            budgetChars = budget
        )
    }

    /** Модель из бейджа «· fallback: X» в usage (пишет ChatScreen при отказе основной модели). */
    fun fallbackModelFromUsage(usage: String): String? {
        val idx = usage.lastIndexOf("fallback:")
        if (idx < 0) return null
        val tail = usage.substring(idx + "fallback:".length).trim()
        if (tail.isEmpty()) return null
        return tail.takeWhile { !it.isWhitespace() && it != '·' }.takeIf { it.isNotBlank() }
    }

    /** Последняя резервная модель по usage сообщений сверху вниз, или null если фолбэков не было. */
    fun lastFallbackModel(messages: List<Message>): String? =
        messages.asReversed().firstNotNullOfOrNull { fallbackModelFromUsage(it.usage) }

    fun buildReportText(workers: List<FleetWorkerState>): String {
        val done = workers.filter { it.report.isNotBlank() }
        if (done.isEmpty()) return "[SUBAGENTS REPORT]"
        return "[SUBAGENTS REPORT]\n" + done.joinToString("\n\n") { w ->
            "### ${w.name} (role=${w.role})\n${w.report}"
        }
    }
}