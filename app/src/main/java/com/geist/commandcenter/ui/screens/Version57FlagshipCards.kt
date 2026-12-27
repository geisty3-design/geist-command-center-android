package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.CampoutDutyAndGrubPlan
import com.geist.commandcenter.data.CampoutDutyAndGrubPlannerEngine
import com.geist.commandcenter.data.ClinicArrivalAndScrubsVaultEngine
import com.geist.commandcenter.data.ClinicArrivalVaultEntry
import com.geist.commandcenter.data.ClinicProcedureTallyEngine
import com.geist.commandcenter.data.DailyClinicProcedureTally
import com.geist.commandcenter.data.DualKiaSeasonalLifecycleEngine
import com.geist.commandcenter.data.HouseholdBillsAndAutopayEngine
import com.geist.commandcenter.data.HouseholdRecurringBill
import com.geist.commandcenter.data.YouthGearAndUniformReadinessEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

private fun copyV57Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. WORK -> SHIFTS PLANNERS: 51-CLINIC ARRIVAL, SCRUBS & BUILDING ACCESS VAULT
// ============================================================================

@Composable
fun ClinicArrivalAndScrubsVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultClinicId: String = "exeter",
) {
    val todayIso = remember { LocalDate.now().toString() }
    val smartClinicId = remember(state.shifts, todayIso, defaultClinicId) {
        ClinicArrivalAndScrubsVaultEngine.resolveNextOrTodayShiftClinicId(
            shifts = state.shifts,
            todayIso = todayIso,
            fallbackClinicId = defaultClinicId,
        )
    }
    var selectedClinicId by remember(smartClinicId) { mutableStateOf(smartClinicId) }
    val rawVault = state.settings[ClinicArrivalAndScrubsVaultEngine.SETTINGS_KEY]
    val vaultMap = remember(rawVault) { ClinicArrivalAndScrubsVaultEngine.parseVault(rawVault) }
    val entry = vaultMap[selectedClinicId] ?: ClinicArrivalAndScrubsVaultEngine.defaultForClinic(selectedClinicId)
    val clinicName = state.clinics.firstOrNull { it.id == selectedClinicId }?.name ?: selectedClinicId

    var editing by remember(selectedClinicId) { mutableStateOf(false) }
    var scrubDraft by remember(entry) { mutableStateOf(entry.scrubRule) }
    var doorDraft by remember(entry) { mutableStateOf(entry.doorEntryNote) }
    var parkDraft by remember(entry) { mutableStateOf(entry.parkingNote) }
    var breakDraft by remember(entry) { mutableStateOf(entry.breakroomNote) }
    var wifiDraft by remember(entry) { mutableStateOf(entry.chartingWifiNote) }
    var leadDraft by remember(entry) { mutableStateOf(entry.leadContactNote) }

    CollapsibleBentoCard(
        title = "Clinic Arrival, Scrubs & Access Vault",
        subtitle = "Staff door entry, parking row, scrubs, breakroom & charting setup per office",
        badgeText = clinicName,
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.clinics.forEach { clinic ->
                FilterChip(
                    selected = clinic.id == selectedClinicId,
                    onClick = { selectedClinicId = clinic.id },
                    label = { Text(clinic.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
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
                    Text(
                        text = "$clinicName Arrival Sheet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    OutlinedButton(
                        onClick = { editing = !editing },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (editing) "Close" else "Edit", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Text("👕 Scrubs / Dress: ${entry.scrubRule}", style = MaterialTheme.typography.bodySmall)
                Text("🚪 Staff Door / Keypad: ${entry.doorEntryNote}", style = MaterialTheme.typography.bodySmall)
                Text("🅿️ Staff Parking: ${entry.parkingNote}", style = MaterialTheme.typography.bodySmall)
                Text("☕ Breakroom: ${entry.breakroomNote}", style = MaterialTheme.typography.bodySmall)
                Text("💻 Wi-Fi & Charting: ${entry.chartingWifiNote}", style = MaterialTheme.typography.bodySmall)
                Text("🩺 Office Lead / Pod: ${entry.leadContactNote}", style = MaterialTheme.typography.bodySmall)
            }
        }

        if (editing) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(value = scrubDraft, onValueChange = { scrubDraft = it }, label = "Scrubs / Dress Rule", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = doorDraft, onValueChange = { doorDraft = it }, label = "Staff Door / Entry Note", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = parkDraft, onValueChange = { parkDraft = it }, label = "Employee Parking Note", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = breakDraft, onValueChange = { breakDraft = it }, label = "Breakroom / Fridge Note", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = wifiDraft, onValueChange = { wifiDraft = it }, label = "Wi-Fi & Charting Terminal Note", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = leadDraft, onValueChange = { leadDraft = it }, label = "Lead CCMA / Front Desk Contact", modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        val nextJson = ClinicArrivalAndScrubsVaultEngine.upsertEntry(
                            rawJson = rawVault,
                            updated = ClinicArrivalVaultEntry(
                                clinicId = selectedClinicId,
                                scrubRule = scrubDraft.trim(),
                                doorEntryNote = doorDraft.trim(),
                                parkingNote = parkDraft.trim(),
                                breakroomNote = breakDraft.trim(),
                                chartingWifiNote = wifiDraft.trim(),
                                leadContactNote = leadDraft.trim(),
                            ),
                        )
                        viewModel.saveSetting(ClinicArrivalAndScrubsVaultEngine.SETTINGS_KEY, nextJson)
                        editing = false
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save $clinicName Arrival Card", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ============================================================================
// 2. WORK -> CLOCK & SHIFTS: ZERO-PHI DAILY PROCEDURE & SPECIMEN TALLY CARD
// ============================================================================

@Composable
fun ClinicProcedureTallyCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultClinicId: String = "exeter",
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    var targetDateIso by remember { mutableStateOf(todayIso) }
    val activeClinic = remember(state.timeEntries, state.shifts, todayIso, defaultClinicId) {
        state.timeEntries.firstOrNull { it.isActive }?.clinicId
            ?: state.shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
            ?: defaultClinicId
    }
    var selectedClinicId by remember(activeClinic) { mutableStateOf(activeClinic) }

    val rawJson = state.settings[ClinicProcedureTallyEngine.SETTINGS_KEY]
    val records = remember(rawJson) { ClinicProcedureTallyEngine.parseRecords(rawJson) }
    val currentRow = remember(records, targetDateIso, selectedClinicId) {
        records.firstOrNull { it.dateIso == targetDateIso && it.clinicId == selectedClinicId }
            ?: DailyClinicProcedureTally(dateIso = targetDateIso, clinicId = selectedClinicId)
    }
    val rollup = remember(records, todayIso) { ClinicProcedureTallyEngine.summarize(records, todayIso) }
    val clinicName = state.clinics.firstOrNull { it.id == selectedClinicId }?.name ?: selectedClinicId

    fun updateCategory(cat: String, delta: Int, exact: Int? = null) {
        val next = ClinicProcedureTallyEngine.adjustCategory(
            records = records,
            dateIso = targetDateIso,
            clinicId = selectedClinicId,
            category = cat,
            delta = delta,
            exactOverride = exact,
        )
        viewModel.saveSetting(ClinicProcedureTallyEngine.SETTINGS_KEY, ClinicProcedureTallyEngine.encodeRecords(next))
    }

    CollapsibleBentoCard(
        title = "Zero-PHI Procedure & Specimen Tally",
        subtitle = "Biopsies, LN2 cryo, excisions, Mohs & double-checked path jars for annual review",
        badgeText = "${rollup.todayAssists} Today · ${rollup.ytdAssists} YTD",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DatePickerPill(
                label = "Shift Date",
                dateIso = targetDateIso,
                onDateSelected = { targetDateIso = it },
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Forest800,
                modifier = Modifier.weight(1f),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text("YTD VERIFIED JARS", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.ExtraBold)
                    Text("${rollup.ytdJarsVerified} jars · ${rollup.distinctClinicsSupportedYtd} offices", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.clinics.take(16).forEach { c ->
                FilterChip(
                    selected = c.id == selectedClinicId,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        val categories = listOf(
            Triple("biopsies", "Shave / Punch Biopsies", currentRow.biopsies),
            Triple("cryo", "Cryotherapy (LN2) Assists", currentRow.cryoAssists),
            Triple("excisions", "Excisions & Suture Removals", currentRow.excisionsSutures),
            Triple("mohs", "Mohs Surgery Stages", currentRow.mohsStages),
            Triple("injections", "Biologics / Kenalog / Patch", currentRow.injectionsPatch),
            Triple("jars", "Pathology Jars Double-Checked ✓", currentRow.pathologyJarsVerified),
        )

        categories.forEach { (key, label, count) ->
            var exactText by remember(targetDateIso, selectedClinicId, key, count) { mutableStateOf("") }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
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
                        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(-1, 1, 5).forEach { step ->
                                OutlinedButton(
                                    onClick = { updateCategory(key, step) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(if (step > 0) "+$step" else "$step", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            ModernTextField(
                                value = exactText,
                                onValueChange = { exactText = it },
                                label = "Exact",
                                modifier = Modifier.width(78.dp),
                            )
                            Button(
                                onClick = {
                                    val v = exactText.trim().toIntOrNull()
                                    if (v != null && v >= 0) {
                                        updateCategory(key, 0, exact = v)
                                        exactText = ""
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            ) {
                                Text("Set", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                copyV57Clip(
                    context,
                    "CCMA Clinical Volume Summary",
                    ClinicProcedureTallyEngine.buildAnnualReviewSummary(rollup, todayIso.take(4)),
                )
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Annual Review Clinical Volume ($clinicName · Zero-PHI)", fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================================
// 3. DRIVING -> GARAGE & ODO: DUAL-KIA SEASONAL & WEAR-PART LIFECYCLE CARD
// ============================================================================

@Composable
fun DualKiaSeasonalLifecycleCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val vehicle = state.vehicles.firstOrNull { it.id == activeVehicleId } ?: state.vehicles.firstOrNull() ?: return
    val settingKey = DualKiaSeasonalLifecycleEngine.settingKey(vehicle.id)
    val wearState = remember(state.settings[settingKey], vehicle.id, vehicle.odometer) {
        DualKiaSeasonalLifecycleEngine.parseState(state.settings[settingKey], vehicle.id, vehicle.odometer)
    }
    val todayIso = remember { LocalDate.now().toString() }
    val report = remember(wearState, vehicle.odometer, todayIso) {
        DualKiaSeasonalLifecycleEngine.audit(wearState, vehicle.odometer, todayIso)
    }

    var batteryYmDraft by remember(wearState.batteryInstalledYm) { mutableStateOf(wearState.batteryInstalledYm) }
    var wiperIsoDraft by remember(wearState.wiperReplacedIso) { mutableStateOf(wearState.wiperReplacedIso) }

    fun saveWear(next: com.geist.commandcenter.data.KiaWearLifecycleState) {
        viewModel.saveSetting(settingKey, DualKiaSeasonalLifecycleEngine.encodeState(next))
    }

    CollapsibleBentoCard(
        title = "${vehicle.name} · Tires, Battery, Brakes & PA Winter Readiness",
        subtitle = "32nds tread depth (PA 2/32\" inspection floor), brake mm, 12V battery age & air filters",
        badgeText = "${wearState.treadDepth32nds}/32\" · ${report.winterDoneCount}/${report.winterTotalCount} Winter",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.weight(1f),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("TIRE TREAD (${report.treadStatusBadge})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    Text("${wearState.treadDepth32nds}/32\"", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { saveWear(wearState.copy(treadDepth32nds = (wearState.treadDepth32nds - 1).coerceIn(1, 12))) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        ) { Text("-1") }
                        OutlinedButton(
                            onClick = { saveWear(wearState.copy(treadDepth32nds = (wearState.treadDepth32nds + 1).coerceIn(1, 12))) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        ) { Text("+1") }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.weight(1f),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("BRAKE PADS (${report.brakeStatusBadge})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    Text("${wearState.brakePadMm} mm", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { saveWear(wearState.copy(brakePadMm = (wearState.brakePadMm - 1).coerceIn(1, 12))) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        ) { Text("-1") }
                        OutlinedButton(
                            onClick = { saveWear(wearState.copy(brakePadMm = (wearState.brakePadMm + 1).coerceIn(1, 12))) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        ) { Text("+1") }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "12V Battery: ${report.batteryAgeMonths} mo old (${report.batteryStatusBadge}) · Cabin Filter: ${String.format(Locale.US, "%,d", report.cabinFilterMilesSince)} mi ago · Engine Filter: ${String.format(Locale.US, "%,d", report.engineFilterMilesSince)} mi ago",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(
                        value = batteryYmDraft,
                        onValueChange = { batteryYmDraft = it },
                        label = "12V Battery YYYY-MM",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = wiperIsoDraft,
                        onValueChange = { wiperIsoDraft = it },
                        label = "Wipers YYYY-MM-DD",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            saveWear(
                                wearState.copy(
                                    batteryInstalledYm = batteryYmDraft.trim().ifBlank { wearState.batteryInstalledYm },
                                    wiperReplacedIso = wiperIsoDraft.trim().ifBlank { wearState.wiperReplacedIso },
                                )
                            )
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Text("Save Dates", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { saveWear(wearState.copy(cabinAirFilterOdo = vehicle.odometer)) },
                        shape = CircleShape,
                    ) {
                        Text("Reset Cabin Filter @ ${vehicle.odometer}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Text("PA Winter & Long-Haul Readiness Checklist", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        val doneSet = remember(wearState.winterChecklistDonePipe) {
            wearState.winterChecklistDonePipe.split("|").toSet()
        }
        DualKiaSeasonalLifecycleEngine.WINTER_CHECKLIST_ITEMS.forEach { (key, label) ->
            val checked = key in doneSet
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { saveWear(DualKiaSeasonalLifecycleEngine.toggleChecklistItem(wearState, key)) },
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { saveWear(DualKiaSeasonalLifecycleEngine.toggleChecklistItem(wearState, key)) },
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = if (checked) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

// ============================================================================
// 4. SCOUTING -> OUTDOOR: CAMPOUT DUTY ROSTER & PATROL GRUB PLANNER CARD
// ============================================================================

@Composable
fun CampoutDutyAndGrubPlannerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[CampoutDutyAndGrubPlannerEngine.SETTINGS_KEY]
    val plans = remember(rawJson) { CampoutDutyAndGrubPlannerEngine.parsePlans(rawJson) }
    var selectedPlanId by remember(plans) { mutableStateOf(plans.first().id) }
    val activePlan = plans.firstOrNull { it.id == selectedPlanId } ?: plans.first()

    var editingMenu by remember(activePlan.id) { mutableStateOf(false) }
    var nameDraft by remember(activePlan) { mutableStateOf(activePlan.eventName) }
    var campDraft by remember(activePlan) { mutableStateOf(activePlan.campground) }
    var satBkDraft by remember(activePlan) { mutableStateOf(activePlan.saturdayBreakfast) }
    var satLnDraft by remember(activePlan) { mutableStateOf(activePlan.saturdayLunch) }
    var satDnDraft by remember(activePlan) { mutableStateOf(activePlan.saturdayDinner) }
    var cookDraft by remember(activePlan) { mutableStateOf(activePlan.headCook) }
    var cleanDraft by remember(activePlan) { mutableStateOf(activePlan.cleanupCrew) }
    var newGrocery by remember { mutableStateOf("") }
    var exactBudgetText by remember(activePlan.id) { mutableStateOf("") }

    fun savePlan(updated: CampoutDutyAndGrubPlan) {
        val next = plans.map { if (it.id == updated.id) updated else it }
        viewModel.saveSetting(CampoutDutyAndGrubPlannerEngine.SETTINGS_KEY, CampoutDutyAndGrubPlannerEngine.encodePlans(next))
    }

    CollapsibleBentoCard(
        title = "Campout Duty Roster & Patrol Grub Planner",
        subtitle = "HMSR / Kittatinny #5 weekend menu, 3-bucket duty crew & per-Scout grub budget",
        badgeText = "$${String.format(Locale.US, "%.2f", activePlan.perScoutFeeUsd)}/Scout",
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Forest800,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(activePlan.eventName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                Text("${activePlan.campground} · ${activePlan.weekendDateIso}", style = MaterialTheme.typography.bodySmall, color = Gold400)
                Text(
                    "${activePlan.headcount} Campers · Budget $${String.format(Locale.US, "%.2f", activePlan.totalGrubBudgetUsd)} → $${String.format(Locale.US, "%.2f", activePlan.perScoutFeeUsd)} per person",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Headcount & Grub Budget +/- Quick Controls
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Headcount: ${activePlan.headcount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { savePlan(activePlan.copy(headcount = (activePlan.headcount - 1).coerceAtLeast(1))) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        ) { Text("-1") }
                        OutlinedButton(
                            onClick = { savePlan(activePlan.copy(headcount = activePlan.headcount + 1)) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        ) { Text("+1") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(-10.0, -5.0, 5.0, 10.0).forEach { delta ->
                            OutlinedButton(
                                onClick = { savePlan(activePlan.copy(totalGrubBudgetUsd = (activePlan.totalGrubBudgetUsd + delta).coerceAtLeast(0.0))) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 2.dp),
                            ) {
                                Text(if (delta > 0) "+$${delta.toInt()}" else "-$${(-delta).toInt()}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ModernTextField(
                            value = exactBudgetText,
                            onValueChange = { exactBudgetText = it },
                            label = "Budget $",
                            modifier = Modifier.width(86.dp),
                        )
                        Button(
                            onClick = {
                                val b = exactBudgetText.trim().toDoubleOrNull()
                                if (b != null && b >= 0.0) {
                                    savePlan(activePlan.copy(totalGrubBudgetUsd = b))
                                    exactBudgetText = ""
                                }
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                        ) { Text("Set", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Weekend Menu & Duty Roster", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    OutlinedButton(onClick = { editingMenu = !editingMenu }, shape = CircleShape, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        Text(if (editingMenu) "Close" else "Edit Menu / Duty", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text("• Sat Breakfast: ${activePlan.saturdayBreakfast}", style = MaterialTheme.typography.bodySmall)
                Text("• Sat Lunch: ${activePlan.saturdayLunch}", style = MaterialTheme.typography.bodySmall)
                Text("• Sat Dinner: ${activePlan.saturdayDinner}", style = MaterialTheme.typography.bodySmall)
                Text("• Cook: ${activePlan.headCook} · Cleanup: ${activePlan.cleanupCrew}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }

        if (editingMenu) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(value = nameDraft, onValueChange = { nameDraft = it }, label = "Campout Title", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = campDraft, onValueChange = { campDraft = it }, label = "Campground (e.g. HMSR)", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = satBkDraft, onValueChange = { satBkDraft = it }, label = "Saturday Breakfast", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = satLnDraft, onValueChange = { satLnDraft = it }, label = "Saturday Lunch", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = satDnDraft, onValueChange = { satDnDraft = it }, label = "Saturday Dinner", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = cookDraft, onValueChange = { cookDraft = it }, label = "Head Cook Assignment", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = cleanDraft, onValueChange = { cleanDraft = it }, label = "3-Bucket Cleanup Assignment", modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        savePlan(
                            activePlan.copy(
                                eventName = nameDraft.trim().ifBlank { activePlan.eventName },
                                campground = campDraft.trim(),
                                saturdayBreakfast = satBkDraft.trim(),
                                saturdayLunch = satLnDraft.trim(),
                                saturdayDinner = satDnDraft.trim(),
                                headCook = cookDraft.trim(),
                                cleanupCrew = cleanDraft.trim(),
                            )
                        )
                        editingMenu = false
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) { Text("Save Menu & Duty Roster", fontWeight = FontWeight.Bold) }
            }
        }

        Text("Patrol Grub Shopping List (${activePlan.packedSet().size}/${activePlan.groceryItems().size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        val bought = activePlan.packedSet()
        activePlan.groceryItems().forEach { item ->
            val isDone = item in bought
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { savePlan(CampoutDutyAndGrubPlannerEngine.toggleGroceryBought(activePlan, item)) },
            ) {
                Checkbox(checked = isDone, onCheckedChange = { savePlan(CampoutDutyAndGrubPlannerEngine.toggleGroceryBought(activePlan, item)) })
                Text(item, style = MaterialTheme.typography.bodySmall, textDecoration = if (isDone) TextDecoration.LineThrough else null)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newGrocery, onValueChange = { newGrocery = it }, label = "Add Grub Item", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (newGrocery.isNotBlank()) {
                        savePlan(CampoutDutyAndGrubPlannerEngine.addGroceryItem(activePlan, newGrocery))
                        newGrocery = ""
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF0F241A)),
            ) { Text("+ Add", fontWeight = FontWeight.ExtraBold) }
        }

        OutlinedButton(
            onClick = {
                copyV57Clip(
                    context,
                    "Campout Duty & Grub Sheet",
                    CampoutDutyAndGrubPlannerEngine.buildShareableDutyAndGrubSheet(activePlan),
                )
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Campout Menu, Duty Roster & Per-Scout Fee", fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================================
// 5. FAMILY -> SPORTS: AUBREE & CHASE GEAR BAG, JERSEY & INSTRUMENT READINESS
// ============================================================================

@Composable
fun YouthGearAndUniformReadinessCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawJson = state.settings[YouthGearAndUniformReadinessEngine.SETTINGS_KEY]
    val lockers = remember(rawJson) { YouthGearAndUniformReadinessEngine.parseLockers(rawJson) }
    var selectedLockerId by remember(lockers) { mutableStateOf(lockers.first().id) }
    val active = lockers.firstOrNull { it.id == selectedLockerId } ?: lockers.first()

    var newItemText by remember { mutableStateOf("") }
    var editingSizes by remember(active.id) { mutableStateOf(false) }
    var jerseyDraft by remember(active) { mutableStateOf(active.jerseyOrUniformLabel) }
    var shoeDraft by remember(active) { mutableStateOf(active.shoeOrCleatSize) }
    var specDraft by remember(active) { mutableStateOf(active.equipmentSpecNote) }

    fun saveLocker(updated: com.geist.commandcenter.data.YouthGearBagLocker) {
        val next = lockers.map { if (it.id == updated.id) updated else it }
        viewModel.saveSetting(YouthGearAndUniformReadinessEngine.SETTINGS_KEY, YouthGearAndUniformReadinessEngine.encodeLockers(next))
    }

    CollapsibleBentoCard(
        title = "Aubree & Chase Gear Bag, Jersey & Band Readiness",
        subtitle = "Pre-game & marching band equipment check + uniform/cleat size reference",
        badgeText = "${active.packedCount}/${active.items().size} Packed",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            lockers.forEach { l ->
                FilterChip(
                    selected = l.id == active.id,
                    onClick = { selectedLockerId = l.id },
                    label = { Text(l.bagTitle.substringAfter("· ").ifBlank { l.bagTitle }, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(active.bagTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { editingSizes = !editingSizes }, shape = CircleShape, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        Text(if (editingSizes) "Close" else "Sizes", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text("👕 Uniform / Jersey: ${active.jerseyOrUniformLabel}", style = MaterialTheme.typography.bodySmall)
                Text("👟 Footwear / Cleats: ${active.shoeOrCleatSize}", style = MaterialTheme.typography.bodySmall)
                Text("🎒 Gear / Instrument: ${active.equipmentSpecNote}", style = MaterialTheme.typography.bodySmall)
            }
        }

        if (editingSizes) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(value = jerseyDraft, onValueChange = { jerseyDraft = it }, label = "Jersey # / Uniform Size", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = shoeDraft, onValueChange = { shoeDraft = it }, label = "Cleat / Marching Shoe Size", modifier = Modifier.fillMaxWidth())
                ModernTextField(value = specDraft, onValueChange = { specDraft = it }, label = "Glove / Bat / Instrument Spec", modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        saveLocker(
                            active.copy(
                                jerseyOrUniformLabel = jerseyDraft.trim(),
                                shoeOrCleatSize = shoeDraft.trim(),
                                equipmentSpecNote = specDraft.trim(),
                            )
                        )
                        editingSizes = false
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) { Text("Save Sizes & Specs", fontWeight = FontWeight.Bold) }
            }
        }

        val packedSet = active.packedSet()
        active.items().forEach { item ->
            val packed = item in packedSet
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { saveLocker(YouthGearAndUniformReadinessEngine.togglePackedItem(active, item)) },
            ) {
                Checkbox(checked = packed, onCheckedChange = { saveLocker(YouthGearAndUniformReadinessEngine.togglePackedItem(active, item)) })
                Text(item, style = MaterialTheme.typography.bodySmall, textDecoration = if (packed) TextDecoration.LineThrough else null)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newItemText, onValueChange = { newItemText = it }, label = "Add Bag Item", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (newItemText.isNotBlank()) {
                        saveLocker(YouthGearAndUniformReadinessEngine.addBagItem(active, newItemText))
                        newItemText = ""
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF0F241A)),
            ) { Text("+ Add", fontWeight = FontWeight.ExtraBold) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { saveLocker(YouthGearAndUniformReadinessEngine.packAllOrReset(active, packAll = true)) },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) { Text("Pack All ✓", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { saveLocker(YouthGearAndUniformReadinessEngine.packAllOrReset(active, packAll = false)) },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) { Text("Reset for Next Game", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
        }
    }
}

// ============================================================================
// 6. FAMILY -> MEALS & DUES / TODAY: HOUSEHOLD RECURRING BILLS & AUTOPAY CARD
// ============================================================================

@Composable
fun HouseholdBillsAndAutopayCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[HouseholdBillsAndAutopayEngine.SETTINGS_KEY]
    val bills = remember(rawJson) { HouseholdBillsAndAutopayEngine.parseBills(rawJson) }
    val digest = remember(bills, todayIso) { HouseholdBillsAndAutopayEngine.evaluateDigest(bills, todayIso) }

    var showAddBill by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newAmt by remember { mutableStateOf("") }
    var newDay by remember { mutableStateOf("15") }
    var newAutoPay by remember { mutableStateOf(true) }

    fun saveBills(next: List<HouseholdRecurringBill>) {
        viewModel.saveSetting(HouseholdBillsAndAutopayEngine.SETTINGS_KEY, HouseholdBillsAndAutopayEngine.encodeBills(next))
    }

    CollapsibleBentoCard(
        title = "Household Recurring Bills & Auto-Pay Calendar",
        subtitle = "State Farm monthly policy, utilities & family bills aligned with biweekly paydays",
        badgeText = "$${String.format(Locale.US, "%.0f", digest.remainingThisMonthUsd)} Left (${digest.currentYm})",
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Forest800,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("MONTHLY TOTAL · ${digest.currentYm}", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.ExtraBold)
                    Text("$${String.format(Locale.US, "%.2f", digest.totalMonthlyUsd)}/mo", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Paid $${String.format(Locale.US, "%.2f", digest.paidThisMonthUsd)} · Auto-Pay $${String.format(Locale.US, "%.2f", digest.autoPayMonthlyUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                    )
                }
                OutlinedButton(
                    onClick = { showAddBill = !showAddBill },
                    shape = CircleShape,
                ) {
                    Text(if (showAddBill) "Close" else "+ Bill", color = Gold400, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showAddBill) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(value = newTitle, onValueChange = { newTitle = it }, label = "Bill Name", modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = newAmt, onValueChange = { newAmt = it }, label = "Amount ($)", modifier = Modifier.weight(1f))
                        ModernTextField(value = newDay, onValueChange = { newDay = it }, label = "Due Day (1-31)", modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = newAutoPay,
                            onClick = { newAutoPay = !newAutoPay },
                            label = { Text(if (newAutoPay) "Auto-Pay ON" else "Manual Pay") },
                        )
                        Button(
                            onClick = {
                                val amt = newAmt.trim().toDoubleOrNull() ?: 0.0
                                if (newTitle.isNotBlank() && amt > 0.0) {
                                    saveBills(
                                        bills + HouseholdRecurringBill(
                                            title = newTitle.trim(),
                                            amountUsd = amt,
                                            dueDayOfMonth = (newDay.toIntOrNull() ?: 15).coerceIn(1, 31),
                                            isAutoPay = newAutoPay,
                                        )
                                    )
                                    newTitle = ""
                                    newAmt = ""
                                    showAddBill = false
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF0F241A)),
                        ) { Text("Add Bill", fontWeight = FontWeight.ExtraBold) }
                    }
                }
            }
        }

        bills.forEach { bill ->
            val paidThisMonth = bill.lastPaidYm == digest.currentYm
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bill.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                                textDecoration = if (paidThisMonth) TextDecoration.LineThrough else null,
                            )
                            Text(
                                text = "Due Day ${bill.dueDayOfMonth} · ${if (bill.isAutoPay) "Auto-Pay" else "Manual"}${if (bill.notes.isNotBlank()) " · ${bill.notes}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "$${String.format(Locale.US, "%.2f", bill.amountUsd)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { saveBills(HouseholdBillsAndAutopayEngine.adjustBillAmount(bills, bill.id, -5.0)) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) { Text("-$5", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = { saveBills(HouseholdBillsAndAutopayEngine.adjustBillAmount(bills, bill.id, 5.0)) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) { Text("+$5", style = MaterialTheme.typography.labelSmall) }
                            FilterChip(
                                selected = paidThisMonth,
                                onClick = { saveBills(HouseholdBillsAndAutopayEngine.togglePaidForMonth(bills, bill.id, digest.currentYm)) },
                                label = { Text(if (paidThisMonth) "Paid ✓" else "Mark Paid", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                        IconButton(onClick = { saveBills(bills.filterNot { it.id == bill.id }) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Bill", modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}
