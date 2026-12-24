package com.geist.commandcenter.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.AnnualCommandDossierEngine
import com.geist.commandcenter.data.BrainDumpSmartRouterEngine
import com.geist.commandcenter.data.ChaseRankBoardEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DailyStepEntry
import com.geist.commandcenter.data.DermClinicalPocketCatalog
import com.geist.commandcenter.data.DermCustomTrayItem
import com.geist.commandcenter.data.PaidLeaveEntry
import com.geist.commandcenter.data.PaidLeaveLedgerEngine
import com.geist.commandcenter.data.RoutedActionKind
import com.geist.commandcenter.data.SidelineGameRecord
import com.geist.commandcenter.data.SidelineGameVaultEngine
import com.geist.commandcenter.data.WellnessAndFitnessTimerEngine
import com.geist.commandcenter.pdf.GeistPdfExporter
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private val Wave10Emerald = Color(0xFF2EA87E)

// ============================================================================
// 1. WAVE 10.1 — PTO, HOLIDAY PAY & SICK-TIME LEDGER (EXACT FLSA RULES @ $21.96/hr)
// ============================================================================

@Composable
fun PaidLeaveAndPtoBankCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val currentYear = remember { LocalDate.now().year }

    val entries = remember(state.settings[PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON]) {
        PaidLeaveLedgerEngine.parseEntries(state.settings[PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON])
    }
    val bankStatus = remember(entries, state.settings, currentYear) {
        PaidLeaveLedgerEngine.computeBankStatus(entries, state.settings, currentYear)
    }
    val hourlyRate = remember(state.settings) {
        (state.settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: state.settings["hourlyPayRate"]?.toDoubleOrNull()?.takeIf { it > 0.0 })
            ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    }

    var leaveType by remember { mutableStateOf("HOLIDAY") }
    var dateInput by remember { mutableStateOf(todayIso) }
    var hoursInput by remember { mutableStateOf("8.0") }
    var notesInput by remember { mutableStateOf("") }
    var showBankEdit by remember { mutableStateOf(false) }
    var bankDraft by remember(bankStatus.startingBankHours) {
        mutableStateOf(
            if (bankStatus.startingBankHours > 0.0) String.format(Locale.US, "%.1f", bankStatus.startingBankHours) else ""
        )
    }

    CollapsibleBentoCard(
        title = "PTO, Holiday Pay & Sick Ledger",
        subtitle = "FLSA-exact @ ${CommuteMath.formatUsd(hourlyRate)}/hr straight-time · Never inflates 40h OT",
        badgeText = "${String.format(Locale.US, "%.1f", bankStatus.remainingPtoHours)}h PTO Bank",
        initiallyExpanded = entries.isNotEmpty(),
    ) {
        // Summary Tiles: PTO Remaining, Holiday Hours YTD, Sick Hours YTD
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalListTile(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showBankEdit = !showBankEdit },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "PTO REMAINING",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", bankStatus.remainingPtoHours)}h",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = if (bankStatus.startingBankHours > 0.0) {
                        "Used ${bankStatus.usedPtoHoursYtd}h of ${bankStatus.startingBankHours}h"
                    } else {
                        "Tap to set PTO bank"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }

            TonalListTile(modifier = Modifier.weight(1f)) {
                Text(
                    text = "HOLIDAY YTD",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", bankStatus.usedHolidayHoursYtd)}h",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = CommuteMath.formatUsd(bankStatus.usedHolidayHoursYtd * hourlyRate),
                    style = MaterialTheme.typography.labelSmall,
                    color = Wave10Emerald,
                    fontWeight = FontWeight.Bold,
                )
            }

            TonalListTile(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SICK YTD",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", bankStatus.usedSickHoursYtd)}h",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = CommuteMath.formatUsd(bankStatus.usedSickHoursYtd * hourlyRate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (showBankEdit) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = bankDraft,
                    onValueChange = { bankDraft = it },
                    label = "Annual / Available PTO Bank Hours",
                    modifier = Modifier.weight(1.3f),
                )
                Button(
                    onClick = {
                        val clean = bankDraft.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        viewModel.saveSetting(PaidLeaveLedgerEngine.SETTINGS_KEY_PTO_BANK_HOURS, clean.toString())
                        showBankEdit = false
                        Toast.makeText(context, "Updated PTO Bank to ${clean}h", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                ) {
                    Text("Save Bank", fontWeight = FontWeight.Bold)
                }
            }
        }

        SegmentedPillRow(
            options = PaidLeaveLedgerEngine.LEAVE_TYPES,
            selected = leaveType,
            onSelect = { leaveType = it },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModernTextField(
                value = dateInput,
                onValueChange = { dateInput = it },
                label = "Date (YYYY-MM-DD)",
                modifier = Modifier.weight(1.25f),
            )
            ModernTextField(
                value = hoursInput,
                onValueChange = { hoursInput = it },
                label = "Hours",
                modifier = Modifier.weight(0.75f),
            )
        }

        ModernTextField(
            value = notesInput,
            onValueChange = { notesInput = it },
            label = "Note (e.g. Christmas Holiday, New Year's Day, Vacation)",
            modifier = Modifier.fillMaxWidth(),
        )

        ExpressivePrimaryButton(
            text = "Log Paid Leave (+${CommuteMath.formatUsd((hoursInput.toDoubleOrNull() ?: 0.0) * hourlyRate)} Straight-Time)",
            icon = Icons.Default.EventAvailable,
            onClick = {
                val hrs = hoursInput.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                if (hrs <= 0.0) {
                    Toast.makeText(context, "Enter hours greater than 0", Toast.LENGTH_SHORT).show()
                    return@ExpressivePrimaryButton
                }
                val newEntry = PaidLeaveEntry(
                    id = UUID.randomUUID().toString(),
                    dateIso = dateInput.trim().ifBlank { todayIso },
                    leaveType = leaveType,
                    hours = hrs,
                    notes = notesInput.trim(),
                )
                val updated = listOf(newEntry) + entries
                viewModel.saveSetting(
                    PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON,
                    PaidLeaveLedgerEngine.encodeEntries(updated),
                )
                notesInput = ""
                Toast.makeText(context, "Logged ${hrs}h $leaveType into Biweekly Pay Audit!", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
        )

        if (entries.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.take(6).forEach { entry ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    StatusCapsule(text = entry.leaveType)
                                    Text(
                                        text = "${entry.dateIso} · ${String.format(Locale.US, "%.2f", entry.hours)}h",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (entry.notes.isNotBlank()) {
                                    Text(
                                        text = entry.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = CommuteMath.formatUsd(entry.hours * hourlyRate),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = Wave10Emerald,
                            )
                            IconButton(
                                onClick = {
                                    val next = entries.filterNot { it.id == entry.id }
                                    viewModel.saveSetting(
                                        PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON,
                                        PaidLeaveLedgerEngine.encodeEntries(next),
                                    )
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove Paid Leave", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 2. WAVE 10.2 — "DRIVE-HOME BRAIN DUMP" SMART ROUTER (1 VOICE MEMO -> 4 MODULES)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriveHomeBrainDumpRouterCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initiallyExpanded: Boolean = false,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val hasPixelRecorder = remember(context) {
        isPackageInstalledOnPixel(context, BrainDumpSmartRouterEngine.PIXEL_RECORDER_PACKAGE)
    }

    val defaultClinicId = remember(state.timeEntries, state.shifts, todayIso) {
        state.timeEntries.firstOrNull { it.isActive && it.clinicId != "admin" }?.clinicId
            ?: state.shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
            ?: "exeter"
    }

    var transcript by remember { mutableStateOf("") }
    var excludedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val parsedActions = remember(transcript, state.clinics, defaultClinicId) {
        BrainDumpSmartRouterEngine.parseTranscript(
            rawTranscript = transcript,
            clinics = state.clinics,
            defaultClinicId = defaultClinicId,
        )
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty().trim()
            if (spoken.isNotBlank()) {
                transcript = if (transcript.isBlank()) spoken else "$transcript. $spoken"
                excludedIds = emptySet()
            }
        }
    }

    CollapsibleBentoCard(
        title = "Drive-Home Brain Dump Router",
        subtitle = "Speak or paste 1 memo -> auto-splits into Clinic Playbook, Family Hub, Scouting & Anchor",
        badgeText = if (parsedActions.isNotEmpty()) "${parsedActions.size} Split" else "Voice / Recorder",
        initiallyExpanded = initiallyExpanded,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak clinic notes, family errands, Scouting tasks, & evening wins...")
                    }
                    runCatching { speechLauncher.launch(intent) }.onFailure {
                        Toast.makeText(context, "Voice dictation unavailable on this device.", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF14221B)),
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Dictate Brain Dump", fontWeight = FontWeight.ExtraBold)
            }

            if (hasPixelRecorder) {
                OutlinedButton(
                    onClick = {
                        val launch = context.packageManager.getLaunchIntentForPackage(
                            BrainDumpSmartRouterEngine.PIXEL_RECORDER_PACKAGE
                        )
                        if (launch != null) {
                            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(launch) }
                        }
                    },
                    shape = CircleShape,
                ) {
                    Text("Open Pixel Recorder", fontWeight = FontWeight.Bold)
                }
            }

            if (transcript.isNotBlank()) {
                TextButton(
                    onClick = {
                        transcript = ""
                        excludedIds = emptySet()
                    }
                ) {
                    Text("Clear")
                }
            }
        }

        ModernTextField(
            value = transcript,
            onValueChange = {
                transcript = it
                excludedIds = emptySet()
            },
            label = "Example: Lancaster Dr. Miller prefers 4-0 nylon; Pick up Mom's prescription; Chase baseball 6pm; Grateful for smooth commute",
            singleLine = false,
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        if (parsedActions.isNotEmpty()) {
            Text(
                text = "Preview Routed Actions (${parsedActions.count { it.id !in excludedIds }}/${parsedActions.size} checked):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                parsedActions.forEach { act ->
                    val checked = act.id !in excludedIds
                    val badgeColor = when (act.kind) {
                        RoutedActionKind.CLINIC_PLAYBOOK -> Forest800
                        RoutedActionKind.FAMILY_ITEM -> Gold500
                        RoutedActionKind.SCOUTING_NOTE -> Wave10Emerald
                        RoutedActionKind.ANCHOR_PROMPT -> MaterialTheme.colorScheme.secondaryContainer
                    }
                    val badgeTextColor = when (act.kind) {
                        RoutedActionKind.CLINIC_PLAYBOOK -> Color.White
                        RoutedActionKind.FAMILY_ITEM -> Color(0xFF14221B)
                        RoutedActionKind.SCOUTING_NOTE -> Color(0xFF06281E)
                        RoutedActionKind.ANCHOR_PROMPT -> MaterialTheme.colorScheme.onSecondaryContainer
                    }

                    TonalListTile(
                        onClick = {
                            excludedIds = if (checked) excludedIds + act.id else excludedIds - act.id
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isNowChecked ->
                                    excludedIds = if (isNowChecked) excludedIds - act.id else excludedIds + act.id
                                },
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                StatusCapsule(
                                    text = act.targetLabel,
                                    containerColor = badgeColor,
                                    contentColor = badgeTextColor,
                                )
                                Text(
                                    text = act.detailText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            val selectedList = parsedActions.filter { it.id !in excludedIds }
            ExpressivePrimaryButton(
                text = "Approve & Route ${selectedList.size} Item${if (selectedList.size == 1) "" else "s"} Now",
                icon = Icons.Default.CheckCircle,
                onClick = {
                    if (selectedList.isEmpty()) return@ExpressivePrimaryButton
                    viewModel.applyRoutedBrainDumpActions(
                        actions = selectedList,
                        dateIso = todayIso,
                    ) { count ->
                        Toast.makeText(context, "Routed $count items across Geist Command Center!", Toast.LENGTH_SHORT).show()
                        transcript = ""
                        excludedIds = emptySet()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ============================================================================
// 3. WAVE 10.3 — TRAVEL CCMA DERM TRAY & CLINICAL POCKET REFERENCE (ZERO PHI)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DermClinicalPocketReferenceCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    var refTab by remember { mutableStateOf("trays") } // trays | sutures | media | lido
    var selectedTrayId by remember { mutableStateOf(DermClinicalPocketCatalog.TRAYS.first().id) }
    var checkedItems by remember(selectedTrayId) { mutableStateOf<Set<String>>(emptySet()) }
    var customItemDraft by remember { mutableStateOf("") }

    val customItemsAll = remember(state.settings[DermClinicalPocketCatalog.SETTINGS_KEY_CUSTOM_TRAY_JSON]) {
        DermClinicalPocketCatalog.parseCustomItems(state.settings[DermClinicalPocketCatalog.SETTINGS_KEY_CUSTOM_TRAY_JSON])
    }

    val activeTray = remember(selectedTrayId) {
        DermClinicalPocketCatalog.TRAYS.firstOrNull { it.id == selectedTrayId }
            ?: DermClinicalPocketCatalog.TRAYS.first()
    }
    val activeCustomForTray = remember(customItemsAll, activeTray.id) {
        customItemsAll.filter { it.trayId == activeTray.id }
    }

    CollapsibleBentoCard(
        title = "Travel CCMA Derm Tray & Clinical Pocket Ref",
        subtitle = "100% offline procedure setups, suture timelines & DIF vs. Formalin guide (zero patient PHI)",
        badgeText = "7 Trays",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf(
                "trays" to "Tray Setups",
                "sutures" to "Suture Days",
                "media" to "Formalin/DIF",
                "lido" to "Lido & Needles",
            ),
            selected = refTab,
            onSelect = { refTab = it },
        )

        when (refTab) {
            "trays" -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DermClinicalPocketCatalog.TRAYS.forEach { tray ->
                        FilterChip(
                            selected = tray.id == activeTray.id,
                            onClick = { selectedTrayId = tray.id },
                            label = { Text(tray.shortBadge, fontWeight = FontWeight.Bold) },
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = activeTray.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            if (checkedItems.isNotEmpty()) {
                                TextButton(onClick = { checkedItems = emptySet() }) {
                                    Text("Reset Tray", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Text(
                            text = "Specimen Media: ${activeTray.specimenMedia}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }

                val combinedItems = activeTray.defaultItems + activeCustomForTray.map { "[Custom] ${it.item}" }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    combinedItems.forEach { line ->
                        val isDone = line in checkedItems
                        TonalListTile(
                            onClick = {
                                checkedItems = if (isDone) checkedItems - line else checkedItems + line
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = isDone,
                                    onCheckedChange = {
                                        checkedItems = if (it) checkedItems + line else checkedItems - line
                                    },
                                )
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (line.startsWith("[Custom]")) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                )
                                if (line.startsWith("[Custom] ")) {
                                    val rawText = line.removePrefix("[Custom] ")
                                    IconButton(
                                        onClick = {
                                            val next = customItemsAll.filterNot {
                                                it.trayId == activeTray.id && it.item == rawText
                                            }
                                            viewModel.saveSetting(
                                                DermClinicalPocketCatalog.SETTINGS_KEY_CUSTOM_TRAY_JSON,
                                                DermClinicalPocketCatalog.encodeCustomItems(next),
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete custom tray note", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = customItemDraft,
                        onValueChange = { customItemDraft = it },
                        label = "Add provider/site tray note (no patient names)",
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val clean = customItemDraft.trim()
                            if (clean.isBlank()) return@Button
                            val next = customItemsAll + DermCustomTrayItem(activeTray.id, clean)
                            viewModel.saveSetting(
                                DermClinicalPocketCatalog.SETTINGS_KEY_CUSTOM_TRAY_JSON,
                                DermClinicalPocketCatalog.encodeCustomItems(next),
                            )
                            customItemDraft = ""
                            Toast.makeText(context, "Added to ${activeTray.shortBadge} tray!", Toast.LENGTH_SHORT).show()
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    }
                }
            }

            "sutures" -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DermClinicalPocketCatalog.SUTURE_REMOVAL_TIMELINE.forEach { row ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(row.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                StatusCapsule(text = row.primaryValue, containerColor = Gold500, contentColor = Color(0xFF14221B))
                            }
                            Text(row.clinicalNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            "media" -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DermClinicalPocketCatalog.SPECIMEN_MEDIA_GUIDE.forEach { row ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(row.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                StatusCapsule(text = row.primaryValue)
                            }
                            Text(row.clinicalNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DermClinicalPocketCatalog.ANESTHETIC_NEEDLE_GUIDE.forEach { row ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(row.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                StatusCapsule(text = row.primaryValue)
                            }
                            Text(row.clinicalNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. WAVE 10.4 — CHASE'S VISUAL SCOUTING RANK ADVANCEMENT BOARD
// ============================================================================

@Composable
fun ChaseScoutingRankBoardCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val view = LocalView.current
    val boardState = remember(
        state.settings[ChaseRankBoardEngine.SETTINGS_KEY_JSON],
        state.settings[com.geist.commandcenter.data.ScoutbookPlusYouthEngine.settingsKeyFor("chase")],
    ) {
        com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveChaseRankBoard(state.settings)
    }
    val (currentRank, workingToward) = remember(boardState) {
        ChaseRankBoardEngine.currentAndNextRank(boardState)
    }

    var selectedRankId by remember(boardState.completedKeys.size) {
        val firstIncomplete = ChaseRankBoardEngine.RANKS.firstOrNull { r ->
            r.milestones.any { it.key !in boardState.completedKeys }
        }?.rankId ?: "scout"
        mutableStateOf(firstIncomplete)
    }

    val activeRank = remember(selectedRankId) {
        ChaseRankBoardEngine.RANKS.firstOrNull { it.rankId == selectedRankId }
            ?: ChaseRankBoardEngine.RANKS.first()
    }

    val totalMilestonesAll = remember { ChaseRankBoardEngine.RANKS.sumOf { it.milestones.size } }
    val doneInActiveRank = activeRank.milestones.count { it.key in boardState.completedKeys }

    fun persist(next: com.geist.commandcenter.data.ChaseRankBoardState) {
        viewModel.saveSetting(
            ChaseRankBoardEngine.SETTINGS_KEY_JSON,
            ChaseRankBoardEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "Chase's Trail-to-Eagle Rank Board",
        subtitle = "⇄ Synced w/ Scoutbook Plus · Rank: $currentRank -> $workingToward (${boardState.completedKeys.size}/$totalMilestonesAll)",
        badgeText = "$doneInActiveRank/${activeRank.milestones.size} ${activeRank.rankName}",
        initiallyExpanded = false,
    ) {
        // Outdoor Log Counters: Camping Nights, Hiking Miles, Service Hours (starts clean at 0)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    persist(boardState.copy(campingNights = boardState.campingNights + 1))
                },
            ) {
                Text("CAMP NIGHTS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${boardState.campingNights}",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text("Tap +1 night", style = MaterialTheme.typography.labelSmall, color = Wave10Emerald)
            }

            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    persist(boardState.copy(hikingMiles = boardState.hikingMiles + 1.0))
                },
            ) {
                Text("HIKING MI", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = String.format(Locale.US, "%.1f", boardState.hikingMiles),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text("Tap +1.0 mi", style = MaterialTheme.typography.labelSmall, color = Gold500)
            }

            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    persist(boardState.copy(serviceHours = boardState.serviceHours + 1.0))
                },
            ) {
                Text("SERVICE HRS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = String.format(Locale.US, "%.1f", boardState.serviceHours),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text("Tap +1.0 hr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        if (boardState.campingNights > 0 || boardState.hikingMiles > 0.0 || boardState.serviceHours > 0.0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = {
                        persist(boardState.copy(campingNights = 0, hikingMiles = 0.0, serviceHours = 0.0))
                    }
                ) {
                    Text("Zero Outdoor Counters", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Rank Selector Strip: Scout -> Tenderfoot -> Second Class -> First Class -> Star -> Life -> Eagle
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChaseRankBoardEngine.RANKS.forEach { spec ->
                val doneCount = spec.milestones.count { it.key in boardState.completedKeys }
                val rankComplete = doneCount == spec.milestones.size
                FilterChip(
                    selected = spec.rankId == activeRank.rankId,
                    onClick = { selectedRankId = spec.rankId },
                    label = {
                        Text(
                            text = "${spec.badgeEmoji} ${spec.rankName} ($doneCount/${spec.milestones.size})${if (rankComplete) " ✓" else ""}",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                )
            }
        }

        val rankProgress = (doneInActiveRank.toFloat() / activeRank.milestones.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { rankProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = if (doneInActiveRank == activeRank.milestones.size) Wave10Emerald else Gold500,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            activeRank.milestones.forEach { ms ->
                val checked = ms.key in boardState.completedKeys
                TonalListTile(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        val nextKeys = if (checked) boardState.completedKeys - ms.key else boardState.completedKeys + ms.key
                        persist(boardState.copy(completedKeys = nextKeys))
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isNow ->
                                val nextKeys = if (isNow) boardState.completedKeys + ms.key else boardState.completedKeys - ms.key
                                persist(boardState.copy(completedKeys = nextKeys))
                            },
                        )
                        Text(
                            text = ms.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5. WAVE 10.5 — BICYFL & BALLFIELD SEASON GAME VAULT + FAMILY RECAP SHARER
// ============================================================================

@Composable
fun SidelineSeasonGameVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }

    val games = remember(state.settings[SidelineGameVaultEngine.SETTINGS_KEY_GAMES_JSON]) {
        SidelineGameVaultEngine.parseGames(state.settings[SidelineGameVaultEngine.SETTINGS_KEY_GAMES_JSON])
    }

    var filterCat by remember { mutableStateOf("All") }
    var showAddForm by remember { mutableStateOf(false) }

    var formCategory by remember { mutableStateOf(SidelineGameVaultEngine.CATEGORIES.first()) }
    var formDate by remember { mutableStateOf(todayIso) }
    var formTeam by remember { mutableStateOf("Birdsboro") }
    var formOpponent by remember { mutableStateOf("") }
    var formOurScore by remember { mutableStateOf("") }
    var formOppScore by remember { mutableStateOf("") }
    var formHighlights by remember { mutableStateOf("") }

    val filteredGames = remember(games, filterCat) {
        if (filterCat == "All") games else games.filter { it.sportCategory == filterCat }
    }
    val record = remember(games, filterCat) {
        SidelineGameVaultEngine.computeRecord(games, filterCat)
    }

    CollapsibleBentoCard(
        title = "BICYFL & Ballfield Season Game Vault",
        subtitle = "Permanent W-L-T scorebook + 1-tap Game Recap text for Alyssa, Mom & Danny (SC)",
        badgeText = if (games.isEmpty()) "0 Games" else "${record.recordLabel} (${filteredGames.size})",
        initiallyExpanded = games.isNotEmpty(),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            (listOf("All") + SidelineGameVaultEngine.CATEGORIES).forEach { cat ->
                FilterChip(
                    selected = filterCat == cat,
                    onClick = { filterCat = cat },
                    label = { Text(cat, fontWeight = FontWeight.Bold) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (filteredGames.isEmpty()) {
                    "No games archived yet — log scores here or from Pixel Watch 4!"
                } else {
                    "Record: ${record.recordLabel}  ·  PF ${record.pointsFor} / PA ${record.pointsAgainst}"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { showAddForm = !showAddForm },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showAddForm) "Close" else "Log Game", fontWeight = FontWeight.Bold)
            }
        }

        if (showAddForm) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SidelineGameVaultEngine.CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = formCategory == cat,
                        onClick = { formCategory = cat },
                        label = { Text(cat) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModernTextField(
                    value = formDate,
                    onValueChange = { formDate = it },
                    label = "Date (YYYY-MM-DD)",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = formTeam,
                    onValueChange = { formTeam = it },
                    label = "Our Team",
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModernTextField(
                    value = formOpponent,
                    onValueChange = { formOpponent = it },
                    label = "Opponent / Event",
                    modifier = Modifier.weight(1.3f),
                )
                ModernTextField(
                    value = formOurScore,
                    onValueChange = { formOurScore = it },
                    label = "Us",
                    modifier = Modifier.weight(0.55f),
                )
                ModernTextField(
                    value = formOppScore,
                    onValueChange = { formOppScore = it },
                    label = "Opp",
                    modifier = Modifier.weight(0.55f),
                )
            }

            ModernTextField(
                value = formHighlights,
                onValueChange = { formHighlights = it },
                label = "Quarter/Inning notes & player highlights (Chase, Aubree, BICYFL)",
                modifier = Modifier.fillMaxWidth(),
            )

            ExpressivePrimaryButton(
                text = "Save Final Game to Season Vault",
                icon = Icons.Default.EmojiEvents,
                onClick = {
                    if (formOpponent.isBlank()) {
                        Toast.makeText(context, "Enter an opponent or event name", Toast.LENGTH_SHORT).show()
                        return@ExpressivePrimaryButton
                    }
                    val rec = SidelineGameRecord(
                        id = UUID.randomUUID().toString(),
                        dateIso = formDate.trim().ifBlank { todayIso },
                        sportCategory = formCategory,
                        teamLabel = formTeam.trim().ifBlank { "Birdsboro" },
                        opponent = formOpponent.trim(),
                        ourScore = formOurScore.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        oppScore = formOppScore.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        highlights = formHighlights.trim(),
                    )
                    val updated = listOf(rec) + games
                    viewModel.saveSetting(
                        SidelineGameVaultEngine.SETTINGS_KEY_GAMES_JSON,
                        SidelineGameVaultEngine.encodeGames(updated),
                    )
                    formOpponent = ""
                    formOurScore = ""
                    formOppScore = ""
                    formHighlights = ""
                    showAddForm = false
                    Toast.makeText(context, "Saved to Season Game Vault!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (filteredGames.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredGames.take(8).forEach { g ->
                    val catRecord = SidelineGameVaultEngine.computeRecord(games, g.sportCategory)
                    val isWin = g.ourScore > g.oppScore
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    StatusCapsule(
                                        text = g.sportCategory,
                                        containerColor = if (isWin) Wave10Emerald else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (isWin) Color(0xFF06281E) else MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = g.dateIso,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "${g.teamLabel} ${g.ourScore} — ${g.opponent} ${g.oppScore}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (g.highlights.isNotBlank()) {
                                    Text(
                                        text = g.highlights,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val recap = SidelineGameVaultEngine.buildFamilyShareRecap(g, catRecord)
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "${g.sportCategory} Recap")
                                            putExtra(Intent.EXTRA_TEXT, recap)
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(send, "Share Game Recap with Family")
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share Family Recap", tint = Gold500, modifier = Modifier.size(19.dp))
                                }

                                IconButton(
                                    onClick = {
                                        val next = games.filterNot { it.id == g.id }
                                        viewModel.saveSetting(
                                            SidelineGameVaultEngine.SETTINGS_KEY_GAMES_JSON,
                                            SidelineGameVaultEngine.encodeGames(next),
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Game", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 6. WAVE 10.6 — YEAR-END TAX & ANNUAL DOSSIER PDF ("COMMAND CENTER WRAPPED")
// ============================================================================

@Composable
fun AnnualCommandDossierCard(
    state: GeistUiState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentYear = remember { LocalDate.now().year }
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var exportingPdf by remember { mutableStateOf(false) }

    val dossier = remember(
        selectedYear,
        state.shifts,
        state.clinics,
        state.timeEntries,
        state.serviceLogs,
        state.scoutProgress,
        state.mbSessions,
        state.commissionerLogs,
        state.journalEntries,
        state.settings,
    ) {
        AnnualCommandDossierEngine.buildAnnualDossier(
            year = selectedYear,
            shifts = state.shifts,
            clinics = state.clinics,
            timeEntries = state.timeEntries,
            serviceLogs = state.serviceLogs,
            scoutProgress = state.scoutProgress,
            mbSessions = state.mbSessions,
            commissionerLogs = state.commissionerLogs,
            journalEntries = state.journalEntries,
            settings = state.settings,
        )
    }

    CollapsibleBentoCard(
        title = "$selectedYear Tax & Annual Command Dossier",
        subtitle = "1-tap PDF: CCMA wages ($21.96/hr), $0.76/mi work mileage, $0.14/mi IRS Scouting tax & milestones",
        badgeText = "$selectedYear PDF",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf(
                (currentYear - 1).toString() to "${currentYear - 1}",
                currentYear.toString() to "$currentYear YTD",
                (currentYear + 1).toString() to "${currentYear + 1}",
            ),
            selected = selectedYear.toString(),
            onSelect = { selectedYear = it.toIntOrNull() ?: currentYear },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalListTile(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text("CCMA HOURS & PAY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${String.format(Locale.US, "%.1f", dossier.totalCompensatedHours)}h",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${CommuteMath.formatUsd(dossier.estimatedAnnualGrossWagesUsd)} · ${dossier.distinctClinicsCoveredCount}/51 clinics",
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("WORK REIMB ($0.76)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = CommuteMath.formatUsd(dossier.workMileagePayoutUsd),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = Wave10Emerald,
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", dossier.reimbursableWorkMiles)} reimb mi",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("IRS SCOUTING ($0.14)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = CommuteMath.formatUsd(dossier.scoutingCharitableDeductionUsd),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = Gold500,
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", dossier.scoutingVolunteerMiles)} mi · ${dossier.scoutingTaxTripCount} trips",
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("SCOUT & ANCHOR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${dossier.blueCardsCompletedCount} Cards · ${dossier.anchorEntriesCount} Anchors",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${dossier.commissionerTouchpointsCount} UC logs · ${dossier.seasonGamesLoggedCount} games",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressivePrimaryButton(
                text = if (exportingPdf) "Building Dossier PDF..." else "Export $selectedYear Annual PDF Dossier",
                icon = Icons.Default.PictureAsPdf,
                onClick = {
                    if (exportingPdf) return@ExpressivePrimaryButton
                    exportingPdf = true
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            runCatching {
                                GeistPdfExporter.exportAnnualCommandDossierPdf(
                                    context = context,
                                    dossier = dossier,
                                    vehicles = state.vehicles,
                                )
                            }.getOrNull()
                        }
                        exportingPdf = false
                        if (file != null) {
                            GeistPdfExporter.sharePdfFile(
                                context = context,
                                pdfFile = file,
                                chooserTitle = "Geist Command Center $selectedYear Annual Dossier",
                            )
                        } else {
                            Toast.makeText(context, "Could not generate Annual Dossier PDF.", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.weight(1.4f),
            )

            OutlinedButton(
                onClick = {
                    val summaryText = buildString {
                        appendLine("Geist Command Center — $selectedYear Annual Dossier")
                        appendLine("• CCMA Hours: ${dossier.workedHours}h worked + ${dossier.paidLeaveHours}h paid leave = ${dossier.totalCompensatedHours}h (${CommuteMath.formatUsd(dossier.estimatedAnnualGrossWagesUsd)})")
                        appendLine("• Clinics Covered: ${dossier.distinctClinicsCoveredCount} of 51 (${dossier.shiftsCompletedCount} shifts · Top: ${dossier.topClinicLabel})")
                        appendLine("• Work Mileage ($0.76/mi): ${dossier.reimbursableWorkMiles} reimb mi (${CommuteMath.formatUsd(dossier.workMileagePayoutUsd)}) / ${dossier.actualWorkCarMiles} car mi")
                        appendLine("• IRS Scouting Volunteer Mileage ($0.14/mi): ${dossier.scoutingVolunteerMiles} mi across ${dossier.scoutingTaxTripCount} trips = ${CommuteMath.formatUsd(dossier.scoutingCharitableDeductionUsd)}")
                        appendLine("• Scouting & Family: ${dossier.blueCardsCompletedCount} Completed Blue Cards, ${dossier.meritBadgeSessionsCount} MB sessions, ${dossier.commissionerTouchpointsCount} Frontier UC logs, ${dossier.seasonGamesLoggedCount} season games")
                        append("• Anchor Reflections: ${dossier.anchorEntriesCount} entries (Best streak: ${dossier.bestAnchorStreakDays}d)")
                    }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Annual Dossier $selectedYear", summaryText))
                    Toast.makeText(context, "Copied $selectedYear text summary!", Toast.LENGTH_SHORT).show()
                },
                shape = CircleShape,
                modifier = Modifier.weight(0.7f).height(48.dp),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 7. WAVE 10.7 — CLINIC-FLOOR & TRAIL STEP LOG + 60s MERIT BADGE FITNESS TIMER
// ============================================================================

@Composable
fun ClinicTrailStepAndFitnessTimerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val todayIso = remember { LocalDate.now().toString() }

    val stepEntries = remember(state.settings[WellnessAndFitnessTimerEngine.SETTINGS_KEY_STEPS_JSON]) {
        WellnessAndFitnessTimerEngine.parseStepEntries(state.settings[WellnessAndFitnessTimerEngine.SETTINGS_KEY_STEPS_JSON])
    }
    val todaySteps = remember(stepEntries, todayIso) {
        stepEntries.filter { it.dateIso == todayIso }.sumOf { it.steps }
    }
    val weekStartIso = remember { LocalDate.now().minusDays(6).toString() }
    val sevenDaySteps = remember(stepEntries, weekStartIso, todayIso) {
        stepEntries.filter { it.dateIso in weekStartIso..todayIso }.sumOf { it.steps }
    }

    var subMode by remember { mutableStateOf("steps") } // steps | benchmark
    var stepsInput by remember { mutableStateOf("") }
    var stepTag by remember { mutableStateOf("Clinic Floor") }

    // Scouting Personal Fitness / Athletics 60-Second Benchmark Timer state
    var selectedPresetId by remember { mutableStateOf(WellnessAndFitnessTimerEngine.BENCHMARK_PRESETS.first().id) }
    val activePreset = remember(selectedPresetId) {
        WellnessAndFitnessTimerEngine.BENCHMARK_PRESETS.firstOrNull { it.id == selectedPresetId }
            ?: WellnessAndFitnessTimerEngine.BENCHMARK_PRESETS.first()
    }
    var timerRunning by remember { mutableStateOf(false) }
    var secondsValue by remember(selectedPresetId) { mutableIntStateOf(activePreset.countdownSeconds) }
    var repCount by remember(selectedPresetId) { mutableIntStateOf(0) }

    LaunchedEffect(timerRunning, selectedPresetId) {
        while (timerRunning) {
            delay(1000L)
            if (activePreset.countdownSeconds > 0) {
                if (secondsValue > 1) {
                    secondsValue -= 1
                } else {
                    secondsValue = 0
                    timerRunning = false
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
            } else {
                secondsValue += 1
            }
        }
    }

    CollapsibleBentoCard(
        title = "Clinic-Floor & Trail Steps + Fitness Timer",
        subtitle = "Daily movement miles + Scouting Personal Fitness & Athletics 60s benchmark timer",
        badgeText = if (todaySteps > 0) "${String.format(Locale.US, "%,d", todaySteps)} steps" else "60s Timer",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf(
                "steps" to "Clinic & Trail Steps",
                "benchmark" to "60s MB Fitness Timer",
            ),
            selected = subMode,
            onSelect = { subMode = it },
        )

        if (subMode == "steps") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TonalListTile(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text("TODAY'S STEPS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = String.format(Locale.US, "%,d", todaySteps),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "~${String.format(Locale.US, "%.2f", WellnessAndFitnessTimerEngine.stepsToMiles(todaySteps))} mi walked",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("LAST 7 DAYS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = String.format(Locale.US, "%,d", sevenDaySteps),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "~${String.format(Locale.US, "%.1f", WellnessAndFitnessTimerEngine.stepsToMiles(sevenDaySteps))} mi total",
                        style = MaterialTheme.typography.labelSmall,
                        color = Wave10Emerald,
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("Clinic Floor", "Scout Trail", "Daily Total").forEach { tag ->
                    FilterChip(
                        selected = stepTag == tag,
                        onClick = { stepTag = tag },
                        label = { Text(tag, fontWeight = FontWeight.Bold) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = stepsInput,
                    onValueChange = { stepsInput = it },
                    label = "Steps (from Pixel Watch / Fitbit)",
                    modifier = Modifier.weight(1.3f),
                )
                ExpressivePrimaryButton(
                    text = "Log",
                    icon = Icons.Default.DirectionsWalk,
                    onClick = {
                        val parsed = stepsInput.trim().replace(",", "").toIntOrNull() ?: 0
                        if (parsed <= 0) {
                            Toast.makeText(context, "Enter step count > 0", Toast.LENGTH_SHORT).show()
                            return@ExpressivePrimaryButton
                        }
                        val next = listOf(
                            DailyStepEntry(
                                id = UUID.randomUUID().toString(),
                                dateIso = todayIso,
                                steps = parsed,
                                contextTag = stepTag,
                            )
                        ) + stepEntries
                        viewModel.saveSetting(
                            WellnessAndFitnessTimerEngine.SETTINGS_KEY_STEPS_JSON,
                            WellnessAndFitnessTimerEngine.encodeStepEntries(next),
                        )
                        stepsInput = ""
                        Toast.makeText(context, "Logged $parsed steps ($stepTag)!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(0.7f),
                )
            }

            if (stepEntries.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    stepEntries.take(5).forEach { e ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    StatusCapsule(text = e.contextTag)
                                    Text(
                                        text = "${e.dateIso} · ${String.format(Locale.US, "%,d", e.steps)} (${WellnessAndFitnessTimerEngine.stepsToMiles(e.steps)} mi)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val next = stepEntries.filterNot { it.id == e.id }
                                        viewModel.saveSetting(
                                            WellnessAndFitnessTimerEngine.SETTINGS_KEY_STEPS_JSON,
                                            WellnessAndFitnessTimerEngine.encodeStepEntries(next),
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Step Log", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // 60-Second Merit Badge Personal Fitness & Athletics Benchmark Timer + Rep Counter
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WellnessAndFitnessTimerEngine.BENCHMARK_PRESETS.forEach { p ->
                    FilterChip(
                        selected = p.id == activePreset.id,
                        onClick = {
                            timerRunning = false
                            selectedPresetId = p.id
                            secondsValue = p.countdownSeconds
                            repCount = 0
                        },
                        label = { Text(p.title, fontWeight = FontWeight.Bold) },
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Forest800,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${activePreset.title} · ${activePreset.badgeName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )

                    val mm = secondsValue / 60
                    val ss = secondsValue % 60
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", mm, ss),
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = if (activePreset.countdownSeconds > 0) "COUNTDOWN" else "STOPWATCH",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E6DC),
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$repCount",
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = Gold400,
                            )
                            Text(
                                text = activePreset.unitLabel.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E6DC),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                if (!timerRunning && activePreset.countdownSeconds > 0 && secondsValue == 0) {
                                    secondsValue = activePreset.countdownSeconds
                                }
                                timerRunning = !timerRunning
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerRunning) Color(0xFFE05D44) else Gold500,
                                contentColor = if (timerRunning) Color.White else Color(0xFF14221B),
                            ),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(
                                if (timerRunning) Icons.Default.Timer else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(if (timerRunning) "Pause" else "Start", fontWeight = FontWeight.ExtraBold)
                        }

                        Button(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                repCount += 1
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Wave10Emerald,
                                contentColor = Color(0xFF06281E),
                            ),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Text("+1 ${activePreset.unitLabel.removeSuffix("s")}", fontWeight = FontWeight.ExtraBold)
                        }

                        OutlinedButton(
                            onClick = {
                                timerRunning = false
                                secondsValue = activePreset.countdownSeconds
                                repCount = 0
                            },
                            shape = CircleShape,
                            modifier = Modifier.height(46.dp),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Timer", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
