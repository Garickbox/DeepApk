package com.garickbox.deepapk

/**
 * Stream-prep перед ходом модели (вынесено из ChatScreen.startStream без смены поведения):
 * P1 — статичный префикс + динамический хвост отдельным сообщением, P3 — план авто-компакции.
 * Чистые функции без Android API; сетевой вызов summary и расчёт бюджета P2
 * (resolveHistoryBudgetChars) остаются в ChatScreen.
 */
internal object StreamPrep {

    /** P1: глобальный доп. промпт из настроек; пустой, если пользователь не менял дефолт. */
    fun extraGlobalPrompt(settingsPrompt: String, defaultPrompt: String): String =
        if (settingsPrompt.trim() == defaultPrompt.trim()) "" else settingsPrompt.trim()

    /** T4: приписка режима подтверждения правок поверх SAF-аддендума. */
    fun withWriteConfirmNote(fsAddendum: String, writeConfirm: Boolean): String =
        if (writeConfirm && fsAddendum.isNotBlank()) {
            fsAddendum + "\nРЕЖИМ ПОДТВЕРЖДЕНИЯ ПРАВОК: fs_patch/fs_write НЕ применятся сразу — пользователь увидит диалог и нажмёт «Применить» или «Отклонить». Решение придёт следующим сообщением."
        } else {
            fsAddendum
        }

    /** P1: склейка динамического хвоста запроса из двух частей. */
    fun combinedDynamicExtra(extraGlobal: String, fsAddendumFinal: String): String =
        listOf(extraGlobal, fsAddendumFinal).filter { it.isNotBlank() }.joinToString("\n\n")

    /** P3: сохранённая компакция устарела при откате continue-хода назад за покрытый счётчик. */
    fun compactionStale(coveredCount: Int, continueTargetIdx: Int?): Boolean =
        continueTargetIdx != null && coveredCount > continueTargetIdx

    /** P3: базовая история = summary-сообщение + непокрытый хвост rawHistory. */
    fun baseHistory(rawHistory: List<Message>, compactionSummary: String, compactionCoveredCount: Int): List<Message> =
        if (compactionSummary.isNotBlank()) {
            listOf(ContextHygiene.makeSummaryMessage(compactionSummary)) +
                rawHistory.drop(compactionCoveredCount.coerceIn(0, rawHistory.size))
        } else {
            rawHistory
        }

    data class CompactionPlan(
        val tail: List<Message>,
        val transcript: String
    ) {
        /** Сколько сообщений исходного rawHistory покрывает этот summary. */
        fun coveredCount(rawHistorySize: Int): Int = (rawHistorySize - tail.size).coerceAtLeast(0)

        fun compactedHistory(summary: String): List<Message> =
            listOf(ContextHygiene.makeSummaryMessage(summary)) + shrinkStaleToolOutputs(tail)
    }

    /**
     * P3: план авто-компакции или null — порог 90% бюджета не превышен либо
     * транскрипт старше части пуст. Хвост — 55% бюджета; прежнее summary-сообщение
     * из старой части не попадает в транскрипт (его текст уже даёт compactionSummary).
     */
    fun compactionPlan(baseHistory: List<Message>, historyBudget: Int, compactionSummary: String, force: Boolean = false): CompactionPlan? {
        val baseChars = baseHistory.sumOf { it.content.length }
        if (!force && !ContextHygiene.needsCompaction(baseChars, historyBudget)) return null
        val tailBudget = (historyBudget * 55 / 100).coerceAtLeast(1)
        val tail = ContextHygiene.retainedTail(baseHistory, tailBudget)
        val olderAll = baseHistory.take(baseHistory.size - tail.size)
        val older = if (olderAll.firstOrNull()?.content?.startsWith(ContextHygiene.COMPACTION_PREFIX) == true) olderAll.drop(1) else olderAll
        val transcript = ContextHygiene.buildCompactionTranscript(
            (if (compactionSummary.isNotBlank()) listOf(Message(role = "user", content = compactionSummary)) else emptyList()) + older
        )
        return if (transcript.isNotBlank()) CompactionPlan(tail, transcript) else null
    }

    /** P1: финальная история запроса — continuation режет trailing assistant, динамический хвост уходит отдельным сообщением. */
    fun requestHistory(historySlice: List<Message>, combinedExtra: String, continuation: Boolean): List<Message> {
        val requestBase = if (continuation && historySlice.lastOrNull()?.role == "assistant") historySlice.dropLast(1) else historySlice
        return if (combinedExtra.isNotBlank()) {
            requestBase + Message(role = "user", content = "[Служебные подсказки текущего хода — не повторяй их дословно пользователю]\n$combinedExtra")
        } else {
            requestBase
        }
    }

    /** Снапшот Fleet-пульта по подготовленной истории (учёт usage запроса здесь нет — его проставляет ChatScreen). */
    fun fleetSnapshot(staticSystemChars: Int, combinedExtraChars: Int, historySlice: List<Message>, prevUsage: String, historyBudgetChars: Int = 0): FleetContextSnapshot =
        FleetContextSnapshot(
            systemChars = staticSystemChars,
            dynamicChars = combinedExtraChars,
            historyChars = historySlice.sumOf { it.content.length },
            attachmentsChars = historySlice.sumOf { m -> m.images.sumOf { img -> img.toString().length } },
            usage = prevUsage,
            historyBudgetChars = historyBudgetChars
        )
}
