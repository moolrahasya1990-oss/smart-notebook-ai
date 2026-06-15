package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.example.presentation.EditorScreen
import com.example.presentation.HomeScreen
import com.example.presentation.NotesViewModel
import com.example.presentation.PINLockScreen
import com.example.ui.theme.MyApplicationTheme

sealed class Screen {
    object Lock : Screen()
    object Home : Screen()
    data class Editor(val noteId: String? = null) : Screen()
}

class MainActivity : ComponentActivity() {
    private val viewModel: NotesViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val isDarkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = isDarkTheme) {
                // Reactive State routing
                val isUserAuthenticated by viewModel.isUserAuthenticated.collectAsState()
                val pinSet by viewModel.pinSet.collectAsState()
                
                var currentScreen by rememberSaveable { 
                    mutableStateOf<String>("home") // "lock", "home", "editor"
                }
                var selectedEditingNoteId by rememberSaveable { 
                    mutableStateOf<String?>(null) 
                }

                // If PIN is set and user is not authenticated, override current route to show Lock screen
                val activeView = if (pinSet != null && !isUserAuthenticated) {
                    "lock"
                } else {
                    currentScreen
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AnimatedContent(
                        targetState = activeView,
                        transitionSpec = {
                            fadeIn() togetherWith fadeOut()
                        },
                        label = "ScreenTransition"
                    ) { targetScreen ->
                        when (targetScreen) {
                            "lock" -> {
                                PINLockScreen(
                                    viewModel = viewModel,
                                    modifier = Modifier.padding(innerPadding),
                                    onSuccess = {
                                        Toast.makeText(this@MainActivity, "Access Unlocked!", Toast.LENGTH_SHORT).show()
                                        currentScreen = "home"
                                    }
                                )
                            }
                            "home" -> {
                                HomeScreen(
                                    viewModel = viewModel,
                                    onNoteClick = { noteId ->
                                        // Open note in Editor
                                        selectedEditingNoteId = noteId
                                        currentScreen = "editor"
                                    },
                                    onAddNoteClick = {
                                        selectedEditingNoteId = null
                                        currentScreen = "editor"
                                    },
                                    modifier = Modifier.padding(innerPadding)
                                )
                            }
                            "editor" -> {
                                EditorScreen(
                                    viewModel = viewModel,
                                    noteId = selectedEditingNoteId,
                                    onBack = {
                                        currentScreen = "home"
                                    },
                                    modifier = Modifier.padding(innerPadding)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Lock app on background stop for enhanced security
        viewModel.lockApp()
    }
}
