package com.yawstar.utubedownloader

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

/** One choice that REALLY exists for this video (read from yt-dlp's format list). */
class FormatOption(
    val title: String, val audio: Boolean, val selector: String, val size: Long, val desc: String,
    val safe: Boolean, val height: Int, val audioFormat: String?,
    /** MP3 bitrate in kbps (0 = not re-encoded). */
    val bitrate: Int = 0,
    /** Small tag next to the title, e.g. "Low" / "Slow". */
    val badge: String? = null,
    /** false = only listed in "More formats", not on the first sheet. */
    val primary: Boolean = true
) {
    val label: String get() = (if (audio) "🎵 " else "🎬 ") + title
}

class InfoResult(
    val title: String, val duration: Int, val options: List<FormatOption>, val client: String?, val thumbnail: String?,
    /** Patch 90: a file name made from the post text when the site's own title is only its name ("Facebook"); null = use the normal template. */
    val autoName: String? = null
) {
    val audios: List<FormatOption> get() = options.filter { it.audio }
    /** Music choices on the first sheet (Fast + Classic MP3); the other bitrates are in "More formats". */
    val mainAudios: List<FormatOption> get() = audios.filter { it.primary }
    val videos: List<FormatOption> get() = options.filter { !it.audio }
    private val pool: List<FormatOption> get() = videos.filter { it.safe }.ifEmpty { videos }
    /** "Fast" choice shown first: best H.264 up to 480p. */
    val quick: FormatOption? get() = pool.filter { it.height <= 480 }.maxByOrNull { it.height } ?: pool.minByOrNull { it.height }
    /** "High quality" choice: closest to 720p above the quick one. */
    val high: FormatOption? get() {
        val q = quick ?: return null
        return pool.filter { it.height > q.height }.minByOrNull { Math.abs(it.height - 720) }
    }
}

fun fmtSize(b: Long): String = when {
    b <= 0 -> ""
    b >= 1_000_000_000 -> "%.1f GB".format(b / 1e9)
    b >= 1_000_000 -> "%.1f MB".format(b / 1e6)
    else -> "%.1f KB".format(b / 1e3)
}

/** Patch 61: per-download changes made on the download card (null = use the Settings > Processing value). */
data class DlAdjust(
    val embedThumb: Boolean? = null, val saveThumb: Boolean? = null, val chapters: Boolean? = null,
    val embedSubs: Boolean? = null, val saveSubs: Boolean? = null, val autoSubs: Boolean? = null, val sponsor: Boolean? = null,
    val split: Boolean? = null, val sbMask: Int? = null,
    val cutStart: Double? = null, val cutEnd: Double? = null,
    val metadata: Boolean? = null, val avc: Boolean? = null,
    val incognito: Boolean? = null,
    val folderBase: String? = null, val folderName: String? = null)   // Patch 87: "Save to" > Change on the download card (this download only)      // Patch 83: Incognito for this download      // Patch 64: Embed metadata / Convert to AVC after downloaded      // Patch 63: Cut = download only this part (seconds)

class DlItem(val url: String, val option: FormatOption, val client: String?) {
    var adjust: DlAdjust? = null         // Patch 61: kept for Retry
    var customName: String? = null       // Patch 70: the name typed with the pencil, kept for Retry
    val id: String = UUID.randomUUID().toString()
    var title by mutableStateOf(url)
    var progress by mutableFloatStateOf(0f)
    var status by mutableStateOf("Queued")
    var running by mutableStateOf(true)
    var failed by mutableStateOf(false)
    var cancelled = false
    var thumb: String? = null            // Patch 21: thumbnail link of the video (shown on the Downloading row)
    var speed by mutableStateOf("")      // Patch 21: e.g. 771.00KiB/s
    var rawError: String = ""            // Patch 85: yt-dlp's own error line (the "Copy error" button)
    var needsLogin = false               // Patch 102: show the Sign in button on the failed row
    var incognito = false                // Patch 94: shown as "Incognito download" in the notification
    var isConvert = false                // Patch 36: a "Convert to H.264" job, not a download
    var onCancel: (() -> Unit)? = null   // Patch 36: stops the ffmpeg process of a convert job
    /** Patch 108: ffmpeg is re-encoding this item right now (Convert to H.264 job, or Convert to AVC after the download) - shown as Converting, not Downloading. */
    val converting: Boolean get() = running && !failed && (isConvert || status.startsWith("Converting"))
}

/** Builds the yt-dlp request and a printable copy of the command at the same time (for the Log tab). */
class Cmd(val req: YoutubeDLRequest, private val url: String) {
    private val sb = StringBuilder("yt-dlp")
    fun o(k: String, v: String? = null, show: String? = v) {
        if (v == null) req.addOption(k) else req.addOption(k, v)
        sb.append(' ').append(k)
        if (show != null) sb.append(' ').append(if (show.any { it == ' ' || it == '[' || it == '*' || it == '<' }) "\"$show\"" else show)
    }
    override fun toString() = "$sb $url"
}

class SavedFile(
    val name: String, val uri: Uri, val audio: Boolean,
    val size: Long = 0, val durationMs: Long = 0, val added: Long = 0,
    val path: String? = null      // Patch 111: Android 8/9 - the real file (LegacyStorage); null on Android 10+
)

object Downloads {
    val items = mutableStateListOf<DlItem>()
    var engine by mutableStateOf("Engine: starting...")
    var savedVersion by mutableIntStateOf(0)

    /** State of the yt-dlp engine update card in Settings > Updating. */
    enum class EngineState { IDLE, CHECKING, OK, FAILED }
    var engineState by mutableStateOf(EngineState.IDLE)
    var engineCheckedAt by mutableLongStateOf(0L)
    var engineVersion by mutableStateOf("")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engineLock = Mutex()
    private val speedRe = Regex("at\\s+(\\S+/s)")
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, InfoResult>>()
    /** Patch 73: link checks that are running right now (a prefetch and the format sheet share one yt-dlp run). */
    private val inflight = HashMap<String, Deferred<InfoResult>>()
    /** Patch 74: the quick (android_vr) result - fewer formats than [cache], which only holds complete results. */
    private val quickCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, InfoResult>>()
    private fun fresh(t: Long) = System.currentTimeMillis() - t < 20 * 60 * 1000L
    /** The best result known for a link: the complete one, else the quick one. */
    private fun cachedInfo(url: String): InfoResult? = cache[url]?.second ?: quickCache[url]?.second

    /** Patch 22: follows the wizard / Settings choices (check, auto-update, channel, custom fork). */
    fun updateEngine(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        val prefs = app.getSharedPreferences("yawstar", Context.MODE_PRIVATE)
        val repo = AppPrefs.repo(app)
        if (!force) {
            if (!AppPrefs.checkUpdates(app)) { engine = "Engine: update check is off"; return }
            val sameRepo = prefs.getString("engine_repo", null) == repo
            if (sameRepo && System.currentTimeMillis() - prefs.getLong("engine_updated", 0) < 12 * 3600 * 1000L) {
                engine = "Engine: updated recently ($repo)"
                return
            }
        }
        scope.launch {
            engineLock.withLock {
                val tag = AppPrefs.latestTag(app)
                if (tag != null) {
                    val now = System.currentTimeMillis()
                    prefs.edit().putLong("engine_checked", now).apply()
                    engineCheckedAt = now
                }
                if (!force && !AppPrefs.autoUpdate(app)) {
                    // check only: tell the user, install when they tap Update in Settings
                    engine = when {
                        tag == null -> "Engine: could not check for updates"
                        tag == prefs.getString("engine_tag", null) -> "Engine: up to date ($tag)"
                        else -> "Engine: new version $tag available - tap Update"
                    }
                } else {
                    engine = "Engine: updating yt-dlp..."
                    engine = try {
                        val r = YoutubeDL.getInstance().updateYoutubeDL(app, AppPrefs.channelObject(app))
                        val ed = prefs.edit().putLong("engine_updated", System.currentTimeMillis()).putString("engine_repo", repo)
                        if (tag != null) ed.putString("engine_tag", tag)
                        ed.apply()
                        if (tag != null) engineVersion = tag
                        "Engine ($repo): ${r?.name ?: "ok"}"
                    } catch (e: Exception) { "Engine update failed: ${e.message?.take(80)}" }
                }
            }
        }
    }

