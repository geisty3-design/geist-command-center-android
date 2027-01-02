package com.geist.commandcenter.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.AisleGroceryItem
import com.geist.commandcenter.data.AndroidAutoWaves11To14Engine
import com.geist.commandcenter.data.BerksAisleGrocerySorterEngine
import com.geist.commandcenter.data.BlueGoldAndCohPotluckSignupEngine
import com.geist.commandcenter.data.CampoutGrubmasterCostSplitterEngine
import com.geist.commandcenter.data.Cfb27ConferenceRealignmentEngine
import com.geist.commandcenter.data.Cfb27ProtectedRivalry
import com.geist.commandcenter.data.ClinicPotluckAndAppreciationEngine
import com.geist.commandcenter.data.ClinicPotluckEvent
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DualKiaTrunkGroceryLoadoutEngine
import com.geist.commandcenter.data.FamilyRecipeBoxAndCrockpotEngine
import com.geist.commandcenter.data.FamilyRecipeItem
import com.geist.commandcenter.data.FamilyTakeoutOrdersAndPizzaPollEngine
import com.geist.commandcenter.data.FarClinicThermosMealPrepEngine
import com.geist.commandcenter.data.FastCurbsidePickupTimerAndAnchorEngine
import com.geist.commandcenter.data.KidsLunchAndCoolerPackingGridEngine
import com.geist.commandcenter.data.Mlb26BattingRotationBullpenEngine
import com.geist.commandcenter.data.MonthlyFuelVsReimbursementChartEngine
import com.geist.commandcenter.data.PatchTestingRoomPrepEngine
import com.geist.commandcenter.data.PatrolDutchOvenRecipeScalerEngine
import com.geist.commandcenter.data.Ps5ThirtyMinuteWeeknightPickerEngine
import com.geist.commandcenter.data.ShiftHydrationAndStandingRecoveryEngine
import com.geist.commandcenter.data.SpiderMan2SuitGadgetPhotoEngine
import com.geist.commandcenter.data.SundayBackseatCleanoutAndGearResetEngine
import com.geist.commandcenter.data.TrailFoodCalorieWeightAndBearBagEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 · WAVES 11–14 (v8.1.0 → v8.4.0 · Build 80400)
// Native Jetpack Compose Material 3 Flagship Cards (All 21 UI Cards)
// ============================================================================

// 11.1 · Family Recipe Box & 50+ Mi Crockpot Matcher
@Composable
fun FamilyRecipeBoxAndCrockpotCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[FamilyRecipeBoxAndCrockpotEngine.SETTINGS_KEY]
    val recipes = remember(raw) { FamilyRecipeBoxAndCrockpotEngine.parseRecipes(raw) }
    val todayIso = remember { LocalDate.now().toString() }
    val (_, commuteHint) = remember(todayIso, state.clinics, state.shifts) {
        FamilyRecipeBoxAndCrockpotEngine.recommendModeForToday(todayIso, state.clinics, state.shifts)
    }

    var newTitle by remember { mutableStateOf("") }
    var newTag by remember { mutableStateOf("Long-Commute Crockpot") }
    var newIng by remember { mutableStateOf("") }
    var pushedMsg by remember { mutableStateOf("") }

    fun saveRecipes(next: List<FamilyRecipeItem>) {
        viewModel.saveSetting(
            FamilyRecipeBoxAndCrockpotEngine.SETTINGS_KEY,
            FamilyRecipeBoxAndCrockpotEngine.encodeRecipes(next),
        )
    }

    val tonight = recipes.firstOrNull { it.tonightSelected } ?: recipes.first()

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = Forest800)
                Column {
                    Text("Family Recipe Box & Crockpot Matcher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Wave 11 · Auto-matched to 50+ mi clinic days + 1-tap Aisle Sorter", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            StatusCapsule(text = tonight.tag.substringBefore(" "), containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }

        TonalListTile {
            Text("🍲 $commuteHint", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }

        recipes.forEach { rec ->
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${if (rec.tonightSelected) "✅ [TONIGHT] " else ""}${rec.title}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text("${rec.tag} · ${rec.prepMinutes}m prep · ${rec.ingredientsCsv}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                saveRecipes(recipes.map { it.copy(tonightSelected = it.id == rec.id) })
                            },
                            shape = CircleShape,
                        ) { Text("Set Tonight") }
                        Button(
                            onClick = {
                                val curSorter = BerksAisleGrocerySorterEngine.parse(
                                    state.settings[BerksAisleGrocerySorterEngine.SETTINGS_KEY]
                                )
                                val nextSorter = BerksAisleGrocerySorterEngine.pushRecipeIngredients(curSorter, rec)
                                viewModel.saveSetting(
                                    BerksAisleGrocerySorterEngine.SETTINGS_KEY,
                                    BerksAisleGrocerySorterEngine.encode(nextSorter),
                                )
                                pushedMsg = "Sorted ingredients into ${nextSorter.activeStore} aisles!"
                            },
                            shape = CircleShape,
                        ) { Text("→ Sort by Aisle") }
                    }
                }
            }
        }

        if (pushedMsg.isNotBlank()) {
            Text(pushedMsg, style = MaterialTheme.typography.labelMedium, color = Color(0xFF059669), fontWeight = FontWeight.Bold)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Long-Commute Crockpot", "20-Min Weeknight", "Weekend / Grill").forEach { tag ->
                FilterChip(selected = newTag == tag, onClick = { newTag = tag }, label = { Text(tag) })
            }
        }
        ModernTextField(value = newTitle, onValueChange = { newTitle = it }, label = "New Family Recipe Title", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = newIng, onValueChange = { newIng = it }, label = "Ingredients (comma-separated)", modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                if (newTitle.isNotBlank()) {
                    val added = FamilyRecipeItem(
                        id = "rec-${System.currentTimeMillis()}",
                        title = newTitle.trim(),
                        tag = newTag,
                        prepMinutes = if (newTag.contains("Crockpot")) 12 else 20,
                        ingredientsCsv = newIng.trim().ifBlank { "Pantry staples" },
                        tonightSelected = false,
                    )
                    saveRecipes(listOf(added) + recipes)
                    newTitle = ""
                    newIng = ""
                }
            },
            shape = CircleShape,
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("Save Recipe")
        }
    }
}

