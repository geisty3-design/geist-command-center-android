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
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.ClinicOpeningAndClosingRoomTurnEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DualKiaTireBatteryAndSeasonalHealthEngine
import com.geist.commandcenter.data.EagleCourtOfHonorAndBirthdayRunwayEngine
import com.geist.commandcenter.data.FrontierCommissionerAnnualCharterRollupEngine
import com.geist.commandcenter.data.HouseholdEmergencyAndShutoffQuickCardEngine
import com.geist.commandcenter.data.KiaTireAndBatterySpec
import com.geist.commandcenter.data.MasterCommandSearchAndVaultCapsuleEngine
import com.geist.commandcenter.data.PaidLeaveLedgerEngine
import com.geist.commandcenter.data.PaycheckStubAndDepositReconcilerEngine
import com.geist.commandcenter.data.PaycheckStubEntry
import com.geist.commandcenter.data.ScoutbookEagleReadinessBridge
import com.geist.commandcenter.data.YouthEagleRunwayProfile
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyV62Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. PAYCHECK STUB & BIWEEKLY DIRECT-DEPOSIT RECONCILER CARD
// ============================================================================

@Composable
fun PaycheckStubAndDepositReconcilerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val recState = remember(state.settings[PaycheckStubAndDepositReconcilerEngine.SETTINGS_KEY]) {
        PaycheckStubAndDepositReconcilerEngine.parseState(
            state.settings[PaycheckStubAndDepositReconcilerEngine.SETTINGS_KEY]
        )
    }
    val paidLeave = remember(state.settings[PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON]) {
        PaidLeaveLedgerEngine.parseEntries(state.settings[PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON])
    }

    var startIso by remember { mutableStateOf(today.minusDays(13).toString()) }
    var endIso by remember { mutableStateOf(today.toString()) }
    var stubGrossText by remember { mutableStateOf("") }
    var netDepText by remember { mutableStateOf("") }
    var milDepText by remember { mutableStateOf("") }

    val matchingSavedStub = recState.stubs.firstOrNull {
        it.periodStartIso == startIso && it.periodEndIso == endIso
    }

    val hourlyRate = state.settings["hourlyPayRate"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val milRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deduct = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    val activeStub = remember(matchingSavedStub, stubGrossText, netDepText, milDepText, startIso, endIso) {
        val g = stubGrossText.toDoubleOrNull() ?: matchingSavedStub?.actualGrossOnStubUsd ?: 0.0
        val n = netDepText.toDoubleOrNull() ?: matchingSavedStub?.actualNetDepositUsd ?: 0.0
        val m = milDepText.toDoubleOrNull() ?: matchingSavedStub?.actualMileageDepositUsd ?: 0.0
        if (g > 0.0 || n > 0.0 || m > 0.0) {
            PaycheckStubEntry(
                id = matchingSavedStub?.id ?: UUID.randomUUID().toString(),
                periodStartIso = startIso,
                periodEndIso = endIso,
                payDateIso = endIso,
                actualGrossOnStubUsd = g,
                actualNetDepositUsd = n,
                actualMileageDepositUsd = m,
            )
        } else {
            matchingSavedStub
        }
    }

    val report = remember(
        startIso,
        endIso,
        state.timeEntries,
        state.shifts,
        paidLeave,
        activeStub,
        hourlyRate,
        milRate,
        deduct,
        recState.estimatedWithholdingPct,
    ) {
        PaycheckStubAndDepositReconcilerEngine.reconcilePeriod(
            periodStartIso = startIso,
            periodEndIso = endIso,
            timeEntries = state.timeEntries,
            shifts = state.shifts,
            paidLeaveEntries = paidLeave,
            stub = activeStub,
            hourlyRateUsd = hourlyRate,
            mileageRateUsd = milRate,
            deductionMiles = deduct,
            estimatedWithholdingPct = recState.estimatedWithholdingPct,
        )
    }

    CollapsibleBentoCard(
        title = "Paycheck Stub & Deposit Reconciler",
        subtitle = "Audits FLSA gross wages ($21.96/hr + OT) & $0.76/mi travel payouts against your stub",
        badgeText = report.statusBadge,
        badgeContainerColor = if (report.statusBadge.contains("Alert")) Color(0xFFB45309) else Gold500,
        badgeContentColor = if (report.statusBadge.contains("Alert")) Color.White else Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DatePickerPill(
                label = "Period Start",
                dateIso = startIso,
                onDateSelected = { startIso = it },
                modifier = Modifier.weight(1f),
            )
            DatePickerPill(
                label = "Period End",
                dateIso = endIso,
                onDateSelected = { endIso = it },
                modifier = Modifier.weight(1f),
            )
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Expected Gross: ${CommuteMath.formatUsd(report.expectedGrossWagesUsd)} · Est Net: ${CommuteMath.formatUsd(report.expectedNetWagesUsd)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Hours: ${String.format(Locale.US, "%.2f", report.regularWorkedHours)}h Reg + ${String.format(Locale.US, "%.2f", report.overtimeWorkedHours)}h OT + ${String.format(Locale.US, "%.2f", report.paidLeaveStraightHours)}h Leave",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Expected Travel Reimb: ${CommuteMath.formatUsd(report.expectedMileageReimbursementUsd)} (${report.reimbursableMiles} reimb mi)",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(
                value = stubGrossText,
                onValueChange = { stubGrossText = it },
                label = "Stub Gross ($)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = netDepText,
                onValueChange = { netDepText = it },
                label = "Net Deposit ($)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = milDepText,
                onValueChange = { milDepText = it },
                label = "Mil Paid ($)",
                modifier = Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val saved = PaycheckStubEntry(
                        id = matchingSavedStub?.id ?: UUID.randomUUID().toString(),
                        periodStartIso = startIso,
                        periodEndIso = endIso,
                        payDateIso = endIso,
                        actualGrossOnStubUsd = stubGrossText.toDoubleOrNull() ?: matchingSavedStub?.actualGrossOnStubUsd ?: 0.0,
                        actualNetDepositUsd = netDepText.toDoubleOrNull() ?: matchingSavedStub?.actualNetDepositUsd ?: 0.0,
                        actualMileageDepositUsd = milDepText.toDoubleOrNull() ?: matchingSavedStub?.actualMileageDepositUsd ?: 0.0,
                    )
                    val next = PaycheckStubAndDepositReconcilerEngine.upsertStub(recState, saved)
                    viewModel.saveSetting(
                        PaycheckStubAndDepositReconcilerEngine.SETTINGS_KEY,
                        PaycheckStubAndDepositReconcilerEngine.encodeState(next),
                    )
                    Toast.makeText(context, "Saved Pay Period Audit", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Save Stub Audit", modifier = Modifier.padding(start = 6.dp))
            }
            OutlinedButton(
                onClick = {
                    copyV62Clip(
                        context,
                        "Payroll Inquiry",
                        PaycheckStubAndDepositReconcilerEngine.formatPayrollInquiryText(report),
                    )
                },
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Copy", modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

// ============================================================================
// 2. CLINIC OPENING & CLOSING ROOM-TURN CHECKLIST CARD (ZERO PHI)
// ============================================================================

@Composable
fun ClinicOpeningAndClosingRoomTurnCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rtState = remember(state.settings[ClinicOpeningAndClosingRoomTurnEngine.SETTINGS_KEY], todayIso) {
        ClinicOpeningAndClosingRoomTurnEngine.parseState(
            state.settings[ClinicOpeningAndClosingRoomTurnEngine.SETTINGS_KEY],
            todayIso,
        )
    }
    var phaseTab by remember { mutableStateOf("opening") }
    var quirkDraft by remember(rtState.officeQuirkNote) { mutableStateOf(rtState.officeQuirkNote) }
    val (openDone, closeDone, pct) = remember(rtState) {
        ClinicOpeningAndClosingRoomTurnEngine.completionSummary(rtState)
    }
    val activeClinicName = state.clinics.firstOrNull { it.id == rtState.activeClinicId }?.name ?: rtState.activeClinicId

    fun saveRt(next: com.geist.commandcenter.data.ClinicRoomTurnState) {
        viewModel.saveSetting(
            ClinicOpeningAndClosingRoomTurnEngine.SETTINGS_KEY,
            ClinicOpeningAndClosingRoomTurnEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "Opening & Closing Room-Turn Checklist",
        subtitle = "Zero-PHI setup & end-of-day room closeout ($activeClinicName)",
        badgeText = "$pct% Ready",
        badgeContainerColor = if (pct == 100) Color(0xFF065F46) else Gold500,
        badgeContentColor = if (pct == 100) Color.White else Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.clinics.take(10).forEach { c ->
                FilterChip(
                    selected = rtState.activeClinicId == c.id,
                    onClick = { saveRt(rtState.copy(activeClinicId = c.id)) },
                    label = { Text(c.name.substringBefore(" (")) },
                )
            }
        }

        LinearProgressIndicator(
            progress = { pct / 100f },
            modifier = Modifier.fillMaxWidth(),
        )

        SegmentedPillRow(
            options = listOf(
                "opening" to "Morning Open ($openDone/6)",
                "closing" to "End-of-Day Close ($closeDone/6)",
            ),
            selected = phaseTab,
            onSelect = { phaseTab = it },
        )

        val doneSet = (if (phaseTab == "closing") rtState.closingDonePipe else rtState.openingDonePipe)
            .split("|")
            .toSet()

        ClinicOpeningAndClosingRoomTurnEngine.CHECKLIST_ITEMS
            .filter { it.phase == phaseTab }
            .forEach { item ->
                val checked = item.id in doneSet
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { saveRt(ClinicOpeningAndClosingRoomTurnEngine.toggleItem(rtState, item.id, item.phase)) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = {
                            saveRt(ClinicOpeningAndClosingRoomTurnEngine.toggleItem(rtState, item.id, item.phase))
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(
                            item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = quirkDraft,
                onValueChange = { quirkDraft = it },
                label = "Office Closeout Quirk (Zero PHI)",
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { saveRt(rtState.copy(officeQuirkNote = quirkDraft)) }) {
                Text("Save")
            }
        }
    }
}

// ============================================================================
// 3. EAGLE COURT OF HONOR & 18TH-BIRTHDAY COUNTDOWN RUNWAY CARD
// ============================================================================

@Composable
fun EagleCourtOfHonorAndBirthdayRunwayCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialYouthKey: String = "aubree",
) {
    var activeYouth by remember(initialYouthKey) { mutableStateOf(initialYouthKey) }
    val profiles = remember(state.settings[EagleCourtOfHonorAndBirthdayRunwayEngine.SETTINGS_KEY]) {
        EagleCourtOfHonorAndBirthdayRunwayEngine.parseProfiles(
            state.settings[EagleCourtOfHonorAndBirthdayRunwayEngine.SETTINGS_KEY]
        )
    }
    val profile = profiles[activeYouth] ?: YouthEagleRunwayProfile(youthKey = activeYouth)

    val readiness = remember(state.settings, activeYouth) {
        ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness(activeYouth, state.settings)
    }

    val eval = remember(profile, readiness) {
        EagleCourtOfHonorAndBirthdayRunwayEngine.evaluateRunway(
            profile = profile,
            earnedTotalBadges = readiness.earnedTotal,
            earnedEagleRequiredBadges = readiness.eagleRequiredEarned,
        )
    }

    var venueDraft by remember(profile.cohVenue, activeYouth) { mutableStateOf(profile.cohVenue) }

    fun saveProfile(next: YouthEagleRunwayProfile) {
        val updated = profiles.toMutableMap().apply { put(activeYouth, next) }
        viewModel.saveSetting(
            EagleCourtOfHonorAndBirthdayRunwayEngine.SETTINGS_KEY,
            EagleCourtOfHonorAndBirthdayRunwayEngine.encodeProfiles(updated),
        )
    }

    CollapsibleBentoCard(
        title = "Eagle Runway & Court of Honor Planner",
        subtitle = "18th-birthday / BOR pace calculator & Court of Honor checklist",
        badgeText = "${readiness.earnedTotal}/21 MB",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf("aubree" to "Aubree", "chase" to "Chase"),
            selected = activeYouth,
            onSelect = { activeYouth = it },
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(eval.paceHeadline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Eagle-Req: ${readiness.eagleRequiredEarned}/14 · Total: ${readiness.earnedTotal}/21 · COH Prep: ${eval.cohCompletedCount}/${eval.cohTotalCount}",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (eval.eighteenthBirthdayIso.isNotBlank()) {
                    Text(
                        "18th Birthday Cutoff: ${eval.eighteenthBirthdayIso} (${eval.daysUntilDeadline} days)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DatePickerPill(
                label = "Birth Date (18th Calc)",
                dateIso = profile.birthDateIso.ifBlank { "2011-06-15" },
                onDateSelected = { saveProfile(profile.copy(birthDateIso = it)) },
                modifier = Modifier.weight(1f),
            )
            DatePickerPill(
                label = "Target Eagle BOR",
                dateIso = profile.targetBorDateIso.ifBlank { LocalDate.now().plusMonths(12).toString() },
                onDateSelected = { saveProfile(profile.copy(targetBorDateIso = it)) },
                modifier = Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = venueDraft,
                onValueChange = { venueDraft = it },
                label = "Court of Honor Venue",
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { saveProfile(profile.copy(cohVenue = venueDraft)) }) {
                Text("Save")
            }
        }

        val doneCoh = profile.cohDonePipe.split("|").toSet()
        EagleCourtOfHonorAndBirthdayRunwayEngine.COH_CHECKLIST.forEach { (id, label) ->
            val checked = id in doneCoh
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { saveProfile(EagleCourtOfHonorAndBirthdayRunwayEngine.toggleCohStep(profile, id)) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        saveProfile(EagleCourtOfHonorAndBirthdayRunwayEngine.toggleCohStep(profile, id))
                    },
                )
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ============================================================================
// 4. FRONTIER COMMISSIONER ANNUAL UNIT CHARTER & VISIT ROLLUP CARD
// ============================================================================

@Composable
fun FrontierCommissionerAnnualCharterRollupCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val fState = remember(state.settings[FrontierCommissionerAnnualCharterRollupEngine.SETTINGS_KEY]) {
        FrontierCommissionerAnnualCharterRollupEngine.parseState(
            state.settings[FrontierCommissionerAnnualCharterRollupEngine.SETTINGS_KEY]
        )
    }
    val report = remember(fState, state.commissionerLogs, state.councilEvents) {
        FrontierCommissionerAnnualCharterRollupEngine.buildAnnualRollup(
            state = fState,
            commissionerLogs = state.commissionerLogs,
            councilEvents = state.councilEvents,
        )
    }
    var unitsDraft by remember(fState.assignedUnitsCsv) { mutableStateOf(fState.assignedUnitsCsv) }

    fun saveF(next: com.geist.commandcenter.data.FrontierAnnualCharterState) {
        viewModel.saveSetting(
            FrontierCommissionerAnnualCharterRollupEngine.SETTINGS_KEY,
            FrontierCommissionerAnnualCharterRollupEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "Frontier Annual Charter & Commissioner Rollup",
        subtitle = "Hawk Mountain Council #528 · Frontier District unit visits & recharter readiness",
        badgeText = "${report.recharterReadyCount}/${report.assignedUnits.size} Rechartered",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(2026, 2027).forEach { yr ->
                FilterChip(
                    selected = fState.selectedYear == yr,
                    onClick = { saveF(fState.copy(selectedYear = yr)) },
                    label = { Text("$yr Service Year") },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${report.totalTouchpoints} Unit Touchpoint(s) · ${report.roundtableEventsCount} Roundtable(s) · ${report.purviewCouncilEventsCount} Purview Event(s)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Health Snapshot: ${report.strongHealthCount} Strong · ${report.needsAttentionCount} Needs Attention",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = unitsDraft,
                onValueChange = { unitsDraft = it },
                label = "Assigned Frontier Units (comma-separated)",
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { saveF(fState.copy(assignedUnitsCsv = unitsDraft)) }) {
                Text("Save")
            }
        }

        val doneUnits = fState.recharterCompletedUnitsPipe.split("|").map { it.trim().lowercase(Locale.US) }.toSet()
        report.assignedUnits.forEach { unit ->
            val checked = unit.lowercase(Locale.US) in doneUnits
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { saveF(FrontierCommissionerAnnualCharterRollupEngine.toggleUnitRecharter(fState, unit)) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        saveF(FrontierCommissionerAnnualCharterRollupEngine.toggleUnitRecharter(fState, unit))
                    },
                )
                Text("$unit — Annual Charter Renewal Complete", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }

        OutlinedButton(
            onClick = {
                copyV62Clip(
                    context,
                    "Frontier Annual Rollup",
                    FrontierCommissionerAnnualCharterRollupEngine.formatShareableCommissionerPacket(fState, report),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Copy Frontier District Annual Summary", modifier = Modifier.padding(start = 6.dp))
        }
    }
}

// ============================================================================
// 5. DUAL-KIA TIRE TREAD, 12V BATTERY & SEASONAL READINESS CARD
// ============================================================================

@Composable
fun DualKiaTireBatteryAndSeasonalHealthCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    var selectedVid by remember { mutableStateOf("kia-2023") }
    val specs = remember(state.settings[DualKiaTireBatteryAndSeasonalHealthEngine.SETTINGS_KEY]) {
        DualKiaTireBatteryAndSeasonalHealthEngine.parseSpecs(
            state.settings[DualKiaTireBatteryAndSeasonalHealthEngine.SETTINGS_KEY]
        )
    }
    val spec = specs[selectedVid] ?: KiaTireAndBatterySpec(vehicleId = selectedVid)
    val eval = remember(spec) { DualKiaTireBatteryAndSeasonalHealthEngine.evaluateVehicle(spec) }

    var battYmDraft by remember(spec.batteryInstallYm, selectedVid) { mutableStateOf(spec.batteryInstallYm) }
    var voltsDraft by remember(spec.batteryRestingVolts, selectedVid) { mutableStateOf(spec.batteryRestingVolts.toString()) }

    fun saveSpec(next: KiaTireAndBatterySpec) {
        val map = specs.toMutableMap().apply { put(selectedVid, next) }
        viewModel.saveSetting(
            DualKiaTireBatteryAndSeasonalHealthEngine.SETTINGS_KEY,
            DualKiaTireBatteryAndSeasonalHealthEngine.encodeSpecs(map),
        )
    }

    CollapsibleBentoCard(
        title = "Dual-Kia Tire Tread & 12V Battery Health",
        subtitle = "PA inspection 32nds tread depth, winter grip & 12V cold-crank readiness",
        badgeText = "${eval.minTread32nds}/32\" · ${eval.batteryStatusBadge}",
        badgeContainerColor = if (eval.minTread32nds <= 3) Color(0xFFB45309) else Gold500,
        badgeContentColor = if (eval.minTread32nds <= 3) Color.White else Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf(
                "kia-2023" to "My 2023 Kia Soul",
                "kia-2016" to "Alyssa 2016 Kia Soul",
            ),
            selected = selectedVid,
            onSelect = { selectedVid = it },
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${eval.treadStatusBadge} · ~${String.format(Locale.US, "%,d", eval.estRemainingTireMiles)} tire mi above PA 2/32\" min",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "12V Battery: ${eval.batteryAgeMonths} mo old (${spec.batteryRestingVolts}V) · ${eval.batteryStatusBadge}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Front Tread: ${spec.treadFront32nds}/32\"", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = { saveSpec(spec.copy(treadFront32nds = (spec.treadFront32nds - 1).coerceAtLeast(1))) }) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease front tread")
                }
                IconButton(onClick = { saveSpec(spec.copy(treadFront32nds = (spec.treadFront32nds + 1).coerceAtMost(12))) }) {
                    Icon(Icons.Default.Add, contentDescription = "Increase front tread")
                }
            }
            Text("Rear: ${spec.treadRear32nds}/32\"", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = { saveSpec(spec.copy(treadRear32nds = (spec.treadRear32nds - 1).coerceAtLeast(1))) }) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease rear tread")
                }
                IconButton(onClick = { saveSpec(spec.copy(treadRear32nds = (spec.treadRear32nds + 1).coerceAtMost(12))) }) {
                    Icon(Icons.Default.Add, contentDescription = "Increase rear tread")
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = battYmDraft,
                onValueChange = { battYmDraft = it },
                label = "12V Install (YYYY-MM)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = voltsDraft,
                onValueChange = { voltsDraft = it },
                label = "Volts",
                modifier = Modifier.weight(0.7f),
            )
            OutlinedButton(
                onClick = {
                    saveSpec(
                        spec.copy(
                            batteryInstallYm = battYmDraft.trim(),
                            batteryRestingVolts = voltsDraft.toDoubleOrNull() ?: spec.batteryRestingVolts,
                        )
                    )
                },
            ) {
                Text("Save")
            }
        }
    }
}

// ============================================================================
// 6. HOUSEHOLD EMERGENCY, UTILITY SHUTOFF & BINDER QUICK-CARD (19508)
// ============================================================================

@Composable
fun HouseholdEmergencyAndShutoffQuickCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val hState = remember(state.settings[HouseholdEmergencyAndShutoffQuickCardEngine.SETTINGS_KEY]) {
        HouseholdEmergencyAndShutoffQuickCardEngine.parseState(
            state.settings[HouseholdEmergencyAndShutoffQuickCardEngine.SETTINGS_KEY]
        )
    }
    var waterDraft by remember(hState.mainWaterShutoffLoc) { mutableStateOf(hState.mainWaterShutoffLoc) }
    var breakerDraft by remember(hState.electricalPanelLoc) { mutableStateOf(hState.electricalPanelLoc) }
    var hvacDraft by remember(hState.hvacAndFilterSpec) { mutableStateOf(hState.hvacAndFilterSpec) }
    var contactsDraft by remember(hState.localEmergencyContacts) { mutableStateOf(hState.localEmergencyContacts) }

    val stormDoneSet = hState.stormReadyDonePipe.split("|").filter { it.isNotBlank() }.toSet()

    fun saveH(next: com.geist.commandcenter.data.HouseholdEmergencyShutoffState) {
        viewModel.saveSetting(
            HouseholdEmergencyAndShutoffQuickCardEngine.SETTINGS_KEY,
            HouseholdEmergencyAndShutoffQuickCardEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "19508 Emergency & Utility Shutoff Quick-Card",
        subtitle = "Offline family shutoff locations & storm readiness (synced with Alyssa)",
        badgeText = "${stormDoneSet.size}/${HouseholdEmergencyAndShutoffQuickCardEngine.STORM_CHECKLIST.size} Storm Ready",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        ModernTextField(
            value = waterDraft,
            onValueChange = { waterDraft = it },
            label = "Main Water Shutoff Location",
            modifier = Modifier.fillMaxWidth(),
        )
        ModernTextField(
            value = breakerDraft,
            onValueChange = { breakerDraft = it },
            label = "Main Electrical Breaker Panel",
            modifier = Modifier.fillMaxWidth(),
        )
        ModernTextField(
            value = hvacDraft,
            onValueChange = { hvacDraft = it },
            label = "HVAC Shutoff & Filter Size",
            modifier = Modifier.fillMaxWidth(),
        )
        ModernTextField(
            value = contactsDraft,
            onValueChange = { contactsDraft = it },
            label = "Family & Neighbor Quick Contacts (Zero PHI)",
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                saveH(
                    hState.copy(
                        mainWaterShutoffLoc = waterDraft,
                        electricalPanelLoc = breakerDraft,
                        hvacAndFilterSpec = hvacDraft,
                        localEmergencyContacts = contactsDraft,
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Save 19508 Utility Quick-Card")
        }

        HorizontalDivider()
        HouseholdEmergencyAndShutoffQuickCardEngine.STORM_CHECKLIST.forEach { (id, label) ->
            val checked = id in stormDoneSet
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { saveH(HouseholdEmergencyAndShutoffQuickCardEngine.toggleStormItem(hState, id)) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        saveH(HouseholdEmergencyAndShutoffQuickCardEngine.toggleStormItem(hState, id))
                    },
                )
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ============================================================================
// 7. MASTER GLOBAL COMMAND SEARCH & "GEIST VAULT CAPSULE" ARCHIVE CARD
// ============================================================================

@Composable
fun MasterCommandSearchAndVaultCapsuleCard(
    state: GeistUiState,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedYear by remember { mutableStateOf(LocalDate.now().year) }

    val hits = remember(
        query,
        state.clinics,
        state.clinicPlaybooks,
        state.shifts,
        state.meritBadges,
        state.scoutProgress,
        state.mbSessions,
        state.councilEvents,
        state.commissionerLogs,
        state.serviceLogs,
        state.familyItems,
        state.journalEntries,
    ) {
        MasterCommandSearchAndVaultCapsuleEngine.searchAllDomains(
            query = query,
            clinics = state.clinics,
            playbooks = state.clinicPlaybooks,
            shifts = state.shifts,
            meritBadges = state.meritBadges,
            scoutProgress = state.scoutProgress,
            mbSessions = state.mbSessions,
            councilEvents = state.councilEvents,
            commissionerLogs = state.commissionerLogs,
            serviceLogs = state.serviceLogs,
            familyItems = state.familyItems,
            journalEntries = state.journalEntries,
        )
    }

    val capsule = remember(
        selectedYear,
        state.shifts,
        state.scoutProgress,
        state.mbSessions,
        state.councilEvents,
        state.commissionerLogs,
        state.serviceLogs,
        state.journalEntries,
    ) {
        MasterCommandSearchAndVaultCapsuleEngine.buildYearCapsule(
            year = selectedYear,
            shifts = state.shifts,
            scoutProgress = state.scoutProgress,
            mbSessions = state.mbSessions,
            councilEvents = state.councilEvents,
            commissionerLogs = state.commissionerLogs,
            serviceLogs = state.serviceLogs,
            journalEntries = state.journalEntries,
        )
    }

    CollapsibleBentoCard(
        title = "Master Global Search & Geist Vault Capsule",
        subtitle = "Instant offline search across all 8 modules + full-year capstone rollup",
        badgeText = "${capsule.shiftsCompleted} Shifts · ${capsule.meritBadgesCounseledCompleted} MB",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        ModernTextField(
            value = query,
            onValueChange = { query = it },
            label = "Search 51 clinics, playbooks, shifts, badges, Frontier, Kia, family, journal...",
            modifier = Modifier.fillMaxWidth(),
        )

        if (query.trim().length >= 2) {
            Text(
                "MATCHES (${hits.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
            )
            if (hits.isEmpty()) {
                Text(
                    "No offline records matched \"${query.trim()}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                hits.take(10).forEach { hit ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusCapsule(text = hit.domain, containerColor = Forest800, contentColor = Color.White)
                                Text(hit.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            if (hit.subtitle.isNotBlank()) {
                                Text(
                                    hit.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
            listOf(2026, 2027).forEach { yr ->
                FilterChip(
                    selected = selectedYear == yr,
                    onClick = { selectedYear = yr },
                    label = { Text("$yr Vault Capsule") },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${capsule.year} Geist Command Center Rollup",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Work: ${capsule.shiftsCompleted} shifts across ${capsule.distinctClinicsWorked} clinics · ${capsule.totalCommuteMiles} total mi · ${CommuteMath.formatUsd(capsule.taxFreeReimbursementUsd)} tax-free reimb",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Scouting: ${capsule.meritBadgesCounseledCompleted} MB sign-offs · ${capsule.mbSessionsHosted} sessions · ${capsule.frontierCommissionerVisits} Frontier visits · ${capsule.purviewCouncilEvents} purview events",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Home & Anchor: ${capsule.kiaServiceRecords} Kia Soul service logs · ${capsule.journalReflectionsLogged} Anchor reflections",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        OutlinedButton(
            onClick = {
                copyV62Clip(
                    context,
                    "Geist Vault Capsule",
                    MasterCommandSearchAndVaultCapsuleEngine.formatShareableCapsuleText(capsule),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Copy ${capsule.year} Geist Vault Summary", modifier = Modifier.padding(start = 6.dp))
        }
    }
}
