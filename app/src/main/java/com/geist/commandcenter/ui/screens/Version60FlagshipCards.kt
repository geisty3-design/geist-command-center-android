package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.BadgeCounselorGrabAndGoKitEngine
import com.geist.commandcenter.data.ClinicLeadContactEntry
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.HmsrSummerCampWeekPlannerEngine
import com.geist.commandcenter.data.MarchingBandAndFamilySizeVaultEngine
import com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine
import com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine
import com.geist.commandcenter.data.WinterCorridorAdvisoryAndBufferEngine
import com.geist.commandcenter.data.ZeroPhiMohsAndSurgicalStageEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

private fun copyV60Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. SHIFT SWAP, FLOAT COVERAGE & CLINIC LEAD DIRECTORY CARD
// ============================================================================

@Composable
fun ShiftSwapAndFloatCoverageCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[ShiftSwapAndFloatCoverageEngine.SETTINGS_KEY]
    val swapState = remember(rawJson) { ShiftSwapAndFloatCoverageEngine.parseState(rawJson) }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    val hourlyRate = state.settings["hourlyRateUsd"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val mileRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deductMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    var subTab by remember { mutableStateOf("swaps") } // swaps | leads
    var selectedClinicId by remember { mutableStateOf("lancaster") }
    var swapDate by remember { mutableStateOf(todayIso) }
    var coworkerDraft by remember { mutableStateOf("") }
    var coverageKind by remember { mutableStateOf("EXTRA_FLOAT") }
    var hoursDraft by remember { mutableStateOf("8.0") }
    var isOt by remember { mutableStateOf(false) }

    var leadNameDraft by remember { mutableStateOf("") }
    var leadHintDraft by remember { mutableStateOf("") }

    fun persist(next: com.geist.commandcenter.data.ShiftSwapDirectoryState) {
        viewModel.saveSetting(
            ShiftSwapAndFloatCoverageEngine.SETTINGS_KEY,
            ShiftSwapAndFloatCoverageEngine.encodeState(next),
        )
    }

    val openTrades = swapState.swaps.count { !it.tradeSettled }

    CollapsibleBentoCard(
        title = "Shift Swaps, Float Coverage & Lead Directory",
        subtitle = "Log float coverage ($21.96/hr + $0.76/mi), trade-backs & per-office Lead MA contacts",
        badgeText = if (openTrades > 0) "$openTrades open" else "${swapState.swaps.size} logged",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf("swaps" to "Float & Swaps", "leads" to "Clinic Lead Contacts"),
            selected = subTab,
            onSelect = { subTab = it },
        )

        val coreIds = remember {
            listOf("exeter", "wyomissing", "pottstown", "douglassville", "kutztown", "macungie", "schnecksville", "lancaster", "lewisburg", "hanover")
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val ordered = remember(state.clinics) {
                coreIds.mapNotNull { clinicMap[it] } + state.clinics.filter { it.id !in coreIds }.sortedBy { it.name }
            }
            ordered.forEach { c ->
                FilterChip(
                    selected = selectedClinicId == c.id,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        if (subTab == "swaps") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "EXTRA_FLOAT" to "Extra Float Shift (+Pay)",
                    "SWAP_COVERED" to "Covered Coworker (Owed)",
                    "SWAP_OWED" to "Coworker Covered Me",
                ).forEach { (code, lbl) ->
                    FilterChip(
                        selected = coverageKind == code,
                        onClick = { coverageKind = code },
                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                    )
                }
                if (coverageKind == "EXTRA_FLOAT") {
                    FilterChip(
                        selected = isOt,
                        onClick = { isOt = !isOt },
                        label = { Text("1.5x OT", style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DatePickerPill(label = "Date", dateIso = swapDate, onDateSelected = { swapDate = it }, modifier = Modifier.weight(1.2f))
                ModernTextField(value = coworkerDraft, onValueChange = { coworkerDraft = it }, label = "Coworker / Team", modifier = Modifier.weight(1.1f))
                ModernTextField(value = hoursDraft, onValueChange = { hoursDraft = it }, label = "Hrs", modifier = Modifier.weight(0.6f))
            }

            Button(
                onClick = {
                    val cName = clinicMap[selectedClinicId]?.name ?: selectedClinicId
                    persist(
                        ShiftSwapAndFloatCoverageEngine.addSwapEntry(
                            state = swapState,
                            dateIso = swapDate,
                            clinicId = selectedClinicId,
                            clinicName = cName,
                            coworkerName = coworkerDraft,
                            coverageKind = coverageKind,
                            shiftHours = hoursDraft.toDoubleOrNull() ?: 8.0,
                            isOvertime = isOt,
                        ),
                    )
                    coworkerDraft = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Float / Shift Swap", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            swapState.swaps.forEach { entry ->
                val oneWay = clinicMap[entry.clinicId]?.oneWayMiles ?: 12.0
                val est = ShiftSwapAndFloatCoverageEngine.estimateFloatValue(entry, oneWay, hourlyRate, mileRate, deductMiles)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${entry.dateIso} · ${entry.clinicName} (${entry.coworkerName})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${entry.coverageKind} · ${entry.shiftHours}h · Value ${CommuteMath.formatUsd(est.totalGrossValueUsd)} (Reimb ${CommuteMath.formatUsd(est.mileageReimbUsd)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilterChip(
                            selected = entry.tradeSettled,
                            onClick = { persist(ShiftSwapAndFloatCoverageEngine.toggleSettled(swapState, entry.id)) },
                            label = { Text(if (entry.tradeSettled) "Settled ✓" else "Open", style = MaterialTheme.typography.labelSmall) },
                        )
                        IconButton(onClick = { persist(swapState.copy(swaps = swapState.swaps.filterNot { it.id == entry.id })) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete swap", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        } else {
            val activeClinicName = clinicMap[selectedClinicId]?.name ?: selectedClinicId
            val currentLead = swapState.contacts.firstOrNull { it.clinicId == selectedClinicId }
            if (currentLead != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$activeClinicName · ${currentLead.leadOrCoordinatorName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold)
                        Text("Station / Contact: ${currentLead.deskOrTextHint}", style = MaterialTheme.typography.labelSmall)
                        if (currentLead.floatTip.isNotBlank()) {
                            Text(currentLead.floatTip, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            ModernTextField(value = leadNameDraft, onValueChange = { leadNameDraft = it }, label = "$activeClinicName Lead MA / Coordinator Title", modifier = Modifier.fillMaxWidth())
            ModernTextField(value = leadHintDraft, onValueChange = { leadHintDraft = it }, label = "Pod / Station / Float Check-In Note", modifier = Modifier.fillMaxWidth())
            OutlinedButton(
                onClick = {
                    if (leadNameDraft.isNotBlank()) {
                        persist(
                            ShiftSwapAndFloatCoverageEngine.upsertContact(
                                swapState,
                                ClinicLeadContactEntry(
                                    clinicId = selectedClinicId,
                                    leadOrCoordinatorName = leadNameDraft.trim(),
                                    deskOrTextHint = leadHintDraft.trim().ifBlank { "Clinical Pod" },
                                ),
                            ),
                        )
                        leadNameDraft = ""
                        leadHintDraft = ""
                    }
                },
                shape = CircleShape,
            ) { Text("Save $activeClinicName Lead Note", style = MaterialTheme.typography.labelSmall) }
        }
    }
}

// ============================================================================
// 2. ZERO-PHI MOHS & SURGICAL DAY STAGE & AUTOCLAVE PAR CARD
// ============================================================================

@Composable
fun ZeroPhiMohsAndSurgicalStageCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[ZeroPhiMohsAndSurgicalStageEngine.SETTINGS_KEY]
    val surg = remember(rawJson, todayIso) { ZeroPhiMohsAndSurgicalStageEngine.parseState(rawJson, todayIso) }

    fun persist(next: com.geist.commandcenter.data.ZeroPhiSurgicalDayState) {
        viewModel.saveSetting(
            ZeroPhiMohsAndSurgicalStageEngine.SETTINGS_KEY,
            ZeroPhiMohsAndSurgicalStageEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "Zero-PHI Mohs & Surgical Tray Flow",
        subtitle = "Stage I/II+ layers, closures, excisions & live sterile instrument pack par",
        badgeText = if (surg.needsAutoclaveTurnaround) "Autoclave!" else "${surg.estimatedRemainingSterilePacks} packs left",
        initiallyExpanded = false,
    ) {
        if (surg.needsAutoclaveTurnaround) {
            Surface(shape = RoundedCornerShape(14.dp), color = Forest800) {
                Text(
                    text = "⚠️ Sterile Pack Alert: Only ${surg.estimatedRemainingSterilePacks} sterile packs left against ${surg.traysUsedCount} stages/closures — start autoclave turnaround!",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        listOf(
            Triple("stage1", "Mohs Stage I Layers", surg.stageOneLayers),
            Triple("stage2", "Mohs Stage II+ Layers", surg.stageTwoPlusLayers),
            Triple("closures", "Closures / Flaps / Grafts", surg.closuresAndRepairs),
            Triple("excisions", "Standard Surgical Excisions", surg.standardExcisions),
            Triple("dressings", "Pressure Dressings Applied", surg.pressureDressingsApplied),
            Triple("par", "Morning Sterile Packs Par", surg.sterilePacksReadyPar),
            Triple("autoclave", "Packs Autoclaved Mid-Day", surg.packsAutoclavedToday),
        ).forEach { (key, label, count) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { persist(ZeroPhiMohsAndSurgicalStageEngine.adjustCounter(surg, key, -1)) },
                        modifier = Modifier.size(30.dp),
                    ) { Icon(Icons.Default.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(16.dp)) }
                    Text("$count", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    IconButton(
                        onClick = { persist(ZeroPhiMohsAndSurgicalStageEngine.adjustCounter(surg, key, 1)) },
                        modifier = Modifier.size(30.dp),
                    ) { Icon(Icons.Default.Add, contentDescription = "Increase $label", modifier = Modifier.size(16.dp)) }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val summary = "Zero-PHI Surgical Tray Summary (${surg.dateIso}): Stage I=${surg.stageOneLayers}, Stage II+=${surg.stageTwoPlusLayers}, Closures=${surg.closuresAndRepairs}, Excisions=${surg.standardExcisions}, Dressings=${surg.pressureDressingsApplied}, Sterile Packs Left=${surg.estimatedRemainingSterilePacks}."
                    copyV60Clip(context, "Zero-PHI Surgical Flow", summary)
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy Summary", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = { persist(ZeroPhiMohsAndSurgicalStageEngine.resetForNewSurgicalDay(surg, surg.clinicId, todayIso)) },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Day", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

// ============================================================================
// 3. HAWK MOUNTAIN SCOUT RESERVATION (HMSR) SUMMER CAMP WEEK PLANNER CARD
// ============================================================================

@Composable
fun HmsrSummerCampWeekPlannerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawJson = state.settings[HmsrSummerCampWeekPlannerEngine.SETTINGS_KEY]
    val camp = remember(rawJson) { HmsrSummerCampWeekPlannerEngine.parseState(rawJson) }
    var selectedYouthId by remember { mutableStateOf("aubree") }
    val activeYouth = camp.youthSchedules.firstOrNull { it.youthId == selectedYouthId } ?: camp.youthSchedules.first()
    var editingBlocks by remember { mutableStateOf(false) }

    var b9 by remember(activeYouth) { mutableStateOf(activeYouth.block9am) }
    var b10 by remember(activeYouth) { mutableStateOf(activeYouth.block10am) }
    var b11 by remember(activeYouth) { mutableStateOf(activeYouth.block11am) }
    var b2 by remember(activeYouth) { mutableStateOf(activeYouth.block2pm) }
    var b3 by remember(activeYouth) { mutableStateOf(activeYouth.block3pm) }
    var siteDraft by remember(camp.campsiteName) { mutableStateOf(camp.campsiteName) }

    fun persist(next: com.geist.commandcenter.data.HmsrSummerCampState) {
        viewModel.saveSetting(
            HmsrSummerCampWeekPlannerEngine.SETTINGS_KEY,
            HmsrSummerCampWeekPlannerEngine.encodeState(next),
        )
    }

    val doneSet = remember(camp.campChecklistDonePipe) {
        camp.campChecklistDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    CollapsibleBentoCard(
        title = "HMSR Summer Camp Week Planner",
        subtitle = "${camp.campsiteName} · Aubree & Chase daily MB blocks, Swim Checks & Kittatinny #5 Call-Out",
        badgeText = "${doneSet.size}/${HmsrSummerCampWeekPlannerEngine.CAMP_READY_CHECKLIST.size} ready",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = camp.youthSchedules.map { it.youthId to "${it.youthName} (${it.swimClassification})" },
            selected = activeYouth.youthId,
            onSelect = { selectedYouthId = it },
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${activeYouth.youthName} · Daily HMSR Program Blocks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = { editingBlocks = !editingBlocks }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit camp blocks", modifier = Modifier.size(18.dp))
                    }
                }

                // Swim Check Level
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HmsrSummerCampWeekPlannerEngine.SWIM_LEVELS.forEach { lvl ->
                        FilterChip(
                            selected = activeYouth.swimClassification == lvl,
                            onClick = {
                                persist(
                                    camp.copy(
                                        youthSchedules = camp.youthSchedules.map {
                                            if (it.youthId == activeYouth.youthId) it.copy(swimClassification = lvl) else it
                                        },
                                    ),
                                )
                            },
                            label = { Text("Swim: $lvl", style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                if (editingBlocks) {
                    ModernTextField(value = siteDraft, onValueChange = { siteDraft = it }, label = "HMSR Campsite Name", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = b9, onValueChange = { b9 = it }, label = "9:00 AM Merit Badge Block", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = b10, onValueChange = { b10 = it }, label = "10:00 AM Merit Badge Block", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = b11, onValueChange = { b11 = it }, label = "11:00 AM Merit Badge Block", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = b2, onValueChange = { b2 = it }, label = "2:00 PM Merit Badge Block", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = b3, onValueChange = { b3 = it }, label = "3:00 PM Merit Badge Block", modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            persist(
                                camp.copy(
                                    campsiteName = siteDraft.trim().ifBlank { camp.campsiteName },
                                    youthSchedules = camp.youthSchedules.map {
                                        if (it.youthId == activeYouth.youthId) {
                                            it.copy(block9am = b9.trim(), block10am = b10.trim(), block11am = b11.trim(), block2pm = b2.trim(), block3pm = b3.trim())
                                        } else it
                                    },
                                ),
                            )
                            editingBlocks = false
                        },
                        shape = CircleShape,
                    ) { Text("Save HMSR Schedule") }
                } else {
                    listOf(
                        "9:00 AM" to activeYouth.block9am,
                        "10:00 AM" to activeYouth.block10am,
                        "11:00 AM" to activeYouth.block11am,
                        "2:00 PM" to activeYouth.block2pm,
                        "3:00 PM" to activeYouth.block3pm,
                        "4:00 PM" to activeYouth.block4pmOpen,
                    ).forEach { (slot, badgeTitle) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(slot, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Gold500)
                            Text(badgeTitle, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                HorizontalDivider()

                // Trading Post Budget
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val left = (activeYouth.tradingPostBudgetUsd - activeYouth.tradingPostSpentUsd).coerceAtLeast(0.0)
                    Text(
                        "Trading Post: ${CommuteMath.formatUsd(activeYouth.tradingPostSpentUsd)} / ${CommuteMath.formatUsd(activeYouth.tradingPostBudgetUsd)} (${CommuteMath.formatUsd(left)} left)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                persist(
                                    camp.copy(
                                        youthSchedules = camp.youthSchedules.map {
                                            if (it.youthId == activeYouth.youthId) it.copy(tradingPostSpentUsd = (it.tradingPostSpentUsd - 5.0).coerceAtLeast(0.0)) else it
                                        },
                                    ),
                                )
                            },
                            shape = CircleShape,
                        ) { Text("-$5", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = {
                                persist(
                                    camp.copy(
                                        youthSchedules = camp.youthSchedules.map {
                                            if (it.youthId == activeYouth.youthId) it.copy(tradingPostSpentUsd = it.tradingPostSpentUsd + 5.0) else it
                                        },
                                    ),
                                )
                            },
                            shape = CircleShape,
                        ) { Text("+$5", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }

        Text("HMSR Week Readiness & Kittatinny #5 Checklist", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        HmsrSummerCampWeekPlannerEngine.CAMP_READY_CHECKLIST.forEach { (cid, label) ->
            val checked = cid in doneSet
            Row(
                modifier = Modifier.fillMaxWidth().clickable { persist(HmsrSummerCampWeekPlannerEngine.toggleCampCheck(camp, cid)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = { persist(HmsrSummerCampWeekPlannerEngine.toggleCampCheck(camp, cid)) })
                Text(label, style = MaterialTheme.typography.bodySmall, textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None)
            }
        }
    }
}

// ============================================================================
// 4. 18-BADGE COUNSELOR GRAB-AND-GO TEACHING TOTE & DEMO KIT CARD
// ============================================================================

@Composable
fun BadgeCounselorGrabAndGoKitCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawJson = state.settings[BadgeCounselorGrabAndGoKitEngine.SETTINGS_KEY]
    val toteMap = remember(rawJson) { BadgeCounselorGrabAndGoKitEngine.parseAll(rawJson) }
    var selectedBadgeId by remember { mutableStateOf("first-aid") }
    val activeBadgeName = state.meritBadges.firstOrNull { it.id == selectedBadgeId }?.name ?: selectedBadgeId
    val profile = remember(toteMap, selectedBadgeId) {
        BadgeCounselorGrabAndGoKitEngine.forBadge(toteMap, selectedBadgeId)
    }
    var newGearDraft by remember { mutableStateOf("") }

    fun persist(updated: com.geist.commandcenter.data.BadgeCounselorToteProfile) {
        val next = toteMap.toMutableMap().apply { put(updated.badgeId, updated) }
        viewModel.saveSetting(
            BadgeCounselorGrabAndGoKitEngine.SETTINGS_KEY,
            BadgeCounselorGrabAndGoKitEngine.encodeAll(next),
        )
    }

    CollapsibleBentoCard(
        title = "18-Badge Grab-and-Go Demo Tote",
        subtitle = "$activeBadgeName · Pack teaching props, workbooks & Blue Cards for Mon / Tue / Sat sessions",
        badgeText = "${profile.packedItems.size}/${profile.gearItems.size} packed",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.meritBadges.forEach { b ->
                FilterChip(
                    selected = selectedBadgeId == b.id,
                    onClick = { selectedBadgeId = b.id },
                    label = { Text(b.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        profile.gearItems.forEach { item ->
            val packed = item in profile.packedItems
            Row(
                modifier = Modifier.fillMaxWidth().clickable { persist(BadgeCounselorGrabAndGoKitEngine.togglePackedItem(profile, item)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = packed, onCheckedChange = { persist(BadgeCounselorGrabAndGoKitEngine.togglePackedItem(profile, item)) })
                Text(item, style = MaterialTheme.typography.bodySmall, textDecoration = if (packed) TextDecoration.LineThrough else TextDecoration.None)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { persist(profile.copy(packedItems = profile.gearItems)) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Pack All ✓", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = { persist(profile.copy(packedItems = emptyList())) },
                shape = CircleShape,
            ) { Text("Unpack / Reset", style = MaterialTheme.typography.labelSmall) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newGearDraft, onValueChange = { newGearDraft = it }, label = "Add Custom Prop to $activeBadgeName Tote", modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = {
                    val clean = newGearDraft.trim()
                    if (clean.isNotBlank()) {
                        persist(profile.copy(gearItems = profile.gearItems + clean, packedItems = profile.packedItems + clean))
                        newGearDraft = ""
                    }
                },
                shape = CircleShape,
            ) { Text("Add") }
        }
    }
}

// ============================================================================
// 5. WINTER WEATHER & PENNDOT CORRIDOR ADVISORY + LEAVE-BY / BEDTIME BUFFER
// ============================================================================

@Composable
fun WinterCorridorAdvisoryAndBufferCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val tomorrowIso = remember { LocalDate.now().plusDays(1).toString() }
    val rawJson = state.settings[WinterCorridorAdvisoryAndBufferEngine.SETTINGS_KEY]
    val winter = remember(rawJson) { WinterCorridorAdvisoryAndBufferEngine.parseState(rawJson) }

    val bedPrefs = remember(state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY], todayIso) {
        NextDayOfficeBedtimePlannerEngine.parsePrefs(state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY], todayIso)
    }

    val targetShift = remember(state.shifts, tomorrowIso, todayIso) {
        state.shifts.firstOrNull { it.dateIso == tomorrowIso }
            ?: state.shifts.firstOrNull { it.dateIso == todayIso }
    }
    var selectedClinicId by remember(targetShift?.clinicId) { mutableStateOf(targetShift?.clinicId ?: "lancaster") }
    val clinic = state.clinics.firstOrNull { it.id == selectedClinicId }
    val adjusted = remember(winter, clinic, targetShift, bedPrefs) {
        WinterCorridorAdvisoryAndBufferEngine.computeAdjustedCommute(
            state = winter,
            shiftStart24 = targetShift?.startTime ?: "08:00",
            baseDriveMinutes = clinic?.estDriveMinutes ?: 30,
            arrivalBufferMinutes = targetShift?.bufferMinutes ?: 15,
            morningPrepMinutes = bedPrefs.morningPrepMinutes,
            targetSleepHours = bedPrefs.targetSleepHours,
        )
    }

    fun persist(next: com.geist.commandcenter.data.WinterCorridorState) {
        viewModel.saveSetting(
            WinterCorridorAdvisoryAndBufferEngine.SETTINGS_KEY,
            WinterCorridorAdvisoryAndBufferEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "Winter Weather & PennDOT Corridor Buffer",
        subtitle = "${clinic?.name ?: selectedClinicId} (${winter.activeCorridor}) · Safe Leave ${adjusted.safeLeaveBy12h} · Bed ${adjusted.safeBedtime12h}",
        badgeText = if (adjusted.addedWeatherMinutes > 0) "+${adjusted.addedWeatherMinutes}m buffer" else "Clear",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WinterCorridorAdvisoryAndBufferEngine.CONDITIONS.forEach { (code, lbl) ->
                FilterChip(
                    selected = winter.conditionCode == code,
                    onClick = { persist(winter.copy(conditionCode = code)) },
                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WinterCorridorAdvisoryAndBufferEngine.CORRIDORS.forEach { corr ->
                FilterChip(
                    selected = winter.activeCorridor == corr,
                    onClick = { persist(winter.copy(activeCorridor = corr)) },
                    label = { Text(corr, style = MaterialTheme.typography.labelSmall) },
                )
            }
            FilterChip(
                selected = winter.deIceKiaMinutes > 0,
                onClick = { persist(winter.copy(deIceKiaMinutes = if (winter.deIceKiaMinutes > 0) 0 else 10)) },
                label = { Text("🧊 +10m Kia De-Ice", style = MaterialTheme.typography.labelSmall) },
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val coreIds = listOf("exeter", "wyomissing", "pottstown", "kutztown", "macungie", "lancaster", "lewisburg", "hanover")
            val clinicMap = state.clinics.associateBy { it.id }
            (coreIds.mapNotNull { clinicMap[it] } + state.clinics.filter { it.id !in coreIds }.sortedBy { it.name }).forEach { c ->
                FilterChip(
                    selected = selectedClinicId == c.id,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Surface(shape = RoundedCornerShape(16.dp), color = Forest800) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${adjusted.conditionLabel.uppercase(Locale.US)} · ${clinic?.name ?: selectedClinicId} (${adjusted.totalSafeDriveMinutes}m safe drive)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Leave 19508 by ${adjusted.safeLeaveBy12h} · Wake ${adjusted.safeWake12h} · Bed ${adjusted.safeBedtime12h}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Base drive ${adjusted.baseDriveMinutes}m + Weather/De-Ice buffer +${adjusted.addedWeatherMinutes}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }

        OutlinedButton(
            onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.511pa.com/")))
                }
            },
            shape = CircleShape,
        ) {
            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Open 511PA Live PennDOT Corridor Conditions", style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ============================================================================
// 6. AUBREE MARCHING BAND HUB & FAMILY SIZES / GIFT VAULT CARD
// ============================================================================

@Composable
fun MarchingBandAndFamilySizeVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultTab: String = "band",
) {
    val rawJson = state.settings[MarchingBandAndFamilySizeVaultEngine.SETTINGS_KEY]
    val vault = remember(rawJson) { MarchingBandAndFamilySizeVaultEngine.parseState(rawJson) }
    var activeTab by remember(defaultTab) { mutableStateOf(defaultTab) } // band | sizes
    var selectedPersonId by remember { mutableStateOf("aubree") }
    val activePerson = vault.familySizes.firstOrNull { it.personId == selectedPersonId } ?: vault.familySizes.first()

    var editingBand by remember { mutableStateOf(false) }
    var venueDraft by remember(vault.nextEventVenue) { mutableStateOf(vault.nextEventVenue) }
    var callDraft by remember(vault.callTime12h) { mutableStateOf(vault.callTime12h) }
    var scoreDraft by remember(vault.latestScoreOrPlacement) { mutableStateOf(vault.latestScoreOrPlacement) }

    var editingPerson by remember { mutableStateOf(false) }
    var shirtDraft by remember(activePerson) { mutableStateOf(activePerson.shirtSize) }
    var pantsDraft by remember(activePerson) { mutableStateOf(activePerson.pantsOrShortsSize) }
    var shoeDraft by remember(activePerson) { mutableStateOf(activePerson.shoeOrCleatSize) }
    var giftDraft by remember(activePerson) { mutableStateOf(activePerson.giftIdeasNote) }

    fun persist(next: com.geist.commandcenter.data.MarchingBandAndSizesState) {
        viewModel.saveSetting(
            MarchingBandAndFamilySizeVaultEngine.SETTINGS_KEY,
            MarchingBandAndFamilySizeVaultEngine.encodeState(next),
        )
    }

    val checkedUniform = remember(vault.uniformCheckedPipe) {
        vault.uniformCheckedPipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    CollapsibleBentoCard(
        title = if (defaultTab == "sizes") "Family Sizes, Cleat Specs & Gift Vault" else "Aubree Marching Band & Family Sizes Hub",
        subtitle = "Halftime/competition uniform inspection (${checkedUniform.size}/${MarchingBandAndFamilySizeVaultEngine.BAND_UNIFORM_ITEMS.size}) + Family clothing/cleat & gift vault",
        badgeText = if (activeTab == "band") "Call ${vault.callTime12h}" else "5 profiles",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf("band" to "Aubree Marching Band", "sizes" to "Sizes & Gift Vault"),
            selected = activeTab,
            onSelect = { activeTab = it },
        )

        if (activeTab == "band") {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vault.nextEventVenue, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                            Text("Call Time: ${vault.callTime12h}" + if (vault.latestScoreOrPlacement.isNotBlank()) " · ${vault.latestScoreOrPlacement}" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { editingBand = !editingBand }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit band event", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (editingBand) {
                        ModernTextField(value = venueDraft, onValueChange = { venueDraft = it }, label = "Stadium / Competition Venue", modifier = Modifier.fillMaxWidth())
                        ModernTextField(value = callDraft, onValueChange = { callDraft = it }, label = "Call Time (e.g. 5:15 PM)", modifier = Modifier.fillMaxWidth())
                        ModernTextField(value = scoreDraft, onValueChange = { scoreDraft = it }, label = "Latest Score / Placement Note", modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                persist(vault.copy(nextEventVenue = venueDraft.trim(), callTime12h = callDraft.trim(), latestScoreOrPlacement = scoreDraft.trim()))
                                editingBand = false
                            },
                            shape = CircleShape,
                        ) { Text("Save Band Info") }
                    }
                }
            }

            MarchingBandAndFamilySizeVaultEngine.BAND_UNIFORM_ITEMS.forEach { (id, label) ->
                val checked = id in checkedUniform
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { persist(MarchingBandAndFamilySizeVaultEngine.toggleBandUniformItem(vault, id)) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = { persist(MarchingBandAndFamilySizeVaultEngine.toggleBandUniformItem(vault, id)) })
                    Text(label, style = MaterialTheme.typography.bodySmall, textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None)
                }
            }
        } else {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                vault.familySizes.forEach { p ->
                    FilterChip(
                        selected = activePerson.personId == p.personId,
                        onClick = { selectedPersonId = p.personId; editingPerson = false },
                        label = { Text(p.personName, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${activePerson.personName} · Sizes & Gift Ideas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        IconButton(onClick = { editingPerson = !editingPerson }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit sizes", modifier = Modifier.size(18.dp))
                        }
                    }
                    Text("Shirt / Top: ${activePerson.shirtSize} · Pants/Shorts: ${activePerson.pantsOrShortsSize}", style = MaterialTheme.typography.bodySmall)
                    Text("Shoes / Cleats: ${activePerson.shoeOrCleatSize}", style = MaterialTheme.typography.bodySmall)
                    if (activePerson.gloveOrHatSpec.isNotBlank()) {
                        Text("Glove / Hat: ${activePerson.gloveOrHatSpec}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (activePerson.giftIdeasNote.isNotBlank()) {
                        Text("Gift Ideas: ${activePerson.giftIdeasNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (editingPerson) {
                        ModernTextField(value = shirtDraft, onValueChange = { shirtDraft = it }, label = "Shirt / Top Size", modifier = Modifier.fillMaxWidth())
                        ModernTextField(value = pantsDraft, onValueChange = { pantsDraft = it }, label = "Pants / Shorts Size", modifier = Modifier.fillMaxWidth())
                        ModernTextField(value = shoeDraft, onValueChange = { shoeDraft = it }, label = "Shoe / Cleat Size", modifier = Modifier.fillMaxWidth())
                        ModernTextField(value = giftDraft, onValueChange = { giftDraft = it }, label = "Gift Ideas & Notes", modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                persist(
                                    MarchingBandAndFamilySizeVaultEngine.updatePersonSizes(
                                        vault,
                                        activePerson.copy(
                                            shirtSize = shirtDraft.trim(),
                                            pantsOrShortsSize = pantsDraft.trim(),
                                            shoeOrCleatSize = shoeDraft.trim(),
                                            giftIdeasNote = giftDraft.trim(),
                                        ),
                                    ),
                                )
                                editingPerson = false
                            },
                            shape = CircleShape,
                        ) { Text("Save ${activePerson.personName}") }
                    }
                }
            }
        }
    }
}
