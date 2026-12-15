package com.garickbox.deepapk

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Планировщик автоматизаций (стадия 3): неточные повторяющиеся алармы без SCHEDULE_EXACT_ALARM. */
internal object AutomationScheduler {

    fun scheduleAll(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        ScheduledTasksStore.load(ctx).filter { it.enabled }.forEach { task ->
            val intervalMs = task.intervalMinutes.coerceAtLeast(1).toLong() * 60_000L
            runCatching {
                am.setInexactRepeating(
                    AlarmManager.RTC_WAKEUP,
                    AutomationPolicy.nextRunAtMs(task, now),
                    intervalMs,
                    pendingIntent(ctx, task.id)
                )
            }
        }
    }

    fun cancelAll(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ScheduledTasksStore.load(ctx).forEach { task ->
            runCatching { am.cancel(pendingIntent(ctx, task.id)) }
        }
    }

    private fun pendingIntent(ctx: Context, taskId: String): PendingIntent {
        val intent = Intent(ctx, AutomationReceiver::class.java).apply {
            putExtra("taskId", taskId)
        }
        return PendingIntent.getBroadcast(
            ctx, taskId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/** Приёмник аларма: ставит задачу сообщением в активную сессию (стрим запустит ChatScreen при открытии). */
class AutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra("taskId").orEmpty()
        if (taskId.isBlank()) return
        val tasks = ScheduledTasksStore.load(context)
        val task = tasks.firstOrNull { it.id == taskId } ?: return
        val now = System.currentTimeMillis()
        if (!AutomationPolicy.isDue(task, now)) return
        try {
            val sessions = ChatStore.loadSessions(context)
            if (sessions.isNotEmpty()) {
                val activeId = ChatStore.getActiveSessionId(context)
                var idx = sessions.indexOfFirst { it.id == activeId }
                if (idx < 0) idx = 0
                val s = sessions[idx]
                val updated = s.copy(
                    messages = s.messages + Message(role = "user", content = AutomationPolicy.automationMessage(task)),
                    updatedAt = now
                )
                sessions[idx] = updated
                ChatStore.saveSessionAndIndexAsync(context, updated, sessions)
            }
        } catch (_: Exception) {
        }
        ScheduledTasksStore.save(context, tasks.map { if (it.id == taskId) AutomationPolicy.markedRun(it, now) else it })
        CompletionNotifier.notifyAutomation(context, task.title, task.prompt)
    }
}