// 12.1 · Berks Store-Aisle Grocery Sorter
@Composable
fun BerksAisleGrocerySorterCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[BerksAisleGrocerySorterEngine.SETTINGS_KEY]
    val sorter = remember(raw) { BerksAisleGrocerySorterEngine.parse(raw) }
    var newName by remember { mutableStateOf("") }
    var newAisle by remember { mutableStateOf("Produce") }

    fun save(next: com.geist.commandcenter.data.BerksAisleSorterState) {
        viewModel.saveSetting(BerksAisleGrocerySorterEngine.SETTINGS_KEY, BerksAisleGrocerySorterEngine.encode(next))
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Forest800)
                Column {
                    Text("Berks Store-Aisle Grocery Sorter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Wave 12 · Giant, Redner's, Weis & Walmart Aisle Grouping", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            StatusCapsule(text = "${sorter.items.count { !it.checked }} Open", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            BerksAisleGrocerySorterEngine.STORES.forEach { st ->
                FilterChip(
                    selected = sorter.activeStore == st,
                    onClick = { save(sorter.copy(activeStore = st)) },
                    label = { Text("🛒 $st", fontWeight = FontWeight.Bold) },
                )
            }
        }

        BerksAisleGrocerySorterEngine.AISLES.forEach { aisle ->
            val bucket = sorter.items.filter { it.aisle == aisle }
            if (bucket.isNotEmpty()) {
                TonalListTile {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(aisle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                        bucket.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        save(
                                            sorter.copy(
                                                items = sorter.items.map { x ->
                                                    if (x.id == item.id) x.copy(checked = !x.checked) else x
                                                }
                                            )
                                        )
                                    },
                            ) {
                                Checkbox(
                                    checked = item.checked,
                                    onCheckedChange = { chk ->
                                        save(
                                            sorter.copy(
                                                items = sorter.items.map { x ->
                                                    if (x.id == item.id) x.copy(checked = chk) else x
                                                }
                                            )
                                        )
                                    },
                                )
                                Text(item.name, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = newName,
                onValueChange = {
                    newName = it
                    newAisle = BerksAisleGrocerySorterEngine.classifyIngredientToAisle(it)
                },
                label = "Add Grocery Item ($newAisle)",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        val added = AisleGroceryItem(
                            id = "ag-${System.currentTimeMillis()}",
                            name = newName.trim(),
                            aisle = newAisle,
                            storeChain = sorter.activeStore,
                            checked = false,
                        )
                        save(sorter.copy(items = listOf(added) + sorter.items))
                        newName = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Add") }
            OutlinedButton(
                onClick = { save(sorter.copy(items = sorter.items.filter { !it.checked })) },
                shape = CircleShape,
            ) { Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp)) }
        }
    }
}

// 13.1 · Aubree & Chase School-Lunch, Band & Doubleheader Cooler Grid
@Composable
fun KidsLunchAndCoolerPackingGridCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[KidsLunchAndCoolerPackingGridEngine.SETTINGS_KEY]
    val slots = remember(raw) { KidsLunchAndCoolerPackingGridEngine.parseSlots(raw) }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Aubree & Chase Lunch & Cooler Grid", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "${slots.count { it.packedReady }}/${slots.size} Packed", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        slots.forEach { slot ->
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(slot.dayOrEvent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text("🎺🥎 Aubree: ${slot.aubreePack}", style = MaterialTheme.typography.bodySmall)
                    Text("⚾🏈 Chase: ${slot.chasePack}", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = {
                            val next = slots.map { if (it.id == slot.id) it.copy(packedReady = !it.packedReady) else it }
                            viewModel.saveSetting(
                                KidsLunchAndCoolerPackingGridEngine.SETTINGS_KEY,
                                KidsLunchAndCoolerPackingGridEngine.encodeSlots(next),
                            )
                        },
                        shape = CircleShape,
                    ) { Text(if (slot.packedReady) "✓ Cooler Packed" else "Mark Packed") }
                }
            }
        }
    }
}

