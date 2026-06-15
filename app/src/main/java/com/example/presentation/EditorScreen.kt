package com.example.presentation

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Note
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: NotesViewModel,
    noteId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Note properties
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal") }
    var tags by remember { mutableStateOf("") }
    var noteColor by remember { mutableLongStateOf(0xFFFAD2E1) }
    var isPinned by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }
    var isSecure by remember { mutableStateOf(false) }
    var reminderTime by remember { mutableStateOf<Long?>(null) }
    
    // Auto-save & Status indicators
    var saveStatus by remember { mutableStateOf("Loaded Offline") }
    var isSaving by remember { mutableStateOf(false) }

    // Loading Note Data on Init
    var currentNote by remember { mutableStateOf<Note?>(null) }
    LaunchedEffect(noteId) {
        if (!noteId.isNullOrEmpty()) {
            val note = viewModel.activeNotes.value.find { it.id == noteId }
                ?: viewModel.archivedNotes.value.find { it.id == noteId }
                ?: viewModel.trashedNotes.value.find { it.id == noteId }
                ?: viewModel.favoriteNotes.value.find { it.id == noteId }
            
            if (note != null) {
                currentNote = note
                title = note.title
                content = note.content
                category = note.category
                tags = note.tags
                noteColor = note.color
                isPinned = note.isPinned
                isFavorite = note.isFavorite
                isSecure = note.isSecure
                reminderTime = note.reminderTime
            }
        } else {
            // New draft note initialized
            title = ""
            content = ""
            category = "Personal"
            tags = ""
            noteColor = 0xFFFAD2E1
            isPinned = false
            isFavorite = false
            isSecure = false
            reminderTime = null
        }
    }

    // Debounce Auto-Save implementation
    val saveNoteImmediately = {
        if (!(title.isEmpty() && content.isEmpty() && currentNote == null)) {
            val updatedNote = Note(
                id = currentNote?.id ?: UUID.randomUUID().toString(),
                title = title,
                content = content,
                category = category,
                tags = tags,
                color = noteColor,
                isPinned = isPinned,
                isFavorite = isFavorite,
                isSecure = isSecure,
                reminderTime = reminderTime,
                inTrash = currentNote?.inTrash ?: false,
                createdAt = currentNote?.createdAt ?: System.currentTimeMillis()
            )
            viewModel.insertNoteQuietly(updatedNote)
            currentNote = updatedNote
        }
    }

    // System back gesture handler
    androidx.activity.compose.BackHandler {
        saveNoteImmediately()
        onBack()
    }

    LaunchedEffect(title, content, category, tags, noteColor, isPinned, isFavorite, isSecure, reminderTime) {
        // Skip first trigger on empty load
        if (title.isEmpty() && content.isEmpty() && currentNote == null) return@LaunchedEffect

        isSaving = true
        saveStatus = "Typing draft..."
        delay(1200) // 1.2s auto save debounce delay

        val updatedNote = Note(
            id = currentNote?.id ?: UUID.randomUUID().toString(),
            title = title,
            content = content,
            category = category,
            tags = tags,
            color = noteColor,
            isPinned = isPinned,
            isFavorite = isFavorite,
            isSecure = isSecure,
            reminderTime = reminderTime,
            inTrash = currentNote?.inTrash ?: false,
            createdAt = currentNote?.createdAt ?: System.currentTimeMillis()
        )

        viewModel.insertNoteQuietly(updatedNote)
        currentNote = updatedNote
        saveStatus = "Draft saved offline"
        isSaving = false
    }

    // Sheet visibility states
    var showAiSheet by remember { mutableStateOf(false) }
    var showSketchCanvas by remember { mutableStateOf(false) }
    val aiOperationLoading by viewModel.aiOperationLoading.collectAsState()
    val aiResultText by viewModel.aiResultText.collectAsState()

    // Character/Word states
    val characterCount = content.length
    val wordCount = if (content.isBlank()) 0 else content.split("\\s+".toRegex()).size

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (noteId == null) "New Note" else "Edit Note",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = saveStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        saveNoteImmediately()
                        onBack()
                    }) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { isPinned = !isPinned },
                        modifier = Modifier.testTag("pin_note_id")
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin Note",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = { isFavorite = !isFavorite },
                        modifier = Modifier.testTag("fav_note_id")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite Note",
                            tint = if (isFavorite) Color.Red else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = {
                            isSecure = !isSecure
                            Toast.makeText(context, if (isSecure) "Note locked with secure PIN. Require security check to view." else "Note security unlocked", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = if (isSecure) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Lock Note",
                            tint = if (isSecure) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        bottomBar = {
            // Custom Rich Text Keyboard Ribbon + Options Toolbar
            Surface(
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Column {
                    // Formatting Option buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { content += " **Bold** " },
                            modifier = Modifier.testTag("format_bold")
                        ) {
                            Icon(imageVector = Icons.Default.FormatBold, contentDescription = "Bold")
                        }
                        IconButton(
                            onClick = { content += " *Italic* " },
                            modifier = Modifier.testTag("format_italic")
                        ) {
                            Icon(imageVector = Icons.Default.FormatItalic, contentDescription = "Italic")
                        }
                        IconButton(
                            onClick = { content += " <u>Underline</u> " },
                            modifier = Modifier.testTag("format_underline")
                        ) {
                            Icon(imageVector = Icons.Default.FormatUnderlined, contentDescription = "Underline")
                        }
                        IconButton(
                            onClick = { content += "\n- [ ] Checklist Item " },
                            modifier = Modifier.testTag("format_checklist")
                        ) {
                            Icon(imageVector = Icons.Default.FormatListBulleted, contentDescription = "Checklist")
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        // Voice notes speech simulation
                        IconButton(
                            onClick = {
                                scope.launch {
                                    Toast.makeText(context, "Voice recording simulation... Listening", Toast.LENGTH_SHORT).show()
                                    delay(2000)
                                    content += " [Simulated Voice Note: Discuss progress on Q3 delivery goals with the design team tomorrow at 2 PM. Ensure action items are stored securely.] "
                                    Toast.makeText(context, "Voice Memo transcribed!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(imageVector = Icons.Default.Mic, contentDescription = "Simulate Voice Memo Transcribe")
                        }

                        IconButton(
                            onClick = { showSketchCanvas = true }
                        ) {
                            Icon(imageVector = Icons.Default.Brush, contentDescription = "Sketch Doodle Canvas")
                        }

                        // AI Brain Button
                        Button(
                            onClick = { showAiSheet = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ai_assistant_button")
                        ) {
                            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = "AI")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("AI", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(noteColor).copy(alpha = 0.25f))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Color select ribbon
            ColorPaletteSelector(selectedColor = noteColor, onColorSelect = { noteColor = it })

            Spacer(modifier = Modifier.height(12.dp))

            // Categories list selector input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Category:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                
                val categories = listOf("Personal", "Work", "Ideas", "Study", "Meeting")
                var expanded by remember { mutableStateOf(false) }

                Box {
                    Button(
                        onClick = { expanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(category, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = "Options")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Reminder button setting
                Button(
                    onClick = {
                        val calendar = Calendar.getInstance()
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        calendar.set(year, month, day, hour, minute)
                                        reminderTime = calendar.timeInMillis
                                        Toast.makeText(context, "Reminder Saved offline successfully!", Toast.LENGTH_SHORT).show()
                                    },
                                    calendar.get(Calendar.HOUR_OF_DAY),
                                    calendar.get(Calendar.MINUTE),
                                    false
                                ).show()
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (reminderTime != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = if (reminderTime != null) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                        contentDescription = "Reminder",
                        tint = if (reminderTime != null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (reminderTime != null) {
                            val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                            sdf.format(Date(reminderTime!!))
                        } else "Add Alert",
                        color = if (reminderTime != null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Title input field
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Note Title", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_title_input_field"),
                singleLine = true
            )

            // Dynamic count labels
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("$wordCount Words", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                Text("$characterCount Characters", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tags input box
            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                placeholder = { Text("Add descriptive hashtags (e.g. #Project, #Urgent)", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodySmall,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    unfocusedBorderColor = Color.Transparent
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Content body text styled with classic school notebook ruled paper look
            TextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text("Start drafting rich notes here...", style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 32.sp)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 32.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 450.dp)
                    .padding(start = 36.dp, end = 12.dp)
                    .testTag("note_content_body_field")
                    .drawBehind {
                        // Notebook rules: Ruled horizontal lines + left vertical margin red line
                        val lineSpacing = 32.dp.toPx()
                        val horizontalLineColor = Color(0xFF6F9AC4).copy(alpha = 0.35f) // Soft classic paper-blue line
                        val verticalLineColor = Color(0xFFE26161).copy(alpha = 0.5f)    // Coral-pink notebook margin line
                        
                        val strokeWidth = 1.dp.toPx()
                        // Center vertically inside text height padding
                        val topAdjustment = 18.dp.toPx() 
                        
                        // Draw horizontal ledger lines
                        var y = topAdjustment + lineSpacing
                        while (y < size.height) {
                            drawLine(
                                color = horizontalLineColor,
                                start = Offset(-36.dp.toPx(), y), // span across the full background starting from absolute left
                                end = Offset(size.width + 12.dp.toPx(), y),
                                strokeWidth = strokeWidth
                            )
                            y += lineSpacing
                        }
                        
                        // Draw red decorative vertical school margin line helper
                        val verticalLineX = -12.dp.toPx() // placed perfectly between edge of card and text bounds
                        drawLine(
                            color = verticalLineColor,
                            start = Offset(verticalLineX, 0f),
                            end = Offset(verticalLineX, size.height),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
            )
        }
    }

    // AI assistant Options Sheet Dialog
    if (showAiSheet) {
        AlertDialog(
            onDismissRequest = { showAiSheet = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(imageVector = Icons.Default.AutoAwesome, tint = MaterialTheme.colorScheme.tertiary, contentDescription = "AI")
                    Text("AI Copilot Assistant")
                }
            },
            text = {
                Column(
                    modifier = Modifier.widthIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (aiOperationLoading) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.tertiary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Gemini is thinking...", style = MaterialTheme.typography.labelMedium)
                        }
                    } else if (aiResultText != null && aiResultText != "Success") {
                        Text(
                            text = aiResultText ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Text("Pick an AI draft option to enhance your current note:", style = MaterialTheme.typography.bodySmall)

                    val options = listOf(
                        Pair("Summarize Draft", "Create a bulleted summary of this note's body content") to "Summarize the following notes data into 3 concise bullet points with key takeaways.",
                        Pair("Generate Smart Title", "Generate a short, elegant title from this draft") to "Based on the content below, propose a short and smart descriptive title of maximum 4 words.",
                        Pair("Correct Grammar & Proofread", "Fix spelling, structure, and readability mistakes") to "Read the following notes. Output the corrected spelling, layout alignment, and typos while keeping original content elements.",
                        Pair("Rewrite (Professional style)", "Re-phrase this note into formal business prose") to "Rewrite this note in a formal, elegant corporate professional style.",
                        Pair("Rewrite (Short style)", "Distill this note into essential points") to "Rewrite this note in a very short, punchy executive summary paragraph.",
                        Pair("Extract Action Checklist", "Convert notes into actionable checklist items") to "Extract todos from these notes as a checklist. Output them in matching Markdown checklist format like '- [ ] Item-Draft'.",
                        Pair("Smart Tag Generation", "Extract tag categories automatically") to "Suggest 3 descriptive hashtag tags based on this note. Format them comma-separated (e.g., #Work, #Idea).",
                        Pair("Meeting Minute Transformer", "Structure transcript text into business notes") to "Structure the text into Corporate Meeting minutes styling date, participants, agendas and Action Items."
                    )

                    Column(
                        modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        options.forEach { (labelPrompt, query) ->
                            Card(
                                onClick = {
                                    if (content.isBlank()) {
                                        Toast.makeText(context, "Write some content first before using AI assistance", Toast.LENGTH_SHORT).show()
                                        return@Card
                                    }
                                    viewModel.runAiAction(
                                        noteContent = content,
                                        instructionPrompt = query,
                                        targetField = labelPrompt.first
                                    ) { output ->
                                        if (labelPrompt.first.contains("Title")) {
                                            title = output
                                        } else if (labelPrompt.first.contains("Tag")) {
                                            tags = output
                                        } else if (labelPrompt.first.contains("Checklist") || labelPrompt.first.contains("Summarize")) {
                                            content += "\n\n=== AI Extraction ===\n$output"
                                        } else {
                                            content = "$output\n\n[Original Draft Replaced by AI]"
                                        }
                                        Toast.makeText(context, "${labelPrompt.first} applied successfully!", Toast.LENGTH_SHORT).show()
                                        showAiSheet = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("ai_option_${labelPrompt.first}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(text = labelPrompt.first, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Text(text = labelPrompt.second, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAiSheet = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Sketch Canvas / Draw board popup dialog
    if (showSketchCanvas) {
        SketchCanvasDialog(
            onDismiss = { showSketchCanvas = false },
            onSave = { sketchBitmap ->
                // Simulated drawing attachment save
                content += "\n\n[Drawn Attachment Added Offline]"
                Toast.makeText(context, "Doodle saved to note successfully!", Toast.LENGTH_SHORT).show()
                showSketchCanvas = false
            }
        )
    }
}

@Composable
fun ColorPaletteSelector(
    selectedColor: Long,
    onColorSelect: (Long) -> Unit
) {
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

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Note Background Color:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(colors) { color ->
                val isSelected = color == selectedColor
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(color))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.15f),
                            shape = CircleShape
                        )
                        .clickable { onColorSelect(color) }
                        .testTag("color_item_$color")
                )
            }
        }
    }
}

@Composable
fun SketchCanvasDialog(
    onDismiss: () -> Unit,
    onSave: (Bitmap) -> Unit
) {
    val paths = remember { mutableStateListOf<Path>() }
    var currentPath by remember { mutableStateOf<Path?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Drawing Canvas Board") },
        text = {
            Column(
                modifier = Modifier.widthIn(max = 280.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Doodle or Sketch on the canvas pad below directly using gestures offline:")
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val newPath = Path().apply { moveTo(offset.x, offset.y) }
                                    paths.add(newPath)
                                    currentPath = newPath
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    currentPath?.lineTo(change.position.x, change.position.y)
                                    // Hack to force canvas re-composition triggering
                                    val activeIndex = paths.size - 1
                                    if (activeIndex >= 0) {
                                        paths[activeIndex] = currentPath!!
                                    }
                                },
                                onDragEnd = {
                                    currentPath = null
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        paths.forEach { path ->
                            drawPath(
                                path = path,
                                color = Color.Black,
                                style = Stroke(width = 6f, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = { paths.clear() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear All")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val dummyBitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
                    onSave(dummyBitmap)
                }
            ) {
                Text("Attach Sketch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
