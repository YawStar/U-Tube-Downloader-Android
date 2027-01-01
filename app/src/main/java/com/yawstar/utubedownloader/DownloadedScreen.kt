package com.yawstar.utubedownloader

import android.content.Context
import android.graphics.BitmapFactory
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Icons that are not in material-icons-core (same approach as Icons.kt)
private fun vec(name: String, path: String): ImageVector =
    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f)
        .addPath(pathData = PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black))
        .build()

private val MusicNote: ImageVector by lazy {
    vec("MusicNote", "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z")
}
private val FilterList: ImageVector by lazy {
    vec("FilterList", "M10,18h4v-2h-4v2zM3,6v2h18V6H3zM6,13h12v-2H6v2z")
}
// Patch 93: arrow pointing up (Material "arrow_upward") for the Back to top button
private val ArrowUp: ImageVector by lazy {
    vec("ArrowUp", "M4,12l1.41,1.41L11,7.83V20h2V7.83l5.58,5.59L20,12l-8,-8 -8,8z")
}

private val thumbCache = LruCache<String, ImageBitmap>(120)

/** True while the Downloaded list is in multi-select mode; MainActivity hides the bottom bar then. */
object DownloadSelection { var active by mutableStateOf(false) }

private fun loadThumb(ctx: Context, f: SavedFile): ImageBitmap? {
    // Patch 20/21: the thumbnail saved at download time comes first (always works, even for AV1 videos)
    try {
        val tf = Downloads.thumbFile(ctx, f.name)
        if (tf.exists()) BitmapFactory.decodeFile(tf.absolutePath, BitmapFactory.Options().apply { inSampleSize = 2 })
            ?.let { return it.asImageBitmap() }
    } catch (_: Throwable) {}
    if (android.os.Build.VERSION.SDK_INT >= 29) try { return ctx.contentResolver.loadThumbnail(f.uri, Size(240, 240), null).asImageBitmap() } catch (_: Throwable) {}
    if (f.audio) return null
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(ctx, f.uri)
        r.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.asImageBitmap()
    } catch (e: Throwable) { null } finally { try { r.release() } catch (_: Throwable) {} }
}

