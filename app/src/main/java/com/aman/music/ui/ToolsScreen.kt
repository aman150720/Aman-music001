package com.aman.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aman.music.ToolsViewModel
import com.aman.music.data.Backup
import com.aman.music.data.Song
import com.aman.music.ui.theme.Muted
import com.aman.music.ui.theme.Purple
import java.text.DateFormat
import java.util.Date

@Composable
private fun ToolCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium); content()
        }
    }
}

@Composable
private fun Option(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, null); Spacer(Modifier.width(8.dp)); Text(label)
    }
}

@Composable
fun ToolsScreen(
    tools: ToolsViewModel, onBack: () -> Unit, onExport: () -> Unit, onRestore: () -> Unit,
    onRelinkOne: (Song) -> Unit, onRelinkFolder: () -> Unit
) {
    val missing by tools.missing.collectAsState()
    val busy by tools.busy.collectAsState()
    val status by tools.status.collectAsState()
    val opt by tools.options.collectAsState()
    val preview by tools.preview.collectAsState()
    val report by tools.report.collectAsState()

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
                Text("Library tools", style = MaterialTheme.typography.titleLarge)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Purple)
            status?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = Purple) }
        }
        item {
            ToolCard("Backup and restore") {
                Text("Saves your playlists, favorites and song details to a JSON file you choose. It never contains music files and is never uploaded.", color = Muted)
                Option("Library details (title, artist, album, play counts)", opt.library) { tools.setOptions(opt.copy(library = it)) }
                Option("Favorites", opt.favorites) { tools.setOptions(opt.copy(favorites = it)) }
                Option("Playlists", opt.playlists) { tools.setOptions(opt.copy(playlists = it)) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onExport, enabled = !busy && (opt.library || opt.favorites || opt.playlists)) { Text("Save backup") }
                    OutlinedButton(onRestore, enabled = !busy) { Text("Restore backup") }
                }
                Text(
                    "Moving to another phone? Saved file locations usually stop working there. Restored songs that can’t be found are kept " +
                        "but marked “file missing”. Copy your music to the new phone, then use Relink below. Nothing is deleted.",
                    color = Muted, style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        item {
            ToolCard("Library health") {
                Text("Check that every song’s file can still be found, or re-read tags (fills in album artist for older imports).", color = Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ tools.checkFiles() }, enabled = !busy) { Text("Check files") }
                    OutlinedButton({ tools.refreshTags() }, enabled = !busy) { Text("Refresh tags") }
                }
            }
        }
        item {
            ToolCard("Missing files (${missing.size})") {
                Text(
                    if (missing.isEmpty()) "Every song in your library was found." else
                        "These songs keep their favorites, play counts and playlists. Relink points them at a file on this phone.",
                    color = Muted
                )
                if (missing.isNotEmpty()) OutlinedButton(onRelinkFolder, enabled = !busy) { Text("Relink from a folder") }
            }
        }
        items(missing, key = { it.id }) { s ->
            ListItem(
                headlineContent = { Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = { Text(s.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted) },
                trailingContent = { TextButton({ onRelinkOne(s) }, enabled = !busy) { Text("Relink", color = Purple) } },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
    }

    preview?.let { p ->
        val date = if (p.parsed.createdAt > 0) DateFormat.getDateTimeInstance().format(Date(p.parsed.createdAt)) else "unknown date"
        AlertDialog(
            onDismissRequest = tools::dismissPreview, title = { Text("Restore this backup?") },
            text = {
                Text(
                    "Made $date\n• ${plural(p.parsed.songs.size, "song")}, ${plural(p.parsed.playlists.size, "playlist")}\n" +
                        "• ${p.matched} already match your library\n• ${p.toAddMissing} will be added marked “file missing”\n\n" +
                        "Existing songs and playlists are kept and duplicates are skipped. No music file is touched."
                )
            },
            confirmButton = { TextButton(tools::confirmRestore) { Text("Restore") } },
            dismissButton = { TextButton(tools::dismissPreview) { Text("Cancel") } }
        )
    }
    report?.let { r ->
        AlertDialog(
            onDismissRequest = tools::dismissReport, title = { Text("Restore finished") },
            text = {
                Text(
                    "• ${r.matched} songs matched, ${r.addedMissing} added as missing\n• ${r.duplicatesInBackup} duplicate entries in the backup ignored\n" +
                        "• ${r.favorites} favorites restored\n• Playlists: ${r.playlistsCreated} created, ${r.playlistsMerged} merged\n" +
                        "• Playlist entries: ${r.entriesAdded} added, ${r.entriesSkipped} already there"
                )
            },
            confirmButton = { TextButton(tools::dismissReport) { Text("OK") } }
        )
    }
}
