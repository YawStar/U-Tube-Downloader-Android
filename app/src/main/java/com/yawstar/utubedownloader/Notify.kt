package com.yawstar.utubedownloader

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Patch 94: a notification when a download (or a "Convert to H.264") is finished or has failed.
 * The running progress notification belongs to DownloadService; this one stays in the notification list until it is tapped or swiped away.
 * Settings > Downloads > "Download notifications" switches it off; it also needs the notification permission (asked in the setup wizard).
 */
object DlNotify {
    private const val CHANNEL = "result"

    /** Called when [item] has stopped running. Does nothing for a cancelled item, or when the app starts another download for it (re-download). */
    fun result(app: Context, item: DlItem) {
        try {
            if (!Prefs.notifyDone(app) || item.cancelled) return
            val failed = item.failed
            val ok = !failed && item.progress >= 1f
            if (!ok && !failed) return
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val nm = app.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(NotificationChannel(CHANNEL, Lang.tr("Download results"), NotificationManager.IMPORTANCE_DEFAULT))
            val name = if (item.incognito) Lang.tr("Incognito download") else item.title
            val head = Lang.tr(when {
                item.isConvert -> if (ok) "Converted" else "Conversion failed"
                ok -> "Downloaded"
                else -> "Download failed"
            })
            val big = if (ok) name else name + "\n" + Lang.tr(item.status.removePrefix("Failed: "))
            val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)
                ?.apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED }
            val pi = launch?.let { PendingIntent.getActivity(app, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
            val n = NotificationCompat.Builder(app, CHANNEL)
                .setSmallIcon(if (ok) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
                .setContentTitle(head)
                .setContentText(name)
                .setStyle(NotificationCompat.BigTextStyle().bigText(big))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setCategory(if (ok) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_ERROR)
                .build()
            nm.notify((item.id.hashCode() and 0x7fffffff) + 1000, n)
        } catch (e: Exception) {
            AppLog.add("NOTIFY", "could not show the notification: " + (e.message ?: e.javaClass.simpleName))
        }
    }
}
