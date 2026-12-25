package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.AdaptiveCommandDeckEngine
import com.geist.commandcenter.data.AskCommandCenterAndAnalyticsEngine
import com.geist.commandcenter.data.BiweeklyPayAuditEngine
import com.geist.commandcenter.data.CommandDeckFocusMode
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CubAdventuresAndEagle512728Engine
import com.geist.commandcenter.data.KiaFuelFillUpEntry
import com.geist.commandcenter.data.KiaGloveboxAndFuelEngine
import com.geist.commandcenter.data.NetPayAndExpensePacketEngine
import com.geist.commandcenter.data.ScoutbookPlusYouthEngine
import com.geist.commandcenter.data.SnapshotAndSelectiveShareEngine
import com.geist.commandcenter.data.ThreeInOneOcrParserEngine
import com.geist.commandcenter.data.TollOrParkingExpense
import com.geist.commandcenter.ocr.DeviceOcrEngine
import com.geist.commandcenter.ui.GeistTab
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private val V4Emerald = Color(0xFF2EA87E)

// ============================================================================
// PILLARS 1 & 7: v4.0 ADAPTIVE COMMAND DECK + "ASK COMMAND CENTER" INSTANT BAR
// ============================================================================

@Composable
fun V4AdaptiveCommandDeckAndAskCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onNavigateTab: (GeistTab) -> Unit,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val configuredMode = state.settings[AdaptiveCommandDeckEngine.SETTINGS_KEY_MODE] ?: "AUTO"
    val hasActivePunch = remember(state.timeEntries) { state.timeEntries.any { it.isActive } }
    val hasShiftToday = remember(state.shifts, todayIso) { state.shifts.any { it.dateIso == todayIso } }

    val effectiveMode = remember(configuredMode, hasActivePunch, hasShiftToday) {
        AdaptiveCommandDeckEngine.resolveEffectiveMode(
            configuredMode = configuredMode,
            hasActivePunch = hasActivePunch,
            hasShiftToday = hasShiftToday,
        )
    }

    var query by remember { mutableStateOf("") }
    val answers = remember(query, state.clinics, state.shifts, state.timeEntries, state.vehicles, state.clinicPlaybooks, state.settings) {
        AskCommandCenterAndAnalyticsEngine.answerQuery(
            rawQuery = query,
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            vehicles = state.vehicles,
            playbooks = state.clinicPlaybooks,
            settings = state.settings,
        )
    }

    BentoCard {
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
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Gold500, modifier = Modifier.size(20.dp))
                Column {
                    Text(
                        text = "Geist Command Deck 4.0 · ${effectiveMode.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = effectiveMode.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(text = "v4.0", containerColor = Forest800, contentColor = Gold400)
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CommandDeckFocusMode.entries.forEach { mode ->
                FilterChip(
                    selected = configuredMode == mode.id,
                    onClick = { viewModel.saveSetting(AdaptiveCommandDeckEngine.SETTINGS_KEY_MODE, mode.id) },
                    label = { Text(mode.label, fontWeight = FontWeight.Bold) },
                )
            }
        }

        ModernTextField(
            value = query,
            onValueChange = { query = it },
            label = "Ask Command Center (e.g. 'pay', 'aubree', 'chase', 'lancaster', 'kia', 'tax')",
            modifier = Modifier.fillMaxWidth(),
        )

        if (answers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                answers.forEach { ans ->
                    TonalListTile(
                        onClick = {
                            val tab = when (ans.targetTab) {
                                "CLOCK", "WORK" -> GeistTab.WORK
                                "DRIVING" -> GeistTab.DRIVING
                                "COMMUTE" -> if (ans.headline.contains("Kia", ignoreCase = true) || ans.headline.contains("Oil", ignoreCase = true)) {
                                    GeistTab.DRIVING
                                } else {
                                    GeistTab.WORK
                                }
                                "SCOUTING" -> GeistTab.SCOUTING
                                "FAMILY" -> if (ans.headline.contains("Eagle", ignoreCase = true) || ans.headline.contains("Scout", ignoreCase = true) || ans.headline.contains("Aubree", ignoreCase = true) || ans.headline.contains("Chase", ignoreCase = true)) {
                                    GeistTab.SCOUTING
                                } else {
                                    GeistTab.FAMILY
                                }
                                "JOURNAL" -> GeistTab.JOURNAL
                                else -> GeistTab.RHYTHM
                            }
                            onNavigateTab(tab)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(ans.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                if (ans.detail.isNotBlank()) {
                                    Text(ans.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusCapsule(text = "${ans.targetBadge} ->", containerColor = Gold500, contentColor = Color(0xFF14221B))
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// PILLAR 2: 3-IN-1 ON-DEVICE CAMERA OCR SCANNER (SCHEDULE, SCOUTBOOK, RECEIPTS)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreeInOneCameraOcrScannerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultMode: String = "schedule",
    initiallyExpanded: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var scanMode by remember(defaultMode) { mutableStateOf(defaultMode.lowercase(Locale.US)) } // schedule | scoutbook | receipt
    var targetScout by remember { mutableStateOf("aubree") }
    var rawOcrText by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }

    val activeVehicleId = state.settings["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            scanning = true
            scope.launch {
                DeviceOcrEngine.recognizeBitmap(bitmap).fold(
                    onSuccess = { text ->
                        rawOcrText = text
                        scanning = false
                    },
                    onFailure = { err ->
                        scanning = false
                        Toast.makeText(context, err.message ?: "OCR scan failed.", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    val galleryImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scanning = true
            scope.launch {
                DeviceOcrEngine.recognizeUri(context, uri).fold(
                    onSuccess = { text ->
                        rawOcrText = text
                        scanning = false
                    },
                    onFailure = { err ->
                        scanning = false
                        Toast.makeText(context, err.message ?: "OCR scan failed.", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    CollapsibleBentoCard(
        title = "3-in-1 Camera & Photo OCR Scanner",
        subtitle = "100% on-device ML Kit: snap Work Schedule, Blue Card / Scoutbook, or Gas / Toll Receipt",
        badgeText = "Offline OCR",
        initiallyExpanded = initiallyExpanded,
    ) {
        SegmentedPillRow(
            options = listOf(
                "schedule" to "Work Schedule",
                "scoutbook" to "Blue Card / Scout",
                "receipt" to "Gas / Toll Receipt",
            ),
            selected = scanMode,
            onSelect = { scanMode = it },
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { runCatching { cameraPreviewLauncher.launch(null) } },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF14221B)),
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (scanning) "Reading..." else "Snap w/ Pixel Camera", fontWeight = FontWeight.ExtraBold)
            }

            OutlinedButton(
                onClick = { galleryImageLauncher.launch("image/*") },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Pick Screenshot", fontWeight = FontWeight.Bold)
            }

            if (rawOcrText.isNotBlank()) {
                TextButton(onClick = { rawOcrText = "" }) { Text("Clear") }
            }
        }

        ModernTextField(
            value = rawOcrText,
            onValueChange = { rawOcrText = it },
            label = when (scanMode) {
                "schedule" -> "Scanned or pasted schedule (e.g. 12/28 Lancaster 8:00-4:30)"
                "scoutbook" -> "Scanned Blue Card or Scoutbook printout lines"
                else -> "Scanned gas pump, PA Turnpike / E-ZPass, or parking receipt text"
            },
            singleLine = false,
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        if (rawOcrText.isNotBlank()) {
            when (scanMode) {
                "schedule" -> {
                    val candidates = remember(rawOcrText, state.clinics) {
                        ThreeInOneOcrParserEngine.parseWorkScheduleOcr(rawOcrText, state.clinics)
                    }
                    if (candidates.isEmpty()) {
                        Text(
                            text = "Tip: include date + Dermatology Partners office name on each line (e.g. '12/29 Lancaster 8:00-4:30').",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            candidates.forEach { cand ->
                                TonalListTile {
                                    Text(
                                        text = "${cand.dateIso} · ${cand.clinicName} (${cand.startTime24}–${cand.endTime24})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                        ExpressivePrimaryButton(
                            text = "Batch-Create ${candidates.size} Scanned Shift${if (candidates.size == 1) "" else "s"}",
                            icon = Icons.Default.CheckCircle,
                            onClick = {
                                candidates.forEach { cand ->
                                    val clinic = clinicMap[cand.clinicId] ?: return@forEach
                                    viewModel.logClinicShift(
                                        dateIso = cand.dateIso,
                                        clinic = clinic,
                                        startTime = cand.startTime24,
                                        endTime = cand.endTime24,
                                        bufferMinutes = 15,
                                        vehicleId = activeVehicleId,
                                        applyImmediately = false,
                                        notes = "Imported via Camera/Screenshot OCR",
                                    )
                                }
                                Toast.makeText(context, "Added ${candidates.size} shifts + Leave-By calculations!", Toast.LENGTH_SHORT).show()
                                rawOcrText = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                "scoutbook" -> {
                    SegmentedPillRow(
                        options = listOf("aubree" to "Import to Aubree", "chase" to "Import to Chase"),
                        selected = targetScout,
                        onSelect = { targetScout = it },
                    )
                    ExpressivePrimaryButton(
                        text = "Import Scanned Advancement into ${if (targetScout == "aubree") "Aubree" else "Chase"}'s Scoutbook & Eagle Readiness",
                        icon = Icons.Default.Verified,
                        onClick = {
                            val sbKey = ScoutbookPlusYouthEngine.settingsKeyFor(targetScout)
                            val existing = ScoutbookPlusYouthEngine.parseProfileJson(state.settings[sbKey], targetScout)
                            val (merged, count) = ScoutbookPlusYouthEngine.importFromScoutbookCsvOrText(existing, rawOcrText)
                            viewModel.saveSetting(sbKey, ScoutbookPlusYouthEngine.encodeProfileJson(merged))
                            Toast.makeText(context, "Imported $count item(s) & synced Path to Eagle Readiness!", Toast.LENGTH_SHORT).show()
                            rawOcrText = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                else -> {
                    val parsed = remember(rawOcrText) { ThreeInOneOcrParserEngine.parseReceiptOcr(rawOcrText) }
                    TonalListTile {
                        Text(
                            text = "${parsed.kind} · ${parsed.dateIso} · ${CommuteMath.formatUsd(parsed.totalAmountUsd)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = listOfNotNull(
                                parsed.merchantOrSummary,
                                parsed.gallons.takeIf { it > 0.0 }?.let { "${it} gal" },
                                parsed.odometer.takeIf { it > 0 }?.let { "Odo $it" },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressivePrimaryButton(
                            text = "Save as Toll/Parking",
                            icon = Icons.Default.Save,
                            onClick = {
                                val list = NetPayAndExpensePacketEngine.parseTolls(state.settings[NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON])
                                val next = listOf(
                                    TollOrParkingExpense(
                                        id = UUID.randomUUID().toString(),
                                        dateIso = parsed.dateIso,
                                        category = "PA Turnpike / Parking",
                                        clinicId = "",
                                        amountUsd = parsed.totalAmountUsd.coerceAtLeast(0.01),
                                        notes = parsed.merchantOrSummary,
                                    )
                                ) + list
                                viewModel.saveSetting(
                                    NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON,
                                    NetPayAndExpensePacketEngine.encodeTolls(next),
                                )
                                Toast.makeText(context, "Added to Tolls & Parking Expense Claim!", Toast.LENGTH_SHORT).show()
                                rawOcrText = ""
                            },
                            modifier = Modifier.weight(1f),
                        )

                        OutlinedButton(
                            onClick = {
                                val fuels = KiaGloveboxAndFuelEngine.parseFuelLogs(state.settings[KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON])
                                val next = listOf(
                                    KiaFuelFillUpEntry(
                                        id = UUID.randomUUID().toString(),
                                        vehicleId = activeVehicleId,
                                        dateIso = parsed.dateIso,
                                        odometer = parsed.odometer,
                                        gallons = if (parsed.gallons > 0.0) parsed.gallons else 10.0,
                                        totalCostUsd = parsed.totalAmountUsd,
                                        stationNote = parsed.merchantOrSummary,
                                    )
                                ) + fuels
                                viewModel.saveSetting(
                                    KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON,
                                    KiaGloveboxAndFuelEngine.encodeFuelLogs(next),
                                )
                                Toast.makeText(context, "Logged into Kia Soul Fuel & MPG Logbook!", Toast.LENGTH_SHORT).show()
                                rawOcrText = ""
                            },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Text("Save as Kia Gas", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// PILLAR 3: CUB SCOUT ADVENTURES + EAGLE FORM 512-728 CHRONOLOGICAL AUDITOR
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CubScoutAdventuresAndEagle512728Card(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultScoutKey: String = "aubree",
) {
    val todayIso = remember { LocalDate.now().toString() }
    var scoutKey by remember(defaultScoutKey) { mutableStateOf(defaultScoutKey) }
    var subView by remember(defaultScoutKey) {
        mutableStateOf(if (defaultScoutKey == "chase") "cub" else "eagle512")
    }
    var selectedCubRankId by remember { mutableStateOf("aol") }

    val cubKey = remember(scoutKey) { CubAdventuresAndEagle512728Engine.cubSettingsKeyFor(scoutKey) }
    val cubState = remember(state.settings[cubKey]) {
        CubAdventuresAndEagle512728Engine.parseCubHistory(state.settings[cubKey])
    }

    val sbKey = remember(scoutKey) { ScoutbookPlusYouthEngine.settingsKeyFor(scoutKey) }
    val binderKey = remember(scoutKey) { com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.binderSettingKeyFor(scoutKey) }
    val audit512 = remember(state.settings[sbKey], state.settings[binderKey], scoutKey) {
        CubAdventuresAndEagle512728Engine.auditEagleApplication512728(scoutKey, state.settings)
    }

    CollapsibleBentoCard(
        title = "Eagle Form 512-728 Auditor & Cub Scout History",
        subtitle = "${audit512.scoutName}: ${audit512.readyForEbOrPercent}% Form 512-728 Verified · Continuous Lion -> Eagle Timeline",
        badgeText = if (audit512.warningCount > 0) "${audit512.warningCount} Check" else "${audit512.readyForEbOrPercent}% Ready",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf("aubree" to "⚜️ Aubree", "chase" to "⚜️ Chase"),
            selected = scoutKey,
            onSelect = { scoutKey = it },
        )

        SegmentedPillRow(
            options = listOf(
                "eagle512" to "Eagle Form 512-728 Audit",
                "cub" to "Cub Scout Adventures (${cubState.completedAdventures.size})",
            ),
            selected = subView,
            onSelect = { subView = it },
        )

        if (subView == "eagle512") {
            LinearProgressIndicator(
                progress = { (audit512.readyForEbOrPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                color = if (audit512.warningCount > 0) Gold500 else V4Emerald,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                audit512.checks.forEach { chk ->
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
                                Icon(
                                    imageVector = when (chk.status) {
                                        "VERIFIED" -> Icons.Default.CheckCircle
                                        "WARNING" -> Icons.Default.Warning
                                        else -> Icons.Default.Verified
                                    },
                                    contentDescription = null,
                                    tint = when (chk.status) {
                                        "VERIFIED" -> V4Emerald
                                        "WARNING" -> Color(0xFFE05D44)
                                        else -> Gold500
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(chk.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    Text(chk.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusCapsule(text = chk.status)
                        }
                    }
                }
            }
        } else {
            // Cub Scout Lion -> Tiger -> Wolf -> Bear -> Webelos -> Arrow of Light
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CubAdventuresAndEagle512728Engine.CUB_RANKS.forEach { r ->
                    val rankDone = cubState.earnedRankDates.containsKey(r.rankId)
                    FilterChip(
                        selected = selectedCubRankId == r.rankId,
                        onClick = { selectedCubRankId = r.rankId },
                        label = { Text("${r.emoji} ${r.rankName}${if (rankDone) " ✓" else ""}", fontWeight = FontWeight.Bold) },
                    )
                }
            }

            val activeCub = CubAdventuresAndEagle512728Engine.CUB_RANKS.firstOrNull { it.rankId == selectedCubRankId }
                ?: CubAdventuresAndEagle512728Engine.CUB_RANKS.last()
            val earnedDate = cubState.earnedRankDates[activeCub.rankId].orEmpty()

            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${activeCub.emoji} ${activeCub.rankName} Rank (${activeCub.gradeLabel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = if (earnedDate.isNotBlank()) "Earned $earnedDate" else "Not marked earned yet",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (earnedDate.isNotBlank()) V4Emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = {
                            val nextMap = cubState.earnedRankDates.toMutableMap()
                            if (nextMap.containsKey(activeCub.rankId)) nextMap.remove(activeCub.rankId)
                            else nextMap[activeCub.rankId] = todayIso
                            viewModel.saveSetting(
                                cubKey,
                                CubAdventuresAndEagle512728Engine.encodeCubHistory(cubState.copy(earnedRankDates = nextMap)),
                            )
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (earnedDate.isNotBlank()) V4Emerald else Forest800,
                            contentColor = if (earnedDate.isNotBlank()) Color(0xFF06281E) else Color.White,
                        ),
                    ) {
                        Text(if (earnedDate.isNotBlank()) "Earned ✓" else "Mark Rank Earned", fontWeight = FontWeight.Bold)
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeCub.coreAdventures.forEach { adv ->
                    val key = "${activeCub.rankId}:$adv"
                    val done = key in cubState.completedAdventures
                    FilterChip(
                        selected = done,
                        onClick = {
                            val nextAdv = if (done) cubState.completedAdventures - key else cubState.completedAdventures + key
                            viewModel.saveSetting(
                                cubKey,
                                CubAdventuresAndEagle512728Engine.encodeCubHistory(cubState.copy(completedAdventures = nextAdv)),
                            )
                        },
                        label = { Text(if (done) "✓ $adv" else "+ $adv") },
                    )
                }
            }
        }
    }
}

// ============================================================================
// PILLAR 4: NET TAKE-HOME PAYCHECK FORECASTER & TOLLS/PARKING EXPENSE PACKET
// ============================================================================

@Composable
fun NetPayForecasterAndExpensePacketCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    var periodIdx by remember { mutableIntStateOf(0) }
    var showDeductionEdit by remember { mutableStateOf(false) }

    val periods = remember(state.timeEntries, state.shifts, state.settings) {
        BiweeklyPayAuditEngine.evaluateCurrentAndPreviousPeriod(
            timeEntries = state.timeEntries,
            shifts = state.shifts,
            settings = state.settings,
        )
    }
    val activePeriod = periods.getOrElse(periodIdx) { periods.first() }
    val forecast = remember(activePeriod, state.settings) {
        NetPayAndExpensePacketEngine.forecastPeriod(activePeriod, state.settings)
    }
    val tollsAll = remember(state.settings[NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON]) {
        NetPayAndExpensePacketEngine.parseTolls(state.settings[NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON])
    }

    var taxPctDraft by remember(forecast.effectiveTaxWithholdingPct) {
        mutableStateOf(String.format(Locale.US, "%.1f", forecast.effectiveTaxWithholdingPct))
    }
    var preTaxDraft by remember(forecast.preTaxDeductionUsd) {
        mutableStateOf(if (forecast.preTaxDeductionUsd > 0.0) String.format(Locale.US, "%.2f", forecast.preTaxDeductionUsd) else "")
    }

    var tollDate by remember { mutableStateOf(todayIso) }
    var tollCat by remember { mutableStateOf("PA Turnpike / E-ZPass") }
    var tollAmount by remember { mutableStateOf("") }
    var tollNote by remember { mutableStateOf("") }

    CollapsibleBentoCard(
        title = "Net Take-Home Forecaster & Tolls/Expense Packet",
        subtitle = "Est. Net Direct Deposit + $0.76/mi & Turnpike/Parking portal-ready claim sheet",
        badgeText = CommuteMath.formatUsd(forecast.estimatedTotalCashInPocketUsd),
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = periods.mapIndexed { idx, p -> idx.toString() to p.periodLabel },
            selected = periodIdx.toString(),
            onSelect = { periodIdx = it.toIntOrNull() ?: 0 },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalListTile(
                modifier = Modifier.weight(1f).clickable { showDeductionEdit = !showDeductionEdit },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text("EST. NET PAYCHECK", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = CommuteMath.formatUsd(forecast.estimatedNetTakeHomeWagesUsd),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Gross ${CommuteMath.formatUsd(forecast.expectedGrossWagesUsd)} (-${forecast.effectiveTaxWithholdingPct}% tax · tap to tune)",
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("TOTAL EXPENSE CHECK", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = CommuteMath.formatUsd(forecast.totalExpenseCheckUsd),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = V4Emerald,
                )
                Text(
                    text = "${CommuteMath.formatUsd(forecast.mileageReimbursementUsd)} mi + ${CommuteMath.formatUsd(forecast.tollsAndParkingUsd)} tolls",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        if (showDeductionEdit) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ModernTextField(value = taxPctDraft, onValueChange = { taxPctDraft = it }, label = "Withholding %", modifier = Modifier.weight(1f))
                ModernTextField(value = preTaxDraft, onValueChange = { preTaxDraft = it }, label = "Pre-Tax $/Pay (401k/Ins)", modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        viewModel.saveSetting(NetPayAndExpensePacketEngine.SETTINGS_KEY_WITHHOLDING_PCT, (taxPctDraft.toDoubleOrNull() ?: 21.5).toString())
                        viewModel.saveSetting(NetPayAndExpensePacketEngine.SETTINGS_KEY_PRETAX_DEDUCT_USD, (preTaxDraft.toDoubleOrNull() ?: 0.0).toString())
                        showDeductionEdit = false
                    },
                    shape = CircleShape,
                ) { Text("Save") }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Add PA Turnpike / E-ZPass Toll or Clinic Parking Receipt:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = tollDate, onValueChange = { tollDate = it }, label = "Date", modifier = Modifier.weight(0.95f))
            ModernTextField(value = tollAmount, onValueChange = { tollAmount = it }, label = "$ Amount", modifier = Modifier.weight(0.7f))
            ModernTextField(value = tollNote, onValueChange = { tollNote = it }, label = "Turnpike / Garage Note", modifier = Modifier.weight(1.35f))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val amt = tollAmount.trim().replace("$", "").toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) return@Button
                    val rec = TollOrParkingExpense(
                        id = UUID.randomUUID().toString(),
                        dateIso = tollDate.trim().ifBlank { todayIso },
                        category = tollCat,
                        clinicId = "",
                        amountUsd = amt,
                        notes = tollNote.trim(),
                    )
                    viewModel.saveSetting(
                        NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON,
                        NetPayAndExpensePacketEngine.encodeTolls(listOf(rec) + tollsAll),
                    )
                    tollAmount = ""
                    tollNote = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Toll/Parking", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    val packet = NetPayAndExpensePacketEngine.buildExpensePortalPacketText(
                        forecast = forecast,
                        shifts = state.shifts,
                        clinics = state.clinics,
                        settings = state.settings,
                    )
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Expense Claim Packet", packet))
                    Toast.makeText(context, "Copied Portal-Ready Expense Claim Packet!", Toast.LENGTH_SHORT).show()
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy Portal Packet", fontWeight = FontWeight.Bold)
            }
        }

        if (tollsAll.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tollsAll.take(4).forEach { t ->
                    TonalListTile {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${t.dateIso} · ${t.notes.ifBlank { t.category }} — ${CommuteMath.formatUsd(t.amountUsd)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    viewModel.saveSetting(
                                        NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON,
                                        NetPayAndExpensePacketEngine.encodeTolls(tollsAll.filterNot { it.id == t.id }),
                                    )
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Toll", modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// PILLAR 5: DUAL-KIA SOUL DIGITAL GLOVEBOX & FUEL / REAL MPG LOGBOOK
// ============================================================================

@Composable
fun DualKiaGloveboxAndFuelMpgCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val activeVehicleId = state.settings["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }
    var selectedVehicleId by remember(activeVehicleId) { mutableStateOf(activeVehicleId) }
    var subTab by remember { mutableStateOf("fuel") } // fuel | glovebox

    val activeVeh = state.vehicles.firstOrNull { it.id == selectedVehicleId } ?: state.vehicles.firstOrNull()
    val fuelEntries = remember(state.settings[KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON]) {
        KiaGloveboxAndFuelEngine.parseFuelLogs(state.settings[KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON])
    }
    val mpgAnalytics = remember(fuelEntries, selectedVehicleId) {
        KiaGloveboxAndFuelEngine.computeMpgAnalytics(fuelEntries, selectedVehicleId)
    }

    val gloveKey = remember(selectedVehicleId) { KiaGloveboxAndFuelEngine.gloveboxKeyFor(selectedVehicleId) }
    val gloveSpec = remember(state.settings[gloveKey], selectedVehicleId) {
        KiaGloveboxAndFuelEngine.parseGlovebox(state.settings[gloveKey], selectedVehicleId)
    }

    var odoInput by remember(activeVeh?.odometer) { mutableStateOf(activeVeh?.odometer?.takeIf { it > 0 }?.toString() ?: "") }
    var galInput by remember { mutableStateOf("") }
    var costInput by remember { mutableStateOf("") }

    var vinDraft by remember(gloveSpec) { mutableStateOf(gloveSpec.vin) }
    var plateDraft by remember(gloveSpec) { mutableStateOf(gloveSpec.licensePlate) }
    var oilSpecDraft by remember(gloveSpec) { mutableStateOf(gloveSpec.oilViscosity) }
    var tirePsiDraft by remember(gloveSpec) { mutableStateOf(gloveSpec.tirePressurePsi) }
    var regDueDraft by remember(gloveSpec) { mutableStateOf(gloveSpec.registrationDueIso) }
    var insDraft by remember(gloveSpec) { mutableStateOf(gloveSpec.insuranceNote) }

    CollapsibleBentoCard(
        title = "Kia Soul Digital Glovebox & Real MPG Logbook",
        subtitle = "${activeVeh?.name ?: "Kia Soul"}: ${if (mpgAnalytics.measuredMpg > 0) "${mpgAnalytics.measuredMpg} MPG" else "Track real MPG"} · Net ${CommuteMath.formatUsd(mpgAnalytics.netProfitPerReimbMileUsd)}/reimb mi after gas",
        badgeText = if (mpgAnalytics.fillUpCount > 0) "${mpgAnalytics.fillUpCount} Fills" else "Glovebox",
        initiallyExpanded = false,
    ) {
        if (state.vehicles.size >= 2) {
            SegmentedPillRow(
                options = state.vehicles.map { v ->
                    v.id to (if (v.name.contains("2023")) "2023 Kia Soul" else if (v.name.contains("2016")) "Alyssa's 2016 Soul" else v.name)
                },
                selected = selectedVehicleId,
                onSelect = { selectedVehicleId = it },
            )
        }

        SegmentedPillRow(
            options = listOf("fuel" to "Fuel & Real MPG", "glovebox" to "Digital Glovebox"),
            selected = subTab,
            onSelect = { subTab = it },
        )

        if (subTab == "fuel") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TonalListTile(modifier = Modifier.weight(1f), containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Text("MEASURED MPG", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (mpgAnalytics.measuredMpg > 0.0) "${mpgAnalytics.measuredMpg} MPG" else "Log 2+ fills",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text("Avg ${CommuteMath.formatUsd(mpgAnalytics.averagePricePerGallonUsd)}/gal", style = MaterialTheme.typography.labelSmall)
                }
                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("TRUE NET / REIMB MI", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = CommuteMath.formatUsd(mpgAnalytics.netProfitPerReimbMileUsd),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        color = V4Emerald,
                    )
                    Text("$0.76 - ${String.format(Locale.US, "$%.3f", mpgAnalytics.realFuelCostPerMileUsd)} gas/mi", style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(value = odoInput, onValueChange = { odoInput = it }, label = "Odometer", modifier = Modifier.weight(1f))
                ModernTextField(value = galInput, onValueChange = { galInput = it }, label = "Gallons", modifier = Modifier.weight(0.85f))
                ModernTextField(value = costInput, onValueChange = { costInput = it }, label = "Total $", modifier = Modifier.weight(0.85f))
            }

            ExpressivePrimaryButton(
                text = "Log Fill-Up",
                icon = Icons.Default.LocalGasStation,
                onClick = {
                    val gal = galInput.trim().toDoubleOrNull() ?: 0.0
                    val cost = costInput.trim().replace("$", "").toDoubleOrNull() ?: 0.0
                    if (gal <= 0.0 || cost <= 0.0) return@ExpressivePrimaryButton
                    val rec = KiaFuelFillUpEntry(
                        id = UUID.randomUUID().toString(),
                        vehicleId = selectedVehicleId,
                        dateIso = todayIso,
                        odometer = odoInput.trim().replace(",", "").toIntOrNull() ?: 0,
                        gallons = gal,
                        totalCostUsd = cost,
                    )
                    viewModel.saveSetting(
                        KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON,
                        KiaGloveboxAndFuelEngine.encodeFuelLogs(listOf(rec) + fuelEntries),
                    )
                    galInput = ""
                    costInput = ""
                    Toast.makeText(context, "Logged Kia fill-up!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
            )

            val scopedFuels = fuelEntries.filter { it.vehicleId == selectedVehicleId }
            if (scopedFuels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    scopedFuels.take(4).forEach { f ->
                        TonalListTile {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${f.dateIso} · ${f.gallons} gal · ${CommuteMath.formatUsd(f.totalCostUsd)}${if (f.odometer > 0) " · Odo ${f.odometer}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        viewModel.saveSetting(
                                            KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON,
                                            KiaGloveboxAndFuelEngine.encodeFuelLogs(fuelEntries.filterNot { it.id == f.id }),
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Fill-Up", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(value = vinDraft, onValueChange = { vinDraft = it }, label = "VIN", modifier = Modifier.weight(1.3f))
                ModernTextField(value = plateDraft, onValueChange = { plateDraft = it }, label = "PA Plate", modifier = Modifier.weight(0.7f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(value = oilSpecDraft, onValueChange = { oilSpecDraft = it }, label = "Oil Spec (0W-20)", modifier = Modifier.weight(1f))
                ModernTextField(value = tirePsiDraft, onValueChange = { tirePsiDraft = it }, label = "Tire PSI", modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(value = regDueDraft, onValueChange = { regDueDraft = it }, label = "PA Reg. Due (YYYY-MM-DD)", modifier = Modifier.weight(1f))
                ModernTextField(value = insDraft, onValueChange = { insDraft = it }, label = "Insurance Carrier / Policy #", modifier = Modifier.weight(1f))
            }
            ExpressivePrimaryButton(
                text = "Save ${activeVeh?.name ?: "Kia"} Glovebox Specs",
                icon = Icons.Default.DirectionsCar,
                onClick = {
                    val next = gloveSpec.copy(
                        vin = vinDraft,
                        licensePlate = plateDraft,
                        oilViscosity = oilSpecDraft,
                        tirePressurePsi = tirePsiDraft,
                        registrationDueIso = regDueDraft,
                        insuranceNote = insDraft,
                    )
                    viewModel.saveSetting(gloveKey, KiaGloveboxAndFuelEngine.encodeGlovebox(next))
                    Toast.makeText(context, "Saved Kia Soul Digital Glovebox!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ============================================================================
// PILLAR 6: TIME-MACHINE .GEISTBACKUP SNAPSHOTS & SELECTIVE KIDS SCOUTING BEAM
// ============================================================================

@Composable
fun TimeMachineSnapshotAndFamilyBeamCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }

    val saveFullBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportPortableBackupToUri(context, uri, familyOnly = false) { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.importPortableBackupFromUri(context, uri) { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    CollapsibleBentoCard(
        title = "Time-Machine .geistbackup & Family Selective Share",
        subtitle = "1-tap offline full restore snapshots + share ONLY Aubree & Chase Scoutbook/Eagle records",
        badgeText = "Vault 4.0",
        initiallyExpanded = false,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpressivePrimaryButton(
                text = "Save .geistbackup Snapshot",
                icon = Icons.Default.Save,
                onClick = { saveFullBackupLauncher.launch("GeistCommandCenter_${todayIso}_v4.geistbackup.json") },
                modifier = Modifier.weight(1.2f),
            )
            OutlinedButton(
                onClick = { restoreBackupLauncher.launch("*/*") },
                shape = CircleShape,
                modifier = Modifier.weight(0.8f).height(48.dp),
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Restore", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = {
                val packet = SnapshotAndSelectiveShareEngine.buildKidsScoutingSharePacketJson(state.settings)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Aubree & Chase Scoutbook + Eagle Readiness Packet")
                    putExtra(Intent.EXTRA_TEXT, packet)
                }
                runCatching {
                    context.startActivity(
                        Intent.createChooser(send, "Share Kids' Scouting Packet (No Private Vault Data)")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Share Kids' Scoutbook + Eagle Packet Only (Zero Private Vault Data)", fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================================
// PILLAR 7B: 51-CLINIC COVERAGE MAP & TRAVEL LEADERBOARD ANALYTICS
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Clinic51CoverageAnalyticsCard(
    state: GeistUiState,
) {
    val coverage = remember(state.clinics, state.shifts, state.timeEntries) {
        AskCommandCenterAndAnalyticsEngine.compute51ClinicCoverage(
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
        )
    }

    CollapsibleBentoCard(
        title = "51-Clinic Travel Coverage Wall",
        subtitle = "${coverage.coveredClinicsCount} of ${coverage.totalClinicsCount} Dermatology Partners offices visited (${coverage.coveragePercent}%)",
        badgeText = "${coverage.coveredClinicsCount}/${coverage.totalClinicsCount} Offices",
        initiallyExpanded = false,
    ) {
        LinearProgressIndicator(
            progress = { (coverage.coveragePercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
            color = V4Emerald,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
        )

        if (coverage.visitedClinicsWithCounts.isEmpty()) {
            Text(
                text = "Log clinic shifts or Time Clock punches to light up your 51-office Travel CCMA coverage wall!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text("Visited Offices Leaderboard:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                coverage.visitedClinicsWithCounts.forEach { (clinic, count) ->
                    StatusCapsule(
                        text = "✓ ${clinic.name} ($count)",
                        containerColor = Forest800,
                        contentColor = Gold400,
                    )
                }
            }
        }
    }
}
