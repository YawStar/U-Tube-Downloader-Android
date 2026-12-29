package com.yawstar.utubedownloader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Patch 46: remembers the link and the yt-dlp command of every file the app saved, so the Downloaded list > menu
 * can show them. Keyed by the file name in the Gallery; follows rename and delete.
 */
object DlMeta {
    class Info(val url: String, val cmd: String, val time: Long)

    private const val KEY = "meta"
    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences("yawstar_meta", Context.MODE_PRIVATE)
    private fun load(ctx: Context): JSONObject =
        try { JSONObject(p(ctx).getString(KEY, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }

    private fun store(ctx: Context, o: JSONObject) {
        // keep the newest 800 files only
        if (o.length() > 800) {
            val oldest = o.keys().asSequence().toList().sortedBy { o.optJSONObject(it)?.optLong("t") ?: 0L }
            oldest.take(o.length() - 800).forEach { o.remove(it) }
        }
        p(ctx).edit().putString(KEY, o.toString()).apply()
    }

    @Synchronized fun save(ctx: Context, name: String, url: String, cmd: String) {
        DlHidden.unhide(ctx, name)      // Patch 72: a new file with this name is a new item for the list
        try {
            val o = load(ctx)
            o.put(name, JSONObject().put("u", url).put("c", cmd).put("t", System.currentTimeMillis()))
            store(ctx, o)
        } catch (_: Exception) {}
    }

    @Synchronized fun get(ctx: Context, name: String): Info? = try {
        load(ctx).optJSONObject(name)?.let { Info(it.optString("u"), it.optString("c"), it.optLong("t")) }
    } catch (_: Exception) { null }

    @Synchronized fun rename(ctx: Context, old: String, new: String) {
        try {
            val o = load(ctx)
            val v = o.optJSONObject(old) ?: return
            o.remove(old); o.put(new, v); store(ctx, o)
        } catch (_: Exception) {}
    }

    @Synchronized fun remove(ctx: Context, name: String) {
        try { val o = load(ctx); if (o.has(name)) { o.remove(name); store(ctx, o) } } catch (_: Exception) {}
    }
}

/**
 * Patch 56: the Downloaded list remembers every file (name, link, size, date, type). A file that is no longer on the phone
 * stays in the list as "File not found" (with its link, so it can be downloaded again). The list is part of the backup.
 */
object DlHistory {
    class Entry(val name: String, val url: String, val size: Long, val time: Long, val audio: Boolean, val durationMs: Long)

    private const val KEY = "history"
    private const val MAX = 1000
    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences("yawstar_meta", Context.MODE_PRIVATE)

    private fun parse(text: String?): List<Entry> = try {
        val a = JSONArray(text ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val n = o.optString("n")
            if (n.isEmpty()) null else Entry(n, o.optString("u"), o.optLong("s"), o.optLong("t"), o.optBoolean("a"), o.optLong("d"))
        }
    } catch (_: Exception) { emptyList() }

    private fun toArray(list: List<Entry>): JSONArray {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("n", it.name).put("u", it.url).put("s", it.size).put("t", it.time).put("a", it.audio).put("d", it.durationMs)) }
        return a
    }

    private fun store(ctx: Context, list: List<Entry>) {
        val kept = if (list.size > MAX) list.sortedByDescending { it.time }.take(MAX) else list
        p(ctx).edit().putString(KEY, toArray(kept).toString()).apply()
    }

    @Synchronized fun load(ctx: Context): List<Entry> = parse(p(ctx).getString(KEY, "[]"))

    /** Adds / refreshes an entry for every file found on the phone. An empty scan changes nothing. */
    @Synchronized fun sync(ctx: Context, files: List<SavedFile>) {
        if (files.isEmpty()) return
        val cur = load(ctx).associateBy { it.name }.toMutableMap()
        var changed = false
        // Patch 101: a file that was removed from the list (but kept on the phone) must not get a history entry again
        val hidden = DlHidden.names(ctx)
        for (f in files) {
            if (f.name in hidden) continue
            val old = cur[f.name]
            val url = DlMeta.get(ctx, f.name)?.url?.takeIf { it.isNotBlank() } ?: old?.url ?: ""
            val dur = if (f.durationMs > 0) f.durationMs else old?.durationMs ?: 0L
            if (old == null || old.url != url || old.size != f.size || old.time != f.added || old.audio != f.audio || old.durationMs != dur) {
                cur[f.name] = Entry(f.name, url, f.size, f.added, f.audio, dur); changed = true
            }
        }
        if (changed) store(ctx, cur.values.toList())
    }

