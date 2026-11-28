package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.SurveyViewModel
import com.example.ui.screens.SurveyScreen
import com.example.ui.theme.CustomerSurveyTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SurveyViewModel by viewModels {
        val app = application as CustomerSurveyApplication
        SurveyViewModel.Factory(
            repository = app.surveyRepository,
            networkMonitor = app.networkMonitor
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CustomerSurveyTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SurveyScreen(
                    uiState = uiState,
                    viewModel = viewModel
                )
            }
        }
    }
}
