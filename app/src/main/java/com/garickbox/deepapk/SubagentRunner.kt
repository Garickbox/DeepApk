package com.garickbox.deepapk

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

object SubagentRunner {
    private const val MAX_SUBAGENT_ROUNDS = 4
    private const val MAX_SUBAGENT_REPORT_CHARS = 2500
    private const val SUBAGENT_TIMEOUT_MS = 90_000L
    private const val MAX_SUBAGENTS = 3

    fun extractSubagentTasks(rawText: String): List<SubagentTask> =
        com.garickbox.deepapk.extractSubagentTasks(rawText)

    fun stripSubagentTags(rawText: String, summary: String = ""): String =
        com.garickbox.deepapk.stripSubagentTags(rawText, summary)

    suspend fun runSubagents(
        ctx: Context,
        settings: AppSettings,
        tasks: List<SubagentTask>,
        safReady: Boolean,
        onStatus: (String) -> Unit
    ): String {
        val limited = tasks.take(MAX_SUBAGENTS)
        if (limited.isEmpty()) return ""
        val doneCount = AtomicInteger(0)
        onStatus("🤖 Субагенты (0/${limited.size})…")

        return coroutineScope {
            val results = limited.mapIndexed { idx, task ->
                async(Dispatchers.IO) {
                    val out = withTimeoutOrNull(SUBAGENT_TIMEOUT_MS) {
                        runSingleSubagent(ctx, settings, task, safReady)
                    } ?: "⚠️ Таймаут субагента (90 с)"
                    val done = doneCount.incrementAndGet()
                    withContext(Dispatchers.Main) {
                        onStatus("🤖 Субагенты ($done/${limited.size})…")
                    }
                    "### [${idx + 1}] ${task.name} (role=${task.role})\n$out"
                }
            }.awaitAll()
            results.joinToString("\n\n")
        }
    }

    private suspend fun runSingleSubagent(
        ctx: Context,
        settings: AppSettings,
        task: SubagentTask,
        safReady: Boolean
    ): String {
        val sysPrompt = buildSubagentSystemPrompt(task, safReady)
        val subSettings = settings.copy(
            thinkingEnabled = false,
            webSearchEnabled = false,
            maxTokens = settings.maxTokens.coerceAtMost(4096),
            systemPrompt = sysPrompt
        )
        val history = mutableListOf(
            Message(role = "user", content = task.task.trim())
        )

        var lastAnswer = ""
        for (round in 0 until MAX_SUBAGENT_ROUNDS) {
            val buf = StringBuilder()
            var streamErr = ""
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

            val raw = buf.toString().trim()
            if (raw.isBlank()) {
                return if (streamErr.isNotBlank()) "⚠️ Ошибка субагента: $streamErr"
                else if (lastAnswer.isNotBlank()) lastAnswer.take(MAX_SUBAGENT_REPORT_CHARS)
                else "⚠️ Пустой ответ субагента"
            }

            val readOps = if (safReady) ProjectFs.extractReadOps(raw) else emptyList()
            val cleaned = ProjectFs.stripReadTags(raw, "").trim()
            if (cleaned.isNotBlank()) lastAnswer = cleaned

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
