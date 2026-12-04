package com.aman.music

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.aman.music.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ArtistInfo(val name: String, val songCount: Int, val albumCount: Int, val artUri: String?)
/** [id] = album name + ALBUM_SEP + album artist, so two albums with the same name by different artists stay separate. */
data class AlbumInfo(val id: String, val name: String, val artist: String, val trackCount: Int, val artUri: String?)
data class PlaylistInfo(val id: Long, val name: String, val songCount: Int, val artUri: String?)

const val ALBUM_SEP = '\u001F'
/** Album artist tag when present (older imports: the track artist). */
val Song.albumKeyArtist: String get() = albumArtist.ifBlank { artist }

/** True when nothing a list screen shows has changed. Play counts alone must not redraw or regroup the whole library. */
private fun sameForDisplay(a: List<Song>, b: List<Song>): Boolean {
    if (a.size != b.size) return false
    for (i in a.indices) {
        val x = a[i]; val y = b[i]
        if (x.id != y.id || x.uri != y.uri || x.title != y.title || x.artist != y.artist || x.album != y.album ||
            x.albumArtist != y.albumArtist || x.favorite != y.favorite || x.missing != y.missing || x.durationMs != y.durationMs) return false
    }
    return true
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val db = MusicDb.get(app)
    private val dao = db.dao()
    private fun <T> Flow<T>.state(init: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), init)
    private fun Flow<List<Song>>.songState() = distinctUntilChanged(::sameForDisplay).state(emptyList())

    // Search (Module 2 behaviour) with a short pause so fast typing does not query on every key
    val query = MutableStateFlow("")
    val busy = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val songs: StateFlow<List<Song>> = query
        .debounce { if (it.isBlank()) 0L else 150L }
        .flatMapLatest { q -> if (q.isBlank()) dao.allSongs() else dao.search(q.trim()) }
        .state(emptyList())

    val library: StateFlow<List<Song>> = dao.allSongs().songState()
    val recentlyPlayed: StateFlow<List<Song>> = dao.recentlyPlayed().songState()
    val recentlyAdded: StateFlow<List<Song>> = dao.recentlyAdded().songState()
    val favorites: StateFlow<List<Song>> = dao.favorites().songState()
    val playlists: StateFlow<List<Playlist>> = dao.playlists().state(emptyList())
    val playlistInfos: StateFlow<List<PlaylistInfo>> = combine(dao.playlists(), dao.playlistStats()) { pls, stats ->
        val m = stats.associateBy { it.playlistId }
        pls.map { PlaylistInfo(it.id, it.name, m[it.id]?.songCount ?: 0, m[it.id]?.artUri) }
    }.state(emptyList())

    val artists: StateFlow<List<ArtistInfo>> = library.map { list ->
        list.groupBy { it.artist }
            .map { (n, s) -> ArtistInfo(n, s.size, s.map { it.album to it.albumKeyArtist }.distinct().size, s.first().uri) }
            .sortedBy { it.name.lowercase() }
    }.flowOn(Dispatchers.Default).state(emptyList())
    val albums: StateFlow<List<AlbumInfo>> = library.map { list ->
        list.groupBy { it.album to it.albumKeyArtist }.map { (k, s) ->
            AlbumInfo(k.first + ALBUM_SEP + k.second, k.first, k.second, s.size, s.first().uri)
        }.sortedBy { it.name.lowercase() }
    }.flowOn(Dispatchers.Default).state(emptyList())

    private fun runImport(work: suspend () -> Importer.ImportResult) = viewModelScope.launch {
        busy.value = true
        message.value = try {
            val r = work()
            "Added ${r.added} new songs" + (if (r.relinked > 0) ", relinked ${r.relinked}" else "") + (if (r.duplicates > 0) ", skipped ${r.duplicates} duplicates" else "")
        } catch (e: Exception) { "Import failed: ${e.message}" }
        busy.value = false
    }
    fun importFiles(uris: List<Uri>) { if (uris.isNotEmpty()) runImport { Importer.importFiles(ctx, uris) } }
    fun importFolder(uri: Uri?) { if (uri != null) runImport { Importer.importFolder(ctx, uri) } }
    fun toggleFavorite(s: Song) = viewModelScope.launch { dao.setFavorite(s.id, !s.favorite) }
    fun removeFromLibrary(s: Song) = viewModelScope.launch { dao.removeFromLibrary(s.id) }   // list entry only, file untouched
    fun messageShown() { message.value = null }

    // ---- playlists. Every write that depends on order runs in one transaction. ----
    fun playlistSongs(id: Long): Flow<List<Song>> = dao.playlistSongs(id)

    fun createPlaylist(name: String, first: Song? = null) = viewModelScope.launch {
        val n = name.trim(); if (n.isEmpty()) return@launch
        db.withTransaction {
            val id = dao.addPlaylist(Playlist(name = n, sortOrder = dao.nextPlaylistOrder()))
            first?.let { dao.addToPlaylist(PlaylistSong(id, it.id, 0)) }
        }
        message.value = "Playlist “$n” created"
    }
    /** Appends at the end with the next position number; the same song cannot be added twice. */
    fun addToPlaylist(playlistId: Long, name: String, s: Song) = viewModelScope.launch {
        val added = db.withTransaction { dao.addToPlaylist(PlaylistSong(playlistId, s.id, dao.nextSongPos(playlistId))) != -1L }
        message.value = if (added) "Added to “$name”" else "Already in “$name”"
    }
    fun renamePlaylist(id: Long, name: String) = viewModelScope.launch { if (name.isNotBlank()) dao.renamePlaylist(id, name.trim()) }
    fun deletePlaylist(id: Long) = viewModelScope.launch { dao.deletePlaylist(id) }   // songs stay in the library
    fun removeFromPlaylist(playlistId: Long, s: Song) = viewModelScope.launch { dao.removeFromPlaylist(playlistId, s.id) }

    fun movePlaylist(from: Int, to: Int) = viewModelScope.launch {
        db.withTransaction {
            val l = dao.playlistsSnapshot().sortedWith(compareBy({ it.sortOrder }, { it.id })).toMutableList()
            if (from in l.indices && to in l.indices && from != to) {
                l.add(to, l.removeAt(from))
                l.forEachIndexed { i, p -> dao.setPlaylistOrder(p.id, i) }
            }
        }
    }
    fun moveInPlaylist(playlistId: Long, from: Int, to: Int) = viewModelScope.launch {
        db.withTransaction {
            val l = dao.playlistLinks(playlistId).toMutableList()
            if (from in l.indices && to in l.indices && from != to) {
                l.add(to, l.removeAt(from))
                l.forEachIndexed { i, link -> dao.setSongPos(playlistId, link.songId, i) }
            }
        }
    }
}
