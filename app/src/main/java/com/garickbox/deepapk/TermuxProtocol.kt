package com.garickbox.deepapk

// Вынесено из ProjectFs.kt (размоноличивание T1) — парсинг <termux_run> без изменений.
// Исполнение команд живёт в TermuxBridge.kt (замороженный контракт, не трогать).

data class TermuxCmd(val cmd: String, val rangeStart: Int)

fun extractTermuxCmds(raw: String): List<TermuxCmd> {
    if (!raw.contains("<termux_run", ignoreCase = true) && !raw.contains("DSML")) return emptyList()
    val text = normalizeDsml(raw)
    if (!text.contains("<termux_run", ignoreCase = true)) return emptyList()
    val out = mutableListOf<TermuxCmd>()
    val cmdLimit = 4000
    val pairedRanges = mutableListOf<IntRange>()
    Regex("""<termux_run((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*>([\s\S]*?)</termux_run>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            pairedRanges.add(m.range)
            val c = m.groupValues[2].trim()
            if (c.isNotBlank()) out.add(TermuxCmd(if (c.length > cmdLimit) "echo 'TERMUX CMD TOO LONG: ${c.length} chars > $cmdLimit limit'" else c, m.range.first))
        }
    Regex("""<termux_run((?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?)\s*/>""", RegexOption.IGNORE_CASE)
        .findAll(text).forEach { m ->
            if (pairedRanges.any { it.contains(m.range.first) }) return@forEach
            val c = ProjectFs.parseAttrs(m.groupValues[1])["cmd"].orEmpty().trim()
            if (c.isNotBlank()) out.add(TermuxCmd(if (c.length > cmdLimit) "echo 'TERMUX CMD TOO LONG: ${c.length} chars > $cmdLimit limit'" else c, m.range.first))
        }
    return out.sortedBy { it.rangeStart }.distinctBy { it.cmd }
}

fun stripTermuxTags(input: String): String =
    input.replace(Regex("""<termux_run(?:\s+(?:[^>"'/]|"[^"]*"|'[^']*')*)?\s*(?:/>|>[\s\S]*?</termux_run>)""",
        RegexOption.IGNORE_CASE), "")
