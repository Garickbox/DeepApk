package com.garickbox.deepapk

// Вынесено из ProjectFs.kt (размоноличивание T1) — парсинг <subagent> без изменений.
// Исполнение субагентов живёт в SubagentRunner.kt.

data class SubagentTask(val name: String, val role: String, val task: String)

fun extractSubagentTasks(rawText: String): List<SubagentTask> {
    if (!rawText.contains("<subagent", ignoreCase = true) && !rawText.contains("DSML")) return emptyList()
    val text = normalizeDsml(rawText)
    if (!text.contains("<subagent", ignoreCase = true)) return emptyList()
    val out = mutableListOf<Pair<Int, SubagentTask>>()
    val pairedRanges = mutableListOf<IntRange>()

    Regex("""<subagent((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*>([\s\S]*?)</subagent>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            pairedRanges.add(m.range)
            val attrs = ProjectFs.parseAttrs(m.groupValues[1])
            val name = attrs["name"].orEmpty().trim().ifBlank { "sub" }
            val role = attrs["role"].orEmpty().trim().ifBlank { "scout" }
            val task = m.groupValues[2].trim()
            if (task.isNotBlank()) out.add(m.range.first to SubagentTask(name, role, task))
        }

    Regex("""<subagent((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*/>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            if (pairedRanges.any { it.contains(m.range.first) }) return@forEach
            val attrs = ProjectFs.parseAttrs(m.groupValues[1])
            val name = attrs["name"].orEmpty().trim().ifBlank { "sub" }
            val role = attrs["role"].orEmpty().trim().ifBlank { "scout" }
            val task = attrs["task"].orEmpty().trim()
            if (task.isNotBlank()) out.add(m.range.first to SubagentTask(name, role, task))
        }

    return out.sortedBy { it.first }.map { it.second }.take(3)
}

fun stripSubagentTags(rawText: String, summary: String): String {
    var cleaned = normalizeDsml(rawText)
        .replace(Regex("""<subagent(?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?\s*(?:/>|>[\s\S]*?</subagent>)""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
    if (cleaned.isBlank() && summary.isNotBlank()) cleaned = "— субагенты: $summary"
    return cleaned
}
