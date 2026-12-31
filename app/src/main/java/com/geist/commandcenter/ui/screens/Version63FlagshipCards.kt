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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.AndroidAutoHeadUnitMirrorEngine
import com.geist.commandcenter.data.BatchBlueCardScoutRow
import com.geist.commandcenter.data.BlueCardBatchSignOffAndYptDraftEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.FamilyFridgeCoCaptainPinboardEngine
import com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine
import com.geist.commandcenter.data.ProviderFloatPreferenceMatrixEngine
import com.geist.commandcenter.data.ProviderFloatProfile
import com.geist.commandcenter.data.WeekdayBufferProfile
import com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.UUID

private fun copyV63Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. MISSED-PUNCH & SPLIT-SHIFT INTER-OFFICE TRANSFER CARD
// ============================================================================

@Composable
fun MissedPunchAndSplitShiftFixerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val alerts = remember(state.timeEntries, todayIso) {
        MissedPunchAndSplitShiftFixerEngine.detectStaleOrMissedPunches(state.timeEntries, todayIso)
    }
    val transfers = remember(state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]) {
        MissedPunchAndSplitShiftFixerEngine.parseTransfers(
            state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]
        )
    }
    val rate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    var hopDate by remember { mutableStateOf(todayIso) }
    var fromId by remember { mutableStateOf("exeter") }
    var toId by remember { mutableStateOf("wyomissing") }
    val estMi = remember(fromId, toId, clinicMap) {
        MissedPunchAndSplitShiftFixerEngine.estimateInterOfficeMiles(clinicMap[fromId], clinicMap[toId])
    }
    var milesDraft by remember(fromId, toId) { mutableStateOf(estMi.toString()) }

    val totalTransferUsd = remember(transfers, rate) {
        transfers.sumOf { MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(it.transferMiles, rate) }
    }

    CollapsibleBentoCard(
        title = "Missed-Punch & Split-Shift Transfer Fixer",
        subtitle = "Stale punch guard + 100% reimbursable $0.76/mi clinic-to-clinic hops (no -6.9 mi deduct)",
        badgeText = if (alerts.isNotEmpty()) "${alerts.size} Open Punch" else CommuteMath.formatUsd(totalTransferUsd),
        badgeContainerColor = if (alerts.isNotEmpty()) Color(0xFFB45309) else Gold500,
        badgeContentColor = if (alerts.isNotEmpty()) Color.White else Color(0xFF14221B),
        initiallyExpanded = alerts.isNotEmpty(),
    ) {
        if (alerts.isEmpty()) {
            Text(
                "✓ No stale or unclosed timecard punches detected.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        } else {
            alerts.forEach { a ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(a.reason, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFF78350F))
                        Text("Open Time Clock history above to edit or close out @ 16:30.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF92400E))
                    }
                }
            }
        }

        HorizontalDivider()
        Text("Log Split-Shift Clinic-to-Clinic Hop (100% @ $0.76/mi)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.clinics.take(8).forEach { c ->
                FilterChip(
                    selected = fromId == c.id,
                    onClick = { fromId = c.id },
                    label = { Text("AM: ${c.name.substringBefore(" (")}") },
                )
            }
        }
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.clinics.take(8).forEach { c ->
                FilterChip(
                    selected = toId == c.id,
                    onClick = { toId = c.id },
                    label = { Text("PM: ${c.name.substringBefore(" (")}") },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DatePickerPill(label = "Hop Date", dateIso = hopDate, onDateSelected = { hopDate = it }, modifier = Modifier.weight(1.1f))
            ModernTextField(value = milesDraft, onValueChange = { milesDraft = it }, label = "Hop Miles", modifier = Modifier.weight(0.9f))
        }

        Button(
            onClick = {
                val mi = milesDraft.toDoubleOrNull() ?: estMi
                val next = MissedPunchAndSplitShiftFixerEngine.addTransfer(
                    existing = transfers,
                    dateIso = hopDate,
                    fromClinicId = fromId,
                    toClinicId = toId,
                    transferMiles = mi,
                )
                viewModel.saveSetting(
                    MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY,
                    MissedPunchAndSplitShiftFixerEngine.encodeTransfers(next),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Save Clinic-to-Clinic Transfer", modifier = Modifier.padding(start = 6.dp))
        }

        transfers.take(4).forEach { t ->
            val fName = clinicMap[t.fromClinicId]?.name?.substringBefore(" (") ?: t.fromClinicId
            val tName = clinicMap[t.toClinicId]?.name?.substringBefore(" (") ?: t.toClinicId
            val usd = MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(t.transferMiles, rate)
            Text(
                "• ${t.dateIso}: $fName → $tName (${t.transferMiles} mi = ${CommuteMath.formatUsd(usd)})",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

// ============================================================================
// 2. LIVE LEAVE-BY BUFFER TUNER BY DAY-OF-WEEK CARD
// ============================================================================

@Composable
fun WeekdayCorridorBufferTunerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val profile = remember(state.settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]) {
        WeekdayCorridorBufferTunerEngine.parseProfile(
            state.settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]
        )
    }
    val todayIso = remember { LocalDate.now().toString() }
    val sampleClinic = state.clinics.firstOrNull { it.id == "king-of-prussia" } ?: state.clinics.firstOrNull()
    val preview = remember(profile, sampleClinic, todayIso) {
        WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
            dateIso = todayIso,
            startTime24 = "08:00",
            estDriveMinutes = sampleClinic?.estDriveMinutes ?: 36,
            baseBufferMinutes = 15,
            profile = profile,
        )
    }

    fun saveP(next: WeekdayBufferProfile) {
        viewModel.saveSetting(
            WeekdayCorridorBufferTunerEngine.SETTINGS_KEY,
            WeekdayCorridorBufferTunerEngine.encodeProfile(next),
        )
    }

    CollapsibleBentoCard(
        title = "Weekday Leave-By Corridor Buffer Tuner",
        subtitle = "Auto-adjusts 19508 departure buffers by day of week (synced to Android Auto)",
        badgeText = "${preview.dayOfWeekLabel} +${preview.weekdayExtraMinutes}m",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Text(
            "Today (${preview.dayOfWeekLabel}) 8:00 AM KoP Preview: Leave 19508 by ${CommuteMath.formatTime12h(preview.tunedLeaveBy24)} (vs ${CommuteMath.formatTime12h(preview.standardLeaveBy24)} base)",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
        )

        listOf(
            Triple("Mon (US-422 E Rush)", profile.monExtraMin) { v: Int -> saveP(profile.copy(monExtraMin = v)) },
            Triple("Tue", profile.tueExtraMin) { v: Int -> saveP(profile.copy(tueExtraMin = v)) },
            Triple("Wed", profile.wedExtraMin) { v: Int -> saveP(profile.copy(wedExtraMin = v)) },
            Triple("Thu", profile.thuExtraMin) { v: Int -> saveP(profile.copy(thuExtraMin = v)) },
            Triple("Fri (US-222 S / Tpk)", profile.friExtraMin) { v: Int -> saveP(profile.copy(friExtraMin = v)) },
        ).forEach { (label, mins, onUpdate) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onUpdate((mins - 2).coerceAtLeast(0)) }) {
                        Icon(Icons.Default.Remove, contentDescription = "Less buffer")
                    }
                    Text("+${mins}m", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = { onUpdate((mins + 2).coerceAtMost(45)) }) {
                        Icon(Icons.Default.Add, contentDescription = "More buffer")
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. PROVIDER SCHEDULE & FLOAT PREFERENCE MATRIX CARD (ZERO PHI)
// ============================================================================

@Composable
fun ProviderFloatPreferenceMatrixCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val profiles = remember(state.settings[ProviderFloatPreferenceMatrixEngine.SETTINGS_KEY]) {
        ProviderFloatPreferenceMatrixEngine.parseProfiles(
            state.settings[ProviderFloatPreferenceMatrixEngine.SETTINGS_KEY]
        )
    }
    var provTitle by remember { mutableStateOf("") }
    var clinicId by remember { mutableStateOf("exeter") }
    var trayNote by remember { mutableStateOf("") }
    var lidoNote by remember { mutableStateOf("") }

    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    CollapsibleBentoCard(
        title = "Provider Float & Rooming Preference Matrix",
        subtitle = "100% Zero-PHI provider biopsy/cryo pacing & tray setups across offices",
        badgeText = "${profiles.size} Profiles",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        profiles.forEach { p ->
            val cName = clinicMap[p.primaryClinicId]?.name ?: p.primaryClinicId
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusCapsule(text = cName.substringBefore(" ("), containerColor = Forest800, contentColor = Color.White)
                        Text(p.providerTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    if (p.biopsyAndTrayPace.isNotBlank()) Text("Trays: ${p.biopsyAndTrayPace}", style = MaterialTheme.typography.bodySmall)
                    if (p.cryoAndLidoPref.isNotBlank()) Text("Lido/Cryo: ${p.cryoAndLidoPref}", style = MaterialTheme.typography.bodySmall)
                    if (p.emaFlowNote.isNotBlank()) Text("Flow: ${p.emaFlowNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        HorizontalDivider()
        ModernTextField(value = provTitle, onValueChange = { provTitle = it }, label = "Provider / Float Role (Zero PHI)", modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.clinics.take(8).forEach { c ->
                FilterChip(
                    selected = clinicId == c.id,
                    onClick = { clinicId = c.id },
                    label = { Text(c.name.substringBefore(" (")) },
                )
            }
        }
        ModernTextField(value = trayNote, onValueChange = { trayNote = it }, label = "Biopsy / Suture / Tray Pacing", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = lidoNote, onValueChange = { lidoNote = it }, label = "Lido / Epi & Cryo Preference", modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                if (provTitle.isNotBlank()) {
                    val created = ProviderFloatProfile(
                        id = "prov-${UUID.randomUUID()}",
                        providerTitle = provTitle.trim(),
                        primaryClinicId = clinicId,
                        biopsyAndTrayPace = trayNote.trim(),
                        cryoAndLidoPref = lidoNote.trim(),
                        emaFlowNote = "",
                    )
                    val next = ProviderFloatPreferenceMatrixEngine.upsertProfile(profiles, created)
                    viewModel.saveSetting(
                        ProviderFloatPreferenceMatrixEngine.SETTINGS_KEY,
                        ProviderFloatPreferenceMatrixEngine.encodeProfiles(next),
                    )
                    provTitle = ""
                    trayNote = ""
                    lidoNote = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Add Zero-PHI Provider Preference")
        }
    }
}

// ============================================================================
// 4. BLUE CARD BATCH SIGN-OFF & YPT TROOP LEADER DRAFT CARD
// ============================================================================

@Composable
fun BlueCardBatchSignOffAndYptDraftCard(
    state: GeistUiState,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    var selectedBadgeId by remember { mutableStateOf(state.meritBadges.firstOrNull()?.id ?: "first-aid") }
    var troopDraft by remember { mutableStateOf("Troop 595") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    val badge = state.meritBadges.firstOrNull { it.id == selectedBadgeId }
    val matchingScouts = state.scoutProgress.filter { it.badgeId == selectedBadgeId }

    val rows = remember(matchingScouts, selectedIds, troopDraft) {
        val chosen = if (selectedIds.isEmpty()) matchingScouts else matchingScouts.filter { it.id in selectedIds }
        chosen.map {
            BatchBlueCardScoutRow(
                scoutName = it.scoutName,
                troop = it.troop.ifBlank { troopDraft },
                status = it.status,
                completedReqsSummary = "${it.doneList().size} req(s) logged",
            )
        }
    }

    val draft = remember(badge, todayIso, troopDraft, rows) {
        BlueCardBatchSignOffAndYptDraftEngine.buildYptSafeTroopLeaderDraft(
            badgeName = badge?.name ?: "First Aid",
            sessionDateIso = todayIso,
            troopLabel = troopDraft,
            rows = rows,
        )
    }

    CollapsibleBentoCard(
        title = "Blue Card Batch Sign-Off & YPT Troop Draft",
        subtitle = "1-tap Two-Deep YPT advancement email/text for Scoutmasters",
        badgeText = "${rows.size} Scout(s)",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.meritBadges.forEach { b ->
                FilterChip(
                    selected = selectedBadgeId == b.id,
                    onClick = {
                        selectedBadgeId = b.id
                        selectedIds = emptySet()
                    },
                    label = { Text(b.name) },
                )
            }
        }

        ModernTextField(value = troopDraft, onValueChange = { troopDraft = it }, label = "Target Troop (e.g. Troop 595)", modifier = Modifier.fillMaxWidth())

        matchingScouts.forEach { sp ->
            val checked = selectedIds.isEmpty() || sp.id in selectedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selectedIds = if (sp.id in selectedIds) selectedIds - sp.id else selectedIds + sp.id
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        selectedIds = if (sp.id in selectedIds) selectedIds - sp.id else selectedIds + sp.id
                    },
                )
                Text("${sp.scoutName} (${sp.troop}) · ${sp.status}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(draft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
        }

        Button(
            onClick = { copyV63Clip(context, "YPT Batch Blue Card Draft", draft) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Copy YPT-Safe Troop Leader Summary", modifier = Modifier.padding(start = 6.dp))
        }
    }
}

// ============================================================================
// 5. WEEKLY FAMILY FRIDGE & CO-CAPTAIN PINBOARD CARD (SYNCED WITH ALYSSA)
// ============================================================================

@Composable
fun FamilyFridgeCoCaptainPinboardCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val pinState = remember(state.settings[FamilyFridgeCoCaptainPinboardEngine.SETTINGS_KEY]) {
        FamilyFridgeCoCaptainPinboardEngine.parseState(
            state.settings[FamilyFridgeCoCaptainPinboardEngine.SETTINGS_KEY]
        )
    }
    var kia23 by remember(pinState.kia2023Driver) { mutableStateOf(pinState.kia2023Driver) }
    var kia16 by remember(pinState.kia2016Driver) { mutableStateOf(pinState.kia2016Driver) }
    var dinner by remember(pinState.dinnerPlanNote) { mutableStateOf(pinState.dinnerPlanNote) }
    var pickup by remember(pinState.kidsPickupOwner) { mutableStateOf(pinState.kidsPickupOwner) }
    var p1 by remember(pinState.pin1) { mutableStateOf(pinState.pin1) }
    var p2 by remember(pinState.pin2) { mutableStateOf(pinState.pin2) }
    var p3 by remember(pinState.pin3) { mutableStateOf(pinState.pin3) }

    CollapsibleBentoCard(
        title = "Weekly Family Fridge & Co-Captain Pinboard",
        subtitle = "Top-3 pinned priorities, Kia swap & dinner/pickup owner (synced with Alyssa)",
        badgeText = "Co-Captain Live",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(value = kia23, onValueChange = { kia23 = it }, label = "2023 Kia Soul", modifier = Modifier.weight(1f))
            ModernTextField(value = kia16, onValueChange = { kia16 = it }, label = "2016 Kia Soul", modifier = Modifier.weight(1f))
        }
        ModernTextField(value = dinner, onValueChange = { dinner = it }, label = "Tonight's Dinner @ 19508", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = pickup, onValueChange = { pickup = it }, label = "Kids / Sports Pickup Handoff", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = p1, onValueChange = { p1 = it }, label = "Fridge Pin #1", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = p2, onValueChange = { p2 = it }, label = "Fridge Pin #2", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = p3, onValueChange = { p3 = it }, label = "Fridge Pin #3", modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                val next = pinState.copy(
                    kia2023Driver = kia23,
                    kia2016Driver = kia16,
                    dinnerPlanNote = dinner,
                    kidsPickupOwner = pickup,
                    pin1 = p1,
                    pin2 = p2,
                    pin3 = p3,
                    updatedDateIso = LocalDate.now().toString(),
                )
                viewModel.saveSetting(
                    FamilyFridgeCoCaptainPinboardEngine.SETTINGS_KEY,
                    FamilyFridgeCoCaptainPinboardEngine.encodeState(next),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Pin to Family Fridge & Alyssa Co-Captain", modifier = Modifier.padding(start = 6.dp))
        }
    }
}

// ============================================================================
// 7. ANDROID AUTO MIRROR (PHASE 1) — 2023 KIA SOUL HEAD-UNIT MIRROR CARD
// ============================================================================

@Composable
fun AndroidAutoHeadUnitMirrorCard(
    state: GeistUiState,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val snap = remember(
        todayIso,
        state.clinics,
        state.shifts,
        state.timeEntries,
        state.vehicles,
        state.councilEvents,
        state.settings,
    ) {
        AndroidAutoHeadUnitMirrorEngine.buildHeadUnitSnapshot(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            vehicles = state.vehicles,
            councilEvents = state.councilEvents,
            settings = state.settings,
        )
    }

    CollapsibleBentoCard(
        title = "Android Auto Mirror · 2023 Kia Soul Screen",
        subtitle = "Live CarAppService head-unit mirror with weekday Leave-By buffer & 1-tap routing",
        badgeText = "CarAppService Ready",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = true,
    ) {
        // Authentic 2023 Kia Soul 10.25" Widescreen Infotainment Dark Bezel Preview
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF0A1612),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold500, modifier = Modifier.size(18.dp))
                        Text(
                            snap.headUnitTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = Gold500,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    StatusCapsule(
                        text = "Leave ${snap.tunedLeaveBy12h}",
                        containerColor = Color(0xFF183829),
                        contentColor = Color(0xFFF3CE7A),
                    )
                }

                Text(
                    snap.primaryDestinationTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    snap.primarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD5E6DC),
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                Text(snap.clockStatusLine, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6EE7B7), fontWeight = FontWeight.Bold)
                Text(snap.kiaStatusLine, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5E6DC))
                Text("Purview: ${snap.purviewNextLine}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFDE68A))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val navIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("google.navigation:q=${Uri.encode(snap.navigationQuery)}")
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(navIntent) }.onFailure {
                                val fallback = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(snap.navigationQuery)}")
                                )
                                context.startActivity(fallback)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Route Now", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            val script = "${snap.primaryDestinationTitle}. ${snap.primarySubtitle}. ${snap.purviewNextLine}."
                            HopInCommuteManager.speakBriefing(context, script)
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = Gold500, modifier = Modifier.size(16.dp))
                        Text("Speak", color = Gold500, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }

        // 1-Time Pixel -> 2023 Kia Soul Android Auto Launcher Unlock Guide + Direct Settings & Rescan Shortcuts
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "2023 Kia Soul 4-Tab Car Deck (v6.3.2 MediaBrowserServiceCompat)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "v6.3.2 switches to Android Auto's official MediaBrowserServiceCompat engine (Today & Clock · 7-Day & Clinics · Scouting #528 · Kia & Family), which Google Play Services allows for GitHub APKs when 'Unknown sources' is checked:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("1. Tap 'Open Android Auto Settings' → scroll to bottom → tap 'Version' 10× → ⋮ menu → Developer settings → check 'Unknown sources'.", style = MaterialTheme.typography.bodySmall)
                Text("2. Tap 'Force-Rescan Android Auto' below → tap 'Force stop' once so Android Auto rescans v6.3.2 immediately.", style = MaterialTheme.typography.bodySmall)
                Text("3. Reopen Android Auto Settings → 'Customize launcher' → confirm 'Geist Command Center' is checked, then connect to your 2023 Kia Soul!", style = MaterialTheme.typography.bodySmall)

                OutlinedButton(
                    onClick = {
                        val aaIntent = Intent().apply {
                            setClassName(
                                "com.google.android.projection.gearhead",
                                "com.google.android.projection.gearhead.companion.settings.DefaultSettingsActivity",
                            )
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(aaIntent) }.onFailure {
                            val fallback = Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(fallback) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("1. Open Pixel Android Auto Settings", modifier = Modifier.padding(start = 6.dp))
                }

                OutlinedButton(
                    onClick = {
                        val infoIntent = Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:com.google.android.projection.gearhead"),
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(infoIntent) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("2. Force-Rescan Android Auto (Tap 'Force Stop' Once)")
                }
            }
        }
    }
}
