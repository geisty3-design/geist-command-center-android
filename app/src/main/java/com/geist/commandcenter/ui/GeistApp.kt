package com.geist.commandcenter.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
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
import com.geist.commandcenter.data.FamilyProfile
import com.geist.commandcenter.ui.components.FloatingUndoBanner
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.screens.CameraOcrScannerModalSheet
import com.geist.commandcenter.ui.screens.CleanMaterialFamilyScreen
import com.geist.commandcenter.ui.screens.CleanMaterialHomeScreen
import com.geist.commandcenter.ui.screens.CleanMaterialMoreScreen
import com.geist.commandcenter.ui.screens.CleanMaterialScoutingScreen
import com.geist.commandcenter.ui.screens.CleanMaterialWorkScreen
import com.geist.commandcenter.ui.screens.CleanNavDestination
import com.geist.commandcenter.ui.screens.FamilyPortabilityCenterDialog
import com.geist.commandcenter.ui.screens.FloatShiftWhatIfModalSheet
import com.geist.commandcenter.ui.screens.GlobalCommandSearchDialog
import com.geist.commandcenter.ui.screens.GoogleHubScreen
import com.geist.commandcenter.ui.screens.HopInCommuteModalSheet
import com.geist.commandcenter.ui.screens.IncomingDreambeansJournalShareSheet
import com.geist.commandcenter.ui.screens.MeritBadgeCounselorDeckModalSheet
import com.geist.commandcenter.ui.screens.MomDonnaSimpleSupportScreen
import com.geist.commandcenter.ui.screens.PixelWatchCompanionModalSheet
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

// Preserved enum entries for deep-link, shortcut, and search compatibility
enum class GeistTab(val label: String, val icon: ImageVector) {
    RHYTHM("Home", Icons.Default.Home),
    WORK("Work", Icons.Default.Work),
    DRIVING("Driving", Icons.Default.DirectionsCar),
    SCOUTING("Scouting", Icons.Default.Explore),
    CALENDAR("Calendar", Icons.Default.CalendarMonth),
    CLOCK("Clock", Icons.Default.Schedule),
    CLINIC("Clinics", Icons.Default.DirectionsCar),
    FAMILY("Family", Icons.Default.Groups),
    PLAYSTATION("PlayStation", Icons.Default.SportsEsports),
    JOURNAL("Journal", Icons.Default.Book),
    LOCKER("Philly", Icons.Default.Dashboard),
}

private enum class PrimaryCleanTab(val id: String, val label: String, val icon: ImageVector) {
    HOME("HOME", "Home", Icons.Default.Home),
    WORK("WORK", "Work", Icons.Default.Schedule),
    SCOUTING("SCOUTING", "Scouting", Icons.Default.Explore),
    FAMILY("FAMILY", "Family", Icons.Default.Groups),
    MORE("MORE", "More", Icons.Default.Apps),
}

