package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val color: Long = 0xFFFAD2E1, // Default soft color (pastel red/pink)
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isFavorite: Boolean = false,
    val inTrash: Boolean = false,
    val category: String = "Personal",
    val tags: String = "", // Comma-separated list of tags
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val voicePath: String? = null,
    val imagePath: String? = null,
    val reminderTime: Long? = null,
    val isSecure: Boolean = false
)
