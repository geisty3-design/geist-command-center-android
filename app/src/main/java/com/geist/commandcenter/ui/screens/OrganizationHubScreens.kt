package com.geist.commandcenter.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.R
import com.geist.commandcenter.data.FamilyProfile
import com.geist.commandcenter.data.YouthScoutAdvancement
import com.geist.commandcenter.ui.GeistTab
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500

// ============================================================================
// 1. DEDICATED WORK SECTION (DERMATOLOGY PARTNERS · TIME CLOCK · 51 CLINICS · PAY)
// ============================================================================

@Composable
fun WorkHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialSubSection: String = "clock", // clock | shifts | pay
    onSwitchToDriving: () -> Unit = {},
) {
    var workTab by remember(initialSubSection) { mutableStateOf(initialSubSection) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "WORK · DERMATOLOGY PARTNERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSwitchToDriving() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Driving & Kia →",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            SegmentedPillRow(
                options = listOf(
                    "clock" to "Clock & Hours",
                    "shifts" to "Shifts & Clinics",
                    "pay" to "Pay & Tax",
                ),
                selected = workTab,
                onSelect = { workTab = it },
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            when (workTab) {
                "clock" -> TimeClockScreen(state = state, viewModel = viewModel)
                "shifts" -> ClinicCommuteScreen(
                    state = state,
                    viewModel = viewModel,
                    sectionFilter = "work_shifts",
                )
                "pay" -> ClinicCommuteScreen(
                    state = state,
                    viewModel = viewModel,
                    sectionFilter = "work_pay",
                )
            }
        }
    }
}

// ============================================================================
// 2. DEDICATED DRIVING SECTION (SHOWN AUTOMATICALLY ON NON-WORK DAYS!)
// ============================================================================

@Composable
fun DrivingHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    isWorkDayToday: Boolean,
    isVaultOwner: Boolean = true,
    onSwitchToWork: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = Forest800,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = Gold400,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (!isWorkDayToday && isVaultOwner) {
                            "Off-Day Driving & Kia Mode"
                        } else {
                            "Driving & Dual-Kia Garage"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            if (isVaultOwner) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSwitchToWork() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Default.Work,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Work & Shifts →",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            ClinicCommuteScreen(
                state = state,
                viewModel = viewModel,
                sectionFilter = "driving",
            )
        }
    }
}

// ============================================================================
// 3. DEDICATED SCOUTING SECTION (CHAD'S SCOUTING + AUBREE & CHASE'S SCOUTING)
// ============================================================================

@Composable
fun ScoutingHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeProfile: FamilyProfile = FamilyProfile.YOU,
    onNavigateTab: (GeistTab) -> Unit = {},
    onOpenGoogleHub: () -> Unit = {},
) {
    val isYouthOrCoCaptain = activeProfile != FamilyProfile.YOU
    var scoutTab by remember(activeProfile.id) {
        mutableStateOf(if (isYouthOrCoCaptain) "kids" else "badges") // kids | badges | frontier
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            SegmentedPillRow(
                options = if (isYouthOrCoCaptain) {
                    listOf(
                        "kids" to "Kids' Scouting",
                        "badges" to "18 Merit Badges",
                        "frontier" to "Frontier & Council",
                    )
                } else {
                    listOf(
                        "badges" to "18 Badges",
                        "kids" to "Kids' Scouting",
                        "frontier" to "Frontier & Council",
                    )
                },
                selected = scoutTab,
                onSelect = { scoutTab = it },
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            when (scoutTab) {
                "badges" -> WeeklyRhythmScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateTab = onNavigateTab,
                    onOpenGoogleHub = onOpenGoogleHub,
                    displayMode = "scouting_badges",
                )
                "frontier" -> WeeklyRhythmScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateTab = onNavigateTab,
                    onOpenGoogleHub = onOpenGoogleHub,
                    displayMode = "scouting_frontier",
                )
                else -> KidsScoutingSubScreen(
                    state = state,
                    viewModel = viewModel,
                    activeProfile = activeProfile,
                )
            }
        }
    }
}

