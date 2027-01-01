package com.yawstar.utubedownloader

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

private val Brand = Color(0xFFD0BCFF)
private val DarkScheme = darkColorScheme(primary = Brand, onPrimary = Color(0xFF1F0A4F),
    background = Color(0xFF121214), surface = Color(0xFF121214), surfaceVariant = Color(0xFF26262B))
private val LightScheme = lightColorScheme(primary = Color(0xFF6750A4), background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE), surfaceVariant = Color(0xFFF0ECF4))

/** Patch 48: one set of colours for an accent (dark and light). */
private class AccentSet(val p: Color, val onP: Color, val pc: Color, val onPc: Color, val sc: Color, val onSc: Color)

private val accentsDark = mapOf(
    "blue" to AccentSet(Color(0xFFA8C8FF), Color(0xFF003062), Color(0xFF00468B), Color(0xFFD6E3FF), Color(0xFF3E4759), Color(0xFFDAE2F9)),
    "red" to AccentSet(Color(0xFFFFB4AB), Color(0xFF690005), Color(0xFF93000A), Color(0xFFFFDAD6), Color(0xFF5D3F3C), Color(0xFFFFDAD6)),
    "green" to AccentSet(Color(0xFF78DC77), Color(0xFF003A03), Color(0xFF005313), Color(0xFF94F990), Color(0xFF3A4B39), Color(0xFFD4E8D0)),
    "yellow" to AccentSet(Color(0xFFE9C400), Color(0xFF3A3000), Color(0xFF554600), Color(0xFFFFE170), Color(0xFF4B4732), Color(0xFFEDE2BB)),
    "orange" to AccentSet(Color(0xFFFFB783), Color(0xFF502400), Color(0xFF723610), Color(0xFFFFDCC6), Color(0xFF5A4133), Color(0xFFFFDCC6)),
    "mono" to AccentSet(Color(0xFFC6C6C6), Color(0xFF1B1B1B), Color(0xFF3A3A3A), Color(0xFFE2E2E2), Color(0xFF3F3F3F), Color(0xFFE2E2E2)),
)
private val accentsLight = mapOf(
    "blue" to AccentSet(Color(0xFF005AC1), Color.White, Color(0xFFD8E2FF), Color(0xFF001A41), Color(0xFFDAE2F9), Color(0xFF131C2B)),
    "red" to AccentSet(Color(0xFFBA1A1A), Color.White, Color(0xFFFFDAD6), Color(0xFF410002), Color(0xFFFFDAD6), Color(0xFF2C1512)),
    "green" to AccentSet(Color(0xFF006E1C), Color.White, Color(0xFF94F990), Color(0xFF002204), Color(0xFFD7E8D0), Color(0xFF121F0F)),
    "yellow" to AccentSet(Color(0xFF6D5E00), Color.White, Color(0xFFFFE170), Color(0xFF211B00), Color(0xFFEDE2BB), Color(0xFF211B00)),
    "orange" to AccentSet(Color(0xFF9A4600), Color.White, Color(0xFFFFDCC6), Color(0xFF311300), Color(0xFFFFDCC6), Color(0xFF2B1708)),
    "mono" to AccentSet(Color(0xFF3B3B3B), Color.White, Color(0xFFE2E2E2), Color(0xFF1B1B1B), Color(0xFFE2E2E2), Color(0xFF1B1B1B)),
)

