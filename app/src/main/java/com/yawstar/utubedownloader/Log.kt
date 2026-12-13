package com.yawstar.utubedownloader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** In-app log: shows exactly which yt-dlp command was used for every fetch / download. */
object AppLog {
    val lines = mutableStateListOf<String>()
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val main = Handler(Looper.getMainLooper())

    fun add(tag: String, msg: String) {
        val line = "${fmt.format(Date())} [$tag] $msg"
        main.post {
            lines.add(line)
            while (lines.size > 400) lines.removeAt(0)
        }
    }

    fun clear() { main.post { lines.clear() } }
}

@Composable
fun LogScreen(onBack: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    if (onBack != null) BackHandler { onBack() }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text("Log", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("YawStar log", AppLog.lines.joinToString("\n")))
                Toast.makeText(ctx, "Log copied", Toast.LENGTH_SHORT).show()
            }) { Text("Copy all") }
            TextButton(onClick = { AppLog.clear() }) { Text("Clear") }
        }
        Text("Newest first. Shows the yt-dlp options used for each fetch/download.", fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
            items(AppLog.lines.asReversed()) { l ->
                Text(l, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}
