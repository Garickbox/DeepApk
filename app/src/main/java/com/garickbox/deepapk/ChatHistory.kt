package com.garickbox.deepapk

internal const val MAX_HISTORY_CHARS = 500_000

internal fun capHistory(msgs: List<Message>, maxChars: Int = MAX_HISTORY_CHARS): List<Message> {
    if (msgs.isEmpty()) return msgs
    val sizes = msgs.map { it.content.length }
    val total = sizes.sum()
    if (total <= maxChars) return msgs
    if (msgs.size <= 2) return listOf(msgs.last())
    val minDrop = (maxChars / 4).coerceAtLeast(1)
    var cutIdx = 1
    var dropped = 0
    while (cutIdx < msgs.lastIndex && (total - dropped > maxChars || dropped < minDrop)) {
        dropped += sizes[cutIdx]
        cutIdx++
    }
    val out = mutableListOf<Message>()
    if (sizes[0] + (total - sizes[0] - dropped) <= maxChars) out.add(msgs[0])
    val skipped = cutIdx - if (out.isEmpty()) 0 else 1
    if (skipped > 0 && cutIdx < msgs.size) {
        out.add(Message(role = "user", content = "[...пропущено $skipped сообщений середины диалога...]"))
    }
    for (i in cutIdx until msgs.size) out.add(msgs[i])
    return out
}

internal fun shrinkStaleToolOutputs(
    msgs: List<Message>,
    keepRecent: Int = 6,
    minCharsToShrink: Int = 1200
): List<Message> {
    if (msgs.size <= keepRecent + 1) return msgs
    val prefixSet = setOf("[AUTO-TOOL", "[Файл: Прочитан:", "[Файл: \uD83D\uDCBB termux")
    val out = msgs.toMutableList()
    for (i in 1 until msgs.size - keepRecent) {
        val m = msgs[i]
        if (m.role == "user" && m.content.length >= minCharsToShrink) {
            val firstLine = m.content.lines().firstOrNull() ?: ""
            val isToolDump = prefixSet.any { m.content.startsWith(it) }
            if (isToolDump) {
                val header = firstLine.take(200)
                val sectionTitles = m.content.lines()
                    .filter { it.startsWith("===") || it.startsWith("[Файл: ") }
                    .take(5)
                    .joinToString("\n")
                val summary = if (sectionTitles.isBlank()) header else "$header\n$sectionTitles"
                out[i] = m.copy(content = "$summary\n[Сжато в истории: было ${m.content.length} симв. При необходимости перечитай заново через <fs_read>.]")
            }
        }
    }
    return out
}

internal fun isDiscussionPrompt(userPrompt: String): Boolean {
    val u = userPrompt.trim().lowercase()
    if (u.isBlank()) return false
    val markers = listOf(
        "обсуди", "обсудим", "поговорим", "планерк", "планёрк",
        "без кода", "код не пиш", "не пиши код", "без правок", "не правь",
        "не редактируй", "не меняй", "не пуш", "только анализ", "только проверь",
        "оцени", "посоветуй", "предложи вариант", "какие вариант", "что думаешь",
        "объясни", "расскажи", "почему ", "как работает", "как вызыв", "есть ли в"
    )
    if (markers.any { u.contains(it) }) return true
    val actionVerbs = listOf("сделай", "добавь", "почини", "исправь", "удали", "реализуй", "внедри", "перепиши", "запуш", "собери")
    return u.endsWith("?") && actionVerbs.none { u.contains(it) }
}

