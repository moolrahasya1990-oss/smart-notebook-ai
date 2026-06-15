package com.example.presentation

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.JsonClass
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class SortOrder {
    BY_DATE, BY_TITLE
}

@Suppress("UNCHECKED_CAST")
class NotesViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val noteDao = db.noteDao
    private val sharedPrefs = application.getSharedPreferences("smart_notes_prefs", Context.MODE_PRIVATE)

    // Configuration / Security State
    private val _isUserAuthenticated = MutableStateFlow(true)
    val isUserAuthenticated: StateFlow<Boolean> = _isUserAuthenticated.asStateFlow()

    private val _pinSet = MutableStateFlow(sharedPrefs.getString("app_pin", null))
    val pinSet: StateFlow<String?> = _pinSet.asStateFlow()

    // Theme Preference State: "system", "light", "dark"
    private val _themeMode = MutableStateFlow(sharedPrefs.getString("theme_mode", "system") ?: "system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    // Ads Enabled State
    private val _adsEnabled = MutableStateFlow(sharedPrefs.getBoolean("ads_enabled", true))
    val adsEnabled: StateFlow<Boolean> = _adsEnabled.asStateFlow()

    fun updateThemeMode(mode: String) {
        sharedPrefs.edit().putString("theme_mode", mode).apply()
        _themeMode.value = mode
    }

    fun toggleAds(enabled: Boolean) {
        sharedPrefs.edit().putBoolean("ads_enabled", enabled).apply()
        _adsEnabled.value = enabled
    }

    // Filter states
    val searchQuery = MutableStateFlow("")
    val selectedCategory = MutableStateFlow<String?>("All") // "All" or a specific category
    val sortOrder = MutableStateFlow(SortOrder.BY_DATE)

    // Notes lists from Room
    private val rawNotesList: Flow<List<Note>> = sortOrder.flatMapLatest { order ->
        if (order == SortOrder.BY_TITLE) {
            noteDao.getActiveNotesSortedByTitle()
        } else {
            noteDao.getActiveNotesSortedByDate()
        }
    }

    val activeNotes: StateFlow<List<Note>> = combine(rawNotesList, searchQuery, selectedCategory) { list, query, category ->
        var filtered = list
        if (query.isNotEmpty()) {
            filtered = filtered.filter {
                it.title.contains(query, ignoreCase = true) || 
                it.content.contains(query, ignoreCase = true) ||
                it.tags.contains(query, ignoreCase = true)
            }
        }
        if (category != "All" && category != null) {
            filtered = filtered.filter { it.category == category }
        }
        filtered
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archivedNotes: StateFlow<List<Note>> = noteDao.getArchivedNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedNotes: StateFlow<List<Note>> = noteDao.getTrashedNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteNotes: StateFlow<List<Note>> = noteDao.getFavoriteNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> = noteDao.getCategories()
        .map { list -> (list + listOf("Personal", "Work", "Ideas", "Study", "Meeting")).distinct() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Personal", "Work", "Ideas", "Study", "Meeting"))

    // AI Feature Loading State
    private val _aiOperationLoading = MutableStateFlow(false)
    val aiOperationLoading: StateFlow<Boolean> = _aiOperationLoading.asStateFlow()

    private val _aiResultText = MutableStateFlow<String?>(null)
    val aiResultText: StateFlow<String?> = _aiResultText.asStateFlow()

    init {
        // Require PIN authentication on app launch if PIN is set
        val savedPin = sharedPrefs.getString("app_pin", null)
        if (savedPin != null) {
            _isUserAuthenticated.value = false
        }
    }

    // PIN Authentication Actions
    fun createPin(newPin: String) {
        sharedPrefs.edit().putString("app_pin", newPin).apply()
        _pinSet.value = newPin
        _isUserAuthenticated.value = true
    }

    fun removePin() {
        sharedPrefs.edit().remove("app_pin").apply()
        _pinSet.value = null
        _isUserAuthenticated.value = true
    }

    fun verifyPin(enteredPin: String): Boolean {
        val actual = sharedPrefs.getString("app_pin", null)
        return if (actual == enteredPin) {
            _isUserAuthenticated.value = true
            true
        } else {
            false
        }
    }

    fun lockApp() {
        if (_pinSet.value != null) {
            _isUserAuthenticated.value = false
        }
    }

    // Core Note actions (Offline supported)
    fun createDefaultNote(title: String = "", content: String = "", category: String = "Personal"): Note {
        val note = Note(
            title = title,
            content = content,
            category = category,
            color = getRandomPastelColor()
        )
        viewModelScope.launch {
            noteDao.insertOrUpdateNote(note)
        }
        return note
    }

    fun insertNoteQuietly(note: Note) {
        viewModelScope.launch {
            noteDao.insertOrUpdateNote(note)
        }
    }

    fun updateNote(note: Note) {
        viewModelScope.launch {
            noteDao.insertOrUpdateNote(note.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun togglePinNote(note: Note) {
        updateNote(note.copy(isPinned = !note.isPinned))
    }

    fun toggleFavoriteNote(note: Note) {
        updateNote(note.copy(isFavorite = !note.isFavorite))
    }

    fun toggleArchiveNote(note: Note) {
        updateNote(note.copy(isArchived = !note.isArchived))
    }

    fun moveNoteToTrash(note: Note) {
        updateNote(note.copy(inTrash = true))
    }

    fun restoreFromTrash(note: Note) {
        updateNote(note.copy(inTrash = false))
    }

    fun deletePermanently(note: Note) {
        viewModelScope.launch {
            noteDao.deleteNotePermanently(note)
        }
    }

    fun clearTrash() {
        viewModelScope.launch {
            noteDao.emptyTrash()
        }
    }

    fun duplicateNote(note: Note) {
        viewModelScope.launch {
            val duplicate = note.copy(
                id = UUID.randomUUID().toString(),
                title = "${note.title} (Copy)",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            noteDao.insertOrUpdateNote(duplicate)
        }
    }

    // AI calls via Direct REST API (with exception handling)
    fun runAiAction(noteContent: String, instructionPrompt: String, targetField: String, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            _aiOperationLoading.value = true
            _aiResultText.value = null
            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY_DEFAULT_VALUE") {
                    _aiResultText.value = "AI API Key is missing. Please add your credentials in AI Studio Secrets tab."
                    _aiOperationLoading.value = false
                    return@launch
                }

                val systemPrompt = "You are an assistant for Smart Notes AI, an advanced AI application. Respond concisely, and only output the exact text requested without introduction, wrappers, or conversational filler."
                val fullQuery = "$instructionPrompt\n\nContent:\n$noteContent"

                val request = GenerateContentRequest(
                    contents = listOf(Content(parts = listOf(Part(text = fullQuery)))),
                    systemInstruction = Content(parts = listOf(Part(text = systemPrompt))),
                    generationConfig = GenerationConfig(temperature = 0.4)
                )

                val response = withContext(Dispatchers.IO) {
                    RetrofitClient.service.generateContent(apiKey, request)
                }

                val result = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (!result.isNullOrEmpty()) {
                    val cleanResult = result.trim()
                    _aiResultText.value = "Success"
                    onComplete(cleanResult)
                } else {
                    _aiResultText.value = "AI returned an empty response. Please try again."
                }
            } catch (e: Exception) {
                _aiResultText.value = "AI Operation failed: ${e.localizedMessage ?: "Unknown Error"}"
            } finally {
                _aiOperationLoading.value = false
            }
        }
    }

    // JSON Backup / Restore
    fun exportBackup(context: Context): String? {
        // Read active notes and convert of JSON
        try {
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val type = Types.newParameterizedType(List::class.java, NoteJsonModel::class.java)
            val adapter = moshi.adapter<List<NoteJsonModel>>(type)

            // Make it simple blocking because it's fast
            val activeList = activeNotes.value.map { it.toJsonModel() }
            val jsonString = adapter.toJson(activeList)

            val dir = context.filesDir
            val backupFile = File(dir, "smart_notes_backup.json")
            backupFile.writeText(jsonString)
            return backupFile.absolutePath
        } catch (e: Exception) {
            return null
        }
    }

    fun restoreBackup(context: Context, jsonString: String): Boolean {
        try {
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            val type = Types.newParameterizedType(List::class.java, NoteJsonModel::class.java)
            val adapter = moshi.adapter<List<NoteJsonModel>>(type)

            val list = adapter.fromJson(jsonString) ?: return false
            viewModelScope.launch {
                list.forEach { model ->
                    val note = Note(
                        id = model.id ?: UUID.randomUUID().toString(),
                        title = model.title ?: "",
                        content = model.content ?: "",
                        color = model.color ?: 0xFFFAD2E1,
                        isPinned = model.isPinned ?: false,
                        isArchived = model.isArchived ?: false,
                        isFavorite = model.isFavorite ?: false,
                        inTrash = model.inTrash ?: false,
                        category = model.category ?: "Personal",
                        tags = model.tags ?: "",
                        createdAt = model.createdAt ?: System.currentTimeMillis(),
                        updatedAt = model.updatedAt ?: System.currentTimeMillis(),
                        voicePath = model.voicePath,
                        imagePath = model.imagePath,
                        reminderTime = model.reminderTime,
                        isSecure = model.isSecure ?: false
                    )
                    noteDao.insertOrUpdateNote(note)
                }
            }
            return true
        } catch (e: Exception) {
            return false
        }
    }

    private fun getRandomPastelColor(): Long {
        val colors = listOf(
            0xFFFAD2E1, // light pink
            0xFFE8E8E4, // grey/pearl
            0xFFD8E2DC, // mint grey
            0xFFFFCAD4, // soft peach
            0xFFF4F1DE, // sand cream
            0xFFE07A5F, // terracotta light
            0xFFF2CC8F, // butter yellow
            0xFF98C1D9, // sky greyish blue
            0xFFE2E2E2, // soft obsidian tint
            0xFFC3F3C0  // pale lime
        )
        return colors.random()
    }
}

// Simple serializable wrapper for Moshi JSON fallback
@JsonClass(generateAdapter = true)
data class NoteJsonModel(
    val id: String?,
    val title: String?,
    val content: String?,
    val color: Long?,
    val isPinned: Boolean?,
    val isArchived: Boolean?,
    val isFavorite: Boolean?,
    val inTrash: Boolean?,
    val category: String?,
    val tags: String?,
    val createdAt: Long?,
    val updatedAt: Long?,
    val voicePath: String?,
    val imagePath: String?,
    val reminderTime: Long?,
    val isSecure: Boolean?
)

fun Note.toJsonModel() = NoteJsonModel(
    id = id,
    title = title,
    content = content,
    color = color,
    isPinned = isPinned,
    isArchived = isArchived,
    isFavorite = isFavorite,
    inTrash = inTrash,
    category = category,
    tags = tags,
    createdAt = createdAt,
    updatedAt = updatedAt,
    voicePath = voicePath,
    imagePath = imagePath,
    reminderTime = reminderTime,
    isSecure = isSecure
)
