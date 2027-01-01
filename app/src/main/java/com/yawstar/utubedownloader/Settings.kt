package com.yawstar.utubedownloader

import androidx.compose.foundation.clickable
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import kotlin.math.roundToInt
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Patch 25: Settings: a search box, a list of categories, and one page per category.
// ---------------------------------------------------------------------------------------------

private class Cat(val key: String, val icon: ImageVector, val title: String, val summary: String)

private val cats = listOf(
    Cat("general", Icons.Outlined.Settings, "General", "Language, Theme, Label visibility, Home screen, Search engine"),
    Cat("folders", AppIcons.Folder, "Folders", "Video folder, Audio folder, Image folder, Cache folder, Filename template, Subdirectories"),
    Cat("downloads", AppIcons.DownloadOutlined, "Downloads", "Download card, Duplicates, Network, Concurrent downloads, Limit rate, Schedule"),
    Cat("processing", AppIcons.Processing, "Processing", "SponsorBlock, Embed metadata, Convert to AVC, Subtitles, Thumbnails, Chapters in videos"),
    Cat("updating", AppIcons.Upgrade, "Updating", "Update yt-dlp, Check for updates, Channel"),
    Cat("account", Icons.Outlined.AccountCircle, "Account", "YouTube sign-in, cookies.txt"),
    Cat("advanced", Icons.Outlined.Build, "Advanced", "Extra arguments, Log, Battery, Reset"),
    Cat("about", Icons.Outlined.Info, "About", "Version, Source code, Donate, Telegram, License, Guide"),
)

private class SItem(val title: String, val page: String, val keywords: String = "")

private val searchItems = listOf(
    SItem("Language", "general", "language english myanmar burmese translate"),
    SItem("Theme", "general", "dark light mode appearance"),
    SItem("Label visibility", "general", "bottom bar labels navigation"),
    SItem("Preferred home screen", "general", "start tab first screen"),
    SItem("Preferred search engine", "general", "google youtube duckduckgo bing"),
    SItem("Check clipboard", "general", "copied link monitor paste"),
    SItem("Video folder", "folders", "output location where save movies download"),
    SItem("Audio folder", "folders", "output location music download"),
    SItem("Image folder", "folders", "thumbnail picture photo output location"),
    SItem("Incognito", "downloads", "private history hidden not listed"),
    SItem("Download notifications", "downloads", "notification finished failed done complete alert"),
    SItem("Show download card", "downloads", "quick download skip format sheet fast"),
    SItem("Prevent duplicate downloads", "downloads", "already downloaded same link archive"),
    SItem("Download delay", "downloads", "wait seconds between downloads"),
    SItem("Download over metered networks", "downloads", "mobile data unmetered wifi"),
    SItem("Force IPv4", "downloads", "network connections"),
    SItem("Use cookies", "downloads", "login signed in account"),
    SItem("Proxy URL", "downloads", "socks5 socks http https vpn"),
    SItem("Preferred download type", "downloads", "audio video auto format sheet"),
    SItem("Remember download type", "downloads", "last audio video"),
    SItem("Concurrent fragments", "downloads", "dash hls threads faster"),
    SItem("Buffer size", "downloads", "chunk"),
    SItem("Socket timeout", "downloads", "give up seconds"),
    SItem("Retries", "downloads", "fragment retries failed"),
    SItem("Download on schedule", "downloads", "time start end night"),
    SItem("Concurrent downloads", "downloads", "parallel same time queue"),
    SItem("Limit download rate", "downloads", "speed bandwidth"),
    SItem("Wi-Fi only", "downloads", "mobile data cellular"),
    SItem("Convert to AVC after downloaded", "processing", "h264 h.264 avc encode recode transcode convert av1 vp9 hevc codec gallery play"),
    SItem("Cache folder", "folders", "temporary unfinished location external internal"),
    SItem("Check for available storage", "folders", "free space disk full"),
    SItem("Don't download as fragments", "folders", "part files no-part direct"),
    SItem("Keep fragments", "folders", "part files temporary"),
    SItem("Filename template (Video)", "folders", "name title uploader id output template"),
    SItem("Filename template (Audio)", "folders", "name title uploader id output template music"),
    SItem("Save to subdirectory", "folders", "website media type youtube facebook video audio folder"),
    SItem("Trim filenames", "folders", "long name length"),
    SItem("Restrict filenames", "folders", "ascii spaces special characters"),
    SItem("Temporary files", "temp", "clear delete cache unfinished storage space"),
    SItem("Use SponsorBlock", "processing", "sponsor skip segments youtube"),
    SItem("SponsorBlock", "processing", "categories intro outro sponsors self promos previews fillers remove cut"),
    SItem("SponsorBlock API URL", "processing", "server"),
    SItem("Enable mtime", "processing", "last modified date time file"),
    SItem("Save description", "processing", "write description file text"),
    SItem("Add extra commands", "processing", "extra yt-dlp arguments advanced"),
    SItem("Force keyframes at cuts", "processing", "accurate cut sponsorblock"),
    SItem("Embed metadata", "processing", "tags title artist"),
    SItem("Bitrate", "processing", "audio quality kbps mp3"),
    SItem("Thumbnail covers", "processing", "cover art embed audio video"),
    SItem("Crop thumbnail", "processing", "square cover audio"),
    SItem("Embed subtitles", "processing", "subs captions video"),
    SItem("Save subtitles", "processing", "write subs captions file"),
    SItem("Save automatic subtitles", "processing", "auto generated captions"),
    SItem("Delete subtitle files after embedding", "processing", "keep subs"),
    SItem("Subtitle languages", "processing", "sub langs en"),
    SItem("Subtitle format", "processing", "srt vtt ass lrc convert"),
    SItem("Save thumbnail", "processing", "write thumbnail image file"),
    SItem("Thumbnail format", "processing", "jpg png webp convert"),
    SItem("Chapters in videos", "processing", "embed chapters"),
    SItem("Update yt-dlp", "updating", "engine nightly stable master check now version"),
    SItem("Check for updates", "updating"),
    SItem("Update channel", "updating", "stable nightly master"),
    SItem("Custom fork", "updating"),
    SItem("YouTube sign-in", "account", "cookies login"),
    SItem("Import cookies.txt", "account"),
    SItem("Extra yt-dlp arguments", "advanced", "proxy options command"),
    SItem("Log", "advanced", "commands debug"),
    SItem("Ignore battery optimization", "advanced", "background xiaomi"),
    SItem("Reset all settings", "advanced", "default"),
    SItem("Guide", "about", "help how to"),
    SItem("Version", "about", "build release"),
    SItem("Source code", "about", "github"),
    SItem("Donate", "about", "support heart"),
    SItem("Telegram", "about", "contact channel"),
    SItem("Check for updates", "about", "new version release github apk"),
    SItem("Accents", "general", "colour accent material you monochrome"),
    SItem("High contrast", "general", "pure black white amoled"),
    SItem("Hide thumbnails", "general", "images pictures"),
    SItem("Modify download card", "general", "downloaded list duration size date"),
    SItem("Use item URL instead of playlist URL", "downloads", "youtube list playlist mix"),
    SItem("License", "about", "gpl"),
)

private val themeOpts = listOf("system" to "System default", "light" to "Light", "dark" to "Dark")
private val labelOpts = listOf("always" to "Always", "selected" to "Selected", "never" to "Never")
private val homeOpts = listOf(0 to "Home", 1 to "Downloads", 2 to "Settings")
private val accentOpts = listOf("material_you" to "Material You", "blue" to "Blue", "red" to "Red", "green" to "Green",
    "purple" to "Purple", "yellow" to "Yellow", "orange" to "Orange", "mono" to "Monochrome")
private val thumbOpts = listOf(1 to "Home (link preview)", 2 to "Downloads", 4 to "Download queue")
private val cardOpts = listOf(1 to "Duration", 2 to "File size", 4 to "Date", 8 to "File type")
/** Patch 110: the parts of the download sheet (the card that opens after Fetch) that can be hidden. Bit values are used by FormatSheet (sheetShows). */
private val sheetOpts = listOf(1 to "Save to (folder and free space)", 2 to "More formats", 4 to "Thumbnail", 8 to "Chapters",
    16 to "Subtitles", 32 to "SponsorBlock", 64 to "Embed metadata", 128 to "Convert to AVC", 256 to "Incognito", 512 to "Cut")

