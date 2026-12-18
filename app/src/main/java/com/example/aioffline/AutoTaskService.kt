package com.example.aioffline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.PowerManager
import java.util.UUID

/** Only registered by A05. The user's active turn owns the service, never the reverse.
 * A dead process cannot silently replay a command, and stale notification actions cannot stop a later turn.
 * Lifecycle and callbacks live on the main thread. */
internal class AutoTaskService : Service() {
    companion object {
        private const val CHANNEL = "a05_active_task"
        private const val ID = 523
        /** A05.42: no 10-minute cap any more. A turn stops when the user taps Dừng, after IDLE_MS with nothing new, or after LIMIT_MS. */
        const val LIMIT_MS = 3 * 60 * 60_000L
        const val IDLE_MS = 20 * 60_000L

        /** Why a turn stops itself now ([began]: its start, [changed]: the last new text or step), or null: it goes on. */
        fun stopReason(now: Long, began: Long, changed: Long): String? = when {
            now - began >= LIMIT_MS -> "Đã dừng sau 3 giờ."
            now - changed >= IDLE_MS -> "Đã dừng: 20 phút không có tiến triển."
            else -> null
        }
        private var active: String? = null
        private var stopTurn: (() -> Unit)? = null
        /** startForeground has run for the live service. Stopping a service started with startForegroundService before that crashes the app. */
        private var foreground = false

        fun start(context: Context, stop: () -> Unit): String? {
            val id = UUID.randomUUID().toString()
            active = id
            stopTurn = stop
            return try {
                context.startForegroundService(Intent(context, AutoTaskService::class.java).putExtra("turn", id))
                id
            } catch (_: RuntimeException) {
                active = null
                stopTurn = null
                null
            }
        }

        fun finish(context: Context, id: String?) {
            if (id == null || id != active) return
            active = null
            stopTurn = null
            // A turn that ends before onStartCommand: the service goes foreground there, sees no active turn and stops itself.
            if (foreground) context.stopService(Intent(context, AutoTaskService::class.java))
        }

        fun connected(context: Context) = runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            cm?.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        }.getOrDefault(false)
    }

    private var lock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra("turn")
        if (intent?.action == "stop") {
            // Sent by the notification with startService (no foreground promise), so no startForeground is needed here.
            if (active != null && id == active) stopTurn?.invoke() else if (!foreground) stopSelf(startId)
            return START_NOT_STICKY
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, AutoTaskService::class.java)
            .setAction("stop").setData(android.net.Uri.parse("axt:turn/$id")).putExtra("turn", id), PendingIntent.FLAG_IMMUTABLE)
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, "AI tự hành", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("A XT AI đang làm việc")
            .setContentText("Chạm để xem tiến độ hoặc duyệt bước tiếp theo.")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(Notification.Action.Builder(null, "Dừng", stop).build()).build()
        try {
            // Always keep the startForegroundService promise first, even for a turn that already ended.
            startForeground(ID, notification)
            foreground = true
        } catch (_: RuntimeException) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (active == null || id != active) {
            if (active == null) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId) }
            return START_NOT_STICKY
        }
        release()
        lock = getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Axt:Turn")
            ?.apply { acquire(LIMIT_MS) }
        return START_NOT_STICKY
    }

    private fun release() {
        lock?.let { if (it.isHeld) it.release() }
        lock = null
    }

    override fun onDestroy() {
        foreground = false
        release()
        super.onDestroy()
    }
}
