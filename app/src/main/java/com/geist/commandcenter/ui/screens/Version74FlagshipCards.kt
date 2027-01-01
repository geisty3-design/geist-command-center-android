package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.data.AndroidAutoWaves6To9Engine
import com.geist.commandcenter.data.AnnualMileagePaystubVarianceEngine
import com.geist.commandcenter.data.BiopsyFormalinReconciliationEngine
import com.geist.commandcenter.data.BlueCardPipelineAgingAlertEngine
import com.geist.commandcenter.data.CarpoolMatrixSlot
import com.geist.commandcenter.data.Cfb27PortalAndMadden53CutdownEngine
import com.geist.commandcenter.data.CfbPortalTarget
import com.geist.commandcenter.data.ClinicAccessNote
import com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine
import com.geist.commandcenter.data.CommissionerVoiceToBulletEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CorridorGasSpreadTopTierEngine
import com.geist.commandcenter.data.DualKiaWiperCabinBulbEngine
import com.geist.commandcenter.data.FamilyCarpoolMatrixEngine
import com.geist.commandcenter.data.FloatClinicAccessQuickStripEngine
import com.geist.commandcenter.data.HolidayOtOptimizerState
import com.geist.commandcenter.data.HolidayPayAndOtOptimizerEngine
import com.geist.commandcenter.data.Home19508SeasonalApplianceEngine
import com.geist.commandcenter.data.JurassicParkArchitectEngine
import com.geist.commandcenter.data.KidsPamphletReadingProgressEngine
import com.geist.commandcenter.data.KidsRoutineStreaksEngine
import com.geist.commandcenter.data.KittatinnyLodge5PatchTradingEngine
import com.geist.commandcenter.data.KittatinnyPatchItem
import com.geist.commandcenter.data.Ln2CryoAndRoomStockingEngine
import com.geist.commandcenter.data.LunchBreakCountdownState
import com.geist.commandcenter.data.MaddenCapCutCandidate
import com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine
import com.geist.commandcenter.data.OpenWorldCollectibleDistrictEngine
import com.geist.commandcenter.data.PaWinterSaltUndercarriageEngine
import com.geist.commandcenter.data.PamphletReadingItem
import com.geist.commandcenter.data.PantryParItem
import com.geist.commandcenter.data.PaystubCheckEntry
import com.geist.commandcenter.data.QuickLunchBreakCountdownEngine
import com.geist.commandcenter.data.SharedPantryParLevelEngine
import com.geist.commandcenter.data.TirePsiColdSnapDropEngine
import com.geist.commandcenter.data.TirePsiColdSnapState
import com.geist.commandcenter.data.WatchDogsDedSecAndPhillyFranchiseEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import com.geist.commandcenter.wear.PhoneWatchSyncManager
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 · WAVES 6–9 (v7.1.0 → v7.4.0 · Build 70400)
// Jetpack Compose Material 3 Interactive UI Suite
// ============================================================================

