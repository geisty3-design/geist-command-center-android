package com.geist.commandcenter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.geist.commandcenter.ui.GeistApp
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.GeistCommandCenterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: GeistViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            GeistCommandCenterTheme(themeMode = state.settings["theme"] ?: "system") {
                GeistApp(state = state, viewModel = vm)
            }
        }
    }
}
