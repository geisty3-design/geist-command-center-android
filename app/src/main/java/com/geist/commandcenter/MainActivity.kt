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
                        "pin-kia" -> vm.requestNavigateTab("DRIVING")
                        "brain-dump" -> vm.requestNavigateTab("RHYTHM")
                    }
                }
            }
            return
        }
        vm.handleOAuthRedirectUri(uri)
    }

    private fun handleIncomingShareIfPresent(incoming: Intent?) {
        if (incoming == null || incoming.action != Intent.ACTION_SEND) return
        val subject = incoming.getStringExtra(Intent.EXTRA_SUBJECT)
            ?: incoming.getStringExtra(Intent.EXTRA_TITLE)
        val plainText = incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val htmlText = incoming.getStringExtra(Intent.EXTRA_HTML_TEXT)
        val refHost = runCatching { referrer?.host.orEmpty() }.getOrDefault("")
        vm.receiveIncomingShare(
            subject = subject,
            rawText = plainText,
            htmlText = htmlText,
            referrerPackageOrHost = refHost,
        )
        incoming.action = null
        incoming.removeExtra(Intent.EXTRA_TEXT)
        incoming.removeExtra(Intent.EXTRA_HTML_TEXT)
        incoming.removeExtra(Intent.EXTRA_SUBJECT)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkOrOAuth(intent?.data)
        handleIncomingShareIfPresent(intent)
        if (intent?.data?.scheme == "com.geist.commandcenter" ||
            intent?.data?.scheme?.startsWith("com.googleusercontent.apps.") == true
        ) {
            intent?.data = null
        }

        setContent {
            val state by vm.uiState.collectAsStateWithLifecycle()
            val themeMode = state.settings["theme"] ?: "system"
            val useDynamic = state.settings["dynamicColor"] != "false"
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
        handleIncomingShareIfPresent(intent)
        if (intent.data?.scheme == "com.geist.commandcenter" ||
            intent.data?.scheme?.startsWith("com.googleusercontent.apps.") == true
        ) {
            intent.data = null
        }
        setIntent(intent)
    }
}
