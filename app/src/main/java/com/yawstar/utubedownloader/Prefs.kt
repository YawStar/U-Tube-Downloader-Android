package com.yawstar.utubedownloader

import androidx.compose.runtime.mutableIntStateOf
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Patch 25: all user settings (Settings screen). The update settings stay in AppPrefs, the clipboard switch in ClipMonitor. */
object Prefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("yawstar", Context.MODE_PRIVATE)

    // ---- values the UI reacts to immediately ----
    var theme by mutableStateOf("system")       // system | light | dark
    var labelMode by mutableStateOf("always")   // always | selected | never
    var accent by mutableStateOf("purple")      // Patch 48: material_you | blue | red | green | purple | yellow | orange | mono
    var highContrast by mutableStateOf(false)   // Patch 48: pure black (dark) / pure white (light)
    var hideThumbs by mutableIntStateOf(0)      // Patch 48: bit 1 = link preview on Home, 2 = Downloaded list, 4 = Downloading list
    var cardHide by mutableIntStateOf(0)        // Patch 110: parts of the download sheet (after Fetch) the person hid, see SHEET_PARTS in Settings.kt
    var cardInfo by mutableIntStateOf(3)        // Patch 48: Downloaded card info, bit 1 duration, 2 size, 4 date, 8 type

    fun init(ctx: Context) {
        theme = p(ctx).getString("theme", "system") ?: "system"
        labelMode = p(ctx).getString("label_mode", "always") ?: "always"
        accent = p(ctx).getString("accent", "purple") ?: "purple"
        highContrast = p(ctx).getBoolean("high_contrast", false)
        hideThumbs = p(ctx).getInt("hide_thumbs", 0)
        cardInfo = p(ctx).getInt("card_info", 3)
        cardHide = p(ctx).getInt("card_hide", 0)
    }
    fun setAccent(ctx: Context, v: String) { accent = v; p(ctx).edit().putString("accent", v).apply() }
    fun setHighContrast(ctx: Context, v: Boolean) { highContrast = v; p(ctx).edit().putBoolean("high_contrast", v).apply() }
    fun setHideThumbs(ctx: Context, v: Int) { hideThumbs = v; p(ctx).edit().putInt("hide_thumbs", v).apply() }
    fun setCardHide(ctx: Context, v: Int) { cardHide = v; p(ctx).edit().putInt("card_hide", v).apply() }
    fun setCardInfo(ctx: Context, v: Int) { cardInfo = v; p(ctx).edit().putInt("card_info", v).apply() }

    /** Patch 48: "Use item URL instead of playlist URL": a YouTube video link that also carries a playlist is cut down to the video itself. */
    fun useItemUrl(ctx: Context) = p(ctx).getBoolean("item_url", true)
    fun setUseItemUrl(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("item_url", v).apply() }
    fun cleanUrl(ctx: Context, url: String): String {
        val u = url.trim()
        if (!useItemUrl(ctx)) return u
        return try {
            val uri = Uri.parse(u)
            val host = uri.host?.lowercase() ?: return u
            val yt = host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
            if (!yt || (host != "youtu.be" && uri.getQueryParameter("v") == null)) return u   // pure playlist links stay as they are
            val drop = setOf("list", "index", "start_radio", "pp")
            val names = uri.queryParameterNames
            if (names.none { it in drop }) return u
            val b = uri.buildUpon().clearQuery()
            names.filter { it !in drop }.forEach { k -> uri.getQueryParameters(k).forEach { v -> b.appendQueryParameter(k, v) } }
            b.build().toString()
        } catch (_: Exception) { u }
    }
    fun setTheme(ctx: Context, v: String) { theme = v; p(ctx).edit().putString("theme", v).apply() }
    fun setLabelMode(ctx: Context, v: String) { labelMode = v; p(ctx).edit().putString("label_mode", v).apply() }

    // ---- General ----
    fun homeScreen(ctx: Context) = p(ctx).getInt("home_screen", 0)
    fun setHomeScreen(ctx: Context, v: Int) { p(ctx).edit().putInt("home_screen", v).apply() }

    fun searchEngine(ctx: Context) = p(ctx).getString("search_engine", "youtube") ?: "youtube"
    fun setSearchEngine(ctx: Context, v: String) { p(ctx).edit().putString("search_engine", v).apply() }
    fun searchUrl(ctx: Context, q: String): String = when (searchEngine(ctx)) {
        "google" -> "https://www.google.com/search?tbm=vid&q="
        "duckduckgo" -> "https://duckduckgo.com/?ia=videos&iax=videos&q="
        "bing" -> "https://www.bing.com/videos/search?q="
        else -> "https://m.youtube.com/results?search_query="
    } + Uri.encode(q)

    // ---- Search history (newest first, max 30) ----
    fun history(ctx: Context): List<String> =
        (p(ctx).getString("search_history", "") ?: "").split("\n").filter { it.isNotBlank() }
    fun addHistory(ctx: Context, s: String) {
        val t = s.trim().replace("\n", " ")
        if (t.isEmpty()) return
        val list = listOf(t) + history(ctx).filter { it != t }
        p(ctx).edit().putString("search_history", list.take(30).joinToString("\n")).apply()
    }
    fun clearHistory(ctx: Context) { p(ctx).edit().remove("search_history").apply() }
    /** Patch 77: removes one entry (long-press on a history row of the search page). */
    fun removeHistory(ctx: Context, s: String) {
        val rest = history(ctx).filter { it != s }
        if (rest.isEmpty()) clearHistory(ctx) else p(ctx).edit().putString("search_history", rest.joinToString("\n")).apply()
    }

    // ---- Folders (Patch 55: default Download/YS-UTD/Video, Download/YS-UTD/Audio and Download/YS-UTD/Image) ----
    fun videoBase(ctx: Context) = p(ctx).getString("video_base", "Download") ?: "Download"   // Download | Movies | DCIM
    fun videoName(ctx: Context) = p(ctx).getString("video_name", "YS-UTD/Video") ?: "YS-UTD/Video"
    fun audioBase(ctx: Context) = p(ctx).getString("audio_base", "Download") ?: "Download"   // Download | Music
    fun audioName(ctx: Context) = p(ctx).getString("audio_name", "YS-UTD/Audio") ?: "YS-UTD/Audio"
    /** Patch 55: where thumbnail pictures ("Save thumbnail") are saved. Only the Download location can hold such files. */
    fun imageBase(ctx: Context) = "Download"
    fun imageName(ctx: Context) = p(ctx).getString("image_name", "YS-UTD/Image") ?: "YS-UTD/Image"
    fun setImageFolder(ctx: Context, name: String) { p(ctx).edit().putString("image_name", cleanName(name)).apply() }
    fun setVideoFolder(ctx: Context, base: String, name: String) {
        p(ctx).edit().putString("video_base", base).putString("video_name", cleanName(name)).apply()
    }
    fun setAudioFolder(ctx: Context, base: String, name: String) {
        p(ctx).edit().putString("audio_base", base).putString("audio_name", cleanName(name)).apply()
    }
    fun cleanName(s: String) = s.replace(Regex("[\\\\:*?\"<>|]"), "_").trim().trim('/').take(60)
    fun relPath(base: String, name: String) = if (name.isBlank()) base else "$base/$name"
    fun videoPath(ctx: Context) = relPath(videoBase(ctx), videoName(ctx))
    fun audioPath(ctx: Context) = relPath(audioBase(ctx), audioName(ctx))
    fun imagePath(ctx: Context) = relPath(imageBase(ctx), imageName(ctx))

    /** Every folder a file was ever saved to, so the Downloaded list still shows files after the folder is changed. */
    fun knownDirs(ctx: Context): Set<String> = p(ctx).getStringSet("known_dirs", emptySet()) ?: emptySet()
    fun addKnownDir(ctx: Context, key: String) {
        val s = knownDirs(ctx).toMutableSet()
        if (s.add(key)) p(ctx).edit().putStringSet("known_dirs", s).apply()
    }

    // ---- Downloads ----
    fun incognito(ctx: Context) = p(ctx).getBoolean("incognito", false)
    fun setIncognito(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("incognito", v).apply() }
    fun notifyDone(ctx: Context) = p(ctx).getBoolean("notify_done", true)
    fun setNotifyDone(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("notify_done", v).apply() }
    fun quickDownload(ctx: Context) = p(ctx).getBoolean("quick_download", false)
    fun setQuickDownload(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("quick_download", v).apply() }
    fun concurrent(ctx: Context) = p(ctx).getInt("concurrent", 2).coerceIn(1, 10)
    fun setConcurrent(ctx: Context, v: Int) { p(ctx).edit().putInt("concurrent", v).apply() }
    fun limitRate(ctx: Context) = p(ctx).getString("limit_rate", "") ?: ""
    fun setLimitRate(ctx: Context, v: String) { p(ctx).edit().putString("limit_rate", v).apply() }
    fun wifiOnly(ctx: Context) = p(ctx).getBoolean("wifi_only", false)
    fun setWifiOnly(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("wifi_only", v).apply() }

    // ---- Patch 51: Downloads page ----
    /** Prevent duplicate downloads: off | url (same link and type) | full (same link, format and settings). */
    fun dupMode(ctx: Context) = p(ctx).getString("dup_mode", "off") ?: "off"
    fun setDupMode(ctx: Context, v: String) { p(ctx).edit().putString("dup_mode", v).apply() }
    private fun dupLines(ctx: Context) = (p(ctx).getString("dup_log", "") ?: "").split("\n").filter { it.contains('\t') }
    /** The file name a link was saved as (remembered when a download finishes), or null. */
    fun dupFind(ctx: Context, key: String): String? =
        dupLines(ctx).lastOrNull { it.substringBefore('\t') == key }?.substringAfter('\t')
    fun dupAdd(ctx: Context, key: String, name: String) {
        val list = dupLines(ctx).filter { it.substringBefore('\t') != key } + (key.replace('\t', ' ').replace('\n', ' ') + "\t" + name.replace('\n', ' '))
        p(ctx).edit().putString("dup_log", list.takeLast(800).joinToString("\n")).apply()
    }
    fun delayMin(ctx: Context) = p(ctx).getInt("delay_min", 0)
    fun delayMax(ctx: Context) = p(ctx).getInt("delay_max", 0)
    fun setDelay(ctx: Context, min: Int, max: Int) {
        val hi = max.coerceIn(0, 3600); val lo = min.coerceIn(0, hi)
        p(ctx).edit().putInt("delay_min", lo).putInt("delay_max", hi).apply()
    }
    fun meteredOk(ctx: Context) = p(ctx).getBoolean("metered_ok", true)
    fun setMeteredOk(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("metered_ok", v).apply() }
    fun forceIpv4(ctx: Context) = p(ctx).getBoolean("force_ipv4", false)
    fun setForceIpv4(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("force_ipv4", v).apply() }
    fun useCookies(ctx: Context) = p(ctx).getBoolean("use_cookies", true)
    fun setUseCookies(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("use_cookies", v).apply() }
    fun proxy(ctx: Context) = p(ctx).getString("proxy", "") ?: ""
    fun setProxy(ctx: Context, v: String) { p(ctx).edit().putString("proxy", v.trim()).apply() }
    /** Preferred download type: auto | audio | video - which choice of the format sheet is selected first. */
    fun prefType(ctx: Context) = p(ctx).getString("pref_type", "auto") ?: "auto"
    fun setPrefType(ctx: Context, v: String) { p(ctx).edit().putString("pref_type", v).apply() }
    fun rememberType(ctx: Context) = p(ctx).getBoolean("remember_type", false)
    fun setRememberType(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("remember_type", v).apply() }
    fun lastType(ctx: Context) = p(ctx).getString("last_type", "video") ?: "video"
    fun setLastType(ctx: Context, v: String) { p(ctx).edit().putString("last_type", v).apply() }
    fun fragments(ctx: Context) = p(ctx).getInt("conc_frags", 1).coerceIn(1, 16)
    fun setFragments(ctx: Context, v: Int) { p(ctx).edit().putInt("conc_frags", v).apply() }
    fun bufferSize(ctx: Context) = p(ctx).getString("buffer_size", "") ?: ""
    fun setBufferSize(ctx: Context, v: String) { p(ctx).edit().putString("buffer_size", v.trim()).apply() }
    fun socketTimeout(ctx: Context) = p(ctx).getString("socket_timeout", "") ?: ""
    fun setSocketTimeout(ctx: Context, v: String) { p(ctx).edit().putString("socket_timeout", v.trim()).apply() }
    fun retries(ctx: Context) = p(ctx).getString("retries", "") ?: ""
    fun setRetries(ctx: Context, v: String) { p(ctx).edit().putString("retries", v.trim()).apply() }
    fun fragRetries(ctx: Context) = p(ctx).getString("frag_retries", "") ?: ""
    fun setFragRetries(ctx: Context, v: String) { p(ctx).edit().putString("frag_retries", v.trim()).apply() }
    fun scheduleOn(ctx: Context) = p(ctx).getBoolean("sched_on", false)
    fun setScheduleOn(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("sched_on", v).apply() }
    fun schedStart(ctx: Context) = p(ctx).getInt("sched_start", 0)
    fun schedEnd(ctx: Context) = p(ctx).getInt("sched_end", 0)
    fun setSchedule(ctx: Context, start: Int, end: Int) { p(ctx).edit().putInt("sched_start", start).putInt("sched_end", end).apply() }
    fun fmtTime(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)
    /** "Download on schedule": null when downloads may run now, else the time (HH:mm) they start again. */
    fun scheduleWait(ctx: Context): String? {
        if (!scheduleOn(ctx)) return null
        val s = schedStart(ctx); val e = schedEnd(ctx)
        if (s == e) return null
        val c = java.util.Calendar.getInstance()
        val now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
        val inside = if (s < e) now in s until e else now >= s || now < e
        return if (inside) null else fmtTime(s)
    }
    fun resetDownloads(ctx: Context) {
        p(ctx).edit().apply {
            listOf("incognito", "item_url", "notify_done", "quick_download", "wifi_only", "concurrent", "limit_rate", "dup_mode", "delay_min", "delay_max", "metered_ok",
                "force_ipv4", "use_cookies", "proxy", "pref_type", "remember_type", "conc_frags", "buffer_size", "socket_timeout", "retries",
                "frag_retries", "sched_on", "sched_start", "sched_end").forEach { remove(it) }
        }.apply()
    }

    // ---- Processing ----
    fun fileTemplate(ctx: Context) = p(ctx).getString("file_template", "title") ?: "title"
    fun setFileTemplate(ctx: Context, v: String) { p(ctx).edit().putString("file_template", v).apply() }
    /** The old "File name" choice of Settings > Processing; it is the starting value of the new filename templates (Patch 50). */
    private fun legacyTemplate(ctx: Context): String = when (fileTemplate(ctx)) {
        "title_uploader" -> "%(title).60s - %(uploader).30s"
        "uploader_title" -> "%(uploader).30s - %(title).60s"
        "id" -> "%(id)s"
        else -> "%(title).80s"
    }
    /** Patch 50: yt-dlp output template (without the extension) for videos / audio. */
    fun template(ctx: Context, audio: Boolean): String {
        val t = (p(ctx).getString(if (audio) "tpl_audio" else "tpl_video", null) ?: legacyTemplate(ctx))
            .replace(Regex("[/\\\\]"), " ").trim()
        return t.ifEmpty { "%(title).80s" }
    }
    fun setTemplate(ctx: Context, audio: Boolean, v: String) {
        p(ctx).edit().putString(if (audio) "tpl_audio" else "tpl_video", v.trim()).apply()
    }
    fun savedTemplates(ctx: Context): List<String> =
        (p(ctx).getString("tpl_saved", "") ?: "").split("\n").filter { it.isNotBlank() }
    fun addSavedTemplate(ctx: Context, v: String) {
        val t = v.trim(); if (t.isEmpty()) return
        p(ctx).edit().putString("tpl_saved", (savedTemplates(ctx).filter { it != t } + t).joinToString("\n")).apply()
    }
    fun removeSavedTemplate(ctx: Context, v: String) {
        p(ctx).edit().putString("tpl_saved", savedTemplates(ctx).filter { it != v }.joinToString("\n")).apply()
    }

    // ---- Patch 50: Folders page ----
    fun checkStorage(ctx: Context) = p(ctx).getBoolean("check_storage", true)
    fun setCheckStorage(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("check_storage", v).apply() }
    fun noPart(ctx: Context) = p(ctx).getBoolean("no_part", false)
    fun setNoPart(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("no_part", v).apply() }
    fun keepFragments(ctx: Context) = p(ctx).getBoolean("keep_fragments", false)
    fun setKeepFragments(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("keep_fragments", v).apply() }
    fun trimNames(ctx: Context) = p(ctx).getBoolean("trim_names", true)
    fun setTrimNames(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("trim_names", v).apply() }
    fun restrictNames(ctx: Context) = p(ctx).getBoolean("restrict_names", false)
    fun setRestrictNames(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("restrict_names", v).apply() }
    /** Save to subdirectory: bit 1 = website (YouTube, Facebook ...), bit 2 = media type (Video / Audio). */
    fun subdirMask(ctx: Context) = p(ctx).getInt("subdir", 0)
    fun setSubdirMask(ctx: Context, v: Int) { p(ctx).edit().putInt("subdir", v).apply() }
    fun cacheExternal(ctx: Context) = p(ctx).getBoolean("cache_external", false)
    fun setCacheExternal(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("cache_external", v).apply() }
    /** Where unfinished downloads are kept: the app's internal cache, or (if chosen and writable) the app's folder on shared storage. */
    fun cacheRoot(ctx: Context): java.io.File {
        if (cacheExternal(ctx)) {
            val d = ctx.getExternalFilesDir(null)?.let { java.io.File(it, "cache") }
            if (d != null && (d.isDirectory || d.mkdirs()) && d.canWrite()) return d
        }
        return ctx.cacheDir
    }
    fun resetFolders(ctx: Context) {
        p(ctx).edit().apply {
            listOf("video_base", "video_name", "audio_base", "audio_name", "image_name", "tpl_video", "tpl_audio", "tpl_saved",
                "check_storage", "no_part", "keep_fragments", "trim_names", "restrict_names", "subdir", "cache_external",
                "file_template").forEach { remove(it) }
        }.apply()
    }
    // ---- Patch 53: Processing page ----
    /** SponsorBlock categories, in the order of the check boxes (bit 0 = first). */
    val sbNames = listOf("music_offtopic", "sponsor", "intro", "outro", "selfpromo", "preview", "filler", "interaction", "hook")
    fun useSponsorBlock(ctx: Context) = p(ctx).getBoolean("sb_use", true)
    fun setUseSponsorBlock(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("sb_use", v).apply() }
    fun sbMask(ctx: Context) = p(ctx).getInt("sb_mask", 0)
    fun setSbMask(ctx: Context, v: Int) { p(ctx).edit().putInt("sb_mask", v).apply() }
    fun sbCategories(ctx: Context): List<String> { val m = sbMask(ctx); return sbNames.filterIndexed { i, _ -> m and (1 shl i) != 0 } }
    fun sbUrl(ctx: Context) = p(ctx).getString("sb_url", "") ?: ""
    fun setSbUrl(ctx: Context, v: String) { p(ctx).edit().putString("sb_url", v.trim()).apply() }
    fun mtime(ctx: Context) = p(ctx).getBoolean("mtime", false)
    fun setMtime(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("mtime", v).apply() }
    fun writeDescription(ctx: Context) = p(ctx).getBoolean("write_description", false)
    fun setWriteDescription(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("write_description", v).apply() }
    fun useExtraCommands(ctx: Context) = p(ctx).getBoolean("use_extra_commands", true)
    fun setUseExtraCommands(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("use_extra_commands", v).apply() }
    fun forceKeyframes(ctx: Context) = p(ctx).getBoolean("force_keyframes", false)
    fun setForceKeyframes(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("force_keyframes", v).apply() }
    /** "" = Default (what the download card chose), else kbps like "192". */
    fun audioBitrate(ctx: Context) = p(ctx).getString("audio_bitrate", "") ?: ""
    fun setAudioBitrate(ctx: Context, v: String) { p(ctx).edit().putString("audio_bitrate", v).apply() }
    fun embedThumbAudio(ctx: Context) = p(ctx).getBoolean("embed_thumb_audio", true)
    fun setEmbedThumbAudio(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("embed_thumb_audio", v).apply() }
    fun cropThumb(ctx: Context) = p(ctx).getBoolean("crop_thumb", true)
    fun setCropThumb(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("crop_thumb", v).apply() }
    fun embedSubs(ctx: Context) = p(ctx).getBoolean("embed_subs", true)
    fun setEmbedSubs(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("embed_subs", v).apply() }
    fun writeSubs(ctx: Context) = p(ctx).getBoolean("write_subs", false)
    fun setWriteSubs(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("write_subs", v).apply() }
    fun writeAutoSubs(ctx: Context) = p(ctx).getBoolean("write_auto_subs", false)
    fun setWriteAutoSubs(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("write_auto_subs", v).apply() }
    fun noKeepSubs(ctx: Context) = p(ctx).getBoolean("no_keep_subs", true)
    fun setNoKeepSubs(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("no_keep_subs", v).apply() }
    fun subLangs(ctx: Context) = (p(ctx).getString("sub_langs", "") ?: "").ifBlank { "en.*" }
    fun setSubLangs(ctx: Context, v: String) { p(ctx).edit().putString("sub_langs", v.trim()).apply() }
    /** "" = Default, else srt / ass / lrc / vtt. */
    fun subFormat(ctx: Context) = p(ctx).getString("sub_format", "") ?: ""
    fun setSubFormat(ctx: Context, v: String) { p(ctx).edit().putString("sub_format", v).apply() }
    fun saveThumbnail(ctx: Context) = p(ctx).getBoolean("write_thumbnail", false)
    fun setSaveThumbnail(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("write_thumbnail", v).apply() }
    fun embedThumbVideo(ctx: Context) = p(ctx).getBoolean("embed_thumb_video", true)
    fun setEmbedThumbVideo(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("embed_thumb_video", v).apply() }
    fun thumbFormat(ctx: Context) = p(ctx).getString("thumb_format", "jpg") ?: "jpg"
    fun setThumbFormat(ctx: Context, v: String) { p(ctx).edit().putString("thumb_format", v).apply() }
    fun addChapters(ctx: Context) = p(ctx).getBoolean("add_chapters", true)
    fun setAddChapters(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("add_chapters", v).apply() }
    private val processingKeys = listOf("sb_use", "sb_mask", "sb_url", "mtime", "write_description", "use_extra_commands", "force_keyframes",
        "embed_metadata", "audio_bitrate", "embed_thumb_audio", "crop_thumb", "embed_subs", "write_subs", "write_auto_subs", "no_keep_subs",
        "sub_langs", "sub_format", "write_thumbnail", "embed_thumb_video", "thumb_format", "add_chapters", "convert_h264")
    fun resetProcessing(ctx: Context) { p(ctx).edit().apply { processingKeys.forEach { remove(it) } }.apply() }

    fun embedMetadata(ctx: Context) = p(ctx).getBoolean("embed_metadata", true)
    fun setEmbedMetadata(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("embed_metadata", v).apply() }
    /** Patch 37: "Convert to AVC after downloaded" - every downloaded video that is not H.264 is re-encoded to H.264 before it is saved. */
    fun convertH264(ctx: Context) = p(ctx).getBoolean("convert_h264", true)
    fun setConvertH264(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("convert_h264", v).apply() }

    // ---- Advanced ----
    fun extraArgs(ctx: Context) = p(ctx).getString("extra_args", "") ?: ""
    fun setExtraArgs(ctx: Context, v: String) { p(ctx).edit().putString("extra_args", v.trim()).apply() }

    /** Back to defaults. The setup-wizard flag, the YouTube login (cookies) and downloaded files are kept. */
    fun resetAll(ctx: Context) {
        p(ctx).edit().apply {
            listOf("theme", "label_mode", "accent", "high_contrast", "hide_thumbs", "card_info", "item_url", "home_screen", "search_engine", "video_base", "video_name", "audio_base",
                "audio_name", "image_name", "tpl_video", "tpl_audio", "tpl_saved", "check_storage", "no_part", "keep_fragments", "trim_names",
                "restrict_names", "subdir", "cache_external", "dup_mode", "delay_min", "delay_max", "metered_ok", "force_ipv4", "use_cookies",
                "proxy", "pref_type", "remember_type", "conc_frags", "buffer_size", "socket_timeout", "retries", "frag_retries", "sched_on",
                "sched_start", "sched_end", "incognito", "notify_done", "quick_download", "concurrent", "limit_rate", "wifi_only", "file_template",
                "embed_metadata", "convert_h264", "extra_args", "clip_monitor", "check_updates", "auto_update", "channel", "fork", "language")
                .plus(processingKeys).forEach { remove(it) }
        }.apply()
        init(ctx)
        Lang.load(ctx)
    }
}
