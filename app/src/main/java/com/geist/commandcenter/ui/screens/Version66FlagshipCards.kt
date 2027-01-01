package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine
import com.geist.commandcenter.data.BorMockQuestionCard
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.EagleBorMockDeckEngine
import com.geist.commandcenter.data.FamilyGiftAndCelebrationVaultEngine
import com.geist.commandcenter.data.FamilyGiftCelebrationItem
import com.geist.commandcenter.data.KiaFactoryMilestonePredictorEngine
import com.geist.commandcenter.data.KittatinnyLodge5DuesAndBrotherhoodEngine
import com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine
import com.geist.commandcenter.data.MonthlyMileageAuditSheetEngine
import com.geist.commandcenter.data.TopicalSteroidPotencyPocketEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

private fun copyV66Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. WORK — MONTHLY MILEAGE REIMBURSEMENT AUDIT SHEET CARD
// ============================================================================

@Composable
fun MonthlyMileageAuditSheetCard(
    state: GeistUiState,
) {
    val context = LocalContext.current
    var activeYm by remember { mutableStateOf(YearMonth.now()) }
    val ymStr = activeYm.toString()

    val transfers = remember(state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]) {
        MissedPunchAndSplitShiftFixerEngine.parseTransfers(
            state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]
        )
    }
    val rate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deduct = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    val report = remember(ymStr, state.shifts, state.clinics, transfers, rate, deduct) {
        MonthlyMileageAuditSheetEngine.compileMonthAudit(
            yearMonth = ymStr,
            shifts = state.shifts,
            clinics = state.clinics,
            interOfficeTransfers = transfers,
            ratePerMile = rate,
            deductionMiles = deduct,
        )
    }

    CollapsibleBentoCard(
        title = "Monthly Mileage Reimbursement Audit Sheet",
        subtitle = "Itemized payroll audit (${CommuteMath.formatUsd(rate)}/mi after -${deduct} mi; $0 Berks home rule; 100% inter-office hops)",
        badgeText = "$ymStr: ${CommuteMath.formatUsd(report.totalTaxFreeReimbursementUsd)}",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = { activeYm = activeYm.minusMonths(1) }) { Text("← Prev") }
            Text(ymStr, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
            OutlinedButton(onClick = { activeYm = activeYm.plusMonths(1) }) { Text("Next →") }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Tax-Free Payout: ${CommuteMath.formatUsd(report.totalTaxFreeReimbursementUsd)} (${report.totalReimbursableMiles} reimb mi)",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Total Kia Car Miles: ${report.totalCarMiles} mi · ${report.reimbursableShiftCount} Travel Shifts · ${report.interOfficeHopCount} Clinic Hops · ${report.homeRuleZeroShiftCount} Home-Rule ($0)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        report.rows.take(12).forEach { r ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${r.dateIso} · ${r.description}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Car: ${r.totalCarMiles} mi · Reimb: ${r.reimbursableMiles} mi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = CommuteMath.formatUsd(r.payoutUsd),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        Button(
            onClick = {
                copyV66Clip(context, "Mileage Audit CSV ($ymStr)", MonthlyMileageAuditSheetEngine.exportCsvAuditSheet(report))
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Copy Monthly Payroll Audit CSV")
        }
    }
}

// ============================================================================
// 2. WORK (ZERO-PHI) — TOPICAL STEROID POTENCY CLASS I–VII & VEHICLE CHEAT-SHEET
// ============================================================================

