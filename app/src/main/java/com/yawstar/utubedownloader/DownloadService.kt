package com.yawstar.utubedownloader

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*

/** Keeps the process alive and shows a notification while downloads are running. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onBind(i: Intent?): IBinder? = null

    private fun notif(text: String, pct: Int): Notification =
        NotificationCompat.Builder(this, "dl")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("YawStar U-Tube Downloader")
            .setContentText(Lang.tr(text))
            .setProgress(100, pct, pct == 0)
            .setOngoing(true).setOnlyAlertOnce(true).build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("dl", Lang.tr("Downloads"), NotificationManager.IMPORTANCE_LOW))
        ServiceCompat.startForeground(this, 1, notif("Starting...", 0),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        if (job == null) job = scope.launch {
            while (true) {
                val active = Downloads.items.filter { it.running }
                if (active.isEmpty()) break
                val pct = (active.map { it.progress }.average() * 100).toInt()
                // Patch 108: a re-encode (Convert to H.264 / AVC) is called Converting, not download
                val conv = active.count { it.converting }
                val text = when {
                    conv == 0 -> "${active.size} download(s) • $pct%"
                    conv == active.size -> "$conv converting • $pct%"
                    else -> "${active.size - conv} download(s), $conv converting • $pct%"
                }
                nm.notify(1, notif(text, pct))
                delay(1000)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
