package com.garickbox.deepapk

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object KiloCatalog {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val badWords = listOf("lyria", "whisper", "tts", "embedding", "embed", "toolcall", "rerank", "moderation")

    fun fetchFreeModels(): List<ModelMeta> {
        return try {
            val req = Request.Builder().url("https://ai-gateway.kilo.ai/api/v1/models").header("Accept", "application/json").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = JSONObject(resp.body?.string() ?: return emptyList())
                val arr = root.optJSONArray("data") ?: return emptyList()
                val out = mutableListOf<ModelMeta>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").trim(); if (id.isBlank() || id.startsWith("~")) continue
                    val low = id.lowercase(); if (badWords.any { low.contains(it) }) continue
                    val pr = o.optJSONObject("pricing") ?: continue
                    val pp = pr.opt("prompt")?.toString()?.toDoubleOrNull(); val pc = pr.opt("completion")?.toString()?.toDoubleOrNull()
                    if (pp == null || pc == null || pp != 0.0 || pc != 0.0) continue
                    val ctxLen = o.optLong("context_length", 0L)
                    val ctxLbl = when { ctxLen >= 1_000_000 -> "${ctxLen / 1_000_000}M"; ctxLen >= 1000 -> "${ctxLen / 1000}K"; ctxLen > 0 -> ctxLen.toString(); else -> "Free" }
                    out.add(ModelMeta(id, "Free · Kilo", "Бесплатная чат-модель с Kilo API", "Kilo · $ctxLbl", "0.2"))
                }
                out.sortedBy { it.id }
            }
        } catch (_: Exception) { emptyList() }
    }
}