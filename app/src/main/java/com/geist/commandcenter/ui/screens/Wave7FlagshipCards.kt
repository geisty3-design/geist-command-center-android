package com.geist.commandcenter.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geist.commandcenter.R
import com.geist.commandcenter.data.BiweeklyPayAuditEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.EveningHandoffRadarEngine
import com.geist.commandcenter.data.FrontierScouterPassBuilder
import com.geist.commandcenter.data.KiaMarginVsCostEngine
import com.geist.commandcenter.data.ManualReimbursementEntry
import com.geist.commandcenter.data.PastShiftAuditEngine
import com.geist.commandcenter.data.ReimbursementLedgerEngine
import com.geist.commandcenter.data.ScoutMedAndCampoutEngine
import com.geist.commandcenter.data.ScouterComplianceRing
import com.geist.commandcenter.data.ScopedReimbursementSummary
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TabletopVisualAidsCatalog
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.RadialArcGauge
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.SwipeActionTile
import com.geist.commandcenter.ui.components.TimePickerPill
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

private val FlagshipEmerald = Color(0xFF10B981)
private val FlagshipGold = Color(0xFFD97706)
private val FlagshipCoral = Color(0xFFEF4444)
private val FlagshipSky = Color(0xFF38BDF8)

// ============================================================================
// 0. FORWARD-ONLY + MANUAL MILEAGE REIMBURSEMENT CONTROLS & COMPOSER
// ============================================================================

