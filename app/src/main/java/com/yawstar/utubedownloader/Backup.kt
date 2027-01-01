package com.yawstar.utubedownloader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Patch 54: Backup and restore (Settings home, and "Restore from backup" in the first-launch wizard).
 * A backup is one JSON file in Download/YS-UTD/Backups. It holds up to four categories.
 */
object Backup {
    const val SETTINGS = 1   // every setting of the app
    const val SEARCH = 2     // search history
    const val HISTORY = 4    // link + command of downloaded files, "already downloaded" list, folders seen
    const val COOKIES = 8    // cookies.txt (website logins)
    const val LIST = 16      // Patch 56: the Downloaded list (name, link, size, date of every file)
    const val DEFAULT_MASK = SETTINGS or SEARCH or HISTORY or LIST

    const val REL_PATH = "Download/YS-UTD/Backups"
    const val SHOWN_PATH = "/storage/emulated/0/Download/YS-UTD/Backups"
    private const val APP = "YawStar U-Tube Downloader"

    class Res(val ok: Boolean, val message: String)

    /** Kept out of "Settings": they have their own category, or they only make sense on this phone. */
    private val SKIP = setOf("search_history", "dup_log", "known_dirs", "setup_done", "engine_tag", "engine_checked",
        "clip_last", "auto_backup_code")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("yawstar", Context.MODE_PRIVATE)
    private fun metaPrefs(ctx: Context) = ctx.getSharedPreferences("yawstar_meta", Context.MODE_PRIVATE)

    @Suppress("DEPRECATION")
    private fun versionInfo(ctx: Context): Pair<String, Int> = try {
        val i = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        (i.versionName ?: "") to i.versionCode
    } catch (_: Exception) { "" to 0 }

    // ---- automatic backup ----
    fun autoOn(ctx: Context) = prefs(ctx).getBoolean("auto_backup", false)
    fun setAuto(ctx: Context, on: Boolean) {
        // remember the version that is running now: the next new version triggers the backup
        prefs(ctx).edit().putBoolean("auto_backup", on).putInt("auto_backup_code", versionInfo(ctx).second).apply()
    }

    /** Called when the app starts: when "Automatic backup" is on and the app was updated, save a backup (without cookies). */
    fun autoIfNeeded(ctx: Context) {
        try {
            if (!autoOn(ctx)) return
            val code = versionInfo(ctx).second
            if (prefs(ctx).getInt("auto_backup_code", 0) == code) return
            prefs(ctx).edit().putInt("auto_backup_code", code).apply()
            Thread { save(ctx.applicationContext, SETTINGS or SEARCH or HISTORY or LIST, auto = true) }.start()
        } catch (_: Exception) { }
    }

    // ---- backup ----
    fun build(ctx: Context, mask: Int): String {
        val sp = prefs(ctx)
        val (ver, code) = versionInfo(ctx)
        val o = JSONObject().put("app", APP).put("format", 1).put("version", ver).put("build", code).put("time", System.currentTimeMillis())
        if (mask and SETTINGS != 0) {
            val arr = JSONArray()
            for ((k, v) in sp.all) {
                if (k in SKIP) continue
                val e = JSONObject().put("k", k)
                when (v) {
                    is Boolean -> e.put("t", "b").put("v", v)
                    is Int -> e.put("t", "i").put("v", v)
                    is Long -> e.put("t", "l").put("v", v)
                    is Float -> e.put("t", "f").put("v", v.toDouble())
                    is String -> e.put("t", "s").put("v", v)
                    is Set<*> -> e.put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                    else -> continue
                }
                arr.put(e)
            }
            o.put("settings", arr)
        }
        if (mask and SEARCH != 0) o.put("search", sp.getString("search_history", "") ?: "")
        if (mask and HISTORY != 0) {
            o.put("history", JSONObject()
                .put("meta", metaPrefs(ctx).getString("meta", "{}") ?: "{}")
                .put("dup", sp.getString("dup_log", "") ?: "")
                .put("dirs", JSONArray((sp.getStringSet("known_dirs", emptySet()) ?: emptySet()).toList())))
        }
        if (mask and LIST != 0) {
            Downloads.syncHistory(ctx)
            o.put("list", DlHistory.toJson(ctx))
        }
        if (mask and COOKIES != 0) Cookies.file(ctx).takeIf { it.exists() }?.let { o.put("cookies", it.readText()) }
        return o.toString(1)
    }