private fun copyTextV74(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

// ============================================================================
// WAVE 6.1 · FAMILY CARPOOL WHO-DRIVES-WHO MATRIX CARD
// ============================================================================

@Composable
fun FamilyCarpoolMatrixCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val raw = state.settings[FamilyCarpoolMatrixEngine.SETTINGS_KEY]
    val slots = remember(raw) { FamilyCarpoolMatrixEngine.parseSlots(raw) }

    var newDay by remember { mutableStateOf("Fri") }
    var newYouth by remember { mutableStateOf("Aubree") }
    var newActivity by remember { mutableStateOf("") }
    var newField by remember { mutableStateOf("") }

    fun save(next: List<CarpoolMatrixSlot>) {
        viewModel.saveSetting(
            FamilyCarpoolMatrixEngine.SETTINGS_KEY,
            FamilyCarpoolMatrixEngine.encodeSlots(next),
        )
    }

    val chadCount = slots.sumOf { (if (it.dropoffDriver.startsWith("Chad")) 1 else 0) + (if (it.pickupDriver.startsWith("Chad")) 1 else 0) }
    val alyssaCount = slots.sumOf { (if (it.dropoffDriver.startsWith("Alyssa")) 1 else 0) + (if (it.pickupDriver.startsWith("Alyssa")) 1 else 0) }
    val donnaCount = slots.sumOf { (if (it.dropoffDriver.contains("Donna")) 1 else 0) + (if (it.pickupDriver.contains("Donna")) 1 else 0) }

    CollapsibleBentoCard(
        title = "Weekly Kids' Carpool Matrix",
        subtitle = "Chad 2023 Kia vs Alyssa 2016 Kia vs Grandma Donna · Mirrored to 2023 Kia Soul Auto",
        icon = Icons.Default.DirectionsCar,
        badgeText = "C:$chadCount · A:$alyssaCount · D:$donnaCount",
        initiallyExpanded = true,
    ) {
        slots.forEach { slot ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                        Text(
                            text = "[${slot.dayLabel}] ${slot.youthName} · ${slot.activityName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { save(slots.filterNot { it.id == slot.id }) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = "${slot.timeWindow} · ${slot.fieldOrSite}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                save(
                                    slots.map {
                                        if (it.id == slot.id) it.copy(dropoffDriver = FamilyCarpoolMatrixEngine.cycleDriver(it.dropoffDriver)) else it
                                    }
                                )
                            },
                            shape = CircleShape,
                        ) {
                            Text("Drop: ${slot.dropoffDriver}", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = {
                                save(
                                    slots.map {
                                        if (it.id == slot.id) it.copy(pickupDriver = FamilyCarpoolMatrixEngine.cycleDriver(it.pickupDriver)) else it
                                    }
                                )
                            },
                            shape = CircleShape,
                        ) {
                            Text("Pick: ${slot.pickupDriver}", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("google.navigation:q=${Uri.encode(slot.fieldOrSite)}"),
                                        )
                                    )
                                }
                            },
                            shape = CircleShape,
                        ) {
                            Text("Route", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { d ->
                FilterChip(selected = newDay == d, onClick = { newDay = d }, label = { Text(d) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Aubree", "Chase", "Aubree & Chase").forEach { k ->
                FilterChip(selected = newYouth == k, onClick = { newYouth = k }, label = { Text(k) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(
                value = newActivity,
                onValueChange = { newActivity = it },
                label = "Activity (Softball / Band / BICYFL)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = newField,
                onValueChange = { newField = it },
                label = "Field / Site",
                modifier = Modifier.weight(1f),
            )
        }
        Button(
            onClick = {
                if (newActivity.isNotBlank()) {
                    val added = CarpoolMatrixSlot(
                        id = "cp-${UUID.randomUUID().toString().take(7)}",
                        dayLabel = newDay,
                        youthName = newYouth,
                        activityName = newActivity.trim(),
                        timeWindow = "5:30 PM – 7:00 PM",
                        fieldOrSite = newField.trim().ifBlank { "Birdsboro, PA 19508" },
                        dropoffDriver = FamilyCarpoolMatrixEngine.DRIVERS[0],
                        pickupDriver = FamilyCarpoolMatrixEngine.DRIVERS[1],
                    )
                    save(slots + added)
                    newActivity = ""
                    newField = ""
                }
            },
            shape = CircleShape,
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Add Carpool Slot")
        }
    }
}

// ============================================================================
// WAVE 6.2 · WORK: ANNUAL MILEAGE & PAYSTUB VARIANCE ALERT CARD
// ============================================================================

@Composable
fun AnnualMileagePaystubVarianceCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val raw = state.settings[AnnualMileagePaystubVarianceEngine.SETTINGS_KEY]
    val entries = remember(raw) { AnnualMileagePaystubVarianceEngine.parseEntries(raw) }
    val deduct = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val rate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val hopsRaw = state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]

    val rows = remember(entries, state.shifts, deduct, rate, hopsRaw) {
        AnnualMileagePaystubVarianceEngine.evaluateEntries(
            entries = entries,
            shifts = state.shifts,
            deductionMiles = deduct,
            ratePerMile = rate,
            interOfficeTransfersRaw = hopsRaw,
        )
    }

    var startIso by remember { mutableStateOf(today.minusDays(14).toString()) }
    var endIso by remember { mutableStateOf(today.toString()) }
    var paidUsdDraft by remember { mutableStateOf("") }
    var copiedId by remember { mutableStateOf<String?>(null) }

    val windowExpected = remember(startIso, endIso, state.shifts, deduct, rate, hopsRaw) {
        AnnualMileagePaystubVarianceEngine.computeExpectedWindowMileageUsd(
            shifts = state.shifts,
            startIso = startIso,
            endIso = endIso,
            deductionMiles = deduct,
            ratePerMile = rate,
            interOfficeTransfersRaw = hopsRaw,
        )
    }
    val flaggedCount = rows.count { it.flaggedShort }

    CollapsibleBentoCard(
        title = "Paystub Mileage Variance Alert",
        subtitle = "Flags any paycheck missing eligible $0.76/mi travel miles (-6.9 mi base & 5-office Berks $0 rule)",
        icon = Icons.Default.Warning,
        badgeText = if (flaggedCount > 0) "⚠️ $flaggedCount Short" else "✓ Clear",
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(value = startIso, onValueChange = { startIso = it }, label = "Period Start (YYYY-MM-DD)", modifier = Modifier.weight(1f))
            ModernTextField(value = endIso, onValueChange = { endIso = it }, label = "Period End (YYYY-MM-DD)", modifier = Modifier.weight(1f))
        }
        Text(
            text = "Expected reimbursement in window: ${CommuteMath.formatUsd(windowExpected)}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = paidUsdDraft,
                onValueChange = { paidUsdDraft = it },
                label = "Paystub Mileage Paid ($)",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val added = PaystubCheckEntry(
                        id = "psv-${UUID.randomUUID().toString().take(7)}",
                        payDateIso = today.toString(),
                        periodStartIso = startIso.trim(),
                        periodEndIso = endIso.trim(),
                        paidMileageUsd = paidUsdDraft.toDoubleOrNull() ?: 0.0,
                    )
                    viewModel.saveSetting(
                        AnnualMileagePaystubVarianceEngine.SETTINGS_KEY,
                        AnnualMileagePaystubVarianceEngine.encodeEntries(listOf(added) + entries),
                    )
                    paidUsdDraft = ""
                },
                shape = CircleShape,
            ) {
                Text("Audit Stub")
            }
        }

        rows.forEach { row ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (row.flaggedShort) Color(0x22DC2626) else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${row.entry.periodStartIso} → ${row.entry.periodEndIso} · ${if (row.flaggedShort) "⚠️ MISSING MILEAGE" else "✓ Matched"}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Expected ${CommuteMath.formatUsd(row.expectedUsd)} · Paid ${CommuteMath.formatUsd(row.entry.paidMileageUsd)} · Variance ${CommuteMath.formatUsd(row.varianceUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (row.flaggedShort) {
                        OutlinedButton(
                            onClick = {
                                copyTextV74(context, "Payroll Mileage Inquiry", row.inquiryNote)
                                copiedId = row.entry.id
                            },
                            shape = CircleShape,
                        ) {
                            Text(if (copiedId == row.entry.id) "✓ Copied Payroll Note" else "Copy Payroll Inquiry Note")
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 6.3 · WORK (ZERO-PHI): BIOPSY BOTTLE & FORMALIN LOG RECONCILIATION CARD
// ============================================================================

@Composable
fun BiopsyFormalinReconciliationCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val todayClinicId = state.shifts.firstOrNull { it.dateIso == todayIso }?.clinicId ?: "exeter"
    val raw = state.settings[BiopsyFormalinReconciliationEngine.SETTINGS_KEY]
    val st = remember(raw, todayIso, todayClinicId) {
        BiopsyFormalinReconciliationEngine.parseForToday(raw, todayIso, todayClinicId)
    }
    val clinicName = state.clinics.firstOrNull { it.id == st.clinicId }?.name ?: st.clinicId

    fun save(next: com.geist.commandcenter.data.BiopsyFormalinCounterState) {
        viewModel.saveSetting(
            BiopsyFormalinReconciliationEngine.SETTINGS_KEY,
            BiopsyFormalinReconciliationEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "Biopsy Bottle & Formalin Log Counter",
        subtitle = "Zero-PHI end-of-clinic specimen tally (Jars vs Log Labels vs Courier Bag)",
        icon = Icons.Default.CheckCircle,
        badgeText = if (st.isReconciled) "✓ ${st.jarsFilled}/${st.requisitionLabels}/${st.courierBagCount}" else "⚠️ MISMATCH",
        initiallyExpanded = false,
    ) {
        listOf(
            Triple("Formalin Jars Filled", st.jarsFilled) { v: Int -> save(st.copy(jarsFilled = v.coerceAtLeast(0))) },
            Triple("Requisition Log Labels", st.requisitionLabels) { v: Int -> save(st.copy(requisitionLabels = v.coerceAtLeast(0))) },
            Triple("Courier Bag Specimens", st.courierBagCount) { v: Int -> save(st.copy(courierBagCount = v.coerceAtLeast(0))) },
        ).forEach { (label, count, onUpdate) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { onUpdate(count - 1) }, shape = CircleShape) { Text("−1") }
                    Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Button(onClick = { onUpdate(count + 1) }, shape = CircleShape) { Text("+1") }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (st.isReconciled) Color(0x2210B981) else Color(0x22EF4444),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (st.isReconciled) {
                        "✓ All ${st.jarsFilled} formalin specimen jars match log & courier bag at $clinicName.${if (st.signedOffTime.isNotBlank()) " Signed ${st.signedOffTime}." else ""}"
                    } else {
                        "⚠️ STOP BEFORE COURIER PICKUP: Jars (${st.jarsFilled}), Log (${st.requisitionLabels}) & Bag (${st.courierBagCount}) do not match!"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                )
                if (st.isReconciled && st.jarsFilled > 0) {
                    Button(
                        onClick = {
                            val stamp = CommuteMath.formatTime12h(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                            save(st.copy(signedOffTime = stamp))
                        },
                        shape = CircleShape,
                    ) {
                        Text("Stamp End-of-Clinic Sign-Off")
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 6.4 · SCOUTING: MBC ACTIVE BLUE-CARD PIPELINE AGING ALERT (>30 DAYS)
// ============================================================================

@Composable
fun BlueCardPipelineAgingAlertCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawTouch = state.settings[BlueCardPipelineAgingAlertEngine.SETTINGS_KEY]
    val touchMap = remember(rawTouch) { BlueCardPipelineAgingAlertEngine.parseTouchMap(rawTouch) }

    val alerts = remember(todayIso, state.scoutProgress, state.meritBadges, state.mbSessions, touchMap) {
        BlueCardPipelineAgingAlertEngine.evaluatePipeline(
            todayIso = todayIso,
            scoutProgress = state.scoutProgress,
            meritBadges = state.meritBadges,
            mbSessions = state.mbSessions,
            touchOverrides = touchMap,
        )
    }
    var copiedId by remember { mutableStateOf<String?>(null) }
    val agingCount = alerts.count { it.isAging30Plus }

    CollapsibleBentoCard(
        title = "Blue-Card Pipeline >30-Day Aging Alert",
        subtitle = "Flags partial Merit Badge Scouts inactive >30d w/ YPT Two-Deep (cc: Parent + Troop Leader) check-in",
        icon = Icons.Default.Explore,
        badgeText = if (agingCount > 0) "$agingCount >30d" else "${alerts.size} Active",
        initiallyExpanded = true,
    ) {
        if (alerts.isEmpty()) {
            Text(
                "No open partial Blue Cards right now — all tracked Scouts are Completed!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            alerts.forEach { row ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (row.isAging30Plus) Color(0x22F59E0B) else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${row.progress.scoutName} (${row.progress.troop}) · ${row.badgeName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Last touch: ${row.lastTouchIso} · ${row.daysInactive}d ago ${if (row.isAging30Plus) "(>30d Nudge Ready)" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    copyTextV74(context, "YPT Blue-Card Check-In", row.yptSafeNudgeDraft)
                                    copiedId = row.progress.id
                                },
                                shape = CircleShape,
                            ) {
                                Text(if (copiedId == row.progress.id) "✓ Copied YPT Nudge" else "Copy YPT Nudge", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    val updated = touchMap + (row.progress.id to todayIso)
                                    viewModel.saveSetting(
                                        BlueCardPipelineAgingAlertEngine.SETTINGS_KEY,
                                        BlueCardPipelineAgingAlertEngine.encodeTouchMap(updated),
                                    )
                                },
                                shape = CircleShape,
                            ) {
                                Text("Touched Today", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 6.5 · DRIVING: PA WINTER SALT-WASH & UNDERCARRIAGE RUST-GUARD CARD
// ============================================================================

@Composable
fun PaWinterSaltUndercarriageCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val raw = state.settings[PaWinterSaltUndercarriageEngine.SETTINGS_KEY]
    val st = remember(raw, todayIso) { PaWinterSaltUndercarriageEngine.parse(raw, todayIso) }

    fun save(next: com.geist.commandcenter.data.WinterSaltUndercarriageState) {
        viewModel.saveSetting(
            PaWinterSaltUndercarriageEngine.SETTINGS_KEY,
            PaWinterSaltUndercarriageEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "PA Winter Salt-Wash & Undercarriage Guard",
        subtitle = "Tracks snow/brine drives on US-422 / PA-724 / PA-100 & alerts after 3+ brine commutes",
        icon = Icons.Default.DirectionsCar,
        badgeText = if (st.kia2023WashDue || st.kia2016WashDue) "🧂 Wash Due" else "✓ Clean",
        initiallyExpanded = false,
    ) {
        listOf(
            Triple("Chad · 2023 Kia Soul", st.kia2023BrineTripsSinceWash, st.kia2023LastWashIso) to true,
            Triple("Alyssa's · 2016 Kia Soul", st.kia2016BrineTripsSinceWash, st.kia2016LastWashIso) to false,
        ).forEach { (info, is2023) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${info.first} · ${info.second} Brine Drives", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Last undercarriage flush: ${info.third}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (is2023) save(st.copy(kia2023BrineTripsSinceWash = st.kia2023BrineTripsSinceWash + 1))
                                else save(st.copy(kia2016BrineTripsSinceWash = st.kia2016BrineTripsSinceWash + 1))
                            },
                            shape = CircleShape,
                        ) { Text("+1 Brine Drive") }
                        Button(
                            onClick = {
                                if (is2023) save(st.copy(kia2023BrineTripsSinceWash = 0, kia2023LastWashIso = todayIso))
                                else save(st.copy(kia2016BrineTripsSinceWash = 0, kia2016LastWashIso = todayIso))
                            },
                            shape = CircleShape,
                        ) { Text("✓ Flushed Today") }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 6.6 · PLAYSTATION HUB: CFB 27 PORTAL & MADDEN 27 53-MAN CUTDOWN CARD
// ============================================================================

@Composable
fun Cfb27PortalAndMadden53CutdownCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[Cfb27PortalAndMadden53CutdownEngine.SETTINGS_KEY]
    val st = remember(raw) { Cfb27PortalAndMadden53CutdownEngine.parse(raw) }
    var newPortalName by remember { mutableStateOf("") }
    var newPortalPos by remember { mutableStateOf("WR") }
    var newBubbleName by remember { mutableStateOf("") }
    var newBubbleCap by remember { mutableStateOf("4.5") }

    fun save(next: com.geist.commandcenter.data.OffseasonPortalAndCutState) {
        viewModel.saveSetting(
            Cfb27PortalAndMadden53CutdownEngine.SETTINGS_KEY,
            Cfb27PortalAndMadden53CutdownEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "CFB 27 Transfer Portal & Madden 27 53-Man Cutdown",
        subtitle = "PA/DMV Transfer Portal pipeline + Eagles 53-man bubble cap savings vs. dead cap",
        icon = Icons.Default.EmojiEvents,
        badgeText = "+$${String.format(Locale.US, "%.2f", st.totalCapFreedMillions)}M Cap",
        initiallyExpanded = true,
    ) {
        Text("🏈 CFB 27 Transfer Portal & PA Pipeline", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        st.portal.forEach { t ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${"★".repeat(t.stars)} ${t.position} · ${t.playerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("${t.pipelineRegion} · ${t.status}", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            val nextStatus = if (t.status.contains("Committed")) "Top-3 · Official Visit" else "🟢 Committed!"
                            save(st.copy(portal = st.portal.map { if (it.id == t.id) it.copy(status = nextStatus) else it }))
                        },
                        shape = CircleShape,
                    ) {
                        Text(if (t.status.contains("Committed")) "Committed ✓" else "Commit", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newPortalName, onValueChange = { newPortalName = it }, label = "Portal Target", modifier = Modifier.weight(1.2f))
            ModernTextField(value = newPortalPos, onValueChange = { newPortalPos = it }, label = "Pos", modifier = Modifier.weight(0.6f))
            Button(
                onClick = {
                    if (newPortalName.isNotBlank()) {
                        val added = CfbPortalTarget(
                            id = "pt-${UUID.randomUUID().toString().take(6)}",
                            playerName = newPortalName.trim(),
                            position = newPortalPos.trim().ifBlank { "WR" },
                            stars = 4,
                            pipelineRegion = "Pennsylvania Pipeline",
                            status = "Offered Scholarship",
                        )
                        save(st.copy(portal = listOf(added) + st.portal))
                        newPortalName = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Portal") }
        }

        HorizontalDivider()
        Text("🦅 Madden 27 53-Man Bubble & Cap Casualties", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        st.cuts.forEach { c ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${c.position} · ${c.playerName} (${c.ovr} OVR)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Cap $${c.capHitMillions}M · Dead $${c.deadCapMillions}M · Net Save +$${c.netCapSavingsMillions}M", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(
                        onClick = {
                            val nextDec = Cfb27PortalAndMadden53CutdownEngine.cycleDecision(c.decision)
                            save(st.copy(cuts = st.cuts.map { if (it.id == c.id) it.copy(decision = nextDec) else it }))
                        },
                        shape = CircleShape,
                    ) {
                        Text(c.decision.replace("_", " "), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newBubbleName, onValueChange = { newBubbleName = it }, label = "Bubble Player", modifier = Modifier.weight(1.2f))
            ModernTextField(value = newBubbleCap, onValueChange = { newBubbleCap = it }, label = "Cap \$M", modifier = Modifier.weight(0.6f))
            Button(
                onClick = {
                    if (newBubbleName.isNotBlank()) {
                        val added = MaddenCapCutCandidate(
                            id = "mc-${UUID.randomUUID().toString().take(6)}",
                            playerName = newBubbleName.trim(),
                            position = "FLEX",
                            ovr = 74,
                            capHitMillions = newBubbleCap.toDoubleOrNull() ?: 3.0,
                            deadCapMillions = 0.5,
                            decision = "CUT_SAVE_CAP",
                        )
                        save(st.copy(cuts = listOf(added) + st.cuts))
                        newBubbleName = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Cut") }
        }
    }
}

// ============================================================================
// WAVE 7.1 · FAMILY: SHARED PANTRY, FREEZER & BULK PAR TRACKER CARD
// ============================================================================

@Composable
fun SharedPantryParLevelCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[SharedPantryParLevelEngine.SETTINGS_KEY]
    val items = remember(raw) { SharedPantryParLevelEngine.parseItems(raw) }
    var onlyBelowPar by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newZone by remember { mutableStateOf("PANTRY") }

    fun save(next: List<PantryParItem>) {
        viewModel.saveSetting(
            SharedPantryParLevelEngine.SETTINGS_KEY,
            SharedPantryParLevelEngine.encodeItems(next),
        )
    }

    val lowCount = items.count { it.isBelowPar }
    val visible = if (onlyBelowPar) items.filter { it.isBelowPar } else items

    CollapsibleBentoCard(
        title = "Shared Pantry, Freezer & Bulk Par Tracker",
        subtitle = "2-way Co-Captain synced with Alyssa's iPhone 15 Plus so neither double-buys",
        icon = Icons.Default.Home,
        badgeText = if (lowCount > 0) "$lowCount Below Par" else "✓ Stocked",
        initiallyExpanded = true,
    ) {
        FilterChip(
            selected = onlyBelowPar,
            onClick = { onlyBelowPar = !onlyBelowPar },
            label = { Text("Below Par Only ($lowCount)") },
        )

        visible.forEach { item ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (item.isBelowPar) Color(0x22F59E0B) else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("${item.zone.replace("_", " ")} · ${item.onHand}/${item.parTarget} ${item.unitLabel}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { save(items.map { if (it.id == item.id) it.copy(onHand = (it.onHand - 1).coerceAtLeast(0)) else it }) },
                            shape = CircleShape,
                        ) { Text("−") }
                        OutlinedButton(
                            onClick = { save(items.map { if (it.id == item.id) it.copy(onHand = it.onHand + 1) else it }) },
                            shape = CircleShape,
                        ) { Text("+") }
                        if (item.isBelowPar) {
                            Button(
                                onClick = { save(items.map { if (it.id == item.id) it.copy(onHand = it.parTarget) else it }) },
                                shape = CircleShape,
                            ) { Text("Fill") }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("PANTRY" to "Pantry", "FREEZER" to "Freezer", "BULK_CLUB" to "Costco/Sam's").forEach { (k, lbl) ->
                FilterChip(selected = newZone == k, onClick = { newZone = k }, label = { Text(lbl) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newName, onValueChange = { newName = it }, label = "Add Staple", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        val added = PantryParItem(
                            id = "pp-${UUID.randomUUID().toString().take(6)}",
                            name = newName.trim(),
                            zone = newZone,
                            onHand = 0,
                            parTarget = 3,
                            unitLabel = "units",
                        )
                        save(items + added)
                        newName = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Add") }
        }
    }
}

// ============================================================================
// WAVE 7.2 · WORK: FLOAT CLINIC PARKING, SUITE-ELEVATOR & RESTROOM CODE CARD
// ============================================================================

@Composable
fun FloatClinicAccessQuickStripCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultClinicId: String = "exeter",
) {
    val raw = state.settings[FloatClinicAccessQuickStripEngine.SETTINGS_KEY]
    val allMap = remember(raw) { FloatClinicAccessQuickStripEngine.parseAll(raw) }
    var selectedClinicId by remember(defaultClinicId) { mutableStateOf(defaultClinicId) }
    val current = allMap[selectedClinicId] ?: ClinicAccessNote(clinicId = selectedClinicId)

    var parkingDraft by remember(selectedClinicId, current) { mutableStateOf(current.parkingNote) }
    var suiteDraft by remember(selectedClinicId, current) { mutableStateOf(current.suiteElevatorNote) }
    var codeDraft by remember(selectedClinicId, current) { mutableStateOf(current.restroomBreakCode) }

    val clinicName = state.clinics.firstOrNull { it.id == selectedClinicId }?.name ?: selectedClinicId

    CollapsibleBentoCard(
        title = "Float Clinic Parking, Suite & Restroom Code Strip",
        subtitle = "Zero-PHI arrival logistics across all 51 PA / DE / MD offices",
        icon = Icons.Default.Lock,
        badgeText = clinicName,
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.clinics.take(16).forEach { c ->
                FilterChip(
                    selected = selectedClinicId == c.id,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name) },
                )
            }
        }
        ModernTextField(value = parkingDraft, onValueChange = { parkingDraft = it }, label = "Parking Ramp / Staff Lot Note", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = suiteDraft, onValueChange = { suiteDraft = it }, label = "Suite / Elevator Floor", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = codeDraft, onValueChange = { codeDraft = it }, label = "Staff Door / Restroom Keypad Code", modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                val updated = allMap + (selectedClinicId to ClinicAccessNote(selectedClinicId, parkingDraft, suiteDraft, codeDraft))
                viewModel.saveSetting(
                    FloatClinicAccessQuickStripEngine.SETTINGS_KEY,
                    FloatClinicAccessQuickStripEngine.encodeAll(updated),
                )
            },
            shape = CircleShape,
        ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Save $clinicName Strip")
        }
    }
}

// ============================================================================
// WAVE 7.3 · SCOUTING: AUBREE & CHASE MERIT BADGE PAMPHLET PROGRESS CARD
// ============================================================================

@Composable
fun KidsPamphletReadingProgressCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    selectedKid: String = "aubree",
) {
    val raw = state.settings[KidsPamphletReadingProgressEngine.SETTINGS_KEY]
    val items = remember(raw) { KidsPamphletReadingProgressEngine.parseItems(raw) }
    val kidItems = items.filter { it.youthKey == selectedKid }
    val kidLabel = if (selectedKid == "chase") "Chase" else "Aubree"
    var newBadge by remember { mutableStateOf("") }

    fun save(next: List<PamphletReadingItem>) {
        viewModel.saveSetting(
            KidsPamphletReadingProgressEngine.SETTINGS_KEY,
            KidsPamphletReadingProgressEngine.encodeItems(next),
        )
    }

    CollapsibleBentoCard(
        title = "$kidLabel · Merit Badge Pamphlet & Worksheet Progress",
        subtitle = "Tracks Merit Badge pamphlet chapters read & workbook readiness",
        icon = Icons.Default.Explore,
        badgeText = "${kidItems.size} Pamphlets",
        initiallyExpanded = false,
    ) {
        kidItems.forEach { it ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(it.badgeName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        Text("${it.chaptersDone}/${it.totalChapters} (${it.progressPct}%)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { it.progressPct / 100f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    )
                    Text(it.worksheetNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                save(items.map { x -> if (x.id == it.id) x.copy(chaptersDone = (x.chaptersDone - 1).coerceAtLeast(0)) else x })
                            },
                            shape = CircleShape,
                        ) { Text("−1") }
                        Button(
                            onClick = {
                                save(items.map { x -> if (x.id == it.id) x.copy(chaptersDone = (x.chaptersDone + 1).coerceAtMost(x.totalChapters)) else x })
                            },
                            shape = CircleShape,
                        ) { Text("+1 Chapter") }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newBadge, onValueChange = { newBadge = it }, label = "Add $kidLabel Pamphlet", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (newBadge.isNotBlank()) {
                        val added = PamphletReadingItem(
                            id = "pam-${UUID.randomUUID().toString().take(6)}",
                            youthKey = selectedKid,
                            badgeName = newBadge.trim(),
                            chaptersDone = 0,
                            totalChapters = 6,
                            worksheetNote = "Pamphlet reading started",
                        )
                        save(items + added)
                        newBadge = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Add") }
        }
    }
}

// ============================================================================
// WAVE 7.4 · DRIVING: CORRIDOR GAS PRICE-SPREAD & TOP-TIER FUEL LOG CARD
// ============================================================================

@Composable
fun CorridorGasSpreadTopTierCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[CorridorGasSpreadTopTierEngine.SETTINGS_KEY]
    val stations = remember(raw) { CorridorGasSpreadTopTierEngine.parseStations(raw) }
    val sorted = remember(stations) { stations.sortedBy { it.pricePerGal } }
    val savings = remember(stations) { CorridorGasSpreadTopTierEngine.computeTankSpreadSavingsUsd(stations) }

    fun save(next: List<com.geist.commandcenter.data.CorridorGasStation>) {
        viewModel.saveSetting(
            CorridorGasSpreadTopTierEngine.SETTINGS_KEY,
            CorridorGasSpreadTopTierEngine.encodeStations(next),
        )
    }

    CollapsibleBentoCard(
        title = "Corridor Gas Price-Spread & Top-Tier Log",
        subtitle = "PA-724 / US-422 / PA-100 regular 87 spread & GDI Top-Tier detergent stations",
        icon = Icons.Default.LocalGasStation,
        badgeText = "Save ${CommuteMath.formatUsd(savings)}/tank",
        initiallyExpanded = false,
    ) {
        sorted.forEachIndexed { idx, st ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${if (idx == 0) "🟢 BEST · " else ""}${st.stationName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${st.corridorTag}${if (st.isTopTier) " · ★ Top-Tier GDI Safe" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { save(stations.map { if (it.id == st.id) it.copy(pricePerGal = it.pricePerGal - 0.02) else it }) },
                            shape = CircleShape,
                        ) { Text("−2¢") }
                        Text(String.format(Locale.US, "$%.2f", st.pricePerGal), fontWeight = FontWeight.ExtraBold)
                        OutlinedButton(
                            onClick = { save(stations.map { if (it.id == st.id) it.copy(pricePerGal = it.pricePerGal + 0.02) else it }) },
                            shape = CircleShape,
                        ) { Text("+2¢") }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 7.5 · PLAYSTATION HUB: OPEN-WORLD COLLECTIBLE & DISTRICT TRACKER CARD
// ============================================================================

@Composable
fun OpenWorldCollectibleDistrictCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[OpenWorldCollectibleDistrictEngine.SETTINGS_KEY]
    val rows = remember(raw) { OpenWorldCollectibleDistrictEngine.parseRows(raw) }
    var filter by remember { mutableStateOf("ALL") }

    val visible = rows.filter {
        when (filter) {
            "SPIDER" -> it.gameTitle.contains("Spider-Man")
            "HOGWARTS" -> it.gameTitle.contains("Hogwarts")
            "JEDI" -> it.gameTitle.contains("Jedi")
            else -> true
        }
    }

    fun save(next: List<com.geist.commandcenter.data.OpenWorldTrackerRow>) {
        viewModel.saveSetting(
            OpenWorldCollectibleDistrictEngine.SETTINGS_KEY,
            OpenWorldCollectibleDistrictEngine.encodeRows(next),
        )
    }

    CollapsibleBentoCard(
        title = "Open-World Collectible & District Tracker",
        subtitle = "Spider-Man 1 / Miles Morales / 2, Hogwarts Legacy & Star Wars Jedi Fallen Order / Survivor",
        icon = Icons.Default.Explore,
        badgeText = "${rows.count { it.collected >= it.total }}/${rows.size} Maxed",
        initiallyExpanded = true,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "ALL" to "All Worlds",
                "SPIDER" to "🕸️ Spider-Man",
                "HOGWARTS" to "🪄 Hogwarts",
                "JEDI" to "⚔️ Star Wars Jedi",
            ).forEach { (k, lbl) ->
                FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(lbl) })
            }
        }

        visible.forEach { r ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(r.gameTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(r.categoryLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${r.collected}/${r.total} (${r.pct}%)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    LinearProgressIndicator(
                        progress = { r.pct / 100f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    )
                    Text(r.rewardNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { save(rows.map { if (it.id == r.id) it.copy(collected = (it.collected - 1).coerceAtLeast(0)) else it }) },
                            shape = CircleShape,
                        ) { Text("−1") }
                        Button(
                            onClick = { save(rows.map { if (it.id == r.id) it.copy(collected = (it.collected + 1).coerceAtMost(it.total)) else it }) },
                            shape = CircleShape,
                        ) { Text("+1 Found") }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 8.1 · FAMILY: KIDS' MORNING & AFTER-SCHOOL ROUTINE STREAKS CARD
// ============================================================================

@Composable
fun KidsRoutineStreaksCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val raw = state.settings[KidsRoutineStreaksEngine.SETTINGS_KEY]
    val st = remember(raw, todayIso) { KidsRoutineStreaksEngine.parse(raw, todayIso) }

    fun toggle(kid: String, item: String) {
        val next = KidsRoutineStreaksEngine.toggleCheck(st, kid, item, todayIso)
        viewModel.saveSetting(
            KidsRoutineStreaksEngine.SETTINGS_KEY,
            KidsRoutineStreaksEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "Kids' Morning & After-School Routine Streaks",
        subtitle = "Backpack, band instrument, softball/baseball cleats & Scout handbook checkoffs",
        icon = Icons.Default.Star,
        badgeText = "🔥 A:${st.aubreeStreakDays}d · C:${st.chaseStreakDays}d",
        initiallyExpanded = false,
    ) {
        listOf(
            Quad4("aubree", "Aubree", st.aubreeStreakDays, st.aubreeChecksToday) to KidsRoutineStreaksEngine.AUBREE_ITEMS,
            Quad4("chase", "Chase", st.chaseStreakDays, st.chaseChecksToday) to KidsRoutineStreaksEngine.CHASE_ITEMS,
        ).forEach { (meta, items) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${meta.name} · 🔥 ${meta.streak}-Day Streak (${meta.checked.size}/${items.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    items.forEach { item ->
                        val done = item in meta.checked
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { toggle(meta.key, item) },
                        ) {
                            Checkbox(checked = done, onCheckedChange = { toggle(meta.key, item) })
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (done) TextDecoration.LineThrough else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class Quad4(val key: String, val name: String, val streak: Int, val checked: List<String>)

// ============================================================================
// WAVE 8.2 · WORK (ZERO-PHI): LN2 CRYO CANISTER REFILL & ROOM STOCKING CARD
// ============================================================================

@Composable
fun Ln2CryoAndRoomStockingCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val raw = state.settings[Ln2CryoAndRoomStockingEngine.SETTINGS_KEY]
    val st = remember(raw, todayIso) { Ln2CryoAndRoomStockingEngine.parseForToday(raw, todayIso) }

    fun save(next: com.geist.commandcenter.data.Ln2CryoStockState) {
        viewModel.saveSetting(
            Ln2CryoAndRoomStockingEngine.SETTINGS_KEY,
            Ln2CryoAndRoomStockingEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "LN2 Cryo Canister Refill & Room Stocking",
        subtitle = "Zero-PHI morning Dewar tank level, Brymill cryo gun refill & 28-day lidocaine par",
        icon = Icons.Default.CheckCircle,
        badgeText = "${st.done.size}/${Ln2CryoAndRoomStockingEngine.STEPS.size} · ${st.dewarPct}%",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(100, 75, 50, 25, 15).forEach { pct ->
                FilterChip(
                    selected = st.dewarPct == pct,
                    onClick = { save(st.copy(dewarPct = pct)) },
                    label = { Text("Dewar $pct%") },
                )
            }
        }
        Ln2CryoAndRoomStockingEngine.STEPS.forEach { step ->
            val done = step in st.done
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        val nextDone = if (done) st.done - step else st.done + step
                        save(st.copy(done = nextDone))
                    },
            ) {
                Checkbox(
                    checked = done,
                    onCheckedChange = {
                        val nextDone = if (done) st.done - step else st.done + step
                        save(st.copy(done = nextDone))
                    },
                )
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

// ============================================================================
// WAVE 8.3 · WORK: HOLIDAY PAY, FLOATING HOLIDAY & OVERTIME WEEK OPTIMIZER CARD
// ============================================================================

@Composable
fun HolidayPayAndOtOptimizerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val baseRate = state.settings["hourlyPayRate"]?.toDoubleOrNull() ?: 21.96
    val raw = state.settings[HolidayPayAndOtOptimizerEngine.SETTINGS_KEY]
    val st = remember(raw) { HolidayPayAndOtOptimizerEngine.parse(raw) }
    val eval = remember(st, baseRate) { HolidayPayAndOtOptimizerEngine.evaluate(st, baseRate) }

    fun save(next: HolidayOtOptimizerState) {
        viewModel.saveSetting(
            HolidayPayAndOtOptimizerEngine.SETTINGS_KEY,
            HolidayPayAndOtOptimizerEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "Holiday Pay, Floating Holiday & OT Optimizer",
        subtitle = "Models $21.96/hr straight Holiday/Float hours vs >40h physical clinic OT ($32.94/hr)",
        icon = Icons.Default.Schedule,
        badgeText = CommuteMath.formatUsd(eval.totalGrossUsd),
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(
                value = st.workedClinicHours.toInt().toString(),
                onValueChange = { save(st.copy(workedClinicHours = it.toDoubleOrNull() ?: 0.0)) },
                label = "Worked Clinic Hrs",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = st.holidayPaidHours.toInt().toString(),
                onValueChange = { save(st.copy(holidayPaidHours = it.toDoubleOrNull() ?: 0.0)) },
                label = "Holiday/Float Hrs (1.0x)",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(
                value = st.workedOnHolidayHours.toInt().toString(),
                onValueChange = { save(st.copy(workedOnHolidayHours = it.toDoubleOrNull() ?: 0.0)) },
                label = "Worked Holiday Hrs (1.5x)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = st.floatingHolidaysRemaining.toString(),
                onValueChange = { save(st.copy(floatingHolidaysRemaining = it.toIntOrNull() ?: 0)) },
                label = "Floating Days Banked",
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = eval.advisoryLine,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

// ============================================================================
// WAVE 8.4 · SCOUTING: FRONTIER UNIT VISIT VOICE-TO-BULLET FORMATTER CARD
// ============================================================================

@Composable
fun CommissionerVoiceToBulletCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    var unitName by remember { mutableStateOf("Troop 595 (Frontier District)") }
    var rawTranscript by remember {
        mutableStateOf("Great energy tonight with 22 Scouts present. SPL ran opening flags and patrol first aid relay. Key 3 confirmed 100% YPT current ahead of charter window. Follow up on HMSR summer camp medical forms next month.")
    }
    var copied by remember { mutableStateOf(false) }

    val formatted = remember(unitName, todayIso, rawTranscript) {
        CommissionerVoiceToBulletEngine.formatToBullets(unitName, todayIso, rawTranscript)
    }

    CollapsibleBentoCard(
        title = "Unit Visit Voice-to-Bullet Commissioner Formatter",
        subtitle = "Turns raw unit visit dictation into Scouting America Commissioner Tools bullets",
        icon = Icons.Default.Mic,
        badgeText = "Frontier #528",
        initiallyExpanded = false,
    ) {
        ModernTextField(value = unitName, onValueChange = { unitName = it }, label = "Frontier District Unit", modifier = Modifier.fillMaxWidth())
        ModernTextField(
            value = rawTranscript,
            onValueChange = { rawTranscript = it },
            label = "Dictated / Quick Visit Notes",
            singleLine = false,
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = formatted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
            )
        }
        Button(
            onClick = {
                copyTextV74(context, "Frontier Commissioner Bullets", formatted)
                viewModel.saveSetting(CommissionerVoiceToBulletEngine.SETTINGS_KEY, formatted)
                copied = true
            },
            shape = CircleShape,
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(if (copied) " ✓ Copied Bullets" else " Copy Formatted Bullets")
        }
    }
}

// ============================================================================
// WAVE 8.5 · DRIVING: DUAL-KIA WIPER, CABIN FILTER & HEADLIGHT COUNTDOWN CARD
// ============================================================================

@Composable
fun DualKiaWiperCabinBulbCountdownCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val raw = state.settings[DualKiaWiperCabinBulbEngine.SETTINGS_KEY]
    val parts = remember(raw) { DualKiaWiperCabinBulbEngine.parseParts(raw) }
    val dueSoon = parts.count { it.monthsRemaining <= 2 }

    CollapsibleBentoCard(
        title = "Dual-Kia Wiper, Cabin Filter & Bulb Countdown",
        subtitle = "Exact blade lengths & cabin HEPA OEM part numbers for 2023 & 2016 Kia Soul",
        icon = Icons.Default.Build,
        badgeText = if (dueSoon > 0) "$dueSoon Due ≤2m" else "✓ Fresh",
        initiallyExpanded = false,
    ) {
        parts.forEach { p ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.vehicleLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        Text(p.partName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${p.oemSpec} · ~${p.monthsRemaining} mo left", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            val updated = parts.map {
                                if (it.id == p.id) it.copy(monthsRemaining = it.intervalMonths, lastReplacedIso = todayIso) else it
                            }
                            viewModel.saveSetting(
                                DualKiaWiperCabinBulbEngine.SETTINGS_KEY,
                                DualKiaWiperCabinBulbEngine.encodeParts(updated),
                            )
                        },
                        shape = CircleShape,
                    ) {
                        Text("Replaced", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 8.6 · PLAYSTATION HUB: JURASSIC WORLD EVOLUTION 1–3 PARK ARCHITECT CARD
// ============================================================================

@Composable
fun JurassicParkArchitectCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[JurassicParkArchitectEngine.SETTINGS_KEY]
    val st = remember(raw) { JurassicParkArchitectEngine.parse(raw) }

    fun save(next: com.geist.commandcenter.data.JurassicParkArchitectState) {
        viewModel.saveSetting(
            JurassicParkArchitectEngine.SETTINGS_KEY,
            JurassicParkArchitectEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "Jurassic World Evolution 1–3 Park Architect",
        subtitle = "5.0★ Island Rating Calculator, Dino Cohabitation Chart & Storm Shelter Checklist",
        icon = Icons.Default.Star,
        badgeText = "${String.format(Locale.US, "%.2f", st.projectedStarRating)} ★",
        initiallyExpanded = true,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Jurassic World Evolution 3", "Jurassic World Evolution 2", "Jurassic World Evolution").forEach { gv ->
                FilterChip(
                    selected = st.gameVersion == gv,
                    onClick = { save(st.copy(gameVersion = gv)) },
                    label = { Text("🦖 ${gv.replace("Jurassic World Evolution", "JWE")}") },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(
                value = st.dinoAppealPct.toString(),
                onValueChange = { save(st.copy(dinoAppealPct = (it.toIntOrNull() ?: 0).coerceIn(0, 100))) },
                label = "Dino Appeal %",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = st.amenityCoveragePct.toString(),
                onValueChange = { save(st.copy(amenityCoveragePct = (it.toIntOrNull() ?: 0).coerceIn(0, 100))) },
                label = "Amenity %",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(
                value = st.shelterCoveragePct.toString(),
                onValueChange = { save(st.copy(shelterCoveragePct = (it.toIntOrNull() ?: 0).coerceIn(0, 100))) },
                label = "Storm Shelter %",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = st.transportPct.toString(),
                onValueChange = { save(st.copy(transportPct = (it.toIntOrNull() ?: 0).coerceIn(0, 100))) },
                label = "Transport %",
                modifier = Modifier.weight(1f),
            )
        }

        Surface(shape = RoundedCornerShape(14.dp), color = Forest800, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Projected Island Rating: ${String.format(Locale.US, "%.2f", st.projectedStarRating)} / 5.00 ★ (${st.gameVersion})",
                color = Gold500,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(12.dp),
            )
        }

        Text("Dinosaur Cohabitation Compatibility", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        JurassicParkArchitectEngine.COHABITATION_RULES.forEach { rule ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${rule.verdict} · ${rule.pairing}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                    Text(rule.note, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Text("Storm Defense Checklist", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        JurassicParkArchitectEngine.SHELTER_CHECKLIST.forEach { item ->
            val done = item in st.checkedItems
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val next = if (done) st.checkedItems - item else st.checkedItems + item
                        save(st.copy(checkedItems = next))
                    },
            ) {
                Checkbox(
                    checked = done,
                    onCheckedChange = {
                        val next = if (done) st.checkedItems - item else st.checkedItems + item
                        save(st.copy(checkedItems = next))
                    },
                )
                Text(item, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ============================================================================
// WAVE 9.1 · FAMILY: 19508 HOME FILTER, SOFTENER, SMOKE BATTERY & HVAC LOG CARD
// ============================================================================

@Composable
fun Home19508SeasonalApplianceLogCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val raw = state.settings[Home19508SeasonalApplianceEngine.SETTINGS_KEY]
    val tasks = remember(raw) { Home19508SeasonalApplianceEngine.parseTasks(raw) }
    val dueCount = tasks.count { it.daysRemaining(todayIso) <= 7 }

    CollapsibleBentoCard(
        title = "19508 Home Filter, Softener, Smoke & HVAC Log",
        subtitle = "2-way Co-Captain synced seasonal household reminders for Birdsboro 19508",
        icon = Icons.Default.Home,
        badgeText = if (dueCount > 0) "$dueCount Due ≤7d" else "✓ Current",
        initiallyExpanded = false,
    ) {
        tasks.forEach { t ->
            val rem = t.daysRemaining(todayIso)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (rem <= 7) Color(0x22F59E0B) else MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.taskTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("${t.specNote} · Last: ${t.lastDoneIso} (${if (rem <= 0) "Overdue ${-rem}d" else "${rem}d left"})", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            val updated = tasks.map { if (it.id == t.id) it.copy(lastDoneIso = todayIso) else it }
                            viewModel.saveSetting(
                                Home19508SeasonalApplianceEngine.SETTINGS_KEY,
                                Home19508SeasonalApplianceEngine.encodeTasks(updated),
                            )
                        },
                        shape = CircleShape,
                    ) {
                        Text("Done", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

// ============================================================================
// WAVE 9.2 · WORK: QUICK 1-TAP LUNCH BREAK AUTO-COUNTDOWN (PIXEL WATCH 4 3-MIN BUZZ)
// ============================================================================

@Composable
fun QuickLunchBreakCountdownCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val activeEntry = state.timeEntries.firstOrNull { it.isActive }
    val raw = state.settings[QuickLunchBreakCountdownEngine.SETTINGS_KEY]
    val cfg = remember(raw) { QuickLunchBreakCountdownEngine.parse(raw) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val breakEndMs = if (activeEntry != null && activeEntry.isOnBreak) {
        activeEntry.breakStartEpochMs + (cfg.targetMinutes * 60_000L)
    } else {
        cfg.manualEndEpochMs
    }

    LaunchedEffect(breakEndMs) {
        while (breakEndMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val remSec = if (breakEndMs > nowMs) ((breakEndMs - nowMs) / 1000L) else 0L
    val mm = remSec / 60L
    val ss = remSec % 60L

    fun save(next: LunchBreakCountdownState) {
        viewModel.saveSetting(
            QuickLunchBreakCountdownEngine.SETTINGS_KEY,
            QuickLunchBreakCountdownEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "1-Tap Lunch Break Countdown (Watch 4 3-Min Buzz)",
        subtitle = "Schedules phone alarm + Pixel Watch 4 wrist haptic buzz 3 minutes before punch-back-in",
        icon = Icons.Default.Schedule,
        badgeText = if (remSec > 0L) String.format(Locale.US, "%d:%02d Left", mm, ss) else "${cfg.targetMinutes}m Preset",
        initiallyExpanded = true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30, 45, 60).forEach { mins ->
                FilterChip(
                    selected = cfg.targetMinutes == mins,
                    onClick = { save(cfg.copy(targetMinutes = mins)) },
                    label = { Text("$mins Min") },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val startMs = System.currentTimeMillis()
                    val endMs = startMs + cfg.targetMinutes * 60_000L
                    save(cfg.copy(manualEndEpochMs = endMs))
                    val warnMs = QuickLunchBreakCountdownEngine.computeThreeMinWarningTriggerEpochMs(startMs, cfg.targetMinutes)
                    GeistNotificationScheduler.scheduleOrCancelLunchBreakThreeMinBuzz(
                        context = context,
                        triggerAtEpochMs = warnMs,
                        targetMinutes = cfg.targetMinutes,
                    )
                    if (activeEntry != null && !activeEntry.isOnBreak) {
                        viewModel.toggleBreak(activeEntry.id)
                    } else {
                        PhoneWatchSyncManager.pushLatestFromDbAsync(context)
                    }
                },
                shape = CircleShape,
            ) {
                Text("▶ Start ${cfg.targetMinutes}m Break & Arm Watch 4 Buzz")
            }
            if (remSec > 0L) {
                OutlinedButton(
                    onClick = {
                        save(cfg.copy(manualEndEpochMs = 0L))
                        GeistNotificationScheduler.scheduleOrCancelLunchBreakThreeMinBuzz(
                            context = context,
                            triggerAtEpochMs = 0L,
                            targetMinutes = cfg.targetMinutes,
                        )
                    },
                    shape = CircleShape,
                ) { Text("Clear") }
            }
        }

        if (remSec > 0L) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (remSec <= QuickLunchBreakCountdownEngine.THREE_MIN_BUZZ_SECONDS) Color(0xFFF59E0B) else Forest800,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (remSec <= QuickLunchBreakCountdownEngine.THREE_MIN_BUZZ_SECONDS) {
                        String.format(Locale.US, "🔔 %d:%02d LEFT — Pixel Watch 4 3-Min Warning Active!", mm, ss)
                    } else {
                        String.format(Locale.US, "⏱️ %d:%02d remaining · Watch 4 buzzes at 3:00 left", mm, ss)
                    },
                    color = if (remSec <= QuickLunchBreakCountdownEngine.THREE_MIN_BUZZ_SECONDS) Color(0xFF0A1A13) else Gold500,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

// ============================================================================
// WAVE 9.3 · SCOUTING: KITTATINNY LODGE #5 PATCH TRADING INVENTORY CARD
// ============================================================================

@Composable
fun KittatinnyLodge5PatchTradingCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[KittatinnyLodge5PatchTradingEngine.SETTINGS_KEY]
    val patches = remember(raw) { KittatinnyLodge5PatchTradingEngine.parsePatches(raw) }
    var newTitle by remember { mutableStateOf("") }
    var newOwner by remember { mutableStateOf("Chad") }

    fun save(next: List<KittatinnyPatchItem>) {
        viewModel.saveSetting(
            KittatinnyLodge5PatchTradingEngine.SETTINGS_KEY,
            KittatinnyLodge5PatchTradingEngine.encodePatches(next),
        )
    }

    val dupes = patches.sumOf { it.tradeableDuplicates }

    CollapsibleBentoCard(
        title = "Kittatinny Lodge #5 Flap & Patch Trading Vault",
        subtitle = "Tracks OA Lodge #5 flaps, Hawk Mountain #528 CSPs & tradeable duplicates",
        icon = Icons.Default.EmojiEvents,
        badgeText = "$dupes Tradeable",
        initiallyExpanded = false,
    ) {
        patches.forEach { p ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.patchTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("${p.ownerName} · ${p.category}${if (p.tradeableDuplicates > 0) " (${p.tradeableDuplicates} to trade)" else ""}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { save(patches.map { if (it.id == p.id) it.copy(qtyOwned = (it.qtyOwned - 1).coerceAtLeast(0)) else it }) },
                            shape = CircleShape,
                        ) { Text("−") }
                        Text("x${p.qtyOwned}", fontWeight = FontWeight.ExtraBold)
                        Button(
                            onClick = { save(patches.map { if (it.id == p.id) it.copy(qtyOwned = it.qtyOwned + 1) else it }) },
                            shape = CircleShape,
                        ) { Text("+") }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Chad", "Aubree", "Chase", "Family Trade Box").forEach { o ->
                FilterChip(selected = newOwner == o, onClick = { newOwner = o }, label = { Text(o) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = newTitle, onValueChange = { newTitle = it }, label = "Add Lodge #5 Flap / Patch", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (newTitle.isNotBlank()) {
                        save(
                            patches + KittatinnyPatchItem(
                                id = "kp-${UUID.randomUUID().toString().take(6)}",
                                patchTitle = newTitle.trim(),
                                ownerName = newOwner,
                                category = "Lodge #5 / #528",
                                qtyOwned = 1,
                            )
                        )
                        newTitle = ""
                    }
                },
                shape = CircleShape,
            ) { Text("+ Add") }
        }
    }
}

// ============================================================================
// WAVE 9.4 · DRIVING: TIRE PSI SEASONAL COLD-SNAP DROP CALCULATOR CARD
// ============================================================================

@Composable
fun TirePsiColdSnapDropCalculatorCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[TirePsiColdSnapDropEngine.SETTINGS_KEY]
    val st = remember(raw) { TirePsiColdSnapDropEngine.parse(raw) }
    val eval = remember(st) { TirePsiColdSnapDropEngine.evaluate(st) }

    fun save(next: TirePsiColdSnapState) {
        viewModel.saveSetting(
            TirePsiColdSnapDropEngine.SETTINGS_KEY,
            TirePsiColdSnapDropEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "Tire PSI Seasonal Cold-Snap Drop Calculator",
        subtitle = "33–35 PSI Dual-Kia target adjustment (~1.0 PSI drop per 10°F PA cold snap)",
        icon = Icons.Default.DirectionsCar,
        badgeText = "Est ${eval.estimatedMorningColdPsi} PSI",
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(
                value = st.doorJambTargetPsi.toInt().toString(),
                onValueChange = { save(st.copy(doorJambTargetPsi = (it.toDoubleOrNull() ?: 34.0))) },
                label = "Target PSI (33–35)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = st.lastFilledTempF.toString(),
                onValueChange = { save(st.copy(lastFilledTempF = it.toIntOrNull() ?: 60)) },
                label = "Filled Temp °F",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = st.morningTempF.toString(),
                onValueChange = { save(st.copy(morningTempF = it.toIntOrNull() ?: 28)) },
                label = "Morning °F",
                modifier = Modifier.weight(1f),
            )
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (eval.tpmsWarningRisk) Color(0x22F59E0B) else Color(0x2210B981),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = eval.headline,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

// ============================================================================
// WAVE 9.5 · PLAYSTATION HUB: WATCH DOGS 2 & 3 + PHILLY FRANCHISES CARD
// ============================================================================

@Composable
fun WatchDogsDedSecAndPhillyFranchiseCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[WatchDogsDedSecAndPhillyFranchiseEngine.SETTINGS_KEY]
    val st = remember(raw) { WatchDogsDedSecAndPhillyFranchiseEngine.parse(raw) }

    fun save(next: com.geist.commandcenter.data.WatchDogsAndPhillyState) {
        viewModel.saveSetting(
            WatchDogsDedSecAndPhillyFranchiseEngine.SETTINGS_KEY,
            WatchDogsDedSecAndPhillyFranchiseEngine.encode(next),
        )
    }

    CollapsibleBentoCard(
        title = "Philly Big-3 PS5 Franchises & Watch Dogs 2–3 DedSec Desk",
        subtitle = "MLB The Show 26 Phillies, NBA 2K Sixers, EA NHL Flyers + DedSec Operative/Tech Nodes",
        icon = Icons.Default.EmojiEvents,
        badgeText = "DedSec ${st.doneNodes.size}/${WatchDogsDedSecAndPhillyFranchiseEngine.WATCHDOGS_NODES.size}",
        initiallyExpanded = true,
    ) {
        Text("⚾🏀🏒 Philly PS5 Franchise Season Tracker", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        st.franchises.forEach { f ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${f.gameTitle} · ${f.seasonLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${f.teamName} (${f.wins}-${f.losses}${if (f.gameTitle.contains("NHL")) "-${f.otLosses}" else ""})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(f.starNote, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { save(st.copy(franchises = st.franchises.map { if (it.id == f.id) it.copy(wins = it.wins + 1) else it })) },
                            shape = CircleShape,
                        ) { Text("+W") }
                        OutlinedButton(
                            onClick = { save(st.copy(franchises = st.franchises.map { if (it.id == f.id) it.copy(losses = it.losses + 1) else it })) },
                            shape = CircleShape,
                        ) { Text("+L") }
                    }
                }
            }
        }

        HorizontalDivider()
        Text("💻 Watch Dogs 2 & Watch Dogs: Legion Tech / Operatives", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        WatchDogsDedSecAndPhillyFranchiseEngine.WATCHDOGS_NODES.forEach { node ->
            val done = node in st.doneNodes
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val next = if (done) st.doneNodes - node else st.doneNodes + node
                        save(st.copy(doneNodes = next))
                    },
            ) {
                Checkbox(
                    checked = done,
                    onCheckedChange = {
                        val next = if (done) st.doneNodes - node else st.doneNodes + node
                        save(st.copy(doneNodes = next))
                    },
                )
                Text(node, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ============================================================================
// WAVES 6–9 · 🚗 ANDROID AUTO 2023 KIA SOUL 10.25" MIRROR EXPANSION CARD
// ============================================================================

@Composable
fun AndroidAutoWaves6To9MirrorCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawCfg = state.settings[AndroidAutoWaves6To9Engine.WEATHER_SETTINGS_KEY]
    val cfg = remember(rawCfg) { AndroidAutoWaves6To9Engine.parseWeatherConfig(rawCfg) }

    CollapsibleBentoCard(
        title = "Android Auto Waves 6–9 Car Deck (2023 Kia Soul 10.25\")",
        subtitle = "Evening Kids' Pickups, 1-Tap +10m Late Flag, #528 / HMSR Sites & First-Ignition Weather Leave-By",
        icon = Icons.Default.DirectionsCar,
        badgeText = cfg.tierLabel,
        initiallyExpanded = false,
    ) {
        Text("Wave 9 · First-Ignition Morning Weather Buffer", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "CLEAR" to "☀️ Clear (+0m)",
                "RAIN" to "🌧️ Rain (+8m)",
                "FROST_FOG" to "🌫️ Frost (+12m)",
                "PA_SNOW_BRINE" to "❄️ PA Snow (+22m)",
            ).forEach { (k, lbl) ->
                FilterChip(
                    selected = cfg.weatherTier == k,
                    onClick = {
                        viewModel.saveSetting(
                            AndroidAutoWaves6To9Engine.WEATHER_SETTINGS_KEY,
                            AndroidAutoWaves6To9Engine.encodeWeatherConfig(cfg.copy(weatherTier = k)),
                        )
                    },
                    label = { Text(lbl) },
                )
            }
        }

        Button(
            onClick = {
                val activeOrTodayId = state.timeEntries.firstOrNull { it.isActive }?.clinicId
                    ?: state.shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
                    ?: "exeter"
                val clinic = state.clinics.firstOrNull { it.id == activeOrTodayId }
                val now24 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                val dispatched = AndroidAutoWaves6To9Engine.buildRunning10LateArrivalState(
                    todayIso = todayIso,
                    nowTime24 = now24,
                    clinic = clinic,
                )
                viewModel.saveSetting(
                    CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY,
                    CoCaptainLiveArrivalAndWeekendEngine.encodeArrival(dispatched),
                )
                GeistCommandWidgetProvider.refreshAllWidgets(context)
            },
            shape = CircleShape,
        ) {
            Text("⏱️ Stamp \"Running 10 Min Late from Clinic\" to Alyssa Bar")
        }
    }
}
