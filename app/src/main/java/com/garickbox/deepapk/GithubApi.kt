package com.garickbox.deepapk

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class GithubCommitStatus(val commitLine: String, val runLine: String?)

/** Минимальный клиент GitHub API (стадия 3): последний коммит main + его CI-run. */
internal object GithubApi {

    fun fetchLatestStatus(slug: String, token: String): GithubCommitStatus? {
        return try {
            val commit = getJson("https://api.github.com/repos/$slug/commits/main", token) ?: return null
            val sha = commit.optString("sha")
            val commitObj = commit.optJSONObject("commit")
            val date = commitObj?.optJSONObject("author")?.optString("date").orEmpty()
            val message = commitObj?.optString("message").orEmpty()
            val commitLine = GithubStatusPolicy.formatCommitLine(sha, date, message)
            val runs = getJson("https://api.github.com/repos/$slug/actions/runs?head_sha=$sha&per_page=1", token)
            val runObj = runs?.optJSONArray("workflow_runs")?.optJSONObject(0)
            val runLine = runObj?.let {
                GithubStatusPolicy.formatRunLine(
                    it.optString("status"),
                    it.optString("conclusion").takeIf { c -> c.isNotBlank() }
                )
            }
            GithubCommitStatus(commitLine, runLine)
        } catch (_: Exception) {
            null
        }
    }

    private fun getJson(url: String, token: String): JSONObject? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer ${token.trim()}")
            setRequestProperty("User-Agent", "DeepApk")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
