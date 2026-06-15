package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE inTrash = 0 AND isArchived = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun getActiveNotesSortedByDate(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE inTrash = 0 AND isArchived = 0 ORDER BY isPinned DESC, title ASC")
    fun getActiveNotesSortedByTitle(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE isArchived = 1 AND inTrash = 0 ORDER BY updatedAt DESC")
    fun getArchivedNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE inTrash = 1 ORDER BY updatedAt DESC")
    fun getTrashedNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE isFavorite = 1 AND inTrash = 0 AND isArchived = 0 ORDER BY updatedAt DESC")
    fun getFavoriteNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteById(id: String): Note?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateNote(note: Note)

    @Delete
    suspend fun deleteNotePermanently(note: Note)

    @Query("DELETE FROM notes WHERE inTrash = 1")
    suspend fun emptyTrash()

    @Query("SELECT DISTINCT category FROM notes WHERE inTrash = 0 AND isArchived = 0")
    fun getCategories(): Flow<List<String>>
}
