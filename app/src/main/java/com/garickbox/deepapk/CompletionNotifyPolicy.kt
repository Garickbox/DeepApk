package com.garickbox.deepapk

/**
 * Уведомления о завершении длинных прогонов (стадия 2): порог длительности,
 * заголовки/тексты для субагентов Fleet и Termux-команд. Чистая логика;
 * показ уведомления выполняет CompletionNotifier.
 */
internal object CompletionNotifyPolicy {
    const val LONG_RUN_THRESHOLD_MS = 30_000L

    fun shouldNotifyAgent(worker: FleetWorkerState, now: Long): Boolean {
        if (worker.status == FleetWorkerStatus.RUNNING || worker.status == FleetWorkerStatus.CANCELLED) return false
        return AgentFleet.durationMs(worker, now) >= LONG_RUN_THRESHOLD_MS
    }

    fun agentTitle(worker: FleetWorkerState): String = when (worker.status) {
        FleetWorkerStatus.DONE -> "🤖 Субагент готов: ${worker.name}"
        FleetWorkerStatus.ERROR -> "⚠️ Субагент с ошибкой: ${worker.name}"
        FleetWorkerStatus.TIMEOUT -> "⏱ Субагент по таймауту: ${worker.name}"
        FleetWorkerStatus.CANCELLED -> "⏹ Субагент отменён: ${worker.name}"
        FleetWorkerStatus.RUNNING -> "🤖 Субагент: ${worker.name}"
    }

    fun agentText(worker: FleetWorkerState, now: Long): String {
        val dur = AgentFleet.formatDuration(AgentFleet.durationMs(worker, now))
        val err = worker.error?.trim().orEmpty()
        val base = "${AgentFleet.statusLabel(worker.status)} · $dur"
        return if (err.isNotBlank()) "$base · ${err.take(120)}" else base
    }

    fun shouldNotifyTermux(durationMs: Long, exitCode: Int?): Boolean =
        exitCode != null && durationMs >= LONG_RUN_THRESHOLD_MS

    fun termuxTitle(): String = "💻 Termux завершил команду"

    fun termuxText(durationMs: Long, exitCode: Int): String =
        "Длительность ${AgentFleet.formatDuration(durationMs)} · exit=$exitCode"
}
