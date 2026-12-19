package com.geist.commandcenter

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.ui.GeistApp
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.GeistCommandCenterTheme

class MainActivity : ComponentActivity() {
    private val vm: GeistViewModel by viewModels()

    private fun handleDeepLinkOrOAuth(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme == "com.geist.commandcenter") {
            when (uri.host) {
                "tab" -> {
                    val tabName = uri.lastPathSegment.orEmpty()
                    if (tabName.isNotBlank()) vm.requestNavigateTab(tabName)
                }
                "profile" -> {
                    val profileId = uri.lastPathSegment.orEmpty()
                    if (profileId.isNotBlank()) vm.saveSetting("activeFamilyProfile", profileId.lowercase())
                }
                "hop-in" -> {
                    val sub = uri.lastPathSegment.orEmpty()
                    vm.requestOpenWave2Sheet(if (sub == "home") "hop-in-home" else "hop-in")
                }
                "action" -> {
                    when (uri.lastPathSegment) {
                        "scan" -> vm.requestOpenWave2Sheet("scan")
                        "quick-punch" -> vm.handleQuickPunchShortcut()
                    }
                }
            }
            return
        }
        vm.handleOAuthRedirectUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkOrOAuth(intent?.data)
        if (intent?.data?.scheme == "com.geist.commandcenter" ||
            intent?.data?.scheme?.startsWith("com.googleusercontent.apps.") == true
        ) {
            intent?.data = null
        }

        setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            val themeMode = state.settings["theme"] ?: "system"
            val useDynamic = state.settings["dynamicColor"] == "true"
            val isDark = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                )
            }

            GeistCommandCenterTheme(
                themeMode = themeMode,
                dynamicColor = useDynamic,
            ) {
                GeistApp(state = state, viewModel = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkOrOAuth(intent.data)
        if (intent.data?.scheme == "com.geist.commandcenter" ||
            intent.data?.scheme?.startsWith("com.googleusercontent.apps.") == true
        ) {
            intent.data = null
        }
        setIntent(intent)
    }
}