    /** "Check now" / channel change in Settings > Updating: check GitHub, install the newest yt-dlp and tell the user. */
    fun updateEngineNow(ctx: Context) {
        if (engineState == EngineState.CHECKING) return
        val app = ctx.applicationContext
        val prefs = app.getSharedPreferences("yawstar", Context.MODE_PRIVATE)
        engineState = EngineState.CHECKING
        scope.launch {
            engineLock.withLock {
                val repo = AppPrefs.repo(app)
                val label = AppPrefs.fork(app).ifBlank { AppPrefs.channel(app) }
                val tag = AppPrefs.latestTag(app)
                var msg: String
                try {
                    val r = YoutubeDL.getInstance().updateYoutubeDL(app, AppPrefs.channelObject(app))
                    val now = System.currentTimeMillis()
                    val ed = prefs.edit().putLong("engine_updated", now).putLong("engine_checked", now).putString("engine_repo", repo)
                    if (tag != null) ed.putString("engine_tag", tag)
                    ed.apply()
                    if (tag != null) engineVersion = tag
                    engineCheckedAt = now
                    engineState = EngineState.OK
                    engine = "Engine ($repo): ${r?.name ?: "ok"}"
                    msg = if (r?.name == "DONE") "Updated yt-dlp to $label@${tag ?: ""}" else "yt-dlp is already up to date"
                } catch (e: Exception) {
                    engineState = EngineState.FAILED
                    engine = "Engine update failed: ${e.message?.take(80)}"
                    msg = "Update failed: ${e.message?.take(80) ?: "unknown error"}"
                }
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    Lang.toast(app, msg, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun cancel(item: DlItem) {
        item.cancelled = true
        try { item.onCancel?.invoke() } catch (_: Exception) {}
        try { YoutubeDL.getInstance().destroyProcessById(item.id) } catch (_: Exception) {}
    }

    // ---------- format discovery ----------

    private fun attemptsFor(url: String): List<String?> =
        if (url.contains("youtu")) listOf(null, "android_vr", "visionos", "android", "tv", "web_embedded") else listOf(null)

    private fun isRetriable(e: Exception): Boolean {
        val m = e.message ?: ""
        return listOf("sign in", "not a bot", "precondition", "player response", "403",
            "not available", "no downloadable", "reloaded", "no video formats").any { m.contains(it, true) }
    }

    private val cookieLock = Any()

    /**
     * Patch 70: yt-dlp writes the cookie jar back to the file it was given when it ends. Two runs at the same time (a link check
     * and a download, or two downloads) would overwrite each other, so every run works on its own copy of cookies.txt. When the run
     * ends, the copy replaces cookies.txt only if cookies.txt has not been changed meanwhile (a sign-in, an import or another run).
     */
    private class CookieRun(private val orig: File, private val copy: File, private val stamp: Long) {
        fun finish() {
            try {
                synchronized(cookieLock) {
                    if (copy.exists() && copy.length() > 0 && orig.lastModified() == stamp) {
                        val t = File(orig.parentFile, orig.name + ".tmp")
                        copy.copyTo(t, overwrite = true)
                        if (!t.renameTo(orig)) { copy.copyTo(orig, overwrite = true); t.delete() }
                    }
                }
            } catch (_: Exception) { }
            try { copy.delete() } catch (_: Exception) { }
        }
    }

    private fun applyClient(app: Context, cmd: Cmd, client: String?, fast: Boolean = false): CookieRun? {
        // Patch 67: yt-dlp's own cache (YouTube player scripts, signatures) lives in the Cache folder (Settings > Folders)
        try { cmd.o("--cache-dir", ytdlpCacheDir(app).absolutePath) } catch (_: Exception) { }
        val ea = ArrayList<String>()
        if (client != null) ea.add("player_client=$client")
        if (fast) ea.add("skip=translated_subs")      // Patch 73: the link check does not need hundreds of translated subtitle entries
        if (ea.isNotEmpty()) cmd.o("--extractor-args", "youtube:" + ea.joinToString(";"))
        val ck = Cookies.file(app)
        if (!(Prefs.useCookies(app) && (client == null || client == "tv" || client == "web_embedded") && ck.exists())) return null
        return try {
            val copy = File(app.cacheDir, "cookies-" + UUID.randomUUID() + ".txt")
            val stamp = ck.lastModified()
            ck.copyTo(copy, overwrite = true)
            cmd.o("--cookies", copy.absolutePath, show = "<cookies.txt>")
            CookieRun(ck, copy, stamp)
        } catch (_: Exception) {
            cmd.o("--cookies", ck.absolutePath, show = "<cookies.txt>")
            null
        }
    }

    private fun secs(since: Long) = "%.1f".format((System.currentTimeMillis() - since) / 1000.0)

    private fun shared(key: String, block: suspend () -> InfoResult): Deferred<InfoResult> = synchronized(inflight) {
        inflight[key] ?: scope.async(start = CoroutineStart.LAZY) {
            try { block() } finally { synchronized(inflight) { inflight.remove(key) } }
        }.also { inflight[key] = it; it.start() }
    }

    /** The complete link check (every format the default client returns). A prefetch and the format sheet share the same run. */
    suspend fun fetchInfo(ctx: Context, url: String): InfoResult {
        val app = ctx.applicationContext
        cache[url]?.let { (t, r) -> if (fresh(t)) return r }
        return shared(url) { doFetch(app, url, attemptsFor(url), false) }.await()
    }

    /**
     * Patch 74: a fast first answer for YouTube links (android_vr client: no JavaScript challenge, a few seconds), or null when it
     * cannot give one. It has fewer formats than [fetchInfo], so the format sheet shows it first and swaps in the complete list.
     */
    suspend fun fetchQuick(ctx: Context, url: String): InfoResult? {
        val app = ctx.applicationContext
        cache[url]?.let { (t, r) -> if (fresh(t)) return r }
        quickCache[url]?.let { (t, r) -> if (fresh(t)) return r }
        if (!isYoutube(url)) return null
        return try { shared("$url|quick") { doFetch(app, url, listOf("android_vr"), true) }.await() }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { null }
    }

    /** Start reading a link in the background (quick answer first, then the complete list), so the format sheet is ready when opened. */
    fun prefetch(ctx: Context, url: String) {
        val u = url.trim()
        if (!u.startsWith("http") || PlaylistLinks.opensPlaylist(ctx, u)) return
        if (cache[u]?.let { fresh(it.first) } == true) return
        synchronized(inflight) { if (inflight.containsKey(u) || inflight.containsKey("$u|quick") || inflight.size >= 2) return }
        val app = ctx.applicationContext
        AppLog.add("FETCH", "prefetch $u")
        scope.launch {
            // Patch 81: both checks run at the same time
            val q = launch { try { fetchQuick(app, u) } catch (_: Exception) { } }
            try { fetchInfo(app, u) } catch (_: Exception) { }
            q.join()
        }
    }

    private val ytIdRe = Regex("(?:[?&]v=|youtu\\.be/|/shorts/|/embed/|/live/)([A-Za-z0-9_-]{11})")

    /** Patch 73: title + thumbnail of a YouTube link in a fraction of a second (oEmbed), shown while yt-dlp reads the formats. */
    suspend fun quickPreview(url: String): Pair<String?, String?>? = withContext(Dispatchers.IO) {
        if (!isYoutube(url)) return@withContext null
        val id = ytIdRe.find(url)?.groupValues?.get(1) ?: return@withContext null
        val title = try {
            val c = java.net.URL("https://www.youtube.com/oembed?format=json&url=" +
                Uri.encode("https://www.youtube.com/watch?v=$id")).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 4000; c.readTimeout = 4000
            val t = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("title", "")
            c.disconnect(); t.ifBlank { null }
        } catch (_: Exception) { null }
        title to "https://i.ytimg.com/vi/$id/mqdefault.jpg"
    }

    private suspend fun doFetch(app: Context, url: String, clients: List<String?>, quick: Boolean): InfoResult = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        engineLock.withLock { }
        var last: Exception? = null
        if (System.currentTimeMillis() - t0 > 1500) AppLog.add("FETCH", "waited ${secs(t0)}s for the yt-dlp engine update")
        if (!online(app)) { AppLog.add("FETCH", "FAIL: no internet connection"); throw Exception("ERROR: no internet connection") }
        for (client in clients) {
            val ta = System.currentTimeMillis()
            var cookieRun: CookieRun? = null
            try {
                val ru = Prefs.cleanUrl(app, url); val cmd = Cmd(YoutubeDLRequest(ru), ru)
                cmd.o("-J"); cmd.o("--no-playlist"); cmd.o("--ignore-no-formats-error")
                cmd.o("--socket-timeout", "10")   // warnings stay on: they say if the JavaScript runtime is missing
                cmd.o("--retries", "1"); cmd.o("--extractor-retries", "1")
                cookieRun = applyClient(app, cmd, client, true)
                applyExtra(app, cmd)
                AppLog.add("FETCH", cmd.toString())
                val resp = YoutubeDL.getInstance().execute(cmd.req)
                logJsWarnings(resp.err)
                val json = JSONObject(resp.out)
                val opts = buildOptions(json)
                AppLog.add("FETCH", (if (quick) "OK(quick) " else "OK ") + "client=${client ?: "default"} formats=${json.optJSONArray("formats")?.length() ?: 0} options=${opts.size} " +
                    "in ${secs(ta)}s (total ${secs(t0)}s)")
                if (opts.isEmpty()) throw Exception("No downloadable formats found")
                val thumb = json.optString("thumbnail", "").takeIf { it.startsWith("http") }
                val nice = niceTitle(json, url)
                if (nice != null) AppLog.add("FETCH", "title \"${json.optString("title", "").take(40)}\" is only the site name -> using \"${nice.take(60)}\"")
                val res = InfoResult(capName(nice ?: json.optString("title", url)).ifBlank { url }, json.optInt("duration", 0), opts, client, thumb, nice)
                (if (quick) quickCache else cache)[url] = System.currentTimeMillis() to res
                return@withContext res
            } catch (e: Exception) {
                last = e
                val m = e.message ?: ""
                AppLog.add("FETCH", "FAIL client=${client ?: "default"} after ${secs(ta)}s: " +
                    (m.lines().lastOrNull { it.trim().startsWith("ERROR") } ?: m.take(300)).take(300))
                if (!isRetriable(e)) throw e
            } finally {
                cookieRun?.finish()
            }
        }
        throw last ?: Exception("No downloadable formats found")
    }

    private val genericTitle = Regex("^(facebook|instagram|tiktok|twitter|x|video|reel|reels|watch|facebook video|instagram video|tiktok video)( video)?( #?\\d+)?$", RegexOption.IGNORE_CASE)
    private val byTitle = Regex("^(video|reel|post) by .+", RegexOption.IGNORE_CASE)

    /**
     * Patch 90: some sites (Facebook / Instagram reels) give yt-dlp no real title, so the title is just the name of the site and the
     * card showed "Facebook". Then the first line of the post text (description) is the name - the same thing other downloaders show.
     * Returns null when the title is fine.
     */
    /**
     * Patch 91: a name that is safe as a file name: at most 200 characters AND at most 200 bytes. Linux allows 255 BYTES per file name
     * (yt-dlp adds ".f401.mp4.part" and more), and a Myanmar letter is 3 bytes, so 100 Myanmar letters already gave
     * "[Errno 36] File name too long". Latin text gets the full 200 characters, Myanmar about 66.
     */
    fun capName(s: String, maxChars: Int = 200, maxBytes: Int = 200): String {
        var t = s.trim()
        if (t.length > maxChars) t = t.take(maxChars)
        while (t.isNotEmpty() && t.toByteArray(Charsets.UTF_8).size > maxBytes) t = t.dropLast(1)
        if (t.isNotEmpty() && Character.isHighSurrogate(t.last())) t = t.dropLast(1)
        return t.trimEnd()
    }

    private val tplPrecision = Regex("%\\(([A-Za-z_0-9]+)\\)\\.(\\d+)s")

    /** Patch 91: when the title has Myanmar (multi-byte) letters, "%(title).80s" (80 characters) becomes a byte limit (200 bytes). */
    private fun byteSafeTemplate(tpl: String, title: String): String {
        if (title.toByteArray(Charsets.UTF_8).size <= title.length) return tpl
        return tplPrecision.replace(tpl) { m ->
            val n = m.groupValues[2].toInt()
            "%(" + m.groupValues[1] + ")." + (if (m.groupValues[1] == "title") minOf(n * 3, 200) else n) + "B"
        }
    }

    internal fun niceTitle(json: JSONObject, url: String): String? {
        val t = json.optString("title", "").trim()
        val id = json.optString("id", "")
        val generic = t.isEmpty() || t == url || t == id || genericTitle.matches(t) || byTitle.matches(t)
        if (!generic) return null
        val line = json.optString("description", "").lines().map { it.trim() }.firstOrNull { it.isNotEmpty() }
            ?.replace(Regex("\\s+"), " ")?.let { capName(it) }
        if (!line.isNullOrBlank()) return line
        val up = json.optString("uploader", "").ifBlank { json.optString("channel", "") }.trim()
        if (up.isNotBlank()) return if (id.isNotBlank()) "$up - $id" else up
        return null
    }

    /** Patch 66: the videos of a playlist (flat list: title, link, length, thumbnail - no format check per video). */
    suspend fun fetchPlaylist(ctx: Context, url: String): PlResult = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        engineLock.withLock { }
        val ru = url.trim(); val cmd = Cmd(YoutubeDLRequest(ru), ru)
        cmd.o("-J"); cmd.o("--flat-playlist"); cmd.o("--yes-playlist"); cmd.o("--playlist-end", "300")
        cmd.o("--socket-timeout", "15"); cmd.o("--retries", "1"); cmd.o("--extractor-retries", "1")
        val cookieRun = applyClient(app, cmd, null)
        applyExtra(app, cmd)
        AppLog.add("PLAYLIST", cmd.toString())
        val resp = try { YoutubeDL.getInstance().execute(cmd.req) } finally { cookieRun?.finish() }
        val json = JSONObject(resp.out)
        val arr = json.optJSONArray("entries") ?: throw Exception("ERROR: this link is not a playlist")
        val yt = isYoutube(url)
        val list = ArrayList<PlEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id", "")
            var u = o.optString("url", "")
            if (!u.startsWith("http")) u = o.optString("webpage_url", "")
            if (!u.startsWith("http") && yt && id.isNotEmpty()) u = "https://www.youtube.com/watch?v=$id"
            if (!u.startsWith("http")) continue
            val title = o.optString("title", "").takeIf { it.isNotBlank() && it != "null" } ?: u
            if (title == "[Private video]" || title == "[Deleted video]") continue
            var thumb = o.optString("thumbnail", "").takeIf { it.startsWith("http") }
            if (thumb == null) o.optJSONArray("thumbnails")?.let { ta ->
                for (k in ta.length() - 1 downTo 0) {
                    val t = ta.optJSONObject(k)?.optString("url", "") ?: ""
                    if (t.startsWith("http")) { thumb = t; break }
                }
            }
            if (thumb == null && yt && id.isNotEmpty()) thumb = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
            list.add(PlEntry(id, u, title, o.optDouble("duration", 0.0).toInt(), thumb))
        }
        AppLog.add("PLAYLIST", "OK: ${list.size} videos")
        PlResult(json.optString("title", "Playlist"), list)
    }

    private class F(val id: String, val ext: String, val h: Int, val v: String, val a: String, val tbr: Double, val size: Long, val fps: Double = 0.0)

    private fun size(o: JSONObject, dur: Int): Long {
        var s = o.optLong("filesize", 0)
        if (s <= 0) s = o.optLong("filesize_approx", 0)
        if (s <= 0 && dur > 0) s = (o.optDouble("tbr", 0.0) * 1000 / 8 * dur).toLong()
        return if (s > 0) s else 0
    }

    /** 0 = H.264/unknown (plays in every Gallery), 1 = VP9, 2 = AV1 (many phones can't decode these). */
    private fun rank(f: F): Int = when {
        f.v.startsWith("vp0") || f.v.startsWith("vp9") -> 1
        f.v.startsWith("av01") || f.v.startsWith("av1") -> 2
        else -> 0
    }

    /** 144p ... 1080p stay as they are; bigger sizes get the names people know: 2K, 4K, 8K (+ "60FPS" for smooth video). */
    private fun resolutionLabel(h: Int, fps: Double): String {
        val name = when {
            h >= 4320 -> "8K"
            h >= 2160 -> "4K"
            h >= 1440 -> "2K"
            else -> return "${h}p"
        }
        return if (fps >= 50) "$name 60FPS" else name
    }

    private fun buildOptions(json: JSONObject): List<FormatOption> {
        val arr = json.optJSONArray("formats") ?: return emptyList()
        val dur = json.optInt("duration", 0)
        val all = ArrayList<F>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val ext = o.optString("ext", "")
            if (ext == "mhtml" || o.optString("format_note", "").contains("storyboard", true)) continue
            all.add(F(o.optString("format_id"), ext, o.optInt("height", 0),
                o.optString("vcodec", "unknown"), o.optString("acodec", "unknown"),
                o.optDouble("tbr", 0.0), size(o, dur), o.optDouble("fps", 0.0)))
        }
        val audioOnly = all.filter { it.v == "none" && it.a != "none" }
        val bestAudio = audioOnly.maxByOrNull { it.tbr }
        val videos = all.filter { it.v != "none" && it.h > 0 }
        val out = ArrayList<FormatOption>()
        // video: one entry per resolution, ascending "More formats" list
        for ((h, group) in videos.groupBy { it.h }.toSortedMap()) {
            val best = group.sortedWith(compareBy<F> { rank(it) }.thenByDescending { it.tbr }).first()
            val safe = rank(best) == 0
            val tag = when (rank(best)) { 1 -> " VP9 ⚠"; 2 -> " AV1 ⚠"; else -> "" }
            val title = (if (h >= 720) "High quality" else "Fast") + " (${resolutionLabel(h, best.fps)})$tag"
            val desc = when { h <= 270 -> "Low quality for quick play"; h <= 640 -> "Normal quality for quick play"; else -> "High definition" }
            if (best.a != "none") {
                out.add(FormatOption(title, false, best.id, best.size, desc, safe, h, null))
            } else if (bestAudio != null) {
                out.add(FormatOption(title, false, "${best.id}+ba[ext=m4a]/${best.id}+ba",
                    best.size + bestAudio.size, desc, safe, h, null))
            }
        }
        if (out.isEmpty() && all.any { it.v != "none" })
            out.add(FormatOption("Best available", false, "b", 0, "Best available quality", true, 0, null))
        if (audioOnly.isNotEmpty() || all.any { it.v != "none" && it.a != "none" }) {
            val aSize = bestAudio?.size ?: 0
            val btDesc = "Supports Bluetooth speakers, phones, car stereos, smartwatches, etc"
            // MP3 size = bitrate x duration (the file is converted by ffmpeg, so yt-dlp can't tell the size in advance)
            fun mp3(title: String, kbps: Int, desc: String, badge: String?, primary: Boolean) = FormatOption(
                title, true, "ba/b", if (dur > 0) kbps * 1000L / 8 * dur else aSize, desc, true, 0, "mp3", kbps, badge, primary)
            out.add(0, mp3("Classic MP3 (320K)", 320, btDesc, "Slow", false))
            out.add(0, mp3("Classic MP3", 160, "MP3 (160K), support Bluetooth speaker, mobile phone, car, watch etc.", null, true))
            out.add(0, mp3("Classic MP3 (128K)", 128, btDesc, null, false))
            out.add(0, mp3("Classic MP3 (70K)", 70, btDesc, "Low", false))
            out.add(0, FormatOption("Fast", true, "ba[ext=m4a]/ba/b", aSize, "M4A, best choice for mobile phone", true, 0, "m4a"))
        }
        return out
    }

