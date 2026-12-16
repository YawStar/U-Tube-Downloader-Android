package com.yawstar.utubedownloader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.delay

private val engines = listOf("youtube" to "YouTube", "google" to "Google", "duckduckgo" to "DuckDuckGo", "bing" to "Bing")

private fun findUrl(s: String): String? = Regex("https?://\\S+").find(s)?.value

/**
 * Search page (Patch 27): opens when the Home search bar is tapped.
 * Shows "Link you copied" (tap = paste + fetch) and the search history (tap = run it, arrow = put it in the box).
 */
@Composable
fun SearchScreen(onClose: () -> Unit, onOpen: (String) -> Unit, onUrl: (String) -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var engine by remember { mutableStateOf(Prefs.searchEngine(ctx)) }
    var history by remember { mutableStateOf(Prefs.history(ctx)) }
    var copied by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }       // Patch 77: history entry waiting for "Deleting ...?" OK
    val haptic = LocalHapticFeedback.current
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler { onClose() }
    LaunchedEffect(Unit) {
        delay(150)
        focus.requestFocus(); keyboard?.show()
        delay(200)                      // the clipboard can only be read once the window has focus
        copied = ClipMonitor.readUrl(ctx)
    }

    fun run(q: String) {
        val t = q.trim(); if (t.isEmpty()) return
        Prefs.addHistory(ctx, t)
        history = Prefs.history(ctx)
        val u = findUrl(t)
        onClose()
        if (u != null) { ClipMonitor.markHandled(ctx, u); onUrl(u) } else onOpen(Prefs.searchUrl(ctx, t))
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            TextField(value = text, onValueChange = { text = it },
                placeholder = { Text("Search or insert URL") }, singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { run(text) }),
                trailingIcon = {
                    if (text.isNotEmpty()) IconButton(onClick = { text = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear")
                    }
                },
                modifier = Modifier.weight(1f).focusRequester(focus))
        }
        // which site the text search uses (same choice as Settings > General > Preferred search engine)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            engines.forEach { (key, label) ->
                FilterChip(selected = engine == key, onClick = { engine = key; Prefs.setSearchEngine(ctx, key) },
                    label = { Text(label) },
                    leadingIcon = if (engine == key) ({ Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }) else null)
            }
        }
        val q = text.trim()
        val shown = history.filter { q.isEmpty() || it.contains(q, ignoreCase = true) }
        LazyColumn(Modifier.fillMaxSize()) {
            copied?.let { u ->
                item {
                    SearchRow(AppIcons.Paste, "Link you copied", u, onClick = { run(u) }) {
                        IconButton(onClick = { text = u }) { Icon(Icons.Filled.Add, contentDescription = "Insert") }
                    }
                }
            }
            items(shown) { h ->
                SearchRow(AppIcons.History, h, null, onClick = { run(h) },
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); deleting = h }) {
                    IconButton(onClick = { text = h }) { Icon(AppIcons.NorthWest, contentDescription = "Use") }
                }
            }
        }
    }

    // Patch 77: long-press on a history row asks "Deleting ..." and OK removes it from the history
    deleting?.let { h ->
        AlertDialog(onDismissRequest = { deleting = null },
            text = { Text("Deleting \"$h\"", maxLines = 4, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = { Prefs.removeHistory(ctx, h); history = Prefs.history(ctx); deleting = null }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit,
                      onLongClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(title, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}
