package com.aman.music.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads files through Android's file picker. Nothing is copied, moved or deleted; only the location and tags are stored. */
object Importer {
    data class ImportResult(val added: Int, val relinked: Int, val duplicates: Int)
    private val exts = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")

    private fun isAudio(f: DocumentFile): Boolean =
        f.type?.startsWith("audio/") == true || f.name?.substringAfterLast('.', "")?.lowercase() in exts

    private fun persist(ctx: Context, u: Uri) =
        runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }

    suspend fun importFiles(ctx: Context, uris: List<Uri>): ImportResult = withContext(Dispatchers.IO) {
        uris.forEach { persist(ctx, it) }
        save(ctx, uris)
    }

    suspend fun importFolder(ctx: Context, tree: Uri): ImportResult = withContext(Dispatchers.IO) {
        persist(ctx, tree)
        val root = DocumentFile.fromTreeUri(ctx, tree) ?: return@withContext ImportResult(0, 0, 0)
        val found = mutableListOf<Uri>()
        fun walk(d: DocumentFile) { for (f in d.listFiles()) if (f.isDirectory) walk(f) else if (isAudio(f)) found += f.uri }
        walk(root)
        save(ctx, found)
    }

    /** Skips known locations and same-song duplicates; a song that matches a "missing" entry relinks it instead of adding a copy. */
    private suspend fun save(ctx: Context, uris: List<Uri>): ImportResult {
        val dao = MusicDb.get(ctx).dao()
        val index = LocalIndex(dao.snapshot())
        val toInsert = ArrayList<Song>(); var relinked = 0; var dup = 0
        for (u in uris) {
            if (index.hasUri(u.toString())) { dup++; continue }
            val s = readSong(ctx, u) ?: continue
            val miss = index.findMissing(s)
            if (miss != null) { dao.relink(miss.id, s.uri, s.durationMs, s.albumArtist); index.relinked(miss, s.uri); relinked++; continue }
            if (index.findLive(s) != null) { dup++; continue }
            toInsert += s; index.add(s)
        }
        return ImportResult(dao.addSongs(toInsert).count { it != -1L }, relinked, dup)
    }

    fun readSong(ctx: Context, uri: Uri): Song? {
        val name = DocumentFile.fromSingleUri(ctx, uri)?.name ?: return null
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, uri)
            fun tag(k: Int) = r.extractMetadata(k)?.trim()?.takeIf { it.isNotEmpty() }
            Song(
                uri = uri.toString(),
                title = tag(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: name.substringBeforeLast('.').replace('_', ' '),
                artist = tag(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "Unknown artist",
                album = tag(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "Unknown album",
                durationMs = tag(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                albumArtist = tag(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST) ?: ""
            )
        } catch (e: Exception) { null } finally { runCatching { r.release() } }
    }

    /** Marks songs whose file can no longer be found as missing (and clears the mark if a file is back). Returns (newlyMissing, found). */
    suspend fun checkFiles(ctx: Context): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val dao = MusicDb.get(ctx).dao(); var miss = 0; var back = 0
        for (s in dao.snapshot()) {
            val ok = runCatching { DocumentFile.fromSingleUri(ctx, Uri.parse(s.uri))?.exists() == true }.getOrDefault(false)
            if (!ok && !s.missing) { dao.setMissing(s.id, true); miss++ } else if (ok && s.missing) { dao.setMissing(s.id, false); back++ }
        }
        miss to back
    }

    /** Re-reads tags (fills in album artist for older imports). Keeps favorites, play counts and playlists. Returns songs changed. */
    suspend fun refreshTags(ctx: Context): Int = withContext(Dispatchers.IO) {
        val dao = MusicDb.get(ctx).dao(); var changed = 0
        for (s in dao.snapshot()) {
            if (s.missing) continue
            val n = readSong(ctx, Uri.parse(s.uri)) ?: continue
            if (n.title != s.title || n.artist != s.artist || n.album != s.album || n.albumArtist != s.albumArtist || n.durationMs != s.durationMs) {
                dao.updateTags(s.id, n.title, n.artist, n.album, n.albumArtist, n.durationMs); changed++
            }
        }
        changed
    }

    /** Points an existing library entry at a newly chosen file. Keeps its id, favorite, play count and playlists. */
    suspend fun relinkOne(ctx: Context, song: Song, uri: Uri): String? = withContext(Dispatchers.IO) {
        persist(ctx, uri)
        val dao = MusicDb.get(ctx).dao()
        if (dao.uriTaken(uri.toString(), song.id) > 0) return@withContext "That file is already in your library."
        val n = readSong(ctx, uri) ?: return@withContext "That file could not be read as audio."
        dao.relink(song.id, n.uri, n.durationMs, n.albumArtist)
        null
    }
}
