package com.yawstar.utubedownloader

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Patch 96: looks for a new release of the app on GitHub (Settings > About > Check for updates).
 * The releases are published at https://github.com/YawStar/U-Tube-Downloader-Android/releases ; the newest one that is not a
 * draft / pre-release is compared with the installed version (the tag of the release, for example v1.0.1, against versionName).
 */
object AppUpdate {
    const val REPO = "YawStar/U-Tube-Downloader-Android"
    const val RELEASES_URL = "https://github.com/YawStar/U-Tube-Downloader-Android/releases"

    class Result(
        val error: String? = null,
        val tag: String = "",
        val notes: String = "",
        val pageUrl: String = RELEASES_URL,
        val apkUrl: String? = null,
        val apkName: String? = null,
        val apkSize: Long = 0L,
        val newer: Boolean = false,
        val published: String = "",
    )

    /** Patch 107: the newer release found when the app was opened (null = none / not checked). The Home bell shows while this is set. */
    var found by mutableStateOf<Result?>(null)
        private set
    /** The tag the person chose to Ignore: no bell for that version (a still newer one shows again). */
    var ignoredTag by mutableStateOf("")
        private set
    private var started = false

    /** Is there a new version to tell about (newer than the installed one and not ignored)? */
    fun visible(): Boolean = found?.let { it.error == null && it.newer && it.tag != ignoredTag } == true

    /** Called once when the app opens: looks at GitHub in the background. A failed check (no internet) is tried again next time. */
    suspend fun checkOnStart(ctx: Context, current: String) {
        if (started) return
        ignoredTag = ctx.getSharedPreferences("yawstar", Context.MODE_PRIVATE).getString("ignored_app_tag", "") ?: ""
        val r = check(current)
        if (r.error == null) { started = true; found = if (r.newer) r else null }
    }

    fun ignore(ctx: Context) {
        val t = found?.tag ?: return
        ctx.getSharedPreferences("yawstar", Context.MODE_PRIVATE).edit().putString("ignored_app_tag", t).apply()
        ignoredTag = t
    }

    suspend fun check(current: String): Result = withContext(Dispatchers.IO) {
        try {
            val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 10000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "YawStar-U-Tube-Downloader")
            val code = c.responseCode
            if (code == 404) { c.disconnect(); return@withContext Result(error = "No release has been published yet.") }
            if (code == 403 || code == 429) {
                c.disconnect()
                return@withContext Result(error = "GitHub is limiting requests right now. Try again in a little while.")
            }
            if (code !in 200..299) { c.disconnect(); return@withContext Result(error = "GitHub answered with error $code.") }
            val body = c.inputStream.bufferedReader().use { it.readText() }
            c.disconnect()

            val j = JSONObject(body)
            val tag = j.optString("tag_name")
            val apk = pickApk(j)
            val r = Result(
                tag = tag,
                notes = j.optString("body").trim().take(1500),
                pageUrl = j.optString("html_url").ifBlank { RELEASES_URL },
                apkUrl = apk?.optString("browser_download_url")?.ifBlank { null },
                apkName = apk?.optString("name")?.ifBlank { null },
                apkSize = apk?.optLong("size") ?: 0L,
                newer = isNewer(tag, current),
                published = j.optString("published_at").substringBefore('T'),
            )
            AppLog.add("UPDATE", "latest release $tag, installed $current, newer=${r.newer}, apk=${r.apkName}")
            r
        } catch (e: Exception) {
            AppLog.add("UPDATE", "check failed: ${e.message}")
            Result(error = "Could not reach GitHub. Check the internet connection.")
        }
    }

    /** The APK of the release that fits this phone: the first of the phone's CPU types (arm64-v8a ...), else the universal one. */
    private fun pickApk(release: JSONObject): JSONObject? {
        val assets = release.optJSONArray("assets") ?: return null
        val apks = (0 until assets.length()).map { assets.getJSONObject(it) }.filter { it.optString("name").endsWith(".apk", true) }
        for (abi in Build.SUPPORTED_ABIS) {
            // "x86" must not match "x86_64": the name has to stop at a letter / digit / underscore border
            val re = Regex("(?<![A-Za-z0-9_])" + Regex.escape(abi) + "(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)
            apks.firstOrNull { re.containsMatchIn(it.optString("name")) }?.let { return it }
        }
        return apks.firstOrNull { it.optString("name").contains("universal", true) } ?: apks.firstOrNull()
    }

    private fun nums(v: String): List<Int>? {
        val m = Regex("""(\d+)(?:\.(\d+))?(?:\.(\d+))?""").find(v) ?: return null
        return m.groupValues.drop(1).map { it.toIntOrNull() ?: 0 }
    }

    /** v1.0.1 (or 1.0.1) is newer than 1.0.0. A tag that has no version number counts as new when it is not the same text. */
    fun isNewer(tag: String, current: String): Boolean {
        val a = nums(tag) ?: return tag.trim().removePrefix("v").removePrefix("V") != current.trim()
        val b = nums(current) ?: return true
        for (i in 0 until 3) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }
}
