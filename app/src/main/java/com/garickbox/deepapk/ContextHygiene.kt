package com.garickbox.deepapk

/**
 * Гигиена контекста и авто-компакция (P3) — чистые политики без Android API.
 * Адаптировано из Aether (MIT, Copyright (c) 2026 Sanuu7): agent/ContextHygiene.kt
 * и agent/HistoryCompactor.kt (лимиты transcript/summary, срез от последнего summary).
 * Отличие DeepApk: summary-сообщение идёт с ролью "user", потому что DeepSeekApi
 * фильтрует историю в user/assistant; сам summary-запрос выполняет ChatScreen.
 */
internal object ContextHygiene {
    const val COMPACTION_PREFIX = "[Auto-compacted context: summary of the earlier conversation]"
    const val MAX_TRANSCRIPT_CHARS = 24_000
    const val MAX_MESSAGE_CHARS = 4_000
    const val COMPACTION_THRESHOLD_PERCENT = 90

    fun needsCompaction(historyChars: Int, budget: Int): Boolean {
        if (budget <= 0 || historyChars <= 0) return false
        return historyChars.toLong() * 100L > budget.toLong() * COMPACTION_THRESHOLD_PERCENT
    }

    fun lastSummaryIndex(msgs: List<Message>): Int =
        msgs.indexOfLast { it.content.startsWith(COMPACTION_PREFIX) }

    fun sliceFromLastSummary(msgs: List<Message>): List<Message> {
        val idx = lastSummaryIndex(msgs)
        return if (idx >= 0) msgs.subList(idx, msgs.size).toList() else msgs
    }

    fun makeSummaryMessage(summary: String): Message =
        Message(role = "user", content = "$COMPACTION_PREFIX\n${summary.trim()}")

    /**
     * Детерминированная склейка "role: content" для summary-запроса.
     * Reasoning и картинки не участвуют (они не лежат в content); каждое сообщение
     * режется до MAX_MESSAGE_CHARS, вся склейка — до limitChars.
     */
    fun buildCompactionTranscript(msgs: List<Message>, limitChars: Int = MAX_TRANSCRIPT_CHARS): String {
        if (limitChars <= 0) return ""
        val sb = StringBuilder()
        for (m in msgs) {
            val text = m.content.trim()
            if (text.isBlank()) continue
            val capped = if (text.length > MAX_MESSAGE_CHARS) text.take(MAX_MESSAGE_CHARS) + " …[обрезано]" else text
            val line = "${m.role}: $capped\n"
            if (sb.length + line.length > limitChars) {
                val room = limitChars - sb.length
                if (room > 0) sb.append(line.take(room))
                break
            }
            sb.append(line)
        }
        return sb.toString().trim()
    }

    /** Хвост истории в пределах [budgetChars] символов; последнее сообщение включается всегда. */
    fun retainedTail(msgs: List<Message>, budgetChars: Int): List<Message> {
        if (msgs.isEmpty()) return msgs
        if (budgetChars <= 0) return msgs.takeLast(1)
        var total = 0
        var start = msgs.size
        for (i in msgs.indices.reversed()) {
            val len = msgs[i].content.length
            if (start < msgs.size && total + len > budgetChars) break
            total += len
            start = i
        }
        return msgs.subList(start, msgs.size).toList()
    }
}
