package com.yawstar.utubedownloader

import android.app.Application
import android.util.Log
import java.io.File
import java.util.Date
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
        try {
            YoutubeDL.getInstance().init(this)
            FFmpeg.getInstance().init(this)
        } catch (e: Exception) { e.printStackTrace() }
        // YouTube changes often: always refresh the yt-dlp engine at startup.
        Prefs.init(this)
        Lang.load(this)          // Patch 79: app language
        Cookies.refresh(this)
        Backup.autoIfNeeded(this)
        Downloads.updateEngine(this)
    }

    /** Patch 20: saves the stack trace of any crash, and shows it in the Log tab the next time the app starts. */
    private fun installCrashLogger() {
        val f = File(filesDir, "last_crash.txt")
        try {
            if (f.exists()) {
                AppLog.add("CRASH", "Last crash:\n" + f.readText().take(3000))
                f.delete()
            }
        } catch (_: Throwable) {}
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try { f.writeText("${Date()} thread=${t.name}\n" + Log.getStackTraceString(e)) } catch (_: Throwable) {}
            prev?.uncaughtException(t, e)
        }
    }
}