    /** Entries whose file is not on the phone (any more), newest first. */
    @Synchronized fun missing(ctx: Context, files: List<SavedFile>): List<Entry> {
        // Patch 101: removed files are never "File not found" (also cleans up entries added before this fix)
        val names = files.map { it.name }.toSet() + DlHidden.names(ctx)
        return load(ctx).filter { it.name !in names }.sortedByDescending { it.time }
    }

    @Synchronized fun remove(ctx: Context, name: String) {
        val cur = load(ctx)
        if (cur.any { it.name == name }) store(ctx, cur.filter { it.name != name })
    }

    @Synchronized fun rename(ctx: Context, old: String, new: String) {
        val cur = load(ctx)
        if (cur.none { it.name == old }) return
        store(ctx, cur.map { if (it.name == old) Entry(new, it.url, it.size, it.time, it.audio, it.durationMs) else it })
    }

    /** Old backups (Patch 54) have no list, only link + time per file name: build entries from those (size unknown). */
    @Synchronized fun mergeMeta(ctx: Context, meta: JSONObject): Int {
        val cur = load(ctx).associateBy { it.name }.toMutableMap()
        var n = 0
        for (k in meta.keys()) {
            if (k in cur) continue
            val o = meta.optJSONObject(k) ?: continue
            val ext = k.substringAfterLast('.', "").lowercase()
            val audio = ext in setOf("mp3", "m4a", "aac", "opus", "ogg", "wav", "flac")
            cur[k] = Entry(k, o.optString("u"), 0L, o.optLong("t") / 1000, audio, 0L); n++
        }
        if (n > 0) store(ctx, cur.values.toList())
        return n
    }

    @Synchronized fun toJson(ctx: Context): JSONArray = toArray(load(ctx))

    /** Restore: adds the entries that are not in the list yet. Returns how many were added. */
    @Synchronized fun merge(ctx: Context, arr: JSONArray): Int {
        val cur = load(ctx).associateBy { it.name }.toMutableMap()
        var n = 0
        for (e in parse(arr.toString())) if (e.name !in cur) { cur[e.name] = e; n++ }
        if (n > 0) store(ctx, cur.values.toList())
        return n
    }
}

/**
 * Patch 72: files that were taken out of the Downloaded list with "Remove" but kept on the phone.
 * The list does not show them; "Show removed files again" (filter menu) puts them back.
 */
object DlHidden {
    private const val KEY = "hidden"
    private const val MAX = 2000
    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences("yawstar_meta", Context.MODE_PRIVATE)

    @Synchronized fun names(ctx: Context): Set<String> = try {
        val a = JSONArray(p(ctx).getString(KEY, "[]") ?: "[]")
        (0 until a.length()).map { a.getString(it) }.toSet()
    } catch (_: Exception) { emptySet() }

    private fun store(ctx: Context, s: Collection<String>) {
        val a = JSONArray()
        s.toList().takeLast(MAX).forEach { a.put(it) }
        p(ctx).edit().putString(KEY, a.toString()).apply()
    }

    @Synchronized fun hide(ctx: Context, list: Collection<String>) { store(ctx, names(ctx) + list) }

    @Synchronized fun unhide(ctx: Context, name: String) {
        val cur = names(ctx)
        if (name in cur) store(ctx, cur - name)
    }

    @Synchronized fun clear(ctx: Context) { p(ctx).edit().remove(KEY).apply() }
}


/** Patch 83: Incognito. Names of the files that were downloaded in incognito mode: the Downloaded list does not show them
 *  and no link / command / history is kept for them (they are saved to the phone as usual). */
object DlIncog {
    private const val KEY = "incog"
    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences("yawstar_meta", Context.MODE_PRIVATE)
    @Synchronized fun names(ctx: Context): Set<String> = p(ctx).getStringSet(KEY, emptySet()) ?: emptySet()
    @Synchronized fun add(ctx: Context, name: String) {
        val s = names(ctx).toMutableSet()
        if (s.add(name)) p(ctx).edit().putStringSet(KEY, if (s.size > 3000) s.toList().takeLast(3000).toSet() else s).apply()
    }
}
