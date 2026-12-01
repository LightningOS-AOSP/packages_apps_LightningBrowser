package com.lightning.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap

/**
 * Foreground dataSync service with a partial WakeLock so both normal file
 * downloads and offline translation model downloads continue reliably when
 * the app is backgrounded or the screen is turned off.
 */
class BackgroundDownloadService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
            setReferenceCounted(false)
            acquire(60 * 60 * 1000L) // safety cap: 60 minutes; released in onDestroy
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (activeTasks.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = buildNotification(this)
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "lightning_active_downloads"
        private const val COMPLETE_CHANNEL_ID = "lightning_completed_downloads"
        private const val SITE_CHANNEL_ID = "lightning_site_notifications"
        private const val NOTIFICATION_ID = 4102
        private const val WAKE_LOCK_TAG = "LightningBrowser:BackgroundDownload"
        private const val ACTION_SYNC = "com.lightning.browser.action.SYNC_DOWNLOADS"

        private data class TaskInfo(val title: String, val progress: Int = -1)

        private val activeTasks = ConcurrentHashMap<String, TaskInfo>()

        @Volatile
        private var lastNotifyMs = 0L

        fun acquire(context: Context, key: String, title: String) {
            val appCtx = context.applicationContext
            activeTasks[key] = TaskInfo(title = title, progress = -1)
            runCatching {
                appCtx.startForegroundService(Intent(appCtx, BackgroundDownloadService::class.java).setAction(ACTION_SYNC))
            }
        }

        fun updateProgress(context: Context, key: String, title: String, progress: Int) {
            val prev = activeTasks[key] ?: return
            val clamped = progress.coerceIn(-1, 100)
            activeTasks[key] = TaskInfo(title = title, progress = clamped)
            val now = SystemClock.elapsedRealtime()
            val force = (prev.progress < 0 && clamped >= 0) || clamped >= 100
            if (!force && now - lastNotifyMs < 400L) return
            lastNotifyMs = now
            val appCtx = context.applicationContext
            ensureChannel(appCtx)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (activeTasks.isNotEmpty()) {
                runCatching { nm.notify(NOTIFICATION_ID, buildNotification(appCtx)) }
            }
        }

        fun showCompleted(context: Context, key: String, title: String, subtitle: String = "Download complete") {
            val appCtx = context.applicationContext
            ensureExtraChannels(appCtx)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appCtx,
                key.hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = Notification.Builder(appCtx, COMPLETE_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
            val notifId = 5000 + (key.hashCode() and 0x7FFF)
            runCatching { nm.notify(notifId, notif) }
        }

        fun showSiteNotification(
            context: Context,
            origin: String,
            title: String,
            body: String,
            tag: String = "",
        ) {
            val appCtx = context.applicationContext
            ensureExtraChannels(appCtx)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val idSeed = if (tag.isNotBlank()) "$origin:$tag" else "$origin:${SystemClock.elapsedRealtime()}"
            val pendingIntent = PendingIntent.getActivity(
                appCtx,
                idSeed.hashCode(),
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val host = runCatching { android.net.Uri.parse(origin).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: origin
            val notif = Notification.Builder(appCtx, SITE_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title.ifBlank { host })
                .setContentText(body.ifBlank { host })
                .setSubText(host)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
            val notifId = 40000 + (idSeed.hashCode() and 0x7FFF)
            runCatching { nm.notify(notifId, notif) }
        }

        fun release(context: Context, key: String) {
            activeTasks.remove(key)
            val appCtx = context.applicationContext
            if (activeTasks.isEmpty()) {
                runCatching { appCtx.stopService(Intent(appCtx, BackgroundDownloadService::class.java)) }
            } else {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (nm != null) {
                    runCatching { nm.notify(NOTIFICATION_ID, buildNotification(appCtx)) }
                }
            }
        }

        private fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Background downloads",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Keeps active downloads running while the screen is off"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }

        private fun ensureExtraChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(COMPLETE_CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        COMPLETE_CHANNEL_ID,
                        "Completed downloads",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply {
                        description = "Notifies when file or model downloads finish"
                    },
                )
            }
            if (nm.getNotificationChannel(SITE_CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        SITE_CHANNEL_ID,
                        "Website notifications",
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply {
                        description = "Notifications sent by websites you allow"
                    },
                )
            }
        }

        private fun buildNotification(context: Context): Notification {
            val snapshot = activeTasks.values.toList()
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val title: String
            val text: String
            val progress: Int
            if (snapshot.size <= 1) {
                val item = snapshot.firstOrNull()
                title = item?.title ?: "Downloading…"
                val p = item?.progress ?: -1
                progress = p
                text = if (p >= 0) "Downloading… $p%" else "Downloading…"
            } else {
                title = "Downloading ${snapshot.size} items"
                text = snapshot.firstOrNull()?.title.orEmpty()
                val known = snapshot.mapNotNull { it.progress.takeIf { p -> p >= 0 } }
                progress = if (known.isNotEmpty()) known.sum() / known.size else -1
            }

            val builder = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progress.coerceAtLeast(0), progress < 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }
            return builder.build()
        }
    }
}
