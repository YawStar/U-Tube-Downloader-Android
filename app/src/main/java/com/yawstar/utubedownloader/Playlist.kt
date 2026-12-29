package com.yawstar.utubedownloader

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Patch 66: playlists. One video of a playlist (title, link, length, thumbnail). */
class PlEntry(val id: String, val url: String, val title: String, val durationSec: Int, val thumb: String?)
class PlResult(val title: String, val entries: List<PlEntry>)

object PlaylistLinks {
    private fun youtube(u: Uri): Boolean {
        val h = u.host?.lowercase() ?: return false
        return h == "youtube.com" || h.endsWith(".youtube.com")
    }

    /** A YouTube link that carries a playlist (watch?v=...&list=... or /playlist?list=...). */
    fun hasList(url: String): Boolean = try {
        val u = Uri.parse(url.trim()); youtube(u) && !u.getQueryParameter("list").isNullOrEmpty()
    } catch (_: Exception) { false }

    /** Patch 84: true when the playlist screen should open for this link: a playlist-only link, or (Settings > Downloads >
     *  "Use item URL instead of playlist URL" is Off) a video link that also carries a playlist. */
    fun opensPlaylist(ctx: android.content.Context, url: String): Boolean =
        isPurePlaylist(url) || (hasList(url) && !Prefs.useItemUrl(ctx))

    /** A link that is only a playlist (youtube.com/playlist?list=...): there is no single video to download. */
    fun isPurePlaylist(url: String): Boolean = try {
        val u = Uri.parse(url.trim())
        youtube(u) && (u.path ?: "").trimEnd('/') == "/playlist" && !u.getQueryParameter("list").isNullOrEmpty()
    } catch (_: Exception) { false }
}

/** The quality choices of the playlist screen (the exact formats of every video are not read in advance). */
object PlFormats {
    val videoHeights = listOf(360, 480, 720, 1080, 0)       // 0 = best
    val audioKinds = listOf(0, 128, 160, 320)               // 0 = M4A (no re-encoding), others = MP3 kbps

    fun video(h: Int): FormatOption {
        val cap = if (h > 0) "[height<=$h]" else ""
        // prefer H.264 (plays in every Gallery), then anything within the height limit
        val sel = "bv*$cap[vcodec^=avc1]+ba[ext=m4a]/b$cap[vcodec^=avc1]/bv*$cap+ba/b$cap/b"
        return FormatOption(if (h > 0) "Video ${h}p" else "Video best", false, sel, 0, "Playlist", true, h, null)
    }

    fun audio(kbps: Int): FormatOption =
        if (kbps == 0) FormatOption("Fast", true, "ba[ext=m4a]/ba/b", 0, "M4A", true, 0, "m4a")
        else FormatOption("Classic MP3 (${kbps}K)", true, "ba/b", 0, "MP3 ${kbps}K", true, 0, "mp3", kbps)

    fun videoLabel(h: Int) = if (h > 0) "${h}p" else "Best"
    fun audioLabel(k: Int) = if (k == 0) "M4A" else "MP3 ${k}K"
}

private val plThumbs = LruCache<String, ImageBitmap>(80)

@Composable
private fun PlThumb(url: String?, durationSec: Int, modifier: Modifier) {
    val bmp by produceState<ImageBitmap?>(url?.let { plThumbs.get(it) }, url) {
        if (url != null && value == null) value = withContext(Dispatchers.IO) {
            try {
                val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val b = c.inputStream.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 }) }
                c.disconnect()
                b?.asImageBitmap()?.also { plThumbs.put(url, it) }
            } catch (_: Throwable) { null }
        }
    }
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.BottomEnd) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (durationSec > 0) {
            val h = durationSec / 3600; val m = (durationSec % 3600) / 60; val s = durationSec % 60
            Text(if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s), fontSize = 12.sp, color = Color.White,
                modifier = Modifier.padding(4.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xAA000000)).padding(horizontal = 4.dp, vertical = 1.dp))
        }
    }
}

