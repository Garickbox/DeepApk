package com.garickbox.deepapk

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

object SubagentRunner {
    private const val MAX_SUBAGENT_ROUNDS = 4
    private const val MAX_SUBAGENT_REPORT_CHARS = 3000
    private const val SUBAGENT_TIMEOUT_MS = 180_000L
    private const val SUBAGENT_RETRIES = 2

    fun extractSubagentTasks(rawText: String): List<SubagentTask> =
        com.garickbox.deepapk.extractSubagentTasks(rawText)

    fun stripSubagentTags(rawText: String, summary: String = ""): String =
        com.garickbox.deepapk.stripSubagentTags(rawText, summary)

    suspend fun runSubagents(
        ctx: Context,
        settings: AppSettings,
        tasks: List<SubagentTask>,
        safReady: Boolean,
        onStatus: (String) -> Unit,
        onWorker: (FleetWorkerState) -> Unit = {}
    ): String {
        if (tasks.isEmpty()) return ""
        val doneCount = AtomicInteger(0)
        val baseId = System.nanoTime()
        onStatus("🤖 Субагенты (0/${tasks.size})…")

        return coroutineScope {
            val semaphore = Semaphore(3)
            val results = tasks.mapIndexed { idx, task ->
                async(Dispatchers.IO) {
                  semaphore.withPermit {
                    var current = AgentFleet.started(
                        id = baseId + idx,
                        name = task.name,
                        role = task.role,
                        task = task.task,
                        now = System.currentTimeMillis(),
                        model = runCatching { settings.activeModelLabel() }.getOrDefault("")
                    )
                    withContext(Dispatchers.Main) { onWorker(current) }
                    var timedOut = false
                    var out = ""
                    try {
                        val r = withTimeoutOrNull(SUBAGENT_TIMEOUT_MS) {
                            runSingleSubagent(
                                ctx, settings, task, safReady,
                                onStep = { step, safSteps, attempts ->
                                    current = current.copy(currentStep = step, safSteps = safSteps, attempts = attempts)
                                    withContext(Dispatchers.Main) { onWorker(current) }
                                }
                            )
                        }
                        if (r == null) timedOut = true else out = r
                    } catch (ce: CancellationException) {
                        val cancelled = AgentFleet.finished(
                            w = current,
                            status = FleetWorkerStatus.CANCELLED,
                            report = "",
                            error = "Отменено пользователем",
                            now = System.currentTimeMillis()
                        )
                        withContext(NonCancellable + Dispatchers.Main) { onWorker(cancelled) }
                        throw ce
                    }
                    val status = when {
                        timedOut -> FleetWorkerStatus.TIMEOUT
                        out.startsWith("⚠️") -> FleetWorkerStatus.ERROR
                        else -> FleetWorkerStatus.DONE
                    }
                    val report = if (timedOut) "⚠️ Таймаут субагента (180 с) — разбей задачу на меньшие шаги." else out
                    val finished = AgentFleet.finished(
                        w = current,
                        status = status,
                        report = report,
                        error = if (status == FleetWorkerStatus.DONE) null else report,
                        attempts = current.attempts,
                        safSteps = current.safSteps,
                        now = System.currentTimeMillis()
                    )
                    current = finished
                    val done = doneCount.incrementAndGet()
                    withContext(Dispatchers.Main) {
                        onWorker(finished)
                        onStatus("🤖 Субагенты ($done/${tasks.size})…")
                        CompletionNotifier.notifyAgent(ctx, finished)
                    }
                    "### [${idx + 1}] ${task.name} (role=${task.role})\n${finished.report}"
                  }
                }
            }.awaitAll()
            results.joinToString("\n\n")
        }
    }

    internal fun isTransientStreamError(err: String): Boolean {
        if (err.isBlank()) return false
        val low = err.lowercase()
        return low.contains("timeout") || low.contains("timed out") || low.contains("429") ||
            low.contains("502") || low.contains("503") || low.contains("504") ||
            low.contains("connection") || low.contains("reset") || low.contains("обрыв") ||
            low.contains("закрыто") || low.contains("сокет")
    }

