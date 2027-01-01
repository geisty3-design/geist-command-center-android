package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.AssignedFrontierUnit
import com.geist.commandcenter.data.BoardOfReviewAndEagleRefsEngine
import com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine
import com.geist.commandcenter.data.DynastyProspectTarget
import com.geist.commandcenter.data.FrontierUnitVisitAndRoundtableEngine
import com.geist.commandcenter.data.JournalRollupAndDynastyBoardEngine
import com.geist.commandcenter.data.KiaComplianceConfig
import com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine
import com.geist.commandcenter.data.ProviderTrayPreference
import com.geist.commandcenter.data.ProviderTrayPreferencesEngine
import com.geist.commandcenter.data.ScoutingYptMessageAndLoadoutEngine
import com.geist.commandcenter.data.SharedGroceryItem
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.tile.GeistQuickClockTileService
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyV53Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. TODAY SECTION: PIXEL PULL-DOWN SHADE QUICK SETTINGS TILE INSTALLER CARD
// ============================================================================

@Composable
fun PixelQuickSettingsTileBannerCard(
    isWorkDayToday: Boolean,
) {
    val context = LocalContext.current
    CollapsibleBentoCard(
        title = "Pixel Pull-Down Shade Quick Settings Tile",
        badgeText = if (isWorkDayToday) "Work Clock Ready" else "Off-Day Kia Ready",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Place \"Geist Command\" right next to Wi-Fi and Flashlight in your Pixel's top pull-down shade. On scheduled workdays it punches your clinic Time Clock in 1 tap; on off-days it automatically switches to \"Off-Day · Kia\" to open Driving & Parked Kia.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { GeistQuickClockTileService.promptAddTileToPixelShade(context) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Tile to Pixel Pull-Down Shade", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 2. WORK SECTION: PER-CLINIC PROVIDER TRAY & ROOMING PREFERENCES (ZERO-PHI)
// ============================================================================

@Composable
fun ProviderTrayAndRoomingPrefsCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultClinicId: String = "exeter",
) {
    val allPrefs = remember(state.settings[ProviderTrayPreferencesEngine.SETTINGS_KEY]) {
        ProviderTrayPreferencesEngine.parseAll(
            state.settings[ProviderTrayPreferencesEngine.SETTINGS_KEY]
        )
    }
    var clinicFilterId by remember(defaultClinicId) { mutableStateOf(defaultClinicId.ifBlank { "exeter" }) }
    var showAllClinics by remember { mutableStateOf(false) }
    var providerName by remember { mutableStateOf("") }
    var gloveSize by remember { mutableStateOf("7.0 / Med") }
    var trayNotes by remember { mutableStateOf(ProviderTrayPreferencesEngine.TRAY_PRESETS.first().second) }
    var cryoNotes by remember { mutableStateOf("") }
    var roomingNotes by remember { mutableStateOf("") }

    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val visiblePrefs = remember(allPrefs, clinicFilterId, showAllClinics) {
        if (showAllClinics) allPrefs else allPrefs.filter { it.clinicId == clinicFilterId }
    }

    CollapsibleBentoCard(
        title = "Provider Tray & Rooming Preferences (Zero-PHI)",
        badgeText = "${allPrefs.size} Saved",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Save each Dermatology Partners provider's non-PHI tray setup, glove size, LN2/pathology label workflow, and rooming flow per office so floating into any of the 51 clinics is effortless.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = showAllClinics,
                    onClick = { showAllClinics = !showAllClinics },
                    label = { Text("All 51 Clinics (${allPrefs.size})") },
                )
                state.clinics.forEach { c ->
                    FilterChip(
                        selected = !showAllClinics && clinicFilterId == c.id,
                        onClick = {
                            showAllClinics = false
                            clinicFilterId = c.id
                        },
                        label = { Text(c.name) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = providerName,
                    onValueChange = { providerName = it },
                    label = "Provider / MD / PA-C / NP",
                    modifier = Modifier.weight(1.3f),
                )
                ModernTextField(
                    value = gloveSize,
                    onValueChange = { gloveSize = it },
                    label = "Glove Size",
                    modifier = Modifier.weight(0.9f),
                )
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProviderTrayPreferencesEngine.TRAY_PRESETS.forEach { (label, presetBody) ->
                    FilterChip(
                        selected = trayNotes == presetBody,
                        onClick = { trayNotes = presetBody },
                        label = { Text(label) },
                    )
                }
            }

            ModernTextField(
                value = trayNotes,
                onValueChange = { trayNotes = it },
                label = "Biopsy / Excision Tray Setup",
                singleLine = false,
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = cryoNotes,
                    onValueChange = { cryoNotes = it },
                    label = "LN2 Cryo / Path Bottle Quirks",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = roomingNotes,
                    onValueChange = { roomingNotes = it },
                    label = "Rooming Flow (Gown / Photos)",
                    modifier = Modifier.weight(1f),
                )
            }

            Button(
                onClick = {
                    if (providerName.isBlank()) return@Button
                    val created = ProviderTrayPreference(
                        id = UUID.randomUUID().toString(),
                        clinicId = clinicFilterId,
                        providerName = providerName.trim(),
                        gloveSize = gloveSize.trim().ifBlank { "Med" },
                        traySetupNotes = trayNotes.trim(),
                        cryoAndPathologyNotes = cryoNotes.trim(),
                        roomingFlowNotes = roomingNotes.trim(),
                    )
                    val encoded = ProviderTrayPreferencesEngine.encodeAll(listOf(created) + allPrefs)
                    viewModel.saveSetting(ProviderTrayPreferencesEngine.SETTINGS_KEY, encoded)
                    providerName = ""
                    cryoNotes = ""
                    roomingNotes = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Provider Card for ${clinicMap[clinicFilterId]?.name ?: clinicFilterId}")
            }

            visiblePrefs.forEach { pref ->
                TonalListTile {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${pref.providerName} · ${clinicMap[pref.clinicId]?.name ?: pref.clinicId}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = Forest800) {
                                    Text(
                                        text = "Gloves: ${pref.gloveSize}",
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Gold400,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val next = allPrefs.filterNot { it.id == pref.id }
                                        viewModel.saveSetting(
                                            ProviderTrayPreferencesEngine.SETTINGS_KEY,
                                            ProviderTrayPreferencesEngine.encodeAll(next),
                                        )
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (pref.traySetupNotes.isNotBlank()) {
                            Text("Tray: ${pref.traySetupNotes}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (pref.cryoAndPathologyNotes.isNotBlank()) {
                            Text("LN2 / Path: ${pref.cryoAndPathologyNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (pref.roomingFlowNotes.isNotBlank()) {
                            Text("Rooming: ${pref.roomingFlowNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. FAMILY (HOME & LISTS): BUSY-NIGHT DINNER & SHARED GROCERY RUN BOARD
// ============================================================================

@Composable
fun BusyNightDinnerAndSharedGroceryCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val savedMeals = remember(state.settings[BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_DINNERS]) {
        BusyNightDinnerAndGroceryEngine.parseMealMap(
            state.settings[BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_DINNERS]
        )
    }
    val groceries = remember(state.settings[BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES]) {
        BusyNightDinnerAndGroceryEngine.parseGroceries(
            state.settings[BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES]
        )
    }

    val monday = remember { TimeClockMath.mondayOfWeek(LocalDate.now()) }
    val dinnerBoard = remember(monday, state.shifts, state.clinics, state.familyItems, savedMeals) {
        BusyNightDinnerAndGroceryEngine.buildWeekDinnerBoard(
            mondayDate = monday,
            shifts = state.shifts,
            clinics = state.clinics,
            familyItems = state.familyItems,
            savedMeals = savedMeals,
        )
    }

    var subView by remember { mutableStateOf("dinners") } // dinners | groceries
    var groceryTitle by remember { mutableStateOf("") }
    var groceryCategory by remember { mutableStateOf(BusyNightDinnerAndGroceryEngine.GROCERY_CATEGORIES.first()) }
    var groceryStore by remember { mutableStateOf("Giant") }

    val openGroceryCount = groceries.count { !it.completed }
    val busyCount = dinnerBoard.count { it.isBusyNight }

    CollapsibleBentoCard(
        title = "Busy-Night Dinner & Shared Grocery Board",
        badgeText = "$busyCount Busy Nights · $openGroceryCount Grocery",
        initiallyExpanded = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "dinners" to "🍽️ Mon–Sun Dinners",
                    "groceries" to "🛒 Grocery Run ($openGroceryCount)",
                ),
                selected = subView,
                onSelect = { subView = it },
            )

            if (subView == "dinners") {
                Text(
                    text = "Automatically flags late float drives, Wednesday Roundtable, Thursday Scouts & evening ballfield nights so you & Alyssa can plan Crockpot/20-min dinners ahead of time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                dinnerBoard.forEach { night ->
                    var mealDraft by remember(night.dateIso, night.plannedMeal) {
                        mutableStateOf(night.plannedMeal)
                    }
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${night.dayShort} (${night.dateIso.takeLast(5)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (night.isBusyNight) Forest800 else MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = night.recommendedStyle,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (night.isBusyNight) Gold400 else MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(
                                text = night.busyReason,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ModernTextField(
                                    value = mealDraft,
                                    onValueChange = { mealDraft = it },
                                    label = "Planned Dinner (e.g. Crockpot Taco Bowls)",
                                    modifier = Modifier.weight(1f),
                                )
                                if (mealDraft.trim() != night.plannedMeal) {
                                    Button(
                                        onClick = {
                                            val next = savedMeals.toMutableMap()
                                            if (mealDraft.isBlank()) next.remove(night.dateIso)
                                            else next[night.dateIso] = mealDraft.trim()
                                            viewModel.saveSetting(
                                                BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_DINNERS,
                                                BusyNightDinnerAndGroceryEngine.encodeMealMap(next),
                                            )
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BusyNightDinnerAndGroceryEngine.STORE_OPTIONS.forEach { st ->
                        FilterChip(
                            selected = groceryStore == st,
                            onClick = { groceryStore = st },
                            label = { Text(st) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BusyNightDinnerAndGroceryEngine.GROCERY_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = groceryCategory == cat,
                            onClick = { groceryCategory = cat },
                            label = { Text(cat) },
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = groceryTitle,
                        onValueChange = { groceryTitle = it },
                        label = "Add Grocery / Household Item",
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (groceryTitle.isBlank()) return@Button
                            val created = SharedGroceryItem(
                                id = UUID.randomUUID().toString(),
                                title = groceryTitle.trim(),
                                category = groceryCategory,
                                storeTag = groceryStore,
                                completed = false,
                            )
                            viewModel.saveSetting(
                                BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES,
                                BusyNightDinnerAndGroceryEngine.encodeGroceries(listOf(created) + groceries),
                            )
                            groceryTitle = ""
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Text("Add")
                    }
                }

                groceries.forEach { item ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        val next = groceries.map {
                                            if (it.id == item.id) it.copy(completed = !it.completed) else it
                                        }
                                        viewModel.saveSetting(
                                            BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES,
                                            BusyNightDinnerAndGroceryEngine.encodeGroceries(next),
                                        )
                                    },
                            ) {
                                Checkbox(
                                    checked = item.completed,
                                    onCheckedChange = {
                                        val next = groceries.map {
                                            if (it.id == item.id) it.copy(completed = !it.completed) else it
                                        }
                                        viewModel.saveSetting(
                                            BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES,
                                            BusyNightDinnerAndGroceryEngine.encodeGroceries(next),
                                        )
                                    },
                                )
                                Column {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (item.completed) TextDecoration.LineThrough else null,
                                    )
                                    Text(
                                        text = "${item.storeTag} · ${item.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val next = groceries.filterNot { it.id == item.id }
                                    viewModel.saveSetting(
                                        BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES,
                                        BusyNightDinnerAndGroceryEngine.encodeGroceries(next),
                                    )
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (groceries.any { it.completed }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val remaining = groceries.filterNot { it.completed }
                                viewModel.saveSetting(
                                    BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES,
                                    BusyNightDinnerAndGroceryEngine.encodeGroceries(remaining),
                                )
                            },
                            shape = CircleShape,
                        ) {
                            Text("Clear Checked Items")
                        }
                        OutlinedButton(
                            onClick = {
                                val listTxt = groceries.filterNot { it.completed }
                                    .joinToString("\n") { "• [${it.storeTag}] ${it.title}" }
                                copyV53Clip(context, "Grocery Run List", listTxt)
                            },
                            shape = CircleShape,
                        ) {
                            Text("Copy Open List")
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. DRIVING SECTION: PA STATE INSPECTION / REG RADAR & SERVICE PACE PREDICTOR
// ============================================================================

@Composable
fun PaInspectionAndMilestonePaceCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val configs = remember(state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY]) {
        PaVehicleComplianceAndPaceEngine.parseConfigs(
            state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY]
        )
    }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val activeVehicle = state.vehicles.firstOrNull { it.id == activeVehicleId } ?: state.vehicles.firstOrNull()

    val predictions = remember(state.vehicles, configs, state.shifts) {
        state.vehicles.map { v ->
            PaVehicleComplianceAndPaceEngine.predictForVehicle(
                vehicle = v,
                config = configs[v.id],
                shifts = state.shifts,
            )
        }
    }

    val currentPred = predictions.firstOrNull { it.vehicleId == activeVehicle?.id } ?: predictions.firstOrNull()
    var inspYmInput by remember(currentPred?.vehicleId, currentPred?.inspectionDueYm) {
        mutableStateOf(currentPred?.inspectionDueYm.orEmpty())
    }
    var regValidFromInput by remember(currentPred?.vehicleId, currentPred?.regValidFromIso) {
        mutableStateOf(currentPred?.regValidFromIso.orEmpty())
    }
    var regExpiresInput by remember(currentPred?.vehicleId, currentPred?.regExpiresIso, currentPred?.registrationDueYm) {
        mutableStateOf(currentPred?.regExpiresIso?.ifBlank { currentPred.registrationDueYm }.orEmpty())
    }
    var insCarrierInput by remember(currentPred?.vehicleId, currentPred?.insuranceCarrierCycle) {
        mutableStateOf(currentPred?.insuranceCarrierCycle.orEmpty())
    }
    var insEffInput by remember(currentPred?.vehicleId, currentPred?.insuranceEffectiveIso) {
        mutableStateOf(currentPred?.insuranceEffectiveIso.orEmpty())
    }
    var insExpInput by remember(currentPred?.vehicleId, currentPred?.insuranceSixMonthExpiresIso) {
        mutableStateOf(currentPred?.insuranceSixMonthExpiresIso.orEmpty())
    }
    var nextOilDueOdoInput by remember(currentPred?.vehicleId, currentPred?.nextGreaseOilDueOdometer) {
        mutableStateOf((currentPred?.nextGreaseOilDueOdometer ?: 5000).toString())
    }
    var nextOilDueDateInput by remember(currentPred?.vehicleId, currentPred?.nextGreaseOilCustomDateIso) {
        mutableStateOf(currentPred?.nextGreaseOilCustomDateIso.orEmpty())
    }
    var weeklyPaceInput by remember(currentPred?.vehicleId, currentPred?.weeklyMilesPace) {
        mutableStateOf((currentPred?.weeklyMilesPace ?: 300).toString())
    }

    CollapsibleBentoCard(
        title = "PA Inspection, State Farm, Reg & Grease/Oil Radar",
        subtitle = currentPred?.insuranceSummaryLine ?: "PA Safety/Emissions, Registration, State Farm & Grease/Oil Due",
        badgeText = currentPred?.inspectionStatusBadge ?: "Dual-Kia",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            predictions.forEach { pred ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (pred.vehicleId == activeVehicle?.id) Forest800 else MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    val isSelected = pred.vehicleId == activeVehicle?.id
                    val primaryInk = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                    val secondaryInk = if (isSelected) Color(0xFFD5E6DC) else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${pred.vehicleName} (${String.format(Locale.US, "%,d", pred.currentOdometer)} mi)",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) Gold400 else primaryInk,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "~${pred.weeklyMilesPace} mi/wk",
                                style = MaterialTheme.typography.labelSmall,
                                color = primaryInk,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "PA Safety & Emissions: ${pred.inspectionStatusBadge}",
                            style = MaterialTheme.typography.bodySmall,
                            color = primaryInk,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "PA Registration: ${pred.registrationWindowLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = primaryInk,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Insurance: ${pred.insuranceSummaryLine}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) Gold400 else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "• Next Grease & Oil Change: Due @ ${String.format(Locale.US, "%,d", pred.nextGreaseOilDueOdometer)} mi (${pred.oilMilesRemaining} mi left) · ${if (pred.nextGreaseOilCustomDateIso.isNotBlank()) "Due ${pred.nextGreaseOilCustomDateIso}" else "Est. ${pred.oilProjectedDateIso}"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryInk,
                        )
                        Text(
                            text = "• Next Tire Rotation: ${pred.tireMilesRemaining} mi left -> Est. ${pred.tireProjectedDateIso}",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryInk,
                        )
                        Text(
                            text = "• ${String.format(Locale.US, "%,d", pred.nextMajorMilestoneMiles)}-Mile Factory Service -> Est. ${pred.majorMilestoneProjectedDateIso}",
                            style = MaterialTheme.typography.bodySmall,
                            color = secondaryInk,
                        )
                    }
                }
            }

            if (currentPred != null && activeVehicle != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Edit ${currentPred.vehicleName} Grease & Oil Due, PA Stickers & State Farm",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = nextOilDueOdoInput,
                        onValueChange = { nextOilDueOdoInput = it },
                        label = "Next Grease/Oil Due (mi)",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = nextOilDueDateInput,
                        onValueChange = { nextOilDueDateInput = it },
                        label = "Grease/Oil Date (YYYY-MM-DD)",
                        modifier = Modifier.weight(1.1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = inspYmInput,
                        onValueChange = { inspYmInput = it },
                        label = "PA Insp/Emiss (YYYY-MM)",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = weeklyPaceInput,
                        onValueChange = { weeklyPaceInput = it },
                        label = "Mi / Week",
                        modifier = Modifier.weight(0.75f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = regValidFromInput,
                        onValueChange = { regValidFromInput = it },
                        label = "Reg Valid From (YYYY-MM-DD)",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = regExpiresInput,
                        onValueChange = { regExpiresInput = it },
                        label = "Reg Expires (YYYY-MM-DD)",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = insCarrierInput,
                        onValueChange = { insCarrierInput = it },
                        label = "Insurance & Billing",
                        modifier = Modifier.weight(1.1f),
                    )
                    ModernTextField(
                        value = insEffInput,
                        onValueChange = { insEffInput = it },
                        label = "6-Mo Eff (YYYY-MM-DD)",
                        modifier = Modifier.weight(0.95f),
                    )
                    ModernTextField(
                        value = insExpInput,
                        onValueChange = { insExpInput = it },
                        label = "6-Mo Exp (YYYY-MM-DD)",
                        modifier = Modifier.weight(0.95f),
                    )
                }
                Button(
                    onClick = {
                        val regClean = regExpiresInput.trim()
                        val regYmDerived = regClean.take(7).takeIf { it.matches(Regex("""20\d{2}-\d{2}""")) }
                            ?: currentPred.registrationDueYm
                        val nextMap = configs.toMutableMap()
                        nextMap[currentPred.vehicleId] = KiaComplianceConfig(
                            vehicleId = currentPred.vehicleId,
                            inspectionDueYm = inspYmInput.trim().ifBlank { currentPred.inspectionDueYm },
                            registrationDueYm = regYmDerived,
                            estimatedWeeklyMiles = (weeklyPaceInput.toIntOrNull() ?: currentPred.weeklyMilesPace).coerceIn(25, 2500),
                            regValidFromIso = regValidFromInput.trim(),
                            regExpiresIso = regClean,
                            insuranceCarrierCycle = insCarrierInput.trim(),
                            insuranceEffectiveIso = insEffInput.trim(),
                            insuranceSixMonthExpiresIso = insExpInput.trim(),
                            nextGreaseOilDueDateIso = nextOilDueDateInput.trim(),
                        )
                        viewModel.saveSetting(
                            PaVehicleComplianceAndPaceEngine.SETTINGS_KEY,
                            PaVehicleComplianceAndPaceEngine.encodeConfigs(nextMap),
                        )
                        viewModel.updateVehicleGreaseAndOilSchedule(
                            vehicle = activeVehicle,
                            nextGreaseOilDueOdometer = nextOilDueOdoInput.trim().toIntOrNull(),
                            oilIntervalMiles = activeVehicle.oilIntervalMiles,
                            inspectionDueYm = inspYmInput.trim(),
                        )
                        Toast.makeText(context, "Saved Grease/Oil, PA Inspection, Reg & State Farm!", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Grease/Oil, PA Stickers & State Farm")
                }
            }
        }
    }
}

// ============================================================================
// 5. SCOUTING (KIDS): BOARD OF REVIEW COACH & EAGLE REFERENCE LETTER TRACKER
// ============================================================================

@Composable
fun BoardOfReviewCoachAndEagleRefsCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    selectedKid: String, // aubree | chase
) {
    val questions = remember(selectedKid) {
        BoardOfReviewAndEagleRefsEngine.questionsForScout(selectedKid)
    }
    var qIndex by remember(selectedKid) { mutableIntStateOf(0) }
    var subMode by remember(selectedKid) { mutableStateOf("bor") } // bor | refs

    val masteredRaw = state.settings[BoardOfReviewAndEagleRefsEngine.SETTINGS_KEY_BOR_DONE]
    val masteredSet = remember(masteredRaw) {
        ScoutingYptMessageAndLoadoutEngine.parseCheckedKeys(masteredRaw)
    }
    val refs = remember(state.settings[BoardOfReviewAndEagleRefsEngine.SETTINGS_KEY_EAGLE_REFS]) {
        BoardOfReviewAndEagleRefsEngine.parseRefs(
            state.settings[BoardOfReviewAndEagleRefsEngine.SETTINGS_KEY_EAGLE_REFS]
        )
    }

    val submittedRefsCount = refs.count { it.status == "Submitted" }
    val kidName = if (selectedKid == "chase") "Chase" else "Aubree"

    CollapsibleBentoCard(
        title = "$kidName · Board of Review Coach & Eagle References",
        badgeText = "$submittedRefsCount/6 Refs · BOR Prep",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "bor" to "🎖️ BOR Question Coach",
                    "refs" to "✉️ Eagle References ($submittedRefsCount/6)",
                ),
                selected = subMode,
                onSelect = { subMode = it },
            )

            if (subMode == "bor" && questions.isNotEmpty()) {
                val activeQ = questions[qIndex % questions.size]
                val checkKey = "$selectedKid:${activeQ.id}"
                val isConfident = masteredSet.contains(checkKey)

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Forest800,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "QUESTION ${(qIndex % questions.size) + 1} OF ${questions.size} · ${kidName.uppercase(Locale.US)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = activeQ.question,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Coaching Tip: ${activeQ.coachingTip}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E6DC),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = isConfident,
                        onClick = {
                            val next = ScoutingYptMessageAndLoadoutEngine.toggleCheckedKey(masteredRaw, checkKey)
                            viewModel.saveSetting(BoardOfReviewAndEagleRefsEngine.SETTINGS_KEY_BOR_DONE, next)
                        },
                        label = { Text(if (isConfident) "✓ Confident" else "Mark Confident") },
                    )
                    Button(
                        onClick = { qIndex = (qIndex + 1) % questions.size },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Next Question")
                    }
                }
            } else {
                Text(
                    text = "Track all 6 Scouting America Eagle Scout Rank Application (512-728) confidential reference letters:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                refs.forEach { slot ->
                    var contactDraft by remember(slot.slotKey, slot.contactName) {
                        mutableStateOf(slot.contactName)
                    }
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = slot.categoryLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = when (slot.status) {
                                        "Submitted" -> Forest800
                                        "Requested" -> Gold500
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            val nextStatus = BoardOfReviewAndEagleRefsEngine.nextRefStatus(slot.status)
                                            val updated = refs.map {
                                                if (it.slotKey == slot.slotKey) {
                                                    it.copy(
                                                        contactName = contactDraft.trim(),
                                                        status = nextStatus,
                                                        updatedDateIso = LocalDate.now().toString(),
                                                    )
                                                } else it
                                            }
                                            viewModel.saveSetting(
                                                BoardOfReviewAndEagleRefsEngine.SETTINGS_KEY_EAGLE_REFS,
                                                BoardOfReviewAndEagleRefsEngine.encodeRefs(updated),
                                            )
                                        },
                                ) {
                                    Text(
                                        text = slot.status,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (slot.status) {
                                            "Submitted" -> Gold400
                                            "Requested" -> Color(0xFF0A1A13)
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ModernTextField(
                                    value = contactDraft,
                                    onValueChange = { contactDraft = it },
                                    label = "Reference Contact Name & Phone/Email",
                                    modifier = Modifier.weight(1f),
                                )
                                if (contactDraft.trim() != slot.contactName) {
                                    OutlinedButton(
                                        onClick = {
                                            val updated = refs.map {
                                                if (it.slotKey == slot.slotKey) it.copy(contactName = contactDraft.trim()) else it
                                            }
                                            viewModel.saveSetting(
                                                BoardOfReviewAndEagleRefsEngine.SETTINGS_KEY_EAGLE_REFS,
                                                BoardOfReviewAndEagleRefsEngine.encodeRefs(updated),
                                            )
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text("Save")
                                    }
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
// 6. SCOUTING (FRONTIER): UNIT-VISIT ROTATION PLANNER & ROUNDTABLE AGENDA PAD
// ============================================================================

@Composable
fun FrontierUnitVisitAndRoundtablePadCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val units = remember(state.settings[FrontierUnitVisitAndRoundtableEngine.SETTINGS_KEY_UNITS]) {
        FrontierUnitVisitAndRoundtableEngine.parseUnits(
            state.settings[FrontierUnitVisitAndRoundtableEngine.SETTINGS_KEY_UNITS]
        )
    }
    val rotationRows = remember(units, state.commissionerLogs) {
        FrontierUnitVisitAndRoundtableEngine.evaluateVisitRotation(
            units = units,
            logs = state.commissionerLogs,
        )
    }

    var subTab by remember { mutableStateOf("units") } // units | roundtable
    var unitName by remember { mutableStateOf("") }
    var meetingSched by remember { mutableStateOf("Thursdays 7:00 PM") }
    var unitLoc by remember { mutableStateOf("") }
    var key3 by remember { mutableStateOf("") }

    var agendaDraft by remember(state.settings[FrontierUnitVisitAndRoundtableEngine.SETTINGS_KEY_ROUNDTABLE_PAD]) {
        mutableStateOf(
            state.settings[FrontierUnitVisitAndRoundtableEngine.SETTINGS_KEY_ROUNDTABLE_PAD]
                ?: "• Hawk Mountain Council upcoming camporee & training dates\n• Frontier District advancement / Eagle Board updates\n• Unit charter & YPT renewal reminders\n• Open floor Q&A for Troops, Packs & Crews"
        )
    }

    val overdueCount = rotationRows.count { it.isOverdue }

    CollapsibleBentoCard(
        title = "Unit-Visit Rotation & Wednesday Roundtable Pad",
        badgeText = if (overdueCount > 0) "$overdueCount Due Visit" else "Frontier Ready",
        initiallyExpanded = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "units" to "🧭 Assigned Units (${units.size})",
                    "roundtable" to "📋 Roundtable Pad",
                ),
                selected = subTab,
                onSelect = { subTab = it },
            )

            if (subTab == "units") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = unitName,
                        onValueChange = { unitName = it },
                        label = "Unit (e.g. Troop 595)",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = meetingSched,
                        onValueChange = { meetingSched = it },
                        label = "Meeting Night/Time",
                        modifier = Modifier.weight(1.1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = unitLoc,
                        onValueChange = { unitLoc = it },
                        label = "Chartered Location",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = key3,
                        onValueChange = { key3 = it },
                        label = "SM / CM / CC Contact",
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    onClick = {
                        if (unitName.isBlank()) return@Button
                        val created = AssignedFrontierUnit(
                            id = UUID.randomUUID().toString(),
                            unitName = unitName.trim(),
                            meetingSchedule = meetingSched.trim(),
                            location = unitLoc.trim(),
                            key3Contact = key3.trim(),
                        )
                        viewModel.saveSetting(
                            FrontierUnitVisitAndRoundtableEngine.SETTINGS_KEY_UNITS,
                            FrontierUnitVisitAndRoundtableEngine.encodeUnits(units + created),
                        )
                        unitName = ""
                        unitLoc = ""
                        key3 = ""
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Assigned Frontier Unit")
                }

                rotationRows.forEach { row ->
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${row.unit.unitName} · ${row.unit.meetingSchedule}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (row.isOverdue) MaterialTheme.colorScheme.errorContainer else Forest800,
                                ) {
                                    Text(
                                        text = if (row.lastVisitDateIso.isBlank()) "No Visit Logged" else "${row.daysSinceVisit}d ago",
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (row.isOverdue) MaterialTheme.colorScheme.onErrorContainer else Gold400,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            val meta = listOf(row.unit.location, row.unit.key3Contact).filter { it.isNotBlank() }.joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.saveCommissionerLog(
                                            unitName = row.unit.unitName,
                                            contactDateIso = LocalDate.now().toString(),
                                            touchpointType = "Unit Visit",
                                            healthStatus = "Strong",
                                            notes = "Logged 1-tap unit visit from Frontier Rotation Planner",
                                        )
                                        Toast.makeText(context, "Logged visit for ${row.unit.unitName}!", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                ) {
                                    Text("✓ Log Visit Today", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = {
                                        val next = units.filterNot { it.id == row.unit.id }
                                        viewModel.saveSetting(
                                            FrontierUnitVisitAndRoundtableEngine.SETTINGS_KEY_UNITS,
                                            FrontierUnitVisitAndRoundtableEngine.encodeUnits(next),
                                        )
                                    },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                ModernTextField(
                    value = agendaDraft,
                    onValueChange = { agendaDraft = it },
                    label = "Wednesday Frontier District Roundtable Talking Points",
                    singleLine = false,
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.saveSetting(
                                FrontierUnitVisitAndRoundtableEngine.SETTINGS_KEY_ROUNDTABLE_PAD,
                                agendaDraft,
                            )
                            Toast.makeText(context, "Saved Roundtable talking points!", Toast.LENGTH_SHORT).show()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Talking Points")
                    }
                    OutlinedButton(
                        onClick = { copyV53Clip(context, "Roundtable Agenda", agendaDraft) },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Copy")
                    }
                }
            }
        }
    }
}

// ============================================================================
// 7A. JOURNAL SECTION: 7-DAY WIN & GRATITUDE ROLLUP DIGEST CARD
// ============================================================================

@Composable
fun WeeklyJournalRollupCard(
    state: GeistUiState,
) {
    val digest = remember(state.journalEntries) {
        JournalRollupAndDynastyBoardEngine.buildWeeklyDigest(state.journalEntries)
    }
    if (digest.entriesThisWeek == 0) return

    CollapsibleBentoCard(
        title = "This Week's Gratitude & Win Rollup",
        badgeText = "${digest.entriesThisWeek} Reflections",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (digest.winsAndHighlights.isNotEmpty()) {
                Text("Recent Wins & Highlights", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                digest.winsAndHighlights.forEach { w ->
                    TonalListTile {
                        Text("★ $w", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (digest.gratitudes.isNotEmpty()) {
                Text("Gratitude Anchors", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                digest.gratitudes.forEach { g ->
                    TonalListTile {
                        Text("☀ $g", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// ============================================================================
// 7B. DOWNTIME LOCKER: CFB 26 RECRUITING CLASS & MADDEN 26 DRAFT / CAP BOARD
// ============================================================================

@Composable
fun DynastyRecruitingAndDraftBoardCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val allTargets = remember(state.settings[JournalRollupAndDynastyBoardEngine.SETTINGS_KEY_DYNASTY_BOARD]) {
        JournalRollupAndDynastyBoardEngine.parseTargets(
            state.settings[JournalRollupAndDynastyBoardEngine.SETTINGS_KEY_DYNASTY_BOARD]
        )
    }
    var activeGame by remember { mutableStateOf("cfb26") } // cfb26 | madden26
    var nameInput by remember { mutableStateOf("") }
    var posInput by remember { mutableStateOf("QB") }
    var tierInput by remember { mutableStateOf("5★ PA") }

    val scoped = remember(allTargets, activeGame) {
        allTargets.filter { it.gameKey == activeGame }
    }

    CollapsibleBentoCard(
        title = "CFB 27 Recruiting & Madden 27 Draft / Cap Board",
        badgeText = "${allTargets.size} Prospects",
        initiallyExpanded = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "cfb26" to "🏈 CFB 27 Recruiting",
                    "madden26" to "🦅 Madden 27 Draft & FA",
                ),
                selected = activeGame,
                onSelect = {
                    activeGame = it
                    tierInput = if (it == "cfb26") "5★ PA" else "Rd 1 / Cap Target"
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = if (activeGame == "cfb26") "Recruit Name" else "Prospect / FA Name",
                    modifier = Modifier.weight(1.3f),
                )
                ModernTextField(
                    value = posInput,
                    onValueChange = { posInput = it },
                    label = "Pos",
                    modifier = Modifier.weight(0.65f),
                )
                ModernTextField(
                    value = tierInput,
                    onValueChange = { tierInput = it },
                    label = if (activeGame == "cfb26") "Stars/State" else "Round/Cap",
                    modifier = Modifier.weight(0.95f),
                )
            }

            Button(
                onClick = {
                    if (nameInput.isBlank()) return@Button
                    val created = DynastyProspectTarget(
                        id = UUID.randomUUID().toString(),
                        gameKey = activeGame,
                        prospectName = nameInput.trim(),
                        position = posInput.trim().uppercase(Locale.US).ifBlank { "ATH" },
                        tierOrRound = tierInput.trim(),
                        status = if (activeGame == "cfb26") "Offered" else "Scouted",
                    )
                    viewModel.saveSetting(
                        JournalRollupAndDynastyBoardEngine.SETTINGS_KEY_DYNASTY_BOARD,
                        JournalRollupAndDynastyBoardEngine.encodeTargets(listOf(created) + allTargets),
                    )
                    nameInput = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (activeGame == "cfb26") "Add Recruit to Board" else "Add Draft / FA Target")
            }

            scoped.forEach { target ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${target.position} · ${target.prospectName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            if (target.tierOrRound.isNotBlank()) {
                                Text(
                                    text = target.tierOrRound,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = if (target.status == "Committed" || target.status == "Drafted / Signed") Forest800 else MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        val nextStatus = JournalRollupAndDynastyBoardEngine.cycleTargetStatus(
                                            target.gameKey,
                                            target.status,
                                        )
                                        val updated = allTargets.map {
                                            if (it.id == target.id) it.copy(status = nextStatus) else it
                                        }
                                        viewModel.saveSetting(
                                            JournalRollupAndDynastyBoardEngine.SETTINGS_KEY_DYNASTY_BOARD,
                                            JournalRollupAndDynastyBoardEngine.encodeTargets(updated),
                                        )
                                    },
                            ) {
                                Text(
                                    text = target.status,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (target.status == "Committed" || target.status == "Drafted / Signed") Gold400 else MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            IconButton(
                                onClick = {
                                    val next = allTargets.filterNot { it.id == target.id }
                                    viewModel.saveSetting(
                                        JournalRollupAndDynastyBoardEngine.SETTINGS_KEY_DYNASTY_BOARD,
                                        JournalRollupAndDynastyBoardEngine.encodeTargets(next),
                                    )
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
