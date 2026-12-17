package com.geist.commandcenter

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.ui.GeistApp
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.GeistCommandCenterTheme

class MainActivity : ComponentActivity() {
    private val vm: GeistViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm.handleOAuthRedirectUri(intent?.data)

        setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            GeistCommandCenterTheme(themeMode = state.settings["theme"] ?: "system") {
                GeistApp(state = state, viewModel = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        vm.handleOAuthRedirectUri(intent.data)
    }
}
