package com.garickbox.deepapk

/**
 * Подготовка текста для озвучки (стадия 3): вырезает код-блоки и markdown-разметку,
 * режет длинный текст на TTS-чанки по предложениям. Чистая логика без Android API.
 */
internal object VoicePolicy {

    fun cleanForSpeech(text: String): String {
        var s = text
        s = Regex("```[\\s\\S]*?(```|$)").replace(s, " код ")
        s = Regex("`([^`]*)`").replace(s, "$1")
        s = Regex("!\\[[^\\]]*]\\([^)]*\\)").replace(s, "")
        s = Regex("\\[([^\\]]*)]\\([^)]*\\)").replace(s, "$1")
        s = Regex("https?://\\S+").replace(s, "")
        s = Regex("(?m)^\\s{0,3}#{1,6}\\s*").replace(s, "")
        s = s.replace("**", "").replace("__", "").replace("~~", "")
        s = Regex("\\s+").replace(s, " ").trim()
        return s
    }

    fun speakChunks(text: String, maxChars: Int = 1200): List<String> {
        val clean = cleanForSpeech(text)
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= maxChars) return listOf(clean)
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        val sentences = clean.split(Regex("(?<=[.!?])\\s+"))
        for (sentence in sentences) {
            var rest = sentence
            while (rest.isNotEmpty()) {
                val room = maxChars - current.length
                if (rest.length <= room) {
                    if (current.isNotEmpty()) current.append(' ')
                    current.append(rest)
                    rest = ""
                } else if (current.isNotEmpty()) {
                    chunks.add(current.toString())
                    current.setLength(0)
                } else {
                    chunks.add(rest.take(maxChars))
                    rest = rest.drop(maxChars)
                }
            }
        }
        if (current.isNotEmpty()) chunks.add(current.toString())
        return chunks
    }
}
