package com.garickbox.deepapk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed class StreamEvent {
    data class Reasoning(val delta: String) : StreamEvent()
    data class Content(val delta: String) : StreamEvent()
    data class SearchInfo(val queries: Int) : StreamEvent()
    data class Error(val msg: String) : StreamEvent()
    data class Done(val usage: String = "", val truncated: Boolean = false) : StreamEvent()
}

data class BalanceInfo(val isAvailable: Boolean, val text: String)

object DeepSeekApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun fetchBalance(apiKey: String): BalanceInfo? {
        val key = apiKey.trim()
        if (key.isBlank()) return null
        return try {
            val req = Request.Builder()
                .url("https://api.deepseek.com/user/balance")
                .header("Authorization", "Bearer $key")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val obj = JSONObject(body)
                val avail = obj.optBoolean("is_available", false)
                val infos = obj.optJSONArray("balance_infos") ?: return BalanceInfo(avail, "0.00")
                val parts = mutableListOf<String>()
                for (i in 0 until infos.length()) {
                    val b = infos.getJSONObject(i)
                    val total = b.optString("total_balance", "0")
                    val curr = b.optString("currency", "")
                    if (total.isNotBlank()) parts.add("$total $curr".trim())
                }
                BalanceInfo(avail, parts.joinToString(" · ").ifBlank { "0.00" })
            }
        } catch (_: Exception) {
            null
        }
    }

    fun chatStream(
        settings: AppSettings,
        history: List<Message>,
        continuation: Boolean = false,
        cacheKey: String = ""
    ): Flow<StreamEvent> = callbackFlow {
        var callRef: Call? = null
        val prepared = history
            .filter { (it.role == "user" || it.role == "assistant") && (it.content.isNotBlank() || (it.role == "assistant" && it.reasoning.isNotBlank())) }
            .map { if (it.role == "assistant" && it.content.isBlank()) it.copy(content = "[обрыв]") else it }.toMutableList()
        if (continuation) prepared.add(Message(role = "user", content = if (prepared.lastOrNull()?.content == "[обрыв]") "Рассуждения оборвались. Сразу выдай ответ." else "Продолжи с места обрыва."))
        callRef = when (settings.provider) {
            "gemini" -> streamGemini(settings, prepared)
            "custom" -> { val b = settings.customBaseUrl.trim().trimEnd('/'); streamOpenAiCompat(settings, prepared, if (b.endsWith("/chat/completions")) b else "$b/chat/completions", settings.customApiKey, settings.customModel, false, cacheKey) }
            "kilo" -> streamOpenAiCompat(settings, prepared, "https://ai-gateway.kilo.ai/api/v1/chat/completions", settings.kiloApiKey.trim().ifBlank { "anonymous" }, settings.kiloModel, false, cacheKey)
            else -> streamOpenAiCompat(settings, prepared, "https://api.deepseek.com/chat/completions", settings.apiKey, settings.model, true, cacheKey)
        }
        close()
        awaitClose { callRef?.cancel() }
    }.flowOn(Dispatchers.IO)

    private fun ProducerScope<StreamEvent>.streamOpenAiCompat(
        settings: AppSettings, history: List<Message>, endpointUrl: String,
        rawKey: String, modelName: String, isDirect: Boolean, cacheKey: String = ""
    ): Call? {
        val key = rawKey.trim()
        if (key.isBlank()) { trySend(StreamEvent.Error("Не задан API-ключ (${settings.providerLabel()})")); return null }
        if (!endpointUrl.startsWith("http")) { trySend(StreamEvent.Error("Неверный Base URL")); return null }
        val arr = JSONArray()
        val caps0 = ModelCatalog.resolveCaps(settings.provider, modelName)
        if (settings.systemPrompt.isNotBlank()) arr.put(JSONObject().put("role", "system").put("content", settings.systemPrompt))
        history.forEach { m ->
            val contentAny: Any = if (m.images.isNotEmpty() && caps0.supportsVision) {
                val parts = JSONArray().put(JSONObject().put("type", "text").put("text", m.content))
                m.images.forEach { img -> parts.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:${img.mime};base64,${img.base64}"))) }
                parts
            } else m.content
            arr.put(JSONObject().put("role", m.role).put("content", contentAny))
        }
        val root = JSONObject().put("model", modelName.ifBlank { "deepseek/deepseek-v4.1-flash-1017" }).put("messages", arr).put("stream", true)
            .put("max_tokens", settings.maxTokens).put("stream_options", JSONObject().put("include_usage", true))
            .let { r ->
                val ml = modelName.lowercase()
                val dsThinking = isDirect || ml.contains("deepseek") || ml.contains("glm")
                val knownCaps = caps0.supportedParams.isNotEmpty()
                val wantThinking = settings.thinkingEnabled || caps0.supportsThinking
                var sentThinking = false
                if (!caps0.supportsThinking && knownCaps) {
                    // Живая модель из /models явно без reasoning — не шлём ни thinking, ни reasoning_effort
                } else if (dsThinking) {
                    r.put("thinking", JSONObject().put("type", if (wantThinking) "enabled" else "disabled"))
                    sentThinking = wantThinking
                } else if (wantThinking) {
                    when {
                        "reasoning_effort" in caps0.supportedParams -> r.put("reasoning_effort", "high")
                        "reasoning" in caps0.supportedParams -> r.put("reasoning", JSONObject().put("effort", "high"))
                        "include_reasoning" in caps0.supportedParams -> r.put("reasoning_effort", "high")
                        else -> r.put("reasoning_effort", "high")
                    }
                    sentThinking = true
                }
                if (!sentThinking) r.put("temperature", settings.temperature.toDouble())
                // P1: prompt_cache_key только для api.openai.com / openrouter.ai (см. PromptCachePolicy)
                PromptCachePolicy.cacheKeyFor(endpointUrl, cacheKey)?.let { ck -> r.put("prompt_cache_key", ck) }
                r
            }
        if (isDirect && settings.webSearchEnabled) root.put("tools", JSONArray().put(JSONObject().put("type", "deepseek_web_search")).put(JSONObject().put("type", "deepseek_read_url")))
        val req = Request.Builder().url(endpointUrl).header("Authorization", "Bearer $key").header("Content-Type", "application/json").post(root.toString().toRequestBody("application/json".toMediaType())).build()
        val call = client.newCall(req)
        var lastUsage = ""
        var truncated = false; var gotC = false; var gotR = false; var done = false
        var inThink = false; var thinkBuf = ""
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string()?.take(800) ?: ""
                    trySend(StreamEvent.Error("${settings.providerLabel()} ${resp.code}: $err"))
                } else {
                    val stream = resp.body?.byteStream()
                    if (stream == null) {
                        trySend(StreamEvent.Error("Пустой ответ сервера"))
                    } else {
                        BufferedReader(InputStreamReader(stream)).use { reader ->
                            while (isActive) {
                                val rawLine = reader.readLine() ?: break
                                val l = rawLine.trim()
                                if (!l.startsWith("data: ")) continue
                                val json = l.removePrefix("data: ").trim()
                                if (json == "[DONE]") {
                                    done = true
                                    if (!gotC && gotR) { trySend(StreamEvent.Done(lastUsage, true)); trySend(StreamEvent.Error("Рассуждения оборвались — нажми «⏭ Продолжить»")) } else if (!gotC) trySend(StreamEvent.Error("Соединение закрыто без ответа")) else trySend(StreamEvent.Done(lastUsage, truncated))
                                    break
                                }
                                try {
                                    val obj = JSONObject(json)
                                    val errObj = obj.optJSONObject("error")
                                    if (errObj != null) {
                                        done = true; trySend(StreamEvent.Error(errObj.optString("message", "API error"))); break
                                    }
                                    val usage = obj.optJSONObject("usage")
                                    if (usage != null) {
                                        val st = usage.optJSONObject("server_tool_use")
                                        val searches = st?.optInt("tool_search", 0) ?: 0
                                        if (searches > 0) trySend(StreamEvent.SearchInfo(searches))
                                        val pTok = usage.optInt("prompt_tokens", 0)
                                        val cTok = usage.optInt("completion_tokens", 0)
                                        val hit = usage.optInt("prompt_cache_hit_tokens", -1).let { if (it >= 0) it else usage.optJSONObject("prompt_tokens_details")?.optInt("cached_tokens", 0) ?: 0 }
                                        if (pTok > 0 || cTok > 0) lastUsage = "↑$pTok${if (pTok > 0 && hit > 0) " ⚡${hit * 100 / pTok}%" else ""} ↓$cTok"
                                    }
                                    val choice = obj.optJSONArray("choices")?.optJSONObject(0) ?: continue
                                    val finishReason = choice.optString("finish_reason", "")
                                    if (finishReason == "length") truncated = true
                                    val delta = choice.optJSONObject("delta") ?: continue
                                    val reasoning = delta.optString("reasoning_content", "").ifBlank { delta.optString("reasoning", "") }
                                    if (reasoning.isNotEmpty() && reasoning != "null") {
                                        gotR = true; trySend(StreamEvent.Reasoning(reasoning))
                                    }
                                    val content = delta.optString("content", "")
                                    if (content.isNotEmpty() && content != "null") {
                                        var rem = thinkBuf + content; thinkBuf = ""
                                        while (rem.isNotEmpty()) { val tag = if (inThink) "</think>" else "<think>"; val idx = rem.indexOf(tag); if (idx >= 0) { val seg = rem.substring(0, idx); if (seg.isNotEmpty()) { if (inThink) { gotR = true; trySend(StreamEvent.Reasoning(seg)) } else { gotC = true; trySend(StreamEvent.Content(seg)) } }; rem = rem.substring(idx + tag.length); inThink = !inThink } else { val h = suffixHold(rem, tag); val seg = if (h > 0) rem.dropLast(h) else rem; thinkBuf = if (h > 0) rem.takeLast(h) else ""; if (seg.isNotEmpty()) { if (inThink) { gotR = true; trySend(StreamEvent.Reasoning(seg)) } else { gotC = true; trySend(StreamEvent.Content(seg)) } }; rem = "" } }
                                    }
                                } catch (_: Exception) {
                                }
                            }
                        }
                        if (isActive && !done) { if (!gotC && gotR) { trySend(StreamEvent.Done(lastUsage, true)); trySend(StreamEvent.Error("Рассуждения оборвались — нажми «⏭ Продолжить»")) } else if (!gotC) trySend(StreamEvent.Error("Соединение закрыто без ответа")) else trySend(StreamEvent.Done(lastUsage, truncated)) }
                    }
                }
                Unit
            }
        } catch (_: SocketTimeoutException) {
            if (isActive) trySend(StreamEvent.Error("Таймаут ответа сервера (120с)"))
        } catch (e: Exception) {
            if (isActive) {
                trySend(StreamEvent.Error(e.message ?: "unknown"))
            }
        }
        return call
    }
    private fun suffixHold(s: String, tag: String): Int {
    val maxK = minOf(s.length, tag.length - 1)
    for (k in maxK downTo 1) if (tag.startsWith(s.takeLast(k))) return k
    return 0
}

    private fun ProducerScope<StreamEvent>.emitEnd(gotC: Boolean, gotR: Boolean, u: String, tr: Boolean) {
        if (!gotC && gotR) { trySend(StreamEvent.Done(u, true)); trySend(StreamEvent.Error("Рассуждения оборвались — нажми «⏭ Продолжить»")) }
        else if (!gotC) trySend(StreamEvent.Error("Соединение закрыто без ответа"))
        else trySend(StreamEvent.Done(u, tr))
    }

    private fun ProducerScope<StreamEvent>.streamGemini(st: AppSettings, hist: List<Message>): Call? {
        val key = st.geminiApiKey.trim()
        if (key.isBlank()) { trySend(StreamEvent.Error("Не задан API-ключ (Google Gemini)")); return null }
        val mdl = st.geminiModel.trim().ifBlank { "gemini-4-hydrogen" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/${URLEncoder.encode(mdl, "UTF-8")}:streamGenerateContent?alt=sse"
        val cts = JSONArray()
        val gcaps = ModelCatalog.resolveCaps(st.provider, mdl)
        val wantG = st.thinkingEnabled || gcaps.supportsThinking
        hist.forEach { m ->
            val r = if (m.role == "assistant") "model" else "user"
            val parts = JSONArray().put(JSONObject().put("text", m.content))
            if (gcaps.supportsVision) m.images.forEach { img -> parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", img.mime).put("data", img.base64))) }
            val l = if (cts.length() > 0) cts.getJSONObject(cts.length() - 1) else null
            if (l != null && l.optString("role") == r) { val arrP = l.getJSONArray("parts"); for (pi in 0 until parts.length()) arrP.put(parts.optJSONObject(pi)) }
            else cts.put(JSONObject().put("role", r).put("parts", parts))
        }
        val gen = JSONObject().put("maxOutputTokens", st.maxTokens)
        if (!wantG) gen.put("temperature", st.temperature.toDouble())
        val tc = JSONObject().put("includeThoughts", wantG)
        if (mdl.startsWith("gemini-2.5")) tc.put("thinkingBudget", if (wantG) 8192 else 0)
        else tc.put("thinkingLevel", if (wantG) "high" else "low")
        val root = JSONObject().put("contents", cts).put("generationConfig", gen.put("thinkingConfig", tc))
        if (st.systemPrompt.isNotBlank()) root.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", st.systemPrompt))))
        if (st.webSearchEnabled) root.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        val req = Request.Builder().url(url).header("x-goog-api-key", key).header("Content-Type", "application/json").post(root.toString().toRequestBody("application/json".toMediaType())).build()
        val call = client.newCall(req)
        var lu = ""; var tr = false; var gotC = false; var gotR = false; var done = false; var sc = 0
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) trySend(StreamEvent.Error("Gemini ${resp.code}: ${resp.body?.string()?.take(800) ?: ""}"))
                else resp.body?.byteStream()?.let { sm ->
                    BufferedReader(InputStreamReader(sm)).use { r ->
                        while (isActive) {
                            val ln = (r.readLine() ?: break).trim()
                            if (!ln.startsWith("data: ")) continue
                            val j = ln.removePrefix("data: ").trim(); if (j == "[DONE]") break
                            try {
                                val o = JSONObject(j)
                                val eo = o.optJSONObject("error")
                                if (eo != null) { done = true; trySend(StreamEvent.Error(eo.optString("message", "Gemini API error"))); break }
                                o.optJSONObject("usageMetadata")?.let { u ->
                                    val p0 = u.optInt("promptTokenCount", 0)
                                    val c0 = u.optInt("candidatesTokenCount", 0) + u.optInt("thoughtsTokenCount", 0)
                                    val h0 = u.optInt("cachedContentTokenCount", 0)
                                    if (p0 > 0 || c0 > 0) lu = "↑$p0${if (p0 > 0 && h0 > 0) " ⚡${h0 * 100 / p0}%" else ""} ↓$c0"
                                }
                                val cnd = o.optJSONArray("candidates")?.optJSONObject(0) ?: continue
                                if (cnd.optString("finishReason") == "MAX_TOKENS") tr = true
                                cnd.optJSONObject("groundingMetadata")?.optJSONArray("webSearchQueries")?.let { q -> if (q.length() > sc) { sc = q.length(); trySend(StreamEvent.SearchInfo(sc)) } }
                                val pts = cnd.optJSONObject("content")?.optJSONArray("parts") ?: continue
                                for (i in 0 until pts.length()) {
                                    val pt = pts.optJSONObject(i) ?: continue
                                    val tx = pt.optString("text", "")
                                    if (tx.isNotEmpty()) { if (pt.optBoolean("thought", false)) { gotR = true; trySend(StreamEvent.Reasoning(tx)) } else { gotC = true; trySend(StreamEvent.Content(tx)) } }
                                }
                            } catch (_: Exception) {}
                        }
                    }
                    if (isActive && !done) emitEnd(gotC, gotR, lu, tr)
                } ?: trySend(StreamEvent.Error("Пустой ответ сервера"))
                Unit
            }
        } catch (_: SocketTimeoutException) { if (isActive) trySend(StreamEvent.Error("Таймаут ответа сервера (120с)")) }
        catch (e: Exception) { if (isActive) trySend(StreamEvent.Error(e.message ?: "unknown")) }
        return call
    }



}
