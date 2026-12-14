package com.garickbox.deepapk

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object ModelsApi {
    private const val PREF = "deepapk_models_cache"
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val badWords = listOf("lyria", "whisper", "tts", "embedding", "image", "audio", "rerank", "moderation", "dall-e", "stable-diffusion")

    private fun endpoints(s: AppSettings): Pair<String, String> = when (s.provider) {
        "kilo" -> "https://ai-gateway.kilo.ai/api/v1/models" to (s.kiloApiKey.trim().ifBlank { "anonymous" })
        "custom" -> {
            val b = s.customBaseUrl.trim().trimEnd('/')
            val u = if (b.endsWith("/chat/completions")) b.removeSuffix("/chat/completions") + "/models" else "$b/models"
            u to s.customApiKey.trim()
        }
        "gemini" -> "https://generativelanguage.googleapis.com/v1beta/models" to s.geminiApiKey.trim()
        else -> "https://api.deepseek.com/models" to s.apiKey.trim()
    }

    private fun parseParams(each: JSONObject): Set<String> {
        val out = mutableSetOf<String>()
        val sp = each.optJSONArray("supported_parameters")
        if (sp != null) for (i in 0 until sp.length()) out.add(sp.optString(i).trim())
        return out
    }

    private fun parseOpenAi(root: JSONObject, provider: String): List<ModelMeta> {
        val arr = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<ModelMeta>()
        val notChat = setOf("lyria", "whisper", "tts", "embedding", "toolcall", "rerank")
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim(); if (id.isBlank() || id.startsWith("~")) continue
            val low = id.lowercase(); if (badWords.any { low.contains(it) }) continue
            if (notChat.any { low.contains(it) }) continue
            val pr = o.optJSONObject("pricing")
            val free = o.optBoolean("isFree", false) || (pr != null && pr.opt("prompt")?.toString()?.toDoubleOrNull() == 0.0 && pr.opt("completion")?.toString()?.toDoubleOrNull() == 0.0)
            val params = parseParams(o)
            val thinking = params.any { it.contains("reasoning") } || low.contains("reasoner") || low.contains("qwq") || low.contains("deepseek-r") || low.contains("glm") || low.contains("beam")
            val arch = o.optJSONObject("architecture")
            val modalities = arch?.optJSONArray("input_modalities")
            var vision = false
            if (modalities != null) for (j in 0 until modalities.length()) if (modalities.optString(j) == "image") vision = true
            if (low.contains("-vl")) vision = true
            val ctxLen = o.optLong("context_length", o.optLong("contextWindow", 0L))
            val caps = ModelCapabilities(free, thinking, vision, "tools" in params || params.isEmpty(), ctxLen, params)
            out.add(ModelMeta(id, if (free) "FREE · ${provider.uppercase()}" else provider.uppercase(), "Чат-модель ($provider)", "Контекст: ${ModelCatalog.formatContext(ctxLen).ifBlank { "—" }}", "0.2", caps))
        }
        return out
    }

    private fun parseGemini(root: JSONObject): List<ModelMeta> {
        val arr = root.optJSONArray("models") ?: return emptyList()
        val out = mutableListOf<ModelMeta>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val full = o.optString("name").trim(); if (full.isBlank()) continue
            val id = full.removePrefix("models/")
            val methods = o.optJSONArray("supportedGenerationMethods")
            var gen = false
            if (methods != null) for (j in 0 until methods.length()) if (methods.optString(j) == "generateContent") gen = true
            if (!gen && methods != null) continue
            val ctxLen = o.optLong("inputTokenLimit", 0L)
            val caps = ModelCapabilities(false, id.startsWith("gemini-"), id.startsWith("gemini-"), true, ctxLen, emptySet())
            out.add(ModelMeta(id, "GEMINI", "Генерация/чат Gemini", "Контекст: ${ModelCatalog.formatContext(ctxLen).ifBlank { "—" }}", "0.2", caps))
        }
        return out
    }

    fun fetchAndCache(ctx: Context, s: AppSettings): List<ModelMeta>? {
        return try {
            val (url, key) = endpoints(s)
            val req = Request.Builder().url(url).header("Accept", "application/json").apply { if (key.isNotBlank()) { if (s.provider == "gemini") header("x-goog-api-key", key) else header("Authorization", "Bearer $key") } }.build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string() ?: return null)
                val list = if (s.provider == "gemini") parseGemini(root) else parseOpenAi(root, s.provider)
                if (list.isEmpty()) return null
                val sorted = ModelCatalog.sortModels(s.provider, list)
                sorted.forEach { ModelCatalog.registerCaps(it) }
                val arr = org.json.JSONArray()
                sorted.forEach { m ->
                    val c = m.caps ?: ModelCapabilities()
                    arr.put(JSONObject().put("id", m.id).put("tag", m.tag).put("fitsFor", m.fitsFor).put("limits", m.limits).put("recTemp", m.recTemp)
                        .put("isFree", c.isFree).put("thinking", c.supportsThinking).put("vision", c.supportsVision).put("tools", c.supportsTools)
                        .put("ctx", c.contextLength).put("params", org.json.JSONArray(c.supportedParams.toList())))
                }
                ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(s.provider, arr.toString()).apply()
                sorted
            }
        } catch (_: Exception) { null }
    }

    fun loadCached(ctx: Context, provider: String): List<ModelMeta> {
        return try {
            val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(provider, null) ?: return emptyList()
            val arr = org.json.JSONArray(raw); val out = mutableListOf<ModelMeta>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val paramsArr = o.optJSONArray("params")
                val ps = mutableSetOf<String>()
                if (paramsArr != null) for (j in 0 until paramsArr.length()) ps.add(paramsArr.optString(j))
                val caps = ModelCapabilities(o.optBoolean("isFree"), o.optBoolean("thinking"), o.optBoolean("vision"), o.optBoolean("tools", true), o.optLong("ctx"), ps)
                val meta = ModelMeta(o.optString("id"), o.optString("tag"), o.optString("fitsFor"), o.optString("limits"), o.optString("recTemp", "0.2"), caps)
                ModelCatalog.registerCaps(meta)
                out.add(meta)
            }
            out
        } catch (_: Exception) { emptyList() }
    }

    fun clearCache(ctx: Context, provider: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(provider).apply()
    }
}