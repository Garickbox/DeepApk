package com.garickbox.deepapk

/** Один факт пользовательской памяти (стадия 3). */
internal data class MemoryFact(
    val id: String,
    val text: String,
    val createdAtMs: Long
)

/**
 * Память фактов пользователя: распознавание «запомни …», поиск, дедупликация
 * и блок для инъекции в промпт. Чистая логика без Android API.
 */
internal object UserMemoryPolicy {
    private const val PREFIX = "запомни"

    /** Текст факта из «запомни [,|:] [что] …» или null, если это не запрос на запоминание. */
    fun extractFactRequest(input: String): String? {
        val trimmed = input.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith(PREFIX)) return null
        val after = trimmed.getOrNull(PREFIX.length)
        if (after != null && after.isLetter()) return null
        var rest = trimmed.substring(PREFIX.length).trim()
        rest = rest.removePrefix(",").trim().removePrefix(":").trim()
        if (rest.lowercase().startsWith("что ")) rest = rest.substring(4).trim()
        return rest.takeIf { it.isNotBlank() }
    }

    /** Поиск по фактам: пустой запрос — все; иначе все токены запроса должны встретиться в тексте. */
    fun searchFacts(facts: List<MemoryFact>, query: String): List<MemoryFact> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return facts
        return facts.filter { f -> tokens.all { f.text.lowercase().contains(it) } }
    }

    /** Дедупликация по нормализованному тексту: остаётся самая свежая версия, порядок — по времени. */
    fun dedupe(facts: List<MemoryFact>): List<MemoryFact> {
        val byText = linkedMapOf<String, MemoryFact>()
        facts.forEach { f ->
            val key = f.text.trim().lowercase()
            if (key.isEmpty()) return@forEach
            val prev = byText[key]
            if (prev == null || f.createdAtMs > prev.createdAtMs) byText[key] = f
        }
        return byText.values.sortedBy { it.createdAtMs }
    }

    /** Блок фактов для динамического хвоста промпта; пустая строка, если фактов нет. */
    fun factPromptBlock(facts: List<MemoryFact>, maxChars: Int = 2000): String {
        if (facts.isEmpty()) return ""
        val sb = StringBuilder("Факты о пользователе из памяти приложения (учитывай, но не цитируй дословно без нужды):")
        for (f in facts) {
            val line = "\n- ${f.text.trim()}"
            if (sb.length + line.length > maxChars) break
            sb.append(line)
        }
        return sb.toString()
    }
}
