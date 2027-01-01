package com.yawstar.utubedownloader

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yausername.youtubedl_android.YoutubeDL
import org.json.JSONObject

/** Patch 22: all settings of the first-launch wizard (and the Updates card in Settings) live here. */
object AppPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("yawstar", Context.MODE_PRIVATE)

    fun setupDone(ctx: Context) = p(ctx).getBoolean("setup_done", false)
    fun setSetupDone(ctx: Context) { p(ctx).edit().putBoolean("setup_done", true).apply() }

    fun checkUpdates(ctx: Context) = p(ctx).getBoolean("check_updates", true)
    fun setCheckUpdates(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("check_updates", v).apply() }

    fun autoUpdate(ctx: Context) = p(ctx).getBoolean("auto_update", true)
    fun setAutoUpdate(ctx: Context, v: Boolean) { p(ctx).edit().putBoolean("auto_update", v).apply() }

    /** "stable", "nightly" or "master". Stable is the default (Patch 56); switch to Nightly in Settings > Updating if YouTube breaks. */
    fun channel(ctx: Context) = p(ctx).getString("channel", "stable") ?: "stable"
    fun setChannel(ctx: Context, v: String) { p(ctx).edit().putString("channel", v).apply() }

    /** Custom yt-dlp fork as "owner/repo" (GitHub releases). Empty = use the channel above. */
    fun fork(ctx: Context) = p(ctx).getString("fork", "") ?: ""
    fun setFork(ctx: Context, v: String) { p(ctx).edit().putString("fork", v.trim()).apply() }

    /** Version (release tag) of the yt-dlp engine installed by the last update, and when it was last checked. */
    fun engineTag(ctx: Context): String = p(ctx).getString("engine_tag", "") ?: ""
    fun engineChecked(ctx: Context): Long = p(ctx).getLong("engine_checked", 0L)

    /** Settings > Updating > Reset. */
    fun resetUpdateSettings(ctx: Context) {
        p(ctx).edit().putBoolean("check_updates", true).putBoolean("auto_update", true)
            .putString("channel", "stable").putString("fork", "").apply()
    }

    /** GitHub repository that is really used for updates. */
    fun repo(ctx: Context): String = fork(ctx).ifBlank {
        when (channel(ctx)) {
            "stable" -> "yt-dlp/yt-dlp"
            "master" -> "yt-dlp/yt-dlp-master-builds"
            else -> "yt-dlp/yt-dlp-nightly-builds"
        }
    }

    /** Newest release tag of [repo], or null when offline. Call from a background thread. */
    fun latestTag(ctx: Context): String? = try {
        val c = java.net.URL("https://api.github.com/repos/${repo(ctx)}/releases/latest")
            .openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        val tag = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("tag_name", "")
        c.disconnect()
        tag.ifBlank { null }
    } catch (_: Exception) { null }

    /** The channel object for the yt-dlp library (a custom fork is tried first). */
    fun channelObject(ctx: Context): YoutubeDL.UpdateChannel {
        val f = fork(ctx)
        if (f.isNotBlank()) {
            try {
                val k = YoutubeDL.UpdateChannel::class.java.getDeclaredConstructor(String::class.java)
                k.isAccessible = true
                return k.newInstance("https://api.github.com/repos/$f/releases/latest") as YoutubeDL.UpdateChannel
            } catch (_: Throwable) {
                AppLog.add("UPDATE", "Custom fork is not supported by this yt-dlp library version; using ${channel(ctx)} channel")
            }
        }
        return when (channel(ctx)) {
            "stable" -> YoutubeDL.UpdateChannel.STABLE
            "master" -> YoutubeDL.UpdateChannel.MASTER
            else -> YoutubeDL.UpdateChannel.NIGHTLY
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Permission helpers
// ---------------------------------------------------------------------------------------------

private fun notificationsGranted(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryUnrestricted(ctx: Context) =
    (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)

private val isXiaomi: Boolean
    get() = Build.MANUFACTURER.lowercase().let { it.contains("xiaomi") || it.contains("redmi") || it.contains("poco") }

private fun launchFirst(ctx: Context, intents: List<Intent>) {
    for (i in intents) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: Exception) {}
    }
    Lang.toast(ctx, "Could not open the settings page", Toast.LENGTH_SHORT).show()
}

/** Standard Android "run in background" dialog; falls back to the battery list and the app info page. */
private fun openBatteryDialog(ctx: Context) = launchFirst(ctx, listOf(
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")),
    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))))

