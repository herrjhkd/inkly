package com.inkly.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.inkly.InklyApp
import com.inkly.data.NoteIndex
import com.inkly.data.NoteRepository
import com.inkly.util.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as InklyApp).repository
    private val prefs = Prefs(app)

    val themeMode = MutableStateFlow(prefs.themeMode)
    val sortMode = MutableStateFlow(prefs.sortMode)
    val fontSize = MutableStateFlow(prefs.fontSize)
    val lineHeight = MutableStateFlow(prefs.lineHeight)

    fun setThemeMode(v: Int) { prefs.themeMode = v; themeMode.value = v }
    fun setSortMode(v: Int) { prefs.sortMode = v; sortMode.value = v }
    fun setFontSize(v: Int) { prefs.fontSize = v; fontSize.value = v }
    fun setLineHeight(v: Int) { prefs.lineHeight = v; lineHeight.value = v }

    val allNotes: StateFlow<List<NoteIndex>> = repo.dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val folderFilter = MutableStateFlow("")
    val tagFilter = MutableStateFlow<String?>(null)
    val favoriteOnly = MutableStateFlow(false)

    val notes: StateFlow<List<NoteIndex>> = combine(
        allNotes, folderFilter, tagFilter, favoriteOnly, sortMode
    ) { list, folder, tag, favOnly, sort ->
        val filtered = list.filter { n ->
            (folder.isBlank() || n.folder == folder) &&
                (tag == null || n.tagList.contains(tag)) &&
                (!favOnly || n.favorite)
        }
        when (sort) {
            1 -> filtered.sortedByDescending { it.createdAt }
            2 -> filtered.sortedBy { it.title }
            else -> filtered.sortedByDescending { it.updatedAt }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val folders: StateFlow<List<String>> = repo.folderDao.observeAll().map { list ->
        list.map { it.path }.sorted()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tags: StateFlow<List<String>> = allNotes.map { list ->
        list.flatMap { it.tagList }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { repo.sync() }
    }

    fun sync() = viewModelScope.launch { repo.sync() }

    fun noteByPath(path: String): NoteIndex? = allNotes.value.firstOrNull { it.path == path }

    suspend fun createNote(title: String, folder: String = folderFilter.value, body: String = ""): NoteIndex {
        val now = java.time.LocalDate.now()
        val filled = body
            .replace("{{date}}", now.toString())
            .replace("{{time}}", java.time.LocalTime.now().toString().take(5))
            .replace("{{title}}", title)
        return repo.create(title, folder, filled)
    }

    fun appendToJournal(dateKey: String, text: String) = viewModelScope.launch { repo.appendJournal(dateKey, text) }

    suspend fun createFolder(name: String): String = repo.createFolder(name)

    suspend fun ensureJournal(dateKey: String): NoteIndex = repo.createJournal(dateKey)

    suspend fun loadBody(note: NoteIndex): String = repo.readBody(note)

    fun saveEncrypted(note: NoteIndex, cipher: String) = viewModelScope.launch {
        repo.saveEncrypted(note, cipher)
    }

    fun saveNote(note: NoteIndex, title: String, body: String, tags: List<String>) = viewModelScope.launch {
        repo.save(note.copy(title = title, tags = tags.joinToString(",")), body)
    }

    fun moveNote(note: NoteIndex, folder: String) = viewModelScope.launch {
        repo.moveToFolder(note, folder)
    }

    fun deleteNote(note: NoteIndex) = viewModelScope.launch { repo.delete(note) }

    suspend fun trashList(): List<NoteRepository.TrashItem> = repo.trashList()

    fun restoreFromTrash(path: String) = viewModelScope.launch { repo.restore(path) }

    fun emptyTrash() = viewModelScope.launch { repo.emptyTrash() }

    fun toggleFavorite(note: NoteIndex) = viewModelScope.launch { repo.toggleFavorite(note) }

    suspend fun backlinks(note: NoteIndex): List<NoteIndex> = repo.backlinks(note)

    suspend fun backlinkContexts(note: NoteIndex): List<Pair<NoteIndex, String>> {
        val list = repo.backlinks(note)
        return list.map { n ->
            val line = n.content.lines().firstOrNull { it.contains("[[${note.title}]]") || it.contains("[[${note.title}|") }
            n to (line?.trim()?.take(60) ?: "")
        }
    }

    fun importShared(text: String) = viewModelScope.launch { repo.importSharedText(text) }

    fun exportAll() = viewModelScope.launch { repo.exportAllToDownloads() }

    suspend fun orphanAttachments(): List<String> = repo.orphanAttachments()

    fun deleteAttachment(name: String) = viewModelScope.launch { repo.deleteAttachment(name) }

    suspend fun exportHtml(title: String, markdown: String) = repo.exportHtml(title, markdown)

    suspend fun createBackup(): java.io.File = repo.createBackupZip()

    suspend fun restoreBackup(uri: android.net.Uri): Int = repo.restoreBackup(uri)

    fun renameTag(old: String, new: String) = viewModelScope.launch {
        allNotes.value.filter { it.tagList.contains(old) }.forEach { n ->
            repo.setTags(n, n.tagList.map { if (it == old) new else it })
        }
    }

    fun deleteTag(tag: String) = viewModelScope.launch {
        allNotes.value.filter { it.tagList.contains(tag) }.forEach { n ->
            repo.setTags(n, n.tagList.filter { it != tag })
        }
    }

    companion object {
        fun factory(app: Application) = viewModelFactory {
            initializer { AppViewModel(app) }
        }
    }
}
