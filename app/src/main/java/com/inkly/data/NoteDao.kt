package com.inkly.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY favorite DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteIndex>>

    @Query("SELECT * FROM notes WHERE folder = :folder ORDER BY favorite DESC, updatedAt DESC")
    fun observeByFolder(folder: String): Flow<List<NoteIndex>>

    @Query("SELECT * FROM notes WHERE title LIKE :q OR content LIKE :q ORDER BY updatedAt DESC")
    fun search(q: String): Flow<List<NoteIndex>>

    @Query("SELECT * FROM notes WHERE path = :path")
    suspend fun get(path: String): NoteIndex?

    @Query("SELECT * FROM notes WHERE content LIKE :pattern AND path != :exclude")
    suspend fun findByContent(pattern: String, exclude: String): List<NoteIndex>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteIndex)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<NoteIndex>)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()

    @Query("DELETE FROM notes WHERE path = :path")
    suspend fun deletePath(path: String)
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY path")
    fun observeAll(): Flow<List<Folder>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(folders: List<Folder>)

    @Query("DELETE FROM folders")
    suspend fun deleteAll()
}
