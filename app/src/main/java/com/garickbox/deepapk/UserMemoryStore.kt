package com.garickbox.deepapk

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Хранилище фактов памяти (стадия 3): JSON-массив в SharedPreferences. */
internal object UserMemoryStore {
    private const val PREF = "deepapk_memory"
    private const val KEY = "facts"

    fun load(ctx: Context): List<MemoryFact> {
        return try {
            val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val text = o.optString("text").trim()
                if (text.isEmpty()) return@mapNotNull null
                MemoryFact(
                    id = o.optString("id").ifBlank { o.optLong("createdAtMs").toString() },
                    text = text,
                    createdAtMs = o.optLong("createdAtMs")
                )
            }
            UserMemoryPolicy.dedupe(parsed)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(ctx: Context, facts: List<MemoryFact>) {
        val clean = UserMemoryPolicy.dedupe(facts)
        val arr = JSONArray()
        clean.forEach { f ->
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("text", f.text)
                    .put("createdAtMs", f.createdAtMs)
            )
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun add(ctx: Context, facts: List<MemoryFact>, fact: MemoryFact): List<MemoryFact> {
        val next = UserMemoryPolicy.dedupe(facts + fact)
        save(ctx, next)
        return next
    }
}