@Composable
fun TopicalSteroidPotencyPocketCard() {
    var search by remember { mutableStateOf("") }
    var showVehicles by remember { mutableStateOf(false) }
    val filtered = remember(search) { TopicalSteroidPotencyPocketEngine.filterClasses(search) }

    CollapsibleBentoCard(
        title = "Topical Steroid Class I–VII & Vehicle Cheat-Sheet",
        subtitle = "100% Zero-PHI Dermatology CCMA reference: Clobetasol (Class I) → Hydrocortisone (Class VII) & vehicle absorption",
        badgeText = "Class I–VII",
        badgeContainerColor = Forest800,
        badgeContentColor = Color.White,
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = search,
                onValueChange = { search = it },
                label = "Search steroid or body zone (e.g. triamcinolone, face, scalp)",
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = showVehicles,
                onClick = { showVehicles = !showVehicles },
                label = { Text("Vehicles") },
            )
        }

        if (showVehicles) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Vehicle Penetration Ladder (Ointment > Cream > Lotion/Soln)", fontWeight = FontWeight.ExtraBold)
                    TopicalSteroidPotencyPocketEngine.VEHICLE_RULES.forEach { (veh, desc) ->
                        Text("• $veh: $desc", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        filtered.forEach { c ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(c.potencyClass, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                    Text(c.representativeMedications, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Zones: ${c.typicalAnatomicZones}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text("⚠️ ${c.clinicalCautionNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ============================================================================
// 3. SCOUTING — KITTATINNY LODGE #5 OA DUES, ORDEAL/BROTHERHOOD & SERVICE CARD
// ============================================================================

@Composable
fun KittatinnyLodge5DuesAndBrotherhoodCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val today = remember { LocalDate.now() }
    val rawJson = state.settings[KittatinnyLodge5DuesAndBrotherhoodEngine.SETTINGS_KEY]
    val members = remember(rawJson) { KittatinnyLodge5DuesAndBrotherhoodEngine.parseMembers(rawJson) }
    val evaluated = remember(members, today) { KittatinnyLodge5DuesAndBrotherhoodEngine.evaluateMembers(members, today) }

    fun saveMembers(next: List<com.geist.commandcenter.data.KittatinnyMemberStatus>) {
        viewModel.saveSetting(
            KittatinnyLodge5DuesAndBrotherhoodEngine.SETTINGS_KEY,
            KittatinnyLodge5DuesAndBrotherhoodEngine.encodeMembers(next),
        )
    }

    val honorsCycle = listOf("Candidate / Future", "Ordeal", "Brotherhood", "Vigil")

    CollapsibleBentoCard(
        title = "Kittatinny Lodge #5 · Dues & Brotherhood Radar",
        subtitle = "Hawk Mountain Council #528 Order of the Arrow dues, 6-month Brotherhood window & HMSR service · Synced w/ Alyssa",
        badgeText = "Lodge #5",
        badgeContainerColor = Forest800,
        badgeContentColor = Color.White,
        initiallyExpanded = false,
    ) {
        evaluated.forEach { ev ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(ev.member.memberName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                        FilterChip(
                            selected = true,
                            onClick = {
                                val nxt = honorsCycle[(honorsCycle.indexOf(ev.member.currentHonor) + 1) % honorsCycle.size]
                                val nextDate = if (nxt == "Ordeal" && ev.member.ordealDateIso.isBlank()) today.toString() else ev.member.ordealDateIso
                                saveMembers(members.map { if (it.memberKey == ev.member.memberKey) it.copy(currentHonor = nxt, ordealDateIso = nextDate) else it })
                            },
                            label = { Text(ev.member.currentHonor) },
                        )
                    }
                    Text(ev.brotherhoodStatusLine, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Dues Paid Thru: ", style = MaterialTheme.typography.labelSmall)
                            IconButton(onClick = {
                                saveMembers(members.map { if (it.memberKey == ev.member.memberKey) it.copy(duesPaidThroughYear = it.duesPaidThroughYear - 1) else it })
                            }) { Icon(Icons.Default.Remove, contentDescription = null) }
                            Text("${ev.member.duesPaidThroughYear}", fontWeight = FontWeight.ExtraBold)
                            IconButton(onClick = {
                                saveMembers(members.map { if (it.memberKey == ev.member.memberKey) it.copy(duesPaidThroughYear = it.duesPaidThroughYear + 1) else it })
                            }) { Icon(Icons.Default.Add, contentDescription = null) }
                        }
                        OutlinedButton(
                            onClick = {
                                saveMembers(members.map { if (it.memberKey == ev.member.memberKey) it.copy(lodgeServiceWeekends = it.lodgeServiceWeekends + 1) else it })
                            },
                        ) {
                            Text("HMSR Wknds: ${ev.member.lodgeServiceWeekends} (+1)")
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. SCOUTING — EAGLE BOARD OF REVIEW INTERACTIVE MOCK-QUESTION DECK CARD
// ============================================================================

@Composable
fun EagleBorMockDeckCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultScoutKey: String = "aubree",
) {
    val rawJson = state.settings[EagleBorMockDeckEngine.SETTINGS_KEY]
    val cards = remember(rawJson) { EagleBorMockDeckEngine.parseDeck(rawJson) }
    var activeScout by remember(defaultScoutKey) { mutableStateOf(if (defaultScoutKey == "chase") "chase" else "aubree") }
    var index by remember { mutableIntStateOf(0) }
    var drillWeakOnly by remember { mutableStateOf(false) }

    val filtered = remember(cards, activeScout, drillWeakOnly) {
        if (!drillWeakOnly) cards
        else cards.filter { (if (activeScout == "chase") it.chaseStars else it.aubreeStars) <= 3 }.ifEmpty { cards }
    }
    val current = filtered.getOrElse(index % filtered.size.coerceAtLeast(1)) { cards.first() }
    val stars = if (activeScout == "chase") current.chaseStars else current.aubreeStars

    fun saveDeck(next: List<BorMockQuestionCard>) {
        viewModel.saveSetting(
            EagleBorMockDeckEngine.SETTINGS_KEY,
            EagleBorMockDeckEngine.encodeDeck(next),
        )
    }

    CollapsibleBentoCard(
        title = "Eagle & Rank BOR Interactive Mock Flashcards",
        subtitle = "Practice Scouting America Board of Review questions w/ 1–5★ confidence · Synced w/ Alyssa",
        badgeText = "${cards.size} Cards",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = activeScout == "aubree", onClick = { activeScout = "aubree" }, label = { Text("Aubree") })
            FilterChip(selected = activeScout == "chase", onClick = { activeScout = "chase" }, label = { Text("Chase") })
            FilterChip(selected = drillWeakOnly, onClick = { drillWeakOnly = !drillWeakOnly; index = 0 }, label = { Text("Drill <=3★") })
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(current.category.uppercase(Locale.US), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                Text(current.questionPrompt, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                Text("💡 Coach Tip: ${current.coachingTip}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (1..5).forEach { s ->
                    FilterChip(
                        selected = stars >= s,
                        onClick = {
                            saveDeck(
                                cards.map { c ->
                                    if (c.id != current.id) c
                                    else if (activeScout == "chase") c.copy(chaseStars = s)
                                    else c.copy(aubreeStars = s)
                                }
                            )
                        },
                        label = { Text("${s}★") },
                    )
                }
            }
            Button(onClick = { index = (index + 1) % filtered.size.coerceAtLeast(1) }) {
                Text("Next Card →")
            }
        }
    }
}

// ============================================================================
// 5A. DRIVING — DUAL-KIA 30K / 60K / 90K / 100K FACTORY MAINTENANCE PREDICTOR
// ============================================================================

@Composable
fun KiaFactoryMilestonePredictorCard(
    state: GeistUiState,
) {
    var selectedVehicleId by remember { mutableStateOf("kia-2023") }
    val vehicle = state.vehicles.firstOrNull { it.id == selectedVehicleId } ?: state.vehicles.firstOrNull()

    val rows = remember(vehicle) {
        vehicle?.let { KiaFactoryMilestonePredictorEngine.predictMilestones(it) }.orEmpty()
    }

    CollapsibleBentoCard(
        title = "Dual-Kia 30k / 60k / 90k / 100k Factory Predictor",
        subtitle = "Kia Soul severe-commute factory powertrain, IVT/AT fluid, brake fluid & 100k spark plug roadmap",
        badgeText = vehicle?.let { "${String.format(Locale.US, "%,d", it.odometer)} mi" } ?: "Factory",
        badgeContainerColor = Forest800,
        badgeContentColor = Color.White,
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.vehicles.forEach { v ->
                FilterChip(
                    selected = v.id == selectedVehicleId,
                    onClick = { selectedVehicleId = v.id },
                    label = { Text(if (v.id == "kia-2023") "🚗 2023 Kia Soul" else "🚙 2016 Kia Soul") },
                )
            }
        }

        rows.forEach { r ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(r.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                        Text(r.statusBadge, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(r.factoryServiceItems, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ============================================================================
// 5B. FAMILY — GIFT, BIRTHDAY & ANNIVERSARY VAULT CARD
// ============================================================================

@Composable
fun FamilyGiftAndCelebrationVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val today = remember { LocalDate.now() }
    val rawJson = state.settings[FamilyGiftAndCelebrationVaultEngine.SETTINGS_KEY]
    val items = remember(rawJson) { FamilyGiftAndCelebrationVaultEngine.parseItems(rawJson) }
    val evaluated = remember(items, today) { FamilyGiftAndCelebrationVaultEngine.evaluateCountdowns(items, today) }

    var personDraft by remember { mutableStateOf("Alyssa") }
    var occasionDraft by remember { mutableStateOf("") }
    var mmDdDraft by remember { mutableStateOf("") }
    var ideaDraft by remember { mutableStateOf("") }

    fun saveGifts(next: List<FamilyGiftCelebrationItem>) {
        viewModel.saveSetting(
            FamilyGiftAndCelebrationVaultEngine.SETTINGS_KEY,
            FamilyGiftAndCelebrationVaultEngine.encodeItems(next),
        )
    }

    CollapsibleBentoCard(
        title = "Family Gift, Birthday & Anniversary Vault",
        subtitle = "Wishlist ideas, sizes & celebration countdowns for Alyssa, Aubree, Chase, Mom & Danny · Synced 2-way",
        badgeText = "${items.count { !it.purchased }} Ideas",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        evaluated.forEach { ev ->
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
                    Checkbox(
                        checked = ev.item.purchased,
                        onCheckedChange = {
                            saveGifts(items.map { if (it.id == ev.item.id) it.copy(purchased = !it.purchased) else it })
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${ev.item.personName} · ${ev.item.occasionTitle}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                        Text(ev.item.giftIdeaOrSizes, style = MaterialTheme.typography.labelSmall)
                        Text("${ev.countdownLabel} · Budget ${CommuteMath.formatUsd(ev.item.budgetUsd)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { saveGifts(items.filterNot { it.id == ev.item.id }) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete gift idea")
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
            listOf("Alyssa", "Aubree", "Chase", "Mom (Donna)", "Danny").forEach { p ->
                FilterChip(selected = personDraft == p, onClick = { personDraft = p }, label = { Text(p) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(value = occasionDraft, onValueChange = { occasionDraft = it }, label = "Occasion", modifier = Modifier.weight(1f))
            ModernTextField(value = mmDdDraft, onValueChange = { mmDdDraft = it }, label = "MM-DD (Opt)", modifier = Modifier.weight(0.8f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = ideaDraft, onValueChange = { ideaDraft = it }, label = "Gift Idea / Sizes", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (ideaDraft.isNotBlank()) {
                        val added = FamilyGiftCelebrationItem(
                            id = "gift-${UUID.randomUUID().toString().take(6)}",
                            personName = personDraft,
                            occasionTitle = occasionDraft.trim().ifBlank { "Gift Idea" },
                            monthDayMmDd = mmDdDraft.trim(),
                            giftIdeaOrSizes = ideaDraft.trim(),
                        )
                        saveGifts(listOf(added) + items)
                        occasionDraft = ""
                        mmDdDraft = ""
                        ideaDraft = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add gift")
            }
        }
    }
}

// ============================================================================
// 6. ANDROID AUTO MIRROR (PHASE 4) — PARKED CLINIC ARRIVAL & CLOCK HANDOFF CARD
// ============================================================================

@Composable
fun AndroidAutoParkedArrivalHandoffCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[AndroidAutoParkedArrivalHandoffEngine.SETTINGS_KEY]
    val st = remember(rawJson) { AndroidAutoParkedArrivalHandoffEngine.parseState(rawJson) }
    val activeEntry = state.timeEntries.firstOrNull { it.isActive }
    val todayShift = state.shifts.firstOrNull { it.dateIso == todayIso }
    val targetClinicId = activeEntry?.clinicId ?: todayShift?.clinicId ?: "exeter"
    val targetClinicName = state.clinics.firstOrNull { it.id == targetClinicId }?.name ?: targetClinicId

    var lotDraft by remember(st.lotBayNote) { mutableStateOf(st.lotBayNote) }

    fun saveHandoff(next: com.geist.commandcenter.data.ParkedClinicHandoffState) {
        viewModel.saveSetting(
            AndroidAutoParkedArrivalHandoffEngine.SETTINGS_KEY,
            AndroidAutoParkedArrivalHandoffEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "2023 Kia Soul · Phase 4 Parked Clinic Arrival Handoff",
        subtitle = "1-tap Kia 10.25\" head-unit parked arrival stamp + instant Clock In/Out & Watch sync (`MediaBrowserServiceCompat`)",
        badgeText = if (activeEntry != null) "ON CLOCK" else "READY",
        badgeContainerColor = if (activeEntry != null) Color(0xFF1F7A4C) else Gold500,
        badgeContentColor = if (activeEntry != null) Color.White else Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (st.lastDateIso == todayIso && st.parkedTime12h.isNotBlank()) {
                        "🅿️ Today @ ${st.clinicName}: Parked ${st.parkedTime12h} (${st.lotBayNote})${if (st.departedTime12h.isNotBlank()) " · Departed ${st.departedTime12h}" else ""}"
                    } else {
                        "🅿️ Pull into $targetClinicName and tap 'Parked @ $targetClinicName → Stamp Lot & Clock In' right on your Kia Soul screen!"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = lotDraft,
                onValueChange = { lotDraft = it },
                label = "Parking Lot / Garage Level Note",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val now12h = CommuteMath.formatTime12h(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                    if (activeEntry == null) {
                        viewModel.clockIn(targetClinicId, "Parked & clocked in ($lotDraft)")
                        saveHandoff(
                            st.copy(
                                lastDateIso = todayIso,
                                clinicId = targetClinicId,
                                clinicName = targetClinicName,
                                parkedTime12h = now12h,
                                lotBayNote = lotDraft.trim().ifBlank { "Staff Lot" },
                                lastActionType = "ARRIVED_AND_CLOCKED_IN",
                            )
                        )
                        Toast.makeText(context, "Parked & Clocked In @ $targetClinicName", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.clockOut(activeEntry.id, alsoApplyClinicMileage = true)
                        saveHandoff(
                            st.copy(
                                lastDateIso = todayIso,
                                clinicId = activeEntry.clinicId,
                                clinicName = targetClinicName,
                                departedTime12h = now12h,
                                lotBayNote = lotDraft.trim().ifBlank { st.lotBayNote },
                                lastActionType = "CLOCKED_OUT_HEADING_HOME",
                            )
                        )
                        Toast.makeText(context, "Clocked Out & Drive-Home Handoff Ready", Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(if (activeEntry == null) " Park & Clock In" else " Clock Out & Home")
            }
        }
    }
}
