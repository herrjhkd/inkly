package com.inkly.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.inkly.InklyApp
import com.inkly.data.NoteIndex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as InklyApp).repository

    val allNotes: StateFlow<List<NoteIndex>> = repo.dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val folderFilter = MutableStateFlow("")
    val tagFilter = MutableStateFlow<String?>(null)
    val favoriteOnly = MutableStateFlow(false)

    val notes: StateFlow<List<NoteIndex>> = combine(
        allNotes, folderFilter, tagFilter, favoriteOnly
    ) { list, folder, tag, favOnly ->
        list.filter { n ->
            (folder.isBlank() || n.folder == folder) &&
                (tag == null || n.tagList.contains(tag)) &&
                (!favOnly || n.favorite)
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

    suspend fun createNote(title: String, folder: String = folderFilter.value): NoteIndex = repo.create(title, folder)

    suspend fun createFolder(name: String): String = repo.createFolder(name)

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

    fun toggleFavorite(note: NoteIndex) = viewModelScope.launch { repo.toggleFavorite(note) }

    suspend fun backlinks(note: NoteIndex): List<NoteIndex> = repo.backlinks(note)

    fun importShared(text: String) = viewModelScope.launch { repo.importSharedText(text) }

    fun exportAll() = viewModelScope.launch { repo.exportAllToDownloads() }

    companion object {
        fun factory(app: Application) = viewModelFactory {
            initializer { AppViewModel(app) }
        }
    }
}
