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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DermAutoclaveSporeAndColdChainEngine
import com.geist.commandcenter.data.DualKiaFuelFillUpAndMpgLogEngine
import com.geist.commandcenter.data.FamilyTripAndWeekendGetawayPlannerEngine
import com.geist.commandcenter.data.FrontierRoundtableProgramAndAgendaEngine
import com.geist.commandcenter.data.WeeklyWinsAndGratitudeTimeCapsuleEngine
import com.geist.commandcenter.data.YearEndTaxAndW2ReadinessEngine
import com.geist.commandcenter.data.YouthPositionOfResponsibilityTenureEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

private fun copyV61Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. YEAR-END TAX, W-2 & IRS CHARITABLE SCOUTING PACKET CARD
// ============================================================================

@Composable
fun YearEndTaxAndW2ReadinessCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[YearEndTaxAndW2ReadinessEngine.SETTINGS_KEY]
    val taxState = remember(rawJson) { YearEndTaxAndW2ReadinessEngine.parseState(rawJson) }

    val hourlyRate = state.settings["hourlyRateUsd"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val mileRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deductMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    val report = remember(taxState, state.timeEntries, state.shifts, hourlyRate, mileRate, deductMiles) {
        YearEndTaxAndW2ReadinessEngine.computeAnnualRollup(
            state = taxState,
            timeEntries = state.timeEntries,
            shifts = state.shifts,
            hourlyRateUsd = hourlyRate,
            ratePerMileUsd = mileRate,
            deductionMiles = deductMiles,
        )
    }

    var scoutMiDraft by remember(taxState.scoutingVolunteerMiles) {
        mutableStateOf(String.format(Locale.US, "%.1f", taxState.scoutingVolunteerMiles))
    }
    var scoutRecDraft by remember(taxState.scoutingOutOfPocketReceiptsUsd) {
        mutableStateOf(String.format(Locale.US, "%.2f", taxState.scoutingOutOfPocketReceiptsUsd))
    }

    fun persist(next: com.geist.commandcenter.data.YearEndTaxVaultState) {
        viewModel.saveSetting(
            YearEndTaxAndW2ReadinessEngine.SETTINGS_KEY,
            YearEndTaxAndW2ReadinessEngine.encodeState(next),
        )
    }

    val doneSet = remember(taxState.checklistDonePipe) {
        taxState.checklistDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    CollapsibleBentoCard(
        title = "Year-End Tax, W-2 & IRS Scouting Packet",
        subtitle = "${taxState.selectedTaxYear} W-2 wage check, non-taxable $0.76/mi clinic rollup & $0.14/mi Scouting charitable log",
        badgeText = "${report.checklistDoneCount}/${YearEndTaxAndW2ReadinessEngine.TAX_FOLDER_CHECKLIST.size} ready",
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2025, 2026, 2027).forEach { yr ->
                FilterChip(
                    selected = taxState.selectedTaxYear == yr,
                    onClick = { persist(taxState.copy(selectedTaxYear = yr)) },
                    label = { Text("Tax Year $yr", style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Surface(shape = RoundedCornerShape(16.dp), color = Forest800) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${report.taxYear} ANNUAL PAY, MILEAGE & CHARITABLE ROLLUP",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Gold400,
                )
                Text(
                    text = "Est. W-2 Gross Wages: ${CommuteMath.formatUsd(report.estimatedGrossWagesUsd)} (${report.totalWorkedHours}h clocked)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
                Text(
                    text = "Tax-Free Clinic Mileage: ${CommuteMath.formatUsd(report.nonTaxableMileageReimbUsd)} (${report.totalReimbursableClinicMiles} reimb mi / ${report.totalActualClinicMiles} car mi)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                )
                Text(
                    text = "IRS Scouting Volunteer Deduction: ${CommuteMath.formatUsd(report.totalScoutingCharitableDeductionUsd)} (${taxState.scoutingVolunteerMiles} mi @ $0.14 + ${CommuteMath.formatUsd(taxState.scoutingOutOfPocketReceiptsUsd)} receipts)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = scoutMiDraft, onValueChange = { scoutMiDraft = it }, label = "Scout Vol. Miles", modifier = Modifier.weight(1f))
            ModernTextField(value = scoutRecDraft, onValueChange = { scoutRecDraft = it }, label = "Scout Receipts ($)", modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = {
                    persist(
                        taxState.copy(
                            scoutingVolunteerMiles = scoutMiDraft.toDoubleOrNull() ?: taxState.scoutingVolunteerMiles,
                            scoutingOutOfPocketReceiptsUsd = scoutRecDraft.toDoubleOrNull() ?: taxState.scoutingOutOfPocketReceiptsUsd,
                        ),
                    )
                },
                shape = CircleShape,
            ) { Text("Update", style = MaterialTheme.typography.labelSmall) }
        }

        Text("${report.taxYear} CPA / TurboTax Folder Checklist", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        YearEndTaxAndW2ReadinessEngine.TAX_FOLDER_CHECKLIST.forEach { (id, label) ->
            val checked = id in doneSet
            Row(
                modifier = Modifier.fillMaxWidth().clickable { persist(YearEndTaxAndW2ReadinessEngine.toggleTaxCheck(taxState, id)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = { persist(YearEndTaxAndW2ReadinessEngine.toggleTaxCheck(taxState, id)) })
                Text(label, style = MaterialTheme.typography.bodySmall, textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None)
            }
        }

        Button(
            onClick = { copyV61Clip(context, "${report.taxYear} Tax Packet", report.shareableTaxSummary) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy ${report.taxYear} Tax & Mileage Packet", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

// ============================================================================
// 2. ZERO-PHI AUTOCLAVE SPORE STRIP, MED-FRIDGE COLD-CHAIN & SHARPS CARD
// ============================================================================

@Composable
fun DermAutoclaveSporeAndColdChainCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultClinicId: String = "exeter",
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    var selectedClinicId by remember(defaultClinicId) { mutableStateOf(defaultClinicId) }

    val rawJson = state.settings[DermAutoclaveSporeAndColdChainEngine.SETTINGS_KEY]
    val map = remember(rawJson) { DermAutoclaveSporeAndColdChainEngine.parseMap(rawJson) }
    val rec = remember(map, selectedClinicId) { DermAutoclaveSporeAndColdChainEngine.forClinic(map, selectedClinicId) }
    val clinicName = state.clinics.firstOrNull { it.id == selectedClinicId }?.name ?: selectedClinicId

    fun persist(updated: com.geist.commandcenter.data.ClinicComplianceStationRecord) {
        val next = map.toMutableMap().apply { put(updated.clinicId, updated) }
        viewModel.saveSetting(
            DermAutoclaveSporeAndColdChainEngine.SETTINGS_KEY,
            DermAutoclaveSporeAndColdChainEngine.encodeMap(next),
        )
    }

    val sporeDue = rec.isSporeTestDue(todayIso)
    val allOk = rec.isFridgeInRange && !sporeDue && rec.sharpsUnderThreeQuarters

    CollapsibleBentoCard(
        title = "Zero-PHI Autoclave Spore & Cold-Chain Log",
        subtitle = "$clinicName · Med fridge ${rec.medFridgeTempF}°F (36–46°F) · Spore test ${rec.lastSporeTestIso}",
        badgeText = if (allOk) "Compliant ✓" else "Check Due",
        initiallyExpanded = false,
    ) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val coreIds = listOf("exeter", "wyomissing", "pottstown", "douglassville", "kutztown", "macungie", "schnecksville", "lancaster", "lewisburg", "hanover")
            val clinicMap = state.clinics.associateBy { it.id }
            (coreIds.mapNotNull { clinicMap[it] } + state.clinics.filter { it.id !in coreIds }.sortedBy { it.name }).forEach { c ->
                FilterChip(
                    selected = selectedClinicId == c.id,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Biologics / Med Fridge Temp: ${rec.medFridgeTempF}°F", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold)
                        Text(if (rec.isFridgeInRange) "In Safe Cold-Chain Range (36°F–46°F)" else "⚠️ OUT OF 36°F–46°F RANGE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { persist(rec.copy(medFridgeTempF = rec.medFridgeTempF - 0.5)) }, shape = CircleShape) { Text("-0.5°", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(onClick = { persist(rec.copy(medFridgeTempF = rec.medFridgeTempF + 0.5)) }, shape = CircleShape) { Text("+0.5°", style = MaterialTheme.typography.labelSmall) }
                    }
                }

                HorizontalDivider()

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weekly Autoclave Spore Test: ${rec.sporeResultStatus}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text("Last Run: ${rec.lastSporeTestIso}" + if (sporeDue) " · Weekly Strip Due!" else " · Within 7-day window", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { persist(rec.copy(lastSporeTestIso = todayIso, sporeResultStatus = "PASS")) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) { Text("Spore Pass Today ✓", style = MaterialTheme.typography.labelSmall) }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = rec.sharpsUnderThreeQuarters,
                        onClick = { persist(rec.copy(sharpsUnderThreeQuarters = !rec.sharpsUnderThreeQuarters)) },
                        label = { Text("Sharps <3/4 Full ✓", style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = rec.ln2DewarToppedOff,
                        onClick = { persist(rec.copy(ln2DewarToppedOff = !rec.ln2DewarToppedOff)) },
                        label = { Text("LN2 Dewar Ready ✓", style = MaterialTheme.typography.labelSmall) },
                    )
                    OutlinedButton(
                        onClick = { persist(rec.copy(lastEyewashFlushIso = todayIso)) },
                        shape = CircleShape,
                    ) { Text("Eyewash Flushed (${rec.lastEyewashFlushIso})", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }

        OutlinedButton(
            onClick = {
                val msg = "Zero-PHI Station Log ($clinicName · $todayIso): Med Fridge ${rec.medFridgeTempF}°F (${if (rec.isFridgeInRange) "OK" else "ALERT"}), Autoclave Spore ${rec.sporeResultStatus} (${rec.lastSporeTestIso}), Eyewash ${rec.lastEyewashFlushIso}, Sharps <3/4=${rec.sharpsUnderThreeQuarters}."
                copyV61Clip(context, "$clinicName Compliance Log", msg)
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Zero-PHI Station Log", style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ============================================================================
// 3. WEDNESDAY FRONTIER DISTRICT ROUNDTABLE PROGRAM & AGENDA CARD
// ============================================================================

@Composable
fun FrontierRoundtableProgramAndAgendaCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[FrontierRoundtableProgramAndAgendaEngine.SETTINGS_KEY]
    val rt = remember(rawJson) { FrontierRoundtableProgramAndAgendaEngine.parseState(rawJson) }
    var editing by remember { mutableStateOf(false) }

    var monthDraft by remember(rt.meetingMonthLabel) { mutableStateOf(rt.meetingMonthLabel) }
    var safetyDraft by remember(rt.safetyMomentTopic) { mutableStateOf(rt.safetyMomentTopic) }
    var bigRockDraft by remember(rt.bigRockAnnouncements) { mutableStateOf(rt.bigRockAnnouncements) }
    var bsaDraft by remember(rt.scoutsBsaBreakoutTopic) { mutableStateOf(rt.scoutsBsaBreakoutTopic) }
    var cubDraft by remember(rt.cubScoutBreakoutTopic) { mutableStateOf(rt.cubScoutBreakoutTopic) }

    fun persist(next: com.geist.commandcenter.data.FrontierRoundtableState) {
        viewModel.saveSetting(
            FrontierRoundtableProgramAndAgendaEngine.SETTINGS_KEY,
            FrontierRoundtableProgramAndAgendaEngine.encodeState(next),
        )
    }

    val doneSet = remember(rt.agendaDonePipe) {
        rt.agendaDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    CollapsibleBentoCard(
        title = "Wednesday Frontier Roundtable Planner",
        subtitle = "${rt.meetingMonthLabel} · ${rt.unitsRepresentedCount} units · Safety Moment & breakouts",
        badgeText = "${rt.unitsRepresentedCount} units",
        initiallyExpanded = false,
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(rt.meetingMonthLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = { editing = !editing }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Roundtable topics", modifier = Modifier.size(18.dp))
                    }
                }
                Text("Safety Moment: ${rt.safetyMomentTopic}", style = MaterialTheme.typography.bodySmall)
                Text("Big Rocks: ${rt.bigRockAnnouncements}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Scouts BSA Breakout: ${rt.scoutsBsaBreakoutTopic}", style = MaterialTheme.typography.labelSmall)
                Text("Cub Scouts Breakout: ${rt.cubScoutBreakoutTopic}", style = MaterialTheme.typography.labelSmall)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Units: ${rt.unitsRepresentedCount}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { persist(rt.copy(unitsRepresentedCount = (rt.unitsRepresentedCount - 1).coerceAtLeast(0))) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Remove, contentDescription = "Minus unit", modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { persist(rt.copy(unitsRepresentedCount = rt.unitsRepresentedCount + 1)) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "Plus unit", modifier = Modifier.size(15.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Commissioners: ${rt.commissionersPresentCount}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { persist(rt.copy(commissionersPresentCount = (rt.commissionersPresentCount - 1).coerceAtLeast(0))) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Remove, contentDescription = "Minus commissioner", modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = { persist(rt.copy(commissionersPresentCount = rt.commissionersPresentCount + 1)) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "Plus commissioner", modifier = Modifier.size(15.dp))
                        }
                    }
                }

                if (editing) {
                    ModernTextField(value = monthDraft, onValueChange = { monthDraft = it }, label = "Roundtable Month Title", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = safetyDraft, onValueChange = { safetyDraft = it }, label = "Safety Moment Topic", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = bigRockDraft, onValueChange = { bigRockDraft = it }, label = "District / Council Big Rocks", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = bsaDraft, onValueChange = { bsaDraft = it }, label = "Scouts BSA Breakout Topic", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = cubDraft, onValueChange = { cubDraft = it }, label = "Cub Scouts Breakout Topic", modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            persist(
                                rt.copy(
                                    meetingMonthLabel = monthDraft.trim(),
                                    safetyMomentTopic = safetyDraft.trim(),
                                    bigRockAnnouncements = bigRockDraft.trim(),
                                    scoutsBsaBreakoutTopic = bsaDraft.trim(),
                                    cubScoutBreakoutTopic = cubDraft.trim(),
                                ),
                            )
                            editing = false
                        },
                        shape = CircleShape,
                    ) { Text("Save Roundtable Plan") }
                }
            }
        }

        FrontierRoundtableProgramAndAgendaEngine.AGENDA_STEPS.forEach { (id, label) ->
            val done = id in doneSet
            Row(
                modifier = Modifier.fillMaxWidth().clickable { persist(FrontierRoundtableProgramAndAgendaEngine.toggleAgendaStep(rt, id)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = done, onCheckedChange = { persist(FrontierRoundtableProgramAndAgendaEngine.toggleAgendaStep(rt, id)) })
                Text(label, style = MaterialTheme.typography.bodySmall, textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None)
            }
        }

        OutlinedButton(
            onClick = { copyV61Clip(context, "Frontier Roundtable Recap", FrontierRoundtableProgramAndAgendaEngine.buildUnitRecapText(rt)) },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Frontier Roundtable Recap for Units", style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ============================================================================
// 4. YOUTH POSITION OF RESPONSIBILITY (POR) TENURE CLOCK CARD
// ============================================================================

@Composable
fun YouthPositionOfResponsibilityTenureCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultYouthId: String = "aubree",
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[YouthPositionOfResponsibilityTenureEngine.SETTINGS_KEY]
    val records = remember(rawJson) { YouthPositionOfResponsibilityTenureEngine.parseRecords(rawJson) }
    var selectedYouthId by remember(defaultYouthId) { mutableStateOf(defaultYouthId) }
    val active = records.firstOrNull { it.youthId == selectedYouthId } ?: records.first()
    val eval = remember(active, todayIso) { YouthPositionOfResponsibilityTenureEngine.evaluateTenure(active, todayIso) }

    fun persistUpdate(updated: com.geist.commandcenter.data.YouthPorTenureRecord) {
        val next = records.map { if (it.youthId == updated.youthId) updated else it }
        viewModel.saveSetting(
            YouthPositionOfResponsibilityTenureEngine.SETTINGS_KEY,
            YouthPositionOfResponsibilityTenureEngine.encodeRecords(next),
        )
    }

    CollapsibleBentoCard(
        title = "Position of Responsibility Tenure Clock",
        subtitle = "${active.youthName} (${active.positionTitle}) · ${eval.elapsedDaysTotal}/${eval.requiredDays}d toward ${active.requiredMonths}-mo rank requirement",
        badgeText = if (eval.isRequirementMet) "Met ✓" else "${eval.progressPct}%",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = records.map { it.youthId to "${it.youthName} (${it.positionTitle})" },
            selected = active.youthId,
            onSelect = { selectedYouthId = it },
        )

        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${active.positionTitle} · ${active.targetRank}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    StatusCapsule(text = if (eval.isRequirementMet) "TENURE MET ✓" else "${eval.remainingDays}d left")
                }

                LinearProgressIndicator(
                    progress = { (eval.progressPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Started ${active.startDateIso} · Target Met Date: ${eval.targetCompletionIso} (${eval.elapsedDaysTotal} days accrued)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple(4, "Star (4 Months)", "Star Rank (4 Months)"),
                        Triple(6, "Life (6 Months)", "Life Rank (6 Months)"),
                        Triple(6, "Eagle (6 Months)", "Eagle Rank (6 Months)"),
                    ).forEach { (mos, chipLbl, fullLbl) ->
                        FilterChip(
                            selected = active.targetRank.startsWith(chipLbl.substringBefore(" ")),
                            onClick = { persistUpdate(active.copy(requiredMonths = mos, targetRank = fullLbl)) },
                            label = { Text(chipLbl, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    YouthPositionOfResponsibilityTenureEngine.APPROVED_POSITIONS.forEach { pos ->
                        FilterChip(
                            selected = active.positionTitle == pos,
                            onClick = { persistUpdate(active.copy(positionTitle = pos)) },
                            label = { Text(pos, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                DatePickerPill(
                    label = "Position Term Start Date",
                    dateIso = active.startDateIso,
                    onDateSelected = { persistUpdate(active.copy(startDateIso = it)) },
                )
            }
        }
    }
}

// ============================================================================
// 5. DUAL-KIA REAL-WORLD PUMP FILL-UP, MPG & $0.76/MI MARGIN CARD
// ============================================================================

@Composable
fun DualKiaFuelFillUpAndMpgLogCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[DualKiaFuelFillUpAndMpgLogEngine.SETTINGS_KEY]
    val entries = remember(rawJson) { DualKiaFuelFillUpAndMpgLogEngine.parseEntries(rawJson) }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    var selectedVid by remember(activeVehicleId) { mutableStateOf(activeVehicleId) }

    val reimbRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val summary = remember(entries, selectedVid, reimbRate) {
        DualKiaFuelFillUpAndMpgLogEngine.summarizeVehicleFuel(entries, selectedVid, reimbRate)
    }

    val currentVehOdo = state.vehicles.firstOrNull { it.id == selectedVid }?.odometer ?: 32350
    var odoDraft by remember(selectedVid, currentVehOdo) { mutableStateOf(currentVehOdo.toString()) }
    var galDraft by remember { mutableStateOf("10.2") }
    var priceDraft by remember { mutableStateOf("3.29") }
    var stationDraft by remember { mutableStateOf("Wawa · Douglassville") }

    fun persist(next: List<com.geist.commandcenter.data.KiaFuelFillEntry>) {
        viewModel.saveSetting(
            DualKiaFuelFillUpAndMpgLogEngine.SETTINGS_KEY,
            DualKiaFuelFillUpAndMpgLogEngine.encodeEntries(next),
        )
    }

    CollapsibleBentoCard(
        title = "Dual-Kia Pump Fill-Up, Real MPG & Fuel Margin",
        subtitle = "${String.format(Locale.US, "%.1f", summary.averageMpg)} MPG · Fuel ${CommuteMath.formatUsd(summary.fuelCostPerMileUsd)}/mi · Net +${CommuteMath.formatUsd(summary.netFuelMarginPerReimbMileUsd)}/reimb mi",
        badgeText = "${String.format(Locale.US, "%.1f", summary.averageMpg)} MPG",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf("kia-2023" to "2023 Kia Soul", "kia-2016" to "Alyssa's 2016 Soul"),
            selected = selectedVid,
            onSelect = { selectedVid = it },
        )

        Surface(shape = RoundedCornerShape(14.dp), color = Forest800) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Real-World Avg: ${String.format(Locale.US, "%.1f", summary.averageMpg)} MPG · Fuel Cost ${CommuteMath.formatUsd(summary.fuelCostPerMileUsd)}/mi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Gold400,
                )
                Text(
                    text = "Net Margin over Fuel on $0.76/mi Float Shifts: +${CommuteMath.formatUsd(summary.netFuelMarginPerReimbMileUsd)}/mi · Logged Spend ${CommuteMath.formatUsd(summary.totalFuelSpendUsd)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            ModernTextField(value = odoDraft, onValueChange = { odoDraft = it }, label = "Odo", modifier = Modifier.weight(1f))
            ModernTextField(value = galDraft, onValueChange = { galDraft = it }, label = "Gallons", modifier = Modifier.weight(0.9f))
            ModernTextField(value = priceDraft, onValueChange = { priceDraft = it }, label = "$/Gal", modifier = Modifier.weight(0.9f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = stationDraft, onValueChange = { stationDraft = it }, label = "Wawa / Sheetz Station", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    val odo = odoDraft.toIntOrNull() ?: currentVehOdo
                    val gal = galDraft.toDoubleOrNull() ?: 10.0
                    val ppg = priceDraft.toDoubleOrNull() ?: 3.29
                    persist(DualKiaFuelFillUpAndMpgLogEngine.addFillEntry(entries, selectedVid, todayIso, odo, gal, ppg, stationDraft))
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) { Text("Log Fill", style = MaterialTheme.typography.labelSmall) }
        }

        entries.filter { it.vehicleId == selectedVid }.take(5).forEach { e ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${e.dateIso} · ${String.format(Locale.US, "%,d", e.odometer)} mi · ${e.stationLabel}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text("${e.gallons} gal @ ${CommuteMath.formatUsd(e.pricePerGallonUsd)}/gal = ${CommuteMath.formatUsd(e.totalCostUsd)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { persist(entries.filterNot { it.id == e.id }) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete fill-up", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

// ============================================================================
// 6. FAMILY TRIP, DANNY SC VISIT & WEEKEND GETAWAY LOCKUP CARD
// ============================================================================

@Composable
fun FamilyTripAndWeekendGetawayPlannerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawJson = state.settings[FamilyTripAndWeekendGetawayPlannerEngine.SETTINGS_KEY]
    val trip = remember(rawJson) { FamilyTripAndWeekendGetawayPlannerEngine.parseState(rawJson) }

    fun persist(next: com.geist.commandcenter.data.FamilyGetawayState) {
        viewModel.saveSetting(
            FamilyTripAndWeekendGetawayPlannerEngine.SETTINGS_KEY,
            FamilyTripAndWeekendGetawayPlannerEngine.encodeState(next),
        )
    }

    val lockSet = remember(trip.homeLockupDonePipe) {
        trip.homeLockupDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    val packSet = remember(trip.suitcaseDonePipe) {
        trip.suitcaseDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    val totalChecks = FamilyTripAndWeekendGetawayPlannerEngine.HOME_LOCKUP_19508_ITEMS.size +
        FamilyTripAndWeekendGetawayPlannerEngine.FAMILY_PACKING_ITEMS.size
    val doneChecks = lockSet.size + packSet.size

    CollapsibleBentoCard(
        title = "Family Trip, Danny SC & 19508 Lockup Planner",
        subtitle = "${trip.tripTitle} · Birdsboro pre-departure lockup & family suitcase readiness",
        badgeText = "$doneChecks/$totalChecks ready",
        initiallyExpanded = false,
    ) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "DANNY_SC" to "Danny SC Visit",
                "SHORE_BEACH" to "Shore / Beach",
                "TOURNAMENT" to "Sports / Band Hotel",
            ).forEach { (code, lbl) ->
                FilterChip(
                    selected = trip.tripPreset == code,
                    onClick = { persist(FamilyTripAndWeekendGetawayPlannerEngine.applyPreset(trip, code)) },
                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DatePickerPill(label = "Depart Date", dateIso = trip.departDateIso, onDateSelected = { persist(trip.copy(departDateIso = it)) }, modifier = Modifier.weight(1f))
            DatePickerPill(label = "Return Date", dateIso = trip.returnDateIso, onDateSelected = { persist(trip.copy(returnDateIso = it)) }, modifier = Modifier.weight(1f))
        }

        Text("Birdsboro (19508) Pre-Departure House Lockup", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        FamilyTripAndWeekendGetawayPlannerEngine.HOME_LOCKUP_19508_ITEMS.forEach { (id, label) ->
            val checked = id in lockSet
            Row(
                modifier = Modifier.fillMaxWidth().clickable { persist(trip.copy(homeLockupDonePipe = FamilyTripAndWeekendGetawayPlannerEngine.togglePipe(trip.homeLockupDonePipe, id))) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = { persist(trip.copy(homeLockupDonePipe = FamilyTripAndWeekendGetawayPlannerEngine.togglePipe(trip.homeLockupDonePipe, id))) })
                Text(label, style = MaterialTheme.typography.bodySmall, textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None)
            }
        }

        HorizontalDivider()

        Text("Shared Family Road-Trip Essentials", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        FamilyTripAndWeekendGetawayPlannerEngine.FAMILY_PACKING_ITEMS.forEach { (id, label) ->
            val checked = id in packSet
            Row(
                modifier = Modifier.fillMaxWidth().clickable { persist(trip.copy(suitcaseDonePipe = FamilyTripAndWeekendGetawayPlannerEngine.togglePipe(trip.suitcaseDonePipe, id))) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = { persist(trip.copy(suitcaseDonePipe = FamilyTripAndWeekendGetawayPlannerEngine.togglePipe(trip.suitcaseDonePipe, id))) })
                Text(label, style = MaterialTheme.typography.bodySmall, textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None)
            }
        }
    }
}

// ============================================================================
// 7. ANCHOR JOURNAL: WEEKLY WINS & GRATITUDE TIME CAPSULE CARD
// ============================================================================

@Composable
fun WeeklyWinsAndGratitudeTimeCapsuleCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[WeeklyWinsAndGratitudeTimeCapsuleEngine.SETTINGS_KEY]
    val pins = remember(rawJson) { WeeklyWinsAndGratitudeTimeCapsuleEngine.parsePins(rawJson) }

    var catDraft by remember { mutableStateOf("Family") }
    var winDraft by remember { mutableStateOf("") }

    fun persist(next: List<com.geist.commandcenter.data.PinnedWinCapsuleEntry>) {
        viewModel.saveSetting(
            WeeklyWinsAndGratitudeTimeCapsuleEngine.SETTINGS_KEY,
            WeeklyWinsAndGratitudeTimeCapsuleEngine.encodePins(next),
        )
    }

    val recentJournalGratitude = remember(state.journalEntries) {
        state.journalEntries
            .sortedByDescending { it.entryDateIso }
            .mapNotNull { e ->
                val text = if (e.mode == "morning") e.prompt1 else e.prompt1.ifBlank { e.prompt4 }
                text.trim().takeIf { it.isNotBlank() }?.let { "${e.entryDateIso} (${e.mode}): $it" }
            }
            .take(3)
    }

    CollapsibleBentoCard(
        title = "Weekly Wins & Gratitude Time Capsule",
        subtitle = "Pin standout Family, Scouting & Clinic moments + recent Anchor Journal gratitude highlights",
        badgeText = "${pins.size} wins",
        initiallyExpanded = false,
    ) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeeklyWinsAndGratitudeTimeCapsuleEngine.CATEGORIES.forEach { cat ->
                FilterChip(
                    selected = catDraft == cat,
                    onClick = { catDraft = cat },
                    label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(value = winDraft, onValueChange = { winDraft = it }, label = "Pin a Family, Scout or Clinic Win", modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (winDraft.isNotBlank()) {
                        persist(WeeklyWinsAndGratitudeTimeCapsuleEngine.addPin(pins, todayIso, catDraft, winDraft))
                        winDraft = ""
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Pin", style = MaterialTheme.typography.labelSmall)
            }
        }

        pins.forEach { p ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${p.dateIso} · ${p.categoryTag.uppercase(Locale.US)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Gold500)
                        Text(p.headline, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = { persist(pins.filterNot { it.id == p.id }) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete win", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (recentJournalGratitude.isNotEmpty()) {
            HorizontalDivider()
            Text("Recent Anchor Reflection Highlights", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            recentJournalGratitude.forEach { line ->
                Text("• $line", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
