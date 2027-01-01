package com.yawstar.utubedownloader

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import java.io.File

/**
 * Patch 111: Android 8 and 9 (API 26-28). MediaStore.Downloads, RELATIVE_PATH and IS_PENDING exist only from Android 10, so on
 * these phones the files are written straight into the shared folder (Download/YS-UTD/...) with the storage permission, listed
 * by reading the folders, and shown to other apps through a FileProvider link. Nothing here runs on Android 10 and newer.
 */
object LegacyStorage {
    val active: Boolean get() = Build.VERSION.SDK_INT < 29

    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "m4v", "3gp", "avi", "flv", "ts")
    private val audioExts = setOf("mp3", "m4a", "opus", "ogg", "aac", "wav", "flac", "weba", "mka")

    fun root(): File = Environment.getExternalStorageDirectory()
    fun dir(rel: String): File = File(root(), rel)

    /** 1 = video, 2 = audio, 0 = not a media file (sidecars, temp files) */
    private fun kindOf(f: File): Int {
        if (f.name.startsWith(".")) return 0
        val e = f.extension.lowercase()
        return if (e in videoExts) 1 else if (e in audioExts) 2 else 0
    }

    fun uriOf(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

    fun scan(ctx: Context, f: File, mime: String?) {
        try { MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), if (mime == null) null else arrayOf(mime), null) } catch (_: Exception) {}
    }

    private fun freeName(dir: File, name: String): File {
        var out = File(dir, name)
        if (!out.exists()) return out
        val base = name.substringBeforeLast('.', name); val ext = name.substringAfterLast('.', "")
        var n = 1
        while (out.exists()) { out = File(dir, if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext"); n++ }
        return out
    }

    /** Copies [src] into the shared folder [rel] (for example Download/YS-UTD/Video). Returns the new file, or null when it failed. */
    fun copyIn(ctx: Context, src: File, rel: String, mime: String?, keepTime: Boolean): File? {
        val d = dir(rel)
        if (!d.isDirectory && !d.mkdirs() && !d.isDirectory) { AppLog.add("STORAGE", "could not create folder $d"); return null }
        val out = freeName(d, src.name)
        return try {
            src.inputStream().use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            if (keepTime && src.lastModified() > 0) out.setLastModified(src.lastModified())
            scan(ctx, out, mime)
            out
        } catch (e: Exception) {
            AppLog.add("STORAGE", "could not save ${out.name}: ${e.message}")
            try { out.delete() } catch (_: Exception) {}
            null
        }
    }

    private val durCache = HashMap<String, Long>()
    private fun duration(f: File): Long {
        val key = f.absolutePath + "|" + f.length() + "|" + f.lastModified()
        synchronized(durCache) { durCache[key]?.let { return it } }
        var d = 0L
        val r = MediaMetadataRetriever()
        try { r.setDataSource(f.absolutePath); d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
        catch (_: Throwable) {} finally { try { r.release() } catch (_: Throwable) {} }
        synchronized(durCache) { if (durCache.size > 3000) durCache.clear(); durCache[key] = d }
        return d
    }

    /** The media files of the given folders (and their subfolders), newest first. [targets] = folder (relative to the storage root) and audio-or-video. */
    fun list(ctx: Context, targets: List<Pair<String, Boolean>>): List<Pair<Long, SavedFile>> {
        if (!Downloads.hasMediaAccess(ctx)) return emptyList()
        val seen = HashSet<String>()
        val out = ArrayList<Pair<Long, SavedFile>>()
        for ((rel, audio) in targets) {
            val d = dir(rel)
            if (!d.isDirectory) continue
            val want = if (audio) 2 else 1
            d.walkTopDown().maxDepth(4).filter { it.isFile && kindOf(it) == want && seen.add(it.absolutePath) }.forEach { f ->
                val added = f.lastModified() / 1000
                out.add(added to SavedFile(f.name, uriOf(ctx, f), audio, f.length(), duration(f), added, f.absolutePath))
            }
        }
        return out
    }

    fun delete(ctx: Context, f: SavedFile): Boolean {
        val file = File(f.path ?: return false)
        val ok = !file.exists() || file.delete()
        if (ok) scan(ctx, file, null)      // the scan of a file that is gone takes it out of Gallery
        return ok
    }

    fun rename(ctx: Context, f: SavedFile, newName: String): Boolean {
        val file = File(f.path ?: return false)
        val target = File(file.parentFile, newName)
        if (target.exists() || !file.renameTo(target)) return false
        scan(ctx, file, null); scan(ctx, target, null)
        return true
    }

    /** Writes a small text file (the backup) into the shared folder [rel]. Returns null when it worked, else the error. */
    fun writeText(rel: String, name: String, text: String): String? {
        val d = dir(rel)
        if (!d.isDirectory && !d.mkdirs() && !d.isDirectory) return "Could not create the backup file"
        return try { File(d, name).writeText(text, Charsets.UTF_8); null } catch (e: Exception) { "Could not write the backup file" }
    }
}