/** Patch 48: a dialog with check boxes; the answer is a bit mask. */
@Composable
private fun CheckDialog(title: String, options: List<Pair<Int, String>>, mask: Int, onOk: (Int) -> Unit, onDismiss: () -> Unit) {
    var m by remember { mutableIntStateOf(mask) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column {
                options.forEach { (bit, label) ->
                    Row(Modifier.fillMaxWidth().clickable { m = m xor bit }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = (m and bit) != 0, onCheckedChange = { m = m xor bit })
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onOk(m); onDismiss() }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
private val backupOpts = listOf(Backup.SETTINGS to "Settings", Backup.SEARCH to "Search history",
    Backup.HISTORY to "Download history (links and commands)",
    Backup.LIST to "Downloaded list (name, link, size, date)", Backup.COOKIES to "Cookies (your logins - keep the file private)")
private val engineOpts = listOf("youtube" to "YouTube", "google" to "Google", "duckduckgo" to "DuckDuckGo", "bing" to "Bing")
private val concurrentOpts = (1..5).map { it to "$it" }
private val rateOpts = listOf("" to "Unlimited", "500K" to "500 KB/s", "1M" to "1 MB/s", "2M" to "2 MB/s",
    "5M" to "5 MB/s", "10M" to "10 MB/s")

private fun <T> labelOf(opts: List<Pair<T, String>>, v: T): String = opts.firstOrNull { it.first == v }?.second ?: ""

@Composable
fun SettingsScreen(onSignIn: (String?) -> Unit) {
    var page by remember { mutableStateOf<String?>(null) }
    var guide by remember { mutableStateOf(false) }
    if (guide) GuideDialog { guide = false }
    BackHandler(enabled = page != null) { page = if (page == "log") "advanced" else if (page == "temp") "folders" else null }
    when (page) {
        null -> SettingsHome { page = it }
        "general" -> GeneralPage { page = null }
        "folders" -> FoldersPage(onBack = { page = null }, onTemp = { page = "temp" })
        "temp" -> TempFilesPage { page = "folders" }
        "downloads" -> DownloadsPage { page = null }
        "processing" -> ProcessingPage { page = null }
        "updating" -> UpdatingPage { page = null }
        "account" -> AccountPage(onSignIn) { page = null }
        "advanced" -> AdvancedPage(onLog = { page = "log" }) { page = null }
        "about" -> AboutPage(onGuide = { guide = true }) { page = null }
        "log" -> LogScreen(onBack = { page = "advanced" })
    }
}

@Composable
private fun SettingsHome(onOpen: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupDlg by remember { mutableStateOf(false) }
    var autoBackup by remember { mutableStateOf(Backup.autoOn(ctx)) }
    val restore = rememberRestoreLauncher()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Settings", fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp))
        TextField(value = q, onValueChange = { q = it }, placeholder = { Text("Search") }, singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent),
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp)) {
            val query = q.trim()
            if (query.isEmpty()) {
                cats.filter { it.key != "about" }.forEach { c -> PrefRow(c.title, c.summary, c.icon, onClick = { onOpen(c.key) }) }
                PrefHeader("Backup and restore")
                PrefRow("Backup", "Save your settings, search history and download history to a file", AppIcons.DownloadOutlined,
                    onClick = { backupDlg = true })
                PrefRow("Restore", "Load a backup file", AppIcons.History, onClick = restore)
                PrefSwitch("Automatic backup", "Automatically make a backup of everything when a new version of the application is found",
                    autoBackup, AppIcons.Timer) { autoBackup = it; Backup.setAuto(ctx, it) }
                PrefRow("Backup path", Backup.SHOWN_PATH, AppIcons.Folder,
                    onClick = { Lang.toast(ctx, "Backups are saved in ${Backup.REL_PATH}", Toast.LENGTH_LONG).show() })
                cats.first { it.key == "about" }.let { c -> PrefRow(c.title, c.summary, c.icon, onClick = { onOpen(c.key) }) }
            } else {
                val hits = searchItems.filter { (it.title + " " + it.keywords).contains(query, ignoreCase = true) }
                if (hits.isEmpty()) {
                    Text("No settings found", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp))
                } else hits.forEach { h ->
                    PrefRow(h.title, "in " + cats.first { it.key == h.page }.title, onClick = { onOpen(h.page) })
                }
            }
        }
    }
    if (backupDlg) CheckDialog("Select backup categories", backupOpts, Backup.DEFAULT_MASK, { mask ->
        if (mask == 0) Lang.toast(ctx, "Nothing selected", Toast.LENGTH_SHORT).show()
        else scope.launch {
            val r = withContext(Dispatchers.IO) { Backup.save(ctx.applicationContext, mask) }
            Lang.toast(ctx, r.message, Toast.LENGTH_LONG).show()
        }
    }) { backupDlg = false }
}

// ---- General ----

@Composable
private fun GeneralPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var dlg by remember { mutableStateOf<String?>(null) }
    var clip by remember { mutableStateOf(ClipMonitor.enabled(ctx)) }
    var home by remember { mutableIntStateOf(Prefs.homeScreen(ctx)) }
    var engine by remember { mutableStateOf(Prefs.searchEngine(ctx)) }
    SubPage("General", onBack) {
        PrefHeader("Appearance")
        PrefRow("Language", Lang.languages.first { it.first == Lang.code }.second, AppIcons.Language, onClick = { dlg = "lang" })
        PrefRow("Theme", labelOf(themeOpts, Prefs.theme), AppIcons.Paint, onClick = { dlg = "theme" })
        PrefRow("Accents", labelOf(accentOpts, Prefs.accent), AppIcons.Palette, onClick = { dlg = "accent" })
        PrefSwitch("High contrast", "Pure black / white theme", Prefs.highContrast, icon = AppIcons.Contrast) { Prefs.setHighContrast(ctx, it) }
        PrefRow("Label visibility", labelOf(labelOpts, Prefs.labelMode), AppIcons.Eye, onClick = { dlg = "label" })
        PrefRow("Hide thumbnails", thumbSummary(Prefs.hideThumbs), AppIcons.HideImage, onClick = { dlg = "thumbs" })
        PrefRow("Modify download card", cardSummary(Prefs.cardInfo), AppIcons.CreditCard, onClick = { dlg = "card" })
        PrefHeader("Start")
        PrefRow("Preferred home screen", labelOf(homeOpts, home), AppIcons.HomeIcon, onClick = { dlg = "home" })
        PrefRow("Preferred search engine", labelOf(engineOpts, engine), AppIcons.SearchIcon, onClick = { dlg = "engine" })
        PrefHeader("Miscellaneous")
        PrefSwitch("Check clipboard in the home screen", "Automatically detect video links you copied", clip, icon = AppIcons.Paste) {
            clip = it; ClipMonitor.setEnabled(ctx, it)
        }
    }
    when (dlg) {
        "lang" -> RadioDialog("Language", Lang.languages, Lang.code, { Lang.set(ctx, it) }) { dlg = null }
        "theme" -> RadioDialog("Theme", themeOpts, Prefs.theme, { Prefs.setTheme(ctx, it) }) { dlg = null }
        "accent" -> RadioDialog("Accents", accentOpts, Prefs.accent, { Prefs.setAccent(ctx, it) }) { dlg = null }
        "thumbs" -> CheckDialog("Hide thumbnails", thumbOpts, Prefs.hideThumbs, { Prefs.setHideThumbs(ctx, it) }) { dlg = null }
        "card" -> CardDialog { dlg = null }
        "label" -> RadioDialog("Label visibility", labelOpts, Prefs.labelMode, { Prefs.setLabelMode(ctx, it) }) { dlg = null }
        "home" -> RadioDialog("Preferred home screen", homeOpts, home, { home = it; Prefs.setHomeScreen(ctx, it) }) { dlg = null }
        "engine" -> RadioDialog("Preferred search engine", engineOpts, engine, { engine = it; Prefs.setSearchEngine(ctx, it) }) { dlg = null }
    }
}

private fun thumbSummary(mask: Int): String =
    thumbOpts.filter { (mask and it.first) != 0 }.joinToString(", ") { it.second }.ifEmpty { "Shown everywhere" }

private fun cardSummary(mask: Int): String =
    cardOpts.filter { (mask and it.first) != 0 }.joinToString(", ") { it.second }.ifEmpty { "Title only" } +
        (Prefs.cardHide.let { h -> val n = sheetOpts.count { (h and it.first) != 0 }; if (n > 0) "  |  $n hidden in the download sheet" else "" })