private fun fmtDuration(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

/** Video frame / album art from MediaStore; a play or music icon while loading or when none exists. */
@Composable
private fun Thumb(f: SavedFile, modifier: Modifier) {
    val ctx = LocalContext.current
    val key = f.uri.toString()
    val bmp by produceState<ImageBitmap?>(thumbCache.get(key), f.uri) {
        if (value == null) value = withContext(Dispatchers.IO) {
            try { loadThumb(ctx, f)?.also { thumbCache.put(key, it) } } catch (_: Throwable) { null }
        }
    }
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(if (f.audio) MusicNote else Icons.Filled.PlayArrow, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SelectDot(checked: Boolean) {
    val c = MaterialTheme.colorScheme.primary
    Box(Modifier.size(24.dp).clip(CircleShape)
        .background(if (checked) c else Color.Transparent)
        .border(2.dp, if (checked) c else MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center) {
        if (checked) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
private fun SavedRow(f: SavedFile, selecting: Boolean, checked: Boolean, onClick: () -> Unit, onMore: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick)
        .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (selecting) { SelectDot(checked); Spacer(Modifier.width(12.dp)) }
        if ((Prefs.hideThumbs and 2) == 0) Thumb(f, Modifier.size(84.dp))      // Patch 48: Hide thumbnails
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(f.name.substringBeforeLast('.'), maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontSize = 15.sp, lineHeight = 20.sp)
            // Patch 48: Modify download card: which details the card shows
            val info = Prefs.cardInfo
            val line = listOfNotNull(
                if ((info and 1) != 0 && f.durationMs > 0) fmtDuration(f.durationMs) else null,
                if ((info and 2) != 0) fmtSize(f.size).ifEmpty { null } else null,
                if ((info and 4) != 0 && f.added > 0) dateText(f.added) else null,
                if ((info and 8) != 0) f.name.substringAfterLast('.', "").uppercase().ifEmpty { null } else null,
            ).joinToString("  |  ")
            if (line.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (f.audio) MusicNote else Icons.Filled.PlayArrow, null, Modifier.size(16.dp), tint = muted)
                Spacer(Modifier.width(4.dp))
                Text(line, fontSize = 12.sp, color = muted)
            }
        }
        if (selecting) Spacer(Modifier.width(12.dp))
        else IconButton(onClick = onMore) { Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = muted) }
    }
}

/** Patch 56: a record of a file that is not on the phone any more. */
@Composable
private fun GoneRow(e: DlHistory.Entry, selecting: Boolean, checked: Boolean, onClick: () -> Unit, onMore: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick)
        .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (selecting) { SelectDot(checked); Spacer(Modifier.width(12.dp)) }
        if ((Prefs.hideThumbs and 2) == 0) Box(Modifier.size(84.dp).clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(if (e.audio) MusicNote else Icons.Filled.PlayArrow, null, tint = muted)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(e.name.substringBeforeLast('.'), maxLines = 2, overflow = TextOverflow.Ellipsis,
                fontSize = 15.sp, lineHeight = 20.sp, color = muted)
            // Patch 109: Modify download card (Settings > General) applies here too (no duration: the file is gone)
            val info = Prefs.cardInfo
            val line = listOfNotNull(
                if ((info and 2) != 0 && e.size > 0) fmtSize(e.size).ifEmpty { null } else null,
                if ((info and 4) != 0 && e.time > 0) dateText(e.time) else null,
                if ((info and 8) != 0) e.name.substringAfterLast('.', "").uppercase().ifEmpty { null } else null,
            ).joinToString("  |  ")
            Text("File not found", fontSize = 12.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
            if (line.isNotEmpty()) Text(line, fontSize = 12.sp, color = muted)
        }
        if (selecting) Spacer(Modifier.width(12.dp))
        else IconButton(onClick = onMore) { Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = muted) }
    }
}

/** Thumbnail from a web link (used by the Downloading row before the file exists). */
@Composable
private fun RemoteThumb(url: String?, modifier: Modifier) {
    val bmp by produceState<ImageBitmap?>(url?.let { thumbCache.get(it) }, url) {
        if (url != null && value == null) value = withContext(Dispatchers.IO) {
            try {
                val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val b = c.inputStream.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
                }
                c.disconnect()
                b?.asImageBitmap()?.also { thumbCache.put(url, it) }
            } catch (_: Throwable) { null }
        }
    }
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Card for a download that is running, failed or was cancelled (finished ones move into the saved list). */
@Composable
private fun ActiveRow(d: DlItem, onSignIn: (String?) -> Unit, onRetry: (DlItem) -> Unit) {
    val ctx = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val title = if (d.title == d.url) "Getting video info..." else d.title
    val statusLine = if (d.running && d.speed.isNotEmpty() && d.status.startsWith("Downloading"))
        "${d.option.title}  •  ${d.status}  •  ${d.speed}"
    else "${d.option.title}  •  ${d.status}"
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if ((Prefs.hideThumbs and 4) == 0) RemoteThumb(d.thumb, Modifier.size(84.dp))      // Patch 48: Hide thumbnails
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, lineHeight = 20.sp)
            Text(statusLine, fontSize = 12.sp, maxLines = if (d.failed) 8 else 2, overflow = TextOverflow.Ellipsis,      // Patch 85: a failure is shown in full
                color = if (d.failed) MaterialTheme.colorScheme.error else muted)
            if (d.running) {
                if (d.progress > 0f) LinearProgressIndicator(progress = { d.progress },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
            } else {
                Row {
                    if (d.failed && d.needsLogin)
                        TextButton(onClick = { onSignIn(d.url) }) { Text("Sign in") }
                    // Patch 95: Retry opens the download card again (with the earlier choices) so that anything can be changed first
                    if ((d.failed || d.cancelled) && !d.isConvert) TextButton(onClick = { onRetry(d) }) { Text("Retry") }
                    TextButton(onClick = { Downloads.items.remove(d) }) { Text("Remove") }
                    if (d.failed && d.rawError.isNotBlank()) TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("error", d.url + "\n" + d.rawError))
                        Lang.toast(ctx, "Error copied", Toast.LENGTH_SHORT).show()
                    }) { Text("Copy error") }
                }
            }
        }
        if (d.running) IconButton(onClick = { Downloads.cancel(d) }) {
            Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = muted)
        }
    }
}