/** Xiaomi / Redmi / POCO (MIUI, HyperOS): this app's own "Battery saver" page, where "No restrictions" is chosen. */
private fun openXiaomiBattery(ctx: Context) = launchFirst(ctx, listOf(
    Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
        .putExtra("package_name", ctx.packageName).putExtra("package_label", "YawStar U-Tube Downloader"),
    Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
        .putExtra("package_name", ctx.packageName).putExtra("package_label", "YawStar U-Tube Downloader"),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))))

/** Xiaomi "Autostart" page (lets the download service restart after the phone cleans memory). */
private fun openXiaomiAutostart(ctx: Context) = launchFirst(ctx, listOf(
    Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))))

// ---------------------------------------------------------------------------------------------
// Reusable pieces
// ---------------------------------------------------------------------------------------------

@Composable
private fun SwitchRow(title: String, text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Update settings: used by the wizard and by the Updates card in Settings. Every change is saved straight away and really used. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateOptions() {
    val ctx = LocalContext.current
    var check by remember { mutableStateOf(AppPrefs.checkUpdates(ctx)) }
    var auto by remember { mutableStateOf(AppPrefs.autoUpdate(ctx)) }
    var channel by remember { mutableStateOf(AppPrefs.channel(ctx)) }
    var fork by remember { mutableStateOf(AppPrefs.fork(ctx)) }
    var forkDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        SwitchRow("Check for updates", "Look for a new yt-dlp version every time the app is opened (GitHub).",
            check) { check = it; AppPrefs.setCheckUpdates(ctx, it) }
        SwitchRow("Auto-update yt-dlp", "Install the new version automatically. YouTube changes often, so keep this on.",
            auto) { auto = it; AppPrefs.setAutoUpdate(ctx, it) }

        Text("Update channel", fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
        // same look as Settings > Updating: one segmented bar (Patch 98)
        val channels = listOf("stable" to "Stable", "nightly" to "Nightly", "master" to "Master")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            channels.forEachIndexed { i, (key, label) ->
                SegmentedButton(selected = channel == key, shape = SegmentedButtonDefaults.itemShape(i, channels.size), icon = {},
                    onClick = { channel = key; AppPrefs.setChannel(ctx, key) }) { Text(label) }
            }
        }
        Text(when (channel) {
            "stable" -> "Stable: tested releases, updated rarely."
            "master" -> "Master: newest fixes, built from the main branch."
            else -> "Nightly: newest fixes every day (recommended for YouTube)."
        }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))

        Row(Modifier.fillMaxWidth().clickable { forkDialog = true }.padding(top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Custom fork", fontWeight = FontWeight.Medium)
                Text(if (fork.isBlank()) "Update from your own yt-dlp release repository" else "Using $fork",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (forkDialog) {
        var t by remember { mutableStateOf(fork) }
        AlertDialog(onDismissRequest = { forkDialog = false },
            title = { Text("Custom fork") },
            text = {
                Column {
                    Text("GitHub repository that publishes yt-dlp releases, written as owner/repo. Leave empty to use the channel above.",
                        fontSize = 13.sp)
                    OutlinedTextField(value = t, onValueChange = { t = it }, singleLine = true,
                        placeholder = { Text("yt-dlp/yt-dlp-nightly-builds") }, modifier = Modifier.padding(top = 12.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = t.trim().removePrefix("https://github.com/").trim('/')
                    val ok = v.isEmpty() || Regex("[\\w.-]+/[\\w.-]+").matches(v)
                    if (ok) { fork = v; AppPrefs.setFork(ctx, v); forkDialog = false }
                    else Lang.toast(ctx, "Use the form owner/repo", Toast.LENGTH_SHORT).show()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { forkDialog = false }) { Text("Cancel") } })
    }
}

/** Main button of the wizard: colours are set explicitly so the text is readable in Light and Dark mode. */
@Composable
private fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Button(onClick = onClick, modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary)) {
        Text(text, color = cs.onPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Logo(size: androidx.compose.ui.unit.Dp) {
    Image(painterResource(R.mipmap.ic_launcher), contentDescription = "YawStar U-Tube Downloader",
        modifier = Modifier.size(size).clip(RoundedCornerShape(size / 4)))
}

@Composable
private fun PermissionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, text: String,
                          granted: Boolean?, button: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (granted == true) Icon(Icons.Filled.Check, contentDescription = "Allowed", tint = MaterialTheme.colorScheme.primary)
        else FilledTonalButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer)) {
            Text(button, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

private val guide = listOf(
    "How to use the app" to
        "Home: type a name to search, or paste a video link in the bar. You can also tap a site icon (YouTube, Facebook, TikTok...) " +
        "to browse inside the app and press \"Download\" on the video you like.\n" +
        "Copy a link anywhere and come back: the paste button opens up to \"Link you copied\".",
    "How to download" to
        "1. Paste or open the video.\n2. Choose Music (M4A / MP3) or a Video quality.\n3. Press Download.\n" +
        "Progress is shown in the Downloads tab. Finished files are saved to Download/YS-UTD/Video and Download/YS-UTD/Audio (change it in Settings > Folders), " +
        "so they also appear in your Gallery and music player.",
    "Common problems" to
        "• \"Sign in to confirm you're not a bot\": Settings > Sign in (use a spare account) or import cookies.txt.\n" +
        "• No formats found: turn off VPN, then Settings > Update.\n" +
        "• Video does not play (AV1 / VP9): the app tries an H.264 copy automatically, or open the file with VLC / MX Player.\n" +
        "• Download stops in the background: allow notifications and set battery to unrestricted (Permissions step)."
)

// ---------------------------------------------------------------------------------------------
// The wizard
// ---------------------------------------------------------------------------------------------

private const val LAST_PAGE = 3

/** Patch 88: "Select your language" bottom sheet (a list with a check box at the end of each language), like the language list of Facebook. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSheet(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            Text("Select your language", fontSize = 24.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(vertical = 12.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(20.dp))) {
                Lang.languages.forEachIndexed { i, (code, name) ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val on = Lang.code == code
                    Row(Modifier.fillMaxWidth().clickable { Lang.set(ctx, code); onDismiss() }.padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(name, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Box(Modifier.size(24.dp).clip(RoundedCornerShape(5.dp))
                            .then(if (on) Modifier.background(MaterialTheme.colorScheme.primary)
                                  else Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(5.dp))),
                            contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))      // Patch 112: keep clear of the Home / Back / Menu buttons
        }
}

@Composable
fun SetupWizard(onFinished: () -> Unit) {
    val ctx = LocalContext.current
    var page by rememberSaveable { mutableStateOf(0) }
    var showGuide by remember { mutableStateOf(false) }
    var notif by remember { mutableStateOf(notificationsGranted(ctx)) }
    var battery by remember { mutableStateOf(batteryUnrestricted(ctx)) }

    // Settings pages change the answers: look again when the user comes back to the app.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) { notif = notificationsGranted(ctx); battery = batteryUnrestricted(ctx) }
        }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notif = it }

    BackHandler(enabled = page > 0) { page-- }
    val restoreBackup = rememberRestoreLauncher { page = 1 }   // Patch 54: a restored backup continues with the next step
    val progress by animateFloatAsState((page + 1f) / (LAST_PAGE + 1), label = "progress")

    fun finish() {
        AppPrefs.setSetupDone(ctx)
        Downloads.updateEngine(ctx)      // use the update settings that were just chosen
        onFinished()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Crossfade(targetState = page, label = "setup") { p ->
                val pageScroll = rememberScrollState()
                Column(Modifier.fillMaxSize().then(if (p == 0) Modifier else Modifier.verticalScroll(pageScroll)).padding(horizontal = 28.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    when (p) {
                        0 -> {
                            // Patch 88: language picker on top (opens a list), logo + welcome in the middle, the two buttons at the bottom
                            var langSheet by remember { mutableStateOf(false) }
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Row(Modifier.clip(RoundedCornerShape(20.dp)).clickable { langSheet = true }.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(Lang.languages.first { it.first == Lang.code }.second, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Icon(Icons.Filled.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                Logo(104.dp)
                                Spacer(Modifier.height(28.dp))
                                Text("Welcome to YawStar U-Tube Downloader", fontSize = 24.sp, fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center)
                                Spacer(Modifier.height(10.dp))
                                Text("Download video and audio using yt-dlp. Let's get a few things set up first.",
                                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            MainButton("Get started", { page = 1 }, Modifier.fillMaxWidth())
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(onClick = restoreBackup, modifier = Modifier.fillMaxWidth()) { Text("Restore from backup") }
                            if (langSheet) LanguageSheet(onDismiss = { langSheet = false })
                        }
                        1 -> {
                            Icon(Icons.Filled.Info, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(20.dp))
                            Text("Read the guide", fontSize = 24.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(10.dp))
                            Text("The guide covers how to use the app, how to download, and how to fix common problems. " +
                                "You can read it any time from Settings.", textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(24.dp))
                            FilledTonalButton(onClick = { showGuide = true },
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer)) {
                                Text("Open guide", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                        2 -> Column(Modifier.fillMaxWidth()) {
                            Text("Permissions", fontSize = 24.sp, fontWeight = FontWeight.Medium)
                            Text("YawStar works best with these. You can change them later in the phone settings.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                            if (Build.VERSION.SDK_INT >= 33) PermissionRow(Icons.Filled.Notifications, "Notifications",
                                "Shows download progress and keeps the download running.", notif, "Allow") {
                                askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            PermissionRow(Icons.Filled.Lock, "Unrestricted battery use",
                                "Keeps long downloads from being stopped in the background.", battery, "Allow") { openBatteryDialog(ctx) }
                            if (isXiaomi) {
                                PermissionRow(Icons.Filled.Build, "Xiaomi battery saver",
                                    "Open this app's page and choose \"No restrictions\".", null, "Open") { openXiaomiBattery(ctx) }
                                PermissionRow(Icons.Filled.Refresh, "Xiaomi autostart",
                                    "Allow autostart so downloads can continue after the phone cleans memory.", null, "Open") { openXiaomiAutostart(ctx) }
                            }
                        }
                        else -> Column(Modifier.fillMaxWidth()) {
                            Text("Updates", fontSize = 24.sp, fontWeight = FontWeight.Medium)
                            Text("Choose how YawStar stays up to date.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                            UpdateOptions()
                        }
                    }
                }
            }
        }

        // bottom bar: Back - progress - Next / Finish
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) TextButton(onClick = { page-- }) { Text("Back") } else Spacer(Modifier.width(64.dp))
            LinearProgressIndicator(progress = { progress },
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp).clip(RoundedCornerShape(4.dp)))
            if (page == 0) Spacer(Modifier.width(72.dp))
            else MainButton(if (page < LAST_PAGE) "Next" else "Finish", { if (page < LAST_PAGE) page++ else finish() })
        }
    }

    if (showGuide) GuideDialog { showGuide = false }
}

@Composable
fun GuideDialog(onClose: () -> Unit) {
    AlertDialog(onDismissRequest = onClose,
        title = { Text("Guide") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                guide.forEach { (h, body) ->
                    Column {
                        Text(h, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text(body, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } })
}
