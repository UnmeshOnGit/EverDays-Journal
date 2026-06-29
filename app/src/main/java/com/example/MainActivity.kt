package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.screens.MainContainerScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.JournalViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Full Edge-to-Edge display support
        enableEdgeToEdge()

        // Fetch our singleton repository from manual AppContainer
        val app = application as JournalApplication
        val repository = app.container.repository

        // Load the view model with our custom manual Factory
        val viewModel: JournalViewModel by viewModels {
            JournalViewModel.Factory(app, repository)
        }

        setContent {
            val settings by viewModel.settings.collectAsState()

            // Pass the user configured Theme instantly to style all Material 3 surfaces
            MyApplicationTheme(theme = settings.theme) {
                MainContainerScreen(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
