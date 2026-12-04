package com.aman.music.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

data class PlaylistStat(val playlistId: Long, val songCount: Int, val artUri: String?)

@Dao
interface MusicDao {
    // ---- songs ----
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addSongs(songs: List<Song>): List<Long>
    @Insert suspend fun insertSong(s: Song): Long
    @Query("SELECT * FROM songs") suspend fun snapshot(): List<Song>
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE") fun allSongs(): Flow<List<Song>>
    @Query("SELECT * FROM songs WHERE favorite = 1 ORDER BY title COLLATE NOCASE") fun favorites(): Flow<List<Song>>
    @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 50") fun recentlyPlayed(): Flow<List<Song>>
    @Query("SELECT * FROM songs ORDER BY addedAt DESC LIMIT 50") fun recentlyAdded(): Flow<List<Song>>
    @Query("SELECT * FROM songs WHERE title LIKE '%'||:q||'%' OR artist LIKE '%'||:q||'%' OR album LIKE '%'||:q||'%' ORDER BY title COLLATE NOCASE")
    fun search(q: String): Flow<List<Song>>
    @Query("SELECT * FROM songs WHERE missing = 1 ORDER BY title COLLATE NOCASE") fun missingSongs(): Flow<List<Song>>
    @Query("UPDATE songs SET favorite = :fav WHERE id = :id") suspend fun setFavorite(id: Long, fav: Boolean)
    @Query("UPDATE songs SET favorite = 1 WHERE id = :id") suspend fun markFavorite(id: Long)
    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :now WHERE id = :id") suspend fun markPlayed(id: Long, now: Long)
    @Query("UPDATE songs SET playCount = MAX(playCount, :pc), lastPlayedAt = MAX(lastPlayedAt, :lp) WHERE id = :id") suspend fun mergeStats(id: Long, pc: Int, lp: Long)
    @Query("UPDATE songs SET missing = :m WHERE id = :id") suspend fun setMissing(id: Long, m: Boolean)
    @Query("UPDATE songs SET uri = :uri, missing = 0, durationMs = :d, albumArtist = :aa WHERE id = :id") suspend fun relink(id: Long, uri: String, d: Long, aa: String)
    @Query("UPDATE songs SET title = :t, artist = :a, album = :al, albumArtist = :aa, durationMs = :d WHERE id = :id")
    suspend fun updateTags(id: Long, t: String, a: String, al: String, aa: String, d: Long)
    @Query("SELECT COUNT(*) FROM songs WHERE uri = :uri AND id <> :id") suspend fun uriTaken(uri: String, id: Long): Int
    // Removes a song from the library list only (its playlist entries go with it). The audio file is never touched.
    @Query("DELETE FROM songs WHERE id = :id") suspend fun removeFromLibrary(id: Long)

    // ---- playlists ----
    @Insert suspend fun addPlaylist(p: Playlist): Long
    @Query("SELECT * FROM playlists ORDER BY sortOrder, id") fun playlists(): Flow<List<Playlist>>
    @Query("SELECT * FROM playlists") suspend fun playlistsSnapshot(): List<Playlist>
    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM playlists") suspend fun nextPlaylistOrder(): Int
    @Query("UPDATE playlists SET name = :name WHERE id = :id") suspend fun renamePlaylist(id: Long, name: String)
    @Query("UPDATE playlists SET sortOrder = :o WHERE id = :id") suspend fun setPlaylistOrder(id: Long, o: Int)
    @Query("DELETE FROM playlists WHERE id = :id") suspend fun deletePlaylist(id: Long)
    @Query(
        """SELECT p.id AS playlistId, COUNT(ps.songId) AS songCount,
           (SELECT s.uri FROM playlist_songs q JOIN songs s ON s.id = q.songId WHERE q.playlistId = p.id ORDER BY q.position, q.songId LIMIT 1) AS artUri
           FROM playlists p LEFT JOIN playlist_songs ps ON ps.playlistId = p.id GROUP BY p.id"""
    ) fun playlistStats(): Flow<List<PlaylistStat>>

    // ---- playlist contents (primary key playlistId+songId already forbids duplicates; IGNORE returns -1 for them) ----
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addToPlaylist(ps: PlaylistSong): Long
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlistId = :p") suspend fun nextSongPos(p: Long): Int
    @Query("UPDATE playlist_songs SET position = :pos WHERE playlistId = :p AND songId = :s") suspend fun setSongPos(p: Long, s: Long, pos: Int)
    @Query("SELECT s.* FROM songs s JOIN playlist_songs ps ON s.id = ps.songId WHERE ps.playlistId = :id ORDER BY ps.position, ps.songId")
    fun playlistSongs(id: Long): Flow<List<Song>>
    @Query("SELECT * FROM playlist_songs") suspend fun allPlaylistLinks(): List<PlaylistSong>
    @Query("DELETE FROM playlist_songs WHERE playlistId = :p AND songId = :s") suspend fun removeFromPlaylist(p: Long, s: Long)
    @Query("SELECT * FROM playlist_songs WHERE playlistId = :p ORDER BY position, songId") suspend fun playlistLinks(p: Long): List<PlaylistSong>
    // Lets the Now Playing heart follow one row instead of re-reading the whole library.
    @Query("SELECT favorite FROM songs WHERE id = :id") fun favoriteOf(id: Long): Flow<Boolean?>
}