// 14.1 · Family Takeout Order Saver & Pizza-Night Poll
@Composable
fun FamilyTakeoutOrdersAndPizzaPollCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[FamilyTakeoutOrdersAndPizzaPollEngine.SETTINGS_KEY]
    val takeout = remember(raw) { FamilyTakeoutOrdersAndPizzaPollEngine.parse(raw) }
    var memberDraft by remember { mutableStateOf("Chad") }
    var orderDraft by remember { mutableStateOf("") }

    fun save(next: com.geist.commandcenter.data.FamilyTakeoutState) {
        viewModel.saveSetting(FamilyTakeoutOrdersAndPizzaPollEngine.SETTINGS_KEY, FamilyTakeoutOrdersAndPizzaPollEngine.encode(next))
    }

    BentoCard {
        Text("Family Takeout Saver & Pizza-Night Poll", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            FamilyTakeoutOrdersAndPizzaPollEngine.POLL_SPOTS.forEach { spot ->
                FilterChip(
                    selected = takeout.pizzaPollWinner == spot,
                    onClick = { save(takeout.copy(pizzaPollWinner = spot)) },
                    label = { Text("🍕 $spot") },
                )
            }
        }
        takeout.orders.forEach { ord ->
            TonalListTile {
                Column {
                    Text(ord.memberName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text(ord.exactOrder, style = MaterialTheme.typography.bodySmall)
                    Text("Note: ${ord.allergyOrNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("Chad", "Alyssa", "Aubree", "Chase", "Mom Donna").forEach { m ->
                FilterChip(selected = memberDraft == m, onClick = { memberDraft = m }, label = { Text(m) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = orderDraft, onValueChange = { orderDraft = it }, label = "Update $memberDraft Order", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (orderDraft.isNotBlank()) {
                        save(
                            takeout.copy(
                                orders = takeout.orders.map {
                                    if (it.memberName == memberDraft) it.copy(exactOrder = orderDraft.trim()) else it
                                }
                            )
                        )
                        orderDraft = ""
                    }
                },
                shape = CircleShape,
            ) { Text("Save") }
        }
    }
}

// 11.2 · Work: Far-Clinic Thermos, Ice-Pack & Meal-Prep Reminder
@Composable
fun FarClinicThermosMealPrepCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val tomorrowIso = remember { LocalDate.now().plusDays(1).toString() }
    val nextShift = remember(tomorrowIso, state.shifts) {
        state.shifts.firstOrNull { it.dateIso == tomorrowIso }
            ?: state.shifts.filter { it.dateIso >= LocalDate.now().toString() }.minByOrNull { it.dateIso }
    }
    val clinic = remember(nextShift, state.clinics) {
        state.clinics.firstOrNull { it.id == nextShift?.clinicId }
    }
    val oneWay = clinic?.oneWayMiles ?: 0.0
    val items = remember(oneWay) { FarClinicThermosMealPrepEngine.checklistForDistance(oneWay) }
    val checks = remember(state.settings[FarClinicThermosMealPrepEngine.SETTINGS_KEY]) {
        FarClinicThermosMealPrepEngine.parseChecks(state.settings[FarClinicThermosMealPrepEngine.SETTINGS_KEY])
    }

    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Far-Clinic Thermos & Meal-Prep Reminder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = clinic?.name ?: "Standby", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        items.forEachIndexed { idx, lbl ->
            val key = "prep-$idx"
            val done = checks[key] == true
            TonalListTile(
                onClick = {
                    val next = checks.toMutableMap().apply { put(key, !done) }
                    viewModel.saveSetting(FarClinicThermosMealPrepEngine.SETTINGS_KEY, FarClinicThermosMealPrepEngine.encodeChecks(next))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = null)
                    Text(lbl, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// 12.2 · Work (Zero-PHI): Patch-Testing & Allergy Visit Room Prep
@Composable
fun PatchTestingRoomPrepCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val checks = remember(state.settings[PatchTestingRoomPrepEngine.SETTINGS_KEY]) {
        PatchTestingRoomPrepEngine.parseChecks(state.settings[PatchTestingRoomPrepEngine.SETTINGS_KEY])
    }
    val doneCnt = PatchTestingRoomPrepEngine.STEPS.indices.count { checks["pt-$it"] == true }

    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Patch-Testing Room Prep (Zero-PHI)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "$doneCnt/${PatchTestingRoomPrepEngine.STEPS.size} Ready", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        PatchTestingRoomPrepEngine.STEPS.forEachIndexed { idx, step ->
            val key = "pt-$idx"
            val done = checks[key] == true
            TonalListTile(
                onClick = {
                    val next = checks.toMutableMap().apply { put(key, !done) }
                    viewModel.saveSetting(PatchTestingRoomPrepEngine.SETTINGS_KEY, PatchTestingRoomPrepEngine.encodeChecks(next))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = null)
                    Text(step, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// 13.2 · Work: 10-Hour Shift Hydration & Standing Recovery Tracker
@Composable
fun ShiftHydrationAndStandingRecoveryCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val hyd = remember(state.settings[ShiftHydrationAndStandingRecoveryEngine.SETTINGS_KEY], todayIso) {
        ShiftHydrationAndStandingRecoveryEngine.parseForToday(
            state.settings[ShiftHydrationAndStandingRecoveryEngine.SETTINGS_KEY],
            todayIso,
        )
    }
    fun save(next: com.geist.commandcenter.data.ShiftHydrationRecoveryState) {
        viewModel.saveSetting(ShiftHydrationAndStandingRecoveryEngine.SETTINGS_KEY, ShiftHydrationAndStandingRecoveryEngine.encode(next))
    }

    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("10-Hr Shift Hydration & Standing Recovery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "${hyd.waterOz}/${hyd.targetOz} oz", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        LinearProgressIndicator(
            progress = { (hyd.waterOz.toFloat() / hyd.targetOz.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(12, 16, 24).forEach { oz ->
                Button(onClick = { save(hyd.copy(waterOz = hyd.waterOz + oz)) }, shape = CircleShape) { Text("+${oz}oz") }
            }
            FilterChip(
                selected = hyd.compressionSocks,
                onClick = { save(hyd.copy(compressionSocks = !hyd.compressionSocks)) },
                label = { Text("Compression Socks") },
            )
            FilterChip(
                selected = hyd.middayStretchDone,
                onClick = { save(hyd.copy(middayStretchDone = !hyd.middayStretchDone)) },
                label = { Text("Midday Stretch") },
            )
        }
    }
}

// 14.2 · Work: Clinic Potluck & Provider Appreciation Tracker
@Composable
fun ClinicPotluckAndAppreciationCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val events = remember(state.settings[ClinicPotluckAndAppreciationEngine.SETTINGS_KEY]) {
        ClinicPotluckAndAppreciationEngine.parseEvents(state.settings[ClinicPotluckAndAppreciationEngine.SETTINGS_KEY])
    }
    var clinicDraft by remember { mutableStateOf(state.clinics.firstOrNull()?.name ?: "Exeter (Reading)") }
    var dishDraft by remember { mutableStateOf("") }

    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Icon(Icons.Default.Work, contentDescription = null, tint = Forest800)
            Text("Clinic Potluck & Appreciation Tracker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "${events.size} Logged", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        events.forEach { ev ->
            TonalListTile {
                Column {
                    Text("${ev.dateIso} · ${ev.clinicName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text(ev.dishBrought, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        ModernTextField(value = clinicDraft, onValueChange = { clinicDraft = it }, label = "Clinic Office", modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = dishDraft, onValueChange = { dishDraft = it }, label = "Dish Brought", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (dishDraft.isNotBlank()) {
                        val added = ClinicPotluckEvent(
                            id = "cp-${System.currentTimeMillis()}",
                            dateIso = LocalDate.now().toString(),
                            clinicName = clinicDraft.trim().ifBlank { "Exeter (Reading)" },
                            dishBrought = dishDraft.trim(),
                            gearNote = "Label lid & serving spoon",
                        )
                        viewModel.saveSetting(
                            ClinicPotluckAndAppreciationEngine.SETTINGS_KEY,
                            ClinicPotluckAndAppreciationEngine.encodeEvents(listOf(added) + events),
                        )
                        dishDraft = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Log") }
        }
    }
}

// 11.3 · Scouting: Patrol Dutch-Oven & Campfire Recipe Scaler (4–24 Scouts)
@Composable
fun PatrolDutchOvenRecipeScalerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val (scoutCount, recipeId) = remember(state.settings[PatrolDutchOvenRecipeScalerEngine.SETTINGS_KEY]) {
        PatrolDutchOvenRecipeScalerEngine.parseConfig(state.settings[PatrolDutchOvenRecipeScalerEngine.SETTINGS_KEY])
    }
    val plan = remember(scoutCount, recipeId) {
        PatrolDutchOvenRecipeScalerEngine.scaleRecipe(scoutCount, recipeId)
    }

    BentoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Forest800)
            Text("Patrol Dutch-Oven Scaler (${plan.scoutCount} Scouts)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            PatrolDutchOvenRecipeScalerEngine.RECIPES.forEach { r ->
                FilterChip(
                    selected = plan.recipeId == r.id,
                    onClick = {
                        viewModel.saveSetting(
                            PatrolDutchOvenRecipeScalerEngine.SETTINGS_KEY,
                            PatrolDutchOvenRecipeScalerEngine.encodeConfig(scoutCount, r.id),
                        )
                    },
                    label = { Text(r.name.substringBefore(" (")) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(4, 8, 12, 16, 20, 24).forEach { cnt ->
                FilterChip(
                    selected = plan.scoutCount == cnt,
                    onClick = {
                        viewModel.saveSetting(
                            PatrolDutchOvenRecipeScalerEngine.SETTINGS_KEY,
                            PatrolDutchOvenRecipeScalerEngine.encodeConfig(cnt, plan.recipeId),
                        )
                    },
                    label = { Text("$cnt Scouts") },
                )
            }
        }
        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${plan.ovens12InchNeeded}× 12\" Oven · ${plan.bakeTempF}°F (${plan.topBriquettesPerOven} top / ${plan.bottomBriquettesPerOven} bottom coals)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                plan.scaledIngredients.forEach { ing ->
                    Text("• ${ing.scaledQty} ${ing.unit} — ${ing.item}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// 12.3 · Scouting: Campout Grubmaster Budget & $4–$5/Meal Splitter
@Composable
fun CampoutGrubmasterCostSplitterCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val eval = remember(state.settings[CampoutGrubmasterCostSplitterEngine.SETTINGS_KEY]) {
        CampoutGrubmasterCostSplitterEngine.parseAndEvaluate(state.settings[CampoutGrubmasterCostSplitterEngine.SETTINGS_KEY])
    }
    var scoutsDraft by remember(eval.scouts) { mutableStateOf(eval.scouts.toString()) }
    var mealsDraft by remember(eval.meals) { mutableStateOf(eval.meals.toString()) }
    var budgetDraft by remember(eval.totalBudgetUsd) { mutableStateOf(eval.totalBudgetUsd.toString()) }

    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Campout Grubmaster Cost Splitter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "${CommuteMath.formatUsd(eval.perMealUsd)}/meal", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = scoutsDraft, onValueChange = { scoutsDraft = it }, label = "Scouts", modifier = Modifier.weight(1f))
            ModernTextField(value = mealsDraft, onValueChange = { mealsDraft = it }, label = "Meals", modifier = Modifier.weight(1f))
            ModernTextField(value = budgetDraft, onValueChange = { budgetDraft = it }, label = "Total USD", modifier = Modifier.weight(1f))
        }
        Button(
            onClick = {
                viewModel.saveSetting(
                    CampoutGrubmasterCostSplitterEngine.SETTINGS_KEY,
                    CampoutGrubmasterCostSplitterEngine.encode(
                        scoutsDraft.toIntOrNull() ?: 10,
                        mealsDraft.toIntOrNull() ?: 4,
                        budgetDraft.toDoubleOrNull() ?: 180.0,
                    ),
                )
            },
            shape = CircleShape,
        ) { Text("Recalculate Per-Scout Split") }
        TonalListTile {
            Text(eval.verdictLine, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
    }
}

// 13.3 · Scouting: Trail Food Calorie-to-Weight & Bear-Bag Hang Checklist
@Composable
fun TrailFoodCalorieWeightAndBearBagCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val st = remember(state.settings[TrailFoodCalorieWeightAndBearBagEngine.SETTINGS_KEY]) {
        TrailFoodCalorieWeightAndBearBagEngine.parse(state.settings[TrailFoodCalorieWeightAndBearBagEngine.SETTINGS_KEY])
    }
    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Icon(Icons.Default.Explore, contentDescription = null, tint = Forest800)
            Text("Trail Food Density & Bear-Bag Hang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "${st.caloriesPerOunce} cal/oz", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        TrailFoodCalorieWeightAndBearBagEngine.BEAR_BAG_CHECKS.forEachIndexed { idx, lbl ->
            val key = "bb-$idx"
            val done = st.checks[key] == true
            TonalListTile(
                onClick = {
                    val next = st.copy(checks = st.checks.toMutableMap().apply { put(key, !done) })
                    viewModel.saveSetting(TrailFoodCalorieWeightAndBearBagEngine.SETTINGS_KEY, TrailFoodCalorieWeightAndBearBagEngine.encode(next))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = null)
                    Text(lbl, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// 14.3 · Scouting: Blue & Gold / Court of Honor Potluck Sign-Up
@Composable
fun BlueGoldAndCohPotluckSignupCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val st = remember(state.settings[BlueGoldAndCohPotluckSignupEngine.SETTINGS_KEY]) {
        BlueGoldAndCohPotluckSignupEngine.parse(state.settings[BlueGoldAndCohPotluckSignupEngine.SETTINGS_KEY])
    }
    var dishDraft by remember(st.familyDish) { mutableStateOf(st.familyDish) }

    BentoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Forest800)
            Text("Blue & Gold / COH Potluck Sign-Up", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = dishDraft, onValueChange = { dishDraft = it }, label = "Geist Family Dish", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    viewModel.saveSetting(
                        BlueGoldAndCohPotluckSignupEngine.SETTINGS_KEY,
                        BlueGoldAndCohPotluckSignupEngine.encode(st.copy(familyDish = dishDraft.trim())),
                    )
                },
                shape = CircleShape,
            ) { Text("Save") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = st.servingGearChecked,
                onClick = {
                    viewModel.saveSetting(
                        BlueGoldAndCohPotluckSignupEngine.SETTINGS_KEY,
                        BlueGoldAndCohPotluckSignupEngine.encode(st.copy(servingGearChecked = !st.servingGearChecked)),
                    )
                },
                label = { Text("Serving Spoon & Rack") },
            )
            FilterChip(
                selected = st.allergyCardChecked,
                onClick = {
                    viewModel.saveSetting(
                        BlueGoldAndCohPotluckSignupEngine.SETTINGS_KEY,
                        BlueGoldAndCohPotluckSignupEngine.encode(st.copy(allergyCardChecked = !st.allergyCardChecked)),
                    )
                },
                label = { Text("Allergy Tent Card") },
            )
        }
    }
}

// 11.4 · Driving: Monthly Commute Fuel vs. Mileage Reimbursement Net Profit Bar Chart
@Composable
fun MonthlyFuelVsReimbursementChartCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rows = remember(state.shifts, state.settings) {
        MonthlyFuelVsReimbursementChartEngine.computeMonthlyBars(state.shifts, state.settings)
    }
    val (mpg, gas) = remember(state.settings[MonthlyFuelVsReimbursementChartEngine.SETTINGS_KEY]) {
        MonthlyFuelVsReimbursementChartEngine.parseConfig(state.settings[MonthlyFuelVsReimbursementChartEngine.SETTINGS_KEY])
    }
    val maxVal = remember(rows) { rows.maxOfOrNull { kotlin.math.max(it.reimbEarnedUsd, it.estimatedFuelUsd) }?.coerceAtLeast(100.0) ?: 100.0 }

    BentoCard {
        Text("Monthly Fuel vs. Mileage Reimbursement Profit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30.0, 32.0, 34.0).forEach { m ->
                FilterChip(
                    selected = kotlin.math.abs(mpg - m) < 1.0,
                    onClick = {
                        viewModel.saveSetting(
                            MonthlyFuelVsReimbursementChartEngine.SETTINGS_KEY,
                            MonthlyFuelVsReimbursementChartEngine.encodeConfig(m, gas),
                        )
                    },
                    label = { Text("${m.toInt()} MPG") },
                )
            }
        }
        rows.forEach { r ->
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${r.yearMonth} (${r.carMiles} mi) · Net After Gas: +${CommuteMath.formatUsd(r.netTaxFreeProfitUsd)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text("Reimb ${CommuteMath.formatUsd(r.reimbEarnedUsd)} vs. Est Fuel ${CommuteMath.formatUsd(r.estimatedFuelUsd)}", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { (r.reimbEarnedUsd / maxVal).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

// 12.4 · Driving: Dual-Kia Trunk Grocery & Cooler Loadout
@Composable
fun DualKiaTrunkGroceryLoadoutCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val (veh, checks) = remember(state.settings[DualKiaTrunkGroceryLoadoutEngine.SETTINGS_KEY]) {
        DualKiaTrunkGroceryLoadoutEngine.parse(state.settings[DualKiaTrunkGroceryLoadoutEngine.SETTINGS_KEY])
    }
    BentoCard {
        Text("Dual-Kia Trunk Grocery & Cooler Loadout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("kia-2016" to "🍎 2016 Kia Soul", "kia-2023" to "🧭 2023 Kia Soul").forEach { (id, lbl) ->
                FilterChip(
                    selected = veh == id,
                    onClick = {
                        viewModel.saveSetting(DualKiaTrunkGroceryLoadoutEngine.SETTINGS_KEY, DualKiaTrunkGroceryLoadoutEngine.encode(id, checks))
                    },
                    label = { Text(lbl) },
                )
            }
        }
        DualKiaTrunkGroceryLoadoutEngine.ITEMS.forEachIndexed { idx, item ->
            val key = "$veh-$idx"
            val done = checks[key] == true
            TonalListTile(
                onClick = {
                    val next = checks.toMutableMap().apply { put(key, !done) }
                    viewModel.saveSetting(DualKiaTrunkGroceryLoadoutEngine.SETTINGS_KEY, DualKiaTrunkGroceryLoadoutEngine.encode(veh, next))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = null)
                    Text(item, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// 13.4 · Driving: Sunday Kids' Backseat Cleanout & Sports-Bag Odor Reset
@Composable
fun SundayBackseatCleanoutAndGearResetCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val (lastIso, checks) = remember(state.settings[SundayBackseatCleanoutAndGearResetEngine.SETTINGS_KEY]) {
        SundayBackseatCleanoutAndGearResetEngine.parse(state.settings[SundayBackseatCleanoutAndGearResetEngine.SETTINGS_KEY])
    }
    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Sunday Kids' Backseat & Sports-Bag Reset", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            if (lastIso.isNotBlank()) {
                StatusCapsule(text = "✓ $lastIso", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
            }
        }
        SundayBackseatCleanoutAndGearResetEngine.STEPS.forEachIndexed { idx, step ->
            val key = "bs-$idx"
            val done = checks[key] == true
            TonalListTile(
                onClick = {
                    val next = checks.toMutableMap().apply { put(key, !done) }
                    viewModel.saveSetting(SundayBackseatCleanoutAndGearResetEngine.SETTINGS_KEY, SundayBackseatCleanoutAndGearResetEngine.encode(lastIso, next))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = null)
                    Text(step, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Button(
            onClick = {
                val allDone = SundayBackseatCleanoutAndGearResetEngine.STEPS.indices.associate { "bs-$it" to true }
                viewModel.saveSetting(
                    SundayBackseatCleanoutAndGearResetEngine.SETTINGS_KEY,
                    SundayBackseatCleanoutAndGearResetEngine.encode(LocalDate.now().toString(), allDone),
                )
            },
            shape = CircleShape,
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("Stamp Sunday Sweep Complete")
        }
    }
}

// 14.4 · Driving: Fast Curbside Pickup Timer & Hot-Food Trunk Anchor
@Composable
fun FastCurbsidePickupTimerAndAnchorCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val st = remember(state.settings[FastCurbsidePickupTimerAndAnchorEngine.SETTINGS_KEY]) {
        FastCurbsidePickupTimerAndAnchorEngine.parse(state.settings[FastCurbsidePickupTimerAndAnchorEngine.SETTINGS_KEY])
    }
    var bayDraft by remember(st.baySpot) { mutableStateOf(st.baySpot) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(st.arrivedEpochMs) {
        while (st.arrivedEpochMs > 0L) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val elapsedSec = if (st.arrivedEpochMs > 0L) ((nowMs - st.arrivedEpochMs) / 1000L).coerceAtLeast(0L) else 0L
    val timerLabel = String.format(Locale.US, "%d:%02d", elapsedSec / 60L, elapsedSec % 60L)

    BentoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Schedule, contentDescription = null, tint = Forest800)
            Text("Curbside Pickup Timer & Trunk Anchor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = bayDraft, onValueChange = { bayDraft = it }, label = "Curbside Bay / Spot", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    val nextEpoch = if (st.arrivedEpochMs > 0L) 0L else System.currentTimeMillis()
                    viewModel.saveSetting(
                        FastCurbsidePickupTimerAndAnchorEngine.SETTINGS_KEY,
                        FastCurbsidePickupTimerAndAnchorEngine.encode(st.copy(baySpot = bayDraft, arrivedEpochMs = nextEpoch)),
                    )
                },
                shape = CircleShape,
            ) { Text(if (st.arrivedEpochMs > 0L) "Stop ($timerLabel)" else "Start Timer") }
        }
        TonalListTile {
            Text("🍕 Hot-Food Trunk Anchor: ${st.anchorNote}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

// 11.5 · PlayStation Hub: 30-Minute Weeknight Session Game Picker
@Composable
fun Ps5ThirtyMinuteWeeknightPickerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val mins = remember(state.settings[Ps5ThirtyMinuteWeeknightPickerEngine.SETTINGS_KEY]) {
        Ps5ThirtyMinuteWeeknightPickerEngine.parseMinutes(state.settings[Ps5ThirtyMinuteWeeknightPickerEngine.SETTINGS_KEY])
    }
    val matches = remember(mins) { Ps5ThirtyMinuteWeeknightPickerEngine.matchingSessions(mins) }

    BentoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.SportsEsports, contentDescription = null, tint = Forest800)
            Text("30-Minute Weeknight PS5 Session Picker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf(15, 25, 30, 45, 60).forEach { m ->
                FilterChip(
                    selected = mins == m,
                    onClick = {
                        viewModel.saveSetting(
                            Ps5ThirtyMinuteWeeknightPickerEngine.SETTINGS_KEY,
                            Ps5ThirtyMinuteWeeknightPickerEngine.encodeMinutes(m),
                        )
                    },
                    label = { Text("${m}m Left") },
                )
            }
        }
        matches.take(5).forEach { opt ->
            TonalListTile {
                Column {
                    Text(opt.gameTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text(opt.biteSizedObjective, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// 12.5 · PlayStation Hub: MLB The Show 26 Batting, Rotation & Bullpen Planner
@Composable
fun Mlb26BattingRotationBullpenCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val mlb = remember(state.settings[Mlb26BattingRotationBullpenEngine.SETTINGS_KEY]) {
        Mlb26BattingRotationBullpenEngine.parse(state.settings[Mlb26BattingRotationBullpenEngine.SETTINGS_KEY])
    }
    val nextSp = mlb.rotation[mlb.rotationNextSpot % mlb.rotation.size]

    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("MLB The Show 26 · Phillies Lineup & Bullpen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = nextSp.substringBefore(" ("), containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("⚾ 1–9 Phillies Batting Order", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                mlb.battingOrder.forEach { b -> Text(b, style = MaterialTheme.typography.bodySmall) }
            }
        }
        Button(
            onClick = {
                val next = mlb.copy(
                    rotationNextSpot = (mlb.rotationNextSpot + 1) % mlb.rotation.size,
                    bullpen = mlb.bullpen.map { it.copy(staminaPct = (it.staminaPct + 15).coerceAtMost(100)) },
                )
                viewModel.saveSetting(Mlb26BattingRotationBullpenEngine.SETTINGS_KEY, Mlb26BattingRotationBullpenEngine.encode(next))
            },
            shape = CircleShape,
        ) { Text("Advance Starter (+15% Bullpen Rest)") }
    }
}

// 13.5 · PlayStation Hub: CFB 27 Custom Conference Realignment Sandbox
@Composable
fun Cfb27ConferenceRealignmentCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val cfb = remember(state.settings[Cfb27ConferenceRealignmentEngine.SETTINGS_KEY]) {
        Cfb27ConferenceRealignmentEngine.parse(state.settings[Cfb27ConferenceRealignmentEngine.SETTINGS_KEY])
    }
    var newRival by remember { mutableStateOf("") }

    fun save(next: com.geist.commandcenter.data.Cfb27RealignmentState) {
        viewModel.saveSetting(Cfb27ConferenceRealignmentEngine.SETTINGS_KEY, Cfb27ConferenceRealignmentEngine.encode(next))
    }

    BentoCard {
        Text("CFB 27 Custom Conference & Protected Rivalries", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(8, 9).forEach { g ->
                FilterChip(
                    selected = cfb.confGamesCount == g,
                    onClick = { save(cfb.copy(confGamesCount = g)) },
                    label = { Text("$g Conf Games") },
                )
            }
        }
        cfb.rivalries.forEach { riv ->
            TonalListTile(
                onClick = {
                    save(cfb.copy(rivalries = cfb.rivalries.map { if (it.id == riv.id) it.copy(lockedAnnual = !it.lockedAnnual) else it }))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = riv.lockedAnnual, onCheckedChange = null)
                    Column {
                        Text(riv.matchup, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(riv.trophyOrTag, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newRival, onValueChange = { newRival = it }, label = "Add Protected Rivalry", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (newRival.isNotBlank()) {
                        val added = Cfb27ProtectedRivalry("riv-${System.currentTimeMillis()}", newRival.trim(), "Custom Dynasty Rule", true)
                        save(cfb.copy(rivalries = listOf(added) + cfb.rivalries))
                        newRival = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Lock") }
        }
    }
}

// 14.5 · PlayStation Hub: Spider-Man 2 Suit Tech, Gadgets & Photo-Mode Prompts
@Composable
fun SpiderMan2SuitGadgetPhotoCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val checks = remember(state.settings[SpiderMan2SuitGadgetPhotoEngine.SETTINGS_KEY]) {
        SpiderMan2SuitGadgetPhotoEngine.parseChecks(state.settings[SpiderMan2SuitGadgetPhotoEngine.SETTINGS_KEY])
    }
    val doneCnt = SpiderMan2SuitGadgetPhotoEngine.ITEMS.indices.count { checks["sm2-$it"] == true }

    BentoCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Spider-Man 2 · Suit Tech, Gadgets & Photo Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "$doneCnt/${SpiderMan2SuitGadgetPhotoEngine.ITEMS.size}", containerColor = Gold500.copy(alpha = 0.25f), contentColor = Forest800)
        }
        SpiderMan2SuitGadgetPhotoEngine.ITEMS.forEachIndexed { idx, lbl ->
            val key = "sm2-$idx"
            val done = checks[key] == true
            TonalListTile(
                onClick = {
                    val next = checks.toMutableMap().apply { put(key, !done) }
                    viewModel.saveSetting(SpiderMan2SuitGadgetPhotoEngine.SETTINGS_KEY, SpiderMan2SuitGadgetPhotoEngine.encodeChecks(next))
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = null)
                    Text(lbl, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// Waves 11–14 · 2023 Kia Soul 10.25" Android Auto Mirror Preview Card
@Composable
fun AndroidAutoWaves11To14MirrorCard(
    state: GeistUiState,
) {
    val dinnerRow = remember(state.settings) { AndroidAutoWaves11To14Engine.buildDinnerAndMissingGroceriesCarRow(state.settings) }
    val coolerRow = remember(state.settings) { AndroidAutoWaves11To14Engine.buildTournamentCoolerCarRow(state.settings) }
    val takeoutRow = remember(state.settings) { AndroidAutoWaves11To14Engine.buildTakeoutPickupWindowCarRow(state.settings) }

    BentoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Forest800)
            Column {
                Text("Android Auto Waves 11–14 Kitchen & Pickup Deck", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text("2023 Kia Soul 10.25\" (<uses name=\"media\" />): Dinner, Grocery Detours, Coolers & Takeout", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        listOf(dinnerRow, coolerRow, takeoutRow).forEach { row ->
            TonalListTile {
                Column {
                    Text(row.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    Text(row.subtitle, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
