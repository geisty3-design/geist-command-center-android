package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.BadgeCounselorTeachingNotesEngine
import com.geist.commandcenter.data.CourtOfHonorRecognitionEngine
import com.geist.commandcenter.data.CustomBadgeTeachingNote
import com.geist.commandcenter.data.EaglePalmSimulatorEngine
import com.geist.commandcenter.data.FrontierKey3AndRecharterEngine
import com.geist.commandcenter.data.FrontierUnitKey3Record
import com.geist.commandcenter.data.MultiScoutWorkshopEngine
import com.geist.commandcenter.data.MultiScoutWorkshopRoster
import com.geist.commandcenter.data.OaAndNationalOutdoorEligibilityEngine
import com.geist.commandcenter.data.ScoutbookPlusYouthEngine
import com.geist.commandcenter.data.WorkshopScoutEntry
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyV56Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. SCOUTING -> KIDS: AUTOMATIC EAGLE PALM SIMULATOR CARD
// ============================================================================

@Composable
fun EaglePalmSimulatorCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    selectedKid: String,
) {
    val profileKey = "scoutbookPlus_${selectedKid}_json"
    val extraKey = EaglePalmSimulatorEngine.settingKeyExtra(selectedKid)
    val whatIfExtra = state.settings[extraKey]?.toIntOrNull()?.coerceIn(0, 30) ?: 0

    val profile = remember(state.settings[profileKey], selectedKid) {
        ScoutbookPlusYouthEngine.parseProfileJson(state.settings[profileKey], selectedKid)
    }
    val report = remember(profile, whatIfExtra) {
        EaglePalmSimulatorEngine.simulate(profile, whatIfExtra)
    }

    val badgeLabel = if (report.palmsEarnedCount > 0) {
        "${report.palmsEarnedCount} Palm(s) · ${report.simulatedTotalBadges} MBs"
    } else {
        "${report.simulatedTotalBadges}/26 MBs"
    }

    CollapsibleBentoCard(
        title = "${report.scoutName} · Eagle Palm Simulator",
        subtitle = "Instant Eagle BOR Palms, 5-badge blocks beyond 21 & Bronze/Gold/Silver pin combination",
        badgeText = badgeLabel,
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Forest800,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "OFFICIAL PIN WEARING COMBINATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = report.pinWearingLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "${report.actualCompletedBadges} completed in Scoutbook Plus" +
                            (if (report.whatIfExtraBadges > 0) " + ${report.whatIfExtraBadges} simulated = ${report.simulatedTotalBadges} total" else "") +
                            " · ${report.badgesNeededForNextPalm} more badge(s) to reach ${report.nextPalmTargetBadges} MB Palm",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                    )
                    if (report.instantEagleBorPalmsCount > 0) {
                        Text(
                            text = "Instant Eagle BOR Rule: ${report.instantEagleBorPalmsCount} Palm(s) eligible immediately at Eagle Board of Review (no 3-month wait)!",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Interactive What-If Extra Badges Stepper
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "What-If Extra Merit Badges (+${report.whatIfExtraBadges})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${report.inProgressBadges} currently In-Progress in Scoutbook Plus",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.saveSetting(extraKey, (whatIfExtra - 1).coerceAtLeast(0).toString())
                            },
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Fewer simulated badges")
                        }
                        Text(
                            text = "+$whatIfExtra",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        IconButton(
                            onClick = {
                                viewModel.saveSetting(extraKey, (whatIfExtra + 1).coerceAtMost(30).toString())
                            },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "More simulated badges")
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                if (report.inProgressBadges > 0) {
                    OutlinedButton(
                        onClick = { viewModel.saveSetting(extraKey, report.inProgressBadges.toString()) },
                    ) {
                        Text("Simulate +${report.inProgressBadges} In-Progress")
                    }
                }
                OutlinedButton(
                    onClick = {
                        val toNext = (report.nextPalmTargetBadges - report.actualCompletedBadges).coerceIn(0, 30)
                        viewModel.saveSetting(extraKey, toNext.toString())
                    },
                ) {
                    Text("Jump to ${report.nextPalmTargetBadges} MBs")
                }
                if (whatIfExtra > 0) {
                    OutlinedButton(onClick = { viewModel.saveSetting(extraKey, "0") }) {
                        Text("Reset (0)")
                    }
                }
            }

            Text(
                text = "Eagle Palm Milestone Ladder (Silver = 15 · Gold = 10 · Bronze = 5)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
            )

            report.ladderSteps.forEach { step ->
                val statusTag = when {
                    step.reachedActual -> "EARNED"
                    step.reachedSimulated -> "WHAT-IF"
                    else -> "${(step.totalBadgesTarget - report.simulatedTotalBadges).coerceAtLeast(0)} left"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${step.totalBadgesTarget} Merit Badges — Palm #${step.palmNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Wear: ${step.wearingComboLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = when {
                                step.reachedActual -> Color(0xFF065F46)
                                step.reachedSimulated -> Gold500
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ) {
                            Text(
                                text = statusTag,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    step.reachedActual -> Color.White
                                    step.reachedSimulated -> Color(0xFF1A2E22)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 2. SCOUTING -> KIDS: WITAUCHSOMAN LODGE #44 OA & NATIONAL OUTDOOR AWARDS CARD
// ============================================================================

@Composable
fun OaAndNationalOutdoorAwardsCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    selectedKid: String,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val profileKey = "scoutbookPlus_${selectedKid}_json"
    val profile = remember(state.settings[profileKey], selectedKid) {
        ScoutbookPlusYouthEngine.parseProfileJson(state.settings[profileKey], selectedKid)
    }
    val report = remember(profile, todayIso) {
        OaAndNationalOutdoorEligibilityEngine.evaluate(profile, todayIso)
    }

    val earnedSegments = report.noaSegments.count { it.isSegmentEarned }
    val badgeSummary = if (report.isOaElectionEligible || profile.oaStatus.isNotBlank()) {
        "OA Ready · $earnedSegments/3 NOA"
    } else {
        "OA ${report.totalQualifyingOaNights2Yr}/15n · $earnedSegments/3 NOA"
    }

    CollapsibleBentoCard(
        title = "${report.scoutName} · OA & National Outdoor Awards",
        subtitle = "Witauchsoman Lodge #44 2-year 15-night rule + NOA Camping, Hiking & Conservation",
        badgeText = badgeSummary,
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (report.isOaElectionEligible || profile.oaStatus.isNotBlank()) Forest800 else MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                val onDark = report.isOaElectionEligible || profile.oaStatus.isNotBlank()
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "ORDER OF THE ARROW · ${report.lodgeLabel.uppercase(Locale.US)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (onDark) Gold400 else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = report.oaStatusSummary,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (onDark) Color.White else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "First Class+: ${if (report.isFirstClassOrHigher) "Yes" else "Not yet"} · " +
                            "5-Night Long-Term Camp (2 yr): ${if (report.hasLongTerm5NightCamp2Yr) "Yes (5n)" else "No (0n)"} · " +
                            "Short-Term Tent Nights (2 yr): ${report.shortTermTentNights2Yr}n · " +
                            "Total Qualifying: ${report.totalQualifyingOaNights2Yr}/15 nights",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (onDark) Color(0xFFD5E6DC) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Quick OA Membership Status Chip Selector (writes straight to ScoutbookPlusYouthProfile!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                listOf("" to "Pre-Election", "Candidate" to "Candidate", "Ordeal" to "Ordeal", "Brotherhood" to "Brotherhood", "Vigil" to "Vigil").forEach { (code, label) ->
                    FilterChip(
                        selected = profile.oaStatus == code,
                        onClick = {
                            val updated = profile.copy(
                                oaStatus = code,
                                oaLodgeName = profile.oaLodgeName.ifBlank { OaAndNationalOutdoorEligibilityEngine.DEFAULT_LODGE_LABEL },
                            )
                            viewModel.saveSetting(profileKey, ScoutbookPlusYouthEngine.encodeProfileJson(updated))
                        },
                        label = { Text("OA: $label") },
                    )
                }
            }

            HorizontalDivider()

            Text(
                text = "National Outdoor Awards (NOA) Segments (Live from Scoutbook Plus Logs)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
            )

            report.noaSegments.forEach { seg ->
                val progress = (seg.currentMetric / seg.targetMetric).toFloat().coerceIn(0f, 1f)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = seg.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = if (seg.isSegmentEarned) {
                                    if (seg.goldDevicesEarned > 0) "EARNED + ${seg.goldDevicesEarned} Gold" else "SEGMENT EARNED"
                                } else {
                                    "${String.format(Locale.US, "%.1f", seg.currentMetric)} / ${seg.targetMetric.toInt()} ${seg.unitLabel}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (seg.isSegmentEarned) Color(0xFF065F46) else MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)),
                        )
                        Text(
                            text = "${seg.requiredBadgeLabel}: ${if (seg.hasRequiredBadge) "Completed ✓" else "Needed"} · " +
                                "First Class+: ${if (report.isFirstClassOrHigher) "Yes ✓" else "Needed"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. SCOUTING -> 18 BADGES: MULTI-SCOUT MIDWAY / TROOP WORKSHOP MODE CARD
// ============================================================================

@Composable
fun MultiScoutWorkshopModeCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rosters = remember(state.settings[MultiScoutWorkshopEngine.SETTINGS_KEY]) {
        MultiScoutWorkshopEngine.parseRosters(state.settings[MultiScoutWorkshopEngine.SETTINGS_KEY])
    }

    var selectedRosterId by remember(rosters.size) {
        mutableStateOf(rosters.firstOrNull()?.id.orEmpty())
    }
    var showCreateForm by remember { mutableStateOf(rosters.isEmpty()) }
    var newTitle by remember { mutableStateOf("Frontier Merit Badge Midway") }
    var newBadgeId by remember { mutableStateOf(state.meritBadges.firstOrNull()?.id ?: "first-aid") }
    var newDateIso by remember { mutableStateOf(todayIso) }
    var newLocation by remember { mutableStateOf("Hawk Mountain / Frontier Workshop (Two-Deep)") }
    var newTwoDeepAdult by remember { mutableStateOf("2nd Registered Adult / Unit Leader On-Site") }
    var newReqCols by remember(newBadgeId) {
        val b = state.meritBadges.firstOrNull { it.id == newBadgeId }
        mutableStateOf(MultiScoutWorkshopEngine.defaultColumnsForBadge(b).joinToString(", "))
    }

    var scoutNameInput by remember { mutableStateOf("") }
    var scoutTroopInput by remember { mutableStateOf("Troop ") }

    fun saveRosters(next: List<MultiScoutWorkshopRoster>) {
        viewModel.saveSetting(MultiScoutWorkshopEngine.SETTINGS_KEY, MultiScoutWorkshopEngine.encodeRosters(next))
    }

    val activeRoster = rosters.firstOrNull { it.id == selectedRosterId } ?: rosters.firstOrNull()

    CollapsibleBentoCard(
        title = "Multi-Scout Midway & Troop Workshop Mode",
        subtitle = "Group requirement matrix for up to 20 Scouts + 1-tap YPT Advancement Chair & CSV export",
        badgeText = "${rosters.size} Workshop(s)",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (rosters.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    rosters.forEach { r ->
                        FilterChip(
                            selected = activeRoster?.id == r.id,
                            onClick = { selectedRosterId = r.id },
                            label = { Text("${r.badgeName} · ${r.scouts.size} Scouts") },
                        )
                    }
                    FilterChip(
                        selected = showCreateForm,
                        onClick = { showCreateForm = !showCreateForm },
                        label = { Text(if (showCreateForm) "Close New" else "+ New Workshop") },
                    )
                }
            }

            if (showCreateForm || rosters.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Create Group Merit Badge Workshop",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        ModernTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = "Workshop / Midway Event Title",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            state.meritBadges.forEach { mb ->
                                FilterChip(
                                    selected = newBadgeId == mb.id,
                                    onClick = {
                                        newBadgeId = mb.id
                                        newReqCols = MultiScoutWorkshopEngine.defaultColumnsForBadge(mb).joinToString(", ")
                                    },
                                    label = { Text(mb.name) },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DatePickerPill(
                                label = "Workshop Date",
                                dateIso = newDateIso,
                                onDateSelected = { newDateIso = it },
                                modifier = Modifier.weight(1f),
                            )
                            ModernTextField(
                                value = newLocation,
                                onValueChange = { newLocation = it },
                                label = "Location",
                                modifier = Modifier.weight(1.2f),
                            )
                        }
                        ModernTextField(
                            value = newTwoDeepAdult,
                            onValueChange = { newTwoDeepAdult = it },
                            label = "YPT Two-Deep Registered Adult Partner",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ModernTextField(
                            value = newReqCols,
                            onValueChange = { newReqCols = it },
                            label = "Requirements Covered (comma-separated, e.g. Req 1, Req 2, Req 5a)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                val badge = state.meritBadges.firstOrNull { it.id == newBadgeId }
                                val pipe = newReqCols.split(",", "||")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .ifEmpty { listOf("Req 1", "Req 2", "Req 3", "Req 4") }
                                    .joinToString("||")
                                val created = MultiScoutWorkshopRoster(
                                    id = UUID.randomUUID().toString(),
                                    workshopTitle = newTitle.trim().ifBlank { "Merit Badge Workshop" },
                                    badgeId = newBadgeId,
                                    badgeName = badge?.name ?: "First Aid",
                                    dateIso = newDateIso,
                                    location = newLocation.trim(),
                                    twoDeepAdultPartner = newTwoDeepAdult.trim(),
                                    reqColumnsPipe = pipe,
                                    scouts = emptyList(),
                                )
                                val updated = listOf(created) + rosters
                                saveRosters(updated)
                                selectedRosterId = created.id
                                showCreateForm = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Start Workshop Roster")
                        }
                    }
                }
            }

            if (activeRoster != null) {
                val cols = activeRoster.reqColumns()
                val completeCount = activeRoster.scouts.count { s -> cols.all { it in s.completedReqSet() } }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Forest800,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${activeRoster.badgeName} · ${activeRoster.workshopTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    saveRosters(rosters.filterNot { it.id == activeRoster.id })
                                },
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Workshop", tint = Gold400)
                            }
                        }
                        Text(
                            text = "${activeRoster.dateIso} · ${activeRoster.location} · YPT Partner: ${activeRoster.twoDeepAdultPartner}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E6DC),
                        )
                        Text(
                            text = "${activeRoster.scouts.size} Scout(s) · $completeCount Complete · ${activeRoster.scouts.size - completeCount} Partial",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                // Batch column checkoff strip
                if (activeRoster.scouts.isNotEmpty()) {
                    Text(
                        text = "1-Tap Group Demo Sign-Off (Toggle Requirement for Entire Group):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        cols.forEach { req ->
                            val allDone = activeRoster.scouts.all { req in it.completedReqSet() }
                            FilterChip(
                                selected = allDone,
                                onClick = {
                                    val toggled = MultiScoutWorkshopEngine.markRequirementForAllScouts(activeRoster, req)
                                    saveRosters(rosters.map { if (it.id == activeRoster.id) toggled else it })
                                },
                                label = { Text("All: $req") },
                            )
                        }
                    }
                }

                // Add Scout row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = scoutNameInput,
                        onValueChange = { scoutNameInput = it },
                        label = "Scout First Name + Initial",
                        modifier = Modifier.weight(1.2f),
                    )
                    ModernTextField(
                        value = scoutTroopInput,
                        onValueChange = { scoutTroopInput = it },
                        label = "Troop #",
                        modifier = Modifier.weight(0.8f),
                    )
                    Button(
                        onClick = {
                            val cleanName = scoutNameInput.trim()
                            if (cleanName.isNotBlank() && activeRoster.scouts.size < 25) {
                                val entry = WorkshopScoutEntry(
                                    id = UUID.randomUUID().toString(),
                                    scoutName = cleanName,
                                    troopNumber = scoutTroopInput.trim(),
                                )
                                val nextRoster = activeRoster.copy(scouts = activeRoster.scouts + entry)
                                saveRosters(rosters.map { if (it.id == activeRoster.id) nextRoster else it })
                                scoutNameInput = ""
                            }
                        },
                    ) {
                        Text("Add")
                    }
                }

                // Per-Scout requirement matrix
                activeRoster.scouts.forEach { scout ->
                    val doneSet = scout.completedReqSet()
                    val isComplete = cols.isNotEmpty() && cols.all { it in doneSet }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${scout.scoutName} (${scout.troopNumber.ifBlank { "Troop" }})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = if (isComplete) "COMPLETE (${cols.size}/${cols.size})" else "Partial (${doneSet.size}/${cols.size} signed)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isComplete) Color(0xFF065F46) else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Row {
                                    OutlinedButton(
                                        onClick = {
                                            val noteSummary = "${activeRoster.workshopTitle} (${activeRoster.dateIso}): Signed ${doneSet.joinToString(", ").ifBlank { "Attendance" }}"
                                            viewModel.addScoutProgress(
                                                activeRoster.badgeId,
                                                scout.scoutName,
                                                scout.troopNumber,
                                                noteSummary,
                                            )
                                            Toast.makeText(context, "Added ${scout.scoutName} to Tracked Blue Cards", Toast.LENGTH_SHORT).show()
                                        },
                                    ) {
                                        Text("→ Blue Cards")
                                    }
                                    IconButton(
                                        onClick = {
                                            val nextRoster = activeRoster.copy(
                                                scouts = activeRoster.scouts.filterNot { it.id == scout.id }
                                            )
                                            saveRosters(rosters.map { if (it.id == activeRoster.id) nextRoster else it })
                                        },
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove Scout", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                cols.forEach { req ->
                                    val checked = req in doneSet
                                    FilterChip(
                                        selected = checked,
                                        onClick = {
                                            val toggled = MultiScoutWorkshopEngine.toggleScoutRequirement(activeRoster, scout.id, req)
                                            saveRosters(rosters.map { if (it.id == activeRoster.id) toggled else it })
                                        },
                                        label = { Text(if (checked) "✓ $req" else req) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Batch Copy YPT Summary & Scoutbook CSV
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = {
                            val summary = MultiScoutWorkshopEngine.buildAdvancementChairSummary(activeRoster)
                            copyV56Clip(context, "YPT Advancement Chair Summary", summary)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy YPT Summary")
                    }
                    OutlinedButton(
                        onClick = {
                            val csv = MultiScoutWorkshopEngine.buildScoutbookBatchCsv(activeRoster)
                            copyV56Clip(context, "Workshop Scoutbook CSV", csv)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Copy Scoutbook CSV")
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. SCOUTING -> 18 BADGES: PER-BADGE COUNSELOR TEACHING NOTES & BERKS EXAMPLES
// ============================================================================

@Composable
fun BadgeCounselorTeachingNotesCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialBadgeId: String = "first-aid",
) {
    val context = LocalContext.current
    var selectedBadgeId by remember(initialBadgeId) {
        mutableStateOf(initialBadgeId.ifBlank { "first-aid" })
    }
    val customNotesMap = remember(state.settings[BadgeCounselorTeachingNotesEngine.SETTINGS_KEY]) {
        BadgeCounselorTeachingNotesEngine.parseCustomNotes(
            state.settings[BadgeCounselorTeachingNotesEngine.SETTINGS_KEY]
        )
    }

    val guide = remember(selectedBadgeId) {
        BadgeCounselorTeachingNotesEngine.guideForBadge(selectedBadgeId)
    }
    val currentCustom = customNotesMap[selectedBadgeId] ?: CustomBadgeTeachingNote(badgeId = selectedBadgeId)

    var talkingPoints by remember(selectedBadgeId, currentCustom.customTalkingPoints) {
        mutableStateOf(currentCustom.customTalkingPoints)
    }
    var demoGear by remember(selectedBadgeId, currentCustom.demoGearChecklist) {
        mutableStateOf(currentCustom.demoGearChecklist)
    }
    var localSpot by remember(selectedBadgeId, currentCustom.favoriteLocalSpot) {
        mutableStateOf(currentCustom.favoriteLocalSpot)
    }

    CollapsibleBentoCard(
        title = "Counselor Teaching Notes & Berks County Hooks",
        subtitle = "Local Birdsboro / Hawk Mountain #528 examples, discussion prompts & demo gear across your 18 badges",
        badgeText = "18 Local Guides",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                state.meritBadges.forEach { mb ->
                    val hasCustom = customNotesMap[mb.id]?.let {
                        it.customTalkingPoints.isNotBlank() || it.demoGearChecklist.isNotBlank()
                    } == true
                    FilterChip(
                        selected = selectedBadgeId == mb.id,
                        onClick = { selectedBadgeId = mb.id },
                        label = { Text(if (hasCustom) "★ ${mb.name}" else mb.name) },
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Forest800,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${guide.badgeName.uppercase(Locale.US)} · BERKS COUNTY & HAWK MOUNTAIN #528 HOOK",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = guide.berksLocalExample,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                    Text(
                        text = "Scout Opening Question: \"${guide.discussionHookQuestion}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = Gold400,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Suggested Tabletop Gear: ${guide.recommendedDemoGear}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                    )
                }
            }

            ModernTextField(
                value = talkingPoints,
                onValueChange = { talkingPoints = it },
                label = "My Personal Counselor Talking Points (${guide.badgeName})",
                placeholder = "e.g. Favorite clinical story, common Req pitfalls, check logbook dates...",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = demoGear,
                    onValueChange = { demoGear = it },
                    label = "My Demo Tote / Gear to Pack",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = localSpot,
                    onValueChange = { localSpot = it },
                    label = "Local Berks Spot / Venue",
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val nextMap = customNotesMap.toMutableMap()
                        nextMap[selectedBadgeId] = CustomBadgeTeachingNote(
                            badgeId = selectedBadgeId,
                            customTalkingPoints = talkingPoints.trim(),
                            demoGearChecklist = demoGear.trim(),
                            favoriteLocalSpot = localSpot.trim(),
                        )
                        viewModel.saveSetting(
                            BadgeCounselorTeachingNotesEngine.SETTINGS_KEY,
                            BadgeCounselorTeachingNotesEngine.encodeCustomNotes(nextMap),
                        )
                        Toast.makeText(context, "Saved ${guide.badgeName} Counselor Notes", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Counselor Notes")
                }
                OutlinedButton(
                    onClick = {
                        val sheet = buildString {
                            appendLine("${guide.badgeName} Merit Badge — Counselor Session Prep")
                            appendLine("Berks / Local Hook: ${guide.berksLocalExample}")
                            appendLine("Discussion Prompt: ${guide.discussionHookQuestion}")
                            appendLine("Demo Gear: ${demoGear.ifBlank { guide.recommendedDemoGear }}")
                            if (localSpot.isNotBlank()) appendLine("Venue / Spot: $localSpot")
                            if (talkingPoints.isNotBlank()) appendLine("My Notes: $talkingPoints")
                        }.trimEnd()
                        copyV56Clip(context, "${guide.badgeName} Prep Card", sheet)
                    },
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
            }
        }
    }
}

// ============================================================================
// 5. SCOUTING -> FRONTIER: ASSIGNED UNITS KEY-3 DIRECTORY & CHARTER RENEWAL CARD
// ============================================================================

@Composable
fun FrontierKey3AndCharterRenewalCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val units = remember(state.settings[FrontierKey3AndRecharterEngine.SETTINGS_KEY]) {
        FrontierKey3AndRecharterEngine.parseUnits(
            state.settings[FrontierKey3AndRecharterEngine.SETTINGS_KEY]
        )
    }
    val audits = remember(units, todayIso) {
        units.map { FrontierKey3AndRecharterEngine.auditUnit(it, todayIso) }
    }

    var showAddUnit by remember { mutableStateOf(units.isEmpty()) }
    var unitName by remember { mutableStateOf("") }
    var charteredOrg by remember { mutableStateOf("") }
    var renewalYm by remember { mutableStateOf("2027-02") }
    var smName by remember { mutableStateOf("") }
    var smPhone by remember { mutableStateOf("") }
    var smEmail by remember { mutableStateOf("") }
    var ccName by remember { mutableStateOf("") }
    var ccPhone by remember { mutableStateOf("") }
    var ccEmail by remember { mutableStateOf("") }
    var corName by remember { mutableStateOf("") }
    var corPhone by remember { mutableStateOf("") }
    var corEmail by remember { mutableStateOf("") }

    fun saveUnits(next: List<FrontierUnitKey3Record>) {
        viewModel.saveSetting(
            FrontierKey3AndRecharterEngine.SETTINGS_KEY,
            FrontierKey3AndRecharterEngine.encodeUnits(next),
        )
    }

    val dueSoonCount = audits.count { it.statusBadge == "DUE_SOON" || it.statusBadge == "OVERDUE" }
    val badgeLabel = when {
        units.isEmpty() -> "Key-3 & Recharter"
        dueSoonCount > 0 -> "$dueSoonCount Renewal Alert"
        else -> "${units.size} Unit(s) On Track"
    }

    CollapsibleBentoCard(
        title = "Assigned Units Key-3 & Charter Renewal",
        subtitle = "Frontier District SM/CM, Committee Chair & COR directory + 5-step annual renewal checklist",
        badgeText = badgeLabel,
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Assigned Frontier Units (${units.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                OutlinedButton(onClick = { showAddUnit = !showAddUnit }) {
                    Text(if (showAddUnit) "Close Form" else "+ Add Assigned Unit")
                }
            }

            if (showAddUnit) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModernTextField(
                                value = unitName,
                                onValueChange = { unitName = it },
                                label = "Unit (e.g. Troop 595 / Pack 595)",
                                modifier = Modifier.weight(1.1f),
                            )
                            ModernTextField(
                                value = renewalYm,
                                onValueChange = { renewalYm = it },
                                label = "Renewal (YYYY-MM)",
                                modifier = Modifier.weight(0.9f),
                            )
                        }
                        ModernTextField(
                            value = charteredOrg,
                            onValueChange = { charteredOrg = it },
                            label = "Chartered Organization",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("Unit Leader (SM / CM / Advisor)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModernTextField(value = smName, onValueChange = { smName = it }, label = "Name", modifier = Modifier.weight(1f))
                            ModernTextField(value = smPhone, onValueChange = { smPhone = it }, label = "Phone", modifier = Modifier.weight(1f))
                            ModernTextField(value = smEmail, onValueChange = { smEmail = it }, label = "Email", modifier = Modifier.weight(1.1f))
                        }
                        Text("Committee Chair (CC)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModernTextField(value = ccName, onValueChange = { ccName = it }, label = "Name", modifier = Modifier.weight(1f))
                            ModernTextField(value = ccPhone, onValueChange = { ccPhone = it }, label = "Phone", modifier = Modifier.weight(1f))
                            ModernTextField(value = ccEmail, onValueChange = { ccEmail = it }, label = "Email", modifier = Modifier.weight(1.1f))
                        }
                        Text("Chartered Org Rep (COR)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModernTextField(value = corName, onValueChange = { corName = it }, label = "Name", modifier = Modifier.weight(1f))
                            ModernTextField(value = corPhone, onValueChange = { corPhone = it }, label = "Phone", modifier = Modifier.weight(1f))
                            ModernTextField(value = corEmail, onValueChange = { corEmail = it }, label = "Email", modifier = Modifier.weight(1.1f))
                        }
                        Button(
                            onClick = {
                                val cleanUnit = unitName.trim()
                                if (cleanUnit.isNotBlank()) {
                                    val rec = FrontierUnitKey3Record(
                                        id = UUID.randomUUID().toString(),
                                        unitName = cleanUnit,
                                        charteredOrg = charteredOrg.trim(),
                                        charterRenewalYm = renewalYm.trim(),
                                        unitLeaderName = smName.trim(),
                                        unitLeaderPhone = smPhone.trim(),
                                        unitLeaderEmail = smEmail.trim(),
                                        committeeChairName = ccName.trim(),
                                        committeeChairPhone = ccPhone.trim(),
                                        committeeChairEmail = ccEmail.trim(),
                                        corName = corName.trim(),
                                        corPhone = corPhone.trim(),
                                        corEmail = corEmail.trim(),
                                    )
                                    saveUnits(listOf(rec) + units)
                                    unitName = ""
                                    charteredOrg = ""
                                    smName = ""; smPhone = ""; smEmail = ""
                                    ccName = ""; ccPhone = ""; ccEmail = ""
                                    corName = ""; corPhone = ""; corEmail = ""
                                    showAddUnit = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save Unit Key-3 Directory")
                        }
                    }
                }
            }

            audits.forEach { audit ->
                val u = audit.record
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${u.unitName} · Renewal ${u.charterRenewalYm.ifBlank { "TBD" }}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (u.charteredOrg.isNotBlank()) {
                                    Text(
                                        text = u.charteredOrg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = when (audit.statusBadge) {
                                        "RENEWED" -> Color(0xFF065F46)
                                        "OVERDUE" -> Color(0xFFB91C1C)
                                        "DUE_SOON" -> Gold500
                                        else -> Forest800
                                    },
                                ) {
                                    Text(
                                        text = "${audit.statusBadge} (${audit.completedCount}/${audit.totalSteps})",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (audit.statusBadge == "DUE_SOON") Color(0xFF1A2E22) else Color.White,
                                    )
                                }
                                IconButton(onClick = { saveUnits(units.filterNot { it.id == u.id }) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Unit", modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Key-3 Contact Rows with 1-tap Call / Email
                        listOf(
                            Triple("Unit Leader", u.unitLeaderName, u.unitLeaderPhone to u.unitLeaderEmail),
                            Triple("Committee Chair", u.committeeChairName, u.committeeChairPhone to u.committeeChairEmail),
                            Triple("COR", u.corName, u.corPhone to u.corEmail),
                        ).forEach { (role, personName, contactPair) ->
                            val (phone, email) = contactPair
                            if (personName.isNotBlank() || phone.isNotBlank() || email.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "$role: ${personName.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row {
                                        if (phone.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Default.Call, contentDescription = "Call $role", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        if (email.isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(Icons.Default.Email, contentDescription = "Email $role", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (audit.key3GroupEmailsCsv.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val uri = Uri.parse(
                                            "mailto:${audit.key3GroupEmailsCsv}?subject=${Uri.encode("${u.unitName} Commissioner Check-In & Charter Renewal (${u.charterRenewalYm})")}"
                                        )
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, uri))
                                    }.onFailure {
                                        copyV56Clip(context, "${u.unitName} Key-3 Emails", audit.key3GroupEmailsCsv)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Email Entire ${u.unitName} Key-3 Together")
                            }
                        }

                        Text(
                            text = "5-Step Annual Unit & Member Renewal Checklist:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        FrontierKey3AndRecharterEngine.RENEWAL_STEPS.forEach { step ->
                            val checked = step.stepId in u.completedStepsSet()
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    val toggled = FrontierKey3AndRecharterEngine.toggleChecklistStep(u, step.stepId)
                                    saveUnits(units.map { if (it.id == u.id) toggled else it })
                                },
                                label = { Text(if (checked) "✓ ${step.label}" else step.label) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 6. SCOUTING -> KIDS: SEASONAL COURT OF HONOR RECOGNITION SUMMARY CARD
// ============================================================================

@Composable
fun CourtOfHonorRecognitionCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val sinceDateIso = state.settings[CourtOfHonorRecognitionEngine.SETTINGS_KEY_LAST_COH_DATE].orEmpty()

    val aubreeProfile = remember(state.settings["scoutbookPlus_aubree_json"]) {
        ScoutbookPlusYouthEngine.parseProfileJson(state.settings["scoutbookPlus_aubree_json"], "aubree")
    }
    val chaseProfile = remember(state.settings["scoutbookPlus_chase_json"]) {
        ScoutbookPlusYouthEngine.parseProfileJson(state.settings["scoutbookPlus_chase_json"], "chase")
    }

    var scopeFilter by remember { mutableStateOf("both") } // "both" | "aubree" | "chase"

    val activeProfiles = remember(scopeFilter, aubreeProfile, chaseProfile) {
        when (scopeFilter) {
            "aubree" -> listOf(aubreeProfile)
            "chase" -> listOf(chaseProfile)
            else -> listOf(aubreeProfile, chaseProfile)
        }
    }

    val report = remember(activeProfiles, sinceDateIso) {
        CourtOfHonorRecognitionEngine.buildReport(activeProfiles, sinceDateIso)
    }

    CollapsibleBentoCard(
        title = "Seasonal Court of Honor & Scout Shop Summary",
        subtitle = "Live earned-not-yet-awarded Ranks, Silver/Green-Border Merit Badges & Awards for Aubree & Chase",
        badgeText = "${report.pendingToPresent.size} To Present",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "both" to "Aubree + Chase",
                    "aubree" to "Aubree Only",
                    "chase" to "Chase Only",
                ),
                selected = scopeFilter,
                onSelect = { scopeFilter = it },
            )

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Forest800,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "HAWK MOUNTAIN #528 SCOUT SHOP PICKUP SUMMARY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "${report.rankPatchCount} Rank(s) · ${report.silverBorderEagleMbCount} Silver-Border Eagle MB(s) · ${report.greenBorderElectiveMbCount} Green-Border Elective MB(s) · ${report.specialAwardCount} Award(s)",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (report.pendingToPresent.isEmpty()) {
                            "All earned Ranks, Merit Badges, and Special Awards are marked Awarded!"
                        } else {
                            "${report.pendingToPresent.size} completed item(s) waiting for Court of Honor presentation"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                    )
                }
            }

            DatePickerPill(
                label = "Last Court of Honor Cutoff Date (Optional)",
                dateIso = sinceDateIso.ifBlank { todayIso },
                onDateSelected = { picked ->
                    viewModel.saveSetting(CourtOfHonorRecognitionEngine.SETTINGS_KEY_LAST_COH_DATE, picked)
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (report.pendingToPresent.isNotEmpty()) {
                report.pendingToPresent.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.scoutName} · ${item.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = item.scoutShopSupplyNote +
                                        if (item.earnedDateIso.isNotBlank()) " · Earned ${item.earnedDateIso}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (item.category == "EAGLE_MB" || item.category == "RANK") Gold500 else MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = when (item.category) {
                                        "RANK" -> "RANK"
                                        "EAGLE_MB" -> "SILVER MB"
                                        "ELECTIVE_MB" -> "GREEN MB"
                                        else -> "AWARD"
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (item.category == "EAGLE_MB" || item.category == "RANK") Color(0xFF1A2E22) else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = {
                            copyV56Clip(context, "Court of Honor Shopping List", report.formattedShoppingAndScriptText)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Shop List")
                    }
                    OutlinedButton(
                        onClick = {
                            if (scopeFilter == "both" || scopeFilter == "aubree") {
                                val nextAub = CourtOfHonorRecognitionEngine.markAllPendingAsAwarded(aubreeProfile, todayIso)
                                viewModel.saveSetting("scoutbookPlus_aubree_json", ScoutbookPlusYouthEngine.encodeProfileJson(nextAub))
                            }
                            if (scopeFilter == "both" || scopeFilter == "chase") {
                                val nextCha = CourtOfHonorRecognitionEngine.markAllPendingAsAwarded(chaseProfile, todayIso)
                                viewModel.saveSetting("scoutbookPlus_chase_json", ScoutbookPlusYouthEngine.encodeProfileJson(nextCha))
                            }
                            viewModel.saveSetting(CourtOfHonorRecognitionEngine.SETTINGS_KEY_LAST_COH_DATE, todayIso)
                            Toast.makeText(context, "Marked presented items as Awarded ($todayIso)!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mark Awarded Today")
                    }
                }
            }
        }
    }
}