    private suspend fun runSingleSubagent(
        ctx: Context,
        settings: AppSettings,
        task: SubagentTask,
        safReady: Boolean,
        onStep: suspend (String, Int, Int) -> Unit = { _, _, _ -> }
    ): String {
        val sysPrompt = buildSubagentSystemPrompt(task, safReady)
        val subSettings = settings.copy(
            thinkingEnabled = settings.thinkingEnabled,
            webSearchEnabled = false,
            maxTokens = settings.maxTokens.coerceAtMost(8192),
            systemPrompt = sysPrompt
        )
        val history = mutableListOf(
            Message(role = "user", content = task.task.trim())
        )

        var lastAnswer = ""
        var totalAttempts = 0
        var safStepsTotal = 0
        for (round in 0 until MAX_SUBAGENT_ROUNDS) {
            val buf = StringBuilder()
            var streamErr = ""
            var attempt = 0
            while (attempt < SUBAGENT_RETRIES) {
                totalAttempts++
                onStep("запрос модели (попытка $totalAttempts)", safStepsTotal, totalAttempts)
                buf.setLength(0)
                streamErr = ""
                try {
                    DeepSeekApi.chatStream(
                        settings = subSettings,
                        history = history,
                        continuation = false
                    ).collect { ev ->
                        when (ev) {
                            is StreamEvent.Content -> buf.append(ev.delta)
                            is StreamEvent.Error -> streamErr = ev.msg
                            else -> {}
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    streamErr = e.message ?: e.javaClass.simpleName
                }
                if (buf.isNotBlank() || !isTransientStreamError(streamErr)) break
                attempt++
                if (attempt < SUBAGENT_RETRIES) kotlinx.coroutines.delay(1500L)
            }

            val raw = buf.toString().trim()
            if (raw.isBlank()) {
                return if (streamErr.isNotBlank()) "⚠️ Ошибка субагента: $streamErr"
                else if (lastAnswer.isNotBlank()) lastAnswer.take(MAX_SUBAGENT_REPORT_CHARS)
                else "⚠️ Пустой ответ субагента"
            }

            val readOps = if (safReady) ProjectFs.extractReadOps(raw) else emptyList()
            val cleaned = ProjectFs.stripReadTags(raw, "").trim()
            if (cleaned.isNotBlank()) lastAnswer = cleaned
            if (readOps.isNotEmpty()) {
                safStepsTotal += readOps.size
                onStep("читает SAF (${readOps.size} опер.)", safStepsTotal, totalAttempts)
            }

            if (readOps.isEmpty() || round == MAX_SUBAGENT_ROUNDS - 1) {
                return (cleaned.ifBlank { lastAnswer.ifBlank { raw } }).take(MAX_SUBAGENT_REPORT_CHARS)
            }

            history.add(Message(role = "assistant", content = raw))
            val (_, payload) = try {
                ProjectFs.executeReadOps(ctx, readOps)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Throwable) {
                "ошибка" to "[SAF READ ERROR] ${e.message ?: e.javaClass.simpleName}"
            }
            val nextNote = if (round == MAX_SUBAGENT_ROUNDS - 2) {
                "\n\n[Последний шаг субагента: больше тегов не будет, дай итоговую выжимку фактов.]"
            } else ""
            history.add(Message(role = "user", content = payload + nextNote))
        }
        return lastAnswer.ifBlank { "⚠️ Субагент завершил работу без итога" }.take(MAX_SUBAGENT_REPORT_CHARS)
    }

    private fun buildSubagentSystemPrompt(task: SubagentTask, safReady: Boolean): String {
        val roleNote = when (task.role.lowercase()) {
            "scout", "reader", "search" -> "Ты — быстрый разведчик по коду (read-only). Находи точные файлы, строки и сигнатуры."
            "reviewer", "audit" -> "Ты — ревьюер кода (read-only). Проверяй баги, крайние случаи и контракты API."
            else -> "Ты — специализированный субагент-аналитик (role=${task.role}). Дай чёткую техническую выжимку."
        }
        return buildString {
            append(roleNote).append('\n')
            append("Отвечай кратко, по фактам, без воды. Не выдумывай пути и символы.\n")
            if (safReady) {
                append("У тебя есть только READ-ONLY доступ через SAF (до ").append(MAX_SUBAGENT_ROUNDS)
                append(" шагов): <fs_tree/>, <fs_map/>, <fs_grep pattern=\"...\" path=\"...\"/>, <fs_read path=\"...\" start=\"1\" end=\"180\"/>.\n")
                append("ЗАПРЕЩЕНО выводить <fs_patch>, <fs_write>, <termux_run> и <subagent>.")
            } else {
                append("SAF не подключён — отвечай сразу по переданному тексту задачи.")
            }
        }
    }
}