@Composable
fun ReimbursementForwardAndManualControls(
    state: GeistUiState,
    viewModel: GeistViewModel,
    deductionMiles: Double,
    ratePerMile: Double,
    datePredicate: (String) -> Boolean,
) {
    val mode = state.settings["reimbAutoMode"] ?: ReimbursementLedgerEngine.MODE_AUTO_FROM_HERE
    val startDate = state.settings["reimbStartDateIso"] ?: ReimbursementLedgerEngine.DEFAULT_CUTOVER_DATE_ISO
    val allManualEntries = remember(state.settings["reimbManualEntriesJson"]) {
        ReimbursementLedgerEngine.parseManualEntries(state.settings["reimbManualEntriesJson"])
    }
    val visibleManualEntries = remember(allManualEntries, datePredicate) {
        allManualEntries.filter { datePredicate(it.dateIso) }
    }

    var showAddManualDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SegmentedPillRow(
            options = listOf(
                ReimbursementLedgerEngine.MODE_AUTO_FROM_HERE to "Auto From Here ($startDate+)",
                ReimbursementLedgerEngine.MODE_MANUAL_ONLY to "Manual Only (Added By Me)",
            ),
            selected = mode,
            onSelect = { viewModel.saveSetting("reimbAutoMode", it) },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (mode == ReimbursementLedgerEngine.MODE_MANUAL_ONLY) {
                    "Prior shifts ignored · counting only entries you add/claim"
                } else {
                    "Prior shifts ignored ($0) · auto-counting from $startDate+"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { showAddManualDialog = true },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Forest800,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Reimb", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
            }
        }

        if (visibleManualEntries.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "Manual Reimbursement Entries (${visibleManualEntries.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    visibleManualEntries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${entry.dateIso} · ${entry.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${String.format(Locale.US, "%.1f", entry.reimbursableMiles)} reimb mi${if (entry.notes.isNotBlank()) " · ${entry.notes}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusCapsule(
                                    text = CommuteMath.formatUsd(entry.payoutUsd),
                                    containerColor = FlagshipEmerald.copy(alpha = 0.16f),
                                    contentColor = FlagshipEmerald,
                                )
                                IconButton(
                                    onClick = {
                                        val next = allManualEntries.filterNot { it.id == entry.id }
                                        viewModel.saveSetting(
                                            "reimbManualEntriesJson",
                                            ReimbursementLedgerEngine.encodeManualEntries(next),
                                        )
                                    }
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

    if (showAddManualDialog) {
        var dateDraft by remember { mutableStateOf(LocalDate.now().toString()) }
        var labelDraft by remember { mutableStateOf("") }
        var milesDraft by remember { mutableStateOf("") }
        var directUsdDraft by remember { mutableStateOf("") }
        var noteDraft by remember { mutableStateOf("") }

        val reimbClinics = remember(state.clinics) {
            state.clinics.filter { CommuteMath.isClinicReimbursable(it.id) }.take(8)
        }

        AlertDialog(
            onDismissRequest = { showAddManualDialog = false },
            title = { Text("Add Mileage Reimbursement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Quick-fill from an eligible clinic or enter custom reimbursable miles / dollar payout:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        reimbClinics.forEach { c ->
                            val rt = CommuteMath.roundTripMiles(c.oneWayMiles)
                            val netMi = CommuteMath.reimbursableMiles(rt, deductionMiles, c.id)
                            val usd = CommuteMath.reimbursementDollars(rt, deductionMiles, ratePerMile, c.id)
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        labelDraft = c.name
                                        milesDraft = String.format(Locale.US, "%.1f", netMi)
                                        directUsdDraft = String.format(Locale.US, "%.2f", usd)
                                    },
                            ) {
                                Text(
                                    "${c.name} (${String.format(Locale.US, "%.1f", netMi)} mi)",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    ModernTextField(dateDraft, { dateDraft = it }, "Date (YYYY-MM-DD)", Modifier.fillMaxWidth())
                    ModernTextField(labelDraft, { labelDraft = it }, "Clinic or Route Label", Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = milesDraft,
                            onValueChange = {
                                milesDraft = it
                                it.toDoubleOrNull()?.let { m ->
                                    directUsdDraft = String.format(Locale.US, "%.2f", m * ratePerMile)
                                }
                            },
                            label = "Reimb Miles",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = directUsdDraft,
                            onValueChange = { directUsdDraft = it },
                            label = "Payout ($)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ModernTextField(noteDraft, { noteDraft = it }, "Optional Note", Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mi = milesDraft.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val usd = directUsdDraft.toDoubleOrNull()?.coerceAtLeast(0.0) ?: (mi * ratePerMile)
                    if (usd > 0.0 || mi > 0.0) {
                        val added = ManualReimbursementEntry(
                            id = UUID.randomUUID().toString(),
                            dateIso = dateDraft.trim().ifBlank { LocalDate.now().toString() },
                            label = labelDraft.trim().ifBlank { "Manual Clinic Mileage" },
                            reimbursableMiles = mi,
                            payoutUsd = usd,
                            notes = noteDraft.trim(),
                        )
                        viewModel.saveSetting(
                            "reimbManualEntriesJson",
                            ReimbursementLedgerEngine.encodeManualEntries(listOf(added) + allManualEntries),
                        )
                    }
                    showAddManualDialog = false
                }) { Text("Save Reimbursement") }
            },
            dismissButton = {
                TextButton(onClick = { showAddManualDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// ============================================================================
// 1. SCOUT MED-FORM (A/B/C), YPT RINGS & CAMPOUT LOADOUT DECK (WAVE 7.1)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScoutMedComplianceAndCampoutCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rings = remember(state.settings["scouterComplianceRingsJson"]) {
        ScoutMedAndCampoutEngine.parseRings(state.settings["scouterComplianceRingsJson"])
    }
    var seasonKey by remember { mutableStateOf("tent") }
    val packedIds = remember(state.settings["campoutSeasonPackedPipe"]) {
        ReimbursementLedgerEngine.parsePipeIds(state.settings["campoutSeasonPackedPipe"])
    }
    val items = ScoutMedAndCampoutEngine.SEASONAL_LOADOUTS[seasonKey].orEmpty()

    var editingRing by remember { mutableStateOf<ScouterComplianceRing?>(null) }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Med Forms, YPT & Campout Deck",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Tap any ring to enter or renew expiration · seasonal campout loadout",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = "${rings.count { it.isSet && it.daysRemaining() > 30 }}/${rings.size} SET",
                containerColor = FlagshipEmerald.copy(alpha = 0.16f),
                contentColor = FlagshipEmerald,
            )
        }

        // 6 Radial Expiration Rings
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            rings.forEach { ring ->
                val days = ring.daysRemaining()
                val ringColor = when {
                    !ring.isSet -> MaterialTheme.colorScheme.outline
                    days <= 30 -> FlagshipCoral
                    days <= 90 -> FlagshipGold
                    else -> FlagshipEmerald
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(88.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { editingRing = ring }
                        .padding(4.dp),
                ) {
                    RadialArcGauge(
                        progress = ring.healthFraction(),
                        centerPrimary = if (ring.isSet) "${days}d" else "Set",
                        centerSecondary = ring.holder.uppercase(),
                        accentColor = ringColor,
                        diameter = 74.dp,
                        strokeWidth = 7.dp,
                    )
                    Text(
                        ring.title.replace("BSA ", ""),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        SegmentedPillRow(
            options = listOf(
                "tent" to "3-Season Tent",
                "winter" to "Winter Cabin",
                "summer" to "HMSR Summer",
            ),
            selected = seasonKey,
            onSelect = { seasonKey = it },
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            items.forEach { gear ->
                val key = "$seasonKey:$gear"
                val packed = key in packedIds
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = if (packed) Forest800 else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .clip(RoundedCornerShape(13.dp))
                        .clickable {
                            val next = packedIds.toMutableSet()
                            if (packed) next.remove(key) else next.add(key)
                            viewModel.saveSetting(
                                "campoutSeasonPackedPipe",
                                ReimbursementLedgerEngine.encodePipeIds(next),
                            )
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            if (packed) Icons.Default.CheckCircle else Icons.Default.Backpack,
                            contentDescription = null,
                            tint = if (packed) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            gear,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (packed) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    editingRing?.let { ring ->
        var expDraft by remember(ring) { mutableStateOf(ring.expiresIso) }
        val yearsLabel = if (ring.validityDays >= 700) "+2 Yrs from Today" else "+1 Yr from Today"
        AlertDialog(
            onDismissRequest = { editingRing = null },
            title = { Text("${ring.holder} · ${ring.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(
                        value = expDraft,
                        onValueChange = { expDraft = it },
                        label = "Expiration Date (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                expDraft = LocalDate.now().plusDays(ring.validityDays.toLong()).toString()
                            },
                            shape = CircleShape,
                        ) {
                            Text(yearsLabel, style = MaterialTheme.typography.labelSmall)
                        }
                        if (expDraft.isNotBlank()) {
                            TextButton(onClick = { expDraft = "" }) {
                                Text("Clear", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val nextJson = ScoutMedAndCampoutEngine.setRingExpiration(
                        state.settings["scouterComplianceRingsJson"],
                        ring.id,
                        expDraft,
                    )
                    viewModel.saveSetting("scouterComplianceRingsJson", nextJson)
                    Toast.makeText(context, "Saved ${ring.holder} ${ring.title}", Toast.LENGTH_SHORT).show()
                    editingRing = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingRing = null }) { Text("Cancel") }
            },
        )
    }
}

// ============================================================================
// 2. BIWEEKLY PAY-PERIOD & MILEAGE "EXPECTED VS. PAID" AUDIT RING (WAVE 7.2)
// ============================================================================

@Composable
fun BiweeklyPayAndMileageAuditCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    var showRateDialog by remember { mutableStateOf(false) }

    val periods = remember(state.timeEntries, state.shifts, state.settings) {
        BiweeklyPayAuditEngine.evaluateCurrentAndPreviousPeriod(
            timeEntries = state.timeEntries,
            shifts = state.shifts,
            settings = state.settings,
        )
    }
    val active = periods.getOrElse(selectedIdx) { periods.first() }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Biweekly Pay & Mileage Audit",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Time Clock hours + forward/manual mileage check",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { showRateDialog = true }) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    if (active.hourlyRate > 0.0) "${CommuteMath.formatUsd(active.hourlyRate)}/hr" else "Set $/hr",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        SegmentedPillRow(
            options = periods.mapIndexed { idx, p -> idx.toString() to p.periodLabel },
            selected = selectedIdx.toString(),
            onSelect = { selectedIdx = it.toIntOrNull() ?: 0 },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            RadialArcGauge(
                progress = ((active.regularHours + active.overtimeHours) / 80.0).toFloat().coerceIn(0f, 1f),
                centerPrimary = CommuteMath.formatUsd(active.expectedTotalCombinedUsd),
                centerSecondary = if (active.isMarkedPaid) "PAID ✓" else "EXPECTED",
                accentColor = if (active.isMarkedPaid) FlagshipEmerald else Gold500,
                diameter = 104.dp,
                strokeWidth = 9.dp,
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val leaveTag = if (active.paidLeaveHours > 0.0) " + ${active.paidLeaveHours}h Leave" else ""
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Gross Wages (${active.regularHours}h + ${active.overtimeHours}h OT$leaveTag)", style = MaterialTheme.typography.labelSmall)
                    Text(CommuteMath.formatUsd(active.expectedGrossWagesUsd), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Mileage Check (${active.reimbursableMiles} mi)", style = MaterialTheme.typography.labelSmall)
                    Text(CommuteMath.formatUsd(active.expectedMileagePayoutUsd), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, color = FlagshipEmerald)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Button(
                    onClick = {
                        val paidSet = ReimbursementLedgerEngine
                            .parsePipeIds(state.settings["paidBiweeklyPeriodsPipe"])
                            .toMutableSet()
                        if (active.isMarkedPaid) paidSet.remove(active.periodKey) else paidSet.add(active.periodKey)
                        viewModel.saveSetting(
                            "paidBiweeklyPeriodsPipe",
                            ReimbursementLedgerEngine.encodePipeIds(paidSet),
                        )
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active.isMarkedPaid) FlagshipEmerald else Forest800,
                        contentColor = if (active.isMarkedPaid) Color(0xFF06281E) else Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        if (active.isMarkedPaid) "Verified & Paid ✓ (Tap to Undo)" else "Mark Period Reimbursed & Paid",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }

    if (showRateDialog) {
        var rateDraft by remember {
            mutableStateOf(if (active.hourlyRate > 0.0) String.format(Locale.US, "%.2f", active.hourlyRate) else "")
        }
        AlertDialog(
            onDismissRequest = { showRateDialog = false },
            title = { Text("CCMA Base Hourly Rate") },
            text = {
                ModernTextField(rateDraft, { rateDraft = it }, "Hourly Rate ($/hr · 1.5x OT auto-applied)", Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = rateDraft.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    viewModel.saveSetting("ccmaHourlyRateUsd", parsed.toString())
                    viewModel.saveSetting("hourlyPayRate", parsed.toString())
                    showRateDialog = false
                }) { Text("Save Rate") }
            },
            dismissButton = {
                TextButton(onClick = { showRateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// ============================================================================
// 3. TAP-TO-SCAN "FRONTIER SCOUTER & COUNSELOR PASS" (WAVE 7.3)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FrontierScouterQrPassPill(
    state: GeistUiState,
) {
    var showSheet by remember { mutableStateOf(false) }

    Surface(
        shape = CircleShape,
        color = Forest800,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { showSheet = true },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Default.QrCode2, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
            Text(
                "Scouter QR Pass",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }

    if (showSheet) {
        val email = state.settings["defaultGoogleAccountEmail"] ?: "Geisty3@gmail.com"
        val payload = remember(email) { FrontierScouterPassBuilder.buildQrPayload(email) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PhotographicHeroCard(
                    photoRes = R.drawable.photo_hawk_mountain,
                    minHeight = 132.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FrostedGlassPill(text = "HAWK MOUNTAIN COUNCIL #528")
                        FrostedGlassPill(text = "FRONTIER DISTRICT", accentColor = Gold400)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Chad Geist",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        "Unit Commissioner · 18-Badge Counselor · Open Mon / Tue / Sat",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }

                IsoQrCodeCanvas(payload = payload, boxSize = 204.dp)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    state.meritBadges.forEach { b ->
                        StatusCapsule(
                            text = b.name,
                            containerColor = if (b.isEagle) Forest800 else Gold500.copy(alpha = 0.18f),
                            contentColor = if (b.isEagle) Gold400 else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

// ============================================================================
// 4. INTERACTIVE "TABLETOP VISUAL AIDS" FOR LIVE COUNSELING (WAVE 7.4)
// ============================================================================

@Composable
fun TabletopCounselingVisualAidsCard() {
    var diagramIdx by remember { mutableIntStateOf(0) }
    val diagram = TabletopVisualAidsCatalog.DIAGRAMS[diagramIdx]
    var activeZoneIdx by remember(diagramIdx) { mutableIntStateOf(0) }
    val zone = diagram.zones.getOrElse(activeZoneIdx) { diagram.zones.first() }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Tabletop Counseling Visual Aids",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Interactive diagrams to turn toward Scouts during live sessions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = diagram.badgeTitle,
                containerColor = Forest800,
                contentColor = Gold400,
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TabletopVisualAidsCatalog.DIAGRAMS.forEachIndexed { idx, spec ->
                val selected = idx == diagramIdx
                Surface(
                    shape = CircleShape,
                    color = if (selected) Forest800 else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { diagramIdx = idx },
                ) {
                    Text(
                        spec.badgeTitle,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (selected) Gold400 else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Custom Interactive Vector Diagram Canvas
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0A1912),
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clickable { activeZoneIdx = (activeZoneIdx + 1) % diagram.zones.size }
                    .padding(14.dp),
            ) {
                when (diagram.id) {
                    "no-zones" -> {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        // 4 Blind-Spot Zones: 0=Front, 1=Right(bottom), 2=Left(top), 3=Rear
                        val hi = Color(0x99EF4444)
                        val lo = Color(0x38F59E0B)
                        // Front zone (right of cab)
                        drawRoundRect(
                            color = if (activeZoneIdx == 0) hi else lo,
                            topLeft = Offset(cx + 85f, cy - 26f),
                            size = Size(80f, 52f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        // Right side wide 2-lane blind spot (bottom)
                        drawRoundRect(
                            color = if (activeZoneIdx == 1) hi else lo,
                            topLeft = Offset(cx - 85f, cy + 24f),
                            size = Size(175f, 46f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        // Left side blind spot (top)
                        drawRoundRect(
                            color = if (activeZoneIdx == 2) hi else lo,
                            topLeft = Offset(cx - 50f, cy - 66f),
                            size = Size(110f, 38f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        // Rear 200-ft blind spot (left of trailer)
                        drawRoundRect(
                            color = if (activeZoneIdx == 3) hi else lo,
                            topLeft = Offset(cx - 195f, cy - 24f),
                            size = Size(95f, 48f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        // 53' Trailer + Tractor Cab
                        drawRoundRect(
                            color = Color(0xFFE2E8F0),
                            topLeft = Offset(cx - 95f, cy - 18f),
                            size = Size(135f, 36f),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        drawRoundRect(
                            color = Gold400,
                            topLeft = Offset(cx + 44f, cy - 16f),
                            size = Size(36f, 32f),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                    }
                    "polaris" -> {
                        val w = size.width
                        val h = size.height
                        val stars = listOf(
                            Offset(w * 0.14f, h * 0.72f), // Alkaid
                            Offset(w * 0.24f, h * 0.64f), // Mizar
                            Offset(w * 0.33f, h * 0.62f), // Alioth
                            Offset(w * 0.43f, h * 0.64f), // Megrez
                            Offset(w * 0.45f, h * 0.80f), // Phecda
                            Offset(w * 0.57f, h * 0.78f), // Merak (Pointer 1)
                            Offset(w * 0.58f, h * 0.58f), // Dubhe (Pointer 2)
                        )
                        for (i in 0 until stars.lastIndex) {
                            drawLine(Color(0x6694A3B8), stars[i], stars[i + 1], strokeWidth = 2.5f)
                        }
                        drawLine(Color(0x6694A3B8), stars[6], stars[3], strokeWidth = 2.5f)
                        val polaris = Offset(w * 0.61f, h * 0.14f)
                        drawLine(
                            color = Gold400,
                            start = stars[5],
                            end = polaris,
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        )
                        stars.forEachIndexed { idx, pt ->
                            drawCircle(
                                color = if (idx >= 5 && activeZoneIdx == 1) Gold400 else Color.White,
                                radius = if (idx >= 5) 6.5f else 4.5f,
                                center = pt,
                            )
                        }
                        drawCircle(color = Gold400, radius = if (activeZoneIdx == 2) 11f else 8.5f, center = polaris)
                    }
                    else -> {
                        val n = diagram.zones.size
                        val sweep = 360f / n
                        val r = size.minDimension * 0.38f
                        val topLeft = Offset(size.width / 2f - r, size.height / 2f - r)
                        for (i in 0 until n) {
                            drawArc(
                                color = if (i == activeZoneIdx) Gold400 else Color(0xFF1F4B37),
                                startAngle = -90f + i * sweep + 4f,
                                sweepAngle = sweep - 8f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(r * 2f, r * 2f),
                                style = Stroke(width = if (i == activeZoneIdx) 22f else 15f, cap = StrokeCap.Round),
                            )
                        }
                        val ang = Math.toRadians((-90.0 + activeZoneIdx * sweep + sweep / 2.0))
                        val dot = Offset(
                            (size.width / 2f + cos(ang) * r).toFloat(),
                            (size.height / 2f + sin(ang) * r).toFloat(),
                        )
                        drawCircle(Color.White, radius = 6f, center = dot)
                    }
                }
            }
        }

        // Zone Selector Chips + Callout
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            diagram.zones.forEachIndexed { idx, z ->
                Surface(
                    shape = CircleShape,
                    color = if (idx == activeZoneIdx) Gold500.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { activeZoneIdx = idx },
                ) {
                    Text(
                        z.title,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Text(
                zone.callout,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

// ============================================================================
// 5. EVENING "CLINIC-TO-SIDELINE HANDOFF RADAR" (WAVE 7.5)
// ============================================================================

@Composable
fun EveningClinicToSidelineHandoffCard(
    state: GeistUiState,
) {
    val context = LocalContext.current
    val alerts = remember(state.shifts, state.clinics, state.mbSessions, state.councilEvents, state.familyItems) {
        EveningHandoffRadarEngine.scanUpcomingHandoffs(
            shifts = state.shifts,
            clinics = state.clinics,
            mbSessions = state.mbSessions,
            councilEvents = state.councilEvents,
            familyItems = state.familyItems,
        )
    }
    if (alerts.isEmpty()) return

    val tightCount = alerts.count { it.severity != "COMFORTABLE" }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Clinic → Evening Handoff Radar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Compares clinic drive-home ETA against evening Scout & sideline start times",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = if (tightCount > 0) "$tightCount TIGHT" else "ALL CLEAR",
                containerColor = if (tightCount > 0) FlagshipGold.copy(alpha = 0.2f) else FlagshipEmerald.copy(alpha = 0.16f),
                contentColor = if (tightCount > 0) FlagshipGold else FlagshipEmerald,
            )
        }

        alerts.take(3).forEach { a ->
            val accent = when (a.severity) {
                "OVERLAP" -> FlagshipCoral
                "TIGHT" -> FlagshipGold
                else -> FlagshipEmerald
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${a.dateIso.takeLast(5)} · ${a.clinicName} → ${a.eveningEventTitle}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Text(
                            "Home ETA ${CommuteMath.formatTime12h(a.estHomeArrival24)} vs ${CommuteMath.formatTime12h(a.eveningEventStart24)} (${if (a.bufferMinutes >= 0) "+${a.bufferMinutes}m buffer" else "${a.bufferMinutes}m overlap"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val alyssaPhone = state.settings["alyssaPhone"].orEmpty()
                            val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$alyssaPhone")).apply {
                                putExtra("sms_body", a.alyssaSmsDraft)
                            }
                            runCatching { context.startActivity(sms) }
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Alyssa SMS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ============================================================================
// 6. 2023 & 2016 KIA SOUL "REIMBURSEMENT VS. REAL CAR COST" GAUGE (WAVE 7.6)
// ============================================================================

@Composable
fun KiaMarginVsCostVisualCard(
    vehicleName: String,
    reimbSummary: ScopedReimbursementSummary,
    scopeLabel: String,
    mpg: Double = 31.0,
    gasPriceUsd: Double = 3.29,
) {
    val eval = remember(vehicleName, reimbSummary, mpg, gasPriceUsd) {
        KiaMarginVsCostEngine.evaluate(
            vehicleName = vehicleName,
            reimbSummary = reimbSummary,
            mpg = mpg,
            gasPriceUsd = gasPriceUsd,
        )
    }
    val maxBar = maxOf(eval.reimbursementEarnedUsd, eval.totalOperatingCostUsd, 1.0)
    val reimbFraction = (eval.reimbursementEarnedUsd / maxBar).toFloat().coerceIn(0.04f, 1f)
    val costFraction = (eval.totalOperatingCostUsd / maxBar).toFloat().coerceIn(0.04f, 1f)

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "$vehicleName · Payout vs. Car Cost",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "$scopeLabel · ${String.format(Locale.US, "%.1f", eval.actualCarMiles)} car mi (${eval.estimatedGallons} gal @ ${mpg.toInt()} MPG)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = "${if (eval.netMarginUsd >= 0) "+" else ""}${CommuteMath.formatUsd(eval.netMarginUsd)} NET",
                containerColor = if (eval.netMarginUsd >= 0) FlagshipEmerald.copy(alpha = 0.16f) else FlagshipGold.copy(alpha = 0.2f),
                contentColor = if (eval.netMarginUsd >= 0) FlagshipEmerald else FlagshipGold,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Mileage Reimbursement Earned", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(CommuteMath.formatUsd(eval.reimbursementEarnedUsd), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, color = FlagshipEmerald)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(reimbFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(FlagshipEmerald),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Est. Fuel (${CommuteMath.formatUsd(eval.estimatedFuelCostUsd)}) + Oil/Tire Wear (${CommuteMath.formatUsd(eval.estimatedWearCostUsd)})",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(CommuteMath.formatUsd(eval.totalOperatingCostUsd), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = FlagshipGold)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(costFraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(FlagshipGold),
                    )
                }
            }
        }
    }
}

// ============================================================================
// 7. CHECK & EDIT PREVIOUS SHIFTS INSPECTOR + FULL SHIFT EDITOR BOTTOM SHEET
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PreviousAndUpcomingShiftsInspectorCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    syncedGeistKeys: Set<String>,
) {
    val context = LocalContext.current
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val vehicleMap = remember(state.vehicles) { state.vehicles.associateBy { it.id } }
    val deductionMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    var filterTab by remember { mutableStateOf("past") } // past | upcoming | audit | all
    var searchQuery by remember { mutableStateOf("") }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }

    val auditedRows = remember(state.shifts, state.timeEntries, state.settings) {
        PastShiftAuditEngine.auditShifts(
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            settings = state.settings,
        )
    }

    val pastCount = remember(auditedRows) { auditedRows.count { it.isPastShift || it.isTodayShift } }
    val upcomingCount = remember(auditedRows) { auditedRows.count { !it.isPastShift && !it.isTodayShift } }
    val auditCount = remember(auditedRows) { auditedRows.count { it.needsAudit } }

    val visibleRows = remember(auditedRows, filterTab, searchQuery, clinicMap, vehicleMap) {
        val q = searchQuery.trim().lowercase(Locale.US)
        auditedRows.filter { row ->
            val tabOk = when (filterTab) {
                "past" -> row.isPastShift || row.isTodayShift
                "upcoming" -> !row.isPastShift && !row.isTodayShift
                "audit" -> row.needsAudit
                else -> true
            }
            if (!tabOk) return@filter false
            if (q.isEmpty()) return@filter true
            val cName = clinicMap[row.shift.clinicId]?.name.orEmpty().lowercase(Locale.US)
            val vName = vehicleMap[row.shift.vehicleId]?.name.orEmpty().lowercase(Locale.US)
            cName.contains(q) ||
                row.shift.dateIso.lowercase(Locale.US).contains(q) ||
                row.shift.notes.lowercase(Locale.US).contains(q) ||
                vName.contains(q)
        }
    }

    val scopedCarMiles = remember(visibleRows) { visibleRows.sumOf { it.shift.roundTripMiles } }
    val scopedReimbUsd = remember(visibleRows) { visibleRows.sumOf { it.reimbDecision.payoutUsd } }
    val scopedClockHrs = remember(visibleRows) { visibleRows.sumOf { it.clockedHours } }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Check & Edit Previous Shifts",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Tap any shift to edit clinic, date, times, custom miles, vehicle, odometer or hours",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = "${visibleRows.size} shown",
                containerColor = Forest800,
                contentColor = Gold400,
            )
        }

        SegmentedPillRow(
            options = listOf(
                "past" to "Previous ($pastCount)",
                "upcoming" to "Upcoming ($upcomingCount)",
                "audit" to "Needs Check ($auditCount)",
                "all" to "All (${auditedRows.size})",
            ),
            selected = filterTab,
            onSelect = { filterTab = it },
        )

        ModernTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Search past shifts (clinic, YYYY-MM, vehicle, notes)",
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )

        if (visibleRows.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusCapsule(
                    text = String.format(Locale.US, "Car: %.1f mi", scopedCarMiles),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                StatusCapsule(
                    text = "Reimb: ${CommuteMath.formatUsd(scopedReimbUsd)}",
                    containerColor = FlagshipEmerald.copy(alpha = 0.16f),
                    contentColor = FlagshipEmerald,
                )
                StatusCapsule(
                    text = String.format(Locale.US, "Clocked: %.2fh", scopedClockHrs),
                    containerColor = Gold500.copy(alpha = 0.2f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        if (visibleRows.isEmpty()) {
            TonalListTile {
                Text(
                    text = when (filterTab) {
                        "audit" -> "All past shifts are verified — no missing punches or unapplied odometers!"
                        "past" -> "No previous shifts logged yet (or none matching your search)."
                        "upcoming" -> "No upcoming shifts scheduled yet."
                        else -> "No shifts logged yet — tap Log Shift above to add a past or upcoming shift."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleRows.forEach { row ->
                    val shift = row.shift
                    val clinicName = clinicMap[shift.clinicId]?.name ?: shift.clinicId
                    val vehicleName = vehicleMap[shift.vehicleId]?.name ?: shift.vehicleId
                    val isOnGCal = "shift:${shift.id}" in syncedGeistKeys
                    val decision = row.reimbDecision

                    SwipeActionTile(
                        itemKey = shift.id,
                        onToggleComplete = if (!shift.mileageApplied) ({ viewModel.applyShiftMileage(shift) }) else null,
                        completeLabel = "+Odometer",
                        onDelete = { viewModel.deleteShiftWithUndo(shift, clinicName) },
                    ) {
                        TonalListTile(
                            onClick = { editingShift = shift },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            "$clinicName · ${formatFriendlyDateLabel(shift.dateIso)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        if (row.isTodayShift) {
                                            StatusCapsule(
                                                text = "TODAY",
                                                containerColor = Gold500,
                                                contentColor = Color(0xFF14221B),
                                            )
                                        }
                                        if (isOnGCal) {
                                            StatusCapsule(
                                                text = "On GCal",
                                                containerColor = Forest800,
                                                contentColor = Color.White,
                                            )
                                        }
                                    }

                                    Text(
                                        "${CommuteMath.formatTime12h(shift.startTime)}–${CommuteMath.formatTime12h(shift.endTime)} · Leave ${CommuteMath.formatTime12h(shift.leaveBy)} · $vehicleName",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        // 1. Reimbursement status pill (tap to toggle claim/skip)
                                        Box(
                                            modifier = if (decision.isEligibleClinic) {
                                                Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        val (nextClaims, nextSkips) = ReimbursementLedgerEngine
                                                            .toggleShiftClaimOverride(shift, state.settings)
                                                        viewModel.saveSetting("reimbManualClaimShiftIdsPipe", nextClaims)
                                                        viewModel.saveSetting("reimbManualSkipShiftIdsPipe", nextSkips)
                                                    }
                                            } else {
                                                Modifier
                                            },
                                        ) {
                                            StatusCapsule(
                                                text = if (decision.included) {
                                                    "${decision.statusBadge} (${decision.reimbursableMiles} mi)"
                                                } else {
                                                    decision.statusBadge
                                                },
                                                containerColor = if (decision.included) FlagshipEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = if (decision.included) FlagshipEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        // 2. Odometer status pill
                                        Box(
                                            modifier = if (!shift.mileageApplied) {
                                                Modifier
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.applyShiftMileage(shift) }
                                            } else {
                                                Modifier
                                            },
                                        ) {
                                            StatusCapsule(
                                                text = if (shift.mileageApplied) {
                                                    "Odo +${shift.roundTripMiles} mi ✓"
                                                } else {
                                                    "Car ${shift.roundTripMiles} mi (+Odo)"
                                                },
                                                containerColor = if (shift.mileageApplied) {
                                                    Forest800.copy(alpha = 0.16f)
                                                } else {
                                                    FlagshipGold.copy(alpha = 0.18f)
                                                },
                                                contentColor = if (shift.mileageApplied) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    FlagshipGold
                                                },
                                            )
                                        }

                                        // 3. Cross-Checked Time Clock Hours Badge ($21.96/hr)
                                        if (row.clockedHours > 0.0) {
                                            StatusCapsule(
                                                text = String.format(
                                                    Locale.US,
                                                    "%.2fh (%s)",
                                                    row.clockedHours,
                                                    CommuteMath.formatUsd(row.estimatedWageUsd),
                                                ),
                                                containerColor = FlagshipEmerald.copy(alpha = 0.15f),
                                                contentColor = FlagshipEmerald,
                                            )
                                        } else if (row.missingTimePunch) {
                                            StatusCapsule(
                                                text = "No Time Punch · Tap to Sync",
                                                containerColor = FlagshipCoral.copy(alpha = 0.16f),
                                                contentColor = FlagshipCoral,
                                            )
                                        }
                                    }

                                    if (shift.notes.isNotBlank()) {
                                        Text(
                                            shift.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    IconButton(onClick = { editingShift = shift }) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Edit shift",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    IconButton(onClick = { viewModel.syncShiftToGoogleCalendar(context, shift, openFallback = true) }) {
                                        Icon(
                                            Icons.Default.CalendarMonth,
                                            contentDescription = "Add shift to Google Calendar",
                                            tint = if (isOnGCal) MaterialTheme.colorScheme.primary else Gold500,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val targetShift = editingShift
    if (targetShift != null) {
        val currentDecision = remember(targetShift, state.settings) {
            ReimbursementLedgerEngine.evaluateShift(targetShift, state.settings)
        }
        val hasMatchingPunch = remember(targetShift, state.timeEntries) {
            state.timeEntries.any { it.dateIso == targetShift.dateIso && it.clinicId == targetShift.clinicId }
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        var dateDraft by remember(targetShift) { mutableStateOf(targetShift.dateIso) }
        var clinicIdDraft by remember(targetShift) { mutableStateOf(targetShift.clinicId) }
        var clinicPickerSearch by remember(targetShift) { mutableStateOf("") }
        var showClinicSelector by remember(targetShift) { mutableStateOf(false) }
        var startDraft by remember(targetShift) { mutableStateOf(targetShift.startTime) }
        var endDraft by remember(targetShift) { mutableStateOf(targetShift.endTime.ifBlank { "16:30" }) }
        var bufferDraft by remember(targetShift) { mutableStateOf(targetShift.bufferMinutes.toString()) }
        var vehicleIdDraft by remember(targetShift) { mutableStateOf(targetShift.vehicleId) }
        var milesDraft by remember(targetShift) { mutableStateOf(String.format(Locale.US, "%.1f", targetShift.roundTripMiles)) }
        var mileageAppliedDraft by remember(targetShift) { mutableStateOf(targetShift.mileageApplied) }
        var claimReimbDraft by remember(targetShift, currentDecision) { mutableStateOf(currentDecision.included) }
        var syncTimeClockDraft by remember(targetShift) { mutableStateOf(false) }
        var breakMinDraft by remember(targetShift) { mutableStateOf("30") }
        var notesDraft by remember(targetShift) { mutableStateOf(targetShift.notes) }

        val draftClinic = clinicMap[clinicIdDraft]
        val draftEligible = CommuteMath.isClinicReimbursable(clinicIdDraft)
        val parsedMiles = milesDraft.toDoubleOrNull()
            ?: draftClinic?.let { CommuteMath.roundTripMiles(it.oneWayMiles) }
            ?: targetShift.roundTripMiles
        val ratePerMile = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val previewReimbMi = CommuteMath.reimbursableMiles(parsedMiles, deductionMiles, clinicIdDraft)
        val previewPayout = CommuteMath.reimbursementDollars(parsedMiles, deductionMiles, ratePerMile, clinicIdDraft)

        ModalBottomSheet(
            onDismissRequest = { editingShift = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Edit Shift",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "Adjusts Kia Soul odometer automatically if miles or vehicle changed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            val cName = draftClinic?.name ?: clinicIdDraft
                            viewModel.deleteShiftWithUndo(targetShift, cName)
                            editingShift = null
                        },
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete shift",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                DatePickerPill(
                    label = "Shift Date",
                    dateIso = dateDraft,
                    onDateSelected = { dateDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedButton(
                    onClick = { showClinicSelector = !showClinicSelector },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Clinic: ${draftClinic?.name ?: clinicIdDraft} (${if (draftEligible) "Reimbursable" else "Local $0"})",
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (showClinicSelector) {
                    ModernTextField(
                        value = clinicPickerSearch,
                        onValueChange = { clinicPickerSearch = it },
                        label = "Filter 51 PA / DE / MD Clinics",
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val matching = remember(state.clinics, clinicPickerSearch) {
                        val q = clinicPickerSearch.trim().lowercase(Locale.US)
                        state.clinics.filter {
                            q.isEmpty() ||
                                it.name.lowercase(Locale.US).contains(q) ||
                                it.address.lowercase(Locale.US).contains(q) ||
                                it.state.lowercase(Locale.US).contains(q)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        matching.forEach { c ->
                            FilterChip(
                                selected = clinicIdDraft == c.id,
                                onClick = {
                                    clinicIdDraft = c.id
                                    milesDraft = String.format(Locale.US, "%.1f", CommuteMath.roundTripMiles(c.oneWayMiles))
                                    claimReimbDraft = CommuteMath.isClinicReimbursable(c.id)
                                    showClinicSelector = false
                                },
                                label = { Text("${c.name} (${CommuteMath.roundTripMiles(c.oneWayMiles)} mi)") },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TimePickerPill(
                        label = "Start Time",
                        time24 = startDraft,
                        onTimeSelected = { startDraft = it },
                        modifier = Modifier.weight(1f),
                    )
                    TimePickerPill(
                        label = "End Time",
                        time24 = endDraft,
                        onTimeSelected = { endDraft = it },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = milesDraft,
                        onValueChange = { milesDraft = it },
                        label = "Round-Trip Car Miles",
                        modifier = Modifier.weight(1.2f),
                    )
                    ModernTextField(
                        value = bufferDraft,
                        onValueChange = { bufferDraft = it },
                        label = "Buffer (min)",
                        modifier = Modifier.weight(0.8f),
                    )
                }

                if (state.vehicles.size > 1) {
                    SegmentedPillRow(
                        options = state.vehicles.map { it.id to it.name },
                        selected = vehicleIdDraft,
                        onSelect = { vehicleIdDraft = it },
                    )
                }

                TonalListTile {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { mileageAppliedDraft = !mileageAppliedDraft },
                    ) {
                        Checkbox(
                            checked = mileageAppliedDraft,
                            onCheckedChange = { mileageAppliedDraft = it },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Applied to ${vehicleMap[vehicleIdDraft]?.name ?: "Kia Soul"} Odometer",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Automatically reconciles difference if miles or vehicle changed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (draftEligible) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { claimReimbDraft = !claimReimbDraft },
                        ) {
                            Checkbox(
                                checked = claimReimbDraft,
                                onCheckedChange = { claimReimbDraft = it },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Claim Mileage Reimbursement (${CommuteMath.formatUsd(previewPayout)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "$previewReimbMi reimb mi (-$deductionMiles base) @ ${CommuteMath.formatUsd(ratePerMile)}/mi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FlagshipEmerald,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { syncTimeClockDraft = !syncTimeClockDraft },
                    ) {
                        Checkbox(
                            checked = syncTimeClockDraft,
                            onCheckedChange = { syncTimeClockDraft = it },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (hasMatchingPunch) {
                                    "Also update matching Time Clock punch ($startDraft–$endDraft)"
                                } else {
                                    "Also create Time Clock hours punch ($startDraft–$endDraft)"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Keeps your $21.96/hr pay audit synced with this shift",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (syncTimeClockDraft && !hasMatchingPunch) {
                        ModernTextField(
                            value = breakMinDraft,
                            onValueChange = { breakMinDraft = it },
                            label = "Unpaid Lunch / Break (minutes)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                ModernTextField(
                    value = notesDraft,
                    onValueChange = { notesDraft = it },
                    label = "Shift / Float / Provider Notes",
                    modifier = Modifier.fillMaxWidth(),
                )

                ExpressivePrimaryButton(
                    text = "Save Shift Changes",
                    icon = Icons.Default.Check,
                    onClick = {
                        viewModel.updateShift(
                            shiftId = targetShift.id,
                            dateIso = dateDraft,
                            clinicId = clinicIdDraft,
                            startTime = startDraft,
                            endTime = endDraft,
                            bufferMinutes = bufferDraft.toIntOrNull() ?: 15,
                            vehicleId = vehicleIdDraft,
                            customRoundTripMiles = milesDraft.toDoubleOrNull(),
                            mileageApplied = mileageAppliedDraft,
                            notes = notesDraft,
                            claimReimbursementOverride = if (draftEligible) claimReimbDraft else null,
                            alsoSyncTimeClockHours = syncTimeClockDraft,
                            unpaidBreakMinutes = breakMinDraft.toIntOrNull() ?: 30,
                        )
                        Toast.makeText(context, "Updated shift!", Toast.LENGTH_SHORT).show()
                        editingShift = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