    /** Patch 33: put yt-dlp's JavaScript-runtime warnings in the Log tab (they were hidden before). */
    private fun logJsWarnings(err: String?) {
        err?.lines()
            ?.filter { it.contains("JavaScript runtime", true) || it.contains("[jsc", true) || it.contains("challenge", true) }
            ?.take(3)?.forEach { AppLog.add("JS", it.take(240)) }
    }

    /** Patch 33: Settings > Advanced > JavaScript runtime check. Runs yt-dlp verbose on a short public video and keeps the useful lines. */
    suspend fun jsRuntimeCheck(ctx: Context): String = withContext(Dispatchers.IO) {
        engineLock.withLock { }
        val text = try {
            val req = YoutubeDLRequest("https://www.youtube.com/watch?v=jNQXAC9IQSo")
            req.addOption("-v"); req.addOption("--simulate"); req.addOption("--no-playlist")
            req.addOption("--socket-timeout", "10"); req.addOption("--retries", "1")
            val r = YoutubeDL.getInstance().execute(req)
            (r.err ?: "") + "\n" + (r.out ?: "")
        } catch (e: Exception) { e.message ?: "unknown error" }
        val keys = listOf("yt-dlp version", "JS runtimes", "JS Challenge", "[jsc", "JavaScript runtime", "WARNING", "ERROR", "ejs")
        val lines = text.lines().filter { l -> keys.any { l.contains(it, true) } }.map { it.trim().take(220) }.distinct().take(16)
        val out = if (lines.isEmpty()) text.lines().filter { it.isNotBlank() }.takeLast(8).joinToString("\n") else lines.joinToString("\n")
        AppLog.add("JSCHECK", out)
        out
    }

    /** Patch 85: false when the phone has no network at all (a quick, clear answer instead of a slow yt-dlp timeout). */
    private fun online(app: Context): Boolean = try {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    } catch (_: Exception) { true }

    /** Patch 85: "Requested format is not available" - the quality that the link check listed is not offered at download time. */
    private fun formatGone(e: Exception): Boolean = (e.message ?: "").contains("Requested format is not available", true)

    /** Patch 85: a format choice that does not name one stream id: the best available at that quality (or the best of all). */
    private fun genericOption(o: FormatOption): FormatOption {
        val sel = if (o.audio) "ba/b"
            else if (o.height > 0) "bv*[height<=${o.height}]+ba/b[height<=${o.height}]/bv*+ba/b" else "bv*+ba/b"
        return FormatOption(o.title, o.audio, sel, o.size, o.desc, o.safe, o.height, o.audioFormat, o.bitrate, o.badge, o.primary)
    }

    /** The raw yt-dlp error line (what the "Copy error" button copies and the Log shows). */
    fun rawErrorOf(e: Exception): String {
        val msg = e.message ?: ""
        return (msg.lines().lastOrNull { it.trim().startsWith("ERROR") } ?: msg.lines().lastOrNull { it.isNotBlank() } ?: "").take(600)
    }

    /**
     * Patch 102: a sign-in is asked for only when yt-dlp's error line talks about cookies (its login errors end with
     * "Use --cookies ..."). Words like "login" alone also turn up when the connection is bad.
     */
    fun needsSignIn(e: Exception): Boolean {
        val msg = e.message ?: ""
        val line = msg.lines().lastOrNull { it.trim().startsWith("ERROR") } ?: msg.lines().lastOrNull { it.isNotBlank() } ?: ""
        return line.contains("cookies", true) && !line.contains("proxy", true)
    }