/** Patch 48: the colour scheme from Theme (light / dark), Accents and High contrast. */
@Composable
private fun appScheme(dark: Boolean): androidx.compose.material3.ColorScheme {
    val ctx = LocalContext.current
    var s = if (dark) DarkScheme else LightScheme
    if (Prefs.accent == "material_you" && android.os.Build.VERSION.SDK_INT >= 31) {
        s = if (dark) androidx.compose.material3.dynamicDarkColorScheme(ctx) else androidx.compose.material3.dynamicLightColorScheme(ctx)
    } else {
        (if (dark) accentsDark else accentsLight)[Prefs.accent]?.let { a ->
            s = s.copy(primary = a.p, onPrimary = a.onP, primaryContainer = a.pc, onPrimaryContainer = a.onPc,
                secondaryContainer = a.sc, onSecondaryContainer = a.onSc, surfaceTint = a.p)
        }
    }
    if (Prefs.highContrast) {
        s = if (dark) s.copy(background = Color.Black, surface = Color.Black, surfaceVariant = Color(0xFF1A1A1A),
            onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Color(0xFFE0E0E0),
            surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF050505), surfaceContainer = Color(0xFF0C0C0C),
            surfaceContainerHigh = Color(0xFF141414), surfaceContainerHighest = Color(0xFF1E1E1E), outline = Color(0xFFBDBDBD))
        else s.copy(background = Color.White, surface = Color.White, surfaceVariant = Color(0xFFEDEDED),
            onBackground = Color.Black, onSurface = Color.Black, onSurfaceVariant = Color(0xFF2A2A2A),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFAFA), surfaceContainer = Color(0xFFF3F3F3),
            surfaceContainerHigh = Color(0xFFECECEC), surfaceContainerHighest = Color(0xFFE4E4E4), outline = Color(0xFF444444))
    }
    return s
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = if (intent?.action == Intent.ACTION_SEND)
            intent.getStringExtra(Intent.EXTRA_TEXT) ?: "" else ""
        setContent {
            val dark = when (Prefs.theme) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
            val scheme = appScheme(dark)
            // Patch 23: status bar / navigation bar follow Light / Dark mode (icons stay readable in both)
            SideEffect {
                window.statusBarColor = scheme.background.toArgb()
                window.navigationBarColor = scheme.background.toArgb()
                val c = WindowCompat.getInsetsController(window, window.decorView)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize()) {
                    // Patch 22: first-launch setup wizard; shown only until it is finished once
                    var setupDone by remember { mutableStateOf(AppPrefs.setupDone(this@MainActivity)) }
                    if (setupDone) AppRoot(shared) else SetupWizard { setupDone = true }
                }
            }
        }
    }
}

private fun extractUrl(s: String) = Regex("https?://\\S+").find(s)?.value