/** Patch 110: Modify download card: what the Downloaded list card shows, and which parts of the download sheet (after Fetch) are shown. */
@Composable
private fun CardDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var info by remember { mutableIntStateOf(Prefs.cardInfo) }
    var hide by remember { mutableIntStateOf(Prefs.cardHide) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Modify download card") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Downloaded list", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                cardOpts.forEach { (bit, label) ->
                    Row(Modifier.fillMaxWidth().clickable { info = info xor bit }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = (info and bit) != 0, onCheckedChange = { info = info xor bit }); Text(label)
                    }
                }
                Text("Download sheet (after Fetch)", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 12.dp))
                sheetOpts.forEach { (bit, label) ->
                    Row(Modifier.fillMaxWidth().clickable { hide = hide xor bit }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = (hide and bit) == 0, onCheckedChange = { hide = hide xor bit }); Text(label)
                    }
                }
                Text("A part that is hidden keeps the value from Settings; it just is not shown on the sheet.", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { Prefs.setCardInfo(ctx, info); Prefs.setCardHide(ctx, hide); onDismiss() }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

// ---- Folders ----

@Composable
private fun FoldersPage(onBack: () -> Unit, onTemp: () -> Unit) {
    val ctx = LocalContext.current
    var dlg by remember { mutableStateOf<String?>(null) }
    var vp by remember { mutableStateOf(Prefs.videoPath(ctx)) }
    var ap by remember { mutableStateOf(Prefs.audioPath(ctx)) }
    var ip by remember { mutableStateOf(Prefs.imagePath(ctx)) }
    var cachePath by remember { mutableStateOf(Prefs.cacheRoot(ctx).absolutePath) }
    var cacheExt by remember { mutableStateOf(Prefs.cacheExternal(ctx)) }
    var checkSt by remember { mutableStateOf(Prefs.checkStorage(ctx)) }
    var noPart by remember { mutableStateOf(Prefs.noPart(ctx)) }
    var keepFrag by remember { mutableStateOf(Prefs.keepFragments(ctx)) }
    var tv by remember { mutableStateOf(Prefs.template(ctx, false)) }
    var ta by remember { mutableStateOf(Prefs.template(ctx, true)) }
    var sub by remember { mutableIntStateOf(Prefs.subdirMask(ctx)) }
    var trim by remember { mutableStateOf(Prefs.trimNames(ctx)) }
    var restrict by remember { mutableStateOf(Prefs.restrictNames(ctx)) }
    SubPage("Folders", onBack) {
        PrefHeader("Output folders")
        PrefRow("Video folder", vp, AppIcons.Folder, onClick = { dlg = "video" })
        PrefRow("Audio folder", ap, AppIcons.Folder, onClick = { dlg = "audio" })
        PrefRow("Image folder", ip, AppIcons.Folder, onClick = { dlg = "image" })
        PrefRow("Cache folder", cachePath, AppIcons.FolderOpen, onClick = { dlg = "cache_warn" })
        Text("Default: Download/YS-UTD/Video, Download/YS-UTD/Audio and Download/YS-UTD/Image (thumbnail pictures). Files are saved through Android's media storage, so they also show up in " +
            "your Gallery and music player. Files downloaded earlier stay where they are and stay in the Downloaded list.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))

        PrefHeader("Downloading")
        PrefSwitch("Check for available storage", "Stop a download that cannot fit on the phone, with a message, instead of failing half way",
            checkSt, AppIcons.Storage) { checkSt = it; Prefs.setCheckStorage(ctx, it) }
        PrefSwitch("Don't download as fragments", "Don't use .part files and write directly into the output file",
            noPart, AppIcons.DownloadOutlined) { noPart = it; Prefs.setNoPart(ctx, it) }
        PrefSwitch("Keep fragments", "Don't delete temporary files after the download is finished",
            keepFrag, AppIcons.Save) { keepFrag = it; Prefs.setKeepFragments(ctx, it) }

        PrefHeader("File names")
        PrefRow("Filename template [Video]", tv, AppIcons.TextFormat, onClick = { dlg = "tpl_video" })
        PrefRow("Filename template [Audio]", ta, AppIcons.TextFormat, onClick = { dlg = "tpl_audio" })
        PrefRow("Save to subdirectory", "Save files in subfolders by website or media type" +
            (if (sub != 0) ": " + cardSummary2(sub) else ""), AppIcons.Folder, onClick = { dlg = "sub" })
        PrefSwitch("Trim filenames", "Cut very long names to 200 characters", trim, AppIcons.ContentCut) { trim = it; Prefs.setTrimNames(ctx, it) }
        PrefSwitch("Restrict filenames", "Only ASCII characters, and avoid \"&\" and spaces in filenames",
            restrict, Icons.Outlined.Edit) { restrict = it; Prefs.setRestrictNames(ctx, it) }

        PrefHeader("Storage")
        PrefRow("Temporary files", "Unfinished downloads and conversion files", AppIcons.Delete, onClick = onTemp)
        PrefRow("Reset", "Reset all preferences in this screen", Icons.Outlined.Refresh, onClick = { dlg = "reset" })
    }
    when (dlg) {
        "video" -> FolderDialog("Video folder", listOf("Download", "Movies", "DCIM"), Prefs.videoBase(ctx), Prefs.videoName(ctx),
            { b, n -> Prefs.setVideoFolder(ctx, b, n); vp = Prefs.videoPath(ctx) }) { dlg = null }
        "audio" -> FolderDialog("Audio folder", listOf("Download", "Music"), Prefs.audioBase(ctx), Prefs.audioName(ctx),
            { b, n -> Prefs.setAudioFolder(ctx, b, n); ap = Prefs.audioPath(ctx) }) { dlg = null }
        "image" -> FolderDialog("Image folder", listOf("Download"), Prefs.imageBase(ctx), Prefs.imageName(ctx),
            { _, n -> Prefs.setImageFolder(ctx, n); ip = Prefs.imagePath(ctx) }) { dlg = null }
        "cache_warn" -> AlertDialog(onDismissRequest = { dlg = null }, title = { Text("Cache folder") },
            text = { Text("Changing the cache folder might cause unexpected issues. If the app cannot write to the configured path, " +
                "it will resort to the default internal cache directory.") },
            confirmButton = { TextButton(onClick = { dlg = "cache" }) { Text("Continue anyway") } },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
        "cache" -> RadioDialog("Cache folder",
            listOf(false to "Internal storage (default)", true to "App folder on shared storage (Android/data/...)"), cacheExt,
            { Prefs.setCacheExternal(ctx, it); cacheExt = it; cachePath = Prefs.cacheRoot(ctx).absolutePath }) { dlg = null }
        "tpl_video" -> TemplateDialog("Filename template [Video]", tv, { tv = it; Prefs.setTemplate(ctx, false, it); tv = Prefs.template(ctx, false) }) { dlg = null }
        "tpl_audio" -> TemplateDialog("Filename template [Audio]", ta, { ta = it; Prefs.setTemplate(ctx, true, it); ta = Prefs.template(ctx, true) }) { dlg = null }
        "sub" -> CheckDialog("Save to subdirectory", subOpts, sub, { sub = it; Prefs.setSubdirMask(ctx, it) }) { dlg = null }
        "reset" -> AlertDialog(onDismissRequest = { dlg = null }, title = { Text("Reset") },
            text = { Text("Reset the preferences of this screen to their defaults?") },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.resetFolders(ctx)
                    vp = Prefs.videoPath(ctx); ap = Prefs.audioPath(ctx); ip = Prefs.imagePath(ctx); cacheExt = false; cachePath = Prefs.cacheRoot(ctx).absolutePath
                    checkSt = true; noPart = false; keepFrag = false; trim = true; restrict = false; sub = 0
                    tv = Prefs.template(ctx, false); ta = Prefs.template(ctx, true)
                    dlg = null
                    Lang.toast(ctx, "Folder settings reset", Toast.LENGTH_SHORT).show()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
    }
}

private val subOpts = listOf(1 to "Website", 2 to "Media Type")
private fun cardSummary2(mask: Int): String = subOpts.filter { (mask and it.first) != 0 }.joinToString(", ") { it.second }

private val templateSuggestions = listOf("%(uploader).30B", "%(title).170B", "%(id)s", "%(uploader_id)s", "%(channel)s",
    "%(upload_date)s", "%(resolution)s", "%(height)s", "%(fps)s", "%(duration_string)s", "%(extractor)s", "%(view_count)s",
    "%(like_count)s", "%(timestamp)s", "%(epoch)s", "%(format_id)s")

/** yt-dlp output template for file names, with chips to build it and a list of the user's own saved templates. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var t by remember { mutableStateOf(initial) }
    var saved by remember { mutableStateOf(Prefs.savedTemplates(ctx)) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = t, onValueChange = { t = it }, label = { Text("Filename template") }, modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            if (t.isNotBlank()) { Prefs.addSavedTemplate(ctx, t); saved = Prefs.savedTemplates(ctx) }
                        }) { Icon(Icons.Filled.Add, contentDescription = "Save to my templates") }
                    })
                if (saved.isNotEmpty()) {
                    Text("My filename templates", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        saved.forEach { s ->
                            InputChip(selected = false, onClick = { t = s }, label = { Text(s, fontSize = 12.sp) },
                                trailingIcon = {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)
                                        .clickable { Prefs.removeSavedTemplate(ctx, s); saved = Prefs.savedTemplates(ctx) })
                                })
                        }
                    }
                }
                Text("Suggested", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    templateSuggestions.forEach { s ->
                        AssistChip(onClick = { t += s }, label = { Text(s, fontSize = 12.sp) })
                    }
                }
                Text("The extension (.mp4, .mp3 ...) is added automatically. A field that a website does not have is written as NA.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = {
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/yt-dlp/yt-dlp#output-template")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    catch (_: Exception) {}
                }) { Text("?") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = { onSave(t); onDismiss() }) { Text("OK") }
            }
        })
}

// ---- Temporary files ----

@Composable
private fun TempFilesPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.applicationContext
    val scope = rememberCoroutineScope()
    var unf by remember { mutableLongStateOf(0L) }
    var conv by remember { mutableLongStateOf(0L) }
    var ytc by remember { mutableLongStateOf(0L) }
    var dlg by remember { mutableStateOf<String?>(null) }
    fun refresh() {
        scope.launch {
            val r = withContext(Dispatchers.IO) { Triple(Downloads.unfinishedSize(app), Downloads.conversionSize(app), Downloads.ytdlpCacheSize(app)) }
            unf = r.first; conv = r.second; ytc = r.third
        }
    }
    fun sz(b: Long) = if (b <= 0) "0 B" else fmtSize(b)       // fmtSize gives "" for 0
    LaunchedEffect(Unit) { refresh() }
    SubPage("Temporary files", onBack) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
            Text(sz(unf + conv + ytc), fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Working files held by the app. Downloads that are running now are never touched.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        PrefHeader("Temporary files")
        PrefRow("Unfinished downloads", "Partial files of stopped or failed downloads", AppIcons.DownloadOutlined,
            onClick = { dlg = "unf" }, trailing = { Text(sz(unf), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) })
        PrefRow("Conversion files", "Left-overs of Convert to H.264 and Convert to audio", Icons.Outlined.Refresh,
            onClick = { dlg = "conv" }, trailing = { Text(sz(conv), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) })
        PrefRow("yt-dlp cache", "Data yt-dlp reuses between runs, like YouTube player signatures", AppIcons.Code,
            onClick = { dlg = "ytc" }, trailing = { Text(sz(ytc), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) })
        FilledTonalButton(onClick = { dlg = "all" }, modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Icon(AppIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Clear everything")
        }
    }
    dlg?.let { which ->
        val size = when (which) { "unf" -> unf; "conv" -> conv; "ytc" -> ytc; else -> unf + conv + ytc }
        AlertDialog(onDismissRequest = { dlg = null }, title = { Text(if (which == "all") "Clear everything" else "Delete") },
            text = { Text("Delete ${sz(size)} of files? This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    dlg = null
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            if (which == "unf" || which == "all") Downloads.clearUnfinished(app)
                            if (which == "conv" || which == "all") Downloads.clearConversion(app)
                            if (which == "ytc" || which == "all") Downloads.clearYtdlpCache(app)
                        }
                        refresh()
                    }
                }) { Text("Continue anyway") }
            },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
    }
}

// ---- Downloads ----

@Composable
private fun PrefSlider(title: String, summary: String, icon: ImageVector, value: Int, range: IntRange, onDone: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp)
                Text(summary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.padding(start = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(value = v, onValueChange = { v = it }, onValueChangeFinished = { onDone(v.roundToInt()) },
                valueRange = range.first.toFloat()..range.last.toFloat(), steps = (range.last - range.first - 1).coerceAtLeast(0),
                modifier = Modifier.weight(1f))
            Text("${v.roundToInt()}", modifier = Modifier.width(32.dp), fontSize = 14.sp)
        }
    }
}

@Composable
private fun DelayDialog(min: Int, max: Int, onSave: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var a by remember { mutableStateOf(if (min > 0) "$min" else "") }
    var b by remember { mutableStateOf(if (max > 0) "$max" else "") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Download delay") },
        text = {
            Column {
                Text("Wait the configured seconds between each download. This feature disables concurrent downloads.", fontSize = 13.sp)
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = a, onValueChange = { a = it.filter(Char::isDigit).take(4) }, label = { Text("Min delay (s)") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    Text("  -  ")
                    OutlinedTextField(value = b, onValueChange = { b = it.filter(Char::isDigit).take(4) }, label = { Text("Max delay (s)") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onSave(0, 0); onDismiss() }) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = {
                    val hi = b.toIntOrNull() ?: a.toIntOrNull() ?: 0
                    onSave(a.toIntOrNull() ?: 0, hi); onDismiss()
                }) { Text("OK") }
            }
        })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, minutes: Int, onOk: (Int) -> Unit, onDismiss: () -> Unit) {
    val st = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60, is24Hour = true)
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { TimePicker(state = st) },
        confirmButton = { TextButton(onClick = { onOk(st.hour * 60 + st.minute); onDismiss() }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

private val dupOpts = listOf("off" to "Disabled", "url" to "URL & download type", "full" to "Full configuration")
private val typeOpts = listOf("auto" to "Auto", "audio" to "Audio", "video" to "Video")

private fun valueOrNotSet(v: String) = v.ifEmpty { "Not set" }

@Composable
private fun DownloadsPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var dlg by remember { mutableStateOf<String?>(null) }
    var incog by remember { mutableStateOf(Prefs.incognito(ctx)) }
    var notifyDone by remember { mutableStateOf(Prefs.notifyDone(ctx)) }
    var itemUrl by remember { mutableStateOf(Prefs.useItemUrl(ctx)) }
    var quick by remember { mutableStateOf(Prefs.quickDownload(ctx)) }
    var dup by remember { mutableStateOf(Prefs.dupMode(ctx)) }
    var dMin by remember { mutableIntStateOf(Prefs.delayMin(ctx)) }
    var dMax by remember { mutableIntStateOf(Prefs.delayMax(ctx)) }
    var metered by remember { mutableStateOf(Prefs.meteredOk(ctx)) }
    var wifi by remember { mutableStateOf(Prefs.wifiOnly(ctx)) }
    var ipv4 by remember { mutableStateOf(Prefs.forceIpv4(ctx)) }
    var cookies by remember { mutableStateOf(Prefs.useCookies(ctx)) }
    var proxy by remember { mutableStateOf(Prefs.proxy(ctx)) }
    var ptype by remember { mutableStateOf(Prefs.prefType(ctx)) }
    var rtype by remember { mutableStateOf(Prefs.rememberType(ctx)) }
    var frags by remember { mutableIntStateOf(Prefs.fragments(ctx)) }
    var conc by remember { mutableIntStateOf(Prefs.concurrent(ctx)) }
    var rate by remember { mutableStateOf(Prefs.limitRate(ctx)) }
    var buf by remember { mutableStateOf(Prefs.bufferSize(ctx)) }
    var tout by remember { mutableStateOf(Prefs.socketTimeout(ctx)) }
    var retries by remember { mutableStateOf(Prefs.retries(ctx)) }
    var fretries by remember { mutableStateOf(Prefs.fragRetries(ctx)) }
    var sched by remember { mutableStateOf(Prefs.scheduleOn(ctx)) }
    var sStart by remember { mutableIntStateOf(Prefs.schedStart(ctx)) }
    var sEnd by remember { mutableIntStateOf(Prefs.schedEnd(ctx)) }
    fun toast(t: String) = Lang.toast(ctx, t, Toast.LENGTH_SHORT).show()
    SubPage("Downloads", onBack) {
        PrefHeader("Downloading")
        PrefSwitch("Incognito", "Download without adding to history (the file is saved, but it is not listed in the Downloaded tab)",
            incog, AppIcons.Moon) { incog = it; Prefs.setIncognito(ctx, it) }
        PrefSwitch("Download notifications", "Show a notification when a download is finished or has failed",
            notifyDone, Icons.Outlined.Notifications) { notifyDone = it; Prefs.setNotifyDone(ctx, it) }
        PrefSwitch("Show download card",
            "Modify settings for that item before downloading. Disabling this option starts the download immediately with the Fast (H.264) choice",
            !quick, AppIcons.CreditCard) { quick = !it; Prefs.setQuickDownload(ctx, !it) }
        PrefSwitch("Use item URL instead of playlist URL",
            "On: a YouTube video link that also has a playlist (&list=...) downloads only that video, and the download card tells you it is in a playlist. Off: it opens the playlist download screen",
            itemUrl, AppIcons.Quote) { itemUrl = it; Prefs.setUseItemUrl(ctx, it) }
        PrefRow("Prevent duplicate downloads", labelOf(dupOpts, dup), AppIcons.Copy, onClick = { dlg = "dup" })
        PrefRow("Download delay", if (dMax > 0) "$dMin - $dMax seconds" else "No delay set", AppIcons.Timer, onClick = { dlg = "delay" })
        PrefSwitch("Download over metered networks",
            "Downloads using any network type. Otherwise waits for an unmetered network",
            metered, AppIcons.Wifi) { metered = it; Prefs.setMeteredOk(ctx, it) }
        PrefSwitch("Wi-Fi only", "Do not start downloads on mobile data (the download fails and can be retried on Wi-Fi)",
            wifi, AppIcons.Wifi) { wifi = it; Prefs.setWifiOnly(ctx, it) }
        PrefSwitch("Force IPv4", "Make all connections via IPv4", ipv4, AppIcons.Storage) { ipv4 = it; Prefs.setForceIpv4(ctx, it) }
        PrefSwitch("Use cookies", "Use the cookies of the websites you signed in to (Settings > Account)", cookies, AppIcons.Lock) {
            cookies = it; Prefs.setUseCookies(ctx, it)
        }
        PrefRow("Proxy URL", if (proxy.isEmpty()) "Use the specified HTTP/HTTPS/SOCKS proxy, e.g. socks5://127.0.0.1:1080" else proxy,
            AppIcons.Link, onClick = { dlg = "proxy" })
        PrefRow("Preferred download type", "Which choice of the download card is selected first [${labelOf(typeOpts, ptype)}]",
            AppIcons.DownloadOutlined, onClick = { dlg = "type" })
        PrefSwitch("Remember download type", "Select the last used type (audio or video) for the next item",
            rtype, AppIcons.Save) { rtype = it; Prefs.setRememberType(ctx, it) }

        PrefHeader("Speed")
        PrefSlider("Concurrent fragments", "Number of fragments of a DASH/HLS native video to download concurrently",
            AppIcons.Layers, frags, 1..16) { frags = it; Prefs.setFragments(ctx, it) }
        PrefSlider("Concurrent downloads", "Number of downloads executing at the same time",
            AppIcons.Storage, conc, 1..10) { conc = it; Prefs.setConcurrent(ctx, it) }
        PrefRow("Limit rate", if (rate.isEmpty()) "Maximum download rate (in bytes per second), e.g. 50K or 4.2M" else rate,
            AppIcons.Speed, onClick = { dlg = "rate" })
        PrefRow("Buffer size", if (buf.isEmpty()) "Size of download buffer, e.g. 1024 or 16K (default is 1024)" else buf,
            AppIcons.Storage, onClick = { dlg = "buf" })
        PrefRow("Socket timeout", if (tout.isEmpty()) "Time to wait before giving up, in seconds" else "$tout seconds",
            AppIcons.Timer, onClick = { dlg = "tout" })
        PrefRow("Retries", valueOrNotSet(retries), AppIcons.Repeat, onClick = { dlg = "retries" })
        PrefRow("Fragment retries", valueOrNotSet(fretries), AppIcons.Repeat, onClick = { dlg = "fretries" })

        PrefHeader("Scheduling")
        PrefSwitch("Download on schedule",
            "Downloads only run between the start and end time; the rest wait in the list (keep the app allowed to run in the background)",
            sched, AppIcons.Timer) { sched = it; Prefs.setScheduleOn(ctx, it) }
        if (sched) {
            PrefRow("Start", Prefs.fmtTime(sStart), AppIcons.Timer, onClick = { dlg = "s_start" })
            PrefRow("End", Prefs.fmtTime(sEnd), AppIcons.Timer, onClick = { dlg = "s_end" })
        }
        PrefHeader("Reset")
        PrefRow("Reset", "Reset all preferences in this screen", Icons.Outlined.Refresh, onClick = { dlg = "reset" })
    }
    val numOnly: (String) -> String = { it.filter(Char::isDigit).take(4) }
    when (dlg) {
        "dup" -> RadioDialog("Prevent duplicate downloads", dupOpts, dup, { dup = it; Prefs.setDupMode(ctx, it) }) { dlg = null }
        "delay" -> DelayDialog(dMin, dMax, { a, b -> Prefs.setDelay(ctx, a, b); dMin = Prefs.delayMin(ctx); dMax = Prefs.delayMax(ctx) }) { dlg = null }
        "type" -> RadioDialog("Preferred download type", typeOpts, ptype, { ptype = it; Prefs.setPrefType(ctx, it) }) { dlg = null }
        "proxy" -> TextDialog("Proxy URL", "HTTP, HTTPS or SOCKS proxy for every connection of the app, e.g. socks5://127.0.0.1:1080. Leave empty for none.",
            proxy, "socks5://127.0.0.1:1080", { proxy = it.trim(); Prefs.setProxy(ctx, it) }) { dlg = null }
        "rate" -> TextDialog("Limit rate", "Maximum download rate in bytes per second, e.g. 50K or 4.2M. Leave empty for unlimited.", rate, "Limit rate",
            { t ->
                val v = t.trim().uppercase()
                if (v.isEmpty() || Regex("^\\d+(\\.\\d+)?[KMG]?$").matches(v)) { rate = v; Prefs.setLimitRate(ctx, v) }
                else toast("Use a number like 50K or 4.2M")
            }) { dlg = null }
        "buf" -> TextDialog("Buffer size", "Size of the download buffer, e.g. 1024 or 16K. Leave empty for the default (1024).", buf, "Buffer size",
            { t ->
                val v = t.trim().uppercase()
                if (v.isEmpty() || Regex("^\\d+[KMG]?$").matches(v)) { buf = v; Prefs.setBufferSize(ctx, v) } else toast("Use a number like 1024 or 16K")
            }) { dlg = null }
        "tout" -> TextDialog("Socket timeout", "Seconds to wait before giving up. Leave empty for the default.", tout, "Seconds",
            { t -> tout = numOnly(t); Prefs.setSocketTimeout(ctx, tout) }) { dlg = null }
        "retries" -> TextDialog("Retries", "How many times a failed download is tried again (a number, or \"infinite\"). Leave empty for the default.", retries, "10",
            { t ->
                val v = t.trim().lowercase()
                if (v.isEmpty() || v == "infinite" || v.all(Char::isDigit)) { retries = v; Prefs.setRetries(ctx, v) } else toast("Use a number or infinite")
            }) { dlg = null }
        "fretries" -> TextDialog("Fragment retries", "How many times a failed fragment is tried again (a number, or \"infinite\"). Leave empty for the default.", fretries, "10",
            { t ->
                val v = t.trim().lowercase()
                if (v.isEmpty() || v == "infinite" || v.all(Char::isDigit)) { fretries = v; Prefs.setFragRetries(ctx, v) } else toast("Use a number or infinite")
            }) { dlg = null }
        "s_start" -> TimeDialog("Start", sStart, { sStart = it; Prefs.setSchedule(ctx, sStart, sEnd) }) { dlg = null }
        "s_end" -> TimeDialog("End", sEnd, { sEnd = it; Prefs.setSchedule(ctx, sStart, sEnd) }) { dlg = null }
        "reset" -> AlertDialog(onDismissRequest = { dlg = null }, title = { Text("Reset") },
            text = { Text("Reset the preferences of this screen to their defaults?") },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.resetDownloads(ctx)
                    // Patch 70: show what is really stored now (the defaults changed in Patch 56; a typed-in copy of them went out of date)
                    incog = Prefs.incognito(ctx); notifyDone = Prefs.notifyDone(ctx); itemUrl = Prefs.useItemUrl(ctx); quick = Prefs.quickDownload(ctx); dup = Prefs.dupMode(ctx); dMin = Prefs.delayMin(ctx); dMax = Prefs.delayMax(ctx)
                    metered = Prefs.meteredOk(ctx); wifi = Prefs.wifiOnly(ctx); ipv4 = Prefs.forceIpv4(ctx)
                    cookies = Prefs.useCookies(ctx); proxy = Prefs.proxy(ctx); ptype = Prefs.prefType(ctx); rtype = Prefs.rememberType(ctx)
                    frags = Prefs.fragments(ctx); conc = Prefs.concurrent(ctx); rate = Prefs.limitRate(ctx); buf = Prefs.bufferSize(ctx)
                    tout = Prefs.socketTimeout(ctx); retries = Prefs.retries(ctx); fretries = Prefs.fragRetries(ctx)
                    sched = Prefs.scheduleOn(ctx); sStart = Prefs.schedStart(ctx); sEnd = Prefs.schedEnd(ctx); dlg = null
                    toast("Download settings reset")
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
    }
}

// ---- Processing ----

private val sbOpts = listOf(1 to "Non-music and off-topic portions", 2 to "Sponsors", 4 to "Intro", 8 to "Outro", 16 to "Self promos",
    32 to "Previews", 64 to "Fillers", 128 to "Subscription reminders", 256 to "Hook/greetings")
private val bitrateOpts = listOf("" to "Default", "320" to "320 kbps", "256" to "256 kbps", "192" to "192 kbps", "128" to "128 kbps", "64" to "64 kbps")
private val subFmtOpts = listOf("" to "Default", "srt" to "srt", "ass" to "ass", "lrc" to "lrc", "vtt" to "vtt")
private val thumbFmtOpts = listOf("jpg" to "jpg", "png" to "png", "webp" to "webp")

/** Patch 53: the Processing page (General / Audio / Video); every row changes the yt-dlp command of the next download. */
@Composable
private fun ProcessingPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var dlg by remember { mutableStateOf<String?>(null) }
    var useSb by remember { mutableStateOf(Prefs.useSponsorBlock(ctx)) }
    var sbMask by remember { mutableIntStateOf(Prefs.sbMask(ctx)) }
    var sbUrl by remember { mutableStateOf(Prefs.sbUrl(ctx)) }
    var mtime by remember { mutableStateOf(Prefs.mtime(ctx)) }
    var desc by remember { mutableStateOf(Prefs.writeDescription(ctx)) }
    var extra by remember { mutableStateOf(Prefs.useExtraCommands(ctx)) }
    var keyframes by remember { mutableStateOf(Prefs.forceKeyframes(ctx)) }
    var meta by remember { mutableStateOf(Prefs.embedMetadata(ctx)) }
    var bitrate by remember { mutableStateOf(Prefs.audioBitrate(ctx)) }
    var thumbA by remember { mutableStateOf(Prefs.embedThumbAudio(ctx)) }
    var crop by remember { mutableStateOf(Prefs.cropThumb(ctx)) }
    var embedSubs by remember { mutableStateOf(Prefs.embedSubs(ctx)) }
    var writeSubs by remember { mutableStateOf(Prefs.writeSubs(ctx)) }
    var autoSubs by remember { mutableStateOf(Prefs.writeAutoSubs(ctx)) }
    var noKeep by remember { mutableStateOf(Prefs.noKeepSubs(ctx)) }
    var subLangs by remember { mutableStateOf(Prefs.subLangs(ctx)) }
    var subFmt by remember { mutableStateOf(Prefs.subFormat(ctx)) }
    var saveThumb by remember { mutableStateOf(Prefs.saveThumbnail(ctx)) }
    var thumbV by remember { mutableStateOf(Prefs.embedThumbVideo(ctx)) }
    var thumbFmt by remember { mutableStateOf(Prefs.thumbFormat(ctx)) }
    var chapters by remember { mutableStateOf(Prefs.addChapters(ctx)) }
    var conv by remember { mutableStateOf(Prefs.convertH264(ctx)) }       // Patch 78: moved here from Downloads
    SubPage("Processing", onBack) {
        PrefHeader("General")
        PrefSwitch("Use SponsorBlock", null, useSb, AppIcons.ContentCut) { useSb = it; Prefs.setUseSponsorBlock(ctx, it) }
        PrefRow("SponsorBlock",
            if (sbMask == 0) "Select SponsorBlock filtering (YouTube links only)"
            else sbOpts.filter { sbMask and it.first != 0 }.joinToString(", ") { it.second },
            AppIcons.Layers, onClick = { dlg = "sb" })
        PrefRow("SponsorBlock API URL", sbUrl.ifBlank { "Not set" }, AppIcons.Link, onClick = { dlg = "sburl" })
        PrefSwitch("Enable mtime", "Set the HTTP Last-Modified header as last modified time", mtime, AppIcons.Timer) {
            mtime = it; Prefs.setMtime(ctx, it)
        }
        PrefSwitch("Save description", "Write description file", desc, AppIcons.TextFormat) { desc = it; Prefs.setWriteDescription(ctx, it) }
        PrefSwitch("Add extra commands", "For audio / video downloads. Add extra commands along with the GUI configuration (Settings > Advanced > Extra yt-dlp arguments)",
            extra, AppIcons.Code) { extra = it; Prefs.setUseExtraCommands(ctx, it) }
        PrefSwitch("Force keyframes at cuts", "Slower process, but more accurate cuts", keyframes, Icons.Outlined.Build) {
            keyframes = it; Prefs.setForceKeyframes(ctx, it)
        }
        PrefSwitch("Embed metadata", "Parse and embed metadata to the file", meta, Icons.Outlined.Info) { meta = it; Prefs.setEmbedMetadata(ctx, it) }

        PrefHeader("Audio")
        PrefRow("Bitrate", bitrateOpts.first { it.first == bitrate }.second, AppIcons.Speed, onClick = { dlg = "bitrate" })
        PrefSwitch("Thumbnail covers", "Use the thumbnail as cover art", thumbA, AppIcons.Eye) { thumbA = it; Prefs.setEmbedThumbAudio(ctx, it) }
        PrefSwitch("Crop thumbnail", "Crop the thumbnail into a square for audio downloads", crop, AppIcons.Copy) { crop = it; Prefs.setCropThumb(ctx, it) }

        PrefHeader("Video")
        PrefSwitch("Convert to AVC after downloaded",
            "When a video has finished downloading, re-encode it to H.264 (AVC) so every phone and Gallery can play it " +
            "(AV1 / VP9 / HEVC videos). Slow and uses battery, so turn it off if you do not need it. " +
            "You can also convert a saved video later: Downloaded > ⋮ > Convert to H.264 (AVC).",
            conv, AppIcons.Layers) { conv = it; Prefs.setConvertH264(ctx, it) }
        PrefSwitch("Embed subtitles", "Add subtitles in the video", embedSubs, AppIcons.Quote) { embedSubs = it; Prefs.setEmbedSubs(ctx, it) }
        PrefSwitch("Save subtitles", "Write subtitle file", writeSubs, AppIcons.Save) { writeSubs = it; Prefs.setWriteSubs(ctx, it) }
        PrefSwitch("Save automatic subtitles", "Write subtitle file", autoSubs, AppIcons.Save) { autoSubs = it; Prefs.setWriteAutoSubs(ctx, it) }
        PrefSwitch("Delete subtitle files after embedding", "When using both Embed Subtitles and Write Subtitles, don't keep the subtitle files after embedding",
            noKeep, AppIcons.Delete) { noKeep = it; Prefs.setNoKeepSubs(ctx, it) }
        PrefRow("Subtitle languages", subLangs, AppIcons.Quote, onClick = { dlg = "sublangs" })
        PrefRow("Subtitle format", subFmtOpts.first { it.first == subFmt }.second, AppIcons.TextFormat, onClick = { dlg = "subfmt" })
        PrefSwitch("Save thumbnail", "Save the thumbnail in the download folder", saveThumb, AppIcons.Save) {
            saveThumb = it; Prefs.setSaveThumbnail(ctx, it)
        }
        PrefSwitch("Thumbnail covers", "Use the thumbnail as cover art", thumbV, AppIcons.Eye) { thumbV = it; Prefs.setEmbedThumbVideo(ctx, it) }
        PrefRow("Thumbnail format", thumbFmtOpts.first { it.first == thumbFmt }.second, AppIcons.HideImage, onClick = { dlg = "thumbfmt" })
        PrefSwitch("Chapters in videos", "Mark YouTube / SponsorBlock segments as chapters for the video", chapters, AppIcons.Layers) {
            chapters = it; Prefs.setAddChapters(ctx, it)
        }

        PrefHeader("Reset")
        PrefRow("Reset", "Reset all preferences in this screen", Icons.Outlined.Refresh, onClick = { dlg = "reset" })
    }
    when (dlg) {
        "sb" -> CheckDialog("SponsorBlock", sbOpts, sbMask, { sbMask = it; Prefs.setSbMask(ctx, it) }) { dlg = null }
        "sburl" -> TextDialog("SponsorBlock API URL", "Leave empty to use the default server.", sbUrl, "https://sponsor.ajay.app",
            { sbUrl = it.trim(); Prefs.setSbUrl(ctx, it) }) { dlg = null }
        "bitrate" -> RadioDialog("Bitrate", bitrateOpts, bitrate, { bitrate = it; Prefs.setAudioBitrate(ctx, it) }) { dlg = null }
        "sublangs" -> TextDialog("Subtitle languages", "Language codes separated by commas, e.g. en.*,my  (en.* = every English track). Used for Embed subtitles and Save subtitles.",
            subLangs, "en.*", { subLangs = it.trim().ifBlank { "en.*" }; Prefs.setSubLangs(ctx, it) }) { dlg = null }
        "subfmt" -> RadioDialog("Subtitle format", subFmtOpts, subFmt, { subFmt = it; Prefs.setSubFormat(ctx, it) }) { dlg = null }
        "thumbfmt" -> RadioDialog("Thumbnail format", thumbFmtOpts, thumbFmt, { thumbFmt = it; Prefs.setThumbFormat(ctx, it) }) { dlg = null }
        "reset" -> AlertDialog(onDismissRequest = { dlg = null }, title = { Text("Reset") },
            text = { Text("Reset the preferences of this screen to their defaults?") },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.resetProcessing(ctx)
                    // Patch 70: show what is really stored now (Embed metadata / Embed subtitles / Chapters are on by default since Patch 56)
                    useSb = Prefs.useSponsorBlock(ctx); sbMask = Prefs.sbMask(ctx); sbUrl = Prefs.sbUrl(ctx); mtime = Prefs.mtime(ctx)
                    desc = Prefs.writeDescription(ctx); extra = Prefs.useExtraCommands(ctx); keyframes = Prefs.forceKeyframes(ctx); meta = Prefs.embedMetadata(ctx)
                    bitrate = Prefs.audioBitrate(ctx); thumbA = Prefs.embedThumbAudio(ctx); crop = Prefs.cropThumb(ctx)
                    embedSubs = Prefs.embedSubs(ctx); writeSubs = Prefs.writeSubs(ctx); autoSubs = Prefs.writeAutoSubs(ctx); noKeep = Prefs.noKeepSubs(ctx)
                    subLangs = Prefs.subLangs(ctx); subFmt = Prefs.subFormat(ctx); saveThumb = Prefs.saveThumbnail(ctx)
                    thumbV = Prefs.embedThumbVideo(ctx); thumbFmt = Prefs.thumbFormat(ctx); chapters = Prefs.addChapters(ctx); conv = Prefs.convertH264(ctx)
                    dlg = null
                    Lang.toast(ctx, "Processing settings reset", Toast.LENGTH_SHORT).show()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
    }
}

// ---- Updating ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdatingPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var check by remember { mutableStateOf(AppPrefs.checkUpdates(ctx)) }
    var auto by remember { mutableStateOf(AppPrefs.autoUpdate(ctx)) }
    var channel by remember { mutableStateOf(AppPrefs.channel(ctx)) }
    var fork by remember { mutableStateOf(AppPrefs.fork(ctx)) }
    var forkDlg by remember { mutableStateOf(false) }
    val channels = listOf("stable" to "Stable", "nightly" to "Nightly", "master" to "Master")

    SubPage("Updating", onBack) {
        EngineStatusCard(if (fork.isNotBlank()) fork else channels.first { it.first == channel }.second)

        Text("Update channel", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            channels.forEachIndexed { i, (key, label) ->
                SegmentedButton(selected = channel == key, shape = SegmentedButtonDefaults.itemShape(i, channels.size), icon = {},
                    onClick = {
                        if (channel != key) {
                            channel = key; AppPrefs.setChannel(ctx, key)
                            Downloads.updateEngineNow(ctx)   // switching channel installs that channel's yt-dlp
                        }
                    }) { Text(label) }
            }
        }
        Text(when (channel) {
            "stable" -> "Stable: tested releases, updated rarely."
            "master" -> "Master: newest fixes, built from the main branch."
            else -> "Nightly: newest fixes every day (recommended for YouTube)."
        }, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

        PrefRow("Custom fork", if (fork.isBlank()) "Update from your own yt-dlp release repository" else "Using $fork",
            AppIcons.Folder, onClick = { forkDlg = true })

        PrefHeader("Settings")
        PrefSwitch("Auto-update yt-dlp",
            "It's recommended to keep this enabled as yt-dlp needs to be updated pretty often to stay working! " +
                "The data is extracted from yt-dlp's GitHub Repository.",
            auto, AppIcons.DownloadOutlined) { auto = it; AppPrefs.setAutoUpdate(ctx, it) }
        PrefSwitch("Check for updates", "Look for a new yt-dlp version every time the app is opened (GitHub).",
            check, Icons.Filled.Search) { check = it; AppPrefs.setCheckUpdates(ctx, it) }
        PrefRow("Reset", "Reset all preferences in this screen", Icons.Outlined.Refresh, onClick = {
            AppPrefs.resetUpdateSettings(ctx)
            check = AppPrefs.checkUpdates(ctx); auto = AppPrefs.autoUpdate(ctx); channel = AppPrefs.channel(ctx); fork = AppPrefs.fork(ctx)   // Patch 70: channel is Stable after a reset
            Lang.toast(ctx, "Updating settings reset", Toast.LENGTH_SHORT).show()
        })
    }

    if (forkDlg) TextDialog("Custom fork",
        "GitHub repository that publishes yt-dlp releases, written as owner/repo. Leave empty to use the channel above.",
        fork, "yt-dlp/yt-dlp-nightly-builds",
        onSave = { t ->
            val v = t.trim().removePrefix("https://github.com/").trim('/')
            if (v.isEmpty() || Regex("[\\w.-]+/[\\w.-]+").matches(v)) { fork = v; AppPrefs.setFork(ctx, v) }
            else Lang.toast(ctx, "Use the form owner/repo", Toast.LENGTH_SHORT).show()
        }, onDismiss = { forkDlg = false })
}

/** Status card: green when the engine was checked, grey while checking, red when the update failed. */
@Composable
private fun EngineStatusCard(channelLabel: String) {
    val ctx = LocalContext.current
    val state = Downloads.engineState
    val version = Downloads.engineVersion.ifBlank { AppPrefs.engineTag(ctx) }.ifBlank { "yt-dlp" }
    val checkedAt = if (Downloads.engineCheckedAt > 0) Downloads.engineCheckedAt else AppPrefs.engineChecked(ctx)
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(15_000); value = System.currentTimeMillis() } }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val checking = state == Downloads.EngineState.CHECKING
    val failed = state == Downloads.EngineState.FAILED
    val good = !checking && !failed && checkedAt > 0
    val bg = when {
        checking -> if (dark) Color(0xFF3A3A3F) else Color(0xFFE2E2E7)
        failed -> MaterialTheme.colorScheme.errorContainer
        good -> if (dark) Color(0xFF0A5C45) else Color(0xFFBFEBD6)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        checking -> MaterialTheme.colorScheme.onSurfaceVariant
        failed -> MaterialTheme.colorScheme.onErrorContainer
        good -> if (dark) Color(0xFFCDEFE0) else Color(0xFF00382A)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val status = when {
        checking -> "Checking for updates..."
        failed -> "Update failed - try again"
        checkedAt > 0 -> "Checked " + ago(now - checkedAt)
        else -> "Not checked yet"
    }
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(40.dp), contentAlignment = Alignment.CenterStart) {
                if (checking) CircularProgressIndicator(Modifier.size(24.dp), color = fg, strokeWidth = 2.5.dp)
                else if (good) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(version, fontSize = 24.sp, fontWeight = FontWeight.Medium)
                Text(channelLabel, fontSize = 14.sp)
                Text(status, fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = { Downloads.updateEngineNow(ctx) }, enabled = !checking,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = fg.copy(alpha = 0.16f), contentColor = fg,
                    disabledContainerColor = fg.copy(alpha = 0.10f), disabledContentColor = fg.copy(alpha = 0.45f))) {
                Text("Check now")
            }
        }
    }
}

