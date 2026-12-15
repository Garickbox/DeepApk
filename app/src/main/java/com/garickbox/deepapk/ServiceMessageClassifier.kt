package com.garickbox.deepapk

internal enum class ServiceKind {
    AUTO_TOOL,
    SAF_READ,
    TERMUX,
    SAF_WRITE,
    SUBAGENT_REPORT,
    SUBAGENT_SKIPPED,
    SAF_READ_SKIPPED,
    TERMUX_SKIPPED,
    AUTO_NUDGE
}

internal data class ServiceMessageInfo(
    val kind: ServiceKind,
    val title: String,
    val subtitle: String,
    val preview: String
)

/** Единый список префиксов tool-дампов (используется и для сжатия истории). */
internal val SERVICE_TOOL_DUMP_PREFIXES: List<String> = listOf(
    "[AUTO-TOOL",
    "[Файл: Прочитан:",
    "[Файл: \uD83D\uDCBB termux"
)

internal fun classifyServiceMessage(content: String): ServiceMessageInfo? {
    val text = content.trimStart()
    if (text.isBlank()) return null

    val kind = when {
        text.startsWith("[AUTO-TOOL") -> ServiceKind.AUTO_TOOL
        text.startsWith("[Файл: Прочитан:") -> ServiceKind.SAF_READ
        text.startsWith("[Файл: \uD83D\uDCBB termux") -> ServiceKind.TERMUX
        text.startsWith("[SAF WRITE") -> ServiceKind.SAF_WRITE
        text.startsWith("[SUBAGENTS REPORT]") -> ServiceKind.SUBAGENT_REPORT
        text.startsWith("[SUBAGENTS SKIPPED]") -> ServiceKind.SUBAGENT_SKIPPED
        text.startsWith("[SAF READ SKIPPED]") -> ServiceKind.SAF_READ_SKIPPED
        text.startsWith("[TERMUX SKIPPED]") -> ServiceKind.TERMUX_SKIPPED
        text.startsWith("[AUTO-NUDGE") -> ServiceKind.AUTO_NUDGE
        else -> return null
    }

    val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    val title = when (kind) {
        ServiceKind.AUTO_TOOL -> "Инструменты"
        ServiceKind.SAF_READ -> "Чтение проекта"
        ServiceKind.TERMUX -> "Termux"
        ServiceKind.SAF_WRITE -> "Запись в SAF"
        ServiceKind.SUBAGENT_REPORT -> "Субагенты"
        ServiceKind.SUBAGENT_SKIPPED -> "Субагенты пропущены"
        ServiceKind.SAF_READ_SKIPPED -> "Чтение SAF пропущено"
        ServiceKind.TERMUX_SKIPPED -> "Termux пропущен"
        ServiceKind.AUTO_NUDGE -> "Подсказка авто-цикла"
    }

    return ServiceMessageInfo(
        kind = kind,
        title = title,
        subtitle = buildServiceSubtitle(kind, firstLine, text),
        preview = buildServicePreview(text, firstLine)
    )
}

internal fun classifyServiceMessage(msg: Message): ServiceMessageInfo? {
    if (msg.role != "user") return null
    return classifyServiceMessage(msg.content)
}

private fun buildServiceSubtitle(kind: ServiceKind, firstLine: String, text: String): String {
    return when (kind) {
        ServiceKind.AUTO_TOOL -> {
            val m = Regex("""\[AUTO-TOOL шаг (\d+)/(\d+)""").find(firstLine)
            if (m != null) "Шаг ${m.groupValues[1]}/${m.groupValues[2]}" else firstLine.take(100)
        }
        ServiceKind.AUTO_NUDGE -> {
            val m = Regex("""\[AUTO-NUDGE (\d+)/(\d+)""").find(firstLine)
            if (m != null) "Попытка ${m.groupValues[1]}/${m.groupValues[2]}" else firstLine.take(100)
        }
        ServiceKind.SAF_READ -> firstLine
            .removePrefix("[Файл: Прочитан:")
            .trim()
            .trimEnd(']')
            .take(110)
            .ifBlank { "SAF" }
        ServiceKind.TERMUX -> {
            val exit = Regex("""exit=(\d+)""").find(firstLine)?.groupValues?.get(1)
            val duration = Regex("""·\s*([0-9]+[^\s\]]*)""").find(firstLine)?.groupValues?.get(1)
            listOfNotNull(
                exit?.let { "exit=$it" },
                duration
            ).joinToString(" · ").ifBlank { firstLine.take(110) }
        }
        ServiceKind.SUBAGENT_REPORT -> {
            val count = Regex("""### \[""").findAll(text).count()
            if (count > 0) "$count воркеров" else "результат разведки"
        }
        ServiceKind.SAF_WRITE,
        ServiceKind.SUBAGENT_SKIPPED,
        ServiceKind.SAF_READ_SKIPPED,
        ServiceKind.TERMUX_SKIPPED -> firstLine.take(140)
    }
}

private fun buildServicePreview(text: String, firstLine: String): String {
    val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    val headers = lines.drop(1)
        .filter { it.startsWith("===") || it.startsWith("[Файл:") || it.startsWith("### [") }
        .take(3)
    val body = lines.drop(1).take(2).joinToString(" ").take(180)
    val combined = listOf(body) + headers
    val preview = combined.filter { it.isNotBlank() }.distinct().joinToString("\n")
    return preview.ifBlank { firstLine.take(160) }
}