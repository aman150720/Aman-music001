package com.aman.music

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aman.music.data.*
import com.aman.music.playback.PlaybackManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = MusicDb.get(app).dao()
    private val m = PlaybackManager(app.applicationContext, viewModelScope)
    val state = m.state
    val errors = m.errors
    // Narrow flows so screens that only need these do not recompose on every progress tick.
    val hasMedia: StateFlow<Boolean> = m.state.map { it.hasMedia }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val currentId: StateFlow<String?> = m.state.map { it.mediaId }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val favorite: StateFlow<Boolean> = m.state.map { it.mediaId?.toLongOrNull() }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(false) else dao.favoriteOf(id).map { it == true } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun play(songs: List<Song>, index: Int) = m.playSongs(songs, index)
    fun playShuffled(songs: List<Song>) = m.playShuffled(songs)
    fun playNext(song: Song) = m.playNext(song)
    fun addToQueue(song: Song) = m.addToQueue(song)
    fun togglePlay() = m.togglePlay()
    fun next() = m.next()
    fun previous() = m.previous()
    fun seekTo(ms: Long) = m.seekTo(ms)
    fun back10() = m.back10()
    fun forward10() = m.forward10()
    fun toggleShuffle() = m.toggleShuffle()
    fun cycleRepeat() = m.cycleRepeat()
    fun playQueueItem(i: Int) = m.playQueueItem(i)
    fun removeQueueItem(i: Int) = m.removeQueueItem(i)
    fun moveQueueItem(from: Int, to: Int) = m.moveQueueItem(from, to)
    fun clearQueue() = m.clearQueue()
    fun toggleFavorite() {
        val id = state.value.mediaId?.toLongOrNull() ?: return
        viewModelScope.launch { dao.setFavorite(id, !favorite.value) }
    }
    override fun onCleared() { m.release() }
}
