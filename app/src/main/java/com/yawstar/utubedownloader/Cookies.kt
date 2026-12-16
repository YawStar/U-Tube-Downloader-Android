package com.yawstar.utubedownloader

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** Netscape-format cookies.txt used by yt-dlp (--cookies). */
object Cookies {
    var loaded by mutableStateOf(false)

    fun file(ctx: Context) = File(ctx.filesDir, "cookies.txt")
    fun refresh(ctx: Context) { loaded = file(ctx).exists() }

    fun clear(ctx: Context) { file(ctx).delete(); refresh(ctx) }

    fun signOut(ctx: Context) {
        clear(ctx)
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    /** Import a cookies.txt picked by the user (exported from a desktop browser). */
    fun import(ctx: Context, uri: Uri): Boolean {
        val text = try {
            ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
        } catch (e: Exception) { null } ?: return false
        if (!text.lines().any { it.split("\t").size >= 7 }) return false
        file(ctx).writeText(text); refresh(ctx); return true
    }

    /** True when cookies.txt holds cookies for [domain] (e.g. "facebook.com"). */
    fun has(ctx: Context, domain: String): Boolean = try {
        file(ctx).takeIf { it.exists() }?.readLines()?.any { cookieDomain(it)?.let { d -> d == domain || d.endsWith(".$domain") } == true } == true
    } catch (_: Exception) { false }

    /** Patch 86: the cookie names (not the values) of a "name=value; name=value" header. */
    fun cookieNames(header: String?): Set<String> =
        (header ?: "").split(";").map { it.trim().substringBefore('=').trim() }.filter { it.isNotEmpty() }.toSet()

    /**
     * Patch 86: true when cookies.txt holds the LOGIN cookies of [site] (e.g. Facebook: c_user and xs). Any cookie of the website
     * is not enough: a visit to the login page already leaves cookies behind, also when the login was refused.
     */
    fun signedIn(ctx: Context, site: LoginSite): Boolean = try {
        val doms = site.cookieSites.map { it.second.trimStart('.').lowercase() }
        val names = HashSet<String>()
        file(ctx).takeIf { it.exists() }?.readLines()?.forEach { l ->
            val d = cookieDomain(l)
            if (d != null && doms.any { r -> d == r || d.endsWith(".$r") }) names.add(l.split("\t")[5])
        }
        if (site.canDetect) site.loggedIn(names) else names.isNotEmpty()
    } catch (_: Exception) { false }

    private fun cookieDomain(line: String): String? {
        if (line.isBlank() || (line.startsWith("#") && !line.startsWith("#HttpOnly_"))) return null
        val parts = line.split("\t")
        if (parts.size < 7) return null
        return parts[0].removePrefix("#HttpOnly_").trimStart('.').lowercase()
    }

    /**
     * Takes the cookies of one website from the in-app browser and merges them into cookies.txt: the cookies of the same
     * website are replaced, the ones of other websites stay. [sites] = (page address, cookie domain). Returns how many were saved.
     */
    fun exportSite(ctx: Context, sites: List<Pair<String, String>>): Int {
        val cm = CookieManager.getInstance(); cm.flush()
        val exp = System.currentTimeMillis() / 1000 + 365L * 24 * 3600
        val fresh = StringBuilder()
        var n = 0
        for ((url, domain) in sites) {
            cm.getCookie(url)?.split(";")?.forEach { p ->
                val kv = p.trim(); val i = kv.indexOf('=')
                if (i > 0) { fresh.append("$domain\tTRUE\t/\tTRUE\t$exp\t${kv.substring(0, i)}\t${kv.substring(i + 1)}\n"); n++ }
            }
        }
        if (n == 0) return 0
        val replaced = sites.map { it.second.trimStart('.').lowercase() }
        val keep = try {
            file(ctx).takeIf { it.exists() }?.readLines()?.filter { l ->
                val d = cookieDomain(l) ?: return@filter false
                replaced.none { r -> d == r || d.endsWith(".$r") }
            } ?: emptyList()
        } catch (_: Exception) { emptyList() }
        file(ctx).writeText("# Netscape HTTP Cookie File\n" + keep.joinToString("") { it + "\n" } + fresh)
        refresh(ctx)
        return n
    }

    /** Export the in-app browser's logged-in cookies for the website at [url] (YouTube when [url] is null). */
    fun exportForUrl(ctx: Context, url: String?): Int = exportSite(ctx, LoginSites.forUrl(url).cookieSites)

    fun exportFromWebView(ctx: Context): Int = exportForUrl(ctx, null)
}
