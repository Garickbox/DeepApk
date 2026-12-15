package com.garickbox.deepapk

/**
 * Явная очередь steering (стадия 2): уточнения во время стрима копятся записями,
 * разделёнными "\n---\n" (совместимо с прежней склейкой одной строкой).
 * Чистая логика без Android API: split/join/enqueue/remove/preview.
 */
internal object SteeringQueue {
    const val SEPARATOR = "\n---\n"

    fun splitEntries(queued: String): List<String> =
        queued.split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }

    fun joinEntries(entries: List<String>): String =
        entries.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(SEPARATOR)

    fun count(queued: String): Int = splitEntries(queued).size

    fun enqueue(queued: String, text: String): String {
        val clean = text.trim()
        if (clean.isEmpty()) return queued
        val entries = splitEntries(queued)
        return joinEntries(entries + clean)
    }

    fun removeAt(queued: String, index: Int): String {
        val entries = splitEntries(queued)
        if (index !in entries.indices) return queued
        return joinEntries(entries.toMutableList().also { it.removeAt(index) })
    }

    /** Однострочное превью записи для чипа очереди (60 симв. + «…»). */
    fun previewOf(entry: String): String {
        val oneLine = entry.replace(Regex("\\s+"), " ").trim()
        return if (oneLine.length > 60) oneLine.take(60) + "…" else oneLine
    }
}