private fun ago(ms: Long): String {
    val min = (ms / 60_000).coerceAtLeast(0)
    return when {
        min < 1 -> "just now"
        min == 1L -> "1 minute ago"
        min < 60 -> "$min minutes ago"
        min < 120 -> "1 hour ago"
        min < 24 * 60 -> "${min / 60} hours ago"
        min < 48 * 60 -> "1 day ago"
        else -> "${min / (24 * 60)} days ago"
    }
}

// ---- Account ----

@Composable
private fun AccountPage(onSignIn: (String?) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Lang.toast(ctx,
            if (Cookies.import(ctx, uri)) "Cookies imported" else "Not a valid cookies.txt",
            Toast.LENGTH_LONG).show()
    }
    SubPage("Account", onBack) {
        PrefHeader("YouTube")
        val ytOn = Cookies.signedIn(ctx, LoginSites.youtube)
        PrefRow("YouTube account", if (ytOn) "Signed in" else "Not signed in", AppIcons.YouTube)
        Text("Needed for age-restricted videos or \"Please sign in\" errors. Use a spare account.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onSignIn(null) }) { Text(if (ytOn) "Re-sign in" else "Sign in") }
            OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }) { Text("Import cookies.txt") }
            if (Cookies.loaded) TextButton(onClick = { Cookies.signOut(ctx) }) { Text("Sign out all") }
        }
        PrefHeader("Other websites")
        Text("When a Facebook, Instagram, TikTok or X link asks you to log in, tap Sign in on the format sheet: " +
            "the login page of that website opens. You can also sign in here.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp))
        LoginSites.all.filter { it !== LoginSites.youtube }.forEach { site ->
            val on = Cookies.signedIn(ctx, site)
            val siteIcon = when (site.name) {
                "Facebook" -> AppIcons.Facebook
                "Instagram" -> AppIcons.Instagram
                "TikTok" -> AppIcons.TikTok
                else -> AppIcons.XLogo
            }
            PrefRow(site.name, if (on) "Signed in - tap to sign in again" else "Not signed in - tap to sign in", siteIcon,
                onClick = { onSignIn("https://" + site.hosts[0]) })
        }
    }
}