    /**
     * Patch 69: a short, readable reason for a failed link check / download. [url] makes the text follow the website
     * (Facebook, Instagram, TikTok, X, ... say their own name and the Sign in button opens that website's login);
     * [ctx] lets it say "your login may have expired" when cookies for that website are already saved.
     */
    fun explain(e: Exception, url: String? = null, ctx: Context? = null): String {
        val msg = e.message ?: ""
        val err = msg.lines().lastOrNull { it.trim().startsWith("ERROR") } ?: msg.lines().lastOrNull { it.isNotBlank() } ?: ""
        val site = LoginSites.forUrl(url)
        val yt = url == null || site === LoginSites.youtube
        val needsLogin = needsSignIn(e)
        val hadLogin = ctx != null && Cookies.signedIn(ctx, site)
        return when {
            needsLogin && yt ->
                if (hadLogin) "YouTube still asks for a sign-in - your saved login may have expired. Tap Sign in (or Settings > Account) and log in again."
                else "YouTube needs you signed in. Tap Sign in (or Settings > Account)."
            needsLogin ->
                if (hadLogin) "${site.name} still asks for a sign-in - your saved login may have expired. Tap Sign in and log in to ${site.name} again."
                else "${site.name} needs you signed in for this link (public posts work without it). Tap Sign in, log in to ${site.name}, then try again."
            err.contains("no internet connection", true) ->
                "No internet connection. Turn on Wi-Fi or mobile data, then tap Retry."
            // the quality chosen on the card is not offered when the download starts (Patch 85: the app already tried the best available one)
            err.contains("Requested format", true) ->
                "The chosen quality is not offered by ${if (url == null) "the website" else site.name} right now, and the best available one failed too. Tap Retry, or pick another quality / format."
            err.contains("http error 429", true) || err.contains("too many requests", true) || err.contains("rate-limit", true) || err.contains("rate limit", true) ->
                "The website says there were too many requests (HTTP 429). Wait a few minutes, then tap Retry."
            err.contains("http error 404", true) || err.contains("has been removed", true) || err.contains("been deleted", true) || err.contains("does not exist", true) ||
                err.contains("video unavailable", true) || err.contains("is not available", true) || err.contains("content isn't available", true) ->
                "This video is unavailable - it may be removed, deleted or private. Open the link in a browser to check."
            err.contains("country", true) || err.contains("geo", true) ->
                "This video is blocked in your country. A VPN set to another country may help."
            err.contains("copyright", true) ->
                "This video is blocked by a copyright claim and cannot be downloaded."
            err.contains("live event", true) || err.contains("premiere", true) || err.contains("is live", true) || err.contains("will begin", true) ->
                "This is a live stream or premiere that has not ended or started yet. Try again later."
            err.contains("no space left", true) ->
                "The phone storage is full. Free some space, then tap Retry."
            err.contains("unsupported url", true) ->
                "This link is not supported. Check that it is a link to a video or post, and update the engine (Settings > Updating)."
            err.contains("unable to extract", true) || err.contains("unable to find", true) ->
                "yt-dlp could not read this page - the website probably changed. Update the engine (Settings > Updating), then tap Retry."
            err.contains("http error 403", true) || err.contains("forbidden", true) ->
                "The website refused the request (HTTP 403). Update the engine (Settings > Updating) and try again with VPN turned off (or on)."
            err.contains("postprocessing", true) || err.contains("ffmpeg", true) ->
                "The video was downloaded but merging / converting it failed (ffmpeg). Tap Retry, or pick another quality / format."
            err.contains("JavaScript runtime", true) ->
                "YouTube needs a JavaScript runtime (QuickJS) to unlock the video formats. Update the app, then Home > Update engine, and retry."
            err.contains("No downloadable", true) ->
                "No downloadable formats were returned. Update the engine (Settings > Updating), try again, another video, or turn off VPN."
            err.contains("Precondition", true) ->
                "yt-dlp is outdated. Tap Home > Update engine, wait for it to finish, then retry."
            err.contains("No video formats", true) || err.contains("No video found", true) ->
                if (yt) "No video formats found. Turn off VPN and try again; the video may be private."
                else "No video found. Open the link in a browser to check it still exists, then turn off VPN and tap Retry."
            listOf("unable to download", "timed out", "timeout", "connection reset", "connection refused", "unable to resolve", "name or service not known",
                "network is unreachable", "name resolution", "ssl", "eof occurred", "connection aborted", "remote end closed").any { err.contains(it, true) } ->
                "Network problem: the website could not be reached or the connection dropped. Check your internet (turn VPN / proxy off if it is slow), then tap Retry."
            else -> err.removePrefix("ERROR: ").take(240)
        }
    }

    // ---------- settings helpers (Patch 25) ----------

    /** "Extra yt-dlp arguments" from Settings > Advanced: "--proxy x" becomes the pair (--proxy, x). */
    private fun applyExtra(app: Context, cmd: Cmd) {
        // Patch 51: Settings > Downloads network options (proxy, IPv4) - used by the link check and the download
        Prefs.proxy(app).takeIf { it.isNotBlank() }?.let { cmd.o("--proxy", if ("://" in it) it else "socks5://$it") }
        if (Prefs.forceIpv4(app)) cmd.o("--force-ipv4")
        val toks = (if (Prefs.useExtraCommands(app)) Prefs.extraArgs(app) else "").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        var i = 0
        while (i < toks.size) {
            val t = toks[i]
            if (t.startsWith("-") && i + 1 < toks.size && !toks[i + 1].startsWith("-")) { cmd.o(t, toks[i + 1]); i += 2 }
            else { cmd.o(t); i++ }
        }
    }

