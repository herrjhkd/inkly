package com.inkly.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteIndex(
    @PrimaryKey val path: String,
    val title: String,
    val content: String,
    val tags: String,
    val folder: String,
    val favorite: Boolean,
    val encrypted: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val properties: String = ""
) {
    val tagList: List<String>
        get() = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}
