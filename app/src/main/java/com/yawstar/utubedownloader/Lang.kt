package com.yawstar.utubedownloader

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import org.json.JSONObject

/**
 * Patch 79: app language (Settings > General > Language). English is the default and is what the code is written in.
 *
 * Every other language is one file, assets/lang/<code>.json, that maps the English text to the translated text:
 *   "Settings": "ဆက်တင်များ"
 *   "{} seconds": "{} စက္ကန့်"          ({} = a part that changes; {1} {2} ... may be used to put the parts in another order)
 * To add a language: add the file and one line to [languages]. The text shown on the screen goes through [tr] (see the Text
 * function at the bottom of this file, which replaces the Material Text for the whole app), and Toasts go through [toast].
 * A text that has no entry in the file is simply shown in English.
 */
object Lang {
    /** code to the name written in that language itself (never translated). */
    val languages = listOf("en" to "English", "my" to "မြန်မာ")

    /** The language in use. A Compose state: every Text on the screen changes as soon as it is set. */
    var code by mutableStateOf("en")
        private set

    private class Pat(val re: Regex, val out: String, val weight: Int)

    private var exact = HashMap<String, String>()
    private var pats = emptyList<Pat>()
    private val memo = HashMap<String, String>()
    private val param = Regex("\\{(\\d*)\\}")

    fun load(ctx: Context) {
        val app = ctx.applicationContext
        val sp = app.getSharedPreferences("yawstar", Context.MODE_PRIVATE)
        val stored: String? = sp.getString("language", null)
        val c: String
        if (stored == null) {   // Patch 80: first run -> follow the phone language when we have it, else English
            val sys: String = java.util.Locale.getDefault().language ?: "en"
            c = if (languages.any { it.first == sys }) sys else "en"
            sp.edit().putString("language", c).apply()
        } else {
            c = stored
        }
        apply(app, if (languages.any { it.first == c }) c else "en")
    }

    fun set(ctx: Context, c: String) {
        val app = ctx.applicationContext
        app.getSharedPreferences("yawstar", Context.MODE_PRIVATE).edit().putString("language", c).apply()
        apply(app, c)
    }

    private fun apply(app: Context, c: String) {
        val e = HashMap<String, String>()
        val p = ArrayList<Pat>()
        if (c != "en") try {
            val json = JSONObject(app.assets.open("lang/$c.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            for (k in json.keys()) {
                val v = json.optString(k)
                if (v.isBlank()) continue
                if (k.contains("{}")) {
                    val re = Regex("^" + k.split("{}").joinToString("(.+?)") { Regex.escape(it) } + "$", RegexOption.DOT_MATCHES_ALL)
                    p.add(Pat(re, v, k.replace("{}", "").length))
                } else e[k] = v
            }
        } catch (ex: Exception) {
            AppLog.add("I18N", "could not load language $c: ${ex.message}")
        }
        p.sortByDescending { it.weight }            // the most specific text first
        synchronized(memo) { memo.clear() }
        exact = e; pats = p
        code = if (e.isEmpty() && p.isEmpty()) "en" else c      // a missing / broken file keeps the app in English
    }

    /** English text in, text in the chosen language out (the same text when there is no translation). */
    fun tr(s: String): String {
        if (code == "en" || s.isEmpty()) return s
        exact[s]?.let { return it }
        synchronized(memo) { memo[s]?.let { return it } }
        val r = translate(s, 0)
        synchronized(memo) { if (memo.size > 3000) memo.clear(); memo[s] = r }
        return r
    }

    private fun translate(s: String, depth: Int): String {
        exact[s]?.let { return it }
        for (p in pats) {
            val m = p.re.matchEntire(s) ?: continue
            // the changing parts may be text too ("Failed: <reason>"): translate them when they have an entry
            val g = m.groupValues.drop(1).map { if (depth < 2) translate(it, depth + 1) else it }
            var i = 0
            return p.out.replace(param) { mm ->
                val n = mm.groupValues[1]
                (if (n.isEmpty()) g.getOrNull(i++) else g.getOrNull(n.toInt() - 1)) ?: ""
            }
        }
        if (depth < 2) for (sep in listOf("\n\n", "\n", " • ", " · ", " | ")) {
            if (!s.contains(sep)) continue
            val parts = s.split(sep)
            val t = parts.map { translate(it, depth + 1) }
            if (t != parts) return t.joinToString(sep)
        }
        return s
    }

    /** Toast.makeText that translates the message. */
    fun toast(ctx: Context, text: CharSequence?, duration: Int): Toast = Toast.makeText(ctx, tr(text?.toString() ?: ""), duration)
}

/**
 * Replaces androidx.compose.material3.Text for the whole app (a function of this package wins over a star import), so every
 * text that is written in the code in English is shown in the chosen language. Burmese letters stack above and below the line,
 * so a fixed line height is made a little taller in that language.
 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    val tall = Lang.code == "my"
    val base = if (lineHeight.isSpecified) lineHeight else style.lineHeight
    androidx.compose.material3.Text(
        text = Lang.tr(text), modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
        fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing, textDecoration = textDecoration,
        textAlign = textAlign, lineHeight = if (tall && base.isSpecified) base * 1.3f else lineHeight, overflow = overflow,
        softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout, style = style)
}