// ---- Advanced ----

private fun openBatterySettings(ctx: android.content.Context) {
    val tries = listOf(
        Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)),
        Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    for (i in tries) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
    }
}

@Composable
private fun AdvancedPage(onLog: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var extra by remember { mutableStateOf(Prefs.extraArgs(ctx)) }
    var dlg by remember { mutableStateOf<String?>(null) }
    var jsResult by remember { mutableStateOf<String?>(null) }
    var jsBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SubPage("Advanced", onBack) {
        PrefHeader("yt-dlp")
        PrefRow("Extra yt-dlp arguments", if (extra.isBlank()) "None" else extra, AppIcons.Code, onClick = { dlg = "extra" })
        PrefHeader("Diagnostics")
        PrefRow("Log", "Exact yt-dlp commands used for each fetch and download", AppIcons.Log, onClick = onLog)
        PrefRow("JavaScript runtime check", "Tests a YouTube video and shows whether QuickJS is found (takes up to 30 seconds)", AppIcons.Memory,
            onClick = {
                if (!jsBusy) {
                    jsBusy = true; jsResult = "Checking..."
                    scope.launch { jsResult = Downloads.jsRuntimeCheck(ctx); jsBusy = false }
                }
            })
        PrefHeader("Phone")
        PrefRow("Ignore battery optimization", "Keeps long downloads running in the background", AppIcons.Battery,
            onClick = { openBatterySettings(ctx) })
        PrefHeader("Reset")
        PrefRow("Reset all settings", "Back to the defaults (your YouTube login and downloaded files are kept)", Icons.Outlined.Refresh,
            onClick = { dlg = "reset" })
    }
    jsResult?.let { res ->
        AlertDialog(onDismissRequest = { if (!jsBusy) jsResult = null },
            title = { Text("JavaScript runtime") },
            text = { Text(res, fontSize = 12.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { if (!jsBusy) jsResult = null }) { Text("Close") } },
            dismissButton = {
                if (!jsBusy) TextButton(onClick = {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("js-check", res))
                    Lang.toast(ctx, "Copied", Toast.LENGTH_SHORT).show()
                }) { Text("Copy") }
            })
    }
    when (dlg) {
        "extra" -> TextDialog("Extra yt-dlp arguments",
            "Added to every fetch and download, for example: --proxy socks5://127.0.0.1:1080  (leave empty for none)",
            extra, "--proxy ...", { extra = it.trim(); Prefs.setExtraArgs(ctx, it) }) { dlg = null }
        "reset" -> AlertDialog(onDismissRequest = { dlg = null }, title = { Text("Reset") },
            text = { Text("Reset all settings to their defaults?") },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.resetAll(ctx); extra = ""; dlg = null
                    Lang.toast(ctx, "Settings reset", Toast.LENGTH_SHORT).show()
                }) { Text("Continue anyway") }
            },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
    }
}

