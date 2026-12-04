package com.aman.music.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.aman.music.*
import com.aman.music.data.Song
import com.aman.music.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home), SONGS("Songs", Icons.Filled.MusicNote), ARTISTS("Artists", Icons.Filled.Person),
    ALBUMS("Albums", Icons.Filled.Album), PLAYLISTS("Playlists", Icons.Filled.QueueMusic)
}

/**
 * Detail keys: "a:<artist>", "l:<album>\u001F<album artist>", "p:<playlistId>", "f" favorites, "r" recently played, "n" recently added.
 * Overlays: 0 none, 1 search, 2 now playing, 3 queue, 4 library tools.
 */
@Composable
fun AppScaffold(lib: LibraryViewModel, pb: PlaybackViewModel, tools: ToolsViewModel) {
    val ctx = LocalContext.current
    val reduce = LocalReduceMotion.current
    val library by lib.library.collectAsState()
    val recentlyPlayed by lib.recentlyPlayed.collectAsState()
    val recentlyAdded by lib.recentlyAdded.collectAsState()
    val favorites by lib.favorites.collectAsState()
    val artists by lib.artists.collectAsState()
    val albums by lib.albums.collectAsState()
    val playlists by lib.playlists.collectAsState()
    val playlistInfos by lib.playlistInfos.collectAsState()
    val hasMedia by pb.hasMedia.collectAsState()
    val currentId by pb.currentId.collectAsState()
    val busy by lib.busy.collectAsState()
    val msg by lib.message.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var overlay by rememberSaveable { mutableIntStateOf(0) }
    var removing by remember { mutableStateOf<Song?>(null) }
    var picking by remember { mutableStateOf<Song?>(null) }
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PlaylistInfo?>(null) }
    var deleting by remember { mutableStateOf<PlaylistInfo?>(null) }
    var relinkTarget by remember { mutableStateOf<Song?>(null) }

    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { lib.importFiles(it) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { lib.importFolder(it) }
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { tools.export(it) }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { tools.readBackup(it) }
    val relinkFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tools.relinkFolder(it) }
    val relinkFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> relinkTarget?.let { s -> tools.relinkOne(s, uri) }; relinkTarget = null }
    fun toast(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
    val ensureNotif = {
        // Android 13+: ask once so the playback notification can show. Playback works either way.
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val actions = remember {
        UiActions(
            play = { s, i -> ensureNotif(); pb.play(s, i) },
            shuffle = { s -> ensureNotif(); pb.playShuffled(s) },
            toggleFavorite = { lib.toggleFavorite(it) },
            remove = { removing = it },
            addToPlaylist = { picking = it },
            playNext = { pb.playNext(it); toast("Will play next") },
            addToQueue = { pb.addToQueue(it); toast("Added to queue") },
            addFiles = { pickFiles.launch(arrayOf("audio/*")) },
            addFolder = { pickFolder.launch(null) },
            openSearch = { overlay = 1 },
            openTools = { overlay = 4 }
        )
    }

    LaunchedEffect(msg) { msg?.let { toast(it); lib.messageShown() } }
    LaunchedEffect(Unit) { pb.errors.collect { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() } }
    LaunchedEffect(hasMedia) { if (!hasMedia && (overlay == 2 || overlay == 3)) overlay = 0 }
    BackHandler(overlay != 0 || detail != null) {
        when {
            overlay == 3 -> overlay = 2
            overlay != 0 -> { if (overlay == 1) lib.query.value = ""; overlay = 0 }
            else -> detail = null
        }
    }

    CompositionLocalProvider(LocalActions provides actions) {
        Box(Modifier.fillMaxSize().background(Amoled)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).statusBarsPadding()) {
                    AnimatedContent(
                        targetState = detail ?: "t$tab",
                        transitionSpec = { if (reduce) EnterTransition.None togetherWith ExitTransition.None else fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                        label = "page"
                    ) { key ->
                        if (key.startsWith("t")) {
                            when (Tab.entries[key.substring(1).toInt()]) {
                                Tab.HOME -> HomeScreen(lib, currentId, { detail = it }, { tab = it; detail = null })
                                Tab.SONGS -> SongsScreen(library, currentId)
                                Tab.ARTISTS -> ArtistsScreen(artists) { detail = "a:$it" }
                                Tab.ALBUMS -> AlbumsScreen(albums) { detail = "l:$it" }
                                Tab.PLAYLISTS -> PlaylistsScreen(
                                    playlistInfos, { detail = it }, { creating = true },
                                    { f, t -> lib.movePlaylist(f, t) }, { renaming = it }, { deleting = it }
                                )
                            }
                        } else {
                            val arg = key.drop(2)
                            when (key[0]) {
                                'a' -> { val s = remember(library, arg) { library.filter { it.artist == arg } }
                                    DetailScreen(arg, plural(s.size, "song"), s, s.firstOrNull()?.uri, currentId, { detail = null }) }
                                'l' -> {
                                    val alb = arg.substringBefore(ALBUM_SEP); val aa = arg.substringAfter(ALBUM_SEP, "")
                                    val s = remember(library, arg) { library.filter { it.album == alb && it.albumKeyArtist == aa } }
                                    DetailScreen(alb, aa + " · " + plural(s.size, "track"), s, s.firstOrNull()?.uri, currentId, { detail = null })
                                }
                                'f' -> DetailScreen("Favorites", plural(favorites.size, "song"), favorites, favorites.firstOrNull()?.uri, currentId, { detail = null })
                                'r' -> DetailScreen("Recently played", plural(recentlyPlayed.size, "song"), recentlyPlayed, recentlyPlayed.firstOrNull()?.uri, currentId, { detail = null })
                                'n' -> DetailScreen("Recently added", plural(recentlyAdded.size, "song"), recentlyAdded, recentlyAdded.firstOrNull()?.uri, currentId, { detail = null })
                                'p' -> {
                                    val id = arg.toLongOrNull() ?: 0L
                                    val pl = playlistInfos.firstOrNull { it.id == id }
                                    val s by remember(id) { lib.playlistSongs(id) }.collectAsState(emptyList())
                                    DetailScreen(
                                        pl?.name ?: "Playlist", plural(s.size, "song"), s, s.firstOrNull()?.uri, currentId, { detail = null },
                                        removeFromList = { lib.removeFromPlaylist(id, it) }, onMove = { f, t -> lib.moveInPlaylist(id, f, t) }
                                    ) {
                                        IconButton({ renaming = pl }, enabled = pl != null) { Icon(Icons.Filled.Edit, "Rename playlist") }
                                        IconButton({ deleting = pl }, enabled = pl != null) { Icon(Icons.Filled.Delete, "Delete playlist") }
                                    }
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    hasMedia,
                    enter = if (reduce) EnterTransition.None else slideInVertically { it } + fadeIn(),
                    exit = if (reduce) ExitTransition.None else slideOutVertically { it } + fadeOut()
                ) { MiniPlayer(pb) { overlay = 2 } }
                NavigationBar(containerColor = Surface1, tonalElevation = 0.dp) {
                    Tab.entries.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i; detail = null },
                            icon = { Icon(t.icon, null) }, label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.Black, selectedTextColor = Purple, indicatorColor = Purple,
                                unselectedIconColor = Muted, unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().statusBarsPadding(), color = Purple)

            AnimatedVisibility(overlay == 1, enter = if (reduce) EnterTransition.None else fadeIn(tween(150)), exit = if (reduce) ExitTransition.None else fadeOut(tween(120))) {
                Box(Modifier.fillMaxSize().background(Amoled).blockTouches()) {
                    SearchScreen(lib, currentId) { lib.query.value = ""; overlay = 0 }
                }
            }
            AnimatedVisibility(overlay == 4, enter = if (reduce) EnterTransition.None else fadeIn(tween(150)), exit = if (reduce) ExitTransition.None else fadeOut(tween(120))) {
                Box(Modifier.fillMaxSize().background(Amoled).navigationBarsPadding().blockTouches()) {
                    ToolsScreen(
                        tools, { overlay = 0 },
                        onExport = { exportBackup.launch("aman-music-backup-" + SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) + ".json") },
                        onRestore = { restoreBackup.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                        onRelinkOne = { relinkTarget = it; relinkFile.launch(arrayOf("audio/*")) },
                        onRelinkFolder = { relinkFolder.launch(null) }
                    )
                }
            }
            AnimatedVisibility(
                overlay == 2 || overlay == 3,
                enter = if (reduce) EnterTransition.None else slideInVertically(tween(280)) { it },
                exit = if (reduce) ExitTransition.None else slideOutVertically(tween(220)) { it }
            ) {
                Box(Modifier.fillMaxSize().background(Amoled).navigationBarsPadding().blockTouches()) {
                    NowPlayingScreen(pb, { overlay = 0 }, { overlay = 3 })
                }
            }
            AnimatedVisibility(
                overlay == 3,
                enter = if (reduce) EnterTransition.None else slideInHorizontally(tween(240)) { it },
                exit = if (reduce) ExitTransition.None else slideOutHorizontally(tween(200)) { it }
            ) {
                Box(Modifier.fillMaxSize().background(Amoled).navigationBarsPadding().blockTouches()) { QueueScreen(pb) { overlay = 2 } }
            }
        }
    }

    removing?.let { s ->
        ConfirmDialog("Remove from library?", "“${s.title}” is only removed from this app’s list (and from any playlists). The music file on your phone is not deleted.", "Remove",
            { lib.removeFromLibrary(s); removing = null }, { removing = null })
    }
    picking?.let { s ->
        PlaylistPickerDialog(playlists, { lib.addToPlaylist(it.id, it.name, s); picking = null }, { lib.createPlaylist(it, s); picking = null }, { picking = null })
    }
    if (creating) NameDialog("New playlist", "Create", { lib.createPlaylist(it); creating = false }, { creating = false })
    renaming?.let { p -> NameDialog("Rename playlist", "Save", { lib.renamePlaylist(p.id, it); renaming = null }, { renaming = null }, p.name) }
    deleting?.let { p ->
        ConfirmDialog("Delete playlist?", "“${p.name}” (${plural(p.songCount, "song")}) will be deleted. The songs stay in your library and no music file is touched.", "Delete",
            { lib.deletePlaylist(p.id); deleting = null; if (detail == "p:${p.id}") detail = null }, { deleting = null })
    }
}
