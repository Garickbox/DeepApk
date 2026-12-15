package com.garickbox.deepapk

// Вынесено из ProjectFs.kt (размоноличивание T1) — поведение без изменений.

// ===== DSML tolerance (DeepSeek tool-call tokens) =====
internal fun normalizeDsml(input: String): String {
    if (!input.contains("DSML")) return input
    val bar = "[\uFF5C|]{2,3}"
    val invokeRe = Regex(
        "<\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*invoke\\s+name=\"(\\w+)\">([\\s\\S]*?)</\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*invoke>",
        RegexOption.IGNORE_CASE
    )
    val paramRe = Regex(
        "<\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*parameter\\s+name=\"(\\w+)\"[^>]*>([\\s\\S]*?)</\\s*" + bar + "\\s*DSML\\s*" + bar + "\\s*parameter>",
        RegexOption.IGNORE_CASE
    )
    return invokeRe.replace(input) { m ->
        val name = m.groupValues[1].lowercase()
        val ps = paramRe.findAll(m.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2].trim() }
        when (name) {
            "fs_read" -> {
                val pa = ps["path"] ?: return@replace m.value
                val st = ps["start"] ?: "1"
                val en = ps["end"] ?: "150"
                "<fs_read path=\"$pa\" start=\"$st\" end=\"$en\"/>"
            }
            "fs_tree" -> {
                val pa = ps["path"] ?: ""
                if (pa.isBlank()) "<fs_tree/>" else "<fs_tree path=\"$pa\"/>"
            }
            "fs_grep" -> {
                val pat = ps["pattern"] ?: return@replace m.value
                val pa = ps["path"] ?: ""
                if (pa.isBlank()) "<fs_grep pattern=\"$pat\"/>" else "<fs_grep pattern=\"$pat\" path=\"$pa\"/>"
            }
            "fs_patch", "fs_write" -> {
                val pa = ps["path"] ?: return@replace m.value
                val body = ps["content"] ?: ps["text"] ?: ps["body"] ?: ""
                "<" + name + " path=\"$pa\">" + body + "</" + name + ">"
            }
            "termux_run" -> {
                val cmd = ps["cmd"] ?: ps["command"] ?: return@replace m.value
                "<termux_run>$cmd</termux_run>"
            }
            else -> m.value
        }
    }
}

// Blank = валидная (root для tree, весь проект для grep).
// true — только очевидный мусор: "X", "...", ".", "??".
internal fun isPlaceholderPath(input: String): Boolean {
    val s = input.trim()
    if (s.isEmpty()) return false
    // Заглушка = ТОЛЬКО из точек/звёздочек/знаков вопроса ('..', '...', '???')
    // Короткие имена ('a', 'b', 'X') — валидные имена файлов без расширения.
    if (s.all { it == '.' || it == '\u2026' || it == '*' || it == '?' || it == '_' }) return true
    return false
}
