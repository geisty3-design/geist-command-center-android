package com.geist.commandcenter.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.AndroidAutoMirrorV1Engine
import com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine
import com.geist.commandcenter.data.CoCaptainLiveArrivalState
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine
import com.geist.commandcenter.data.HomeScreenWidgetV70BriefEngine
import com.geist.commandcenter.data.PlayStationCareerSlot
import com.geist.commandcenter.data.PlayStationCareerStudioEngine
import com.geist.commandcenter.data.SavedCheckpointMeta
import com.geist.commandcenter.data.SharedWeekendGameplanSlot
import com.geist.commandcenter.data.SundayOneSwitchWeekAutoArmEngine
import com.geist.commandcenter.data.VersionedBackupDiffRestoreEngine
import com.geist.commandcenter.network.GoogleDeviceBridge
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import com.geist.commandcenter.widget.GeistQuickStrip4x1WidgetProvider
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 WAVE 5 (v7.0.0 · MAJOR UPGRADE #1) UI CARDS
// ============================================================================

@Composable
fun HomeScreenWidgetsV70StudioCard(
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
        state.familyItems,
        state.settings,
    ) {
        HomeScreenWidgetV70BriefEngine.buildSnapshot(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            vehicles = state.vehicles,
            familyItems = state.familyItems,
            settings = state.settings,
        )
    }
    var banner by remember { mutableStateOf("") }

    CollapsibleBentoCard(
        title = "Pixel Home-Screen Widgets 2.0 (4×2 Brief + 4×1 Strip)",
        subtitle = "Live Morning Shift / Tonight's Office Bedtime / Family 4×2 widget + new 4×1 1-Tap Clock & Kia Odometer strip",
        badgeText = "v7.0 Widgets",
        icon = Icons.Default.Widgets,
    ) {
        // 4x2 Live Preview
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0F241A),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "4×2 BRIEFING WIDGET · ${snap.fourByTwoEyebrow}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold500,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = snap.fourByTwoHeadline,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = snap.fourByTwoSubline,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD7EADF),
                )
            }
        }

        // 4x1 Live Preview
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF142E21),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "4×1 STRIP · ${snap.fourByOneStatusTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "${snap.fourByOneKiaOdoLine} · ${snap.fourByTwoBedtimeBadge}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Gold500,
                    )
                }
                Surface(shape = CircleShape, color = Gold500) {
                    Text(
                        text = snap.fourByOneButtonLabel,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF0F241A),
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val mgr = AppWidgetManager.getInstance(context)
                    val provider = ComponentName(context, GeistQuickStrip4x1WidgetProvider::class.java)
                    if (mgr.isRequestPinAppWidgetSupported) {
                        mgr.requestPinAppWidget(provider, null, null)
                        banner = "Sent 4×1 Clock & Kia Odometer Strip to Pixel Launcher!"
                    } else {
                        banner = "Long-press Pixel Home Screen → Widgets → Geist Command."
                    }
                },
                shape = CircleShape,
            ) {
                Text("Pin 4×1 Strip")
            }
            OutlinedButton(
                onClick = {
                    val mgr = AppWidgetManager.getInstance(context)
                    val provider = ComponentName(context, GeistCommandWidgetProvider::class.java)
                    if (mgr.isRequestPinAppWidgetSupported) {
                        mgr.requestPinAppWidget(provider, null, null)
                        banner = "Sent 4×2 Morning Brief & Bedtime Widget to Pixel Launcher!"
                    }
                },
                shape = CircleShape,
            ) {
                Text("Pin 4×2 Brief")
            }
            OutlinedButton(
                onClick = {
                    GeistCommandWidgetProvider.refreshAllWidgets(context)
                    banner = "Refreshed all 4 Pixel Home-Screen Widgets!"
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Text(" Sync Now", fontWeight = FontWeight.Bold)
            }
        }

        if (banner.isNotBlank()) {
            Text(
                text = banner,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// ============================================================================
// 2. CO-CAPTAIN LIVE ARRIVAL BAR & SHARED WEEKEND GAMEPLAN CARD (FAMILY HUB)
// ============================================================================

@Composable
fun CoCaptainLiveArrivalAndWeekendCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    isVaultOwner: Boolean = true,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawArrival = state.settings[CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY]
    val arrival = remember(rawArrival) { CoCaptainLiveArrivalAndWeekendEngine.parseArrival(rawArrival) }

    val rawWeekend = state.settings[CoCaptainLiveArrivalAndWeekendEngine.WEEKEND_SETTINGS_KEY]
    val slots = remember(rawWeekend) { CoCaptainLiveArrivalAndWeekendEngine.parseWeekendSlots(rawWeekend) }

    val activeOrTodayClinicId = remember(state.timeEntries, state.shifts, todayIso) {
        state.timeEntries.firstOrNull { it.isActive }?.clinicId
            ?: state.shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
            ?: "exeter"
    }
    var selectedClinicId by remember(activeOrTodayClinicId) { mutableStateOf(activeOrTodayClinicId) }
    var stopNoteDraft by remember(arrival.corridorStopNote) { mutableStateOf(arrival.corridorStopNote) }
    var editingSlotId by remember { mutableStateOf<String?>(null) }
    var slotPlanDraft by remember { mutableStateOf("") }
    var slotDriverDraft by remember { mutableStateOf("Chad & Alyssa") }

    fun saveArrival(next: CoCaptainLiveArrivalState) {
        viewModel.saveSetting(
            CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY,
            CoCaptainLiveArrivalAndWeekendEngine.encodeArrival(next),
        )
        GeistCommandWidgetProvider.refreshAllWidgets(context)
    }

    fun saveSlots(next: List<SharedWeekendGameplanSlot>) {
        viewModel.saveSetting(
            CoCaptainLiveArrivalAndWeekendEngine.WEEKEND_SETTINGS_KEY,
            CoCaptainLiveArrivalAndWeekendEngine.encodeWeekendSlots(next),
        )
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusCapsule(text = "CO-CAPTAIN LIVE ARRIVAL · 2-WAY SYNCED")
            if (arrival.etaTo19508Time12h.isNotBlank()) {
                Surface(shape = CircleShape, color = Gold500) {
                    Text(
                        text = "ETA ${arrival.etaTo19508Time12h}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF0F241A),
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = when (arrival.statusCode) {
                "HEADING_HOME_19508", "CORRIDOR_STOP" -> Forest800
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val onDark = arrival.statusCode in setOf("HEADING_HOME_19508", "CORRIDOR_STOP")
                Text(
                    text = arrival.statusHeadline,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (onDark) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (arrival.corridorStopNote.isNotBlank()) {
                    Text(
                        text = "Corridor Stop: ${arrival.corridorStopNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (onDark) Gold500 else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (arrival.updatedDateIso.isNotBlank()) {
                    Text(
                        text = "Updated ${arrival.updatedDateIso}${if (arrival.departedTime12h.isNotBlank()) " · Left ${arrival.departedTime12h}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (onDark) Color(0xFFD7EADF) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (isVaultOwner) {
            ModernTextField(
                value = stopNoteDraft,
                onValueChange = { stopNoteDraft = it },
                label = "Optional Corridor Stop (e.g. Mom Donna RX / Redner's Milk)",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val now24 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                        val clinic = state.clinics.firstOrNull { it.id == selectedClinicId }
                        val dispatched = CoCaptainLiveArrivalAndWeekendEngine.buildHeadingHomeDispatch(
                            todayIso = todayIso,
                            nowTime24 = now24,
                            clinic = clinic,
                            corridorStopNote = stopNoteDraft.trim(),
                        )
                        saveArrival(dispatched)
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null)
                    Text(" Heading Home 19508", fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = {
                        saveArrival(
                            CoCaptainLiveArrivalState(
                                statusCode = "HOME_AT_19508",
                                statusHeadline = "🏠 Home Safe in Birdsboro (19508)",
                                originOfficeName = "Birdsboro",
                                updatedDateIso = todayIso,
                            )
                        )
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.Home, contentDescription = null)
                    Text(" Home @ 19508")
                }
                if (arrival.smsReadyBody.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                                putExtra("sms_body", arrival.smsReadyBody)
                            }
                            runCatching { context.startActivity(smsIntent) }
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Text(" Text Alyssa")
                    }
                }
            }
        }

        HorizontalDivider()
        Text(
            text = "Shared Sat & Sun Weekend Gameplan (${slots.count { it.readyChecked }}/${slots.size} Ready)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )

        slots.forEach { slot ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Checkbox(
                            checked = slot.readyChecked,
                            onCheckedChange = { chk ->
                                saveSlots(slots.map { if (it.slotId == slot.slotId) it.copy(readyChecked = chk) else it })
                            },
                        )
                        Column {
                            Text(
                                text = "${slot.slotLabel} · ${slot.driverOrLead}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = slot.planTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (editingSlotId == slot.slotId) {
                                editingSlotId = null
                            } else {
                                editingSlotId = slot.slotId
                                slotPlanDraft = slot.planTitle
                                slotDriverDraft = slot.driverOrLead
                            }
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                    }
                }

                AnimatedVisibility(visible = editingSlotId == slot.slotId) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.height(6.dp))
                        ModernTextField(
                            value = slotPlanDraft,
                            onValueChange = { slotPlanDraft = it },
                            label = "${slot.slotLabel} Plan",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("Chad & Alyssa", "Chad (2023 Kia)", "Alyssa (2016 Kia)", "Whole Family").forEach { drv ->
                                FilterChip(
                                    selected = slotDriverDraft == drv,
                                    onClick = { slotDriverDraft = drv },
                                    label = { Text(drv) },
                                )
                            }
                        }
                        ExpressivePrimaryButton(
                            text = "Save ${slot.slotLabel}",
                            icon = Icons.Default.Check,
                            onClick = {
                                saveSlots(
                                    slots.map {
                                        if (it.slotId == slot.slotId) {
                                            it.copy(planTitle = slotPlanDraft.trim(), driverOrLead = slotDriverDraft)
                                        } else it
                                    }
                                )
                                editingSlotId = null
                            },
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. SUNDAY NIGHT 1-SWITCH WEEK AUTO-ARM CARD (TODAY SCREEN)
// ============================================================================

@Composable
fun SundayOneSwitchWeekAutoArmCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val summary = remember(
        todayIso,
        state.clinics,
        state.shifts,
        state.mbSessions,
        state.councilEvents,
        state.settings,
    ) {
        SundayOneSwitchWeekAutoArmEngine.evaluateWeekPlan(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            mbSessions = state.mbSessions,
            councilEvents = state.councilEvents,
            settings = state.settings,
        )
    }

    CollapsibleBentoCard(
        title = "Sunday 1-Switch Week Auto-Arm (v7.0 Autopilot)",
        subtitle = "Week of ${summary.targetMondayIso} · ${summary.scheduledShiftCount} shifts · ${CommuteMath.formatUsd(summary.projectedTaxFreeReimbUsd)} tax-free reimb · Nightly bedtimes",
        badgeText = if (summary.isArmed) "ARMED ✓" else "Arm Week",
        icon = Icons.Default.AutoAwesome,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${summary.targetMondayIso} → ${summary.targetSundayIso}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${summary.totalCarMiles} car mi · ${summary.inPurviewScoutingCount} Hawk Mtn/Frontier · ${summary.bundledDonnaStopCount} Mom Donna stops",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressivePrimaryButton(
                text = if (summary.isArmed) "Armed ✓" else "Arm Week Now",
                icon = Icons.Default.Check,
                onClick = {
                    val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("EEE h:mm a", Locale.US))
                    viewModel.saveSetting(
                        SundayOneSwitchWeekAutoArmEngine.SETTINGS_KEY,
                        SundayOneSwitchWeekAutoArmEngine.encodeArmedState(
                            weekMondayIso = summary.targetMondayIso,
                            armed = !summary.isArmed,
                            timestampLabel = stamp,
                        ),
                    )
                    GeistCommandWidgetProvider.refreshAllWidgets(context)
                },
            )
        }

        summary.dayRows.forEach { row ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.dayLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Prior Bed: ${row.priorNightBedtime12h} · ${row.guardrailShort}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = row.workOrOffSummary + (if (row.leaveBy12h != "—") " · Leave ${row.leaveBy12h}" else ""),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (row.scoutingPurviewNote.isNotBlank()) {
                    Text(
                        text = "⚜️ ${row.scoutingPurviewNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold500,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

// ============================================================================
// 4. VERSIONED .GEISTBACKUP DIFF & SELECTIVE 6-SECTION RESTORE STUDIO CARD
// ============================================================================

@Composable
fun VersionedBackupDiffRestoreStudioCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }

    val rawCheckpoints = state.settings[VersionedBackupDiffRestoreEngine.CHECKPOINTS_SETTINGS_KEY]
    val checkpoints = remember(rawCheckpoints) { VersionedBackupDiffRestoreEngine.parseCheckpoints(rawCheckpoints) }

    var checkpointLabel by remember { mutableStateOf("v7.0 Milestone Checkpoint") }
    var loadedBackupJson by remember { mutableStateOf("") }
    var selectedSections by remember { mutableStateOf(VersionedBackupDiffRestoreEngine.ALL_SECTION_IDS.toSet()) }
    var statusMessage by remember { mutableStateOf("") }

    val exportSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportPortableBackupToUri(context, uri, familyOnly = false) { msg ->
                statusMessage = msg
            }
            val totalCnt = state.shifts.size + state.timeEntries.size + state.familyItems.size +
                state.scoutProgress.size + state.vehicles.size + state.journalEntries.size
            val nextMeta = listOf(
                SavedCheckpointMeta(
                    id = UUID.randomUUID().toString(),
                    label = checkpointLabel.ifBlank { "Milestone Snapshot" },
                    createdDateIso = todayIso,
                    versionTag = "v7.0.0",
                    totalRecordsCount = totalCnt,
                )
            ) + checkpoints
            viewModel.saveSetting(
                VersionedBackupDiffRestoreEngine.CHECKPOINTS_SETTINGS_KEY,
                VersionedBackupDiffRestoreEngine.encodeCheckpoints(nextMeta),
            )
        }
    }

    val loadDiffSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val txt = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            if (txt.isNotBlank()) {
                loadedBackupJson = txt
                statusMessage = "Loaded .geistbackup file — review 6-section diff below before restoring!"
            }
        }
    }

    val diffRows = remember(loadedBackupJson, state) {
        if (loadedBackupJson.isBlank()) emptyList()
        else VersionedBackupDiffRestoreEngine.computeDiffAgainstLiveState(loadedBackupJson, state)
    }

    CollapsibleBentoCard(
        title = "Versioned .geistbackup Diff & Selective Restore Studio",
        subtitle = "Inspect side-by-side section counts & restore ONLY chosen modules (Work, Scouting, Family, Kia, PlayStation, Journal)",
        badgeText = "${checkpoints.size} saved",
        icon = Icons.Default.Backup,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = checkpointLabel,
                onValueChange = { checkpointLabel = it },
                label = "Checkpoint Tag",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { exportSafLauncher.launch("GeistCommand_${todayIso}_v7.0.0.geistbackup.json") },
                shape = CircleShape,
            ) {
                Text("Save Snapshot")
            }
        }

        OutlinedButton(
            onClick = { loadDiffSafLauncher.launch("*/*") },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Load .geistbackup File to Preview Section Diff & Selectively Restore")
        }

        if (checkpoints.isNotEmpty()) {
            Text(
                text = "Recent Milestone Checkpoints: " +
                    checkpoints.take(3).joinToString(" · ") { "${it.label} (${it.createdDateIso})" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (diffRows.isNotEmpty()) {
            HorizontalDivider()
            Text(
                text = "Select Sections to Restore (${selectedSections.size}/6 Checked):",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            diffRows.forEach { row ->
                val checked = row.sectionId in selectedSections
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    selectedSections = if (on) selectedSections + row.sectionId else selectedSections - row.sectionId
                                },
                            )
                            Column {
                                Text(row.sectionTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(row.detailSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        val sign = if (row.deltaCount > 0) "+${row.deltaCount}" else "${row.deltaCount}"
                        Text(
                            text = "File ${row.backupItemCount} vs Live ${row.liveItemCount} ($sign)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            ExpressivePrimaryButton(
                text = "Restore ${selectedSections.size} Selected Section(s) Now",
                icon = Icons.Default.Check,
                onClick = {
                    if (selectedSections.isEmpty()) {
                        statusMessage = "Check at least 1 section to restore."
                    } else {
                        viewModel.restoreSelectiveBackupSections(loadedBackupJson, selectedSections) { msg ->
                            statusMessage = msg
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (statusMessage.isNotBlank()) {
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// ============================================================================
// 5. PLAYSTATION HUB — CAREER MODE STUDIO (CFB 27 RTG, MADDEN 27 SUPERSTAR, MLB 26 RTTS)
// ============================================================================

@Composable
fun PlayStationCareerStudioCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawCareers = state.settings[PlayStationCareerStudioEngine.SETTINGS_KEY]
    val careers = remember(rawCareers) { PlayStationCareerStudioEngine.parseCareers(rawCareers) }

    var editingId by remember { mutableStateOf<String?>(null) }
    var statDraft by remember { mutableStateOf("") }
    var tierDraft by remember { mutableStateOf("") }
    var perksDraft by remember { mutableStateOf("") }

    var newGame by remember { mutableStateOf("CFB 27") }
    var newPos by remember { mutableStateOf("") }
    var newTeam by remember { mutableStateOf("") }

    fun saveCareers(next: List<PlayStationCareerSlot>) {
        viewModel.saveSetting(
            PlayStationCareerStudioEngine.SETTINGS_KEY,
            PlayStationCareerStudioEngine.encodeCareers(next),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        BentoCard {
            StatusCapsule(text = "WAVE 5 MAJOR UPGRADE · CAREER MODE STUDIO")
            Text(
                text = "Road to Glory · Superstar · Road to the Show (RTTS)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Track player OVR progression, Coach Trust / MLB Call-Up %, NIL & X-Factor builds, and season stat lines across CFB 27, Madden 27 & MLB The Show 26.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        careers.forEach { slot ->
            val editing = editingId == slot.id
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusCapsule(text = "${slot.gameTag} · ${slot.modeTitle}")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${slot.playerAndPosition} · ${slot.teamOrOrg}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = slot.tierOrLevelLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = Forest800) {
                        Text(
                            text = "${slot.ovrRating} OVR",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            color = Gold500,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (slot.gameTag.contains("MLB")) "MLB Call-Up Readiness: ${slot.trustOrCallUpPct}%" else "Coach Trust / Grade: ${slot.trustOrCallUpPct}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "⭐ ${slot.highlightMomentsCount} Clutch Moments",
                            style = MaterialTheme.typography.labelMedium,
                            color = Gold500,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (slot.trustOrCallUpPct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                TonalListTile {
                    Text(
                        text = slot.seasonStatLine,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (slot.abilitiesAndPerksNote.isNotBlank()) {
                        Text(
                            text = "Build: ${slot.abilitiesAndPerksNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            saveCareers(
                                careers.map {
                                    if (it.id == slot.id) it.copy(ovrRating = (it.ovrRating + 1).coerceAtMost(99)) else it
                                }
                            )
                        },
                        shape = CircleShape,
                    ) {
                        Text("+1 OVR")
                    }
                    OutlinedButton(
                        onClick = {
                            saveCareers(
                                careers.map {
                                    if (it.id == slot.id) it.copy(trustOrCallUpPct = (it.trustOrCallUpPct + 5).coerceAtMost(100)) else it
                                }
                            )
                        },
                        shape = CircleShape,
                    ) {
                        Text("+5% Trust")
                    }
                    OutlinedButton(
                        onClick = {
                            saveCareers(
                                careers.map {
                                    if (it.id == slot.id) it.copy(highlightMomentsCount = it.highlightMomentsCount + 1) else it
                                }
                            )
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null)
                        Text(" +1 Moment")
                    }
                    OutlinedButton(
                        onClick = {
                            if (editing) {
                                editingId = null
                            } else {
                                editingId = slot.id
                                statDraft = slot.seasonStatLine
                                tierDraft = slot.tierOrLevelLabel
                                perksDraft = slot.abilitiesAndPerksNote
                            }
                        },
                        shape = CircleShape,
                    ) {
                        Text(if (editing) "Close" else "Edit Stats")
                    }
                }

                AnimatedVisibility(visible = editing) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = tierDraft,
                            onValueChange = { tierDraft = it },
                            label = "Depth Chart / NIL / Call-Up Status",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ModernTextField(
                            value = statDraft,
                            onValueChange = { statDraft = it },
                            label = "Season Stat Line (TDs / Yds / AVG / HR / ERA)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ModernTextField(
                            value = perksDraft,
                            onValueChange = { perksDraft = it },
                            label = "Equipped Abilities / X-Factors / Perks",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ExpressivePrimaryButton(
                            text = "Save Career Stats",
                            icon = Icons.Default.Check,
                            onClick = {
                                saveCareers(
                                    careers.map {
                                        if (it.id == slot.id) {
                                            it.copy(
                                                tierOrLevelLabel = tierDraft.trim(),
                                                seasonStatLine = statDraft.trim(),
                                                abilitiesAndPerksNote = perksDraft.trim(),
                                            )
                                        } else it
                                    }
                                )
                                editingId = null
                            },
                        )
                    }
                }
            }
        }

        // Add New Career Player Composer
        BentoCard {
            Text(
                text = "+ Create Another Career Save (RTG / Superstar / RTTS / MyCAREER / Be A Pro)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("CFB 27", "Madden 27", "MLB The Show 26", "NBA 2K", "EA Sports NHL").forEach { g ->
                    FilterChip(selected = newGame == g, onClick = { newGame = g }, label = { Text(g) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = newPos,
                    onValueChange = { newPos = it },
                    label = "Position & Archetype (e.g. HB · Elusive)",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = newTeam,
                    onValueChange = { newTeam = it },
                    label = "School / Team",
                    modifier = Modifier.weight(1f),
                )
            }
            ExpressivePrimaryButton(
                text = "Add Career Slot",
                icon = Icons.Default.Add,
                onClick = {
                    if (newPos.isBlank()) return@ExpressivePrimaryButton
                    val mode = when {
                        newGame.contains("CFB") -> "Road to Glory"
                        newGame.contains("Madden") -> "Superstar"
                        newGame.contains("MLB") -> "Road to the Show (RTTS)"
                        newGame.contains("NBA") -> "MyCAREER"
                        else -> "Be A Pro"
                    }
                    saveCareers(
                        listOf(
                            PlayStationCareerSlot(
                                id = "career-${UUID.randomUUID()}",
                                gameTag = newGame,
                                modeTitle = mode,
                                playerAndPosition = newPos.trim(),
                                teamOrOrg = newTeam.trim().ifBlank { "Rookie Season" },
                                ovrRating = 75,
                                trustOrCallUpPct = 50,
                                tierOrLevelLabel = "Year 1 Campaign",
                                seasonStatLine = "Season underway",
                                abilitiesAndPerksNote = "",
                            )
                        ) + careers
                    )
                    newPos = ""
                    newTeam = ""
                },
            )
        }
    }
}

// ============================================================================
// 6. ANDROID AUTO MIRROR 1.0 COMMAND CARD (DRIVING -> COSTS & AUTO)
// ============================================================================

@Composable
fun AndroidAutoMirrorV1Card(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val liveBar = remember(
        todayIso,
        state.clinics,
        state.shifts,
        state.timeEntries,
        state.vehicles,
        state.councilEvents,
        state.settings,
    ) {
        AndroidAutoMirrorV1Engine.buildLiveCarNowPlayingBar(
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
        title = "Android Auto Mirror 1.0 · Live Shift Bar & Home 19508 Dispatch",
        subtitle = "2023 Kia Soul 10.25\" MediaBrowserServiceCompat 1.0 (<uses name=\"media\" /> sideload-safe) · 30s live shift timer + 1-tap Alyssa ETA",
        badgeText = "Auto 1.0",
        icon = Icons.Default.DirectionsCar,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0A1410),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "2023 KIA SOUL 10.25\" COOLWALK NOW-PLAYING BAR (LIVE 30s TICKER)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF34D399),
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = liveBar.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = liveBar.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Gold500,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("⏰ Clock In/Out", "🗺️ Route Maps", "🏠 Home 19508").forEach { btn ->
                        Surface(shape = CircleShape, color = Color(0xFF1A3327)) {
                            Text(
                                text = btn,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Test 1-Tap 'Heading Home to 19508' Dispatch Now",
            icon = Icons.Default.Home,
            onClick = {
                val activeOrTodayId = state.timeEntries.firstOrNull { it.isActive }?.clinicId
                    ?: state.shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
                    ?: "exeter"
                val clinic = state.clinics.firstOrNull { it.id == activeOrTodayId }
                val donnaMatches = DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
                    todayIso = todayIso,
                    errands = DonnaErrandAndShiftBundlerEngine.parseErrands(
                        state.settings[DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY]
                    ).filter { !it.completed },
                    shifts = state.shifts,
                    clinics = state.clinics,
                ).filter { it.recommendedShiftDateIso == todayIso }
                val stopNote = donnaMatches.firstOrNull()?.let { "${it.errand.title} (${it.errand.stopLocation})" }.orEmpty()
                val now24 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                val dispatched = CoCaptainLiveArrivalAndWeekendEngine.buildHeadingHomeDispatch(
                    todayIso = todayIso,
                    nowTime24 = now24,
                    clinic = clinic,
                    corridorStopNote = stopNote,
                )
                viewModel.saveSetting(
                    CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY,
                    CoCaptainLiveArrivalAndWeekendEngine.encodeArrival(dispatched),
                )
                GeistCommandWidgetProvider.refreshAllWidgets(context)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
