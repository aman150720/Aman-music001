package com.aman.music.playback

import android.net.Uri
import androidx.media3.common.Player

data class QueueItem(val index: Int, val mediaId: String, val title: String, val artist: String, val uri: String? = null, val key: String = "")

data class PlaybackUi(
    val connected: Boolean = false,
    val hasMedia: Boolean = false,
    val mediaId: String? = null,           // equals Song.id as text
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val uri: Uri? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val index: Int = -1,
    val queue: List<QueueItem> = emptyList()
)
