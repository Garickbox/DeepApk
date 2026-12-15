package com.garickbox.deepapk

/**
 * Экспорт чата в Markdown (стадия 4): заголовок, метаданные, сообщения по ролям;
 * reasoning — блочной цитатой, картинки отмечаются счётчиком (base64 в экспорт не пишем).
 * Чистые строки без Android API.
 */
internal object ChatExportPolicy {

    fun exportMarkdown(session: ChatSession, generatedAt: String): String = buildString {
        append("# ").append(session.title.ifBlank { "Чат" }).append("\n\n")
        append("_Экспортировано из DeepApk · ").append(generatedAt)
            .append(" · сообщений: ").append(session.messages.size).append("_\n")
        session.messages.forEach { m ->
            append("\n---\n\n## ").append(if (m.role == "user") "Вы" else "DeepApk").append("\n\n")
            if (m.reasoning.isNotBlank()) {
                append("> Рассуждение:\n")
                m.reasoning.lineSequence().forEach { append("> ").append(it).append("\n") }
                append("\n")
            }
            val body = m.content.trim()
            if (body.isNotEmpty()) append(body).append("\n")
            if (m.images.isNotEmpty()) {
                append("\n_[вложений с изображениями: ").append(m.images.size).append(" — в экспорт не включены]_\n")
            }
            if (m.usage.isNotBlank()) append("\n_Usage: ").append(m.usage).append("_\n")
        }
    }

    fun safeFileName(title: String, fallback: String = "chat"): String {
        val cleaned = title.trim()
            .replace(Regex("[^A-Za-z0-9А-Яа-яЁё _-]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")
        val base = cleaned.take(40).ifBlank { fallback }
        return "$base.md"
    }
}