internal fun shouldTriggerAutoNudge(
    userPrompt: String,
    assistantReply: String,
    activePresetId: String,
    toolDepth: Int,
    nudgeCount: Int
): Boolean {
    if (nudgeCount >= 2) return false
    if (activePresetId != "deepapk_dev" && toolDepth <= 0) return false
    val trimmed = assistantReply.trim()
    if (trimmed.isBlank()) return false
    if (trimmed.contains("<fs_") || trimmed.contains("<termux_run") || trimmed.contains("<subagent")) return false

    val lower = trimmed.lowercase()
    val stalledPhrases = listOf(
        "читаю файл", "сейчас прочитаю", "проверяю код", "сейчас проверю",
        "запускаю сборку", "запускаю тест", "крутятся", "подожди",
        "сейчас исправлю", "сейчас поправлю", "продолжаю работу", "приступаю к проверке"
    )
    val looksStalled = stalledPhrases.any { lower.contains(it) }
    val shortStub = trimmed.length <= 240 && (trimmed.endsWith(":") || trimmed.endsWith("...") || trimmed.endsWith("…"))

    if (isDiscussionPrompt(userPrompt)) {
        // В режиме обсуждения/вопроса не мешаем нормальным ответам, спискам и выводам.
        // Пинаем только если ИИ пообещал «читаю/проверяю/исправлю» коротким обрывком без тегов.
        return looksStalled && trimmed.length <= 260
    }
    return looksStalled || shortStub
}

/**
 * Умный бюджет истории под размер контекста модели (в символах), P2.
 * contextChars = токены * 2 (консервативно для русского текста, кода и tool-вывода);
 * резерв ответа = min(maxOutputTokens * 2, 32K); safety = 10% контекста;
 * бюджет = contextChars - systemChars - резерв - safety. Пол — 32K, потолок — 1M.
 * Неизвестный лимит (null/0) → прежний MAX_HISTORY_CHARS (поведение без изменений).
 */
internal fun resolveHistoryBudgetChars(contextLengthTokens: Long?, systemChars: Int, maxOutputTokens: Int = 32_768): Int {
    val tokens = contextLengthTokens?.takeIf { it > 0L } ?: return MAX_HISTORY_CHARS
    val ctxChars = (tokens * 2L).coerceAtMost(4_000_000_000L)
    val outputReserve = minOf(maxOutputTokens.coerceAtLeast(0) * 2L, 32_768L)
    val safety = ctxChars / 10L
    val budget = ctxChars - systemChars.coerceAtLeast(0) - outputReserve - safety
    return budget.coerceIn(32_000L, 1_000_000L).toInt()
}

/** Сигнатура tool-вызова для защиты от циклов: тип тега + начало сниппета (путь/команда). */
internal fun toolCallSignature(content: String): String? {
    val markers = listOf("<fs_read", "<fs_grep", "<fs_tree", "<fs_map", "<fs_patch", "<fs_write", "<termux_run", "<subagent", "<web_search", "<web_read")
    var best = -1
    var bestMarker = ""
    for (m in markers) {
        val idx = content.indexOf(m, ignoreCase = true)
        if (idx >= 0 && (best < 0 || idx < best)) {
            best = idx
            bestMarker = m
        }
    }
    if (best < 0) return null
    val end = minOf(content.length, best + 220)
    val snippet = content.substring(best, end).replace(Regex("""\s+"""), " ").trim()
    return bestMarker.lowercase() + "|" + snippet
}

/**
 * Защита от циклов агента: один и тот же tool-вызов 3 раза подряд в последних
 * [window] assistant-сообщениях (или 4 раза суммарно) — модель зациклилась.
 * Возвращает сигнатуру повтора или null.
 */
internal fun detectRepeatedToolLoop(msgs: List<Message>, window: Int = 6, threshold: Int = 3): String? {
    val sigs = msgs.filter { it.role == "assistant" }.takeLast(window).mapNotNull { toolCallSignature(it.content) }
    if (sigs.isEmpty()) return null
    var run = 1
    var prev: String? = null
    for (s in sigs) {
        if (s == prev) run++ else {
            run = 1
            prev = s
        }
        if (run >= threshold) return s
    }
    val frequent = sigs.groupingBy { it }.eachCount().entries.firstOrNull { it.value >= threshold + 1 }
    return frequent?.key
}
