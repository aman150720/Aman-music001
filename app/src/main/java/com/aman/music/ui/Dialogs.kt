package com.aman.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.aman.music.data.Playlist

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun NameDialog(title: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, initial: String = "") {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { TextButton({ onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PlaylistPickerDialog(playlists: List<Playlist>, onPick: (Playlist) -> Unit, onNew: (String) -> Unit, onDismiss: () -> Unit) {
    var newMode by remember { mutableStateOf(false) }
    val clear = ListItemDefaults.colors(containerColor = Color.Transparent)
    if (newMode) NameDialog("New playlist", "Create and add", onNew, onDismiss)
    else AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Add to playlist") },
        text = {
            LazyColumn {
                item { ListItem({ Text("New playlist") }, Modifier.clickable { newMode = true }, leadingContent = { Icon(Icons.Filled.Add, null) }, colors = clear) }
                items(playlists, key = { it.id }) { p ->
                    ListItem({ Text(p.name) }, Modifier.clickable { onPick(p) }, leadingContent = { Icon(Icons.Filled.QueueMusic, null) }, colors = clear)
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}