// ---- About ----

private const val SOURCE_URL = "https://github.com/YawStar/U-Tube-Downloader-Android"
private const val DONATE_URL = "https://yawstardancebox.github.io/donate/"
private const val TELEGRAM_URL = "https://t.me/yawstarofficial"
private const val LICENSE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

@Composable
private fun AboutPage(onGuide: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pkg = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0) } catch (_: Exception) { null }
    val version = pkg?.versionName ?: ""
    @Suppress("DEPRECATION") val build = pkg?.versionCode ?: 0
    fun open(url: String) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { Lang.toast(ctx, "No app can open this link", Toast.LENGTH_SHORT).show() }
    }
    var upd by remember { mutableStateOf<AppUpdate.Result?>(null) }       // Patch 96: Check for updates
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SubPage("About", onBack) {
        PrefHeader("About")
//        PrefRow("Version", "YawStar U-Tube Downloader v$version  (build $build)", Icons.Outlined.Info)
        PrefRow("Version", "$version (build $build)", Icons.Outlined.Info)
        PrefRow("Check for updates", if (checking) "Checking GitHub..." else "Look for a new version on GitHub", AppIcons.Upgrade,
            onClick = {
                if (!checking) {
                    checking = true
                    scope.launch { upd = AppUpdate.check(version); checking = false }
                }
            })
        PrefRow("Source code", SOURCE_URL, AppIcons.Code, onClick = { open(SOURCE_URL) })
        PrefRow("Donate", DONATE_URL, AppIcons.Heart, onClick = { open(DONATE_URL) })
        PrefRow("Telegram", TELEGRAM_URL, AppIcons.Telegram, onClick = { open(TELEGRAM_URL) })
        PrefRow("License", "GNU General Public License v3.0", AppIcons.License, onClick = { open(LICENSE_URL) })
        PrefHeader("Help")
        PrefRow("Guide", "How to use the app, how to download, common problems", onClick = onGuide)
    }
    upd?.let { UpdateDialog(it, version, onClose = { upd = null }, open = { open(it) }) }
}