    private fun onWifi(app: Context): Boolean {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    /** "Concurrent downloads": a download waits here until fewer than the allowed number are running. */
    private val activeCount = java.util.concurrent.atomic.AtomicInteger(0)

    @Volatile private var lastEnd = 0L

    private fun isMetered(app: Context): Boolean = try {
        (app.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).isActiveNetworkMetered
    } catch (_: Exception) { false }

    private suspend fun awaitSlot(app: Context, item: DlItem) {
        while (true) {
            if (item.cancelled) throw Exception("cancelled")
            if (!Prefs.meteredOk(app) && isMetered(app)) { item.status = "Waiting for an unmetered network"; delay(3000); continue }
            val waitSched = Prefs.scheduleWait(app)
            if (waitSched != null) { item.status = "Waiting for the scheduled time ($waitSched)"; delay(15000); continue }
            val limit = if (Prefs.delayMax(app) > 0) 1 else Prefs.concurrent(app)   // a download delay turns concurrent downloads off
            val n = activeCount.get()
            if (n < limit && activeCount.compareAndSet(n, n + 1)) break
            item.status = "Queued (waiting for a free slot)"
            delay(700)
        }
        // Download delay: wait a random number of seconds (min..max) after the previous download finished
        val max = Prefs.delayMax(app)
        if (max > 0) {
            try {
                val wait = (Prefs.delayMin(app).coerceAtMost(max)..max).random() * 1000L
                while (true) {
                    val left = lastEnd + wait - System.currentTimeMillis()
                    if (left <= 0) break
                    if (item.cancelled) throw Exception("cancelled")
                    item.status = "Waiting ${(left + 999) / 1000}s (download delay)"
                    delay(minOf(left, 500L))
                }
            } catch (e: Exception) { activeCount.decrementAndGet(); throw e }
        }
    }

    // ---------- download ----------

    fun start(ctx: Context, url: String, opt: FormatOption, client: String?, retried: Boolean = false, customName: String? = null,
              adjust: DlAdjust? = null, presetTitle: String? = null, presetThumb: String? = null, force: Boolean = false) {
        val app = ctx.applicationContext
        val item = DlItem(url, opt, client)
        item.thumb = cachedInfo(url)?.thumbnail ?: presetThumb
        item.adjust = adjust
        item.incognito = adjust?.incognito ?: Prefs.incognito(app)
        val customName = customName?.let { capName(it) }      // Patch 91: at most 200 characters / 200 bytes
        item.customName = customName?.takeIf { it.isNotBlank() }
        // Patch 60: the Downloading card shows the title the format sheet already fetched (not "Getting video info...")
        (cachedInfo(url)?.title?.takeIf { it.isNotBlank() } ?: presetTitle?.takeIf { it.isNotBlank() })?.let { item.title = it }
        if (!customName.isNullOrBlank()) item.title = customName
        items.add(0, item)
        if (Prefs.wifiOnly(app) && !onWifi(app)) {
            item.failed = true; item.running = false
            item.status = "Failed: Wi-Fi only is on (Settings > Downloads). Connect to Wi-Fi and tap Retry."
            return
        }
        ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java))
        scope.launch {
            val tmp = File(Prefs.cacheRoot(app), "dl/${item.id}").apply { mkdirs() }
            var slot = false
            var cookieRun: CookieRun? = null
            try {
                if (!retried && !force) duplicateOf(app, url, opt)?.let {   // Patch 70: Retry (force) downloads it anyway
                    item.failed = true
                    item.status = "Skipped: already downloaded as \"$it\" (Settings > Downloads > Prevent duplicate downloads)"
                    return@launch
                }
                awaitSlot(app, item); slot = true
                engineLock.withLock { }
                item.status = "Starting..."
                if (!online(app)) throw Exception("ERROR: no internet connection")      // Patch 85
                if (LegacyStorage.active && !hasMediaAccess(app)) {      // Patch 111: Android 8/9 need the storage permission to save
                    item.failed = true; item.status = "Failed: Allow storage access first (Downloaded > Allow access), then tap Retry."; return@launch
                }
                storageProblem(app, tmp, opt)?.let { item.failed = true; item.status = "Failed: $it"; return@launch }
                val ru = Prefs.cleanUrl(app, url); val cmd = Cmd(YoutubeDLRequest(ru), ru)
                // Patch 52: a name typed with the pencil of the download card replaces the filename template (% is escaped for yt-dlp)
                val tpl = customName?.takeIf { it.isNotBlank() }?.replace("%", "%%") ?: byteSafeTemplate(Prefs.template(app, opt.audio), item.title)
                cmd.o("-o", tmp.absolutePath + "/" + tpl + ".%(ext)s")        // Patch 67: the Log shows the real path
                cmd.o("--no-playlist")
                cookieRun = applyClient(app, cmd, client)
                Prefs.limitRate(app).takeIf { it.isNotBlank() }?.let { cmd.o("--limit-rate", it) }
                if (adjust?.metadata ?: Prefs.embedMetadata(app)) cmd.o("--embed-metadata")
                if (!opt.audio && adjust?.split == true) {      // Patch 62: Split by chapters (the chapter files are saved after the video)
                    cmd.o("--split-chapters"); cmd.o("-P", "chapter:" + File(tmp, "chapters").absolutePath)
                }
                val cutS = adjust?.cutStart; val cutE = adjust?.cutEnd
                if (cutS != null && cutE != null && cutE > cutS) {      // Patch 63: Cut
                    cmd.o("--download-sections", "*" + String.format(java.util.Locale.US, "%.3f-%.3f", cutS, cutE))
                    if (Prefs.forceKeyframes(app)) cmd.o("--force-keyframes-at-cuts")
                }
                processingOptions(app, cmd, ru, opt.audio, adjust)   // Patch 53: Settings > Processing (+ Patch 61 card changes)
                if (Prefs.fragments(app) > 1) cmd.o("--concurrent-fragments", Prefs.fragments(app).toString())
                Prefs.bufferSize(app).takeIf { it.isNotBlank() }?.let { cmd.o("--buffer-size", it) }
                Prefs.socketTimeout(app).takeIf { it.isNotBlank() }?.let { cmd.o("--socket-timeout", it) }
                Prefs.retries(app).takeIf { it.isNotBlank() }?.let { cmd.o("--retries", it) }
                Prefs.fragRetries(app).takeIf { it.isNotBlank() }?.let { cmd.o("--fragment-retries", it) }
                if (Prefs.noPart(app)) cmd.o("--no-part")
                if (Prefs.keepFragments(app)) cmd.o("--keep-fragments")
                if (Prefs.trimNames(app)) cmd.o("--trim-filenames", "200")
                if (Prefs.restrictNames(app)) cmd.o("--restrict-filenames")
                applyExtra(app, cmd)
                cmd.o("-f", opt.selector)
                if (opt.audio) {
                    cmd.o("-x"); cmd.o("--audio-format", opt.audioFormat ?: "mp3")
                    val kbps = Prefs.audioBitrate(app).toIntOrNull() ?: opt.bitrate   // Patch 53: Processing > Bitrate
                    if (kbps > 0) cmd.o("--audio-quality", "${kbps}K")
                } else cmd.o("--merge-output-format", "mp4")
                AppLog.add("DOWNLOAD", cmd.toString())
                YoutubeDL.getInstance().execute(cmd.req, item.id) { p, _, line ->
                    if (p < 0 && line.isNotBlank()) AppLog.add("yt-dlp", line.trim().take(200))
                    if (p >= 0) {
                        item.progress = (p / 100f).coerceIn(0f, 1f)
                        speedRe.find(line)?.let { item.speed = it.groupValues[1] }
                    }
                    item.status = if (p >= 0) "Downloading ${p.toInt()}%" else line.take(80)
                    if ("Destination:" in line && item.title == item.url)
                        item.title = File(line.substringAfter("Destination:").trim()).nameWithoutExtension
                }
                item.status = "Checking file..."
                val files = tmp.listFiles()?.filter { it.extension !in listOf("part", "ytdl", "temp") && !it.name.contains("-Frag") } ?: emptyList()
                // ignore leftover per-stream files like "title.f137.mp4"; keep the merged/final one
                val finals = files.filter { !Regex("\\.f[\\w-]+\\.[A-Za-z0-9]+$").containsMatchIn(it.name) }
                val picked = (if (finals.isNotEmpty()) finals else files).maxByOrNull { it.length() }
                if (picked == null) { item.failed = true; item.status = "Failed: no output file"; return@launch }
                var out: File = picked
                var (playable, codecs) = codecReport(picked)
                AppLog.add("RESULT", "files: " + files.joinToString { "${it.name} (${fmtSize(it.length())})" } +
                    " | chosen: ${picked.name} | codecs: $codecs | playable-here: $playable")
                // Patch 37: "Convert to AVC after downloaded" - re-encode to H.264 first, then save only the converted file
                var convNote = ""
                if (!opt.audio && (adjust?.avc ?: Prefs.convertH264(app)) && needsAvc(picked, opt)) {
                    item.progress = 0f; item.status = "Converting to H.264..."
                    val conv = File(tmp, "avc/${picked.nameWithoutExtension}.mp4").apply { parentFile?.mkdirs() }
                    val err = encodeH264(app, picked, conv, durationMs(picked), item, "Converting to H.264")
                    if (item.cancelled) { item.status = "Cancelled"; return@launch }
                    if (err == null) {
                        out = conv
                        codecReport(conv).let { playable = it.first; codecs = it.second }
                        AppLog.add("CONVERT", "converted ${picked.name} -> ${conv.name} (${fmtSize(conv.length())}) | codecs: $codecs")
                    } else {
                        convNote = " • H.264 conversion failed: $err"
                        AppLog.add("CONVERT", "auto convert failed: $err")
                    }
                }
                if (!playable && !opt.audio && !retried) {
                    // the phone can't decode this video codec: automatically fetch an H.264 version instead
                    val alt = cachedInfo(url)?.videos?.filter { it.safe && it.selector != opt.selector }
                        ?.let { l -> l.filter { it.height <= opt.height }.maxByOrNull { it.height } ?: l.minByOrNull { it.height } }
                    if (alt != null) {
                        item.status = "Codec ($codecs) can't play on this phone → re-downloading as ${alt.title}"
                        start(ctx, url, alt, client, true, customName, adjust)
                        return@launch
                    }
                }
                val incog = adjust?.incognito ?: Prefs.incognito(app)      // Patch 83: Incognito
                if (incog) DlIncog.add(app, out.name)                      // hidden from the Downloaded list before the file exists
                val saved = saveToGallery(app, out, subdir(app, url, opt.audio), adjust)
                AppLog.add("RESULT", "saved to Gallery: $saved" + if (incog) " (incognito: not added to the Downloaded list)" else "")
                if (saved) saveSidecars(app, tmp, opt.audio, subdir(app, url, opt.audio), adjust)
                if (saved && !opt.audio && adjust?.split == true) {
                    val sub = subdir(app, url, false)
                    val parts = File(tmp, "chapters").listFiles()?.filter { it.isFile && it.length() > 0 }?.sortedBy { it.name } ?: emptyList()
                    var n = 0
                    for (cf in parts) {
                        if (incog) DlIncog.add(app, cf.name)
                        if (saveToGallery(app, cf, sub, adjust)) { n++; if (!incog) DlMeta.save(app, cf.name, url.trim(), cmd.toString()) }
                    }
                    AppLog.add("RESULT", "chapter files: found ${parts.size}, saved $n")
                }
                if (saved) saveThumb(app, item.thumb, out.name)
                if (saved && !incog) DlMeta.save(app, out.name, url.trim(), cmd.toString())
                if (saved && !incog) syncHistory(app)
                if (saved && !incog) dupKeys(app, url, opt).let { Prefs.dupAdd(app, it.first, out.name); Prefs.dupAdd(app, it.second, out.name) }
                if (saved) {
                    item.progress = 1f
                    item.status = (if (playable) "Completed • $codecs"
                    else "Completed ⚠ unsupported codec: $codecs (try VLC / MX Player)") + convNote
                } else { item.failed = true; item.status = "Failed: could not save file" }
            } catch (e: Exception) {
                if (item.cancelled) item.status = "Cancelled"
                else {
                    val raw = rawErrorOf(e)
                    AppLog.add("DOWNLOAD", "FAIL: " + raw.take(300))
                    val gen = genericOption(opt)
                    if (formatGone(e) && opt.selector != gen.selector) {
                        // Patch 85: the exact stream id from the link check is gone (sites change them between runs):
                        // try again at once with the best available stream at the same quality
                        AppLog.add("DOWNLOAD", "format ${opt.selector} not offered any more -> retrying with ${gen.selector}")
                        items.remove(item)
                        start(ctx, url, gen, client, retried, customName, adjust, item.title, item.thumb, true)
                        return@launch
                    }
                    item.rawError = raw
                    item.needsLogin = needsSignIn(e)
                    item.failed = true; item.status = "Failed: " + explain(e, url, app)
                }
            } finally {
                cookieRun?.finish()
                if (slot) { activeCount.decrementAndGet(); lastEnd = System.currentTimeMillis() }
                tmp.deleteRecursively()
                item.running = false
                savedVersion++
                DlNotify.result(app, item)      // Patch 94: "Downloaded" / "Download failed" notification
            }
        }
    }

    // ---------- Downloads page (Patch 51) ----------

    private fun dupKeys(app: Context, url: String, opt: FormatOption): Pair<String, String> {
        val u = Prefs.cleanUrl(app, url)
        return "$u|${if (opt.audio) "a" else "v"}" to
            "$u|${opt.selector}|${opt.audio}|${opt.bitrate}|${Prefs.template(app, opt.audio)}|${Prefs.subdirMask(app)}"
    }

    /** "Prevent duplicate downloads": the name of the saved file when this link was already downloaded (and the file is still there). */
    private fun duplicateOf(app: Context, url: String, opt: FormatOption): String? {
        val mode = Prefs.dupMode(app)
        if (mode == "off") return null
        val keys = dupKeys(app, url, opt)
        val name = Prefs.dupFind(app, if (mode == "url") keys.first else keys.second) ?: return null
        return if (saved(app).any { it.name == name }) name else null
    }

    // ---------- Folders page (Patch 50) ----------

    /** "Check for available storage": returns a reason when the phone has too little free space for this download, else null. */
    private fun storageProblem(app: Context, tmp: File, opt: FormatOption): String? {
        if (!Prefs.checkStorage(app) || opt.size <= 0) return null
        return try {
            val need = opt.size + opt.size / 2        // the download, plus room to merge it
            val free = StatFs(tmp.absolutePath).availableBytes
            val freeOut = StatFs(Environment.getExternalStorageDirectory().absolutePath).availableBytes
            when {
                free < need -> "not enough storage in the cache folder: about ${fmtSize(need)} needed, ${fmtSize(free)} free " +
                    "(free some space, or turn off Settings > Folders > Check for available storage)"
                freeOut < opt.size -> "not enough storage to save the file: about ${fmtSize(opt.size)} needed, ${fmtSize(freeOut)} free"
                else -> null
            }
        } catch (_: Exception) { null }
    }

    /** "Save to subdirectory": e.g. "YouTube/Video" below the video / audio folder. */
    private fun subdir(app: Context, url: String, audio: Boolean): String {
        val mask = Prefs.subdirMask(app)
        val parts = ArrayList<String>()
        if (mask and 1 != 0) parts.add(siteName(url))
        if (mask and 2 != 0) parts.add(if (audio) "Audio" else "Video")
        return parts.joinToString("/")
    }

    private fun siteName(url: String): String {
        val h = (Uri.parse(url.trim()).host ?: "").lowercase().removePrefix("www.").removePrefix("m.")
        if (h.isEmpty()) return "Other"
        val known = listOf("youtube.com" to "YouTube", "youtu.be" to "YouTube", "facebook.com" to "Facebook", "fb.watch" to "Facebook",
            "fb.com" to "Facebook", "instagram.com" to "Instagram", "tiktok.com" to "TikTok", "x.com" to "X", "twitter.com" to "X")
        known.firstOrNull { h == it.first || h.endsWith("." + it.first) }?.let { return it.second }
        val name = Prefs.cleanName(h.substringBeforeLast('.').substringAfterLast('.')).replaceFirstChar { it.uppercase() }
        return name.ifEmpty { "Other" }
    }

    private fun dirSize(f: File): Long = try { if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() } } catch (_: Exception) { 0L }

    /** Unfinished downloads: every folder of a download that is not running now (stopped, failed, killed by the system). */
    private fun leftoverDirs(app: Context): List<File> {
        val active = items.filter { it.running }.map { it.id }.toSet()
        return listOf(File(Prefs.cacheRoot(app), "dl"), File(app.cacheDir, "dl")).distinct()
            .flatMap { it.listFiles()?.toList() ?: emptyList() }.filter { it.name !in active }
    }
    private fun convLeftovers(app: Context): List<File> {
        val active = items.filter { it.running }.map { it.id }.toSet()
        // the work files live in the chosen Cache folder (Patch 69); the old internal folder is still cleaned
        return listOf(File(Prefs.cacheRoot(app), "conv"), File(app.cacheDir, "conv")).distinct()
            .flatMap { it.listFiles()?.toList() ?: emptyList() }.filter { it.name !in active }
    }
    /** Patch 67: yt-dlp's cache folder (--cache-dir) inside the Cache folder. */
    fun ytdlpCacheDir(app: Context): File = File(Prefs.cacheRoot(app), "yt-dlp").apply { mkdirs() }
    private fun ytdlpCacheDirs(app: Context): List<File> = listOf(File(Prefs.cacheRoot(app), "yt-dlp"), File(app.cacheDir, "yt-dlp")).distinct()
    fun ytdlpCacheSize(app: Context): Long = ytdlpCacheDirs(app).sumOf { dirSize(it) }
    fun clearYtdlpCache(app: Context) { ytdlpCacheDirs(app).forEach { d -> try { d.listFiles()?.forEach { it.deleteRecursively() } } catch (_: Exception) {} } }
    fun unfinishedSize(app: Context): Long = leftoverDirs(app).sumOf { dirSize(it) }
    fun conversionSize(app: Context): Long = convLeftovers(app).sumOf { dirSize(it) }
    fun clearUnfinished(app: Context) { leftoverDirs(app).forEach { try { it.deleteRecursively() } catch (_: Exception) {} } }
    fun clearConversion(app: Context) { convLeftovers(app).forEach { try { it.deleteRecursively() } catch (_: Exception) {} } }

    // ---------- Thumbnails (Patch 21) ----------

    /** Saved copy of the video's thumbnail, named after the file in Gallery (Android often can't make one for AV1 / VP9 files). */
    fun thumbFile(ctx: Context, name: String): File =
        File(File(ctx.filesDir, "thumbs").apply { mkdirs() }, "$name.jpg")

    private fun saveThumb(ctx: Context, url: String?, name: String) {
        if (url == null) return
        try {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.inputStream.use { i -> thumbFile(ctx, name).outputStream().use { o -> i.copyTo(o) } }
            c.disconnect()
        } catch (_: Exception) { try { thumbFile(ctx, name).delete() } catch (_: Exception) {} }
    }

    /**
     * Patch 34: AV1 / VP9 / HEVC video only counts as playable when the phone has a HARDWARE decoder for it.
     * Many phones (e.g. Snapdragon 855) only have a slow software AV1 decoder; Android lists it, but the Gallery / video
     * player shows "File format isn't supported or files are corrupted". Audio and H.264 keep the old, simple check.
     */
    private fun decoderOk(list: MediaCodecList, fmt: MediaFormat, mime: String): Boolean {
        val needsHardware = mime.equals("video/av01", true) || mime.equals("video/x-vnd.on2.vp9", true) ||
            mime.equals("video/hevc", true)
        if (!needsHardware) return list.findDecoderForFormat(fmt) != null
        val probe = try {
            MediaFormat.createVideoFormat(mime, fmt.getInteger(MediaFormat.KEY_WIDTH), fmt.getInteger(MediaFormat.KEY_HEIGHT))
        } catch (_: Exception) { fmt }
        return list.codecInfos.any { ci ->
            !ci.isEncoder && ci.isHardwareAccelerated && !ci.isSoftwareOnly &&
                ci.supportedTypes.any { it.equals(mime, true) } &&
                try { ci.getCapabilitiesForType(mime).isFormatSupported(probe) } catch (_: Exception) { false }
        }
    }

    /** True when the phone has a hardware decoder for [mime]; true when unsure (then nothing is converted). */
    private fun hwSupports(mime: String): Boolean = try {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { ci ->
            !ci.isEncoder && ci.isHardwareAccelerated && !ci.isSoftwareOnly && ci.supportedTypes.any { it.equals(mime, true) }
        }
    } catch (_: Exception) { true }

    /** Reads the tracks of the finished file and asks Android whether this phone has a decoder for each. */
    private fun codecReport(f: File): Pair<Boolean, String> {
        val ex = MediaExtractor()
        return try {
            ex.setDataSource(f.absolutePath)
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            val names = ArrayList<String>()
            var ok = true
            for (i in 0 until ex.trackCount) {
                val fmt = ex.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("video/") && !mime.startsWith("audio/")) continue
                val has = decoderOk(list, fmt, mime)
                names.add(mime.substringAfter('/') + if (has) "" else " ✗")
                if (!has) ok = false
            }
            (ok && names.isNotEmpty()) to names.joinToString(", ")
        } catch (e: Exception) {
            false to "unreadable file (${e.message?.take(40)})"
        } finally { try { ex.release() } catch (_: Exception) {} }
    }

    // ---------- Patch 53: Settings > Processing ----------

    private fun isYoutube(u: String): Boolean {
        val h = try { Uri.parse(u).host?.lowercase() } catch (_: Exception) { null } ?: return false
        return h == "youtu.be" || h.endsWith(".youtu.be") || h == "youtube.com" || h.endsWith(".youtube.com") || h.endsWith("youtube-nocookie.com")
    }

    /** yt-dlp options of the Processing page: mtime, description, SponsorBlock, subtitles, thumbnails, chapters. */
    private fun processingOptions(app: Context, cmd: Cmd, url: String, audio: Boolean, adj: DlAdjust? = null) {
        cmd.o(if (Prefs.mtime(app)) "--mtime" else "--no-mtime")
        if (Prefs.writeDescription(app)) cmd.o("--write-description")
        val sbBits = adj?.sbMask ?: Prefs.sbMask(app)
        val cats = Prefs.sbNames.filterIndexed { i, _ -> sbBits and (1 shl i) != 0 }
        if ((adj?.sponsor ?: Prefs.useSponsorBlock(app)) && cats.isNotEmpty() && isYoutube(url)) {
            cmd.o("--sponsorblock-remove", cats.joinToString(","))
            Prefs.sbUrl(app).takeIf { it.isNotBlank() }?.let { cmd.o("--sponsorblock-api", it) }
            if (Prefs.forceKeyframes(app)) cmd.o("--force-keyframes-at-cuts")
        }
        val tf = Prefs.thumbFormat(app)
        if (audio) {
            if (adj?.embedThumb ?: Prefs.embedThumbAudio(app)) {
                val fmt = if (tf == "png") "png" else "jpg"   // webp cannot be embedded into mp3 / m4a
                cmd.o("--embed-thumbnail"); cmd.o("--convert-thumbnails", fmt)
                val crop = "-vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\""
                val args = ((if (fmt == "jpg") "-qmin 1 -q:v 1 " else "") + (if (Prefs.cropThumb(app)) crop else "")).trim()
                if (args.isNotEmpty()) cmd.o("--ppa", "ThumbnailsConvertor:$args")
            }
            return
        }
        if (adj?.chapters ?: Prefs.addChapters(app)) cmd.o("--embed-chapters")
        val embed = adj?.embedSubs ?: Prefs.embedSubs(app); val write = adj?.saveSubs ?: Prefs.writeSubs(app)
        val auto = adj?.autoSubs ?: Prefs.writeAutoSubs(app)
        if (write) cmd.o("--write-subs")
        if (auto) cmd.o("--write-auto-subs")
        if (embed) {
            if ((write || auto) && Prefs.noKeepSubs(app)) cmd.o("--compat-options", "no-keep-subs")
            cmd.o("--embed-subs")
        }
        if (embed || write || auto) {
            Prefs.subFormat(app).takeIf { it.isNotBlank() }?.let { cmd.o("--sub-format", "$it/best"); cmd.o("--convert-subs", it) }
            cmd.o("--sub-langs", Prefs.subLangs(app))
        }
        val saveT = adj?.saveThumb ?: Prefs.saveThumbnail(app); val embedT = adj?.embedThumb ?: Prefs.embedThumbVideo(app)
        if (saveT) cmd.o("--write-thumbnail")
        if (embedT) cmd.o("--embed-thumbnail")
        if (saveT || embedT) cmd.o("--convert-thumbnails", if (embedT && tf == "webp") "jpg" else tf)
    }

    /**
     * Subtitle / description / thumbnail files that yt-dlp wrote next to the video are saved to the Download folder
     * (the same folder as the video when the video folder is Download; Movies / Music do not accept such files).
     * Thumbnail pictures are saved in the Image folder (Download/YS-UTD/Image).
     */
    private fun saveSidecars(app: Context, tmp: File, audio: Boolean, sub: String, adj: DlAdjust? = null) {
        val exts = setOf("srt", "vtt", "ass", "lrc", "ttml", "description", "jpg", "jpeg", "png", "webp")
        val files = tmp.listFiles()?.filter { it.isFile && it.extension.lowercase() in exts } ?: return
        if (files.isEmpty()) return
        val over = folderOverride(adj, audio)      // Patch 87: the folder chosen on the download card
        val root = Prefs.relPath("Download", over?.second ?: if (audio) Prefs.audioName(app) else Prefs.videoName(app))
        val rel = if (sub.isEmpty()) root else "$root/$sub"
        val imageExts = setOf("jpg", "jpeg", "png", "webp")
        val r = app.contentResolver
        files.forEach { f ->
            // Patch 55: pictures (thumbnails) go to the Image folder, subtitles and descriptions stay next to the video / audio
            val target = if (f.extension.lowercase() in imageExts) Prefs.imagePath(app) else rel
            val mime = when (f.extension.lowercase()) { "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "webp" -> "image/webp"
                else -> "application/octet-stream" }   // an unknown type keeps the file name as it is (no ".txt" added)
            if (LegacyStorage.active) {      // Patch 111: Android 8/9
                LegacyStorage.copyIn(app, f, target, mime.takeIf { it != "application/octet-stream" }, false)?.let { AppLog.add("RESULT", "saved extra file: $target/${it.name}") }
                return@forEach
            }
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, target)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return@forEach
            try {
                r.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
                cv.clear(); cv.put(MediaStore.MediaColumns.IS_PENDING, 0); r.update(uri, cv, null, null)
                AppLog.add("RESULT", "saved extra file: $target/${f.name}")
            } catch (e: Exception) { r.delete(uri, null, null) }
        }
    }

    /** Patch 87: the folder chosen on the download card for this download (null = the folders of Settings > Folders). */
    private fun folderOverride(adj: DlAdjust?, audio: Boolean): Pair<String, String>? {
        val a = adj ?: return null
        val b = a.folderBase ?: return null
        val ok = if (audio) b == "Download" || b == "Music" else b == "Download" || b == "Movies" || b == "DCIM"
        return if (ok) b to Prefs.cleanName(a.folderName ?: "") else null
    }

    /** Patch 87: the subfolder part (Settings > Folders > Save to subdirectory) that the download card shows after the folder. */
    fun saveSubdir(app: Context, url: String, audio: Boolean): String = subdir(app, url, audio)

    private fun saveToGallery(ctx: Context, f: File, sub: String = "", adj: DlAdjust? = null): Boolean {
        val mime = when (f.extension.lowercase()) {
            "mp3" -> "audio/mpeg"; "m4a" -> "audio/mp4"; "opus", "ogg" -> "audio/ogg"
            "webm" -> "video/webm"; "mkv" -> "video/x-matroska"; else -> "video/mp4"
        }
        val audio = mime.startsWith("audio")
        val over = folderOverride(adj, audio)
        val base = over?.first ?: if (audio) Prefs.audioBase(ctx) else Prefs.videoBase(ctx)
        val relRoot = if (over != null) Prefs.relPath(over.first, over.second) else if (audio) Prefs.audioPath(ctx) else Prefs.videoPath(ctx)
        val rel = if (sub.isEmpty()) relRoot else "$relRoot/$sub"
        if (LegacyStorage.active) {      // Patch 111: Android 8/9 - the file goes straight into the folder
            LegacyStorage.copyIn(ctx, f, rel, mime, Prefs.mtime(ctx)) ?: return false
            Prefs.addKnownDir(ctx, "${if (base == "Download") "D" else if (audio) "A" else "V"}|$relRoot|${if (audio) "a" else "v"}")
            return true
        }
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        // Video / audio may not be put in "Download" through their own collections, so Download uses the Downloads collection.
        val (coll, key) = when {
            base == "Download" -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to "D"
            audio -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "A"
            else -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "V"
        }
        val r = ctx.contentResolver
        val uri = r.insert(coll, cv) ?: return false
        return try {
            r.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
            cv.clear(); cv.put(MediaStore.MediaColumns.IS_PENDING, 0)
            if (Prefs.mtime(ctx) && f.lastModified() > 0) cv.put(MediaStore.MediaColumns.DATE_MODIFIED, f.lastModified() / 1000)   // Patch 53: Enable mtime
            r.update(uri, cv, null, null)
            Prefs.addKnownDir(ctx, "$key|$relRoot|${if (audio) "a" else "v"}")
            true
        } catch (e: Exception) { r.delete(uri, null, null); false }
    }

    fun saved(ctx: Context): List<SavedFile> {
        val res = mutableListOf<Pair<Long, SavedFile>>()
        fun collOf(k: String): Uri = when (k) {
            "D" -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
            "A" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val seen = HashSet<Long>()      // Patch 59: the same file has the same id in every MediaStore collection
        fun q(coll: Uri, rel: String, audio: Boolean) {
            val isDl = coll == MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val sel = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" + if (isDl) " AND ${MediaStore.MediaColumns.MIME_TYPE} LIKE ?" else ""
            val args = if (isDl) arrayOf("$rel/%", if (audio) "audio/%" else "video/%") else arrayOf("$rel/%")
            fun run(withDuration: Boolean) {
                val proj = if (withDuration)
                    arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED,
                        MediaStore.MediaColumns.SIZE, MediaStore.MediaColumns.DURATION)
                else arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_ADDED,
                    MediaStore.MediaColumns.SIZE)
                ctx.contentResolver.query(coll, proj, sel, args, null)?.use { c ->
                    while (c.moveToNext()) {
                        if (!seen.add(c.getLong(0))) continue
                        res.add(c.getLong(2) to SavedFile(c.getString(1), ContentUris.withAppendedId(coll, c.getLong(0)), audio,
                            c.getLong(3), if (withDuration) c.getLong(4) else 0L, c.getLong(2)))
                    }
                }
            }
            try { run(true) } catch (_: Exception) { try { run(false) } catch (_: Exception) {} }
        }
        // Patch 59: only Download/YS-UTD/Video and Download/YS-UTD/Audio (plus the folders chosen in Settings > Folders)
        val targets = LinkedHashSet<Triple<String, String, Boolean>>()
        targets.add(Triple(if (Prefs.videoBase(ctx) == "Download") "D" else "V", Prefs.videoPath(ctx), false))
        targets.add(Triple(if (Prefs.audioBase(ctx) == "Download") "D" else "A", Prefs.audioPath(ctx), true))
        targets.add(Triple("D", "Download/YS-UTD/Video", false))
        targets.add(Triple("D", "Download/YS-UTD/Audio", true))
        for (s0 in Prefs.knownDirs(ctx)) {
            val parts = s0.split("|")
            if (parts.size != 3) continue
            val rel = parts[1]
            if (rel.startsWith("Movies/YawStar") || rel.startsWith("Music/YawStar") || rel.trimEnd('/') == "Download/YS-UTD") continue
            targets.add(Triple(parts[0], rel, parts[2] == "a"))
        }
        if (LegacyStorage.active) {      // Patch 111: Android 8/9 - read the folders
            val hiddenL = DlIncog.names(ctx)
            return LegacyStorage.list(ctx, targets.map { it.second to it.third }).filter { it.second.name !in hiddenL }
                .sortedByDescending { it.first }.map { it.second }
        }
        for ((k, rel, audio) in targets) {
            // the Video / Audio collection first: with the media permission it also shows files of an earlier install
            // (Clear data / reinstall), and its uri gives thumbnails and playback for them; the Downloads collection after it
            q(if (audio) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI, rel, audio)
            if (k == "D") q(MediaStore.Downloads.EXTERNAL_CONTENT_URI, rel, audio)
        }
        val hidden = DlIncog.names(ctx)      // Patch 83: files downloaded in incognito mode are not listed
        return res.distinctBy { it.second.uri.toString() }.filter { it.second.name !in hidden && fileExists(ctx, it.second.uri) }
            .sortedByDescending { it.first }.map { it.second }
    }

    /**
     * Patch 99: MediaStore can keep a row for a file that is gone (deleted from a file manager, from a computer, in the recovery menu,
     * or a folder removed) until the phone scans it again. With the media permission those rows were listed as real files, although the
     * file no longer exists. A row counts only when its file can really be opened. Names that were found are remembered for a short time
     * so the list does not open every file again each time it is rebuilt.
     */
    private val okUris = HashMap<String, Long>()
    private fun fileExists(ctx: Context, uri: Uri): Boolean {
        val key = uri.toString(); val now = System.currentTimeMillis()
        synchronized(okUris) {
            okUris[key]?.let { if (now - it < 15000L) return true }
            if (okUris.size > 4000) okUris.clear()
        }
        val ok = try {
            ctx.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (e: java.io.FileNotFoundException) { false }
        catch (e: Exception) { true }       // no right to open it (not our file): do not hide it because of that
        if (ok) synchronized(okUris) { okUris[key] = now }
        else AppLog.add("LIST", "ignored a MediaStore row without a file: $key")
        return ok
    }

    /** Patch 56: keeps the "Downloaded" history (name, link, size, date) up to date. */
    fun syncHistory(ctx: Context) { try { DlHistory.sync(ctx, saved(ctx)) } catch (_: Exception) { } }

    // ---------- Downloaded list actions (Patch 17) ----------

    /** Patch 57: permissions that let the app see media files it does not own (files saved before Clear data / reinstall). */
    fun mediaPermissions(): Array<String> =
        if (android.os.Build.VERSION.SDK_INT >= 33) arrayOf(android.Manifest.permission.READ_MEDIA_VIDEO, android.Manifest.permission.READ_MEDIA_AUDIO)
        else if (android.os.Build.VERSION.SDK_INT < 29) arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE)   // Patch 111
        else arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)

    fun hasMediaAccess(ctx: Context): Boolean =
        mediaPermissions().all { ctx.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }

    /** Removes the records of a file that was deleted by the system dialog (Patch 57). */
    fun forget(ctx: Context, f: SavedFile) {
        try { thumbFile(ctx, f.name).delete() } catch (_: Exception) {}
        DlMeta.remove(ctx, f.name); DlHistory.remove(ctx, f.name)
    }

    fun delete(ctx: Context, f: SavedFile): Boolean {
        val ok = if (f.path != null) LegacyStorage.delete(ctx, f)
            else try { ctx.contentResolver.delete(f.uri, null, null) > 0 } catch (e: Exception) { false }
        if (ok) try { thumbFile(ctx, f.name).delete() } catch (_: Exception) {}
        if (ok) DlMeta.remove(ctx, f.name)
        if (ok) DlHistory.remove(ctx, f.name)
        return ok
    }

    /** Patch 46: full path of a saved file, e.g. /storage/emulated/0/Download/YS-UTD/name.mp4 (for Details > Location). */
    fun locationOf(ctx: Context, f: SavedFile): String = f.path ?: try {
        ctx.contentResolver.query(f.uri, arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)?.use { c ->
            if (c.moveToFirst()) android.os.Environment.getExternalStorageDirectory().absolutePath + "/" + (c.getString(0) ?: "") + f.name
            else null
        } ?: f.uri.toString()
    } catch (_: Exception) { f.uri.toString() }

    /** Renames the file shown in Gallery; the extension is kept. */
    fun rename(ctx: Context, f: SavedFile, newTitle: String): Boolean {
        val clean = newTitle.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().let { capName(it, 120, 200) }
        if (clean.isEmpty()) return false
        val ext = f.name.substringAfterLast('.', "")
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, if (ext.isEmpty()) clean else "$clean.$ext")
        }
        val ok = if (f.path != null) LegacyStorage.rename(ctx, f, if (ext.isEmpty()) clean else "$clean.$ext")
            else try { ctx.contentResolver.update(f.uri, cv, null, null) > 0 } catch (e: Exception) { false }
        if (ok) try {
            thumbFile(ctx, f.name).renameTo(thumbFile(ctx, if (ext.isEmpty()) clean else "$clean.$ext"))
        } catch (_: Exception) {}
        if (ok) DlMeta.rename(ctx, f.name, if (ext.isEmpty()) clean else "$clean.$ext")
        if (ok) DlHistory.rename(ctx, f.name, if (ext.isEmpty()) clean else "$clean.$ext")
        return ok
    }

    private val ffTimeRe = Regex("""time=(\d+):(\d+):(\d+(?:\.\d+)?)""")
    private val ffSpeedRe = Regex("""speed=\s*([\d.]+)x""")

    // ---------- ffmpeg inside the app: H.264 conversion (Patch 37) ----------

    private var ffLibPathCache: String? = null
    private var h264EncCache: String? = null

    /**
     * LD_LIBRARY_PATH for the ffmpeg program. "CANNOT LINK EXECUTABLE" happens when ffmpeg cannot find its own .so files,
     * so every folder under youtubedl-android that holds .so files is listed (the ffmpeg ones first), then the app's lib folder.
     */
    private fun ffmpegLibPath(app: Context): String {
        ffLibPathCache?.let { return it }
        val dirs = LinkedHashSet<String>()
        try {
            File(app.noBackupFilesDir, "youtubedl-android").walkTopDown().maxDepth(8)
                .filter { it.isFile && (it.name.endsWith(".so") || it.name.contains(".so.")) }
                .forEach { f -> f.parentFile?.let { dirs.add(it.absolutePath) } }
        } catch (_: Exception) {}
        val sorted = dirs.sortedBy { d -> if (File(d).list()?.any { it.startsWith("libavcodec") } == true) 0 else 1 }
        AppLog.add("CONVERT", "ffmpeg library folders: " +
            (sorted.joinToString { it.removePrefix(app.noBackupFilesDir.absolutePath) }.ifEmpty { "none found" }))
        val path = (sorted + app.applicationInfo.nativeLibraryDir).joinToString(":")
        if (sorted.isNotEmpty()) ffLibPathCache = path
        return path
    }

    /** Runs the ffmpeg program of the app; every output line (stderr too) goes to [onLine]. Returns the exit code. */
    private fun ffmpegRun(app: Context, args: List<String>, onProc: (Process) -> Unit = {}, onLine: (String) -> Unit): Int {
        val exe = File(app.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        if (!exe.exists()) throw Exception("ffmpeg was not found inside this app")
        val pb = ProcessBuilder(listOf(exe.absolutePath) + args).redirectErrorStream(true)
        pb.environment()["LD_LIBRARY_PATH"] = ffmpegLibPath(app)
        val proc = pb.start()
        onProc(proc)
        val sb = StringBuilder()
        proc.inputStream.bufferedReader().use { r ->
            while (true) {
                val c = r.read()
                if (c < 0) break
                if (c == '\r'.code || c == '\n'.code) { if (sb.isNotEmpty()) onLine(sb.toString()); sb.setLength(0) } else sb.append(c.toChar())
            }
        }
        if (sb.isNotEmpty()) onLine(sb.toString())
        return proc.waitFor()
    }

    /** Readable text for the Android linker error that shows up when ffmpeg cannot start. */
    private fun linkError(text: String): String? {
        val l = text.lines().firstOrNull { it.contains("CANNOT LINK EXECUTABLE", true) } ?: return null
        return "ffmpeg cannot start: " + l.substringAfter("\": ", l).trim().take(140)
    }

    /** Finds which H.264 encoder this app's ffmpeg has (libx264, else libopenh264). Throws a readable error. */
    private fun h264Encoder(app: Context): String {
        h264EncCache?.let { return it }
        val lines = ArrayList<String>()
        val code = ffmpegRun(app, listOf("-hide_banner", "-encoders")) { lines.add(it) }
        val text = lines.joinToString("\n")
        linkError(text)?.let { AppLog.add("CONVERT", "ffmpeg start failed:\n" + text.take(600)); throw Exception(it) }
        val enc = listOf("libx264", "libopenh264").firstOrNull { e -> lines.any { Regex("^\\s*V\\S*\\s+$e\\s").containsMatchIn(it) } }
        AppLog.add("CONVERT", "ffmpeg exit=$code, H.264 encoder: ${enc ?: "none"}")
        if (enc == null) throw Exception(
            if (code != 0) "ffmpeg did not start (code $code): " + (lines.lastOrNull() ?: "").take(100)
            else "this app's ffmpeg has no H.264 encoder (libx264)")
        h264EncCache = enc
        return enc
    }

    /**
     * Re-encodes [inp] to H.264 + AAC in an .mp4 ([out]). Progress and a Cancel button go through [item].
     * Returns null on success, otherwise a short error text.
     */
    private const val NO_SUBS = "no-subtitles-retry"

    /** Patch 70: the embedded subtitles survive the conversion; if ffmpeg cannot copy them it converts again without them. */
    private fun encodeH264(app: Context, inp: File, out: File, durationMs: Long, item: DlItem, label: String): String? {
        val r = encodeH264Once(app, inp, out, durationMs, item, label, true)
        if (r != NO_SUBS) return r
        try { out.delete() } catch (_: Exception) { }
        return encodeH264Once(app, inp, out, durationMs, item, label, false)
    }

    private fun encodeH264Once(app: Context, inp: File, out: File, durationMs: Long, item: DlItem, label: String, keepSubs: Boolean): String? {
        val enc = try { h264Encoder(app) } catch (e: Exception) { return e.message ?: "ffmpeg error" }
        val video = if (enc == "libx264") listOf("-c:v", "libx264", "-preset", "veryfast", "-crf", "23")
                    else listOf("-c:v", enc, "-b:v", "3M")
        val args = listOf("-y", "-nostdin", "-i", inp.absolutePath, "-map", "0:v:0", "-map", "0:a:0?") +
            (if (keepSubs) listOf("-map", "0:s?") else emptyList()) + video +
            listOf("-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "160k") +
            (if (keepSubs) listOf("-c:s", "mov_text") else emptyList()) +
            listOf("-movflags", "+faststart", out.absolutePath)
        AppLog.add("CONVERT", "ffmpeg " + args.joinToString(" ") { if (it.startsWith("/")) "<file>" else it })
        val tail = ArrayDeque<String>()
        val code = try {
            ffmpegRun(app, args, onProc = { p -> item.onCancel = { p.destroy() } }) { s ->
                val m = ffTimeRe.find(s)
                if (m != null) {
                    val sec = m.groupValues[1].toInt() * 3600 + m.groupValues[2].toInt() * 60 + m.groupValues[3].toDouble()
                    if (durationMs > 0) item.progress = (sec * 1000 / durationMs).toFloat().coerceIn(0f, 1f)
                    val speed = ffSpeedRe.find(s)?.groupValues?.get(1)
                    item.status = "$label ${(item.progress * 100).toInt()}%" + (if (speed != null) "  •  ${speed}x" else "")
                } else {
                    tail.addLast(s.trim().take(200))
                    if (tail.size > 14) tail.removeFirst()
                }
            }
        } catch (e: Exception) { return e.message ?: "ffmpeg error" }
        if (item.cancelled) return "Cancelled"
        if (code != 0 || !out.exists() || out.length() == 0L) {
            val all = tail.joinToString("\n")
            AppLog.add("CONVERT", "ffmpeg failed (code $code):\n$all")
            if (keepSubs && (all.contains("subtitle", true) || all.contains("mov_text", true))) {
                AppLog.add("CONVERT", "the subtitles could not be copied - converting again without them")
                return NO_SUBS
            }
            return linkError(all) ?: when {
                all.contains("Unknown encoder", true) -> "this app's ffmpeg has no H.264 encoder (libx264)"
                all.contains("av1", true) && (all.contains("hardware accelerated", true) || all.contains("Failed to get pixel format", true) ||
                    all.contains("Unknown decoder", true) || all.contains("not found", true)) ->
                    "this app's ffmpeg cannot decode AV1 (no dav1d / libaom)"
                all.contains("Unknown decoder", true) -> "this app's ffmpeg cannot read this video's codec"
                else -> tail.lastOrNull() ?: "ffmpeg stopped (code $code)"
            }
        }
        return null
    }

    private fun durationMs(f: File): Long = try {
        val r = android.media.MediaMetadataRetriever()
        try { r.setDataSource(f.absolutePath); r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
        finally { r.release() }
    } catch (_: Exception) { 0L }

    /** True when the video in [f] is not H.264 (AV1 / VP9 / HEVC ...). */
    private fun needsAvc(f: File, opt: FormatOption): Boolean {
        val ex = MediaExtractor()
        return try {
            ex.setDataSource(f.absolutePath)
            var mime: String? = null
            for (i in 0 until ex.trackCount) {
                val m = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                if (m.startsWith("video/")) { mime = m; break }
            }
            if (mime != null) !mime.equals("video/avc", true) else !opt.safe
        } catch (_: Exception) { !opt.safe } finally { try { ex.release() } catch (_: Exception) {} }
    }

    /**
     * Downloaded list > menu > "Convert to H.264". Re-encodes a saved video with the ffmpeg inside the app
     * and saves it next to the original ("<name> [H264].mp4"). Progress is shown in the Downloading list.
     */
    fun convertToH264(ctx: Context, f: SavedFile) {
        val app = ctx.applicationContext
        val item = DlItem(f.uri.toString(), FormatOption("Convert to H.264", false, "", 0, "", true, 0, null), null)
        item.isConvert = true
        item.title = f.name.substringBeforeLast('.')
        item.status = "Preparing..."
        items.add(0, item)
        ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java))
        scope.launch {
            val dir = File(Prefs.cacheRoot(app), "conv/${item.id}").apply { mkdirs() }
            try {
                val inp = File(dir, "in." + f.name.substringAfterLast('.', "mp4"))
                val src = app.contentResolver.openInputStream(f.uri) ?: throw Exception("could not open the video")
                src.use { i -> inp.outputStream().use { o -> i.copyTo(o) } }
                val outName = f.name.substringBeforeLast('.') + " [H264].mp4"
                val out = File(dir, outName)
                val err = encodeH264(app, inp, out, if (f.durationMs > 0) f.durationMs else durationMs(inp), item, "Converting to H.264")
                if (item.cancelled) { item.status = "Cancelled"; return@launch }
                if (err != null) throw Exception(err)
                item.status = "Saving..."
                if (saveToGallery(app, out)) {
                    DlMeta.save(app, outName, DlMeta.get(app, f.name)?.url ?: "", "Converted from \"${f.name}\" to H.264 (AVC) + AAC with the ffmpeg inside the app (libx264)")
                    syncHistory(app)
                    try { val t = thumbFile(app, f.name); if (t.exists()) t.copyTo(thumbFile(app, outName), overwrite = true) } catch (_: Exception) {}
                    item.progress = 1f
                    item.status = "Completed • h264, aac"
                } else { item.failed = true; item.status = "Failed: could not save the converted file" }
            } catch (e: Exception) {
                if (!item.cancelled) { item.failed = true; item.status = "Failed: " + (e.message ?: "convert error").take(160) }
            } finally {
                try { dir.deleteRecursively() } catch (_: Exception) {}
                item.running = false
                savedVersion++
                DlNotify.result(app, item)      // Patch 94
            }
        }
    }

    /** "Convert to audio": copies the AAC track of a video into an .m4a in Music/YawStar (no re-encoding). Returns null on success, else an error text. */
    fun extractAudio(ctx: Context, f: SavedFile): String? {
        val app = ctx.applicationContext
        val dir = File(Prefs.cacheRoot(app), "conv").apply { mkdirs() }
        val out = File(dir, f.name.substringBeforeLast('.') + ".m4a")
        val ex = MediaExtractor()
        var mux: MediaMuxer? = null
        var started = false
        return try {
            ex.setDataSource(app, f.uri, null)
            val track = (0 until ex.trackCount).firstOrNull {
                ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME) == "audio/mp4a-latm"
            } ?: return "This video has no AAC audio track to copy."
            ex.selectTrack(track)
            mux = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val idx = mux.addTrack(ex.getTrackFormat(track))
            mux.start(); started = true
            val buf = ByteBuffer.allocate(1 shl 20)
            val info = MediaCodec.BufferInfo()
            while (true) {
                buf.clear()
                val n = ex.readSampleData(buf, 0)
                if (n < 0) break
                info.set(0, n, ex.sampleTime, if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                mux.writeSampleData(idx, buf, info)
                ex.advance()
            }
            mux.stop(); started = false
            if (saveToGallery(app, out)) {
                DlMeta.save(app, out.name, DlMeta.get(app, f.name)?.url ?: "",
                    "Audio track of \"${f.name}\" copied without re-encoding (MediaExtractor + MediaMuxer)")
                syncHistory(app)
                null
            } else "Could not save the audio file."
        } catch (e: Exception) {
            "Convert failed: " + (e.message ?: "unknown error").take(80)
        } finally {
            try { if (started) mux?.stop() } catch (_: Exception) {}
            try { mux?.release() } catch (_: Exception) {}
            try { ex.release() } catch (_: Exception) {}
            out.delete()
        }
    }
}
