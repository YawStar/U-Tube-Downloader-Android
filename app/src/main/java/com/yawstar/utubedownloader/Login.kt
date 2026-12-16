package com.yawstar.utubedownloader

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * A website the app can sign in to. [cookieSites] = (page address, cookie domain) saved into cookies.txt for yt-dlp;
 * [doneCookies] = names of the cookies that show the user is logged in (empty = the user taps "Done" themselves).
 */
class LoginSite(
    val name: String, val loginUrl: String, val cookieSites: List<Pair<String, String>>,
    val hosts: List<String>, val doneCookies: List<String>,
    /** true = the page sees a normal Chrome browser (Google refuses WebViews); false = the WebView's own user agent (Facebook shows its simple login page only then). */
    val chromeUa: Boolean = true,
    /** Patch 86: cookies that must ALL be there as well (Facebook needs "xs" next to "c_user"; yt-dlp cannot use the login without it). */
    val mustHave: List<String> = emptyList()
) {
    /** true when the app can tell by the cookies that the login is finished. */
    val canDetect: Boolean get() = doneCookies.isNotEmpty()
    /** [names] = the names (never the values) of the cookies of this website. */
    fun loggedIn(names: Set<String>): Boolean = (doneCookies.isEmpty() || doneCookies.any { it in names }) && mustHave.all { it in names }
}

object LoginSites {
    val youtube = LoginSite("YouTube", "https://accounts.google.com/ServiceLogin?service=youtube&continue=" + Uri.encode("https://m.youtube.com/"),
        listOf("https://www.youtube.com" to ".youtube.com", "https://www.google.com" to ".google.com"),
        listOf("youtube.com", "youtu.be"), listOf("SAPISID", "__Secure-3PSID"))
    val facebook = LoginSite("Facebook", "https://www.facebook.com/",
        listOf("https://www.facebook.com" to ".facebook.com"), listOf("facebook.com", "fb.watch", "fb.com"), listOf("c_user"), chromeUa = false, mustHave = listOf("xs"))
    val instagram = LoginSite("Instagram", "https://www.instagram.com/accounts/login/",
        listOf("https://www.instagram.com" to ".instagram.com"), listOf("instagram.com"), listOf("sessionid"))
    val tiktok = LoginSite("TikTok", "https://www.tiktok.com/login",
        listOf("https://www.tiktok.com" to ".tiktok.com"), listOf("tiktok.com"), listOf("sessionid", "sid_tt"))
    val x = LoginSite("X (Twitter)", "https://x.com/i/flow/login",
        listOf("https://x.com" to ".x.com", "https://twitter.com" to ".twitter.com"), listOf("x.com", "twitter.com"), listOf("auth_token"))

    /** Sites that have their own row in Settings > Account. */
    val all = listOf(youtube, facebook, instagram, tiktok, x)

    private fun matches(host: String, h: String) = host == h || host.endsWith(".$h")

    /** The login page that belongs to the link: Facebook link -> Facebook login, TikTok -> TikTok, ... (YouTube when unknown / null). */
    fun forUrl(url: String?): LoginSite {
        val host = Uri.parse(url ?: "").host?.lowercase() ?: return youtube
        all.firstOrNull { s -> s.hosts.any { matches(host, it) } }?.let { return it }
        val base = host.removePrefix("www.").removePrefix("m.").removePrefix("mobile.")
        return LoginSite(base, "https://$host/", listOf("https://$base" to ".$base"), listOf(base), emptyList())
    }
}

/**
 * The user agent Chrome for Android sends ("Mozilla/5.0 (Linux; Android 10; K) ... Chrome/NN.0.0.0 Mobile Safari/537.36").
 * A WebView's own user agent ("; wv", "Version/4.0", "Build/...") makes Google and Facebook show a blank or refusal page.
 */
internal fun chromeMobileUa(webViewUa: String): String {
    val major = Regex("Chrome/(\\d+)").find(webViewUa)?.groupValues?.get(1) ?: "120"
    return "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Mobile Safari/537.36"
}
