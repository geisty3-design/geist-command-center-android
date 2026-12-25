package com.geist.commandcenter.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.R
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.SwipeActionTile
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private data class LaneSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val defaultTag: String,
)

private val FamilyLanes = listOf(
    LaneSpec("alyssa", "Alyssa & Shared Family", "Shared plans, date nights & home rhythm", Color(0xFF183829), "Shared Plan"),
    LaneSpec("aubree", "Aubree", "Star Scout advancement, softball & marching band", Color(0xFFC89432), "Star Scout"),
    LaneSpec("chase", "Chase", "Scout rank advancement, baseball & football", Color(0xFF0F766E), "Scout Rank"),
    LaneSpec("donna", "Mom (Donna)", "Household support tasks & errands", Color(0xFFC2410C), "Errands"),
    LaneSpec("danny", "Danny (South Carolina)", "Brother catch-up reminders & call notes", Color(0xFF0369A1), "Catch-Up"),
    LaneSpec("football", "Youth Football & BICYFL", "Coaching notes & BICYFL scorekeeping schedule", Color(0xFF475569), "BICYFL Scorekeeping"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeProfile: com.geist.commandcenter.data.FamilyProfile = com.geist.commandcenter.data.FamilyProfile.YOU,
    onOpenGarage: () -> Unit = {},
) {
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()
    val syncedGeistKeys = remember(hubState.unifiedEvents) {
        hubState.unifiedEvents.mapNotNull { it.geistSyncKey.takeIf(String::isNotBlank) }.toSet()
    }
    var laneFilter by remember(activeProfile.id) {
        mutableStateOf(
            when (activeProfile) {
                com.geist.commandcenter.data.FamilyProfile.AUBREE -> "aubree"
                com.geist.commandcenter.data.FamilyProfile.CHASE -> "chase"
                else -> "all"
            }
        )
    }
    var showAddDialog by remember { mutableStateOf(false) }

    val dannyLast = state.settings["dannyLastContact"] ?: LocalDate.now().toString()
    val dannyCadence = state.settings["dannyCadenceDays"]?.toIntOrNull() ?: 7
    var dannyNotes by remember(state.settings["dannyNotes"]) {
        mutableStateOf(state.settings["dannyNotes"] ?: "")
    }
    val daysSinceDanny = runCatching {
        ChronoUnit.DAYS.between(LocalDate.parse(dannyLast), LocalDate.now()).toInt()
    }.getOrDefault(0)

    val visibleLanes = if (laneFilter == "all") FamilyLanes else FamilyLanes.filter { it.id == laneFilter }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            val openTotal = state.familyItems.count { !it.completed }
            PhotographicHeroCard(
                photoRes = R.drawable.photo_family_stadium,
                minHeight = 192.dp,
                scrimTopAlpha = 0.25f,
                scrimMidAlpha = 0.56f,
                scrimBottomAlpha = 0.89f,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FrostedGlassPill(
                        text = if (activeProfile == com.geist.commandcenter.data.FamilyProfile.YOU) {
                            "HOME BASE · SCOUTING · SIDELINES"
                        } else {
                            activeProfile.badgeTitle.uppercase()
                        }
                    )
                    FrostedGlassPill(
                        text = "$openTotal Open",
                        accentColor = Color.White,
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "Family Hub",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    ExpressivePrimaryButton(
                        text = "Add",
                        icon = Icons.Default.Add,
                        onClick = { showAddDialog = true },
                    )
                }
            }
        }

        if (activeProfile == com.geist.commandcenter.data.FamilyProfile.ALYSSA) {
            item {
                AlyssaCoCaptainHeroCard(
                    state = state,
                    onOpenGarage = onOpenGarage,
                )
            }
        }

        // v5.0.0 + v4.2.0: Zero-Tap Co-Captain Cloud Room + Season Schedule Importer & Carpool Solver
        if (activeProfile == com.geist.commandcenter.data.FamilyProfile.YOU ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.ALYSSA
        ) {
            item {
                ZeroTapCoCaptainCloudRoomCard(
                    state = state,
                    viewModel = viewModel,
                    initiallyExpanded = activeProfile == com.geist.commandcenter.data.FamilyProfile.ALYSSA,
                )
            }
            item {
                SeasonScheduleImporterAndCarpoolSolverCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                CoCaptainIphoneSyncAndShortcutsCard(
                    state = state,
                    viewModel = viewModel,
                    initiallyExpanded = false,
                )
            }
            item {
                DailyGamePlanSmsAndNightstandCard(state = state)
            }
            item {
                CorridorOnTheWayHomeErrandRadarCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        // v5.0.0: Eagle Scout Service Project Workbook & 3-Part Blue Card Studio
        item {
            EagleProjectWorkbookAndThreePartBlueCard(
                state = state,
                viewModel = viewModel,
                defaultScoutKey = if (activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE) "chase" else "aubree",
                showBlueCardStudio = activeProfile == com.geist.commandcenter.data.FamilyProfile.YOU,
            )
        }

        // Wave 4.2: Danny (South Carolina) Radial Ring + Mom (Donna) Route-422/222 Corridor Errand Pairing
        if (activeProfile == com.geist.commandcenter.data.FamilyProfile.YOU ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.ALYSSA
        ) {
            item {
                CorridorAndDannyVisualDeck(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        // Wave 4.3: Court-of-Honor & Eagle Trail Photographic Trophy Wall
        item {
            CourtOfHonorPhotographicWall(state = state)
        }

        // Wave 7.5: Evening Clinic-to-Sideline Handoff Radar (with 1-Tap Alyssa SMS)
        item {
            EveningClinicToSidelineHandoffCard(state = state)
        }

        // Wave 7.1: Scout Med-Form (A/B/C), YPT Renewal Rings & Campout Loadout Deck
        item {
            ScoutMedComplianceAndCampoutCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // Smooth Capsule Lane Filter Pills right at top so Family Lanes shine without scrolling
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                val allOpen = state.familyItems.count { !it.completed }
                LaneCapsuleChip(
                    label = "All ($allOpen)",
                    selected = laneFilter == "all",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = { laneFilter = "all" },
                )
                FamilyLanes.forEach { lane ->
                    val openCount = state.familyItems.count { it.lane == lane.id && !it.completed }
                    LaneCapsuleChip(
                        label = "${lane.title.substringBefore(" ")} ($openCount)",
                        selected = laneFilter == lane.id,
                        accent = lane.accent,
                        onClick = { laneFilter = lane.id },
                    )
                }
            }
        }

        // Wave 11 (v3.6.0): Full Scoutbook Plus Youth Advancement, 135+ Merit Badges, Rank Dates, POR & Camping Trips
        if (laneFilter in setOf("all", "aubree", "chase") ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.AUBREE ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE
        ) {
            item {
                ScoutbookPlusYouthBinderCard(
                    state = state,
                    viewModel = viewModel,
                    defaultScoutKey = if (laneFilter == "chase" || activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE) "chase" else "aubree",
                    initiallyExpanded = true,
                )
            }
        }

        // Wave 6 + v4.0.0 Live Two-Way Scoutbook Sync: Kids' Visual 21-Badge Path to Eagle Readiness & Service Project Binder (Aubree & Chase)
        if (laneFilter in setOf("all", "aubree", "chase") ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.AUBREE ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE
        ) {
            item {
                AubreeEagleBinderVisualCard(
                    state = state,
                    viewModel = viewModel,
                    defaultScoutKey = if (laneFilter == "chase" || activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE) "chase" else "aubree",
                )
            }

            item {
                CubScoutAdventuresAndEagle512728Card(
                    state = state,
                    viewModel = viewModel,
                    defaultScoutKey = if (laneFilter == "chase" || activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE) "chase" else "aubree",
                )
            }
        }

        // Version 4.0: Time-Machine Vault Snapshots & Selective Kids' Scouting Share Packet
        if (laneFilter == "all") {
            item {
                TimeMachineSnapshotAndFamilyBeamCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        // Wave 10.4: Chase's Visual Scouting Rank Advancement Board (Scout -> Eagle)
        if (laneFilter == "all" || laneFilter == "chase" ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE
        ) {
            item {
                ChaseScoutingRankBoardCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        // Wave 10.5: BICYFL & Ballfield Season Game Vault + 1-Tap Family Recap Sharer
        if (laneFilter in setOf("all", "football", "chase", "aubree") ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.AUBREE
        ) {
            item {
                SidelineSeasonGameVaultCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        // Wave 6: Offline Outdoor Activity Locker (Camping Nights, Trail Miles & Service Hours for Aubree & Chase)
        if (laneFilter == "all" || laneFilter == "aubree" || laneFilter == "chase" ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.AUBREE ||
            activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE
        ) {
            item {
                OutdoorActivityVisualCard(
                    state = state,
                    viewModel = viewModel,
                    defaultScoutKey = if (laneFilter == "chase" || activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE) "chase" else "aubree",
                )
            }
        }

        if (activeProfile == com.geist.commandcenter.data.FamilyProfile.AUBREE || laneFilter == "aubree") {
            item {
                YouthAdvancementChecklistCard(
                    title = "Aubree · Star → Life → Eagle Tracker",
                    subtitle = "Scouting America Life Rank milestones & Eagle service planning",
                    milestones = com.geist.commandcenter.data.YouthScoutAdvancement.aubreeStarToEagleMilestones,
                    donePipe = state.settings["aubreeAdvancementDonePipe"],
                    onToggleMilestone = { id ->
                        val next = com.geist.commandcenter.data.YouthScoutAdvancement.toggleDoneId(
                            state.settings["aubreeAdvancementDonePipe"],
                            id,
                        )
                        viewModel.saveSetting("aubreeAdvancementDonePipe", next)
                    },
                )
            }
        }

        if (activeProfile == com.geist.commandcenter.data.FamilyProfile.CHASE || laneFilter == "chase") {
            item {
                YouthAdvancementChecklistCard(
                    title = "Chase · Trail to First Class Tracker",
                    subtitle = "Scouting America Scout, Tenderfoot, Second Class & First Class skills",
                    milestones = com.geist.commandcenter.data.YouthScoutAdvancement.chaseTrailToFirstClassMilestones,
                    donePipe = state.settings["chaseAdvancementDonePipe"],
                    onToggleMilestone = { id ->
                        val next = com.geist.commandcenter.data.YouthScoutAdvancement.toggleDoneId(
                            state.settings["chaseAdvancementDonePipe"],
                            id,
                        )
                        viewModel.saveSetting("chaseAdvancementDonePipe", next)
                    },
                )
            }
        }

        // Expressive Tonal Lane Bento Cards
        visibleLanes.forEach { lane ->
            item(key = lane.id) {
                val laneItems = state.familyItems.filter { it.lane == lane.id }
                BentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(lane.accent),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(lane.title, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    lane.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        StatusCapsule(
                            text = "${laneItems.count { !it.completed }} active",
                            containerColor = lane.accent.copy(alpha = 0.16f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (lane.id == "danny") {
                        ModernTextField(
                            value = dannyNotes,
                            onValueChange = {
                                dannyNotes = it
                                viewModel.saveSetting("dannyNotes", it)
                            },
                            label = "Catch-up talking points",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    laneItems.forEach { item ->
                        val isOnGCal = "family:${item.id}" in syncedGeistKeys
                        SwipeActionTile(
                            itemKey = item.id,
                            onToggleComplete = { viewModel.toggleFamilyItem(item) },
                            completeLabel = if (item.completed) "Reopen" else "Done",
                            onDelete = { viewModel.deleteFamilyItemWithUndo(item) },
                        ) {
                            TonalListTile(
                                onClick = { viewModel.toggleFamilyItem(item) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Checkbox(
                                        checked = item.completed,
                                        onCheckedChange = { viewModel.toggleFamilyItem(item) },
                                    )
                                    Column(modifier = Modifier.weight(1f).padding(top = 4.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (item.subtag.isNotBlank()) {
                                                StatusCapsule(
                                                    text = item.subtag,
                                                    containerColor = lane.accent.copy(alpha = 0.16f),
                                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                            if (item.dueDateIso.isNotBlank()) {
                                                Text(
                                                    formatFriendlyDateLabel(item.dueDateIso),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (isOnGCal) {
                                                StatusCapsule(
                                                    text = "On GCal",
                                                    containerColor = Forest800,
                                                    contentColor = Color.White,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            item.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (item.completed) TextDecoration.LineThrough else null,
                                        )
                                        if (item.notes.isNotBlank()) {
                                            Text(
                                                item.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (item.dueDateIso.isNotBlank()) {
                                        IconButton(onClick = { viewModel.syncFamilyItemToGoogleCalendar(context, item, openFallback = true) }) {
                                            Icon(
                                                Icons.Default.CalendarMonth,
                                                contentDescription = "Add to Google Calendar",
                                                tint = if (isOnGCal) MaterialTheme.colorScheme.primary else Gold500,
                                                modifier = Modifier.size(18.dp),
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

        // Secondary Collapsible Tools Below Family Lanes (Zero Visual Clutter)
        if (laneFilter == "all" || laneFilter == "football" || laneFilter == "chase" || laneFilter == "aubree") {
            item {
                BicyflAndDiamondSidelineCard(viewModel = viewModel)
            }
        }

        item {
            val isDiamondInstalled = remember(context) {
                context.packageManager.getLaunchIntentForPackage("com.chadgeist.diamondscorekeeper") != null
            }
            CollapsibleBentoCard(
                title = "Diamond Scorekeeper App",
                subtitle = "Offline Baseball, Fastpitch Softball & MLB/MiLB Scorebook",
                icon = Icons.Default.Star,
                badgeText = if (isDiamondInstalled) "Installed" else "Companion",
                initiallyExpanded = false,
            ) {
                Text(
                    "Full pitch rest calculator & offline paper scorebook for Chase's baseball and Aubree's fastpitch games.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            val launch = context.packageManager.getLaunchIntentForPackage("com.chadgeist.diamondscorekeeper")
                            if (launch != null) {
                                context.startActivity(launch)
                            } else {
                                val apkIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/geisty3-design/diamond-scorekeeper/releases/latest/download/DiamondScorekeeper-pixel10.apk")
                                )
                                context.startActivity(apkIntent)
                            }
                        },
                        shape = CircleShape,
                    ) {
                        Text(if (isDiamondInstalled) "Open Scorekeeper" else "Install Pixel App")
                    }
                    OutlinedButton(
                        onClick = {
                            val webIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://geisty3-design.github.io/diamond-scorekeeper/")
                            )
                            context.startActivity(webIntent)
                        },
                        shape = CircleShape,
                    ) {
                        Text("Web App")
                    }
                }
            }
        }

        item {
            HouseholdFridgeBinderCard(state = state, viewModel = viewModel)
        }
    }

    if (showAddDialog) {
        val addSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var addLane by remember { mutableStateOf(if (laneFilter == "all") "alyssa" else laneFilter) }
        var addTitle by remember { mutableStateOf("") }
        var addTag by remember { mutableStateOf(FamilyLanes.first { it.id == addLane }.defaultTag) }
        var addDate by remember { mutableStateOf("") }
        var addNotes by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showAddDialog = false },
            sheetState = addSheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Add to Family Hub",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    FamilyLanes.forEach { l ->
                        FilterChip(
                            selected = addLane == l.id,
                            onClick = {
                                addLane = l.id
                                addTag = l.defaultTag
                            },
                            label = { Text(l.title.substringBefore(" ")) },
                        )
                    }
                }
                ModernTextField(
                    value = addTitle,
                    onValueChange = { addTitle = it },
                    label = "Task / Schedule / Note",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = addTag,
                        onValueChange = { addTag = it },
                        label = "Category Tag",
                        modifier = Modifier.weight(1f),
                    )
                    DatePickerPill(
                        label = "Due Date",
                        dateIso = addDate,
                        onDateSelected = { addDate = it },
                        allowClear = true,
                        modifier = Modifier.weight(1.1f),
                    )
                }
                ModernTextField(
                    value = addNotes,
                    onValueChange = { addNotes = it },
                    label = "Notes (optional)",
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                ExpressivePrimaryButton(
                    text = "Add to ${FamilyLanes.first { it.id == addLane }.title.substringBefore(" ")}",
                    icon = Icons.Default.Add,
                    onClick = {
                        viewModel.addFamilyItem(addLane, addTitle, addTag, addDate, addNotes)
                        showAddDialog = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun LaneCapsuleChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) accent else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