@Composable
private fun PlCheck(on: Boolean) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(26.dp).clip(CircleShape).background(if (on) c.primary else Color.Transparent)
        .border(2.dp, if (on) c.primary else c.outline, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = c.onPrimary)
    }
}

/** Playlist download: the videos of a playlist with check marks, Select all, quality choice and "Download (N)". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(url: String, onClose: () -> Unit, onSignIn: () -> Unit, onStart: (List<PlEntry>, FormatOption) -> Unit) {
    val ctx = LocalContext.current
    var tries by remember(url) { mutableIntStateOf(0) }
    var result by remember(url) { mutableStateOf<PlResult?>(null) }
    var err by remember(url) { mutableStateOf<String?>(null) }
    var askLogin by remember { mutableStateOf(false) }      // Patch 102
    var picked by remember(url) { mutableStateOf(emptySet<String>()) }       // links of the ticked videos
    var audio by remember { mutableStateOf(Prefs.lastType(ctx) == "audio") }
    var vq by remember { mutableIntStateOf(720) }
    var aq by remember { mutableIntStateOf(160) }

    LaunchedEffect(url, tries) {
        result = null; err = null
        try {
            val r = Downloads.fetchPlaylist(ctx, url)
            result = r; picked = r.entries.map { it.url }.toSet()
        } catch (e: Exception) { askLogin = Downloads.needsSignIn(e); err = Downloads.explain(e, url, ctx) }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text("Playlist download", fontSize = 22.sp, fontWeight = FontWeight.Medium)
                        result?.let { Text(it.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                val r = result
                when {
                    err != null -> Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text(err!!, color = MaterialTheme.colorScheme.error)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { tries++ }) { Text("Try again") }
                            if (askLogin) TextButton(onClick = onSignIn) { Text("Sign in") }
                        }
                    }
                    r == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Text("Reading the playlist...", Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    else -> {
                        val all = r.entries.size
                        Row(Modifier.fillMaxWidth().clickable {
                            picked = if (picked.size == all) emptySet() else r.entries.map { it.url }.toSet()
                        }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            PlCheck(picked.size == all && all > 0)
                            Text("Select all", Modifier.padding(start = 16.dp).weight(1f), fontSize = 17.sp)
                            Text("${picked.size} / $all", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        }
                        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                            items(r.entries, key = { it.url }) { e ->
                                val on = e.url in picked
                                Row(Modifier.fillMaxWidth().clickable { picked = if (on) picked - e.url else picked + e.url }
                                    .padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.height(72.dp), contentAlignment = Alignment.Center) { PlCheck(on) }
                                    Spacer(Modifier.width(14.dp))
                                    PlThumb(e.thumb, e.durationSec, Modifier.size(width = 128.dp, height = 72.dp))
                                    Text(e.title, Modifier.padding(start = 12.dp).weight(1f), fontSize = 16.sp, maxLines = 3,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (r.entries.isEmpty()) item {
                                Text("No videos found in this playlist", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        HorizontalDivider()
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !audio, onClick = { audio = false }, label = { Text("Video") })
                                FilterChip(selected = audio, onClick = { audio = true }, label = { Text("Music") })
                                Spacer(Modifier.width(8.dp))
                                if (!audio) PlFormats.videoHeights.forEach { h ->
                                    FilterChip(selected = vq == h, onClick = { vq = h }, label = { Text(PlFormats.videoLabel(h)) })
                                } else PlFormats.audioKinds.forEach { k ->
                                    FilterChip(selected = aq == k, onClick = { aq = k }, label = { Text(PlFormats.audioLabel(k)) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                val list = r.entries.filter { it.url in picked }
                                Prefs.setLastType(ctx, if (audio) "audio" else "video")
                                onStart(list, if (audio) PlFormats.audio(aq) else PlFormats.video(vq))
                            }, enabled = picked.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp)) {
                                Text("Download (${picked.size})", fontSize = 17.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