@Composable
private fun SheetItem(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null)
        Spacer(Modifier.width(20.dp))
        Text(text, fontSize = 16.sp)
    }
}

private fun openFile(ctx: Context, f: SavedFile) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(f.uri, if (f.audio) "audio/*" else "video/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Lang.toast(ctx, "No app can open this file", Toast.LENGTH_SHORT).show()
    }
}

private fun shareFile(ctx: Context, f: SavedFile) {
    val i = Intent(Intent.ACTION_SEND).setType(if (f.audio) "audio/*" else "video/*")
        .putExtra(Intent.EXTRA_STREAM, f.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, f.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** "Downloaded" screen: header (filter / delete / search), thumbnail rows, ⋮ bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(onSignIn: (String?) -> Unit, onRedownload: (String) -> Unit = {}, onRetry: (DlItem) -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // Patch 20: the MediaStore query runs off the main thread (it used to block the UI while scrolling / recomposing)
    var all by remember { mutableStateOf(emptyList<SavedFile>()) }
    var hasAccess by remember { mutableStateOf(Downloads.hasMediaAccess(ctx)) }        // Patch 57
    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
        hasAccess = Downloads.hasMediaAccess(ctx); Downloads.savedVersion++
    }
    var pendingForget by remember { mutableStateOf<List<SavedFile>>(emptyList()) }
    val deleteLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) pendingForget.forEach { Downloads.forget(ctx, it) }
        pendingForget = emptyList(); DownloadSelection.active = false; Downloads.savedVersion++
    }
    var gone by remember { mutableStateOf(emptyList<DlHistory.Entry>()) }          // Patch 56: history entries without a file
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Downloads.savedVersion) {
        val (files, lost) = withContext(Dispatchers.IO) {
            val hidden = DlHidden.names(ctx)      // Patch 72: removed from the list, file kept on the phone
            val f = Downloads.saved(ctx).filter { it.name !in hidden }.distinctBy { it.uri.toString() }
            try { DlHistory.sync(ctx, f) } catch (_: Exception) { }
            val m = try { DlHistory.missing(ctx, f) } catch (_: Exception) { emptyList() }
            AppLog.add("LIST", "files on phone: ${f.size}, history: ${DlHistory.load(ctx).size}, file not found: ${m.size}")
            f to m
        }
        all = files; gone = lost
        loaded = true
    }
    var query by remember { mutableStateOf<String?>(null) }          // null = search closed
    var filter by remember { mutableIntStateOf(0) }                   // 0 all, 1 video, 2 audio
    var filterMenu by remember { mutableStateOf(false) }
    val selecting = DownloadSelection.active
    val picked = remember { mutableStateListOf<Uri>() }
    val pickedGone = remember { mutableStateListOf<String>() }      // Patch 100: "File not found" records ticked in select mode (by file name)
    var confirmGone by remember { mutableStateOf<List<DlHistory.Entry>>(emptyList()) }
    var confirmGoneOnly by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<SavedFile?>(null) }
    var goneMenu by remember { mutableStateOf<DlHistory.Entry?>(null) }
    var renameFor by remember { mutableStateOf<SavedFile?>(null) }
    var confirmDelete by remember { mutableStateOf<List<SavedFile>?>(null) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }     // Patch 46: Command / Location text

    val q = query
    val shown = all.filter {
        (filter == 0 || (filter == 2) == it.audio) && (q.isNullOrBlank() || it.name.contains(q, ignoreCase = true))
    }
    val shownGone = gone.filter {
        (filter == 0 || (filter == 2) == it.audio) && (q.isNullOrBlank() || it.name.contains(q, ignoreCase = true))
    }
    val active = Downloads.items.filter { !it.status.startsWith("Completed") }

    // Patch 93: Back to top button - shown after the list has been scrolled down a good way
    val listState = rememberLazyListState()
    val showToTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 8 } }

    fun removeGone(list: List<DlHistory.Entry>) {
        if (list.isEmpty()) return
        val names = list.map { it.name }.toSet()
        scope.launch(Dispatchers.IO) { names.forEach { DlHistory.remove(ctx, it); DlMeta.remove(ctx, it) } }
        gone = gone.filter { it.name !in names }
    }

    DisposableEffect(Unit) { onDispose { DownloadSelection.active = false } }
    BackHandler(enabled = selecting || q != null) {
        if (selecting) { DownloadSelection.active = false; picked.clear(); pickedGone.clear() } else query = null
    }

    fun convert(f: SavedFile) {
        Lang.toast(ctx, "Converting to audio...", Toast.LENGTH_SHORT).show()
        scope.launch(Dispatchers.IO) {
            val err = Downloads.extractAudio(ctx, f)
            withContext(Dispatchers.Main) {
                Lang.toast(ctx, err ?: ("Saved to " + Prefs.audioPath(ctx)), Toast.LENGTH_LONG).show()
                if (err == null) Downloads.savedVersion++
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // ----- header -----
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (q != null) {
                TextField(value = q, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Search downloaded") }, modifier = Modifier.weight(1f),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent))
                IconButton(onClick = { query = null }) { Icon(Icons.Filled.Close, contentDescription = "Close search") }
            } else if (selecting) {
                IconButton(onClick = { DownloadSelection.active = false; picked.clear(); pickedGone.clear() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel")
                }
                val total = picked.size + pickedGone.size
                Text(if (total == 1) "1 item" else "$total items",
                    fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                TextButton(onClick = { picked.clear(); pickedGone.clear(); picked.addAll(shown.map { it.uri }); pickedGone.addAll(shownGone.map { it.name }) },
                    enabled = (shown.isNotEmpty() || shownGone.isNotEmpty()) && total < shown.size + shownGone.size) { Text("Select all") }
                TextButton(onClick = { picked.clear(); pickedGone.clear() }, enabled = total > 0) { Text("Deselect all") }
            } else {
                Text("Downloaded", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).padding(start = 12.dp))
                Box {
                    IconButton(onClick = { filterMenu = true }) { Icon(FilterList, contentDescription = "Filter") }
                    DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                        listOf("All", "Video", "Music").forEachIndexed { i, label ->
                            DropdownMenuItem(
                                text = { Text(label, fontWeight = if (filter == i) FontWeight.Bold else FontWeight.Normal) },
                                onClick = { filter = i; filterMenu = false })
                        }
                        // Patch 72: files removed from the list (but kept on the phone) can be shown again
                        val hiddenCount = remember(filterMenu, Downloads.savedVersion) { DlHidden.names(ctx).size }
                        if (hiddenCount > 0) {
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Show removed files again ($hiddenCount)") }, onClick = {
                                DlHidden.clear(ctx); filterMenu = false; Downloads.savedVersion++
                            })
                        }
                    }
                }
                IconButton(onClick = { picked.clear(); pickedGone.clear(); DownloadSelection.active = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove")
                }
                IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Search, contentDescription = "Search") }
            }
        }

        // ----- list -----
        // Patch 20: overscroll effect off - mouse wheel / scroll-bar drags (Android Studio device mirroring) no longer touch it
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    if (!hasAccess && loaded) item {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(14.dp)) {
                            Text("Files saved before Clear data or a reinstall may not show up. Allow access to videos and audio so the app can find them again.",
                                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            TextButton(onClick = { permLauncher.launch(Downloads.mediaPermissions()) }) { Text("Allow access") }
                        }
                    }
                    if (active.isNotEmpty()) {
                        item { Text(if (active.all { it.converting }) "Converting" else "Downloading", fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                        items(active, key = { it.id }) { ActiveRow(it, onSignIn, onRetry) }
                        item { HorizontalDivider(Modifier.padding(vertical = 4.dp)) }
                    }
                    items(shown, key = { it.uri.toString() }) { f ->
                        SavedRow(f, selecting, f.uri in picked,
                            onClick = {
                                if (selecting) { if (f.uri in picked) picked.remove(f.uri) else picked.add(f.uri) }
                                else openFile(ctx, f)
                            },
                            onMore = { menuFor = f })
                    }
                    if (shownGone.isNotEmpty()) {
                        item { Text("File not found", fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                        items(shownGone, key = { "gone:" + it.name }) { e ->
                            GoneRow(e, selecting, e.name in pickedGone,
                                onClick = {
                                    if (selecting) { if (e.name in pickedGone) pickedGone.remove(e.name) else pickedGone.add(e.name) }
                                    else goneMenu = e
                                },
                                onMore = { goneMenu = e })
                        }
                    }
                    if (loaded && shown.isEmpty() && shownGone.isEmpty() && active.isEmpty()) item {
                        Text("Nothing here yet. Downloaded videos and music will appear here.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
                // Patch 93: round "Back to top" button, bottom right of the list
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)) {
                    androidx.compose.animation.AnimatedVisibility(visible = showToTop,
                        enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut() + scaleOut(targetScale = 0.8f)) {
                        Box(Modifier.size(44.dp).shadow(4.dp, CircleShape).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { scope.launch { listState.animateScrollToItem(0) } },
                            contentAlignment = Alignment.Center) {
                            Icon(ArrowUp, contentDescription = "Back to top", modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (selecting) Button(onClick = {
                val sel = shown.filter { it.uri in picked }
                confirmGone = gone.filter { it.name in pickedGone }
                if (sel.isNotEmpty()) confirmDelete = sel else confirmGoneOnly = true
            },
            enabled = picked.isNotEmpty() || pickedGone.isNotEmpty(), shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) { Text("Remove") }
    }

    // ----- ⋮ bottom sheet -----
    menuFor?.let { f ->
        ModalBottomSheet(onDismissRequest = { menuFor = null }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if ((Prefs.hideThumbs and 2) == 0) Thumb(f, Modifier.size(64.dp))
                Text(f.name.substringBeforeLast('.'), Modifier.weight(1f).padding(horizontal = 12.dp),
                    maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
                IconButton(onClick = { menuFor = null; renameFor = f }) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename")
                }
            }
            // ---- Patch 46: details: date, type, size, command, location and the link ----
            val meta = remember(f) { DlMeta.get(ctx, f.name) }
            val where = remember(f) { Downloads.locationOf(ctx, f) }
            val kind = f.name.substringAfterLast('.', "").uppercase() + if (f.audio) " audio" else " video"
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(dateText(f.added)) },
                    leadingIcon = { Icon(Icons.Filled.DateRange, null, Modifier.size(18.dp)) })
                AssistChip(onClick = {}, label = { Text(kind.trim()) },
                    leadingIcon = { Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp)) })
                AssistChip(onClick = {}, label = { Text(android.text.format.Formatter.formatShortFileSize(ctx, f.size)) })
                AssistChip(onClick = {
                    infoDialog = "Command" to (meta?.cmd?.takeIf { it.isNotBlank() }
                        ?: "Not saved: this file was downloaded before the app started to remember commands.")
                }, label = { Text("Command") }, leadingIcon = { Icon(AppIcons.Code, null, Modifier.size(18.dp)) })
                AssistChip(onClick = { infoDialog = "Location" to where },
                    label = { Text("Location") }, leadingIcon = { Icon(Icons.Filled.LocationOn, null, Modifier.size(18.dp)) })
            }
            if (meta != null && meta.url.isNotBlank()) {
                Row(Modifier.fillMaxWidth().clickable {
                    copyText(ctx, "Link", meta.url); Lang.toast(ctx, "Link copied", Toast.LENGTH_SHORT).show()
                }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Link, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text(meta.url, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
            }
            HorizontalDivider()
            SheetItem(Icons.Filled.PlayArrow, "Open file") { menuFor = null; openFile(ctx, f) }
            if (!f.audio) SheetItem(MusicNote, "Convert to audio") { menuFor = null; convert(f) }
            if (!f.audio) SheetItem(Icons.Outlined.Refresh, "Convert to H.264 (AVC)") {
                menuFor = null
                Downloads.convertToH264(ctx, f)
                Lang.toast(ctx, "Converting... progress is shown in the Downloading list", Toast.LENGTH_LONG).show()
            }
            // Patch 95: only for files whose link is known
            if (meta != null && meta.url.isNotBlank()) SheetItem(AppIcons.DownloadOutlined, "Download again in another quality") { menuFor = null; onRedownload(meta.url) }
            SheetItem(Icons.Outlined.Share, "Share") { menuFor = null; shareFile(ctx, f) }
            SheetItem(Icons.Outlined.Delete, "Remove") { menuFor = null; confirmDelete = listOf(f) }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))      // Patch 112: keep clear of the Home / Back / Menu buttons
        }
    }

    // ----- Patch 56: ⋮ sheet of a "File not found" record -----
    goneMenu?.let { e ->
        val link = e.url.ifBlank { DlMeta.get(ctx, e.name)?.url ?: "" }
        ModalBottomSheet(onDismissRequest = { goneMenu = null }) {
            Text(e.name.substringBeforeLast('.'), Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 15.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text("File not found", color = MaterialTheme.colorScheme.error) })
                if (e.time > 0) AssistChip(onClick = {}, label = { Text(dateText(e.time) ) },
                    leadingIcon = { Icon(Icons.Filled.DateRange, null, Modifier.size(18.dp)) })
                if (e.size > 0) AssistChip(onClick = {},
                    label = { Text(android.text.format.Formatter.formatShortFileSize(ctx, e.size)) })
            }
            if (link.isNotBlank()) Row(Modifier.fillMaxWidth().clickable {
                copyText(ctx, "Link", link); Lang.toast(ctx, "Link copied", Toast.LENGTH_SHORT).show()
            }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Link, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Text(link, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            }
            HorizontalDivider()
            if (link.isNotBlank()) {
                SheetItem(Icons.Outlined.Refresh, "Download again") { goneMenu = null; onRedownload(link) }
                SheetItem(AppIcons.Copy, "Copy link") {
                    goneMenu = null; copyText(ctx, "Link", link); Lang.toast(ctx, "Link copied", Toast.LENGTH_SHORT).show()
                }
            }
            SheetItem(Icons.Outlined.Delete, "Remove from list") {
                goneMenu = null
                scope.launch(Dispatchers.IO) { DlHistory.remove(ctx, e.name); DlMeta.remove(ctx, e.name) }
                gone = gone.filter { it.name != e.name }
            }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))      // Patch 112: keep clear of the Home / Back / Menu buttons
        }
    }

    // ----- command / location text (Patch 46) -----
    infoDialog?.let { (title, body) ->
        AlertDialog(onDismissRequest = { infoDialog = null }, title = { Text(title) },
            text = {
                Text(body, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = { TextButton(onClick = { infoDialog = null }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = {
                    copyText(ctx, title, body); Lang.toast(ctx, "Copied", Toast.LENGTH_SHORT).show()
                }) { Text("Copy") }
            })
    }

    // ----- rename -----
    renameFor?.let { f ->
        var t by remember(f) { mutableStateOf(f.name.substringBeforeLast('.')) }
        AlertDialog(onDismissRequest = { renameFor = null },
            title = { Text("Rename") },
            text = { OutlinedTextField(value = t, onValueChange = { t = it }, label = { Text("Title") }) },
            confirmButton = {
                TextButton(onClick = {
                    val ok = Downloads.rename(ctx, f, t)
                    renameFor = null
                    Lang.toast(ctx, if (ok) "Renamed" else "Could not rename", Toast.LENGTH_SHORT).show()
                    if (ok) Downloads.savedVersion++
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameFor = null }) { Text("Cancel") } })
    }

    // ----- remove confirmation (Patch 72: "Remove", with a check box for deleting the file too) -----
    confirmDelete?.let { list ->
        var alsoDelete by remember(list) { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { confirmDelete = null },
            title = { Text(if (list.size + confirmGone.size == 1) "Remove from list?" else "Remove ${list.size + confirmGone.size} items?") },
            text = {
                Column {
                    Text(if (list.size + confirmGone.size == 1) "It will be taken out of the Downloaded list." else "They will be taken out of the Downloaded list.")
                    Row(Modifier.fillMaxWidth().clickable { alsoDelete = !alsoDelete }.padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoDelete, onCheckedChange = { alsoDelete = it })
                        Text(if (list.size == 1) "Also delete the file from the phone" else "Also delete the files from the phone")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    removeGone(confirmGone); confirmGone = emptyList()      // Patch 100: ticked "File not found" records (nothing on the phone to delete)
                    if (!alsoDelete) {
                        // only the list: the file stays on the phone, the list stops showing it
                        DlHidden.hide(ctx, list.map { it.name })
                        list.forEach { DlHistory.remove(ctx, it.name) }
                        confirmDelete = null; DownloadSelection.active = false; picked.clear(); pickedGone.clear()
                        Lang.toast(ctx, "Removed from the list", Toast.LENGTH_SHORT).show()
                        Downloads.savedVersion++
                    } else {
                        val failedList = list.filter { !Downloads.delete(ctx, it) }
                        confirmDelete = null; DownloadSelection.active = false; picked.clear(); pickedGone.clear()
                        if (failedList.isNotEmpty()) {
                            // files the app does not own (saved before Clear data): Android asks the user to confirm the delete
                            var asked = false
                            if (android.os.Build.VERSION.SDK_INT >= 30) try {
                                val pi = android.provider.MediaStore.createDeleteRequest(ctx.contentResolver, failedList.map { it.uri })
                                pendingForget = failedList
                                deleteLauncher.launch(androidx.activity.result.IntentSenderRequest.Builder(pi.intentSender).build())
                                asked = true
                            } catch (_: Exception) { }
                            if (!asked) Lang.toast(ctx, "Could not delete ${failedList.size} file(s)", Toast.LENGTH_LONG).show()
                        }
                        Downloads.savedVersion++
                    }
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null; confirmGone = emptyList() }) { Text("Cancel") } })
    }

    // Patch 100: only "File not found" records are ticked - they are just taken out of the list
    if (confirmGoneOnly) AlertDialog(onDismissRequest = { confirmGoneOnly = false; confirmGone = emptyList() },
        title = { Text(if (confirmGone.size == 1) "Remove from list?" else "Remove ${confirmGone.size} items?") },
        text = { Text(if (confirmGone.size == 1) "It will be taken out of the Downloaded list." else "They will be taken out of the Downloaded list.") },
        confirmButton = {
            TextButton(onClick = {
                removeGone(confirmGone); confirmGone = emptyList(); confirmGoneOnly = false
                DownloadSelection.active = false; picked.clear(); pickedGone.clear()
                Lang.toast(ctx, "Removed from the list", Toast.LENGTH_SHORT).show()
            }) { Text("Remove") }
        },
        dismissButton = { TextButton(onClick = { confirmGoneOnly = false; confirmGone = emptyList() }) { Text("Cancel") } })
}

private fun dateText(seconds: Long): String =
    java.text.SimpleDateFormat("MMM d, yyyy, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(seconds * 1000))

private fun copyText(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}
