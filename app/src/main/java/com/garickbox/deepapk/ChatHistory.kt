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
