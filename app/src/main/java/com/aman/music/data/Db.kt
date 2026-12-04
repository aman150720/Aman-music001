package com.aman.music.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Song::class, Playlist::class, PlaylistSong::class], version = 2, exportSchema = false)
abstract class MusicDb : RoomDatabase() {
    abstract fun dao(): MusicDao
    companion object {
        @Volatile private var inst: MusicDb? = null
        fun get(c: Context): MusicDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, MusicDb::class.java, "aman_music.db")
                .addMigrations(MIGRATION_1_2)       // no fallbackToDestructiveMigration: existing data is never wiped
                .build().also { inst = it }
        }
    }
}

/** v1 -> v2: only ADDS columns and renumbers ordering. No row is deleted or rewritten except position/sortOrder numbers. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE songs ADD COLUMN albumArtist TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE songs ADD COLUMN missing INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE playlists ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
        // Keep the alphabetical order users were seeing, as explicit numbers.
        db.execSQL(
            "UPDATE playlists SET sortOrder = (SELECT COUNT(*) FROM playlists b WHERE lower(b.name) < lower(playlists.name) " +
                "OR (lower(b.name) = lower(playlists.name) AND b.id < playlists.id))"
        )
        // Old positions were timestamps in seconds, so songs added together tied. Renumber 0..n-1 (ties broken by song id)
        // through a temp table so ranks are computed before any row is changed.
        db.execSQL(
            "CREATE TEMP TABLE ps_rank AS SELECT a.playlistId AS pid, a.songId AS sid, " +
                "(SELECT COUNT(*) FROM playlist_songs b WHERE b.playlistId = a.playlistId AND " +
                "(b.position < a.position OR (b.position = a.position AND b.songId < a.songId))) AS r FROM playlist_songs a"
        )
        db.execSQL(
            "UPDATE playlist_songs SET position = (SELECT r FROM ps_rank WHERE pid = playlist_songs.playlistId AND sid = playlist_songs.songId)"
        )
        db.execSQL("DROP TABLE ps_rank")
    }
}

val Context.settings by preferencesDataStore("settings")
object Keys {
    val SHUFFLE = booleanPreferencesKey("shuffle")
    val REPEAT = intPreferencesKey("repeat")   // stores Media3 Player.REPEAT_MODE_* values: 0 off, 1 one, 2 all
}
