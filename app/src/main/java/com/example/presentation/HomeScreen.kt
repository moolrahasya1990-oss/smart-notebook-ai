package com.example.presentation

import android.content.Context
import android.widget.Toast
import java.io.File
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Note
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: NotesViewModel,
    onNoteClick: (String) -> Unit,
    onAddNoteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeNotes by viewModel.activeNotes.collectAsState()
    val archivedNotes by viewModel.archivedNotes.collectAsState()
    val trashedNotes by viewModel.trashedNotes.collectAsState()
    val favoriteNotes by viewModel.favoriteNotes.collectAsState()
    val categories by viewModel.categories.collectAsState()

    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategoryByState by viewModel.selectedCategory.collectAsState()
    val sortOrderState by viewModel.sortOrder.collectAsState()

    // Screen views: 0 = All Notes, 1 = Favorites, 2 = Archive, 3 = Trash, 4 = Settings/Security
    var selectedTab by remember { mutableStateOf(0) }

    // Backup states
    var backupJsonInput by remember { mutableStateOf("") }
    var showBackupDialog by remember { mutableStateOf(false) }

    val activeDisplayNotes = when (selectedTab) {
        0 -> activeNotes
        1 -> favoriteNotes
        2 -> archivedNotes
        3 -> trashedNotes
        else -> activeNotes
    }

    // Dynamic stats computation
    val totalCount = activeNotes.size + archivedNotes.size
    val favCount = favoriteNotes.size
    val archCount = archivedNotes.size
    
    // Task statistics: Parse note bodies for checklist patterns [ ] and [X]
    val totalTasksAndCompleted = remember(activeNotes) {
        var total = 0
        var completed = 0
        activeNotes.forEach { note ->
            val matches = "\\[[ xX]?\\]".toRegex().findAll(note.content)
            matches.forEach { match ->
                total++
                if (match.value.contains("x", ignoreCase = true)) {
                    completed++
                }
            }
        }
        Pair(total, completed)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(if (selectedTab == 0) Icons.Filled.Notes else Icons.Outlined.Notes, contentDescription = "Active Notes") },
                    label = { Text("Notes", fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_tab_notes")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(if (selectedTab == 1) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = "Favorites") },
                    label = { Text("Favorites", fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_tab_fav")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(if (selectedTab == 2) Icons.Filled.Archive else Icons.Outlined.Archive, contentDescription = "Archive") },
                    label = { Text("Archive", fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_tab_archive")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(if (selectedTab == 3) Icons.Filled.Delete else Icons.Outlined.DeleteOutline, contentDescription = "Trash") },
                    label = { Text("Trash", fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_tab_trash")
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(if (selectedTab == 4) Icons.Filled.Settings else Icons.Outlined.Settings, contentDescription = "Settings") },
                    label = { Text("Settings", fontSize = 11.sp) },
                    modifier = Modifier.testTag("nav_tab_settings")
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = onAddNoteClick,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("fab_add_note")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Create Note")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (selectedTab != 4) {
                    // Header & Search
                    SearchBarHeader(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { viewModel.searchQuery.value = it },
                        sortOrder = sortOrderState,
                        onToggleSort = {
                            viewModel.sortOrder.value = if (sortOrderState == SortOrder.BY_DATE) SortOrder.BY_TITLE else SortOrder.BY_DATE
                            Toast.makeText(context, "Sorted by ${if (viewModel.sortOrder.value == SortOrder.BY_TITLE) "Title" else "Date"}", Toast.LENGTH_SHORT).show()
                        }
                    )

                    // Category Tabs Selector
                    if (selectedTab == 0 && searchQuery.isEmpty()) {
                        CategorySelector(
                            categories = categories,
                            selectedCategory = selectedCategoryByState,
                            onCategorySelect = { viewModel.selectedCategory.value = it }
                        )
                    }

                    // Empty state or grid list
                    if (activeDisplayNotes.isEmpty()) {
                        val emptyTitle = when (selectedTab) {
                            0 -> if (searchQuery.isNotEmpty()) "No match found" else "No notes found"
                            1 -> "No favorites defined"
                            2 -> "Archive is empty"
                            3 -> "Trash is empty"
                            else -> "Empty"
                        }
                        val emptyDesc = when (selectedTab) {
                            0 -> if (searchQuery.isNotEmpty()) "Try searching something else" else "Create your first smart note to begin!"
                            1 -> "Mark notes as favorite to discover them here easily"
                            2 -> "Archive notes you want to keep but out of your main dashboard"
                            3 -> "Deleted notes stay here temporarily. Empty trash anytime"
                            else -> "No content"
                        }
                        val emptyIcon = when (selectedTab) {
                            0 -> if (searchQuery.isNotEmpty()) Icons.Default.SearchOff else Icons.Outlined.ContentPaste
                            1 -> Icons.Outlined.FavoriteBorder
                            2 -> Icons.Outlined.Archive
                            3 -> Icons.Outlined.Delete
                            else -> Icons.Outlined.Lightbulb
                        }

                        EmptyState(emptyIcon, emptyTitle, emptyDesc)
                    } else {
                        Text(
                            text = when (selectedTab) {
                                0 -> "All Smart Notes"
                                1 -> "Favorite Notes"
                                2 -> "Archived Notes"
                                3 -> "Trash Bin"
                                else -> "Notes"
                            } + " (${activeDisplayNotes.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )

                        NoteGridView(
                            notes = activeDisplayNotes,
                            onNoteClick = onNoteClick,
                            onToggleFavorite = { viewModel.toggleFavoriteNote(it) },
                            onTogglePin = { viewModel.togglePinNote(it) },
                            onDuplicate = { viewModel.duplicateNote(it) },
                            onArchiveToggle = { viewModel.toggleArchiveNote(it) },
                            onTrashToggle = {
                                if (it.inTrash) {
                                    viewModel.restoreFromTrash(it)
                                    Toast.makeText(context, "Note restored", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.moveNoteToTrash(it)
                                    Toast.makeText(context, "Moved to trash bin", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDeletePermanent = { 
                                viewModel.deletePermanently(it)
                                Toast.makeText(context, "Note permanently deleted", Toast.LENGTH_SHORT).show()
                            },
                            isInTrashTab = selectedTab == 3
                        )
                    }
                } else {
                    // Security / Settings Tab
                    SettingsTab(
                        viewModel = viewModel,
                        context = context,
                        onOpenBackupDialog = { showBackupDialog = true }
                    )
                }
            }

            // Interactive Google AdMob style Banner at the bottom layout
            AdBanner(viewModel = viewModel)
        }
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Backup & Restore Notes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Copy this backup JSON block to safeguard your content off-device, or paste an existing backup JSON string below to restore notes completely.")
                    
                    OutlinedTextField(
                        value = backupJsonInput,
                        onValueChange = { backupJsonInput = it },
                        label = { Text("Backup JSON String") },
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        maxLines = 5,
                        textStyle = MaterialTheme.typography.bodySmall
                    )

                    Button(
                        onClick = {
                            val path = viewModel.exportBackup(context)
                            if (path != null) {
                                val text = File(path).readText()
                                backupJsonInput = text
                                Toast.makeText(context, "Backup exported! Copy JSON text above", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Failed to export notes", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.CloudUpload, contentDescription = "Export")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Backup JSON")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (backupJsonInput.isNotBlank()) {
                            val success = viewModel.restoreBackup(context, backupJsonInput)
                            if (success) {
                                Toast.makeText(context, "Backup notes successfully restored!", Toast.LENGTH_SHORT).show()
                                showBackupDialog = false
                            } else {
                                Toast.makeText(context, "Invalid JSON backup data", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, "No backup JSON supplied", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchBarHeader(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sortOrder: SortOrder,
    onToggleSort: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search title, content, or tags...", fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search icon") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("primary_notes_search_input"),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        IconButton(
            onClick = onToggleSort,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .testTag("sort_notes_button")
        ) {
            Icon(
                imageVector = if (sortOrder == SortOrder.BY_DATE) Icons.Default.Sort else Icons.Default.SortByAlpha,
                contentDescription = "Sort Notes",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StatsDashboard(
    totalNotes: Int,
    archivedNotes: Int,
    favorites: Int,
    totalTasks: Int,
    completedTasks: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("stats_dashboard_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Dashboard Snapshot",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatItem(label = "Notes", count = totalNotes.toString(), icon = Icons.Outlined.ContentPaste)
                StatItem(label = "Archive", count = archivedNotes.toString(), icon = Icons.Outlined.Archive)
                StatItem(label = "Favorites", count = favorites.toString(), icon = Icons.Outlined.FavoriteBorder)
                StatItem(
                    label = "Tasks", 
                    count = if (totalTasks > 0) "$completedTasks/$totalTasks" else "0",
                    icon = Icons.Outlined.CheckCircle
                )
            }
        }
    }
}

@Composable
fun StatItem(label: String, count: String, icon: ImageVector) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Text(text = count, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    }
}

@Composable
fun CategorySelector(
    categories: List<String>,
    selectedCategory: String?,
    onCategorySelect: (String?) -> Unit
) {
    val items = listOf("All") + categories
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(items) { category ->
            val isSelected = category == selectedCategory
            FilterChip(
                selected = isSelected,
                onClick = { onCategorySelect(category) },
                label = { Text(category, fontSize = 13.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                shape = RoundedCornerShape(16.dp),
                border = null,
                modifier = Modifier.testTag("category_chip_$category")
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteGridView(
    notes: List<Note>,
    onNoteClick: (String) -> Unit,
    onToggleFavorite: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onDuplicate: (Note) -> Unit,
    onArchiveToggle: (Note) -> Unit,
    onTrashToggle: (Note) -> Unit,
    onDeletePermanent: (Note) -> Unit,
    isInTrashTab: Boolean
) {
    var contextMenuNote by remember { mutableStateOf<Note?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(notes, key = { it.id }) { note ->
                // Color formatting
                val cardColor = Color(note.color)
                
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onNoteClick(note.id) },
                            onLongClick = { contextMenuNote = note }
                        )
                        .testTag("note_card_${note.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = note.category,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.6f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (note.isPinned) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = "Pinned Note",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (note.isFavorite) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = "Favorite Note",
                                        tint = Color.Red,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = if (note.title.isBlank()) "Untitled Note" else note.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black.copy(alpha = 0.75f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Custom Date Display
                        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                        Text(
                            text = sdf.format(Date(note.updatedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black.copy(alpha = 0.4f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Context Menu Dropdown
        contextMenuNote?.let { note ->
            AlertDialog(
                onDismissRequest = { contextMenuNote = null },
                title = { Text(text = note.title.ifBlank { "Smart Note" }) },
                text = { Text("Choose a fast action to execute on this note.") },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!isInTrashTab) {
                            TextButton(
                                onClick = {
                                    onTogglePin(note)
                                    contextMenuNote = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.PushPin, contentDescription = "Pin")
                                    Text(if (note.isPinned) "Unpin Note" else "Pin Note")
                                }
                            }

                            TextButton(
                                onClick = {
                                    onToggleFavorite(note)
                                    contextMenuNote = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Favorite, contentDescription = "Fav")
                                    Text(if (note.isFavorite) "Remove Favorite" else "Favorite Note")
                                }
                            }

                            TextButton(
                                onClick = {
                                    onArchiveToggle(note)
                                    contextMenuNote = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Archive, contentDescription = "Archive")
                                    Text(if (note.isArchived) "Send to Dashboard" else "Archive Note")
                                }
                            }

                            TextButton(
                                onClick = {
                                    onDuplicate(note)
                                    contextMenuNote = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate")
                                    Text("Duplicate Note")
                                }
                            }
                        }

                        TextButton(
                            onClick = {
                                onTrashToggle(note)
                                contextMenuNote = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(if (note.inTrash) Icons.Default.Restore else Icons.Default.Delete, contentDescription = "Trash Action")
                                Text(if (note.inTrash) "Restore from Trash" else "Move to Trash")
                            }
                        }

                        if (isInTrashTab) {
                            TextButton(
                                onClick = {
                                    onDeletePermanent(note)
                                    contextMenuNote = null
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = "Delete Forever")
                                    Text("Permanently Delete")
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, description: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "Empty",
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SettingsTab(
    viewModel: NotesViewModel,
    context: Context,
    onOpenBackupDialog: () -> Unit
) {
    val pinSet by viewModel.pinSet.collectAsState()
    var showPinDialog by remember { mutableStateOf(false) }
    var inputPinValue by remember { mutableStateOf("") }
    var pinDialogMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "App Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Application Theme",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose light, dark, or system default visual appearance style.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(12.dp))

                val themeMode by viewModel.themeMode.collectAsState()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val modes = listOf("system" to "System", "light" to "Light", "dark" to "Dark")
                    modes.forEach { (key, label) ->
                        val isSelected = themeMode == key
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.updateThemeMode(key) },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Sponsored Ads",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Enable helpful premium workspace & utility sponsor ads on the dashboard.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    val adsEnabled by viewModel.adsEnabled.collectAsState()
                    Switch(
                        checked = adsEnabled,
                        onCheckedChange = { viewModel.toggleAds(it) }
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "App Lock (PIN)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (pinSet != null) "Secure lock is active. Notes are secured offline." else "Lock is inactive. Set a security PIN to secure notes from prying eyes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                Button(
                    onClick = {
                        if (pinSet != null) {
                            viewModel.removePin()
                            Toast.makeText(context, "Secure screen lock disabled", Toast.LENGTH_SHORT).show()
                        } else {
                            pinDialogMessage = "Create 4-digit PIN Code"
                            inputPinValue = ""
                            showPinDialog = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pinSet != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = if (pinSet != null) Icons.Default.LockOpen else Icons.Default.Lock,
                        contentDescription = "PIN"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (pinSet != null) "Disable PIN Lock" else "Setup Security PIN")
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Offline Backup & Restore",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Backup notes to secure JSON files, copy backup data, or restore previously generated notes to any active Android device instantly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onOpenBackupDialog,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(imageVector = Icons.Default.CloudSync, contentDescription = "Backup and restore")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Manage Backups")
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        
        Text(
            text = "Smart Notes AI • Production Build v1.0",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(pinDialogMessage) },
            text = {
                Column {
                    Text("Choose a 4-digit numeric PIN code:")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = inputPinValue,
                        onValueChange = {
                            if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                inputPinValue = it
                            }
                        },
                        singleLine = true,
                        placeholder = { Text("e.g. 1234") },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodyLarge
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (inputPinValue.length == 4) {
                            viewModel.createPin(inputPinValue)
                            Toast.makeText(context, "Secure Lock PIN Setup is complete!", Toast.LENGTH_SHORT).show()
                            showPinDialog = false
                        } else {
                            Toast.makeText(context, "PIN must be exactly 4 digits", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun AdBanner(viewModel: NotesViewModel, modifier: Modifier = Modifier) {
    val adsEnabled by viewModel.adsEnabled.collectAsState()
    if (!adsEnabled) return

    val context = LocalContext.current
    val adCampaigns = remember {
        listOf(
            Triple("Google Cloud Platform", "Build, test, and deploy applications on Google's secure infrastructure.", "Learn More"),
            Triple("Gemini Advanced AI", "Get access to Google's most capable AI models. Try free for 2 months.", "Try Now"),
            Triple("Google Workspace Premium", "Collaborate on Docs, Sheets, & Slides with secure custom domain email services.", "Get Started"),
            Triple("YouTube Premium Music", "Ad-free background streaming of millions of songs offline. Play now.", "Subscribe"),
            Triple("Android Studio Koala", "Download the latest stable IDE optimized for modern Jetpack Compose.", "Download")
        )
    }

    var currentAdIndex by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(6000) // Switch ads every 6 seconds
            currentAdIndex = (currentAdIndex + 1) % adCampaigns.size
        }
    }

    val activeAd = adCampaigns[currentAdIndex]

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable {
                Toast.makeText(context, "Redirecting to Sponsor: ${activeAd.first}...", Toast.LENGTH_SHORT).show()
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // "Ad" badge mimicking Google AdMob Ads
            Box(
                modifier = Modifier
                    .background(Color(0xFFFBC02D), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "AD",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = activeAd.first,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeAd.second,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    Toast.makeText(context, "Opening Sponsored link: ${activeAd.first}", Toast.LENGTH_SHORT).show()
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.height(28.dp)
            ) {
                Text(
                    text = activeAd.third,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}


