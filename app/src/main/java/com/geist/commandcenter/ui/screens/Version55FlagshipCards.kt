package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.geist.commandcenter.data.BiweeklyPaydayAndDuesRadarEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DualKiaTrueCostAnalyzerEngine
import com.geist.commandcenter.data.KiaCostAssumption
import com.geist.commandcenter.data.KiaGloveboxAndFuelEngine
import com.geist.commandcenter.data.KidDuesFundraiserItem
import com.geist.commandcenter.data.KidsDuesAndFundraiserEngine
import com.geist.commandcenter.data.MileageClaimDepositRecord
import com.geist.commandcenter.data.MileageDepositMatcherEngine
import com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine
import com.geist.commandcenter.data.PayRateHistoryLedgerEngine
import com.geist.commandcenter.data.PayRateHistoryRecord
import com.geist.commandcenter.data.ReimbursementLedgerEngine
import com.geist.commandcenter.data.ScoutingVolunteerReceipt
import com.geist.commandcenter.data.ScoutingVolunteerReceiptVaultEngine
import com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyV55Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. WORK -> PAY: PAY-RATE HISTORY & EFFECTIVE-DATE RAISE LEDGER CARD
// ============================================================================

@Composable
fun PayRateHistoryRaiseLedgerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val currentYear = remember { LocalDate.now().year }
    val raw = state.settings[PayRateHistoryLedgerEngine.SETTINGS_KEY]
    val records = remember(raw) { PayRateHistoryLedgerEngine.parseRecords(raw) }
    val audit = remember(currentYear, state.timeEntries, records, todayIso) {
        PayRateHistoryLedgerEngine.auditYearToDate(
            year = currentYear,
            timeEntries = state.timeEntries,
            records = records,
            todayIso = todayIso,
        )
    }

    var effDate by remember { mutableStateOf(todayIso) }
    var newRate by remember { mutableStateOf("") }
    var newNote by remember { mutableStateOf("Annual Merit / Float Raise") }

    CollapsibleBentoCard(
        title = "Pay-Rate History & Effective-Date Raise Ledger",
        subtitle = "Active: ${CommuteMath.formatUsd(audit.activeRateTodayUsd)}/hr (1.5x OT ${CommuteMath.formatUsd(audit.activeOvertimeRateUsd)}/hr) — preserves historical shifts",
        badgeText = "${CommuteMath.formatUsd(audit.activeRateTodayUsd)}/hr",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "$currentYear YTD EFFECTIVE-DATE PAY AUDIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold500,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.2f", audit.totalWorkedHoursYtd)} hrs worked (${String.format(Locale.US, "%.2f", audit.totalOvertimeHoursYtd)}h OT) → ${CommuteMath.formatUsd(audit.exactHistoricalGrossUsdYtd)} gross",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Shifts before a raise date remain locked at their historical rate; shifts on/after automatically use the new rate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            records.forEach { rec ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Effective ${rec.effectiveDateIso} · ${CommuteMath.formatUsd(rec.hourlyRateUsd)}/hr (OT ${CommuteMath.formatUsd(rec.overtimeRateUsd)}/hr)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (rec.note.isNotBlank()) {
                                Text(
                                    text = rec.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (records.size > 1) {
                            IconButton(
                                onClick = {
                                    val next = records.filterNot { it.id == rec.id }
                                    val activeAfter = PayRateHistoryLedgerEngine.resolveRateForDate(todayIso, next)
                                    viewModel.saveSetting(
                                        PayRateHistoryLedgerEngine.SETTINGS_KEY,
                                        PayRateHistoryLedgerEngine.encodeRecords(next),
                                    )
                                    viewModel.saveSetting("hourlyPayRate", String.format(Locale.US, "%.2f", activeAfter))
                                    viewModel.saveSetting("ccmaHourlyRateUsd", String.format(Locale.US, "%.2f", activeAfter))
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete raise")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DatePickerPill(
                    label = "Effective Date",
                    dateIso = effDate,
                    onDateSelected = { effDate = it },
                    modifier = Modifier.weight(1.1f),
                )
                ModernTextField(
                    value = newRate,
                    onValueChange = { newRate = it },
                    label = "New $/hr",
                    modifier = Modifier.weight(0.85f),
                )
            }
            ModernTextField(
                value = newNote,
                onValueChange = { newNote = it },
                label = "Raise / Differential Note",
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val parsed = newRate.trim().toDoubleOrNull() ?: return@Button
                    if (parsed <= 0.0) return@Button
                    val created = PayRateHistoryRecord(
                        id = UUID.randomUUID().toString(),
                        effectiveDateIso = effDate.ifBlank { todayIso },
                        hourlyRateUsd = parsed,
                        note = newNote.trim(),
                    )
                    val updated = (records + created).sortedBy { it.effectiveDateIso }
                    val activeNow = PayRateHistoryLedgerEngine.resolveRateForDate(todayIso, updated)
                    viewModel.saveSetting(
                        PayRateHistoryLedgerEngine.SETTINGS_KEY,
                        PayRateHistoryLedgerEngine.encodeRecords(updated),
                    )
                    viewModel.saveSetting("hourlyPayRate", String.format(Locale.US, "%.2f", activeNow))
                    viewModel.saveSetting("ccmaHourlyRateUsd", String.format(Locale.US, "%.2f", activeNow))
                    newRate = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Effective-Date Rate", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 2. WORK -> PAY: MILEAGE CHECK DEPOSIT MATCHER (SUBMITTED VS DEPOSITED)
// ============================================================================

@Composable
fun MileageDepositMatcherCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val currentMonth = remember { todayIso.take(7) }
    val allTimeReimb = remember(state.shifts, state.settings) {
        ReimbursementLedgerEngine.summarizeScope(
            shifts = state.shifts,
            settings = state.settings,
        )
    }
    val monthReimb = remember(state.shifts, state.settings, currentMonth) {
        ReimbursementLedgerEngine.summarizeScope(
            shifts = state.shifts,
            settings = state.settings,
            datePredicate = { it.startsWith(currentMonth) },
        )
    }

    val raw = state.settings[MileageDepositMatcherEngine.SETTINGS_KEY]
    val records = remember(raw) { MileageDepositMatcherEngine.parseRecords(raw) }
    val recon = remember(records, allTimeReimb.totalPayoutUsd) {
        MileageDepositMatcherEngine.reconcile(records, allTimeReimb.totalPayoutUsd)
    }

    var periodLabel by remember(currentMonth) { mutableStateOf("$currentMonth Mileage Claim") }
    var claimedMiles by remember(monthReimb.totalReimbMiles) {
        mutableStateOf(String.format(Locale.US, "%.1f", monthReimb.totalReimbMiles))
    }
    var expectedUsd by remember(monthReimb.totalPayoutUsd) {
        mutableStateOf(String.format(Locale.US, "%.2f", monthReimb.totalPayoutUsd))
    }
    var depositDrafts by remember(records) {
        mutableStateOf(records.associate { it.id to String.format(Locale.US, "%.2f", if (it.depositedAmountUsd > 0.0) it.depositedAmountUsd else it.expectedPayoutUsd) })
    }

    CollapsibleBentoCard(
        title = "Mileage Check Deposit Matcher",
        subtitle = "Pending: ${CommuteMath.formatUsd(recon.totalSubmittedPendingUsd)} · Deposited: ${CommuteMath.formatUsd(recon.totalDepositedUsd)}",
        badgeText = if (recon.totalSubmittedPendingUsd > 0.0) "Pending Check" else "Reconciled ✓",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "SUBMITTED VS. DEPOSITED RECONCILIATION ($0.76/MI · -6.9 MI RT)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold500,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Unsubmitted Ledger Balance: ${CommuteMath.formatUsd(recon.unsubmittedBalanceUsd)} · Variance: ${CommuteMath.formatUsd(recon.totalVarianceUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            records.forEach { rec ->
                TonalListTile {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${rec.periodLabel} · ${rec.status.uppercase(Locale.US)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "Submitted ${rec.submittedDateIso} · ${rec.claimedReimbMiles} mi → Expected ${CommuteMath.formatUsd(rec.expectedPayoutUsd)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (rec.status == "Deposited") {
                                    Text(
                                        text = "Deposited ${rec.depositedDateIso}: ${CommuteMath.formatUsd(rec.depositedAmountUsd)} (Variance ${CommuteMath.formatUsd(rec.varianceUsd)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (kotlin.math.abs(rec.varianceUsd) < 0.05) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val next = records.filterNot { it.id == rec.id }
                                    viewModel.saveSetting(
                                        MileageDepositMatcherEngine.SETTINGS_KEY,
                                        MileageDepositMatcherEngine.encodeRecords(next),
                                    )
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete claim")
                            }
                        }

                        if (rec.status != "Deposited") {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ModernTextField(
                                    value = depositDrafts[rec.id] ?: String.format(Locale.US, "%.2f", rec.expectedPayoutUsd),
                                    onValueChange = { v -> depositDrafts = depositDrafts + (rec.id to v) },
                                    label = "Check Deposit $",
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val depVal = depositDrafts[rec.id]?.trim()?.toDoubleOrNull() ?: rec.expectedPayoutUsd
                                        val next = records.map {
                                            if (it.id == rec.id) {
                                                it.copy(
                                                    status = "Deposited",
                                                    depositedDateIso = todayIso,
                                                    depositedAmountUsd = depVal,
                                                )
                                            } else it
                                        }
                                        viewModel.saveSetting(
                                            MileageDepositMatcherEngine.SETTINGS_KEY,
                                            MileageDepositMatcherEngine.encodeRecords(next),
                                        )
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Mark Deposited")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            ModernTextField(
                value = periodLabel,
                onValueChange = { periodLabel = it },
                label = "Expense Claim Label (e.g. Dec 2026 Float Mileage)",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = claimedMiles,
                    onValueChange = {
                        claimedMiles = it
                        it.toDoubleOrNull()?.let { mi ->
                            val rate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
                            expectedUsd = String.format(Locale.US, "%.2f", mi * rate)
                        }
                    },
                    label = "Claimed Net Miles",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = expectedUsd,
                    onValueChange = { expectedUsd = it },
                    label = "Expected Check $",
                    modifier = Modifier.weight(1f),
                )
            }
            Button(
                onClick = {
                    if (periodLabel.isBlank()) return@Button
                    val created = MileageClaimDepositRecord(
                        id = UUID.randomUUID().toString(),
                        periodLabel = periodLabel.trim(),
                        submittedDateIso = todayIso,
                        claimedReimbMiles = claimedMiles.toDoubleOrNull() ?: 0.0,
                        expectedPayoutUsd = expectedUsd.toDoubleOrNull() ?: 0.0,
                        status = "Submitted",
                    )
                    viewModel.saveSetting(
                        MileageDepositMatcherEngine.SETTINGS_KEY,
                        MileageDepositMatcherEngine.encodeRecords(listOf(created) + records),
                    )
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Submitted Mileage Claim", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 3. DRIVING: TRUE DUAL-KIA COST-PER-MILE & REIMBURSEMENT MARGIN ANALYZER CARD
// ============================================================================

@Composable
fun DualKiaTrueCostAnalyzerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val ratePerMile = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val assumptions = remember(state.settings[DualKiaTrueCostAnalyzerEngine.SETTINGS_KEY]) {
        DualKiaTrueCostAnalyzerEngine.parseAssumptions(state.settings[DualKiaTrueCostAnalyzerEngine.SETTINGS_KEY])
    }
    val compConfigs = remember(state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY]) {
        PaVehicleComplianceAndPaceEngine.parseConfigs(state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY])
    }
    val fuelEntries = remember(state.settings[KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON]) {
        KiaGloveboxAndFuelEngine.parseFuelLogs(state.settings[KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON])
    }

    val breakdowns = remember(state.vehicles, assumptions, compConfigs, state.shifts, fuelEntries, ratePerMile) {
        state.vehicles.map { v ->
            val pred = PaVehicleComplianceAndPaceEngine.predictForVehicle(v, compConfigs[v.id], state.shifts)
            DualKiaTrueCostAnalyzerEngine.analyzeVehicle(
                vehicle = v,
                assumption = assumptions[v.id],
                weeklyMilesPace = pred.weeklyMilesPace,
                fuelEntries = fuelEntries,
                reimbRatePerMileUsd = ratePerMile,
            )
        }
    }

    val activeBreakdown = breakdowns.firstOrNull { it.vehicleId == activeVehicleId } ?: breakdowns.firstOrNull()
    val activeCfg = remember(activeVehicleId, assumptions) {
        assumptions[activeVehicleId] ?: DualKiaTrueCostAnalyzerEngine.defaultAssumptionFor(activeVehicleId)
    }

    var sfMonthlyInput by remember(activeVehicleId, activeCfg.monthlyInsuranceUsd) {
        mutableStateOf(String.format(Locale.US, "%.2f", activeCfg.monthlyInsuranceUsd))
    }
    var regInspAnnualInput by remember(activeVehicleId, activeCfg.annualRegAndInspectionUsd) {
        mutableStateOf(String.format(Locale.US, "%.2f", activeCfg.annualRegAndInspectionUsd))
    }
    var oilCostInput by remember(activeVehicleId, activeCfg.oilChangeCostUsd) {
        mutableStateOf(String.format(Locale.US, "%.2f", activeCfg.oilChangeCostUsd))
    }

    CollapsibleBentoCard(
        title = "True Dual-Kia Cost-Per-Mile & $0.76 Margin Analyzer",
        subtitle = activeBreakdown?.let {
            "Variable ${String.format(Locale.US, "$%.2f/mi", it.variableCostPerMileUsd)} · All-In ${String.format(Locale.US, "$%.2f/mi", it.trueAllInCostPerMileUsd)} → +${String.format(Locale.US, "$%.2f/mi", it.netVariableMarginPerReimbMileUsd)} net"
        } ?: "Fuel + Grease/Oil + Tires + State Farm + PA Reg/Insp",
        badgeText = activeBreakdown?.let { "+$${String.format(Locale.US, "%.2f", it.netVariableMarginPerReimbMileUsd)}/mi" } ?: "Dual-Kia",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            breakdowns.forEach { b ->
                val isSelected = b.vehicleId == activeVehicleId
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) Forest800 else MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    val ink = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                    val sub = if (isSelected) Color(0xFFD5E6DC) else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${b.vehicleName} (~${b.effectiveMpg} MPG · ~${String.format(Locale.US, "%,d", b.annualProjectedMiles)} mi/yr)",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) Gold400 else ink,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "Fuel $%.3f + Grease/Oil $%.3f + Tires/Brakes $%.3f = $%.3f/mi variable",
                                b.fuelCostPerMileUsd,
                                b.greaseOilCostPerMileUsd,
                                b.tireMaintenancePerMileUsd,
                                b.variableCostPerMileUsd,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = sub,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "Fixed State Farm + PA Reg/Insp: $%.3f/mi → True All-In: $%.3f/mi",
                                b.fixedInsRegPerMileUsd,
                                b.trueAllInCostPerMileUsd,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = sub,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "Vs $%.2f/mi Clinic Reimb: +$%.3f/mi marginal (+$%.3f/mi after fixed costs)",
                                b.reimbRatePerMileUsd,
                                b.netVariableMarginPerReimbMileUsd,
                                b.netAllInMarginPerReimbMileUsd,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) Gold400 else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = sfMonthlyInput,
                    onValueChange = { sfMonthlyInput = it },
                    label = "State Farm $/mo",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = regInspAnnualInput,
                    onValueChange = { regInspAnnualInput = it },
                    label = "PA Reg+Insp $/yr",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = oilCostInput,
                    onValueChange = { oilCostInput = it },
                    label = "Grease/Oil $",
                    modifier = Modifier.weight(0.9f),
                )
            }
            Button(
                onClick = {
                    val next = assumptions.toMutableMap()
                    next[activeVehicleId] = activeCfg.copy(
                        monthlyInsuranceUsd = sfMonthlyInput.toDoubleOrNull() ?: activeCfg.monthlyInsuranceUsd,
                        annualRegAndInspectionUsd = regInspAnnualInput.toDoubleOrNull() ?: activeCfg.annualRegAndInspectionUsd,
                        oilChangeCostUsd = oilCostInput.toDoubleOrNull() ?: activeCfg.oilChangeCostUsd,
                    )
                    viewModel.saveSetting(
                        DualKiaTrueCostAnalyzerEngine.SETTINGS_KEY,
                        DualKiaTrueCostAnalyzerEngine.encodeAssumptions(next),
                    )
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Cost Assumptions", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 4. FAMILY: KIDS' SPORTS, BAND & SCOUTING DUES / FUNDRAISER TRACKER CARD
// ============================================================================

@Composable
fun KidsDuesAndFundraiserCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[KidsDuesAndFundraiserEngine.SETTINGS_KEY]
    val items = remember(raw) { KidsDuesAndFundraiserEngine.parseItems(raw) }
    val openTotalUsd = remember(items) { items.sumOf { it.netRemainingUsd } }

    var kidKey by remember { mutableStateOf("aubree") }
    var programTag by remember { mutableStateOf(KidsDuesAndFundraiserEngine.PROGRAM_TAGS.first()) }
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(LocalDate.now().plusDays(14).toString()) }
    var grossFee by remember { mutableStateOf("") }
    var fundraiserCredit by remember { mutableStateOf("0") }
    var paidSoFar by remember { mutableStateOf("0") }

    CollapsibleBentoCard(
        title = "Kids' Sports, Band & Scouting Dues / Fundraisers",
        subtitle = "Aubree & Chase registration fees, camp dues & fundraiser credits (Synced with Alyssa)",
        badgeText = if (openTotalUsd > 0.0) "${CommuteMath.formatUsd(openTotalUsd)} Due" else "All Clear ✓",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (items.isEmpty()) {
                Text(
                    text = "Track Aubree's Scouting / Softball / Marching Band dues and Chase's Scouting / Baseball / BICYFL fees alongside popcorn, hoagie, or booster fundraiser credits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                items.forEach { item ->
                    val kidLabel = if (item.kidKey == "chase") "Chase" else "Aubree"
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${kidLabel.uppercase(Locale.US)} · ${item.programTag.uppercase(Locale.US)}${if (item.dueDateIso.isNotBlank()) " · Due ${item.dueDateIso}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold500,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Fee ${CommuteMath.formatUsd(item.grossFeeUsd)} − Fundraiser ${CommuteMath.formatUsd(item.fundraiserCreditUsd)} − Paid ${CommuteMath.formatUsd(item.amountPaidUsd)} = ${CommuteMath.formatUsd(item.netRemainingUsd)} left",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row {
                                if (!item.isPaidInFull) {
                                    OutlinedButton(
                                        onClick = {
                                            val next = items.map {
                                                if (it.id == item.id) {
                                                    it.copy(amountPaidUsd = (it.grossFeeUsd - it.fundraiserCreditUsd).coerceAtLeast(0.0))
                                                } else it
                                            }
                                            viewModel.saveSetting(
                                                KidsDuesAndFundraiserEngine.SETTINGS_KEY,
                                                KidsDuesAndFundraiserEngine.encodeItems(next),
                                            )
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text("Paid ✓", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val next = items.filterNot { it.id == item.id }
                                        viewModel.saveSetting(
                                            KidsDuesAndFundraiserEngine.SETTINGS_KEY,
                                            KidsDuesAndFundraiserEngine.encodeItems(next),
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            SegmentedPillRow(
                options = listOf("aubree" to "Aubree", "chase" to "Chase"),
                selected = kidKey,
                onSelect = { kidKey = it },
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KidsDuesAndFundraiserEngine.PROGRAM_TAGS.forEach { tag ->
                    FilterChip(
                        selected = programTag == tag,
                        onClick = { programTag = tag },
                        label = { Text(tag) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Dues / Camp / Uniform Item",
                    modifier = Modifier.weight(1.2f),
                )
                DatePickerPill(
                    label = "Due Date",
                    dateIso = dueDate,
                    onDateSelected = { dueDate = it },
                    modifier = Modifier.weight(0.9f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = grossFee,
                    onValueChange = { grossFee = it },
                    label = "Total Fee $",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = fundraiserCredit,
                    onValueChange = { fundraiserCredit = it },
                    label = "Fundraiser $",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = paidSoFar,
                    onValueChange = { paidSoFar = it },
                    label = "Paid $",
                    modifier = Modifier.weight(0.9f),
                )
            }
            Button(
                onClick = {
                    if (title.isBlank()) return@Button
                    val created = KidDuesFundraiserItem(
                        id = UUID.randomUUID().toString(),
                        kidKey = kidKey,
                        programTag = programTag,
                        title = title.trim(),
                        dueDateIso = dueDate,
                        grossFeeUsd = grossFee.toDoubleOrNull() ?: 0.0,
                        fundraiserCreditUsd = fundraiserCredit.toDoubleOrNull() ?: 0.0,
                        amountPaidUsd = paidSoFar.toDoubleOrNull() ?: 0.0,
                    )
                    viewModel.saveSetting(
                        KidsDuesAndFundraiserEngine.SETTINGS_KEY,
                        KidsDuesAndFundraiserEngine.encodeItems(listOf(created) + items),
                    )
                    title = ""
                    grossFee = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Kids' Dues / Fundraiser Item", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 5. SCOUTING: VOLUNTEER RECEIPT & OUT-OF-POCKET TAX VAULT CARD
// ============================================================================

@Composable
fun ScoutingVolunteerReceiptVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val currentYear = remember { LocalDate.now().year }
    val raw = state.settings[ScoutingVolunteerReceiptVaultEngine.SETTINGS_KEY]
    val receipts = remember(raw) { ScoutingVolunteerReceiptVaultEngine.parseReceipts(raw) }

    val scoutingTrips = remember(state.settings["scoutingTaxTripsJson"], currentYear) {
        ScoutingVolunteerTaxMileageEngine.parseTrips(state.settings["scoutingTaxTripsJson"])
            .filter { it.dateIso.startsWith("$currentYear-") }
    }
    val scoutingMilesYtd = remember(scoutingTrips) { scoutingTrips.sumOf { it.roundTripMiles } }
    val receiptsYtdUsd = remember(receipts, currentYear) {
        receipts.filter { it.dateIso.startsWith("$currentYear-") }.sumOf { it.amountUsd }
    }
    val combinedTaxUsd = remember(scoutingMilesYtd, receiptsYtdUsd) {
        (scoutingMilesYtd * 0.14) + receiptsYtdUsd
    }

    var rDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var rCat by remember { mutableStateOf(ScoutingVolunteerReceiptVaultEngine.CATEGORIES.first()) }
    var rVendor by remember { mutableStateOf("") }
    var rAmount by remember { mutableStateOf("") }
    var rNotes by remember { mutableStateOf("") }

    CollapsibleBentoCard(
        title = "Scouting Volunteer Receipt & $0.14/mi Tax Vault",
        subtitle = "$currentYear Charitable Mileage (${String.format(Locale.US, "%.1f", scoutingMilesYtd)} mi) + Out-of-Pocket Receipts",
        badgeText = CommuteMath.formatUsd(combinedTaxUsd),
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "$currentYear IRS VOLUNTEER OUT-OF-POCKET SUMMARY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold500,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Receipts: ${CommuteMath.formatUsd(receiptsYtdUsd)} + Mileage (${String.format(Locale.US, "%.1f", scoutingMilesYtd)} mi @ $0.14): ${CommuteMath.formatUsd(scoutingMilesYtd * 0.14)} = ${CommuteMath.formatUsd(combinedTaxUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            receipts.forEach { rec ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${rec.dateIso} · ${rec.category.uppercase(Locale.US)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold500,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${rec.itemOrVendor} — ${CommuteMath.formatUsd(rec.amountUsd)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            if (rec.notes.isNotBlank()) {
                                Text(
                                    text = rec.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val next = receipts.filterNot { it.id == rec.id }
                                viewModel.saveSetting(
                                    ScoutingVolunteerReceiptVaultEngine.SETTINGS_KEY,
                                    ScoutingVolunteerReceiptVaultEngine.encodeReceipts(next),
                                )
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete receipt")
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val export = ScoutingVolunteerReceiptVaultEngine.buildTaxVaultExportText(
                            year = currentYear,
                            receipts = receipts,
                            scoutingCharitableMiles = scoutingMilesYtd,
                        )
                        copyV55Clip(context, "Scouting Volunteer Tax Summary", export)
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy $currentYear Tax Summary")
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScoutingVolunteerReceiptVaultEngine.CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = rCat == cat,
                        onClick = { rCat = cat },
                        label = { Text(cat) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DatePickerPill(
                    label = "Date",
                    dateIso = rDate,
                    onDateSelected = { rDate = it },
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = rAmount,
                    onValueChange = { rAmount = it },
                    label = "Amount $",
                    modifier = Modifier.weight(0.85f),
                )
            }
            ModernTextField(
                value = rVendor,
                onValueChange = { rVendor = it },
                label = "Supply / Scout Shop / Campout Item",
                modifier = Modifier.fillMaxWidth(),
            )
            ModernTextField(
                value = rNotes,
                onValueChange = { rNotes = it },
                label = "Unit / Merit Badge Purpose (for IRS log)",
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val amt = rAmount.trim().toDoubleOrNull() ?: return@Button
                    if (rVendor.isBlank() || amt <= 0.0) return@Button
                    val created = ScoutingVolunteerReceipt(
                        id = UUID.randomUUID().toString(),
                        dateIso = rDate.ifBlank { LocalDate.now().toString() },
                        category = rCat,
                        itemOrVendor = rVendor.trim(),
                        amountUsd = amt,
                        notes = rNotes.trim(),
                    )
                    viewModel.saveSetting(
                        ScoutingVolunteerReceiptVaultEngine.SETTINGS_KEY,
                        ScoutingVolunteerReceiptVaultEngine.encodeReceipts(listOf(created) + receipts),
                    )
                    rVendor = ""
                    rAmount = ""
                    rNotes = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Log Volunteer Receipt", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 6. TODAY & PAY: BIWEEKLY PAYDAY, KIDS' DUES & PA KIA RENEWAL RADAR CARD
// ============================================================================

@Composable
fun BiweeklyPaydayAndRenewalRadarCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val today = remember { LocalDate.now() }
    val anchorRaw = state.settings[BiweeklyPaydayAndDuesRadarEngine.SETTINGS_KEY_ANCHOR_PAYDAY]
        .orEmpty()
        .ifBlank { BiweeklyPaydayAndDuesRadarEngine.DEFAULT_ANCHOR_PAYDAY_ISO }

    val kidsDues = remember(state.settings[KidsDuesAndFundraiserEngine.SETTINGS_KEY]) {
        KidsDuesAndFundraiserEngine.parseItems(state.settings[KidsDuesAndFundraiserEngine.SETTINGS_KEY])
    }
    val compConfigs = remember(state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY]) {
        PaVehicleComplianceAndPaceEngine.parseConfigs(state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY])
    }
    val kiaPredictions = remember(state.vehicles, compConfigs, state.shifts, today) {
        state.vehicles.map { v ->
            PaVehicleComplianceAndPaceEngine.predictForVehicle(v, compConfigs[v.id], state.shifts, today)
        }
    }

    val markers = remember(today, anchorRaw, kidsDues, kiaPredictions) {
        BiweeklyPaydayAndDuesRadarEngine.buildUpcomingMarkers(
            today = today,
            anchorPaydayIso = anchorRaw,
            horizonDays = 65L,
            kidsDues = kidsDues,
            kiaPredictions = kiaPredictions,
        )
    }

    val nextPayday = markers.firstOrNull { it.kind == "PAYDAY" }
    var anchorDraft by remember(anchorRaw) { mutableStateOf(anchorRaw) }

    CollapsibleBentoCard(
        title = "Biweekly Payday, Dues & State Farm / PA Radar",
        subtitle = nextPayday?.let { "Next Payday: ${it.dateIso} (in ${it.daysFromToday}d)" } ?: "Biweekly Paydays & PA Renewals",
        badgeText = nextPayday?.let { "Payday ${it.daysFromToday}d" } ?: "${markers.size} Markers",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            markers.take(8).forEach { m ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${m.dateIso} · ${m.kind.replace("_", " ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold500,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = m.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = m.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = when {
                                m.daysFromToday == 0L -> "TODAY"
                                m.daysFromToday > 0L -> "In ${m.daysFromToday}d"
                                else -> "${-m.daysFromToday}d ago"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            HorizontalDivider()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                DatePickerPill(
                    label = "Any Known Payday Friday",
                    dateIso = anchorDraft,
                    onDateSelected = {
                        anchorDraft = it
                        viewModel.saveSetting(BiweeklyPaydayAndDuesRadarEngine.SETTINGS_KEY_ANCHOR_PAYDAY, it)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
