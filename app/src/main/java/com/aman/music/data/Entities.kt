package com.aman.music.data

import androidx.room.*

@Entity(tableName = "songs", indices = [Index(value = ["uri"], unique = true)])
data class Song(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,            // persisted SAF URI; the file itself is never copied or deleted
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0,
    val playCount: Int = 0,
    val favorite: Boolean = false,
    val albumArtist: String = "",   // added in DB v2 ("" for songs imported before v2)
    val missing: Boolean = false    // added in DB v2: file could not be found (e.g. after restoring a backup)
)

@Entity(tableName = "playlists")
data class Playlist(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val sortOrder: Int = 0)  // sortOrder added in DB v2

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(Playlist::class, ["id"], ["playlistId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Song::class, ["id"], ["songId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("songId")]
)
data class PlaylistSong(val playlistId: Long, val songId: Long, val position: Int = 0)
