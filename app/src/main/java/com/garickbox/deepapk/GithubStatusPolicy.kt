package com.garickbox.deepapk

/**
 * GitHub-интеграция из приложения (стадия 3): разбор slug репозитория и
 * форматирование статуса последнего коммита/CI. Чистая логика;
 * сетевой слой — GithubApi.
 */
internal object GithubStatusPolicy {

    /** "owner/repo" из URL/slug ("https://github.com/o/r.git", "git@github.com:o/r", "o/r"); null если не разобрать. */
    fun parseRepoSlug(input: String): String? {
        var s = input.trim()
        if (s.isEmpty()) return null
        s = s.removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("git@github.com:")
        s = s.removeSuffix(".git").trim('/')
        val parts = s.split("/").filter { it.isNotBlank() }
        if (parts.size != 2) return null
        if (parts.any { !Regex("[A-Za-z0-9_.-]+").matches(it) }) return null
        return parts.joinToString("/")
    }

    fun formatCommitLine(sha: String, dateIso: String, message: String): String {
        val short = sha.take(7)
        val day = dateIso.take(10)
        val firstLine = message.lineSequence().firstOrNull()?.trim().orEmpty()
        return if (day.isNotBlank()) "$short · $day · $firstLine" else "$short · $firstLine"
    }

    fun formatRunLine(status: String, conclusion: String?): String = when {
        status != "completed" -> "CI: $status"
        conclusion == "success" -> "CI: ✅ success"
        conclusion == "failure" -> "CI: ❌ failure"
        conclusion.isNullOrBlank() -> "CI: completed"
        else -> "CI: $conclusion"
    }
}
