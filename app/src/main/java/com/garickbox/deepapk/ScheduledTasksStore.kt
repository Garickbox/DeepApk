package com.garickbox.deepapk

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Хранилище автоматизаций (стадия 3): список ScheduledTask в SharedPreferences JSON. */
internal object ScheduledTasksStore {
    private const val PREF = "deepapk_automations"
    private const val KEY = "tasks"

    fun load(ctx: Context): List<ScheduledTask> {
        return try {
            val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                ScheduledTask(
                    id = id,
                    title = o.optString("title"),
                    prompt = o.optString("prompt"),
                    intervalMinutes = o.optInt("intervalMinutes", 0),
                    enabled = o.optBoolean("enabled", true),
                    createdAtMs = o.optLong("createdAtMs"),
                    lastRunAtMs = o.optLong("lastRunAtMs")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(ctx: Context, tasks: List<ScheduledTask>) {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("prompt", t.prompt)
                    .put("intervalMinutes", t.intervalMinutes)
                    .put("enabled", t.enabled)
                    .put("createdAtMs", t.createdAtMs)
                    .put("lastRunAtMs", t.lastRunAtMs)
            )
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}
