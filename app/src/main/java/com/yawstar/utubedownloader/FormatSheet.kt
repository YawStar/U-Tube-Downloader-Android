package com.yawstar.utubedownloader

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** SnapTube-style sheet: thumbnail + title, Music / Video choices with radio buttons, "More formats", Download. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormatSheet(
    url: String,
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    onPlaylist: ((String) -> Unit)? = null,
    onStart: (FormatOption, String?, String?, DlAdjust?) -> Unit
) {
    val ctx = LocalContext.current
    var tries by remember(url) { mutableIntStateOf(0) }
    var info by remember(url) { mutableStateOf<InfoResult?>(null) }
    var err by remember(url) { mutableStateOf<String?>(null) }
    var showAll by remember(url) { mutableStateOf(false) }
    var selected by remember(url) { mutableStateOf<FormatOption?>(null) }
    var customName by remember(url) { mutableStateOf<String?>(null) }   // Patch 52: file name typed with the pencil
    var renameDlg by remember { mutableStateOf(false) }
    var adjust by remember(url) { mutableStateOf(DlAdjust()) }           // Patch 61: changes made with the chips below
    var adjDlg by remember { mutableIntStateOf(0) }                      // 1 Thumbnail, 2 Chapters, 3 Subtitles, 4 SponsorBlock

    LaunchedEffect(url, tries) {
        info = null; err = null
        try {
            val r = Downloads.fetchInfo(ctx, url)
            info = r
            // Settings > Downloads > Preferred download type / Remember download type: which choice starts selected
            val type = if (Prefs.rememberType(ctx)) Prefs.lastType(ctx) else Prefs.prefType(ctx)
            selected = (if (type == "audio") r.mainAudios.firstOrNull { it.bitrate == 160 } ?: r.mainAudios.firstOrNull() else null)
                ?: r.quick ?: r.options.firstOrNull()
            // Settings > Downloads > Show download card (off): start right away with the selected choice
            if (Prefs.quickDownload(ctx)) selected?.let { Prefs.setLastType(ctx, if (it.audio) "audio" else "video"); onStart(it, r.client, null, null) }
        } catch (e: Exception) { err = Downloads.explain(e, url, ctx) }
    }
    val thumb by produceState<ImageBitmap?>(null, info?.thumbnail) {
        val t = info?.thumbnail
        value = if (t == null) null else withContext(Dispatchers.IO) {
            try { java.net.URL(t).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
            catch (e: Exception) { null }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val i = info
        val e = err
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            if (showAll && i != null) {
                Row(Modifier.offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showAll = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("More formats", fontSize = 20.sp, fontWeight = FontWeight.Medium)
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    SectionTitle("Music")
                    i.audios.forEach { o -> OptionRow(o, selected === o, true) { selected = o } }
                    SectionTitle("Video")
                    i.videos.forEach { o -> OptionRow(o, selected === o, true) { selected = o } }
                }
            } else {
                Text("Post you copied", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if ((Prefs.hideThumbs and 1) == 0) {      // Patch 48: Hide thumbnails > Home
                        Box(Modifier.size(width = 120.dp, height = 80.dp).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            val t = thumb
                            if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else if (i == null && e == null) CircularProgressIndicator(Modifier.size(28.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(customName ?: i?.title ?: if (e == null) "Checking available formats..." else "Could not read this link",
                            fontSize = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        val host = Uri.parse(url).host?.removePrefix("www.") ?: ""
                        val dur = if (i != null && i.duration > 0) " • %d:%02d".format(i.duration / 60, i.duration % 60) else ""
                        Text(host + dur, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (i != null && e == null)
                        IconButton(onClick = { renameDlg = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Rename", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                }
                when {
                    e != null -> {
                        Spacer(Modifier.height(12.dp))
                        Text(e, color = MaterialTheme.colorScheme.error)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { tries++ }) { Text("Try again") }
                            TextButton(onClick = onSignIn) { Text("Sign in") }
                        }
                    }
                    i != null -> {
                        // Patch 66: a video link that carries a playlist (watch?v=...&list=...)
                        if (onPlaylist != null && PlaylistLinks.hasList(url))
                            Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer).clickable { onPlaylist(url) }.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(AppIcons.Layers, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text("This video is in a playlist. Download the playlist", Modifier.padding(start = 12.dp).weight(1f),
                                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        SectionTitle("Music")
                        i.mainAudios.forEach { o -> OptionRow(o, selected === o, false) { selected = o } }
                        SectionTitle("Video")
                        listOfNotNull(i.quick, i.high).distinct().forEach { o -> OptionRow(o, selected === o, false) { selected = o } }
                        HorizontalDivider(Modifier.padding(top = 8.dp))
                        Row(Modifier.fillMaxWidth().clickable { showAll = true }.padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("More formats", fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text("All  ›", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        // Patch 61: switch Thumbnail / Chapters / Subtitles / SponsorBlock for this download only
                        val isAudio = selected?.audio == true
                        val eThumb = adjust.embedThumb ?: if (isAudio) Prefs.embedThumbAudio(ctx) else Prefs.embedThumbVideo(ctx)
                        val eSave = adjust.saveThumb ?: Prefs.saveThumbnail(ctx)
                        val eChap = adjust.chapters ?: Prefs.addChapters(ctx)
                        val eEmbS = adjust.embedSubs ?: Prefs.embedSubs(ctx)
                        val eSavS = adjust.saveSubs ?: Prefs.writeSubs(ctx)
                        val eAutoS = adjust.autoSubs ?: Prefs.writeAutoSubs(ctx)
                        val eSb = adjust.sponsor ?: Prefs.useSponsorBlock(ctx)
                        val eSplit = adjust.split ?: false
                        val eMeta = adjust.metadata ?: Prefs.embedMetadata(ctx)
                        val eAvc = adjust.avc ?: Prefs.convertH264(ctx)
                        val eMask = adjust.sbMask ?: Prefs.sbMask(ctx)
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Adjust this download", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f))
                            if (adjust != DlAdjust()) TextButton(onClick = { adjust = DlAdjust() }) { Text("Reset") }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = eThumb || (!isAudio && eSave), onClick = { adjDlg = 1 }, label = { Text("Thumbnail") })
                            if (!isAudio) FilterChip(selected = eChap || eSplit, onClick = { adjDlg = 2 }, label = { Text("Chapters") })
                            if (!isAudio) FilterChip(selected = eEmbS || eSavS || eAutoS, onClick = { adjDlg = 3 }, label = { Text("Subtitles") })
                            FilterChip(selected = eSb && eMask != 0, onClick = { adjDlg = 4 }, label = { Text("SponsorBlock") })
                            FilterChip(selected = eMeta, onClick = { adjust = adjust.copy(metadata = !eMeta) }, label = { Text("Embed metadata") })
                            if (!isAudio) FilterChip(selected = eAvc, onClick = { adjust = adjust.copy(avc = !eAvc) }, label = { Text("Convert to AVC") })
                            if (i.duration > 0) FilterChip(selected = adjust.cutStart != null, onClick = { adjDlg = 5 }, label = { Text("Cut") })
                        }
                        if (adjDlg == 5) CutDialog(i.duration, adjust.cutStart, adjust.cutEnd,
                            onApply = { s, e -> adjust = adjust.copy(cutStart = s, cutEnd = e); adjDlg = 0 }, onDismiss = { adjDlg = 0 })
                        if (adjDlg in 1..4) {
                            AlertDialog(onDismissRequest = { adjDlg = 0 },
                                title = { Text(when (adjDlg) { 1 -> "Thumbnail"; 2 -> "Chapters"; 3 -> "Subtitles"; else -> "SponsorBlock" }) },
                                text = {
                                    Column {
                                        when (adjDlg) {
                                            1 -> {
                                                AdjustSwitch("Thumbnail covers", "Put the thumbnail inside the file as its cover", eThumb) { adjust = adjust.copy(embedThumb = it) }
                                                if (!isAudio) AdjustSwitch("Save thumbnail", "Also save the picture to Download/YS-UTD/Image", eSave) { adjust = adjust.copy(saveThumb = it) }
                                            }
                                            2 -> {
                                                AdjustSwitch("Chapters in videos", "Add the video's chapters to the file", eChap) { adjust = adjust.copy(chapters = it) }
                                                AdjustSwitch("Split by chapters", "Also save every chapter as its own file (the full video is kept)", eSplit) { adjust = adjust.copy(split = it) }
                                            }
                                            3 -> {
                                                AdjustSwitch("Embed subtitles", null, eEmbS) { adjust = adjust.copy(embedSubs = it) }
                                                AdjustSwitch("Save subtitles", null, eSavS) { adjust = adjust.copy(saveSubs = it) }
                                                AdjustSwitch("Save automatic subtitles", null, eAutoS) { adjust = adjust.copy(autoSubs = it) }
                                                Text("Languages and format: Settings > Processing", fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                                            }
                                            else -> {
                                                AdjustSwitch("Use SponsorBlock", "YouTube only. The ticked parts are cut out", eSb) { adjust = adjust.copy(sponsor = it) }
                                                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                                                    sbChoices.forEach { (bit, name) ->
                                                        Row(Modifier.fillMaxWidth().clickable {
                                                            adjust = adjust.copy(sbMask = if (eMask and bit != 0) eMask and bit.inv() else eMask or bit)
                                                        }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                                            Checkbox(checked = eMask and bit != 0, onCheckedChange = {
                                                                adjust = adjust.copy(sbMask = if (it) eMask or bit else eMask and bit.inv())
                                                            })
                                                            Text(name, fontSize = 15.sp)
                                                        }
                                                    }
                                                }
                                                if (eSb && eMask == 0) Text("Tick at least one part to cut", fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
                                            }
                                        }
                                    }
                                },
                                confirmButton = { TextButton(onClick = { adjDlg = 0 }) { Text("Dismiss") } })
                        }
                    }
                }
            }
            if (renameDlg && i != null) {
                var t by remember { mutableStateOf(customName ?: i.title) }
                AlertDialog(onDismissRequest = { renameDlg = false }, title = { Text("Rename") },
                    text = {
                        Column {
                            Text("File name (the extension is added automatically)", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(value = t, onValueChange = { t = it }, modifier = Modifier.padding(top = 12.dp).fillMaxWidth())
                        }
                    },
                    confirmButton = {
                        Row {
                            TextButton(onClick = { customName = null; renameDlg = false }) { Text("Reset") }
                            TextButton(onClick = { renameDlg = false }) { Text("Cancel") }
                            TextButton(onClick = {
                                val clean = t.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(150)
                                customName = if (clean.isEmpty() || clean == i.title) null else clean
                                renameDlg = false
                            }) { Text("OK") }
                        }
                    })
            }
            if (i != null && e == null) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = { selected?.let { Prefs.setLastType(ctx, if (it.audio) "audio" else "video"); onStart(it, i.client, customName, adjust.takeIf { a -> a != DlAdjust() }) } }, enabled = selected != null,
                    modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp)) {
                    Text("Download", fontSize = 17.sp)
                }
            }
        }
    }
}

private val sbChoices = listOf(1 to "Non-music and off-topic portions", 2 to "Sponsors", 4 to "Intro", 8 to "Outro", 16 to "Self promos",
    32 to "Previews", 64 to "Fillers", 128 to "Subscription reminders", 256 to "Hook/greetings")

/** Patch 63: "Cut" - download only a part of the video / audio (yt-dlp --download-sections). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CutDialog(durationSec: Int, start: Double?, end: Double?, onApply: (Double?, Double?) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val total = durationSec.coerceAtLeast(1).toFloat()
    var range by remember { mutableStateOf((start?.toFloat() ?: 0f)..(end?.toFloat() ?: total)) }
    var sText by remember { mutableStateOf(fmtCut(range.start.toDouble())) }
    var eText by remember { mutableStateOf(fmtCut(range.endInclusive.toDouble())) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Cut") },
        text = {
            Column {
                Text("Download only this part. Length: " + fmtCut(total.toDouble()), fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                RangeSlider(value = range, valueRange = 0f..total, onValueChange = {
                    range = it; sText = fmtCut(it.start.toDouble()); eText = fmtCut(it.endInclusive.toDouble())
                })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sText, singleLine = true, label = { Text("Start") }, modifier = Modifier.weight(1f),
                        onValueChange = { t ->
                            sText = t
                            parseCut(t)?.let { v -> if (v <= range.endInclusive) range = v.toFloat().coerceIn(0f, total)..range.endInclusive }
                        })
                    OutlinedTextField(value = eText, singleLine = true, label = { Text("End") }, modifier = Modifier.weight(1f),
                        onValueChange = { t ->
                            eText = t
                            parseCut(t)?.let { v -> if (v >= range.start) range = range.start..v.toFloat().coerceIn(0f, total) }
                        })
                }
                Text("Type seconds (83.5) or minutes:seconds (1:23.5)", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val s = parseCut(sText); val e = parseCut(eText)
                when {
                    s == null || e == null || s < 0 || e <= s -> android.widget.Toast.makeText(ctx, "End must be after Start", android.widget.Toast.LENGTH_SHORT).show()
                    s <= 0.0 && e >= total - 0.5 -> onApply(null, null)           // the whole video: no cut
                    else -> onApply(s, minOf(e, total.toDouble()))
                }
            }) { Text("Cut") }
        },
        dismissButton = {
            Row {
                if (start != null) TextButton(onClick = { onApply(null, null) }) { Text("Remove cut") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        })
}

private fun parseCut(t: String): Double? {
    val parts = t.trim().split(":")
    if (parts.isEmpty() || parts.size > 3) return null
    var sum = 0.0
    for (p in parts) sum = sum * 60 + (p.trim().toDoubleOrNull() ?: return null)
    return if (sum >= 0) sum else null
}

private fun fmtCut(sec: Double): String {
    val ms = (sec * 1000).toLong().coerceAtLeast(0)
    val h = ms / 3_600_000; val m = (ms / 60_000) % 60; val s = (ms / 1000) % 60; val r = ms % 1000
    return if (h > 0) "%d:%02d:%02d.%03d".format(h, m, s, r) else "%d:%02d.%03d".format(m, s, r)
}

@Composable
private fun AdjustSwitch(label: String, hint: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp)
            if (hint != null) Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SectionTitle(t: String) {
    Text(t, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

@Composable
private fun OptionRow(o: FormatOption, selected: Boolean, showDesc: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(if (o.audio) "🎵" else "▶️", fontSize = 20.sp, modifier = Modifier.width(40.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.title, fontSize = 16.sp, modifier = Modifier.weight(1f, fill = false))
                if (o.badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(o.badge, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 7.dp, vertical = 2.dp))
                }
            }
            if (showDesc) Text(o.desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val s = fmtSize(o.size)
        if (s.isNotEmpty()) Text((if (o.title.contains("MP3")) "≈ " else "") + s, fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        RadioButton(selected = selected, onClick = onClick)
    }
}
