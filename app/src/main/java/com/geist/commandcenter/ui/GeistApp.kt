package com.geist.commandcenter.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.BuildConfig
import com.geist.commandcenter.ui.screens.AnchorJournalScreen
import com.geist.commandcenter.ui.screens.ClinicCommuteScreen
import com.geist.commandcenter.ui.screens.DowntimeLockerScreen
import com.geist.commandcenter.ui.screens.DowntimeQuickSheetContent
import com.geist.commandcenter.ui.screens.FamilyHubScreen
import com.geist.commandcenter.ui.screens.GoogleHubScreen
import com.geist.commandcenter.ui.screens.WeeklyRhythmScreen
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500

enum class GeistTab(val label: String, val icon: ImageVector) {
    RHYTHM("Rhythm", Icons.Default.CalendarMonth),
    CLINIC("Clinic", Icons.Default.DirectionsCar),
    FAMILY("Family", Icons.Default.Groups),
    JOURNAL("Journal", Icons.Default.Book),
    LOCKER("Locker", Icons.Default.SportsEsports),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeistApp(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAllGoogleServices(context, silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var activeTab by remember { mutableStateOf(GeistTab.RHYTHM) }
    var showGoogleHub by remember { mutableStateOf(false) }
    var showQuickLockerSheet by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    val themeSetting = state.settings["theme"] ?: "system"
    val currentlyDark = when (themeSetting) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Forest800,
                    titleContentColor = Color.White,
                    actionIconContentColor = Gold400,
                    navigationIconContentColor = Gold400,
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        showGoogleHub = false
                        activeTab = GeistTab.RHYTHM
                    }) {
                        Icon(Icons.Default.Explore, contentDescription = "Geist Command Center")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Geist Command Center",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} · ${state.googleAccounts.size} Google Acct${if (state.googleAccounts.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD5E6DC),
                        )
                    }
                },
                actions = {
                    // Multi-Account Google Workspace & Pixel Hub button with account count badge
                    IconButton(onClick = { showGoogleHub = !showGoogleHub }) {
                        if (state.googleAccounts.isNotEmpty()) {
                            BadgedBox(
                                badge = {
                                    Badge(containerColor = Gold500, contentColor = Color(0xFF14221B)) {
                                        Text("${state.googleAccounts.size}")
                                    }
                                }
                            ) {
                                Icon(Icons.Default.AccountCircle, contentDescription = "Google Accounts Hub")
                            }
                        } else {
                            Icon(Icons.Default.AccountCircle, contentDescription = "Connect Google Accounts")
                        }
                    }

                    if (activeTab != GeistTab.LOCKER && !showGoogleHub) {
                        IconButton(onClick = { showQuickLockerSheet = true }) {
                            Icon(Icons.Default.SportsEsports, contentDescription = "Quick Downtime Locker")
                        }
                    }
                    IconButton(onClick = { showUpdateDialog = true }) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = "App Updates")
                    }
                    IconButton(onClick = { viewModel.toggleTheme(currentlyDark) }) {
                        Icon(
                            imageVector = if (currentlyDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle theme",
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                GeistTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = !showGoogleHub && activeTab == tab,
                        onClick = {
                            showGoogleHub = false
                            activeTab = tab
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Automatic Update Available Banner when GitHub Release is newer
            val latest = updateState.latestInfo
            if (latest != null && latest.isNewer) {
                Surface(
                    color = Gold500,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showUpdateDialog = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color(0xFF14221B), modifier = Modifier.size(18.dp))
                            Text(
                                "Update ${latest.tagName} available — tap to install",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF14221B),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text("Install", style = MaterialTheme.typography.labelLarge, color = Color(0xFF14221B), fontWeight = FontWeight.Bold)
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                if (!state.isReady) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else if (showGoogleHub) {
                    GoogleHubScreen(
                        state = state,
                        viewModel = viewModel,
                        onClose = { showGoogleHub = false },
                    )
                } else {
                    when (activeTab) {
                        GeistTab.RHYTHM -> WeeklyRhythmScreen(
                            state = state,
                            viewModel = viewModel,
                            onNavigateTab = { activeTab = it },
                            onOpenGoogleHub = { showGoogleHub = true },
                        )
                        GeistTab.CLINIC -> ClinicCommuteScreen(state = state, viewModel = viewModel)
                        GeistTab.FAMILY -> FamilyHubScreen(state = state, viewModel = viewModel)
                        GeistTab.JOURNAL -> AnchorJournalScreen(state = state, viewModel = viewModel)
                        GeistTab.LOCKER -> DowntimeLockerScreen(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (showQuickLockerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickLockerSheet = false },
            sheetState = sheetState,
        ) {
            DowntimeQuickSheetContent(
                state = state,
                viewModel = viewModel,
                onOpenFullLocker = {
                    showQuickLockerSheet = false
                    showGoogleHub = false
                    activeTab = GeistTab.LOCKER
                },
            )
        }
    }

    if (showUpdateDialog) {
        var repoInput by remember(state.settings["updateRepoSlug"]) {
            mutableStateOf(
                state.settings["updateRepoSlug"]?.takeIf { it.isNotBlank() }
                    ?: "geisty3-design/geist-command-center-android"
            )
        }
        val latest = updateState.latestInfo

        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text("App Auto-Update & Live Sync") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Installed Version: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        "Checks your GitHub Releases repo automatically on startup and downloads signed updates while keeping all Room SQLite data & Google account connections intact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("GitHub Repo (owner/geist-command-center-android)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (updateState.statusMessage.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                updateState.statusMessage,
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    if (updateState.downloading) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Forest800,
                        )
                        Text("${updateState.downloadProgress}% downloaded", style = MaterialTheme.typography.labelSmall)
                    }

                    if (latest != null && latest.isNewer && latest.apkDownloadUrl.isNotBlank()) {
                        Button(
                            onClick = { viewModel.downloadAndInstallUpdate(context, latest.apkDownloadUrl) },
                            enabled = !updateState.downloading,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF14221B)),
                        ) {
                            Text("Download & Install ${latest.tagName}")
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.refreshPhillyScoresLive(silent = false) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Refresh Live ESPN Philly Scores Now")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.checkForAppUpdate(repoInput, silent = false) },
                    enabled = !updateState.checking && !updateState.downloading,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Text(if (updateState.checking) "Checking..." else "Check Updates")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.saveSetting("updateRepoSlug", repoInput.trim())
                    showUpdateDialog = false
                }) { Text("Close") }
            },
        )
    }
}