/** Patch 96: the answer of Check for updates: a new version (Download opens the APK for this phone), up to date, or an error. */
@Composable
private fun UpdateDialog(r: AppUpdate.Result, current: String, onClose: () -> Unit, open: (String) -> Unit) {
    val ctx = LocalContext.current
    if (r.error != null) {
        AlertDialog(onDismissRequest = onClose, title = { Text("Check for updates") }, text = { Text(r.error) },
            confirmButton = { TextButton(onClick = onClose) { Text("Close") } })
    } else if (!r.newer) {
        AlertDialog(onDismissRequest = onClose, title = { Text("You are up to date") },
            text = { Text("Version $current is the newest release.") },
            confirmButton = { TextButton(onClick = onClose) { Text("Close") } })
    } else {
        AlertDialog(onDismissRequest = onClose, title = { Text("Update available") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version ${r.tag} (you have $current)", fontWeight = FontWeight.Medium)
                    if (r.published.isNotEmpty()) Text("Published ${r.published}", fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.apkName != null) Text("File: ${r.apkName} (${android.text.format.Formatter.formatShortFileSize(ctx, r.apkSize)})",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (r.notes.isNotEmpty()) Text(r.notes, fontSize = 13.sp)
                    TextButton(onClick = { open(r.pageUrl) }) { Text("Release page") }
                }
            },
            confirmButton = { TextButton(onClick = { open(r.apkUrl ?: r.pageUrl); onClose() }) { Text("Download") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Later") } })
    }
}