    /** Writes the backup file into Download/YS-UTD/Backups (through Android's media storage, no permission needed). */
    fun save(ctx: Context, mask: Int, auto: Boolean = false): Res {
        return try {
            val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
            val name = "YawStar_Backup" + (if (auto) "_auto" else "") + "_$stamp.json"
            if (LegacyStorage.active) {      // Patch 111: Android 8/9
                val err = LegacyStorage.writeText(REL_PATH, name, build(ctx, mask))
                if (err != null) return Res(false, err)
                AppLog.add("BACKUP", "saved $REL_PATH/$name (categories $mask)")
                return Res(true, "Backup saved: $REL_PATH/$name")
            }
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, REL_PATH)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                ?: return Res(false, "Could not create the backup file")
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(build(ctx, mask).toByteArray(Charsets.UTF_8)) }
                ?: return Res(false, "Could not write the backup file")
            ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            AppLog.add("BACKUP", "saved $REL_PATH/$name (categories $mask)")
            Res(true, "Backup saved: $REL_PATH/$name")
        } catch (e: Exception) {
            AppLog.add("BACKUP", "backup failed: $e")
            Res(false, "Backup failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    // ---- restore ----
    /** Reads a backup file and writes its categories back. Call [applyStates] on the main thread afterwards. */
    fun restore(ctx: Context, uri: Uri): Res {
        val text = try { ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } } catch (_: Exception) { null }
            ?: return Res(false, "Could not read the file")
        val o = try { JSONObject(text) } catch (_: Exception) { return Res(false, "This is not a YawStar backup file") }
        if (o.optString("app") != APP) return Res(false, "This is not a YawStar backup file")
        return try {
            val sp = prefs(ctx)
            val done = ArrayList<String>()
            o.optJSONArray("settings")?.let { arr ->
                val ed = sp.edit()
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i) ?: continue
                    val k = e.optString("k")
                    if (k.isEmpty() || k in SKIP) continue
                    when (e.optString("t")) {
                        "b" -> ed.putBoolean(k, e.optBoolean("v"))
                        "i" -> ed.putInt(k, e.optInt("v"))
                        "l" -> ed.putLong(k, e.optLong("v"))
                        "f" -> ed.putFloat(k, e.optDouble("v").toFloat())
                        "s" -> ed.putString(k, e.optString("v"))
                        "set" -> {
                            val a = e.optJSONArray("v")
                            ed.putStringSet(k, (0 until (a?.length() ?: 0)).map { a!!.getString(it) }.toSet())
                        }
                    }
                }
                ed.commit(); done.add("Settings")
            }
            if (o.has("search")) { sp.edit().putString("search_history", o.optString("search")).commit(); done.add("Search history") }
            o.optJSONObject("history")?.let { h ->
                val cur = try { JSONObject(metaPrefs(ctx).getString("meta", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
                val inc = try { JSONObject(h.optString("meta", "{}")) } catch (_: Exception) { JSONObject() }
                for (k in inc.keys()) cur.put(k, inc.get(k))
                metaPrefs(ctx).edit().putString("meta", cur.toString()).commit()
                val dirs = sp.getStringSet("known_dirs", emptySet())!!.toMutableSet()
                h.optJSONArray("dirs")?.let { a -> for (i in 0 until a.length()) dirs.add(a.getString(i)) }
                sp.edit().putString("dup_log", h.optString("dup", "")).putStringSet("known_dirs", dirs).commit()
                done.add("Download history")
                // backups made before Patch 56 have no list: rebuild entries from the link + time of each file
                if (!o.has("list")) {
                    val n = DlHistory.mergeMeta(ctx, inc)
                    if (n > 0) done.add("Download list ($n)")
                }
            }
            o.optJSONArray("list")?.let { a ->
                val n = DlHistory.merge(ctx, a)
                done.add("Download list ($n new)")
            }
            if (o.has("cookies")) { Cookies.file(ctx).writeText(o.optString("cookies")); done.add("Cookies") }
            if (done.isEmpty()) Res(false, "The backup file is empty")
            else { AppLog.add("BACKUP", "restored: " + done.joinToString()); Res(true, "Restored: " + done.joinToString(", ")) }
        } catch (e: Exception) {
            AppLog.add("BACKUP", "restore failed: $e")
            Res(false, "Restore failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** Makes the screens use the restored values (theme, accent ... and the cookies state). Main thread only. */
    fun applyStates(ctx: Context) { Prefs.init(ctx); Cookies.refresh(ctx) }
}

/** Opens the file picker, restores the chosen backup and shows the result. Returns the function that starts it. */
@Composable
fun rememberRestoreLauncher(onRestored: () -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) { Backup.restore(ctx.applicationContext, uri) }
            if (r.ok) { Backup.applyStates(ctx); Downloads.savedVersion++; onRestored() }
            Lang.toast(ctx, r.message, Toast.LENGTH_LONG).show()
        }
    }
    return { launcher.launch(arrayOf("*/*")) }
}
