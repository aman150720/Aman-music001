package com.aman.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aman.music.PlaybackViewModel
import com.aman.music.ui.theme.Muted
import com.aman.music.ui.theme.Purple

/** Drag the handle, or use ⋮ > Move up / Move down. Reordering never touches music files; the playing song and its position are kept by the player. */
@Composable
fun QueueScreen(vm: PlaybackViewModel, onBack: () -> Unit) {
    val ui by vm.state.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
            Text("Queue · ${ui.queue.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton({ confirmClear = true }, enabled = ui.queue.isNotEmpty()) { Text("Clear", color = Purple) }
        }
        if (ui.queue.isEmpty()) {
            EmptyState(Icons.Filled.QueueMusic, "The queue is empty", "Play a song from your library.", Modifier.weight(1f))
        } else ReorderableList(ui.queue, key = { it.key }, onMove = vm::moveQueueItem, modifier = Modifier.weight(1f)) { q, i, handle, _ ->
            var menu by remember { mutableStateOf(false) }
            val now = q.index == ui.index
            ListItem(
                headlineContent = { Text(q.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (now) Purple else Color.Unspecified) },
                supportingContent = { Text(if (now) "Playing now · ${q.artist}" else if (q.index > ui.index) "Up next · ${q.artist}" else q.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted) },
                leadingContent = { Artwork(q.uri, ART_THUMB, Modifier.size(48.dp), RoundedCornerShape(10.dp)) },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More options for ${q.title}", tint = Muted) }
                            DropdownMenu(menu, { menu = false }) {
                                if (i > 0) DropdownMenuItem({ Text("Move up") }, { menu = false; vm.moveQueueItem(q.index, q.index - 1) })
                                if (i < ui.queue.lastIndex) DropdownMenuItem({ Text("Move down") }, { menu = false; vm.moveQueueItem(q.index, q.index + 1) })
                                DropdownMenuItem({ Text("Remove from queue") }, { menu = false; vm.removeQueueItem(q.index) })   // queue entry only
                            }
                        }
                        Box(handle.size(40.dp), Alignment.Center) { Icon(Icons.Filled.DragHandle, "Drag to reorder", tint = Muted) }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { vm.playQueueItem(q.index) }
            )
        }
    }
    if (confirmClear) ConfirmDialog(
        "Clear the queue?", "This empties the play queue and stops playback. Your music files and library are not touched.", "Clear",
        { vm.clearQueue(); confirmClear = false; onBack() }, { confirmClear = false }
    )
}