private class Site(val name: String, val url: String, val logo: Int)
private val sites = listOf(
    Site("YouTube", "https://m.youtube.com", R.drawable.logo_youtube),
    Site("Facebook", "https://www.facebook.com", R.drawable.logo_facebook),
    Site("X", "https://x.com", R.drawable.logo_x),
    Site("Instagram", "https://www.instagram.com", R.drawable.logo_instagram),
    Site("TikTok", "https://www.tiktok.com", R.drawable.logo_tiktok),
    Site("Vimeo", "https://vimeo.com", R.drawable.logo_vimeo),
    Site("Dailymotion", "https://www.dailymotion.com", R.drawable.logo_dailymotion),
    Site("Twitch", "https://m.twitch.tv", R.drawable.logo_twitch),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(shared: String) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(Prefs.homeScreen(ctx)) }
    var browser by remember { mutableStateOf<String?>(null) }
    var login by remember { mutableStateOf(false) }
    var loginUrl by remember { mutableStateOf<String?>(null) }       // which website to sign in to (null = YouTube)
    var loginReopen by remember { mutableStateOf(false) }             // after signing in, open the format sheet of the link again
    var searching by remember { mutableStateOf(false) }
    var sheetUrl by remember { mutableStateOf(extractUrl(shared)) }
    var cardInit by remember { mutableStateOf<CardInit?>(null) }     // Patch 95: Retry / Download again open the card with the earlier choices
    LaunchedEffect(sheetUrl) { if (sheetUrl == null) cardInit = null }
    var playlistUrl by remember { mutableStateOf<String?>(null) }    // Patch 66: playlist screen
    var clipUrl by remember { mutableStateOf<String?>(null) }
    var address by remember { mutableStateOf("") }      // Patch 43: the pasted link shown in the Home address bar
    // Patch 107: look for a new app version when the app opens; the Home bell shows it (list dialog -> changes dialog)
    val appVersion = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Exception) { "" } }
    var updList by remember { mutableStateOf(false) }
    var updNotes by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { AppUpdate.checkOnStart(ctx, appVersion) }
    // Patch 111: Android 8/9 save straight into the Download folder, so the storage permission is asked once
    val legacyPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { Downloads.savedVersion++ }
    LaunchedEffect(Unit) { if (LegacyStorage.active && !Downloads.hasMediaAccess(ctx)) legacyPerm.launch(Downloads.mediaPermissions()) }

    // Clipboard monitor: Android lets an app read the clipboard only while its window has focus.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused) {
        if (focused && ClipMonitor.enabled(ctx) && !login && !searching && browser == null && sheetUrl == null) {
            delay(300)
            val u = ClipMonitor.readUrl(ctx)
            if (u != null && ClipMonitor.looksLikeVideo(u) && !ClipMonitor.isHandled(ctx, u)) {
                clipUrl = u
                Downloads.prefetch(ctx, u)      // Patch 73: read the link now, so the format sheet is ready when it is tapped
            }
        }
    }
    // (the notification permission is now asked in the setup wizard)

    // Sign-in runs in its own screen (WebLoginActivity), WebViewActivity
    val loginLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val ok = r.resultCode == android.app.Activity.RESULT_OK
        Cookies.refresh(ctx)
        if (ok && loginReopen) sheetUrl = loginUrl
        loginReopen = false
    }
    LaunchedEffect(login) {
        if (login) {
            login = false
            loginLauncher.launch(Intent(ctx, WebLoginActivity::class.java).putExtra("url", loginUrl))
        }
    }

    if (browser != null) {
        BrowserScreen(browser!!, onClose = { browser = null }, onDownload = { sheetUrl = it })
    } else if (searching) {
        SearchScreen(onClose = { searching = false },
            onOpen = { browser = it },
            onUrl = { clipUrl = null; sheetUrl = it })
    } else {
        Scaffold(bottomBar = {
            if (!DownloadSelection.active) NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 },
                    icon = { Icon(if (tab == 0) Icons.Filled.Home else Icons.Outlined.Home, contentDescription = null) },
                    alwaysShowLabel = Prefs.labelMode == "always",
                    label = if (Prefs.labelMode == "never") null else ({ Text("Home", fontWeight = if (tab == 0) FontWeight.Bold else FontWeight.Normal) }))
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 },
                    icon = { DownloadsTabIcon(tab == 1) },
                    alwaysShowLabel = Prefs.labelMode == "always",
                    label = if (Prefs.labelMode == "never") null else ({ Text("Downloads", fontWeight = if (tab == 1) FontWeight.Bold else FontWeight.Normal) }))
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 },
                    icon = { Icon(if (tab == 2) Icons.Filled.Settings else Icons.Outlined.Settings, contentDescription = null) },
                    alwaysShowLabel = Prefs.labelMode == "always",
                    label = if (Prefs.labelMode == "never") null else ({ Text("Settings", fontWeight = if (tab == 2) FontWeight.Bold else FontWeight.Normal) }))
            }
        }) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                if (tab == 0) HomeScreen(
                    onOpen = { browser = it },
                    onUrl = { clipUrl = null; sheetUrl = it },
                    onSearch = { searching = true },
                    address = address, onAddress = { address = it },
                    updateAvailable = AppUpdate.visible(), onUpdate = { updList = true },
                    clipUrl = clipUrl?.takeIf { !ClipMonitor.isHandled(ctx, it) },
                    onClipShown = { clipUrl?.let { u -> ClipMonitor.markHandled(ctx, u) }; clipUrl = null })
                else if (tab == 1) DownloadsScreen(onSignIn = { loginUrl = it; loginReopen = false; login = true }, onRedownload = { cardInit = CardInit(); sheetUrl = it },
                    onRetry = { d -> cardInit = CardInit(d.option.selector, d.option.audio, d.customName, d.adjust, d.id); sheetUrl = d.url })
                else SettingsScreen(onSignIn = { loginUrl = it; loginReopen = false; login = true })
            }
        }
    }

    AppUpdate.found?.takeIf { AppUpdate.visible() }?.let { r ->
        if (updNotes) AppUpdateNotes(r,
            onIgnore = { AppUpdate.ignore(ctx); updNotes = false; updList = false },
            onCancel = { updNotes = false },
            onUpdate = {
                updNotes = false; updList = false
                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.apkUrl ?: r.pageUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Exception) { Lang.toast(ctx, "No app can open this link", Toast.LENGTH_SHORT).show() }
            })
        else if (updList) AlertDialog(onDismissRequest = { updList = false },
            title = { Text("Update") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("1 update available")
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { updNotes = true }.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center) {
                            Icon(AppIcons.Upgrade, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text("Version ${r.tag} is ready to download", fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("Tap to see changes and install", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                        }
                        IconButton(onClick = { AppUpdate.ignore(ctx); updList = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Ignore", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { updList = false }) { Text("Dismiss") } })
    }

    playlistUrl?.let { pu ->
        PlaylistScreen(pu, onClose = { playlistUrl = null },
            onSignIn = { playlistUrl = null; loginUrl = pu; loginReopen = true; login = true },
            onStart = { list, opt ->
                // the first video of the list ends up at the top of the Downloading list
                list.reversed().forEach { e -> Downloads.start(ctx, e.url, opt, null, false, null, null, e.title, e.thumb) }
                playlistUrl = null; browser = null; tab = 1; address = ""
                Lang.toast(ctx, "${list.size} downloads added", Toast.LENGTH_SHORT).show()
            })
    }
    sheetUrl?.let { u ->
        if (PlaylistLinks.opensPlaylist(ctx, u)) {
            // a playlist link (or, with "Use item URL" Off, a video link with a playlist) opens the playlist screen instead of the format sheet
            LaunchedEffect(u) { sheetUrl = null; playlistUrl = u }
        } else FormatSheet(u,
            onDismiss = { sheetUrl = null },
            onSignIn = { sheetUrl = null; loginUrl = u; loginReopen = true; login = true },
            onPlaylist = { sheetUrl = null; playlistUrl = it },
            again = cardInit,
            onStart = { o, client, name, adj ->
                val ci = cardInit
                ClipMonitor.markHandled(ctx, u); Downloads.start(ctx, u, o, client, false, name, adj, null, null, ci != null)
                ci?.replaceId?.let { rid -> Downloads.items.removeAll { it.id == rid } }      // Patch 95: the failed row is replaced
                sheetUrl = null; browser = null; tab = 1; address = ""
            })
    }
}

@Composable
fun HomeScreen(onOpen: (String) -> Unit, onUrl: (String) -> Unit, onSearch: () -> Unit,
               address: String, onAddress: (String) -> Unit, clipUrl: String?, onClipShown: () -> Unit,
               updateAvailable: Boolean = false, onUpdate: () -> Unit = {}) {
    val ctx = LocalContext.current
    // When a video link was copied, the paste button opens up to "Link you copied", then shrinks back to the icon.
    var pasteExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(clipUrl) {
        if (clipUrl == null) pasteExpanded = false
        else { pasteExpanded = true; delay(4000); pasteExpanded = false; onClipShown() }
    }
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(0xFFEF5350), fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)) {
                        append("YawStar")
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 18.sp)) {
                        append(" U-Tube Downloader")
                    }
                }, modifier = Modifier.weight(1f).padding(top = 8.dp, bottom = 14.dp))   // Patch 24: more room under the title
                // Patch 107: the bell shows only while a new app version is waiting
                if (updateAvailable) IconButton(onClick = onUpdate, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)) {
                    BadgedBox(badge = { Badge() }) { Icon(Icons.Outlined.Notifications, contentDescription = "Update available") }
                }
            }

            // Search bar (Patch 27): tapping it opens the search page with history and "Link you copied"
            Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable { onSearch() }
                .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                if (address.isEmpty()) Text("Search or insert URL", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 16.sp, modifier = Modifier.weight(1f))
                else {
                    // Patch 43: the pasted link is shown here (and fetched), with a clear button
                    Text(address, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onAddress("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Menu") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Paste & fetch") }, onClick = {
                            menu = false
                            val u = ClipMonitor.readUrl(ctx)
                            if (u != null) { ClipMonitor.markHandled(ctx, u); Prefs.addHistory(ctx, u); onAddress(u); onUrl(u) }
                            else Lang.toast(ctx, "No link in clipboard", Toast.LENGTH_SHORT).show()
                        })
                        DropdownMenuItem(text = { Text("Clear search history") }, onClick = {
                            menu = false; Prefs.clearHistory(ctx)
                            Lang.toast(ctx, "Search history cleared", Toast.LENGTH_SHORT).show()
                        })
                        DropdownMenuItem(text = { Text("Copy URLs") }, onClick = {
                            menu = false
                            val urls = Prefs.history(ctx).mapNotNull { Regex("https?://\\S+").find(it)?.value }
                            if (urls.isEmpty()) Lang.toast(ctx, "No URLs in history", Toast.LENGTH_SHORT).show()
                            else {
                                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("URLs", urls.joinToString("\n")))
                                Lang.toast(ctx, "${urls.size} URL(s) copied", Toast.LENGTH_SHORT).show()
                            }
                        })
                    }
                }
            }

            LazyVerticalGrid(GridCells.Fixed(4), verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sites) { s ->
                    Column(Modifier.clickable { onOpen(s.url) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(painterResource(s.logo), contentDescription = s.name,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit)
                        Spacer(Modifier.height(6.dp))
                        Text(s.name, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
        // Paste button (bottom right): takes the copied link and fetches it straight away
        ExtendedFloatingActionButton(
            onClick = {
                val u = ClipMonitor.readUrl(ctx)
                if (u != null) { ClipMonitor.markHandled(ctx, u); Prefs.addHistory(ctx, u); onAddress(u); onUrl(u) }
                else Lang.toast(ctx, "No link in clipboard", Toast.LENGTH_SHORT).show()
            },
            expanded = pasteExpanded,
            icon = { Icon(AppIcons.Paste, contentDescription = "Paste link") },
            text = { Text("Link you copied") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp))
    }
}

/** Patch 104: what the in-app browser remembers while it is open. */
private class BrowserState { var mode = 1; var retries = 0; var ownUa = false }

@Composable
fun BrowserScreen(start: String, onClose: () -> Unit, onDownload: (String) -> Unit) {
    val ctx = LocalContext.current
    var current by remember { mutableStateOf(start) }
    var wv by remember { mutableStateOf<WebView?>(null) }
    var field by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(start)) }
    var focused by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(current) { if (!focused) field = androidx.compose.ui.text.input.TextFieldValue(current) }
    // Patch 103: Facebook shows an empty white page to a browser that looks like Chrome, and works with the WebView's own
    // identity (the same choice as its login page); every other site keeps the Chrome-like identity.
    // Patch 104: the browser type, the same three as the login page of Settings > Account: 0 = the WebView's own identity,
    // 1 = Chrome-like (phone), 2 = desktop site. A page that stays blank is tried again with the next type (twice at most).
    val st = remember { BrowserState() }
    fun applyMode(w: WebView) {
        val d = WebSettings.getDefaultUserAgent(ctx)
        w.settings.userAgentString = when (st.mode) {
            0 -> d
            1 -> chromeMobileUa(d)
            else -> "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36"
        }
        w.settings.useWideViewPort = st.mode != 0        // as before for the Chrome-like / desktop types; the WebView's own type uses the page's phone layout
        w.settings.loadWithOverviewMode = st.mode != 0
    }
    fun setUa(w: WebView, url: String) {
        st.ownUa = !LoginSites.forUrl(url).chromeUa      // Facebook
        // Patch 106: Facebook's phone page stays white in this browser with both phone identities (tested on a phone); its desktop page shows.
        st.mode = if (st.ownUa) 2 else 1
        st.retries = 0
        applyMode(w)
    }
    fun checkBlank(w: WebView) {
        w.evaluateJavascript("(function(){var b=document.body;return b?b.innerText.trim().length+'|'+document.querySelectorAll('input,img,video').length:'none';})()") { r ->
            val blank = r == null || r == "null" || r == "\"none\"" || r == "\"0|0\""
            AppLog.add("BROWSER", "page check mode ${st.mode} -> $r")
            if (blank && st.retries < 2) {
                st.retries++; st.mode = (st.mode + 1) % 3
                applyMode(w)
                AppLog.add("BROWSER", "page is blank -> retry with browser type ${st.mode}")
                w.reload()
            }
        }
    }
    fun go(input: String) {
        val t = input.trim()
        if (t.isEmpty()) return
        val host = Uri.parse(current).host?.lowercase() ?: ""
        val url = when {
            t.startsWith("http://", true) || t.startsWith("https://", true) -> t
            t.contains(' ') || !t.contains('.') ->
                if (host.contains("youtube")) "https://m.youtube.com/results?search_query=" + Uri.encode(t)
                else "https://www.google.com/search?q=" + Uri.encode(t)
            else -> "https://$t"
        }
        wv?.let { setUa(it, url); it.loadUrl(url) }
        focusManager.clearFocus()
    }
    BackHandler { if (wv?.canGoBack() == true) wv?.goBack() else onClose() }
    // Patch 73: stay on a video page for a moment and its formats are read in the background (the Download button then opens at once)
    LaunchedEffect(current) {
        delay(2500)
        if (ClipMonitor.isDownloadPage(current)) Downloads.prefetch(ctx, current)
    }
    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("✕") }
                // Patch 103: a real address bar - type a web address or words to search, then press Go on the keyboard
                androidx.compose.foundation.text.BasicTextField(
                    value = field, onValueChange = { field = it }, singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri),
                    keyboardActions = KeyboardActions(onGo = { go(field.text) }),
                    modifier = Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp)
                        .onFocusChanged {
                            focused = it.isFocused
                            field = if (it.isFocused) field.copy(selection = androidx.compose.ui.text.TextRange(0, field.text.length))
                                    else androidx.compose.ui.text.input.TextFieldValue(current)
                        },
                    decorationBox = { inner -> Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) { inner() } })
                // Patch 105: ⋮ menu like the login page of Settings > Account (Reload / Switch browser type / Copy link / Open in browser)
                Box {
                    TextButton(onClick = { menuOpen = true }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("⋮", fontSize = 20.sp) }
                    androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        // Patch 113: "Use login" moved into this menu (it was a button beside the address bar)
                        androidx.compose.material3.DropdownMenuItem(text = { Text("🍪 Use login") }, onClick = {
                            menuOpen = false
                            val n = Cookies.exportForUrl(ctx, current)
                            val site = LoginSites.forUrl(current)
                            Lang.toast(ctx, when {
                                n == 0 -> "No cookies found - sign in first"
                                site.canDetect && !Cookies.signedIn(ctx, site) -> "Saved $n cookies, but no ${site.name} login was found - sign in first"
                                else -> "Saved $n cookies"
                            }, Toast.LENGTH_LONG).show()
                        })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Reload") },
                            onClick = { menuOpen = false; wv?.reload() })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Switch browser type") }, onClick = {
                            menuOpen = false
                            wv?.let { w ->
                                st.mode = (st.mode + 1) % 3; applyMode(w)
                                Lang.toast(ctx, "Browser type: " + listOf("WebView", "Chrome-like", "Desktop site")[st.mode], Toast.LENGTH_SHORT).show()
                                w.reload()
                            }
                        })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Copy link") }, onClick = {
                            menuOpen = false
                            (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                                .setPrimaryClip(android.content.ClipData.newPlainText("link", current))
                            Lang.toast(ctx, "Link copied", Toast.LENGTH_SHORT).show()
                        })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Open in browser") }, onClick = {
                            menuOpen = false
                            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(current)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            catch (_: Exception) { Lang.toast(ctx, "No browser found", Toast.LENGTH_SHORT).show() }
                        })
                    }
                }
            }
            AndroidView(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(), factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.cacheMode = WebSettings.LOAD_DEFAULT          // Patch 105: the same settings as the login page
                    settings.setGeolocationEnabled(true)
                    settings.safeBrowsingEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    // Google blocks sign-in inside "wv" WebViews; present as a normal mobile browser.
                    setUa(this, start)
                    // Facebook / TikTok need cookies (also third-party ones) to load; otherwise they stay blank.
                    val thisWebView = this
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(thisWebView, true)
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(m: android.webkit.ConsoleMessage?): Boolean {
                            if (m != null && m.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR)
                                AppLog.add("BROWSER", "page script error: " + m.message().take(160) + " @" + (m.sourceId() ?: "").takeLast(60) + ":" + m.lineNumber())
                            return super.onConsoleMessage(m)
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            AppLog.add("BROWSER", "loading " + (url ?: "").take(120) + " (type ${st.mode})")
                        }
                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                            if (request?.isForMainFrame == true)
                                AppLog.add("BROWSER", "error ${error?.errorCode} ${error?.description} @ " + (request.url?.toString() ?: "").take(120))
                        }
                        override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, resp: android.webkit.WebResourceResponse?) {
                            if (request?.isForMainFrame == true)
                                AppLog.add("BROWSER", "HTTP ${resp?.statusCode} @ " + (request.url?.toString() ?: "").take(120))
                        }
                        override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                            AppLog.add("BROWSER", "the page's render process stopped (crash = ${detail?.didCrash()})")
                            return true
                        }
                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            url?.let { current = it }
                        }
                        override fun onPageFinished(view: WebView?, url: String?) {
                            CookieManager.getInstance().flush()
                            // Patch 104: a page of Facebook / Instagram ... that finished but shows nothing is tried with the next browser type
                            val host = Uri.parse(url ?: "").host?.lowercase() ?: ""
                            if (view != null && host.isNotEmpty() && !host.contains("youtube") && !host.contains("google"))
                                view.postDelayed({ checkBlank(view) }, 2500)
                        }
                        // Sites like TikTok / Facebook try to open their own app (snssdk1180://, fb://, intent://...).
                        // A WebView can't open those and shows "ERR_UNKNOWN_URL_SCHEME", so stay in the page instead.
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val url = request?.url?.toString() ?: return false
                            if (blockAppLink(view, url)) return true
                            // Patch 103: going to / leaving Facebook (a link, a redirect) changes the browser identity, then the page is loaded again
                            if (view != null && (url.startsWith("http://") || url.startsWith("https://")) &&
                                (!LoginSites.forUrl(url).chromeUa) != st.ownUa) { setUa(view, url); view.loadUrl(url); return true }
                            return false
                        }
                    }
                    loadUrl(start); wv = this
                }
            })
        }
        // Patch 65: the Download button appears only on a page that has something to download (not on youtube.com's home page)
        if (ClipMonitor.isDownloadPage(current))
            ExtendedFloatingActionButton(
                onClick = { onDownload(current) },
                icon = { Icon(AppIcons.DownloadFilled, contentDescription = null, modifier = Modifier.size(24.dp)) },
                text = { Text("Download", fontSize = 16.sp, fontWeight = FontWeight.Medium) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp))
    }
}

