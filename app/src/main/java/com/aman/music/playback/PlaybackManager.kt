package com.aman.music.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.*
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aman.music.data.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlin.random.Random

fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(uri)).build())
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).build())
    .build()

class PlaybackManager(private val ctx: Context, scope: CoroutineScope) {
    private companion object { const val MAX_QUEUE = 1000 }
    private var controller: MediaController? = null
    val state = MutableStateFlow(PlaybackUi())
    val errors = MutableSharedFlow<String>(extraBufferCapacity = 4)

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(events.contains(Player.EVENT_TIMELINE_CHANGED))
        override fun onPlayerError(error: PlaybackException) {
            errors.tryEmit("Can’t play this song. The file may be missing, damaged or no longer accessible. Skipping it.")
        }
    }

    init {
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            runCatching { future.get() }
                .onSuccess { c -> controller = c; c.addListener(listener); refresh(true) }
                .onFailure { errors.tryEmit("Could not connect to the music player.") }
        }, ContextCompat.getMainExecutor(ctx))
        scope.launch { while (isActive) { delay(500); tick() } }   // live progress
    }

    private fun refresh(rebuildQueue: Boolean) {
        val c = controller ?: return
        val item = c.currentMediaItem
        val md = item?.mediaMetadata
        val seen = HashMap<String, Int>()
        val queue = if (rebuildQueue) (0 until c.mediaItemCount).map { i ->
            val m = c.getMediaItemAt(i)
            val n = (seen[m.mediaId] ?: 0) + 1; seen[m.mediaId] = n
            QueueItem(i, m.mediaId, m.mediaMetadata.title?.toString() ?: "", m.mediaMetadata.artist?.toString() ?: "", m.requestMetadata.mediaUri?.toString(), "${m.mediaId}#$n")
        } else state.value.queue
        state.value = PlaybackUi(
            connected = true, hasMedia = item != null, mediaId = item?.mediaId,
            title = md?.title?.toString() ?: "", artist = md?.artist?.toString() ?: "", album = md?.albumTitle?.toString() ?: "",
            uri = item?.requestMetadata?.mediaUri ?: item?.localConfiguration?.uri,
            isPlaying = c.isPlaying, positionMs = c.currentPosition.coerceAtLeast(0),
            durationMs = c.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0) ?: 0,
            shuffle = c.shuffleModeEnabled, repeat = c.repeatMode, index = c.currentMediaItemIndex, queue = queue
        )
    }

    private fun tick() {
        val c = controller ?: return
        if (!c.isPlaying) return
        state.update { it.copy(positionMs = c.currentPosition.coerceAtLeast(0), durationMs = c.duration.takeIf { d -> d != C.TIME_UNSET }?.coerceAtLeast(0) ?: it.durationMs) }
    }

    /** Replaces the queue with the given list (e.g. the visible library list) and starts at [index]. */
    fun playSongs(songs: List<Song>, index: Int) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        // Very large libraries: queue a window (max 1000 songs) around the chosen song instead of every song.
        val from = if (songs.size > MAX_QUEUE) (index - 100).coerceIn(0, songs.size - MAX_QUEUE) else 0
        val part = if (songs.size > MAX_QUEUE) songs.subList(from, from + MAX_QUEUE) else songs
        c.setMediaItems(part.map { it.toMediaItem() }, (index - from).coerceIn(0, part.lastIndex), 0)
        c.prepare(); c.play()
    }
    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
            c.play()
        }
    }
    fun next() { controller?.seekToNextMediaItem() }
    fun previous() { controller?.seekToPrevious() }       // restarts the song if more than ~3 s in, else goes back
    fun seekTo(ms: Long) { controller?.seekTo(ms); state.update { it.copy(positionMs = ms) } }
    fun back10() { controller?.seekBack() }
    fun forward10() { controller?.seekForward() }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }
    fun playQueueItem(i: Int) { controller?.let { it.seekToDefaultPosition(i); it.prepare(); it.play() } }
    /** Moves one queue entry; ExoPlayer keeps the playing song and its position correct. */
    fun moveQueueItem(from: Int, to: Int) { controller?.let { if (from != to && from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to) } }
    fun removeQueueItem(i: Int) { controller?.removeMediaItem(i) }   // only the queue entry; the music file is untouched
    fun clearQueue() { controller?.let { it.stop(); it.clearMediaItems() } }

    fun addToQueue(song: Song) {
        val c = controller ?: return
        val wasEmpty = c.mediaItemCount == 0
        c.addMediaItem(song.toMediaItem())
        if (wasEmpty) { c.prepare(); c.play() }
    }
    fun playNext(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) addToQueue(song) else c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
    }
    fun playShuffled(songs: List<Song>) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        c.shuffleModeEnabled = true
        playSongs(songs, Random.nextInt(songs.size))
    }

    fun release() { controller?.removeListener(listener); controller?.release(); controller = null }
}
