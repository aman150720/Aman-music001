package com.aman.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aman.music.AlbumInfo
import com.aman.music.PlaylistInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aman.music.ArtistInfo
import com.aman.music.data.Playlist
import com.aman.music.data.Song
import com.aman.music.ui.theme.*

@Composable
fun SongsScreen(songs: List<Song>, currentId: String?) {
    val a = LocalActions.current
    if (songs.isEmpty()) Column { ScreenTitle("Songs"); EmptyLibrary() }
    else SongList(songs, currentId, header = {
        item {
            ScreenTitle("Songs", plural(songs.size, "song")) {
                IconButton(a.openSearch) { Icon(Icons.Filled.Search, "Search") }
                IconButton({ a.shuffle(songs) }) { Icon(Icons.Filled.Shuffle, "Shuffle all songs") }
                AddMusicButton()
            }
        }
    })
}

@Composable
fun ArtistsScreen(artists: List<ArtistInfo>, onOpen: (String) -> Unit) {
    if (artists.isEmpty()) Column { ScreenTitle("Artists"); EmptyLibrary() }
    else LazyVerticalGrid(
        GridCells.Adaptive(150.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenTitle("Artists", plural(artists.size, "artist"), Modifier.padding(top = 12.dp, bottom = 4.dp)) }
        items(artists, key = { it.name }) { ArtistCard(it, onClick = { onOpen(it.name) }) }
    }
}

@Composable
fun AlbumsScreen(albums: List<AlbumInfo>, onOpen: (String) -> Unit) {
    if (albums.isEmpty()) Column { ScreenTitle("Albums"); EmptyLibrary() }
    else LazyVerticalGrid(
        GridCells.Adaptive(160.dp), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenTitle("Albums", plural(albums.size, "album"), Modifier.padding(top = 12.dp, bottom = 4.dp)) }
        items(albums, key = { it.id }) { AlbumCard(it, onClick = { onOpen(it.id) }) }
    }
}

@Composable
private fun TileRow(icon: ImageVector, name: String, sub: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(sub, color = Muted) },
        leadingContent = {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(PurpleDeep, Surface2))), Alignment.Center) {
                Icon(icon, null, tint = androidx.compose.ui.graphics.Color.White)
            }
        },
        trailingContent = { Icon(Icons.Filled.ChevronRight, null, tint = Muted) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun PlaylistRow(p: PlaylistInfo, handle: Modifier, onClick: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(p.artUri, ART_THUMB, Modifier.size(52.dp), RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(plural(p.songCount, "song"), color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More options for ${p.name}", tint = Muted) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Rename") }, { menu = false; onRename() })
                DropdownMenuItem({ Text("Delete") }, { menu = false; onDelete() })
            }
        }
        Box(handle.size(40.dp), Alignment.Center) { Icon(Icons.Filled.DragHandle, "Drag to reorder", tint = Muted) }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistInfo>, onOpen: (String) -> Unit, onCreate: () -> Unit,
    onMove: (Int, Int) -> Unit, onRename: (PlaylistInfo) -> Unit, onDelete: (PlaylistInfo) -> Unit
) {
    ReorderableList(playlists, key = { it.id }, onMove = onMove, modifier = Modifier.fillMaxSize(), header = {
        item { ScreenTitle("Playlists", "Made for you and by you") { IconButton(onCreate) { Icon(Icons.Filled.Add, "New playlist") } } }
        item { TileRow(Icons.Filled.Favorite, "Favorites", "Songs you hearted", { onOpen("f") }) }
        item { TileRow(Icons.Filled.History, "Recently played", "Your latest listening", { onOpen("r") }) }
        item { TileRow(Icons.Filled.NewReleases, "Recently added", "Newest in your library", { onOpen("n") }) }
        item { SectionHeader("Your playlists") }
        if (playlists.isEmpty()) item {
            EmptyState(Icons.Filled.QueueMusic, "No playlists yet", "Create one, then use ⋮ on any song to add it.") {
                Button(onCreate) { Text("Create playlist") }
            }
        }
    }) { p, _, handle, _ -> PlaylistRow(p, handle, { onOpen("p:${p.id}") }, { onRename(p) }, { onDelete(p) }) }
}

/** One screen for an artist, album, playlist, favorites, recently played or recently added. Playlists also pass [onMove] to allow reordering. */
@Composable
fun DetailScreen(
    title: String, subtitle: String, songs: List<Song>, artUri: String?, currentId: String?, onBack: () -> Unit,
    removeFromList: ((Song) -> Unit)? = null, onMove: ((Int, Int) -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}
) {
    val a = LocalActions.current
    val header: LazyListScope.() -> Unit = {
        item {
            Column(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
                    Spacer(Modifier.weight(1f)); trailing()
                }
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Artwork(artUri, ART_CARD, Modifier.size(112.dp), RoundedCornerShape(18.dp), 40.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, color = Muted)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ a.play(songs, 0) }, enabled = songs.isNotEmpty()) { Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Play") }
                    OutlinedButton({ a.shuffle(songs) }, enabled = songs.isNotEmpty()) { Icon(Icons.Filled.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Shuffle") }
                }
            }
        }
        if (songs.isEmpty()) item { Text("Nothing here yet.", Modifier.padding(24.dp), color = Muted) }
    }
    if (onMove != null && removeFromList != null) ReorderableSongList(songs, currentId, onMove, removeFromList, header)
    else SongList(songs, currentId, removeFromList = removeFromList, header = header)
}
