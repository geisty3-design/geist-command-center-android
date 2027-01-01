package com.geist.commandcenter.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.geist.commandcenter.data.OrganizationSectionEngine
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.screens.AnchorJournalScreen
import com.geist.commandcenter.ui.screens.ClinicCommuteScreen
import com.geist.commandcenter.ui.screens.DowntimeLockerScreen
import com.geist.commandcenter.ui.screens.DowntimeQuickSheetContent
import com.geist.commandcenter.ui.screens.DrivingHubScreen
import com.geist.commandcenter.ui.screens.FamilyHubScreen
import com.geist.commandcenter.ui.screens.GlobalCommandSearchDialog
import com.geist.commandcenter.ui.screens.GoogleHubScreen
import com.geist.commandcenter.ui.screens.PlayStationHubScreen
import com.geist.commandcenter.ui.screens.ScoutingHubScreen
import com.geist.commandcenter.ui.screens.TimeClockScreen
import com.geist.commandcenter.ui.screens.UnifiedCalendarScreen
import com.geist.commandcenter.ui.screens.WeeklyRhythmScreen
import com.geist.commandcenter.ui.screens.WorkHubScreen
import com.geist.commandcenter.ui.theme.Forest700
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.delay

enum class GeistTab(val label: String, val icon: ImageVector) {
    RHYTHM("Today", Icons.Default.Dashboard),
    WORK("Work", Icons.Default.Work),
    DRIVING("Driving", Icons.Default.DirectionsCar),
    SCOUTING("Scouting", Icons.Default.Explore),
    CALENDAR("Calendar", Icons.Default.CalendarMonth),
    CLOCK("Clock", Icons.Default.Schedule),
    CLINIC("Clinics", Icons.Default.DirectionsCar),
    FAMILY("Family", Icons.Default.Groups),
    PLAYSTATION("PlayStation", Icons.Default.SportsEsports),
    JOURNAL("Journal", Icons.Default.Book),
    LOCKER("Philly", Icons.Default.SportsEsports),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeistApp(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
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

    var activeTab by remember { mutableStateOf(GeistTab.RHYTHM) }
    var rhythmInitialSubView by remember { mutableStateOf("rhythm") }
    var showGoogleHub by remember { mutableStateOf(false) }
    var showQuickLockerSheet by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showFamilyPortabilityHub by remember { mutableStateOf(false) }
    var showDisplaySettingsSheet by remember { mutableStateOf(false) }
    var showWatchCompanionSheet by remember { mutableStateOf(false) }
    var showCameraScannerSheet by remember { mutableStateOf(false) }
    var showHopInSheet by remember { mutableStateOf(false) }
    var hopInForceHome by remember { mutableStateOf(false) }
    var showWhatIfSheet by remember { mutableStateOf(false) }
    var whatIfClinicId by remember { mutableStateOf("lancaster") }
    var showCounselorDeckSheet by remember { mutableStateOf(false) }
    var counselorDeckBadgeId by remember { mutableStateOf("first-aid") }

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

    val activeProfile = remember(state.settings["activeFamilyProfile"]) {
        com.geist.commandcenter.data.FamilyProfile.fromId(state.settings["activeFamilyProfile"])
    }
    val savedVaultPin = state.settings["vaultPin"].orEmpty()
    val vaultBiometricOn = state.settings["vaultBiometricEnabled"] == "true"
    val vaultProtectionActive = vaultBiometricOn || savedVaultPin.isNotBlank()
    var vaultUnlocked by remember(vaultProtectionActive) {
        mutableStateOf(!vaultProtectionActive)
    }

    val todayIsoForSection = remember { java.time.LocalDate.now().toString() }
    val isWorkDayToday = remember(todayIsoForSection, state.shifts, state.timeEntries) {
        OrganizationSectionEngine.isScheduledToWorkOnDate(
            dateIso = todayIsoForSection,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
        )
    }
    var workInitialSubSection by remember { mutableStateOf("clock") }
    var journalSubSection by remember { mutableStateOf("journal") } // journal | locker

    // Streamlined 5-Tab Organization Dock:
    // - Workday: Today · Work · Scouting · Family · Journal
    // - Off-Day (Not scheduled to work): Today · Driving · Scouting · Family · Journal
    val visibleTabs = remember(activeProfile, isWorkDayToday) {
        when (activeProfile) {
            com.geist.commandcenter.data.FamilyProfile.YOU -> listOf(
                GeistTab.RHYTHM,
                if (isWorkDayToday) GeistTab.WORK else GeistTab.DRIVING,
                GeistTab.SCOUTING,
                GeistTab.FAMILY,
                GeistTab.PLAYSTATION,
                GeistTab.JOURNAL,
            )
            com.geist.commandcenter.data.FamilyProfile.ALYSSA -> listOf(
                GeistTab.FAMILY,
                GeistTab.SCOUTING,
                GeistTab.DRIVING,
                GeistTab.CALENDAR,
            )
            com.geist.commandcenter.data.FamilyProfile.AUBREE,
            com.geist.commandcenter.data.FamilyProfile.CHASE,
            -> listOf(
                GeistTab.SCOUTING,
                GeistTab.FAMILY,
                GeistTab.CALENDAR,
            )
            com.geist.commandcenter.data.FamilyProfile.DONNA -> listOf(GeistTab.FAMILY)
        }
    }

    // Android Predictive Back: return from Google Hub or secondary tabs smoothly to primary tab before exiting
    androidx.activity.compose.BackHandler(
        enabled = showGoogleHub || activeTab != visibleTabs.first()
    ) {
        if (showGoogleHub) {
            showGoogleHub = false
        } else {
            rhythmInitialSubView = "rhythm"
            activeTab = visibleTabs.first()
        }
    }

    LaunchedEffect(activeProfile) {
        val allowedExtras = if (activeProfile.isVaultOwner) {
            setOf(GeistTab.WORK, GeistTab.DRIVING, GeistTab.PLAYSTATION, GeistTab.LOCKER, GeistTab.CALENDAR)
        } else {
            setOf(GeistTab.CALENDAR)
        }
        if (activeTab !in visibleTabs && activeTab !in allowedExtras) {
            activeTab = visibleTabs.first()
        }
    }

    LaunchedEffect(requestedTab) {
        val targetName = requestedTab ?: return@LaunchedEffect
        val matched = GeistTab.entries.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
        if (matched != null) {
            showGoogleHub = false
            when {
                matched == GeistTab.CALENDAR && activeProfile == com.geist.commandcenter.data.FamilyProfile.YOU -> {
                    rhythmInitialSubView = "calendar"
                    activeTab = GeistTab.RHYTHM
                }
                matched == GeistTab.CLOCK -> {
                    workInitialSubSection = "clock"
                    activeTab = GeistTab.WORK
                }
                matched == GeistTab.CLINIC -> {
                    if (activeProfile.isVaultOwner) {
                        if (isWorkDayToday) {
                            workInitialSubSection = "shifts"
                            activeTab = GeistTab.WORK
                        } else {
                            activeTab = GeistTab.DRIVING
                        }
                    } else {
                        activeTab = GeistTab.DRIVING
                    }
                }
                matched == GeistTab.LOCKER -> {
                    journalSubSection = "locker"
                    activeTab = GeistTab.JOURNAL
                }
                else -> {
                    activeTab = matched
                }
            }
        }
        viewModel.consumeRequestedTab()
    }

    val themeSetting = state.settings["theme"] ?: "system"
    val dynamicColorOn = state.settings["dynamicColor"] == "true"
    val currentlyDark = when (themeSetting) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // =================================================================
            // ANDROID 18 EDGE-TO-EDGE TRANSLUCENT EXPRESSIVE HEADER
            // =================================================================
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Squircle Brand Crest + Geometric Title
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    showGoogleHub = false
                                    activeTab = visibleTabs.first()
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Forest800, Forest700)
                                        )
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.Explore,
                                    contentDescription = "Geist Command Center",
                                    tint = Gold400,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            val activeHeaderShift = remember(state.timeEntries) {
                                state.timeEntries.firstOrNull { it.isActive }
                            }
                            val headerSubtitle = remember(activeHeaderShift, state.clinics, activeProfile) {
                                if (activeHeaderShift != null) {
                                    val cName = if (activeHeaderShift.clinicId == "admin") "Admin"
                                    else state.clinics.firstOrNull { it.id == activeHeaderShift.clinicId }?.name ?: activeHeaderShift.clinicId
                                    val dur = TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(activeHeaderShift))
                                    if (activeHeaderShift.isOnBreak) "⏸ Break · $cName ($dur)" else "● $cName · $dur"
                                } else {
                                    val hr = java.time.LocalTime.now().hour
                                    val greet = when {
                                        hr < 12 -> "Good morning"
                                        hr < 17 -> "Good afternoon"
                                        else -> "Good evening"
                                    }
                                    val dayStr = java.time.LocalDate.now()
                                        .format(java.time.format.DateTimeFormatter.ofPattern("EEE, MMM d"))
                                    if (activeProfile == com.geist.commandcenter.data.FamilyProfile.YOU) {
                                        "$greet · $dayStr"
                                    } else {
                                        "${activeProfile.shortLabel} · $dayStr"
                                    }
                                }
                            }
                            Column {
                                Text(
                                    text = "Geist",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = headerSubtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = if (activeHeaderShift != null) FontWeight.Bold else FontWeight.Medium,
                                    color = if (activeHeaderShift != null) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = if (activeHeaderShift != null) {
                                        Modifier.clickable {
                                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                            showGoogleHub = false
                                            workInitialSubSection = "clock"
                                            activeTab = GeistTab.WORK
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                        }

                        // Clean, Spacious 3-4 Action Row (No Cramped Button Overload)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Family Profile, QR Beam & Vault Capsule
                            Surface(
                                shape = CircleShape,
                                color = if (activeProfile != com.geist.commandcenter.data.FamilyProfile.YOU) {
                                    Gold500
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .clickable { showFamilyPortabilityHub = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Groups,
                                        contentDescription = "Family Profiles & QR Beam",
                                        tint = if (activeProfile != com.geist.commandcenter.data.FamilyProfile.YOU) {
                                            Color(0xFF14221B)
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = activeProfile.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (activeProfile != com.geist.commandcenter.data.FamilyProfile.YOU) {
                                            Color(0xFF14221B)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }

                            // Google Workspace Hub Capsule with Live Account Count
                            Surface(
                                shape = CircleShape,
                                color = if (showGoogleHub) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .clickable { showGoogleHub = !showGoogleHub },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Default.AccountCircle,
                                        contentDescription = "Google Accounts Hub",
                                        tint = if (showGoogleHub) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    if (state.googleAccounts.isNotEmpty()) {
                                        Text(
                                            text = "${state.googleAccounts.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (showGoogleHub) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }

                            if (activeProfile.isVaultOwner) {
                                HeaderCircleAction(
                                    icon = Icons.Default.Search,
                                    contentDescription = "Command Spotlight Search",
                                    active = showGlobalSearch,
                                    onClick = { showGlobalSearch = true },
                                )
                            }

                            HeaderCircleAction(
                                icon = Icons.Default.Tune,
                                contentDescription = "Display, Quick Locker & App Updates",
                                active = showDisplaySettingsSheet || updateState.latestInfo?.isNewer == true,
                                onClick = { showDisplaySettingsSheet = true },
                            )
                        }
                    }

                    // Live Active Shift Capsule Banner when Clocked In on any other tab (Admin Only)
                    val activePunch = remember(state.timeEntries) {
                        state.timeEntries.firstOrNull { it.isActive }
                    }
                    if (activeProfile.isVaultOwner && activePunch != null && (showGoogleHub || activeTab != GeistTab.WORK)) {
                        var headerNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(activePunch.id, activePunch.breakStartEpochMs) {
                            while (true) {
                                headerNowMs = System.currentTimeMillis()
                                delay(1_000L)
                            }
                        }
                        val netSec = TimeClockMath.netWorkedSeconds(activePunch, headerNowMs)
                        val locName = if (activePunch.clinicId == "admin") {
                            "Admin"
                        } else {
                            state.clinics.firstOrNull { it.id == activePunch.clinicId }?.name ?: activePunch.clinicId
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (activePunch.isOnBreak) Gold500 else Forest800,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .clickable {
                                    showGoogleHub = false
                                    workInitialSubSection = "clock"
                                    activeTab = GeistTab.WORK
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = if (activePunch.isOnBreak) Color(0xFF14221B) else Gold400,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (activePunch.isOnBreak) {
                                            "⏸ On Break · $locName"
                                        } else {
                                            "● Clocked In · $locName"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (activePunch.isOnBreak) Color(0xFF14221B) else Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "${TimeClockMath.formatHhMmSs(netSec)} →",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (activePunch.isOnBreak) Color(0xFF14221B) else Gold400,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }

                    // Floating Capsule Update Banner when GitHub Release is newer
                    val latest = updateState.latestInfo
                    if (latest != null && latest.isNewer) {
                        Surface(
                            shape = CircleShape,
                            color = Gold500,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .clickable { showUpdateDialog = true },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Default.SystemUpdate,
                                        contentDescription = null,
                                        tint = Color(0xFF14221B),
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Text(
                                        "Update ${latest.tagName} ready to install",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF14221B),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    "Install →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF14221B),
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }

            // =================================================================
            // SPRING-ANIMATED CONTENT STAGE
            // =================================================================
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                if (!state.isReady) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    val destinationKey = when {
                        showGoogleHub -> "GOOGLE_HUB"
                        activeProfile == com.geist.commandcenter.data.FamilyProfile.DONNA -> "DONNA_SIMPLE"
                        else -> activeTab.name
                    }
                    AnimatedContent(
                        targetState = destinationKey,
                        transitionSpec = {
                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) togetherWith
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                        },
                        label = "screenTransition",
                    ) { target ->
                        when (target) {
                            "GOOGLE_HUB" -> GoogleHubScreen(
                                state = state,
                                viewModel = viewModel,
                                onClose = { showGoogleHub = false },
                            )
                            "DONNA_SIMPLE" -> com.geist.commandcenter.ui.screens.MomDonnaSimpleSupportScreen(
                                state = state,
                                viewModel = viewModel,
                            )
                            GeistTab.RHYTHM.name -> WeeklyRhythmScreen(
                                state = state,
                                viewModel = viewModel,
                                onNavigateTab = { nextTab ->
                                    when {
                                        nextTab == GeistTab.CALENDAR && activeProfile == com.geist.commandcenter.data.FamilyProfile.YOU -> {
                                            rhythmInitialSubView = "calendar"
                                            activeTab = GeistTab.RHYTHM
                                        }
                                        nextTab == GeistTab.CLOCK -> {
                                            workInitialSubSection = "clock"
                                            activeTab = GeistTab.WORK
                                        }
                                        nextTab == GeistTab.CLINIC -> {
                                            if (isWorkDayToday) {
                                                workInitialSubSection = "shifts"
                                                activeTab = GeistTab.WORK
                                            } else {
                                                activeTab = GeistTab.DRIVING
                                            }
                                        }
                                        else -> {
                                            activeTab = nextTab
                                        }
                                    }
                                },
                                onOpenGoogleHub = { showGoogleHub = true },
                                initialSubView = rhythmInitialSubView,
                                displayMode = "today_only",
                            )
                            GeistTab.WORK.name, GeistTab.CLOCK.name -> WorkHubScreen(
                                state = state,
                                viewModel = viewModel,
                                initialSubSection = workInitialSubSection,
                                onSwitchToDriving = { activeTab = GeistTab.DRIVING },
                            )
                            GeistTab.DRIVING.name, GeistTab.CLINIC.name -> DrivingHubScreen(
                                state = state,
                                viewModel = viewModel,
                                isWorkDayToday = isWorkDayToday,
                                isVaultOwner = activeProfile.isVaultOwner,
                                onSwitchToWork = {
                                    workInitialSubSection = "shifts"
                                    activeTab = GeistTab.WORK
                                },
                            )
                            GeistTab.SCOUTING.name -> ScoutingHubScreen(
                                state = state,
                                viewModel = viewModel,
                                activeProfile = activeProfile,
                                onNavigateTab = { activeTab = it },
                                onOpenGoogleHub = { showGoogleHub = true },
                            )
                            GeistTab.CALENDAR.name -> UnifiedCalendarScreen(
                                state = state,
                                viewModel = viewModel,
                                onOpenGoogleHub = { showGoogleHub = true },
                            )
                            GeistTab.FAMILY.name -> FamilyHubScreen(
                                state = state,
                                viewModel = viewModel,
                                activeProfile = activeProfile,
                                onOpenGarage = {
                                    viewModel.saveSetting("activeVehicleId", "kia-2016")
                                    activeTab = GeistTab.DRIVING
                                },
                                onOpenScouting = {
                                    activeTab = GeistTab.SCOUTING
                                },
                            )
                            GeistTab.PLAYSTATION.name -> PlayStationHubScreen(
                                state = state,
                                viewModel = viewModel,
                            )
                            GeistTab.JOURNAL.name -> {
                                if (vaultProtectionActive && !vaultUnlocked) {
                                    com.geist.commandcenter.ui.screens.PrivateVaultGateCard(
                                        savedPin = savedVaultPin,
                                        biometricEnabled = vaultBiometricOn,
                                        onUnlocked = { vaultUnlocked = true },
                                    )
                                } else {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 6.dp),
                                        ) {
                                            SegmentedPillRow(
                                                options = listOf(
                                                    "journal" to "Anchor & DreamBeans",
                                                    "locker" to "Philly Sports",
                                                ),
                                                selected = journalSubSection,
                                                onSelect = { journalSubSection = it },
                                            )
                                        }
                                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                            if (journalSubSection == "locker") {
                                                DowntimeLockerScreen(state = state, viewModel = viewModel)
                                            } else {
                                                AnchorJournalScreen(state = state, viewModel = viewModel)
                                            }
                                        }
                                    }
                                }
                            }
                            GeistTab.LOCKER.name -> DowntimeLockerScreen(state = state, viewModel = viewModel)
                        }
                    }
                }
            }
        }

        // =====================================================================
        // FLOATING UNDO TOAST + 6-TAB ERGONOMIC SPATIAL CAPSULE DOCK
        // =====================================================================
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            com.geist.commandcenter.ui.components.FloatingUndoBanner(
                message = undoMessage,
                onUndo = { viewModel.triggerUndo() },
            )

            if (visibleTabs.size > 1) {
                Surface(
                    shape = RoundedCornerShape(36.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
                    shadowElevation = 14.dp,
                    tonalElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        visibleTabs.forEach { tab ->
                            val isWorkOrDrivingSlot = tab in setOf(GeistTab.WORK, GeistTab.DRIVING)
                            val isSelected = !showGoogleHub && (
                                activeTab == tab ||
                                    (isWorkOrDrivingSlot && activeTab in setOf(GeistTab.WORK, GeistTab.DRIVING))
                                )
                            val displayTab = if (isWorkOrDrivingSlot && activeTab in setOf(GeistTab.WORK, GeistTab.DRIVING)) {
                                activeTab
                            } else {
                                tab
                            }
                            val pillBg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "navPillBg",
                            )
                            val iconTint by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "navIconTint",
                            )
                            val tabLabel = if (displayTab == GeistTab.DRIVING && !activeProfile.isVaultOwner) {
                                "Driving"
                            } else {
                                displayTab.label
                            }

                            Row(
                                modifier = Modifier
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .clickable {
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                        showGoogleHub = false
                                        if (tab == GeistTab.RHYTHM) {
                                            rhythmInitialSubView = "rhythm"
                                        }
                                        activeTab = tab
                                    }
                                    .padding(horizontal = if (isSelected) 12.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = displayTab.icon,
                                    contentDescription = tabLabel,
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp),
                                )
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn() + expandHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        )
                                    ),
                                    exit = fadeOut() + shrinkHorizontally(),
                                ) {
                                    Row {
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = tabLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = iconTint,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDisplaySettingsSheet) {
        val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val latest = updateState.latestInfo
        ModalBottomSheet(
            onDismissRequest = { showDisplaySettingsSheet = false },
            sheetState = settingsSheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Display & Quick Tools",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Theme, Pixel Material You colors, Quick Locker, and OTA updates",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Light / Dark Mode tile
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { viewModel.toggleTheme(currentlyDark) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (currentlyDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text("Appearance Theme", fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (currentlyDark) "Dark Mode active — tap for Light" else "Light Mode active — tap for Dark",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = if (currentlyDark) "Dark" else "Light",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                // Pixel Wallpaper Dynamic Color tile (Android 12+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                viewModel.saveSetting("dynamicColor", if (dynamicColorOn) "false" else "true")
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text("Pixel Wallpaper Colors", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (dynamicColorOn) "Material You wallpaper palette" else "Eagle Patrol Forest & Gold palette",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (dynamicColorOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = if (dynamicColorOn) "On" else "Forest",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dynamicColorOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Quick Downtime Locker Drawer Launcher (Admin)
                if (activeProfile.isVaultOwner) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                showDisplaySettingsSheet = false
                                showQuickLockerSheet = true
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SportsEsports,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text("Quick PlayStation & Philly Drawer", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "CFB 27 / Madden 27 quick log & Philly live scoreboard",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = "Open →",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // OTA Auto-Update & Sync Launcher
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (latest?.isNewer == true) Gold500.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            showDisplaySettingsSheet = false
                            showUpdateDialog = true
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text("App Updates & Live Scores", fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (latest?.isNewer == true) {
                                        "Update ${latest.tagName} ready to install"
                                    } else {
                                        "Installed v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (latest?.isNewer == true) Gold500 else MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = if (latest?.isNewer == true) "Update" else "Check",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (latest?.isNewer == true) Color(0xFF14221B) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Pixel Watch 4 Companion & Wrist Sync Launcher
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            showDisplaySettingsSheet = false
                            showWatchCompanionSheet = true
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Watch,
                                contentDescription = null,
                                tint = Gold500,
                            )
                            Column {
                                Text("Pixel Watch 4 Companion", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Wrist Time Clock, Tile, Complications & 1-tap Watch APK Beamer",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "Watch →",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWatchCompanionSheet) {
        com.geist.commandcenter.ui.screens.PixelWatchCompanionModalSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { showWatchCompanionSheet = false },
        )
    }

    if (showFamilyPortabilityHub) {
        com.geist.commandcenter.ui.screens.FamilyPortabilityCenterDialog(
            state = state,
            viewModel = viewModel,
            activeProfile = activeProfile,
            vaultUnlocked = vaultUnlocked,
            onSelectProfile = { target ->
                viewModel.saveSetting("activeFamilyProfile", target.id)
                if (target == com.geist.commandcenter.data.FamilyProfile.ALYSSA) {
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
                activeTab = tab
            },
            onDismiss = { showGlobalSearch = false },
        )
    }

    if (showQuickLockerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickLockerSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            DowntimeQuickSheetContent(
                state = state,
                viewModel = viewModel,
                onOpenPlayStationHub = {
                    showQuickLockerSheet = false
                    showGoogleHub = false
                    activeTab = GeistTab.PLAYSTATION
                },
                onOpenPhillyHub = {
                    showQuickLockerSheet = false
                    showGoogleHub = false
                    journalSubSection = "locker"
                    activeTab = GeistTab.JOURNAL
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
            shape = RoundedCornerShape(30.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("OTA Auto-Update & Sync", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            "Installed: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Text(
                        "Checks GitHub Releases automatically on launch and installs signed Pixel updates while preserving Room SQLite & connected Google accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModernTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = "GitHub Repo (owner/repo)",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (updateState.statusMessage.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Text(
                                updateState.statusMessage,
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    if (updateState.downloading) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth().height(10.dp),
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
                            colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF14221B)),
                        ) {
                            Text("Download & Install ${latest.tagName}", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.refreshPhillyScoresLive(silent = false) },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Refresh Live ESPN Philly Scores")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.checkForAppUpdate(repoInput, silent = false) },
                    enabled = !updateState.checking && !updateState.downloading,
                    shape = CircleShape,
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

    if (showCameraScannerSheet) {
        com.geist.commandcenter.ui.screens.CameraOcrScannerModalSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { showCameraScannerSheet = false },
        )
    }

    if (showHopInSheet) {
        com.geist.commandcenter.ui.screens.HopInCommuteModalSheet(
            state = state,
            viewModel = viewModel,
            forceHeadingHomeInitial = hopInForceHome,
            onDismiss = { showHopInSheet = false },
        )
    }

    if (showWhatIfSheet) {
        com.geist.commandcenter.ui.screens.FloatShiftWhatIfModalSheet(
            state = state,
            viewModel = viewModel,
            initialClinicId = whatIfClinicId,
            onDismiss = { showWhatIfSheet = false },
        )
    }

    if (showCounselorDeckSheet) {
        com.geist.commandcenter.ui.screens.MeritBadgeCounselorDeckModalSheet(
            state = state,
            viewModel = viewModel,
            initialBadgeId = counselorDeckBadgeId,
            onDismiss = { showCounselorDeckSheet = false },
        )
    }

    val activeShareDraft = incomingShareDraft
    if (activeShareDraft != null) {
        com.geist.commandcenter.ui.screens.IncomingDreambeansJournalShareSheet(
            draft = activeShareDraft,
            viewModel = viewModel,
            onDismiss = { viewModel.dismissIncomingShare() },
        )
    }
}

@Composable
private fun HeaderCircleAction(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}
