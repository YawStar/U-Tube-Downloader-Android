package com.yawstar.utubedownloader

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

/**
 * Website sign-in in a screen of its own, built the way does it (WebViewActivity): ordinary Android views and a
 * plain WebView - not a WebView inside Compose. RESULT_OK = the login was found and its cookies were saved for yt-dlp.
 * Started from MainActivity with the extra "url" (the link that needs the login; null = YouTube).
 */
class WebLoginActivity : ComponentActivity() {
    private lateinit var site: LoginSite
    private lateinit var web: WebView
    private lateinit var titleView: TextView
    private lateinit var bar: ProgressBar
    private lateinit var errorBox: LinearLayout
    private lateinit var errorText: TextView
    private var mode = 0            // 0 = phone (the WebView's own user agent), 1 = Chrome, 2 = desktop site
    private var retries = 0         // automatic retries used for a blank page
    private var saved = false
    private val modeNames = listOf("Phone", "Chrome", "Desktop")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        site = LoginSites.forUrl(intent.getStringExtra("url"))
        mode = if (site.chromeUa) 1 else 0
        setContentView(buildUi())
        configureWebView()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (web.canGoBack()) web.goBack() else finish() }
        })
        web.post { web.loadUrl(site.loginUrl) }
    }

    /** A 48dp toolbar button with a Material vector icon (coloured like normal text) and the round touch ripple. */
    private fun iconButton(res: Int, desc: String, onClick: (View) -> Unit): ImageView {
        val tv = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)
        return ImageView(this).apply {
            setImageResource(res)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = desc
            if (tv.resourceId != 0) setBackgroundResource(tv.resourceId)
            setOnClickListener { onClick(it) }
        }
    }

    private fun buildUi(): View {
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // toolbar: back, page title, OK (= I have signed in), menu
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        // Patch 45: the same Material arrow as the Account page (it was a thin "←" text character)
        val back = iconButton(R.drawable.ic_arrow_back, "Back") { onBackPressedDispatcher.onBackPressed() }
        titleView = TextView(this).apply {
            text = site.name; textSize = 20f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        }
        val ok = Button(this).apply { text = "✓  OK"; setOnClickListener { onOk() } }
        val more = iconButton(R.drawable.ic_more_vert, "Menu") { showMenu(it) }
        top.addView(back, LinearLayout.LayoutParams(dp(48), dp(56)))
        top.addView(titleView, LinearLayout.LayoutParams(0, wrap, 1f))
        top.addView(ok, LinearLayout.LayoutParams(wrap, dp(44)))
        top.addView(more, LinearLayout.LayoutParams(dp(48), dp(56)))
        root.addView(top, LinearLayout.LayoutParams(match, dp(56)))

        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; visibility = View.INVISIBLE
        }
        root.addView(bar, LinearLayout.LayoutParams(match, dp(3)))

        // page + (hidden) error message
        val frame = FrameLayout(this)
        web = WebView(this)
        frame.addView(web, FrameLayout.LayoutParams(match, match))
        errorText = TextView(this).apply { gravity = Gravity.CENTER; textSize = 15f }
        val retry = Button(this).apply { text = "Try again"; setOnClickListener { hideError(); web.reload() } }
        val bg = TypedValue().also { theme.resolveAttribute(android.R.attr.colorBackground, it, true) }
        errorBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(bg.data)
            visibility = View.GONE
            addView(errorText, LinearLayout.LayoutParams(match, wrap))
            addView(retry, LinearLayout.LayoutParams(wrap, wrap))
        }
        frame.addView(errorBox, FrameLayout.LayoutParams(match, match))
        root.addView(frame, LinearLayout.LayoutParams(match, 0, 1f))
        return root
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        // the same settings uses
        web.settings.apply {
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            setGeolocationEnabled(true)
            safeBrowsingEnabled = true
        }
        applyMode()
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(web, true)

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                bar.progress = newProgress
                bar.visibility = if (newProgress in 1..99) View.VISIBLE else View.INVISIBLE
            }
            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) titleView.text = title
            }
        }
        web.webViewClient = object : WebViewClient() {
            // "Open the app" links (fb://, intent://, snssdk...) cannot work here: stay in the page
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url?.toString() ?: return false
                return blockAppLink(view, u)
            }
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                hideError()
                AppLog.add("LOGIN", "loading " + (url ?: "").take(120))
            }
            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    showError("Could not load the page: ${error?.description ?: "unknown error"}")
                    AppLog.add("LOGIN", "error ${error?.errorCode} ${error?.description} @ " + (request.url?.toString() ?: "").take(120))
                }
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                CookieManager.getInstance().flush()
                val host = Uri.parse(url ?: "").host ?: ""
                val onSite = site.hosts.any { host == it || host.endsWith(".$it") }
                if (onSite) web.postDelayed({ checkBlank() }, 2500)
                if (!onSite) return
                // Patch 86: only the cookie NAMES go to the Log (never the values)
                val names = Cookies.cookieNames(CookieManager.getInstance().getCookie(site.cookieSites[0].first))
                AppLog.add("LOGIN", "cookies of ${site.name}: " + names.sorted().joinToString(", ").take(300) + " | login found: ${site.loggedIn(names)}")
                if (saved || !site.canDetect) return
                // a security / verification step is still open: wait for the user to finish it
                if (Regex("checkpoint|two_step|two-step|login_approval|login/identify|recover|confirmemail|/challenge|auth_platform", RegexOption.IGNORE_CASE)
                        .containsMatchIn(url ?: "")) return
                if (site.loggedIn(names) && saveCookies()) done()
            }
        }
    }

    private fun applyMode() {
        val d = WebSettings.getDefaultUserAgent(this)
        web.settings.userAgentString = when (mode) {
            0 -> d
            1 -> chromeMobileUa(d)
            else -> "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36"
        }
        // wide viewport / overview only for the desktop site
        web.settings.useWideViewPort = mode == 2
        web.settings.loadWithOverviewMode = mode == 2
    }

    /** A page that finished loading but shows nothing: retry with the next browser type (twice at most), then say so. */
    private fun checkBlank() {
        if (isFinishing || isDestroyed) return
        web.evaluateJavascript("(function(){var b=document.body;return b?b.innerText.trim().length+'|'+document.querySelectorAll('input').length:'none';})()") { r ->
            val blank = r == null || r == "null" || r == "\"none\"" || r == "\"0|0\""
            AppLog.add("LOGIN", "page check ${modeNames[mode]} -> $r")
            if (blank) {
                if (retries < 2 && site !== LoginSites.youtube) {
                    retries++; mode = (mode + 1) % 3
                    applyMode()
                    AppLog.add("LOGIN", "page is blank -> retry as ${modeNames[mode]}")
                    web.reload()
                } else {
                    showError("The page stayed blank. Try ⋮ > Switch browser type, or use Settings > Account > Import cookies.txt.")
                }
            }
        }
    }

    private fun showError(msg: String) { errorText.text = msg; errorBox.visibility = View.VISIBLE }
    private fun hideError() { errorBox.visibility = View.GONE }

    private fun saveCookies(): Boolean {
        val n = Cookies.exportSite(this, site.cookieSites)
        if (n > 0) { saved = true; Lang.toast(this, "Signed in to ${site.name} ✓", Toast.LENGTH_LONG).show() }
        else Lang.toast(this, "No login found - sign in first", Toast.LENGTH_LONG).show()
        return n > 0
    }

    private fun done() { setResult(RESULT_OK); finish() }
    private var okTaps = 0
    private fun onOk() {
        val names = Cookies.cookieNames(CookieManager.getInstance().getCookie(site.cookieSites[0].first))
        // Patch 86: OK before the login is finished used to say "Signed in" because the login page itself leaves cookies
        if (site.canDetect && !site.loggedIn(names) && okTaps++ == 0) {
            Lang.toast(this, "Not signed in to ${site.name} yet. Finish the login in the page first (if ${site.name} blocked it, confirm it " +
                "from another device or turn VPN off), then tap OK. Tap OK again to save the cookies anyway.", Toast.LENGTH_LONG).show()
            return
        }
        if (saveCookies()) done()
    }

    private fun showMenu(anchor: View) {
        val m = PopupMenu(this, anchor)
        m.menu.add(0, 1, 0, "Reload")
        m.menu.add(0, 2, 1, "Switch browser type")
        m.menu.add(0, 3, 2, "Copy link")
        m.menu.add(0, 4, 3, "Open in browser")
        m.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> { hideError(); web.reload() }
                2 -> {
                    hideError(); mode = (mode + 1) % 3; applyMode()
                    Lang.toast(this, "Browser type: ${modeNames[mode]}", Toast.LENGTH_SHORT).show()
                    web.reload()
                }
                3 -> {
                    web.url?.let { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", it)) }
                    Lang.toast(this, "Link copied", Toast.LENGTH_SHORT).show()
                }
                4 -> try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web.url ?: site.loginUrl))) }
                     catch (_: Exception) { Lang.toast(this, "No browser found", Toast.LENGTH_SHORT).show() }
            }
            true
        }
        m.show()
    }

    override fun onDestroy() {
        CookieManager.getInstance().flush()
        (web.parent as? ViewGroup)?.removeView(web)
        web.destroy()
        super.onDestroy()
    }
}
