package com.yawstar.utubedownloader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Small building blocks for the YTDLnis-style Settings pages (Patch 25). */

@Composable
fun PrefHeader(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp))
}

@Composable
fun PrefRow(
    title: String, summary: String? = null, icon: ImageVector? = null,
    onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp)
            if (!summary.isNullOrEmpty()) Text(summary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
    }
}

@Composable
fun PrefSwitch(title: String, summary: String?, checked: Boolean, icon: ImageVector? = null, onChange: (Boolean) -> Unit) {
    PrefRow(title, summary, icon, onClick = { onChange(!checked) },
        trailing = { Switch(checked = checked, onCheckedChange = onChange) })
}

/** A settings page with a back arrow and a scrolling body. */
@Composable
fun SubPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), content = content)
    }
}

@Composable
fun <T> RadioDialog(
    title: String, options: List<Pair<T, String>>, selected: T,
    onSelect: (T) -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (value, label) ->
                    Row(Modifier.fillMaxWidth().clickable { onSelect(value); onDismiss() }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value); onDismiss() })
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun TextDialog(
    title: String, description: String, initial: String, placeholder: String,
    onSave: (String) -> Unit, onDismiss: () -> Unit
) {
    var t by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column {
                Text(description, fontSize = 13.sp)
                OutlinedTextField(value = t, onValueChange = { t = it }, placeholder = { Text(placeholder) },
                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(t); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

/** Folder chooser: a location (Download / Movies / ...) plus a folder name, with a live preview of the final path. */
@Composable
fun FolderDialog(
    title: String, bases: List<String>, base: String, name: String,
    onSave: (String, String) -> Unit, onDismiss: () -> Unit
) {
    var b by remember { mutableStateOf(base) }
    var n by remember { mutableStateOf(name) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Location", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                bases.forEach { opt ->
                    Row(Modifier.fillMaxWidth().clickable { b = opt }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = b == opt, onClick = { b = opt })
                        Spacer(Modifier.width(8.dp))
                        Text(opt)
                    }
                }
                OutlinedTextField(value = n, onValueChange = { n = it }, label = { Text("Folder name") },
                    singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Text("Files are saved in:  " + Prefs.relPath(b, Prefs.cleanName(n)), fontSize = 13.sp,
                    modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(b, n); onDismiss() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
