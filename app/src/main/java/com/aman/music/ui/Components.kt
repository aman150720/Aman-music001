package com.aman.music.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aman.music.AlbumInfo
import com.aman.music.ArtistInfo
import com.aman.music.data.Song
import com.aman.music.ui.theme.*

/** Everything a screen can do. Provided once in AppScaffold so rows and cards need no extra parameters. */
@Immutable
class UiActions(
    val play: (List<Song>, Int) -> Unit,
    val shuffle: (List<Song>) -> Unit,
    val toggleFavorite: (Song) -> Unit,
    val remove: (Song) -> Unit,
    val addToPlaylist: (Song) -> Unit,
    val playNext: (Song) -> Unit,
    val addToQueue: (Song) -> Unit,
    val addFiles: () -> Unit,
    val addFolder: () -> Unit,
    val openSearch: () -> Unit,
    val openTools: () -> Unit
)
val LocalActions = staticCompositionLocalOf<UiActions> { error("UiActions not provided") }

fun plural(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"

/** Stops taps and drags falling through a full-screen overlay to the screen underneath. */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        if (action != null) TextButton(onAction) { Text(action, color = Purple) }
    }
}

@Composable
fun ScreenTitle(
    title: String, subtitle: String? = null,
    modifier: Modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            if (subtitle != null) Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        trailing()
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier, actions: @Composable ColumnScope.() -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), Alignment.Center) {
            Icon(icon, null, Modifier.size(40.dp), tint = Purple)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, color = Muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        actions()
    }
}

@Composable
fun EmptyLibrary(modifier: Modifier = Modifier) {
    val a = LocalActions.current
    EmptyState(Icons.Filled.LibraryMusic, "Your library is empty", "Add MP3 files or a whole folder. Your music never leaves this phone.", modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(a.addFiles) { Text("Add files") }
            OutlinedButton(a.addFolder) { Text("Add folder") }
        }
    }
}

@Composable
fun AddMusicButton() {
    val a = LocalActions.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(Icons.Filled.Add, "Add music") }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Add MP3 files") }, { open = false; a.addFiles() })
            DropdownMenuItem({ Text("Add a folder") }, { open = false; a.addFolder() })
        }
    }
}

/** Round icon button with press feedback. [filled] gives the purple primary style. */
@Composable
fun PlayerButton(
    icon: ImageVector, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    size: Dp = 48.dp, iconSize: Dp = 28.dp, tint: Color = MaterialTheme.colorScheme.onBackground, filled: Boolean = false
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .88f else 1f, motion(spring<Float>(stiffness = Spring.StiffnessMedium)), label = "press")
    Box(
        modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
            .then(if (filled) Modifier.background(Brush.linearGradient(listOf(Purple, PurpleDeep))) else Modifier)
            .clickable(interactionSource = src, indication = null, role = Role.Button, onClick = onClick),
        Alignment.Center
    ) { Icon(icon, desc, Modifier.size(iconSize), tint = if (filled) Color.Black else tint) }
}

@Composable
fun FavoriteHeart(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val reduce = LocalReduceMotion.current
    val scale = remember { Animatable(1f) }
    var clicked by remember { mutableStateOf(false) }
    LaunchedEffect(on) {
        if (on && clicked && !reduce) {
            scale.animateTo(1.35f, tween(110))
            scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
        }
    }
    IconButton({ clicked = true; onClick() }, modifier) {
        Icon(
            if (on) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            if (on) "Remove from favorites" else "Add to favorites",
            Modifier.size(size).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
            tint = if (on) Purple else Muted
        )
    }
}

@Composable
fun SongRow(
    song: Song, current: Boolean, onClick: () -> Unit, removeFromList: (() -> Unit)? = null,
    dragHandle: Modifier? = null, onMoveUp: (() -> Unit)? = null, onMoveDown: (() -> Unit)? = null
) {
    val a = LocalActions.current
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(song.uri, ART_THUMB, Modifier.size(52.dp), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, color = if (current) Purple else MaterialTheme.colorScheme.onBackground)
            Text(
                if (song.missing) "File missing · relink in Library tools" else song.artist + if (song.durationMs > 0) " · ${fmt(song.durationMs)}" else "",
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                color = if (song.missing) MaterialTheme.colorScheme.error else Muted
            )
        }
        FavoriteHeart(song.favorite, { a.toggleFavorite(song) })
        Box {
            IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More options for ${song.title}", tint = Muted) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Play next") }, { menu = false; a.playNext(song) })
                DropdownMenuItem({ Text("Add to queue") }, { menu = false; a.addToQueue(song) })
                DropdownMenuItem({ Text("Add to playlist") }, { menu = false; a.addToPlaylist(song) })
                if (onMoveUp != null) DropdownMenuItem({ Text("Move up") }, { menu = false; onMoveUp() })
                if (onMoveDown != null) DropdownMenuItem({ Text("Move down") }, { menu = false; onMoveDown() })
                if (removeFromList != null) DropdownMenuItem({ Text("Remove from this playlist") }, { menu = false; removeFromList() })
                DropdownMenuItem({ Text("Remove from library") }, { menu = false; a.remove(song) })
            }
        }
        if (dragHandle != null) Box(dragHandle.size(40.dp), Alignment.Center) { Icon(Icons.Filled.DragHandle, "Drag to reorder", tint = Muted) }
        else Spacer(Modifier.width(4.dp))
    }
}

@Composable
fun SongList(
    songs: List<Song>, currentId: String?, modifier: Modifier = Modifier,
    removeFromList: ((Song) -> Unit)? = null, header: LazyListScope.() -> Unit = {}
) {
    val a = LocalActions.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
        header()
        itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
            SongRow(s, s.id.toString() == currentId, { a.play(songs, i) }, if (removeFromList != null) ({ removeFromList(s) }) else null)
        }
    }
}

@Composable
fun SongCard(song: Song, current: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(140.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        Artwork(song.uri, ART_CARD, Modifier.size(140.dp), RoundedCornerShape(14.dp), 40.dp)
        Spacer(Modifier.height(6.dp))
        Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, color = if (current) Purple else MaterialTheme.colorScheme.onBackground)
        Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

@Composable
fun AlbumCard(info: AlbumInfo, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Artwork(info.artUri, ART_CARD, Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(16.dp), 44.dp)
        Spacer(Modifier.height(6.dp))
        Text(info.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
        Text("${info.artist} · ${plural(info.trackCount, "track")}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

@Composable
fun ArtistCard(info: ArtistInfo, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Artwork(info.artUri, ART_CARD, Modifier.fillMaxWidth(.8f).aspectRatio(1f), CircleShape, 44.dp)
        Spacer(Modifier.height(8.dp))
        Text(info.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Text("${plural(info.songCount, "song")} · ${plural(info.albumCount, "album")}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, color = Muted)
    }
}
