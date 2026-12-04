package com.aman.music.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aman.music.LibraryViewModel

/** Uses the existing Room search (title, artist, album) through LibraryViewModel.query / songs. */
@Composable
fun SearchScreen(lib: LibraryViewModel, currentId: String?, onBack: () -> Unit) {
    val q by lib.query.collectAsState()
    val results by lib.songs.collectAsState()
    val focus = remember { FocusRequester() }
    val field = MaterialTheme.colorScheme.surfaceVariant
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
            TextField(
                q, { lib.query.value = it }, Modifier.weight(1f).focusRequester(focus), singleLine = true,
                placeholder = { Text("Songs, artists, albums") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (q.isNotEmpty()) IconButton({ lib.query.value = "" }) { Icon(Icons.Filled.Close, "Clear search") } },
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = field, unfocusedContainerColor = field
                )
            )
        }
        when {
            q.isBlank() -> EmptyState(Icons.Filled.Search, "Search your music", "Find songs by title, artist or album.", Modifier.weight(1f))
            results.isEmpty() -> EmptyState(Icons.Filled.Search, "No results", "Nothing matches “$q”. Try a different spelling.", Modifier.weight(1f))
            else -> SongList(results, currentId, Modifier.weight(1f))
        }
    }
}