/**
 * Returns true when [url] is an "open the app" link (snssdk1180://, fb://, intent://, market:// ...) that the
 * in-app browser must not load. For intent:// links the web fallback address is opened instead when there is one.
 */
internal fun blockAppLink(view: WebView?, url: String): Boolean {
    val scheme = Uri.parse(url).scheme?.lowercase() ?: return false
    if (scheme in setOf("http", "https", "about", "data", "blob", "javascript")) return false
    AppLog.add("BROWSER", "blocked app link: " + url.take(120))
    if (scheme == "intent") {
        try {
            val i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            val fallback = i.getStringExtra("browser_fallback_url")
            val data = i.data?.toString()
            when {
                fallback != null && (fallback.startsWith("http://") || fallback.startsWith("https://")) -> view?.loadUrl(fallback)
                data != null && (data.startsWith("http://") || data.startsWith("https://")) -> view?.loadUrl(data)
            }
        } catch (_: Exception) { }
    }
    return true
}

/** Patch 102: the Downloads tab icon, with the number of downloads that are running or waiting. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DownloadsTabIcon(selected: Boolean) {
    val count = Downloads.items.count { it.running }
    androidx.compose.material3.BadgedBox(badge = { if (count > 0) androidx.compose.material3.Badge { Text("$count") } }) {
        Icon(if (selected) AppIcons.DownloadFilled else AppIcons.DownloadOutlined, contentDescription = null)
    }
}

/** Patch 107: "What's Changed": the release notes of GitHub (plain text: # headings bold, - items as bullets), Ignore / Cancel / Update. */
@Composable
private fun AppUpdateNotes(r: AppUpdate.Result, onIgnore: () -> Unit, onCancel: () -> Unit, onUpdate: () -> Unit) {
    AlertDialog(onDismissRequest = onCancel,
        icon = null,
        title = { Text(r.tag) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("What's Changed", fontSize = 22.sp, fontWeight = FontWeight.Medium)
                HorizontalDivider()
                val lines = r.notes.lines().map { it.trimEnd() }
                if (lines.all { it.isBlank() }) Text("No release notes were written for this version.", fontSize = 14.sp)
                for (l in lines) {
                    val t = l.trim()
                    when {
                        t.isEmpty() -> Spacer(Modifier.height(2.dp))
                        t.startsWith("#") -> Text(t.trimStart('#').trim().replace("**", ""), fontSize = 17.sp, fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 6.dp))
                        t.startsWith("- ") || t.startsWith("* ") -> Text("\u2022 " + t.drop(2).replace("**", ""), fontSize = 14.sp)
                        else -> Text(t.replace("**", ""), fontSize = 14.sp)
                    }
                }
                if (r.apkName != null) Text("File: ${r.apkName} (${android.text.format.Formatter.formatShortFileSize(LocalContext.current, r.apkSize)})",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = onUpdate) { Text("Update") } },
        dismissButton = {
            Row {
                TextButton(onClick = onIgnore) { Text("Ignore") }
                TextButton(onClick = onCancel) { Text("Cancel") }
            }
        })
}
