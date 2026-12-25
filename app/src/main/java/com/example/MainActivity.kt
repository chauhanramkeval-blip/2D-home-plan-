package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.FloorPlanViewModel
import com.example.ui.screens.MainFloorPlanScreen
import com.example.ui.theme.NakshaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: FloorPlanViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NakshaTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                MainFloorPlanScreen(
                    uiState = uiState,
                    viewModel = viewModel
                )
            }
        }
    }
}