@Composable
private fun KidsScoutingSubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeProfile: FamilyProfile,
) {
    var selectedKid by remember(activeProfile.id) {
        mutableStateOf(if (activeProfile == FamilyProfile.CHASE) "chase" else "aubree")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            PhotographicHeroCard(
                photoRes = R.drawable.photo_trail_compass,
                minHeight = 168.dp,
                scrimTopAlpha = 0.25f,
                scrimMidAlpha = 0.58f,
                scrimBottomAlpha = 0.90f,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FrostedGlassPill(text = "SCOUTING AMERICA · YOUTH ADVANCEMENT")
                    FrostedGlassPill(text = "Hawk Mountain #528", accentColor = Gold400)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Explore, contentDescription = null, tint = Gold500, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Aubree & Chase Scouting",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Scoutbook Plus, 21-Badge Eagle Trail, Eagle Project Workbook, Ranks & Camping",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E6DC),
                        )
                    }
                }
            }
        }

        item {
            SegmentedPillRow(
                options = listOf(
                    "aubree" to "Aubree (Star → Eagle)",
                    "chase" to "Chase (Trail to Eagle)",
                ),
                selected = selectedKid,
                onSelect = { selectedKid = it },
            )
        }

        item {
            var kidsCategory by remember { mutableStateOf("binder") } // binder | eagle | outdoor | coh
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SegmentedPillRow(
                    options = listOf(
                        "binder" to "Binder & Totals",
                        "eagle" to "Eagle & Ranks",
                        "outdoor" to "OA & Outdoor",
                        "coh" to "Court of Honor",
                    ),
                    selected = kidsCategory,
                    onSelect = { kidsCategory = it },
                )

                when (kidsCategory) {
                    "binder" -> {
                        YouthEagleTimelinePosterCard(
                            state = state,
                            viewModel = viewModel,
                            selectedKid = selectedKid,
                        )

                        ScoutbookPlusYouthBinderCard(
                            state = state,
                            viewModel = viewModel,
                            defaultScoutKey = selectedKid,
                            initiallyExpanded = true,
                        )

                        KidsPamphletReadingProgressCard(
                            state = state,
                            viewModel = viewModel,
                            selectedKid = selectedKid,
                        )

                        YouthPositionOfResponsibilityTenureCard(
                            state = state,
                            viewModel = viewModel,
                            defaultYouthId = selectedKid,
                        )

                        KittatinnyOaAndServiceHoursCard(
                            state = state,
                            viewModel = viewModel,
                        )
                    }

                    "eagle" -> {
                        YouthEagleTimelinePosterCard(
                            state = state,
                            viewModel = viewModel,
                            selectedKid = selectedKid,
                        )

                        if (selectedKid == "chase") {
                            ChaseScoutingRankBoardCard(
                                state = state,
                                viewModel = viewModel,
                            )
                            YouthAdvancementChecklistCard(
                                title = "Chase · Trail to First Class Skills",
                                subtitle = "Scouting America Scout, Tenderfoot, Second Class & First Class skills",
                                milestones = YouthScoutAdvancement.chaseTrailToFirstClassMilestones,
                                donePipe = state.settings["chaseAdvancementDonePipe"],
                                onToggleMilestone = { id ->
                                    val next = YouthScoutAdvancement.toggleDoneId(
                                        state.settings["chaseAdvancementDonePipe"],
                                        id,
                                    )
                                    viewModel.saveSetting("chaseAdvancementDonePipe", next)
                                },
                            )
                        } else {
                            YouthAdvancementChecklistCard(
                                title = "Aubree · Star → Life → Eagle Milestones",
                                subtitle = "Scouting America Life Rank milestones & Eagle service planning",
                                milestones = YouthScoutAdvancement.aubreeStarToEagleMilestones,
                                donePipe = state.settings["aubreeAdvancementDonePipe"],
                                onToggleMilestone = { id ->
                                    val next = YouthScoutAdvancement.toggleDoneId(
                                        state.settings["aubreeAdvancementDonePipe"],
                                        id,
                                    )
                                    viewModel.saveSetting("aubreeAdvancementDonePipe", next)
                                },
                            )
                        }

                        AubreeEagleBinderVisualCard(
                            state = state,
                            viewModel = viewModel,
                            defaultScoutKey = selectedKid,
                        )

                        YouthPositionOfResponsibilityTenureCard(
                            state = state,
                            viewModel = viewModel,
                            defaultYouthId = selectedKid,
                        )

                        EagleCourtOfHonorAndBirthdayRunwayCard(
                            state = state,
                            viewModel = viewModel,
                            initialYouthKey = selectedKid,
                        )

                        KidsMbcContactDirectoryCard(
                            state = state,
                            viewModel = viewModel,
                            defaultYouthKey = selectedKid,
                        )

                        EagleServiceProjectPlannerCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        EagleProjectWorkbookAndThreePartBlueCard(
                            state = state,
                            viewModel = viewModel,
                            defaultScoutKey = selectedKid,
                            showBlueCardStudio = false,
                        )

                        BoardOfReviewCoachAndEagleRefsCard(
                            state = state,
                            viewModel = viewModel,
                            selectedKid = selectedKid,
                        )

                        EagleBorMockDeckCard(
                            state = state,
                            viewModel = viewModel,
                            defaultScoutKey = selectedKid,
                        )

                        EaglePalmSimulatorCard(
                            state = state,
                            viewModel = viewModel,
                            selectedKid = selectedKid,
                        )

                        CubScoutAdventuresAndEagle512728Card(
                            state = state,
                            viewModel = viewModel,
                            defaultScoutKey = selectedKid,
                        )
                    }

                    "outdoor" -> {
                        PatrolDutchOvenRecipeScalerCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        CampoutGrubmasterCostSplitterCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        TrailFoodCalorieWeightAndBearBagCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        HmsrSummerCampWeekPlannerCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        KittatinnyLodge5DuesAndBrotherhoodCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        KittatinnyLodge5PatchTradingCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        KittatinnyOaAndServiceHoursCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        OaAndNationalOutdoorAwardsCard(
                            state = state,
                            viewModel = viewModel,
                            selectedKid = selectedKid,
                        )

                        CampoutDutyAndGrubPlannerCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        WeatherTierCampoutPackingCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        CampoutFamilyPackingLoadoutCard(
                            state = state,
                            viewModel = viewModel,
                        )
                    }

                    "coh" -> {
                        BlueGoldAndCohPotluckSignupCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        CourtOfHonorRecognitionCard(
                            state = state,
                            viewModel = viewModel,
                        )

                        CourtOfHonorPhotographicWall(state = state)
                    }
                }
            }
        }
    }
}
