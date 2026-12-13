package com.yawstar.utubedownloader

import android.content.ClipboardManager
import android.content.Context

/** Clipboard monitor: offers to download when a video link has just been copied. */
object ClipMonitor {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("yawstar", Context.MODE_PRIVATE)

    fun enabled(ctx: Context) = prefs(ctx).getBoolean("clip_monitor", true)
    fun setEnabled(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean("clip_monitor", on).apply() }

    /** The last link we already offered / used, so the same link is not offered again and again. */
    fun isHandled(ctx: Context, url: String) = prefs(ctx).getString("clip_last", null) == url
    fun markHandled(ctx: Context, url: String) { prefs(ctx).edit().putString("clip_last", url).apply() }

    /** First http(s) link in the clipboard, or null. Android only allows this while the app is in the foreground. */
    fun readUrl(ctx: Context): String? {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        val text = clip.getItemAt(0).coerceToText(ctx)?.toString() ?: return null
        return Regex("https?://\\S+").find(text)?.value
    }

    private val hosts = listOf("youtube.com", "youtu.be", "facebook.com", "fb.watch", "fb.com", "instagram.com",
        "tiktok.com", "twitter.com", "x.com", "vimeo.com", "dailymotion.com", "twitch.tv", "reddit.com",
        "bilibili.com", "soundcloud.com")

    /**
     * Patch 65: is this address a page that has something to download (a video / post / reel), not a site's home page or a feed?
     * Used to show the Download button of the in-app browser only on such pages. Unknown sites always count (no way to tell).
     */
    fun isDownloadPage(url: String): Boolean {
        val u = try { android.net.Uri.parse(url) } catch (_: Exception) { return false }
        val scheme = u.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        val host = (u.host ?: return false).lowercase()
        val path = (u.path ?: "/").trimEnd('/')
        fun h(vararg n: String) = n.any { host == it || host.endsWith(".$it") }
        fun p(re: String) = Regex(re, RegexOption.IGNORE_CASE).containsMatchIn(path)
        return when {
            h("youtu.be") -> path.length > 1
            h("youtube.com") -> (path == "/watch" && !u.getQueryParameter("v").isNullOrEmpty()) ||
                p("^/(shorts|live|embed|clip|v)/[^/]+")
            h("fb.watch") -> path.length > 1
            h("facebook.com", "fb.com") -> !u.getQueryParameter("v").isNullOrEmpty() || !u.getQueryParameter("story_fbid").isNullOrEmpty() ||
                p("/(videos|reel|reels|share|posts|permalink|photo|photos|stories|watch/live)(/|$)|story\\.php")
            h("instagram.com") -> p("^/([^/]+/)?(p|reel|reels|tv|stories)/[^/]+")
            h("tiktok.com") -> if (host.startsWith("vm.") || host.startsWith("vt.")) path.length > 1 else p("/(video|v|photo)/\\d+|^/t/[^/]+")
            h("twitter.com", "x.com") -> p("/status(es)?/\\d+")
            h("vimeo.com") -> p("^/(.+/)?\\d{5,}")
            h("dailymotion.com") -> p("^/video/")
            h("twitch.tv") -> p("^/videos/\\d+|/clip/[^/]+") || p("^/[^/]+/clip/")
            h("reddit.com") -> p("/comments/")
            h("bilibili.com") -> p("^/video/")
            h("soundcloud.com") -> path.trim('/').split('/').size >= 2
            else -> true
        }
    }

    /** Only links from known video sites trigger the popup (a copied Google link should not). */
    fun looksLikeVideo(url: String): Boolean {
        val host = android.net.Uri.parse(url).host?.lowercase() ?: return false
        return hosts.any { host == it || host.endsWith(".$it") }
    }
}
