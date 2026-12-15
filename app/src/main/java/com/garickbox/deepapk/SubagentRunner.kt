package com.garickbox.deepapk

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

object SubagentRunner {
    private const val MAX_SUBAGENT_ROUNDS = 4
    private const val MAX_SUBAGENT_REPORT_CHARS = 2500
    private const val SUBAGENT_TIMEOUT_MS = 180_000L
    private const val SUBAGENT_RETRIES = 2

    private data class RunOutcome(
        val report: String,
        val status: FleetWorkerStatus,
        val error: String? = null,
        val safSteps: Int = 0,
        val attempts: Int = 0,
        val model: String = ""
    )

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
            val results = tasks.mapIndexed { idx, task ->
                async(Dispatchers.IO) {
                    val workerId = baseId + idx
                    var current = AgentFleet.started(
                        id = workerId,
                        name = task.name,
                        role = task.role,
                        task = task.task,
                        now = System.currentTimeMillis(),
                        model = settings.activeModelLabel()
                    )
                    withContext(Dispatchers.Main) { onWorker(current) }
                    var outcome: RunOutcome? = null
                    var timedOut = false
                    try {
                        outcome = withTimeoutOrNull(SUBAGENT_TIMEOUT_MS) {
                            runSingleSubagent(
                                ctx, settings, task, safReady,
                                onStep = { step, safSteps, attempts ->
                                    current = current.copy(currentStep = step, safSteps = safSteps, attempts = attempts)
                                    withContext(Dispatchers.Main) { onWorker(current) }
                                }
                            )
                        }
                        if (outcome == null) timedOut = true
                    } catch (ce: CancellationException) {
                        val cancelled = AgentFleet.finished(
                            current, FleetWorkerStatus.CANCELLED,
                            report = "", error = "Отменено пользователем",
                            now = System.currentTimeMillis()
                        )
                        withContext(NonCancellable + Dispatchers.Main) { onWorker(cancelled) }
                        throw ce
                    }
                    val finished = if (timedOut) {
                        AgentFleet.finished(
                            current, FleetWorkerStatus.TIMEOUT,
                            report = "⚠️ Таймаут субагента (180 с) — разбей задачу на меньшие шаги.",
                            error = "Таймаут 180 с",
                            now = System.currentTimeMillis()
                        )
                    } else {
                        val o = outcome!!
                        AgentFleet.finished(
                            current, o.status,
                            report = o.report, error = o.error,
                            model = o.model.ifBlank { current.model },
                            attempts = o.attempts, safSteps = o.safSteps,
                            now = System.currentTimeMillis()
                        )
                    }
                    current = finished
                    val done = doneCount.incrementAndGet()
                    withContext(Dispatchers.Main) {
                        onWorker(finished)
                        onStatus("🤖 Субагенты ($done/${tasks.size})…")
                    }
                    "### [${idx + 1}] ${task.name} (role=${task.role})\n${finished.report}"
                }
            }.awaitAll()
            results.joinToString("\n\n")
        }
    }

    private suspend fun runSingleSubagent(
        ctx: Context,
        settings: AppSettings,
        task: SubagentTask,
        safReady: Boolean,
        onStep: suspend (String, Int, Int) -> Unit = { _, _, _ -> }
    ): RunOutcome {
        val sysPrompt = buildSubagentSystemPrompt(task, safReady)
        val fbCur = settings.activeModelLabel()
        val supportsThinking = try {
            ModelCatalog.resolveCaps(settings.provider, fbCur).supportsThinking
        } catch (_: Throwable) { false }
        val subSettings = settings.copy(
            thinkingEnabled = supportsThinking,
            webSearchEnabled = false,
            maxTokens = settings.maxTokens.coerceAtMost(8192),
            systemPrompt = sysPrompt
        )
        val fbPoolSrc = ModelsApi.loadCached(ctx, settings.provider).ifEmpty { ModelCatalog.modelsFor(settings.provider) }
        val fbPool = ModelCatalog.sortModels(settings.provider, fbPoolSrc).mapNotNull { m ->
            val c = ModelCatalog.resolveCaps(settings.provider, m.id, m.caps)
            if (c.isFree) m.id else null
        }
        val fbModels = if (settings.provider == "kilo" || settings.provider == "custom") {
            (listOf(fbCur) + fbPool.filter { it != fbCur }).distinct().take(2)
        } else listOf(fbCur)
        val history = mutableListOf(
            Message(role = "user", content = task.task.trim())
        )

        var lastAnswer = ""
        var totalAttempts = 0
        var safStepsTotal = 0
        var usedModel = fbCur
        for (round in 0 until MAX_SUBAGENT_ROUNDS) {
            val buf = StringBuilder()
            var streamErr = ""
            var modelIdx = 0
            while (modelIdx < fbModels.size) {
                val attemptSettings = subSettings.withActiveModel(fbModels[modelIdx])
                usedModel = fbModels[modelIdx]
                var attempt = 0
                while (attempt < SUBAGENT_RETRIES) {
                    totalAttempts++
                    buf.setLength(0)
                    streamErr = ""
                    try {
                        DeepSeekApi.chatStream(
                            settings = attemptSettings,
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
                if (buf.isNotBlank() || !isTransientStreamError(streamErr)) break
                modelIdx++
            }

            val raw = buf.toString().trim()
            if (raw.isBlank()) {
                return when {
                    streamErr.isNotBlank() -> RunOutcome(
                        report = "⚠️ Ошибка субагента: $streamErr",
                        status = FleetWorkerStatus.ERROR,
                        error = streamErr,
                        safSteps = safStepsTotal,
                        attempts = totalAttempts,
                        model = usedModel
                    )
                    lastAnswer.isNotBlank() -> RunOutcome(
                        report = lastAnswer.take(MAX_SUBAGENT_REPORT_CHARS),
                        status = FleetWorkerStatus.DONE,
                        safSteps = safStepsTotal,
                        attempts = totalAttempts,
                        model = usedModel
                    )
                    else -> RunOutcome(
                        report = "⚠️ Пустой ответ субагента",
                        status = FleetWorkerStatus.ERROR,
                        error = "Пустой ответ",
                        safSteps = safStepsTotal,
                        attempts = totalAttempts,
                        model = usedModel
                    )
                }
            }

            val readOps = if (safReady) ProjectFs.extractReadOps(raw) else emptyList()
            val cleaned = ProjectFs.stripReadTags(raw, "").trim()
            if (cleaned.isNotBlank()) lastAnswer = cleaned
            if (readOps.isNotEmpty()) {
                safStepsTotal += readOps.size
                onStep("читает SAF (${readOps.size} опер.)", safStepsTotal, totalAttempts)
            }

            if (readOps.isEmpty() || round == MAX_SUBAGENT_ROUNDS - 1) {
                return RunOutcome(
                    report = (cleaned.ifBlank { lastAnswer.ifBlank { raw } }).take(MAX_SUBAGENT_REPORT_CHARS),
                    status = FleetWorkerStatus.DONE,
                    safSteps = safStepsTotal,
                    attempts = totalAttempts,
                    model = usedModel
                )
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
        return RunOutcome(
            report = lastAnswer.ifBlank { "⚠️ Субагент завершил работу без итога" }.take(MAX_SUBAGENT_REPORT_CHARS),
            status = if (lastAnswer.isNotBlank()) FleetWorkerStatus.DONE else FleetWorkerStatus.ERROR,
            error = if (lastAnswer.isNotBlank()) null else "Нет итога",
            safSteps = safStepsTotal,
            attempts = totalAttempts,
            model = usedModel
        )
    }

    private fun isTransientStreamError(err: String): Boolean {
        if (err.isBlank()) return false
        val low = err.lowercase()
        return low.contains("timeout") || low.contains("timed out") || low.contains("429") ||
            low.contains("502") || low.contains("503") || low.contains("504") ||
            low.contains("connection") || low.contains("reset") || low.contains("обрыв") ||
            low.contains("закрыто") || low.contains("сокет")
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
