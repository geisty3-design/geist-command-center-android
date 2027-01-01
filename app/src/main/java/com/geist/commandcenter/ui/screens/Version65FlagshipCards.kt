package com.geist.commandcenter.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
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
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine
import com.geist.commandcenter.data.CampoutWeatherTier
import com.geist.commandcenter.data.ClinicalGearWearItem
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DonnaCorridorErrand
import com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine
import com.geist.commandcenter.data.DualKiaPartsAndTorqueGloveboxEngine
import com.geist.commandcenter.data.KiaPartsGloveboxSpec
import com.geist.commandcenter.data.LatePhillyGameSleepGuardEngine
import com.geist.commandcenter.data.OutTheDoorMorningChecklistEngine
import com.geist.commandcenter.data.PhillySleepGuardPrefs
import com.geist.commandcenter.data.ScrubsAndSneakerWearTrackerEngine
import com.geist.commandcenter.data.WeatherTierCampoutPackingEngine
import com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private fun copyV65Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. 60-SECOND "OUT-THE-DOOR" CLINIC MORNING CHECKLIST CARD
// ============================================================================

@Composable
fun OutTheDoorMorningChecklistCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[OutTheDoorMorningChecklistEngine.SETTINGS_KEY]
    val bufferRaw = state.settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]

    val st = remember(rawJson) { OutTheDoorMorningChecklistEngine.parseState(rawJson) }
    val report = remember(todayIso, state.clinics, state.shifts, rawJson, bufferRaw) {
        OutTheDoorMorningChecklistEngine.evaluateChecklist(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            rawJson = rawJson,
            bufferProfileJson = bufferRaw,
        )
    }
    var customDraft by remember { mutableStateOf("") }

    fun saveChecklist(next: com.geist.commandcenter.data.OutTheDoorChecklistState) {
        viewModel.saveSetting(
            OutTheDoorMorningChecklistEngine.SETTINGS_KEY,
            OutTheDoorMorningChecklistEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "60-Second Out-the-Door Morning Check",
        subtitle = if (report.isScheduledWorkDay) {
            "${report.clinicName} (${if (report.isTravelFloatDay) "Travel Float + E-ZPass" else "Berks Local"}) · Leave 19508 by ${report.leaveBy12h}"
        } else {
            "Off-Clinic Flexible Morning · Auto-resets daily at midnight"
        },
        badgeText = if (report.isAllReady) "READY ✓" else "${report.readyCount}/${report.totalCount}",
        badgeContainerColor = if (report.isAllReady) Color(0xFF1F7A4C) else Gold500,
        badgeContentColor = if (report.isAllReady) Color.White else Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        LinearProgressIndicator(
            progress = {
                if (report.totalCount == 0) 0f else (report.readyCount.toFloat() / report.totalCount.toFloat()).coerceIn(0f, 1f)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = if (report.isAllReady) Color(0xFF1F7A4C) else Gold500,
        )

        report.items.forEach { row ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (row.checked) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { saveChecklist(OutTheDoorMorningChecklistEngine.toggleItem(st, todayIso, row.id)) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = row.checked,
                        onCheckedChange = { saveChecklist(OutTheDoorMorningChecklistEngine.toggleItem(st, todayIso, row.id)) },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (row.isTravelExtra) "🛣️ ${row.label}" else row.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = row.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (row.isCustom) {
                        IconButton(onClick = { saveChecklist(OutTheDoorMorningChecklistEngine.removeCustomItem(st, row.label)) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove item")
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
                value = customDraft,
                onValueChange = { customDraft = it },
                label = "Add custom morning item",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (customDraft.isNotBlank()) {
                        saveChecklist(OutTheDoorMorningChecklistEngine.addCustomItem(st, customDraft))
                        customDraft = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
            OutlinedButton(onClick = { saveChecklist(OutTheDoorMorningChecklistEngine.resetToday(st, todayIso)) }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset today")
            }
        }
    }
}

// ============================================================================
// 2. SCRUBS & CLINICAL SNEAKER 450-HOUR CUSHION WEAR TRACKER CARD
// ============================================================================

@Composable
fun ScrubsAndSneakerWearTrackerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[ScrubsAndSneakerWearTrackerEngine.SETTINGS_KEY]
    val items = remember(rawJson) { ScrubsAndSneakerWearTrackerEngine.parseItems(rawJson) }
    val evaluated = remember(items, state.timeEntries) {
        ScrubsAndSneakerWearTrackerEngine.evaluateGearWear(items, state.timeEntries)
    }

    var newLabel by remember { mutableStateOf("") }
    var newBrand by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("SNEAKERS") }

    fun saveGear(next: List<ClinicalGearWearItem>) {
        viewModel.saveSetting(
            ScrubsAndSneakerWearTrackerEngine.SETTINGS_KEY,
            ScrubsAndSneakerWearTrackerEngine.encodeItems(next),
        )
    }

    val primarySneaker = evaluated.firstOrNull { it.item.category == "SNEAKERS" && it.item.isPrimaryActive }
        ?: evaluated.firstOrNull()

    CollapsibleBentoCard(
        title = "Scrubs & Sneaker 450-Hr Cushion Tracker",
        subtitle = "Tracks real Dermatology clinic floor hours from your Time Clock punches against podiatry 450h midsole replacement",
        badgeText = primarySneaker?.let { "${it.totalFloorHours.toInt()}/${it.item.targetMaxHours.toInt()}h" } ?: "450h Cap",
        badgeContainerColor = if (evaluated.any { it.statusTier == "CUSHION_SPENT" || it.statusTier == "REPLACE_SOON" }) Color(0xFFB45309) else Forest800,
        badgeContentColor = Color.White,
        initiallyExpanded = false,
    ) {
        evaluated.forEach { ev ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${if (ev.item.category == "SNEAKERS") "👟" else "🩺"} ${ev.item.label}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${ev.item.brandOrColor} · Since ${ev.item.inServiceSinceIso}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = ev.statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    LinearProgressIndicator(
                        progress = { (ev.totalFloorHours / ev.item.targetMaxHours).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = when (ev.statusTier) {
                            "CUSHION_SPENT" -> MaterialTheme.colorScheme.error
                            "REPLACE_SOON" -> Color(0xFFD97706)
                            else -> Color(0xFF1F7A4C)
                        },
                    )

                    Text(
                        text = "Total: ${ev.totalFloorHours}h (${ev.loggedPunchHoursSinceStart}h auto-logged punches + ${ev.item.baselineHours}h baseline) · ${ev.remainingHours}h remaining",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = ev.item.isPrimaryActive,
                            onClick = {
                                saveGear(items.map { if (it.id == ev.item.id) it.copy(isPrimaryActive = !it.isPrimaryActive) else it })
                            },
                            label = { Text(if (ev.item.isPrimaryActive) "Active Rotation ✓" else "Paused / Trunk") },
                        )
                        OutlinedButton(
                            onClick = {
                                saveGear(items.map { if (it.id == ev.item.id) it.copy(baselineHours = (it.baselineHours + 8.0)) else it })
                            },
                        ) {
                            Text("+8h")
                        }
                        OutlinedButton(
                            onClick = {
                                saveGear(ScrubsAndSneakerWearTrackerEngine.rotateFreshPairReset(items, ev.item.id, todayIso))
                            },
                        ) {
                            Text("Fresh Pair 0h")
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = newCategory == "SNEAKERS",
                onClick = { newCategory = "SNEAKERS" },
                label = { Text("👟 Sneakers (450h)") },
            )
            FilterChip(
                selected = newCategory == "SCRUBS",
                onClick = { newCategory = "SCRUBS" },
                label = { Text("🩺 Scrub Set (600h)") },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = newLabel,
                onValueChange = { newLabel = it },
                label = "Pair / Scrub Set Label",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = newBrand,
                onValueChange = { newBrand = it },
                label = "Brand / Color",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (newLabel.isNotBlank()) {
                        val added = ClinicalGearWearItem(
                            id = "gear-${UUID.randomUUID().toString().take(6)}",
                            label = newLabel.trim(),
                            category = newCategory,
                            brandOrColor = newBrand.trim().ifBlank { "Clinic Floor Rotation" },
                            inServiceSinceIso = todayIso,
                            baselineHours = 0.0,
                            targetMaxHours = if (newCategory == "SCRUBS") 600.0 else 450.0,
                            isPrimaryActive = true,
                        )
                        saveGear(items + added)
                        newLabel = ""
                        newBrand = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add gear")
            }
        }
    }
}

// ============================================================================
// 3. WEATHER-TIERED CAMPOUT & KLONDIKE PACKING LIST GENERATOR CARD
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

@Composable
fun WeatherTierCampoutPackingCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[WeatherTierCampoutPackingEngine.SETTINGS_KEY]
    val st = remember(rawJson) { WeatherTierCampoutPackingEngine.parseState(rawJson) }
    val activeTier = remember(st.activeTierId) { CampoutWeatherTier.fromId(st.activeTierId) }
    val rows = remember(st) { WeatherTierCampoutPackingEngine.itemsForTier(st) }
    val checkedSet = remember(st.checkedKeysPipe) { st.checkedSet() }
    val packedCount = rows.count { it.first in checkedSet }

    var customGearDraft by remember { mutableStateOf("") }

    fun savePack(next: com.geist.commandcenter.data.CampoutPackingState) {
        viewModel.saveSetting(
            WeatherTierCampoutPackingEngine.SETTINGS_KEY,
            WeatherTierCampoutPackingEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "Weather-Tiered Campout & Klondike Packing",
        subtitle = "${activeTier.tempBandLabel} · Hawk Mountain Council #528 · Synced w/ Alyssa",
        badgeText = "$packedCount/${rows.size} Packed",
        badgeContainerColor = if (rows.isNotEmpty() && packedCount == rows.size) Color(0xFF1F7A4C) else Gold500,
        badgeContentColor = if (rows.isNotEmpty() && packedCount == rows.size) Color.White else Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CampoutWeatherTier.entries.forEach { tier ->
                FilterChip(
                    selected = st.activeTierId == tier.id,
                    onClick = { savePack(st.copy(activeTierId = tier.id)) },
                    label = { Text(tier.title) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeatherTierCampoutPackingEngine.PACKERS.forEach { (key, label) ->
                FilterChip(
                    selected = st.selectedScoutKey == key,
                    onClick = { savePack(st.copy(selectedScoutKey = key)) },
                    label = { Text(label) },
                )
            }
        }

        rows.forEach { (key, gearLabel) ->
            val isChecked = key in checkedSet
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { savePack(WeatherTierCampoutPackingEngine.toggleGearKey(st, key)) },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = { savePack(WeatherTierCampoutPackingEngine.toggleGearKey(st, key)) },
                    )
                    Text(
                        text = gearLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isChecked) FontWeight.Normal else FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = customGearDraft,
                onValueChange = { customGearDraft = it },
                label = "Add troop/personal gear item",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (customGearDraft.isNotBlank()) {
                        savePack(WeatherTierCampoutPackingEngine.addCustomGear(st, customGearDraft))
                        customGearDraft = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add gear")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val summary = buildString {
                        appendLine("${activeTier.title} Packing List (${st.selectedScoutKey.replaceFirstChar { it.uppercase() }})")
                        rows.forEach { (k, lbl) ->
                            appendLine("${if (k in checkedSet) "[x]" else "[ ]"} $lbl")
                        }
                    }
                    copyV65Clip(context, "Campout Packing List", summary)
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Copy List", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = { savePack(WeatherTierCampoutPackingEngine.resetActiveTierForAllPackers(st)) },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Reset Tier", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// ============================================================================
// 4. DUAL-KIA VIN, BULB, FILTER, WIPER & LUG-TORQUE GLOVEBOX SPEC SHEET CARD
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

@Composable
fun DualKiaPartsAndTorqueGloveboxCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[DualKiaPartsAndTorqueGloveboxEngine.SETTINGS_KEY]
    val specs = remember(rawJson) { DualKiaPartsAndTorqueGloveboxEngine.parseSpecs(rawJson) }
    var selectedVehicleId by remember { mutableStateOf("kia-2023") }
    val activeSpec = specs.firstOrNull { it.vehicleId == selectedVehicleId } ?: specs.first()

    var vinDraft by remember(activeSpec.vehicleId, activeSpec.vin) { mutableStateOf(activeSpec.vin) }
    var plateDraft by remember(activeSpec.vehicleId, activeSpec.paPlate) { mutableStateOf(activeSpec.paPlate) }
    var ezPassDraft by remember(activeSpec.vehicleId, activeSpec.ezPassTag) { mutableStateOf(activeSpec.ezPassTag) }
    var notesDraft by remember(activeSpec.vehicleId, activeSpec.customPartNotes) { mutableStateOf(activeSpec.customPartNotes) }

    fun saveUpdatedSpec(updated: KiaPartsGloveboxSpec) {
        val next = specs.map { if (it.vehicleId == updated.vehicleId) updated else it }
        viewModel.saveSetting(
            DualKiaPartsAndTorqueGloveboxEngine.SETTINGS_KEY,
            DualKiaPartsAndTorqueGloveboxEngine.encodeSpecs(next),
        )
    }

    CollapsibleBentoCard(
        title = "Dual-Kia Parts, Filter, Bulb & Torque Sheet",
        subtitle = "Auto-parts counter & driveway wrenching specs for 2023 & 2016 Kia Soul · Synced w/ Alyssa",
        badgeText = "79–94 ft-lbs",
        badgeContainerColor = Forest800,
        badgeContentColor = Color.White,
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            specs.forEach { sp ->
                FilterChip(
                    selected = sp.vehicleId == selectedVehicleId,
                    onClick = { selectedVehicleId = sp.vehicleId },
                    label = { Text(if (sp.vehicleId == "kia-2023") "🚗 2023 Kia Soul" else "🚙 2016 Kia Soul") },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(activeSpec.vehicleTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text("Engine: ${activeSpec.engineLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("🛢️ Oil: ${activeSpec.oilViscosityAndCapacity}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                Text("🔩 Oil Filter: ${activeSpec.oilFilterPart}", style = MaterialTheme.typography.bodySmall)
                Text("🌬️ Engine Air: ${activeSpec.engineAirFilterPart} · Cabin: ${activeSpec.cabinAirFilterPart}", style = MaterialTheme.typography.bodySmall)
                Text("🌧️ Wipers: ${activeSpec.wiperBladeSizes}", style = MaterialTheme.typography.bodySmall)
                Text("💡 Bulbs: ${activeSpec.bulbCodes}", style = MaterialTheme.typography.bodySmall)
                Text("🛞 Cold PSI: ${activeSpec.coldTirePsi}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("🔧 Wheel Lug Torque: ${activeSpec.wheelLugTorque}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModernTextField(
                value = vinDraft,
                onValueChange = { vinDraft = it },
                label = "VIN (17-char)",
                modifier = Modifier.weight(1.3f),
            )
            ModernTextField(
                value = plateDraft,
                onValueChange = { plateDraft = it },
                label = "PA Plate",
                modifier = Modifier.weight(0.9f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModernTextField(
                value = ezPassDraft,
                onValueChange = { ezPassDraft = it },
                label = "E-ZPass Transponder #",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = notesDraft,
                onValueChange = { notesDraft = it },
                label = "Parts / Wrench Notes",
                modifier = Modifier.weight(1.2f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    saveUpdatedSpec(
                        activeSpec.copy(
                            vin = vinDraft.trim().uppercase(Locale.US),
                            paPlate = plateDraft.trim().uppercase(Locale.US),
                            ezPassTag = ezPassDraft.trim(),
                            customPartNotes = notesDraft.trim(),
                        )
                    )
                    Toast.makeText(context, "Saved ${activeSpec.vehicleTitle} glovebox specs", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Save Specs")
            }
            OutlinedButton(
                onClick = {
                    copyV65Clip(
                        context,
                        "Kia Parts Spec Sheet",
                        DualKiaPartsAndTorqueGloveboxEngine.buildPartsCounterClipboardSummary(
                            activeSpec.copy(
                                vin = vinDraft.trim(),
                                paPlate = plateDraft.trim(),
                                ezPassTag = ezPassDraft.trim(),
                                customPartNotes = notesDraft.trim(),
                            )
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Copy for Counter")
            }
        }
    }
}

// ============================================================================
// 5. MOM (DONNA) ERRAND & CLINIC-CORRIDOR SHIFT BUNDLER CARD
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

@Composable
fun DonnaErrandAndShiftBundlerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY]
    val errands = remember(rawJson) { DonnaErrandAndShiftBundlerEngine.parseErrands(rawJson) }
    val bundled = remember(todayIso, errands, state.shifts, state.clinics) {
        DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
            todayIso = todayIso,
            errands = errands,
            shifts = state.shifts,
            clinics = state.clinics,
        )
    }

    var titleDraft by remember { mutableStateOf("") }
    var stopDraft by remember { mutableStateOf("") }
    var selectedCorridor by remember { mutableStateOf("US422_WEST_BERKS") }

    fun saveErrands(next: List<DonnaCorridorErrand>) {
        viewModel.saveSetting(
            DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY,
            DonnaErrandAndShiftBundlerEngine.encodeErrands(next),
        )
    }

    val openCount = errands.count { !it.completed }

    CollapsibleBentoCard(
        title = "Mom (Donna) Errand & Shift-Corridor Bundler",
        subtitle = "Pairs Mom's pharmacy, grocery & drop-offs with zero-detour Dermatology Partners shift corridors · Synced w/ Alyssa",
        badgeText = "$openCount Open",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        bundled.forEach { match ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Checkbox(
                                checked = match.errand.completed,
                                onCheckedChange = {
                                    saveErrands(errands.map { e -> if (e.id == match.errand.id) e.copy(completed = !e.completed) else e })
                                },
                            )
                            Column {
                                Text(
                                    text = match.errand.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "${match.errand.stopLocation} · ${match.corridorLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = { saveErrands(errands.filterNot { it.id == match.errand.id }) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Donna errand")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (match.isZeroDetourMatch) {
                                "🛣️ Zero-Detour Match: ${match.recommendedShiftDateIso} (${match.recommendedClinicName} · ~${match.estimatedPassBy12h})"
                            } else {
                                "📅 Bundle on next ${match.recommendedClinicName} (~${match.estimatedPassBy12h})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                copyV65Clip(
                                    context,
                                    "Text to Mom (Donna)",
                                    DonnaErrandAndShiftBundlerEngine.buildDonnaDropOffSmsDraft(match),
                                )
                            },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(" Text Mom ETA", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DonnaErrandAndShiftBundlerEngine.CORRIDOR_OPTIONS.forEach { (key, label) ->
                FilterChip(
                    selected = selectedCorridor == key,
                    onClick = { selectedCorridor = key },
                    label = { Text(label.substringBefore(" · ")) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = titleDraft,
                onValueChange = { titleDraft = it },
                label = "Mom (Donna) Errand / Rx",
                modifier = Modifier.weight(1.2f),
            )
            ModernTextField(
                value = stopDraft,
                onValueChange = { stopDraft = it },
                label = "Store / Pharmacy",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (titleDraft.isNotBlank()) {
                        val added = DonnaCorridorErrand(
                            id = "donna-${UUID.randomUUID().toString().take(6)}",
                            title = titleDraft.trim(),
                            stopLocation = stopDraft.trim().ifBlank { "On Corridor" },
                            corridorKey = selectedCorridor,
                            completed = false,
                        )
                        saveErrands(listOf(added) + errands)
                        titleDraft = ""
                        stopDraft = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Donna errand")
            }
        }
    }
}

// ============================================================================
// 6. LATE-NIGHT PHILLY GAME VS. TOMORROW'S LEAVE-BY SLEEP GUARD CARD
// ============================================================================

@Composable
fun LatePhillyGameSleepGuardCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawPrefs = state.settings[LatePhillyGameSleepGuardEngine.SETTINGS_KEY]
    val bufferRaw = state.settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]
    val prefs = remember(rawPrefs) { LatePhillyGameSleepGuardEngine.parsePrefs(rawPrefs) }

    val verdicts = remember(todayIso, state.phillyTeams, state.shifts, state.clinics, prefs, bufferRaw) {
        LatePhillyGameSleepGuardEngine.evaluateTonightGames(
            todayIso = todayIso,
            phillyTeams = state.phillyTeams,
            shifts = state.shifts,
            clinics = state.clinics,
            prefs = prefs,
            bufferProfileJson = bufferRaw,
        )
    }

    var customKickoff24 by remember(prefs.manualStartHhMm24) { mutableStateOf(prefs.manualStartHhMm24) }

    fun savePrefs(next: PhillySleepGuardPrefs) {
        viewModel.saveSetting(
            LatePhillyGameSleepGuardEngine.SETTINGS_KEY,
            LatePhillyGameSleepGuardEngine.encodePrefs(next),
        )
    }

    val topVerdict = verdicts.firstOrNull()

    CollapsibleBentoCard(
        title = "Late Philly Game vs. Tomorrow Leave-By Sleep Guard",
        subtitle = topVerdict?.let {
            "Tomorrow (${it.tomorrowDateIso}): ${it.tomorrowClinicName} · Leave ${it.tomorrowLeaveBy12h} · Lights Out ${it.idealLightsOut12h}"
        } ?: "Protects 7.5h sleep before early Dermatology Partners clinic shifts",
        badgeText = topVerdict?.idealLightsOut12h ?: "7.5h Guard",
        badgeContainerColor = Forest800,
        badgeContentColor = Color.White,
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Target Sleep (${String.format(Locale.US, "%.1f", prefs.targetSleepHours)}h) · Prep ${prefs.morningPrepMinutes}m",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { savePrefs(prefs.copy(targetSleepHours = (prefs.targetSleepHours - 0.5).coerceAtLeast(5.5))) }) {
                    Icon(Icons.Default.Remove, contentDescription = "Less sleep target")
                }
                Text("${String.format(Locale.US, "%.1f", prefs.targetSleepHours)}h", fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = { savePrefs(prefs.copy(targetSleepHours = (prefs.targetSleepHours + 0.5).coerceAtMost(9.0))) }) {
                    Icon(Icons.Default.Add, contentDescription = "More sleep target")
                }
            }
        }

        verdicts.forEach { v ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${v.teamName} (${v.league})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${v.gameStart12h} → ~${v.estGameEnd12h}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = v.verdictBadge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = v.coachingLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = customKickoff24,
                onValueChange = { customKickoff24 = it },
                label = "What-If Tonight Tip/Kickoff (e.g. 20:15 or 22:00)",
                modifier = Modifier.weight(1f),
            )
            Button(onClick = { savePrefs(prefs.copy(manualStartHhMm24 = customKickoff24.trim())) }) {
                Text("Test")
            }
        }
    }
}

// ============================================================================
// 7. ANDROID AUTO MIRROR (PHASE 3) — 4-CHANNEL HANDS-FREE AUDIO STUDIO &
//    STEERING-WHEEL MIC DRIVE-HOME VOICE INBOX CARD
// ============================================================================

@Composable
fun AndroidAutoPhase3AudioAndVoiceInboxCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawInbox = state.settings[AndroidAutoVoiceCaptureAndAudioDeckEngine.SETTINGS_KEY]
    val notes = remember(rawInbox) { AndroidAutoVoiceCaptureAndAudioDeckEngine.parseNotes(rawInbox) }

    val channels = remember(
        todayIso,
        state.clinics,
        state.shifts,
        state.timeEntries,
        state.vehicles,
        state.councilEvents,
        state.phillyTeams,
        state.settings,
    ) {
        AndroidAutoVoiceCaptureAndAudioDeckEngine.buildFourAudioChannels(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            vehicles = state.vehicles,
            councilEvents = state.councilEvents,
            phillyTeams = state.phillyTeams,
            settings = state.settings,
        )
    }

    var typedVoiceDraft by remember { mutableStateOf("") }

    fun saveNotes(next: List<com.geist.commandcenter.data.CarVoiceInboxNote>) {
        viewModel.saveSetting(
            AndroidAutoVoiceCaptureAndAudioDeckEngine.SETTINGS_KEY,
            AndroidAutoVoiceCaptureAndAudioDeckEngine.encodeNotes(next),
        )
    }

    fun appendTranscript(transcript: String, source: String) {
        val now12h = CommuteMath.formatTime12h(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
        val updated = AndroidAutoVoiceCaptureAndAudioDeckEngine.addVoiceNote(
            existing = notes,
            todayIso = todayIso,
            time12h = now12h,
            rawTranscript = transcript,
            sourceLabel = source,
        )
        saveNotes(updated)
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                appendTranscript(spoken, "Pixel Mic Dictation")
                Toast.makeText(context, "Saved to Drive-Home Voice Inbox", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val unpromotedCount = notes.count { !it.promoted }

    CollapsibleBentoCard(
        title = "2023 Kia Soul · Phase 3 Audio Studio & Voice Inbox",
        subtitle = "4 eyes-free car audio briefing channels + steering-wheel mic voice note capture (`MediaBrowserServiceCompat`)",
        badgeText = "$unpromotedCount Inbox",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "🎙️ Hands-Free Kia Steering-Wheel Voice Capture",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "On your 2023 Kia Soul steering wheel, press Voice and say \"Play capture pick up Mom's prescription at Exeter on Geist Command Center\" — it saves straight into this inbox and reads confirmation back over your Kia speakers!",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 4 Playable Car Audio Briefing Channels
        channels.forEach { ch ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.channelTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                        Text(ch.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { HopInCommuteManager.speakBriefing(context, ch.spokenScript) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak channel")
                    }
                }
            }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    runCatching {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak Drive-Home Errand or Note")
                        }
                        speechLauncher.launch(intent)
                    }.onFailure {
                        Toast.makeText(context, "Voice recognizer unavailable — use quick entry", Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Dictate")
            }
            ModernTextField(
                value = typedVoiceDraft,
                onValueChange = { typedVoiceDraft = it },
                label = "Or type quick drive-home note",
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    if (typedVoiceDraft.isNotBlank()) {
                        appendTranscript(typedVoiceDraft, "Quick Car Inbox")
                        typedVoiceDraft = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Save note")
            }
        }

        notes.take(8).forEach { note ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = note.transcript,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${note.category} · ${note.createdDateIso} ${note.createdTime12h} · ${note.sourceLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!note.promoted) {
                        OutlinedButton(
                            onClick = {
                                val lane = AndroidAutoVoiceCaptureAndAudioDeckEngine.familyLaneForCategory(note.category)
                                viewModel.addFamilyItem(
                                    lane = lane,
                                    title = note.transcript,
                                    subtag = "Car Voice Inbox",
                                    dueDateIso = todayIso,
                                    notes = "Captured via ${note.sourceLabel}",
                                )
                                saveNotes(notes.map { if (it.id == note.id) it.copy(promoted = true) else it })
                                Toast.makeText(context, "Sent to Family Hub ($lane)", Toast.LENGTH_SHORT).show()
                            },
                        ) {
                            Text("+ Family", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(onClick = { saveNotes(notes.filterNot { it.id == note.id }) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete voice note")
                    }
                }
            }
        }
    }
}
