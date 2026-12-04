package com.aman.music

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aman.music.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** Backup / restore and library health. Everything stays on the device; nothing here deletes a music file. */
class ToolsViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    val missing: StateFlow<List<Song>> = MusicDb.get(app).dao().missingSongs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val options = MutableStateFlow(Backup.Options(library = true, favorites = true, playlists = true))
    val busy = MutableStateFlow(false)
    val status = MutableStateFlow<String?>(null)
    val preview = MutableStateFlow<Backup.Preview?>(null)
    val report = MutableStateFlow<Backup.Report?>(null)

    private fun run(label: String, work: suspend () -> String) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true; status.value = label
            status.value = try { work() }
            catch (e: Backup.BackupException) { e.message ?: "Backup problem." }
            catch (e: Exception) { "Something went wrong: ${e.message}" }
            busy.value = false
        }
    }

    fun setOptions(o: Backup.Options) { options.value = o }
    fun export(dest: Uri?) { if (dest != null) run("Saving backup…") { val n = Backup.export(ctx, dest, options.value); "Backup saved with $n songs." } }
    /** Step 1: read and validate only. Nothing is changed until the user confirms. */
    fun readBackup(src: Uri?) { if (src != null) run("Checking backup…") { preview.value = Backup.preview(ctx, Backup.read(ctx, src)); "Backup checked." } }
    fun dismissPreview() { preview.value = null }
    fun confirmRestore() {
        val p = preview.value ?: return
        preview.value = null
        run("Restoring…") { report.value = Backup.restore(ctx, p.parsed); "Restore finished." }
    }
    fun dismissReport() { report.value = null }
    fun checkFiles() = run("Checking files…") { val (m, b) = Importer.checkFiles(ctx); "$m newly missing, $b found again." }
    fun refreshTags() = run("Reading tags…") { "${Importer.refreshTags(ctx)} songs updated." }
    fun relinkOne(song: Song, file: Uri?) { if (file != null) run("Relinking…") { Importer.relinkOne(ctx, song, file) ?: "“${song.title}” relinked." } }
    /** Importing a folder also relinks any missing song whose title, artist and album match a file there. */
    fun relinkFolder(tree: Uri?) {
        if (tree != null) run("Searching folder…") { val r = Importer.importFolder(ctx, tree); "Relinked ${r.relinked}, added ${r.added} new, skipped ${r.duplicates} duplicates." }
    }
}
