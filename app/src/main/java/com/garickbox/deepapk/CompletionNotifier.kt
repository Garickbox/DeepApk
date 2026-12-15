package com.garickbox.deepapk

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/** Уведомления о завершении длинных прогонов (стадия 2) — зеркалит паттерн DocxEngine.postDocNotification. */
internal object CompletionNotifier {
    private const val CH_ID = "deepapk_completion"

    fun notifyAgent(ctx: Context, worker: FleetWorkerState) {
        val now = System.currentTimeMillis()
        if (!CompletionNotifyPolicy.shouldNotifyAgent(worker, now)) return
        post(
            ctx,
            CompletionNotifyPolicy.agentTitle(worker),
            CompletionNotifyPolicy.agentText(worker, now),
            (worker.id % 100_000L).toInt() + 1000
        )
    }

    fun notifyAutomation(ctx: Context, title: String, prompt: String) {
        post(ctx, "⏰ Автоматизация: $title", prompt.take(160), 7777)
    }

    fun notifyTermux(ctx: Context, durationMs: Long, exitCode: Int?) {
        if (!CompletionNotifyPolicy.shouldNotifyTermux(durationMs, exitCode)) return
        post(ctx, CompletionNotifyPolicy.termuxTitle(), CompletionNotifyPolicy.termuxText(durationMs, exitCode ?: -1), 4242)
    }

    private fun post(ctx: Context, title: String, text: String, id: Int) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CH_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CH_ID, "Завершение фоновых задач", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pi = PendingIntent.getActivity(
                ctx, title.hashCode(), openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val n = Notification.Builder(ctx, CH_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(id, n)
        } catch (_: Exception) {
        }
    }
}