@Composable
fun GeistApp(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()
    val requestedTab by viewModel.requestedTab.collectAsStateWithLifecycle()
    val requestedWave2Sheet by viewModel.requestedWave2Sheet.collectAsStateWithLifecycle()
    val undoMessage by viewModel.undoMessage.collectAsStateWithLifecycle()
    val incomingShareDraft by viewModel.incomingShareDraft.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAllGoogleServices(context, silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // One-time v9.0.0 automatic demo/sample cleanup (preserves 100% of Chad's real records)
    LaunchedEffect(state.isReady) {
        if (state.isReady && state.settings["cleanMaterialYou_v900"] != "true") {
            viewModel.saveSetting("cleanMaterialYou_v900", "true")
            if (state.settings["dynamicColor"].isNullOrBlank()) {
                viewModel.saveSetting("dynamicColor", "true")
            }
            viewModel.purgeSampleDataAndResync(context)
        }
    }

    val activeProfile = remember(state.settings["activeFamilyProfile"]) {
        FamilyProfile.fromId(state.settings["activeFamilyProfile"])
    }
    val savedVaultPin = state.settings["vaultPin"].orEmpty()
    val vaultBiometricOn = state.settings["vaultBiometricEnabled"] == "true"
    val vaultProtectionActive = vaultBiometricOn || savedVaultPin.isNotBlank()
    var vaultUnlocked by remember(vaultProtectionActive) {
        mutableStateOf(!vaultProtectionActive)
    }

    val visibleTabs = remember(activeProfile) {
        when (activeProfile) {
            FamilyProfile.YOU -> listOf(
                PrimaryCleanTab.HOME,
                PrimaryCleanTab.WORK,
                PrimaryCleanTab.SCOUTING,
                PrimaryCleanTab.FAMILY,
                PrimaryCleanTab.MORE,
            )
            FamilyProfile.ALYSSA -> listOf(
                PrimaryCleanTab.FAMILY,
                PrimaryCleanTab.SCOUTING,
                PrimaryCleanTab.MORE,
            )
            FamilyProfile.AUBREE, FamilyProfile.CHASE -> listOf(
                PrimaryCleanTab.SCOUTING,
                PrimaryCleanTab.FAMILY,
            )
            FamilyProfile.DONNA -> listOf(PrimaryCleanTab.FAMILY)
        }
    }

    var currentTab by remember(activeProfile) { mutableStateOf(visibleTabs.first()) }
    var workSection by remember { mutableStateOf("clock") }
    var scoutingSection by remember { mutableStateOf("kids") }
    var familySection by remember { mutableStateOf("list") }
    var moreSection by remember { mutableStateOf("kia") }

    var showGoogleHub by remember { mutableStateOf(false) }
    var showFamilyPortabilityHub by remember { mutableStateOf(false) }
    var showWatchCompanionSheet by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showCameraScannerSheet by remember { mutableStateOf(false) }
    var showHopInSheet by remember { mutableStateOf(false) }
    var hopInForceHome by remember { mutableStateOf(false) }
    var showWhatIfSheet by remember { mutableStateOf(false) }
    var whatIfClinicId by remember { mutableStateOf("lancaster") }
    var showCounselorDeckSheet by remember { mutableStateOf(false) }
    var counselorDeckBadgeId by remember { mutableStateOf("first-aid") }

    fun navigateToClean(dest: CleanNavDestination) {
        showGoogleHub = false
        when (dest.tab) {
            "HOME" -> currentTab = PrimaryCleanTab.HOME
            "WORK" -> {
                if (dest.subSection.isNotBlank()) workSection = dest.subSection
                currentTab = PrimaryCleanTab.WORK
            }
            "SCOUTING" -> {
                if (dest.subSection.isNotBlank()) scoutingSection = dest.subSection
                currentTab = PrimaryCleanTab.SCOUTING
            }
            "FAMILY" -> {
                if (dest.subSection.isNotBlank()) familySection = dest.subSection
                currentTab = PrimaryCleanTab.FAMILY
            }
            "MORE" -> {
                if (dest.subSection.isNotBlank()) moreSection = dest.subSection
                currentTab = PrimaryCleanTab.MORE
            }
        }
    }

    fun mapLegacyGeistTab(tab: GeistTab) {
        when (tab) {
            GeistTab.RHYTHM -> navigateToClean(CleanNavDestination("HOME"))
            GeistTab.WORK, GeistTab.CLOCK -> navigateToClean(CleanNavDestination("WORK", "clock"))
            GeistTab.CLINIC -> navigateToClean(CleanNavDestination("WORK", "pay"))
            GeistTab.DRIVING -> navigateToClean(CleanNavDestination("MORE", "kia"))
            GeistTab.SCOUTING -> navigateToClean(CleanNavDestination("SCOUTING", "kids"))
            GeistTab.CALENDAR -> navigateToClean(CleanNavDestination("FAMILY", "calendar"))
            GeistTab.FAMILY -> navigateToClean(CleanNavDestination("FAMILY", "list"))
            GeistTab.JOURNAL, GeistTab.LOCKER -> navigateToClean(CleanNavDestination("FAMILY", "journal"))
            GeistTab.PLAYSTATION -> navigateToClean(CleanNavDestination("MORE", "ps5"))
        }
    }

    LaunchedEffect(requestedWave2Sheet) {
        val req = requestedWave2Sheet ?: return@LaunchedEffect
        when {
            req == "scan" -> {
                showCameraScannerSheet = true
                viewModel.consumeWave2Sheet()
            }
            req == "hop-in" -> {
                hopInForceHome = false
                showHopInSheet = true
                viewModel.consumeWave2Sheet()
            }
            req == "hop-in-home" -> {
                hopInForceHome = true
                showHopInSheet = true
                viewModel.consumeWave2Sheet()
            }
            req.startsWith("what-if") -> {
                whatIfClinicId = req.substringAfter(":", "lancaster").ifBlank { "lancaster" }
                showWhatIfSheet = true
                viewModel.consumeWave2Sheet()
            }
            req.startsWith("lesson-deck") -> {
                counselorDeckBadgeId = req.substringAfter(":", "first-aid").ifBlank { "first-aid" }
                showCounselorDeckSheet = true
                viewModel.consumeWave2Sheet()
            }
        }
    }

    LaunchedEffect(requestedTab) {
        val targetName = requestedTab ?: return@LaunchedEffect
        val matched = GeistTab.entries.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
        if (matched != null) {
            mapLegacyGeistTab(matched)
        }
        viewModel.consumeRequestedTab()
    }

    BackHandler(enabled = showGoogleHub || currentTab != visibleTabs.first()) {
        if (showGoogleHub) {
            showGoogleHub = false
        } else {
            currentTab = visibleTabs.first()
        }
    }

    val greetingLine = remember {
        val hr = LocalTime.now().hour
        val greet = when {
            hr < 12 -> "Good morning"
            hr < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        val dayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        "$greet · $dayStr"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    showGoogleHub = false
                                    currentTab = visibleTabs.first()
                                }
                        ) {
                            Text(
                                text = if (currentTab == PrimaryCleanTab.HOME) "Geist" else currentTab.label,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (activeProfile == FamilyProfile.YOU) greetingLine else "${activeProfile.shortLabel} · $greetingLine",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activeProfile.isVaultOwner) {
                                IconButton(onClick = { showGlobalSearch = true }) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = "Search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(onClick = { showFamilyPortabilityHub = true }) {
                                Icon(
                                    Icons.Default.Groups,
                                    contentDescription = "Family Profiles & Sync",
                                    tint = if (activeProfile != FamilyProfile.YOU) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            IconButton(onClick = { showGoogleHub = !showGoogleHub }) {
                                Icon(
                                    Icons.Default.AccountCircle,
                                    contentDescription = "Google Account",
                                    tint = if (showGoogleHub || state.googleAccounts.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }

                    val latest = updateState.latestInfo
                    if (latest != null && latest.isNewer) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .clickable { showUpdateDialog = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Default.SystemUpdate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        "Update ${latest.tagName} available",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                Text(
                                    "Install",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column {
                FloatingUndoBanner(
                    message = undoMessage,
                    onUndo = { viewModel.triggerUndo() },
                )
                if (visibleTabs.size > 1) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = !showGoogleHub && currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    showGoogleHub = false
                                    currentTab = tab
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!state.isReady) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                val destKey = when {
                    showGoogleHub -> "GOOGLE_HUB"
                    activeProfile == FamilyProfile.DONNA -> "DONNA_SIMPLE"
                    else -> currentTab.id
                }
                AnimatedContent(
                    targetState = destKey,
                    transitionSpec = {
                        fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) togetherWith
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                    },
                    label = "cleanTabTransition",
                ) { target ->
                    when (target) {
                        "GOOGLE_HUB" -> GoogleHubScreen(
                            state = state,
                            viewModel = viewModel,
                            onClose = { showGoogleHub = false },
                        )
                        "DONNA_SIMPLE" -> MomDonnaSimpleSupportScreen(
                            state = state,
                            viewModel = viewModel,
                        )
                        "HOME" -> CleanMaterialHomeScreen(
                            state = state,
                            viewModel = viewModel,
                            onNavigate = ::navigateToClean,
                            onOpenGoogleHub = { showGoogleHub = true },
                        )
                        "WORK" -> CleanMaterialWorkScreen(
                            state = state,
                            viewModel = viewModel,
                            initialSection = workSection,
                        )
                        "SCOUTING" -> CleanMaterialScoutingScreen(
                            state = state,
                            viewModel = viewModel,
                            activeProfile = activeProfile,
                            initialSection = scoutingSection,
                        )
                        "FAMILY" -> CleanMaterialFamilyScreen(
                            state = state,
                            viewModel = viewModel,
                            activeProfile = activeProfile,
                            initialSection = familySection,
                            onOpenGoogleHub = { showGoogleHub = true },
                            onOpenFamilySync = { showFamilyPortabilityHub = true },
                        )
                        "MORE" -> CleanMaterialMoreScreen(
                            state = state,
                            viewModel = viewModel,
                            initialSection = moreSection,
                            onOpenGoogleHub = { showGoogleHub = true },
                            onOpenWatchSheet = { showWatchCompanionSheet = true },
                            onOpenFamilySync = { showFamilyPortabilityHub = true },
                            onOpenUpdateDialog = { showUpdateDialog = true },
                        )
                    }
                }
            }
        }
    }

    if (showWatchCompanionSheet) {
        PixelWatchCompanionModalSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { showWatchCompanionSheet = false },
        )
    }

    if (showFamilyPortabilityHub) {
        FamilyPortabilityCenterDialog(
            state = state,
            viewModel = viewModel,
            activeProfile = activeProfile,
            vaultUnlocked = vaultUnlocked,
            onSelectProfile = { target ->
                viewModel.saveSetting("activeFamilyProfile", target.id)
                if (target == FamilyProfile.ALYSSA) {
                    viewModel.saveSetting("activeVehicleId", "kia-2016")
                }
                showGoogleHub = false
            },
            onSetVaultUnlocked = { vaultUnlocked = it },
            onDismiss = { showFamilyPortabilityHub = false },
        )
    }

    if (showGlobalSearch) {
        GlobalCommandSearchDialog(
            state = state,
            unifiedEvents = hubState.unifiedEvents,
            onNavigateTab = { tab ->
                showGoogleHub = false
                mapLegacyGeistTab(tab)
            },
            onDismiss = { showGlobalSearch = false },
        )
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
            shape = RoundedCornerShape(24.dp),
            title = { Text("App Updates") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                    )
                    ModernTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = "GitHub Repo",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (updateState.statusMessage.isNotBlank()) {
                        Text(updateState.statusMessage, style = MaterialTheme.typography.bodySmall)
                    }
                    if (updateState.downloading) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            strokeCap = StrokeCap.Round,
                        )
                        Text("${updateState.downloadProgress}% downloaded", style = MaterialTheme.typography.labelSmall)
                    }
                    if (latest != null && latest.isNewer && latest.apkDownloadUrl.isNotBlank()) {
                        Button(
                            onClick = { viewModel.downloadAndInstallUpdate(context, latest.apkDownloadUrl) },
                            enabled = !updateState.downloading,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Install ${latest.tagName}")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.checkForAppUpdate(repoInput, silent = false) },
                    enabled = !updateState.checking && !updateState.downloading,
                ) {
                    Text(if (updateState.checking) "Checking..." else "Check Now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.saveSetting("updateRepoSlug", repoInput.trim())
                        showUpdateDialog = false
                    }
                ) { Text("Close") }
            },
        )
    }

    if (showCameraScannerSheet) {
        CameraOcrScannerModalSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { showCameraScannerSheet = false },
        )
    }

    if (showHopInSheet) {
        HopInCommuteModalSheet(
            state = state,
            viewModel = viewModel,
            forceHeadingHomeInitial = hopInForceHome,
            onDismiss = { showHopInSheet = false },
        )
    }

    if (showWhatIfSheet) {
        FloatShiftWhatIfModalSheet(
            state = state,
            viewModel = viewModel,
            initialClinicId = whatIfClinicId,
            onDismiss = { showWhatIfSheet = false },
        )
    }

    if (showCounselorDeckSheet) {
        MeritBadgeCounselorDeckModalSheet(
            state = state,
            viewModel = viewModel,
            initialBadgeId = counselorDeckBadgeId,
            onDismiss = { showCounselorDeckSheet = false },
        )
    }

    val activeShareDraft = incomingShareDraft
    if (activeShareDraft != null) {
        IncomingDreambeansJournalShareSheet(
            draft = activeShareDraft,
            viewModel = viewModel,
            onDismiss = { viewModel.dismissIncomingShare() },
        )
    }
}
