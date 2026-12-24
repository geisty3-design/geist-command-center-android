package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.BiweeklyPayAuditEngine
import com.geist.commandcenter.data.BlueCardFollowUpItem
import com.geist.commandcenter.data.BlueCardFollowUpQueueEngine
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.ForgotClockOutGuardrailEngine
import com.geist.commandcenter.data.MeritBadgeRequirementCatalog
import com.geist.commandcenter.data.PaystubReconcilerEngine
import com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine
import com.geist.commandcenter.data.SplitFloatDayCalculator
import com.geist.commandcenter.data.TodayClinicQuickCardResolver
import com.geist.commandcenter.data.YptTwoDeepContact
import com.geist.commandcenter.data.YptTwoDeepContactGuard
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TimePickerPill
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

// ============================================================================
// WAVE 8.1: MULTI-STOP "SPLIT / FLOAT DAY" 3-LEG TRIANGLE ROUTE CALCULATOR
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitFloatDayRouteCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    if (state.clinics.size < 2) return
    val context = LocalContext.current
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val deductionMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val ratePerMile = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"

    var stopAId by remember { mutableStateOf("exeter") }
    var stopBId by remember {
        mutableStateOf(
            if (clinicMap.containsKey("macungie")) "macungie"
            else state.clinics.getOrNull(1)?.id ?: "pottstown"
        )
    }
    var customMidLegText by remember(stopAId, stopBId) { mutableStateOf("") }
    var pickingStopSlot by remember { mutableStateOf<Int?>(null) } // 1 = Stop A, 2 = Stop B
    var pickerQuery by remember { mutableStateOf("") }

    var shiftDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("16:30") }
    var applyOdoNow by remember { mutableStateOf(false) }
    var extraNote by remember { mutableStateOf("") }

    val clinicA = clinicMap[stopAId] ?: state.clinics.first()
    val clinicB = clinicMap[stopBId] ?: state.clinics.last()
    val customMidMiles = customMidLegText.trim().toDoubleOrNull()
    val eval = remember(clinicA, clinicB, deductionMiles, ratePerMile, customMidMiles) {
        SplitFloatDayCalculator.evaluate(
            clinicA = clinicA,
            clinicB = clinicB,
            deductionMiles = deductionMiles,
            ratePerMile = ratePerMile,
            customLeg2Miles = customMidMiles,
        )
    }

    CollapsibleBentoCard(
        title = "Split / Float Day 3-Leg Route",
        subtitle = "19508 → ${clinicA.name} → ${clinicB.name} → 19508 (${eval.totalCarMiles} mi)",
        icon = Icons.Default.DirectionsCar,
        badgeText = if (eval.isReimbursable) CommuteMath.formatUsd(eval.payoutUsd) else "Local $0",
        initiallyExpanded = false,
    ) {
        Text(
            text = "Midday float between two offices: calculates all 3 driven legs for your Kia Soul and applies your single daily -${deductionMiles} mi base deduction @ ${CommuteMath.formatUsd(ratePerMile)}/mi whenever either stop is outside the 5 local offices.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = {
                    pickerQuery = ""
                    pickingStopSlot = 1
                },
            ) {
                Text(
                    "AM STOP 1",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${clinicA.name} (${clinicA.state})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Leg 1: ${eval.leg1HomeToAMiles} mi",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        val tmp = stopAId
                        stopAId = stopBId
                        stopBId = tmp
                    },
            ) {
                Text(
                    text = "⇄",
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = {
                    pickerQuery = ""
                    pickingStopSlot = 2
                },
            ) {
                Text(
                    "PM STOP 2",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${clinicB.name} (${clinicB.state})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Leg 3: ${eval.leg3BToHomeMiles} mi",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 3-Leg Triangle Breakdown Telemetry Strip
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Forest800,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "3-LEG TRIANGLE TELEMETRY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusCapsule(
                        text = "~${eval.estMiddayTransferMinutes}m midday drive",
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White,
                    )
                }

                Text(
                    text = "19508 → ${clinicA.name} (${eval.leg1HomeToAMiles} mi) → ${clinicB.name} (${eval.leg2AToBMiles} mi) → 19508 (${eval.leg3BToHomeMiles} mi)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = Color(0xFFD5E6DC),
                    fontFamily = FontFamily.Monospace,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("KIA SOUL TOTAL", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD5E6DC))
                        Text(
                            "${eval.totalCarMiles} mi",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("SPLIT REIMBURSEMENT", style = MaterialTheme.typography.labelSmall, color = Gold400)
                        Text(
                            if (eval.isReimbursable) {
                                "${CommuteMath.formatUsd(eval.payoutUsd)} (${eval.reimbursableMiles} mi)"
                            } else {
                                "$0.00 (Both Local)"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = customMidLegText,
                onValueChange = { customMidLegText = it },
                label = "Override Leg 2 mi (auto ${SplitFloatDayCalculator.computeInterClinicRoadMiles(clinicA, clinicB)})",
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    val url = SplitFloatDayCalculator.buildMultiStopGoogleMapsUrl(clinicA, clinicB)
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("3-Stop Maps", fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DatePickerPill(
                label = "Split Date",
                dateIso = shiftDate,
                onDateSelected = { shiftDate = it },
                modifier = Modifier.weight(1.2f),
            )
            TimePickerPill(
                label = "AM Start",
                time24 = startTime,
                onTimeSelected = { startTime = it },
                modifier = Modifier.weight(0.9f),
            )
            TimePickerPill(
                label = "PM End",
                time24 = endTime,
                onTimeSelected = { endTime = it },
                modifier = Modifier.weight(0.9f),
            )
        }

        ModernTextField(
            value = extraNote,
            onValueChange = { extraNote = it },
            label = "Float Note (optional, e.g. AM Mohs / PM Gen Derm)",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { applyOdoNow = !applyOdoNow },
        ) {
            Checkbox(checked = applyOdoNow, onCheckedChange = { applyOdoNow = it })
            Text(
                "Apply ${eval.totalCarMiles} driven miles to Kia Soul odometer now",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        ExpressivePrimaryButton(
            text = "Log Split / Float Shift (${eval.totalCarMiles} mi · ${CommuteMath.formatUsd(eval.payoutUsd)})",
            icon = Icons.Default.Add,
            onClick = {
                viewModel.logSplitFloatShift(
                    dateIso = shiftDate,
                    eval = eval,
                    startTime = startTime,
                    endTime = endTime,
                    bufferMinutes = 15,
                    vehicleId = activeVehicleId,
                    applyImmediately = applyOdoNow,
                    extraNotes = extraNote,
                )
                extraNote = ""
                Toast.makeText(
                    context,
                    "Logged Split/Float shift: ${clinicA.name} → ${clinicB.name} (${eval.totalCarMiles} mi)",
                    Toast.LENGTH_SHORT,
                ).show()
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (pickingStopSlot != null) {
        val slot = pickingStopSlot!!
        val filtered = remember(state.clinics, pickerQuery) {
            val q = pickerQuery.trim().lowercase(Locale.US)
            state.clinics.filter { c ->
                q.isEmpty() ||
                    c.name.lowercase(Locale.US).contains(q) ||
                    c.state.lowercase(Locale.US).contains(q) ||
                    c.address.lowercase(Locale.US).contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { pickingStopSlot = null },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    if (slot == 1) "Select AM Stop 1 Clinic" else "Select PM Stop 2 Clinic",
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        label = "Search 51 Clinics",
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filtered.size) { idx ->
                            val c = filtered[idx]
                            val elig = CommuteMath.isClinicReimbursable(c.id)
                            TonalListTile(
                                onClick = {
                                    if (slot == 1) stopAId = c.id else stopBId = c.id
                                    pickingStopSlot = null
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${c.name} · ${c.state}", fontWeight = FontWeight.Bold)
                                        Text(
                                            "${c.oneWayMiles} mi from 19508",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusCapsule(text = if (elig) "Travel" else "Local $0")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingStopSlot = null }) { Text("Close") }
            },
        )
    }
}

// ============================================================================
// WAVE 8.2: "FORGOT TO CLOCK OUT" 9.5-HOUR SMART GUARDRAIL & 1-TAP BACKDATE
// ============================================================================

@Composable
fun ForgotClockOutGuardrailBanner(
    state: GeistUiState,
    viewModel: GeistViewModel,
    nowEpochMs: Long,
) {
    val activeEntry = remember(state.timeEntries) { state.timeEntries.firstOrNull { it.isActive } }
    val snoozedId = state.settings["snoozedClockGuardrailEntryId"]
    val alert = remember(activeEntry, state.shifts, snoozedId, nowEpochMs / 15_000L) {
        ForgotClockOutGuardrailEngine.evaluate(
            activeEntry = activeEntry,
            shifts = state.shifts,
            snoozedEntryId = snoozedId,
            nowEpochMs = nowEpochMs,
        )
    } ?: return

    val clinicName = state.clinics.firstOrNull { it.id == alert.entry.clinicId }?.name
        ?: if (alert.entry.clinicId == "admin") "Admin / Training" else alert.entry.clinicId
    var customEnd24 by remember(alert.entry.id, alert.suggestedEndTime24) {
        mutableStateOf(alert.suggestedEndTime24)
    }
    var customBreakMin by remember(alert.entry.id, alert.suggestedBreakMinutes) {
        mutableIntStateOf(alert.suggestedBreakMinutes)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF451A03),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = Gold400,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "9.5h+ Shift Guardrail · Forgot to Clock Out?",
                            style = MaterialTheme.typography.titleSmall,
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "$clinicName (${alert.entry.dateIso}) has been running ${String.format(Locale.US, "%.1f", alert.elapsedWallHours)} hrs since ${CommuteMath.formatTime12h(alert.entry.clockInTime)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFDE68A),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimePickerPill(
                    label = "Actual End Time",
                    time24 = customEnd24,
                    onTimeSelected = { customEnd24 = it },
                    modifier = Modifier.weight(1.1f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(0.9f),
                ) {
                    listOf(0, 30).forEach { bm ->
                        FilterChip(
                            selected = customBreakMin == bm,
                            onClick = { customBreakMin = bm },
                            label = { Text(if (bm == 0) "No Brk" else "30m Brk") },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        viewModel.backdateActiveClockOut(
                            entryId = alert.entry.id,
                            endTime24 = customEnd24,
                            breakMinutes = customBreakMin,
                            alsoApplyClinicMileage = alert.entry.clinicId != "admin",
                        )
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Gold500,
                        contentColor = Color(0xFF14221B),
                    ),
                    modifier = Modifier.weight(1.35f),
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Backdate Out ${CommuteMath.formatTime12h(customEnd24)}",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                OutlinedButton(
                    onClick = { viewModel.snoozeForgotClockOutAlert(alert.entry.id) },
                    shape = CircleShape,
                    modifier = Modifier.weight(0.85f),
                ) {
                    Text(
                        text = "Keep Running",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

// ============================================================================
// WAVE 8.3: PAYSTUB & EXPENSE CHECK RECONCILER ("EXPECTED VS. DEPOSITED")
// ============================================================================

@Composable
fun PaystubExpectedVsDepositedCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val periods = remember(state.timeEntries, state.shifts, state.settings) {
        BiweeklyPayAuditEngine.evaluateCurrentAndPreviousPeriod(
            timeEntries = state.timeEntries,
            shifts = state.shifts,
            settings = state.settings,
        )
    }
    if (periods.isEmpty()) return

    var selectedIndex by remember { mutableIntStateOf(0) }
    val activePeriod = periods.getOrElse(selectedIndex) { periods.first() }
    val depositsMap = remember(state.settings["paystubDepositsJson"]) {
        PaystubReconcilerEngine.parseDeposits(state.settings["paystubDepositsJson"])
    }
    val recon = remember(activePeriod, depositsMap) {
        PaystubReconcilerEngine.reconcile(activePeriod, depositsMap)
    }

    var wagesInput by remember(activePeriod.periodKey, recon.deposit) {
        mutableStateOf(
            if (recon.deposit?.wagesEntered == true) {
                String.format(Locale.US, "%.2f", recon.deposit.wagesDepositedUsd)
            } else ""
        )
    }
    var mileageInput by remember(activePeriod.periodKey, recon.deposit) {
        mutableStateOf(
            if (recon.deposit?.mileageEntered == true) {
                String.format(Locale.US, "%.2f", recon.deposit.mileageDepositedUsd)
            } else ""
        )
    }
    var noteInput by remember(activePeriod.periodKey, recon.deposit) {
        mutableStateOf(recon.deposit?.note.orEmpty())
    }

    val badgeLabel = when (recon.mileageStatus) {
        "MATCHED" -> "Mileage Matched ✓"
        "UNDERPAID" -> "Short ${CommuteMath.formatUsd(-recon.mileageVarianceUsd)}"
        "OVER" -> "+${CommuteMath.formatUsd(recon.mileageVarianceUsd)}"
        else -> "Compare Paystub"
    }

    CollapsibleBentoCard(
        title = "Paystub & Mileage Check Reconciler",
        subtitle = "Expected @ \$21.96/hr & \$0.76/mi vs. actual bank deposit",
        icon = Icons.Default.CheckCircle,
        badgeText = badgeLabel,
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = periods.mapIndexed { idx, p -> idx.toString() to p.periodLabel },
            selected = selectedIndex.toString(),
            onSelect = { selectedIndex = it.toIntOrNull() ?: 0 },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalListTile(modifier = Modifier.weight(1f)) {
                Text(
                    "EXPECTED GROSS WAGES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    CommuteMath.formatUsd(activePeriod.expectedGrossWagesUsd),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "${activePeriod.regularHours}h reg" +
                        if (activePeriod.overtimeHours > 0) " + ${activePeriod.overtimeHours}h OT" else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            TonalListTile(modifier = Modifier.weight(1f)) {
                Text(
                    "EXPECTED MILEAGE CHECK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    CommuteMath.formatUsd(activePeriod.expectedMileagePayoutUsd),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "${activePeriod.reimbursableMiles} reimb mi",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ModernTextField(
                value = wagesInput,
                onValueChange = { wagesInput = it },
                label = "Paystub Gross (or Net) $",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = mileageInput,
                onValueChange = { mileageInput = it },
                label = "Mileage Check Deposited $",
                modifier = Modifier.weight(1f),
            )
        }

        ModernTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            label = "Reconcile Note (optional, e.g. Concur batch #)",
            modifier = Modifier.fillMaxWidth(),
        )

        if (recon.deposit != null && (recon.deposit.mileageEntered || recon.deposit.wagesEntered)) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = when (recon.mileageStatus) {
                    "UNDERPAID" -> MaterialTheme.colorScheme.errorContainer
                    "MATCHED" -> Color(0x2210B981)
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (recon.deposit.mileageEntered) {
                        val mLine = when (recon.mileageStatus) {
                            "MATCHED" -> "✓ Mileage reimbursement matches expected ${CommuteMath.formatUsd(activePeriod.expectedMileagePayoutUsd)}!"
                            "UNDERPAID" -> "⚠ Mileage deposit is ${CommuteMath.formatUsd(-recon.mileageVarianceUsd)} below expected — check for an unsubmitted travel clinic shift."
                            else -> "Mileage deposit is +${CommuteMath.formatUsd(recon.mileageVarianceUsd)} above this window (may include prior carryover)."
                        }
                        Text(
                            text = mLine,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (recon.deposit.wagesEntered) {
                        val wLine = when (recon.wageStatus) {
                            "MATCHED" -> "✓ Paystub gross matches expected ${CommuteMath.formatUsd(activePeriod.expectedGrossWagesUsd)}!"
                            "WITHHELD_OR_UNDER" -> "Paystub entered is ${CommuteMath.formatUsd(-recon.wageVarianceUsd)} below gross (normal if entering net after taxes/benefits, or verify hours if comparing gross)."
                            else -> "Paystub entered is +${CommuteMath.formatUsd(recon.wageVarianceUsd)} above expected regular/OT hours."
                        }
                        Text(
                            text = wLine,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressivePrimaryButton(
                text = "Save Deposit Audit",
                icon = Icons.Default.Check,
                onClick = {
                    val wVal = wagesInput.trim().replace("$", "").replace(",", "").toDoubleOrNull()
                    val mVal = mileageInput.trim().replace("$", "").replace(",", "").toDoubleOrNull()
                    val nextJson = PaystubReconcilerEngine.saveDeposit(
                        rawJson = state.settings["paystubDepositsJson"],
                        periodKey = activePeriod.periodKey,
                        wagesDepositedUsd = wVal,
                        mileageDepositedUsd = mVal,
                        note = noteInput,
                    )
                    viewModel.saveSetting("paystubDepositsJson", nextJson)
                },
                modifier = Modifier.weight(1.3f),
            )
            if (recon.deposit != null) {
                OutlinedButton(
                    onClick = {
                        wagesInput = ""
                        mileageInput = ""
                        noteInput = ""
                        val cleared = PaystubReconcilerEngine.saveDeposit(
                            rawJson = state.settings["paystubDepositsJson"],
                            periodKey = activePeriod.periodKey,
                            wagesDepositedUsd = null,
                            mileageDepositedUsd = null,
                            note = "",
                        )
                        viewModel.saveSetting("paystubDepositsJson", cleared)
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(0.7f),
                ) {
                    Text("Clear")
                }
            }
        }
    }
}

// ============================================================================
// WAVE 8.4: TODAY VIEW "CLINIC PROVIDER & ROOMING QUICK-CARD"
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayClinicProviderQuickCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val isVaultOwner = com.geist.commandcenter.data.FamilyProfile
        .fromId(state.settings["activeFamilyProfile"])
        .isVaultOwner
    if (!isVaultOwner) return

    val context = LocalContext.current
    val focus = remember(state.clinics, state.shifts, state.timeEntries, state.clinicPlaybooks, state.settings) {
        TodayClinicQuickCardResolver.resolve(
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            playbooks = state.clinicPlaybooks,
            settings = state.settings,
        )
    } ?: return

    var showQuickEdit by remember { mutableStateOf(false) }
    val pb = focus.playbook

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(
                    text = focus.contextBadge,
                    containerColor = Gold500,
                    contentColor = Color(0xFF14221B),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${focus.clinic.name} · Provider & Site Quick-Card",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                val shiftLine = focus.shift?.let {
                    "${formatFriendlyDateLabel(it.dateIso)} · ${CommuteMath.formatTime12h(it.startTime)}–${CommuteMath.formatTime12h(it.endTime)} · Leave ${CommuteMath.formatTime12h(it.leaveBy)}"
                } ?: "${focus.clinic.oneWayMiles} mi from 19508 · ~${focus.clinic.estDriveMinutes}m drive"
                Text(
                    text = shiftLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable {
                            val dest = focus.clinic.address.ifBlank { "Dermatology Partners ${focus.clinic.name}" }
                            val url = "https://www.google.com/maps/dir/?api=1&origin=" +
                                Uri.encode("Birdsboro, PA 19508") +
                                "&destination=" + Uri.encode(dest)
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Map, contentDescription = "Route", modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { showQuickEdit = true },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Playbook", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (pb == null || !pb.hasAnyContent) {
            TonalListTile(onClick = { showQuickEdit = true }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "No site playbook saved for ${focus.clinic.name} yet",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Tap to add Door/Alarm codes, Provider biopsy/Mohs tray prefs, Wi-Fi & parking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusCapsule(text = "+ Add Notes")
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pb.doorCodes.isNotBlank() || pb.wifiInfo.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (pb.doorCodes.isNotBlank()) {
                            TonalListTile(modifier = Modifier.weight(1f)) {
                                Text("DOOR / ALARM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(pb.doorCodes, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (pb.wifiInfo.isNotBlank()) {
                            TonalListTile(modifier = Modifier.weight(1f)) {
                                Text("CLINIC WI-FI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(pb.wifiInfo, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
                if (pb.providerPrefs.isNotBlank()) {
                    TonalListTile {
                        Text("PROVIDER & ROOMING PREFS (GLOVES / TRAYS / MOHS)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(pb.providerPrefs, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (pb.parkingNote.isNotBlank() || pb.notes.isNotBlank()) {
                    TonalListTile {
                        val combined = listOfNotNull(
                            pb.parkingNote.takeIf { it.isNotBlank() }?.let { "Parking: $it" },
                            pb.lunchSpot.takeIf { it.isNotBlank() }?.let { "Lunch: $it" },
                            pb.notes.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        Text(combined, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showQuickEdit) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var doorDraft by remember(pb) { mutableStateOf(pb?.doorCodes.orEmpty()) }
        var wifiDraft by remember(pb) { mutableStateOf(pb?.wifiInfo.orEmpty()) }
        var provDraft by remember(pb) { mutableStateOf(pb?.providerPrefs.orEmpty()) }
        var parkDraft by remember(pb) { mutableStateOf(pb?.parkingNote.orEmpty()) }
        var lunchDraft by remember(pb) { mutableStateOf(pb?.lunchSpot.orEmpty()) }
        var notesDraft by remember(pb) { mutableStateOf(pb?.notes.orEmpty()) }

        ModalBottomSheet(
            onDismissRequest = { showQuickEdit = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${focus.clinic.name} · Site & Provider Playbook",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = doorDraft,
                        onValueChange = { doorDraft = it },
                        label = "Door / Staff / Lockbox Codes",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = wifiDraft,
                        onValueChange = { wifiDraft = it },
                        label = "Wi-Fi / Printer",
                        modifier = Modifier.weight(1f),
                    )
                }
                ModernTextField(
                    value = provDraft,
                    onValueChange = { provDraft = it },
                    label = "Provider Preferences (Glove sizes, Biopsy/Mohs tray, Lidocaine, Suture)",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = parkDraft,
                        onValueChange = { parkDraft = it },
                        label = "Staff Parking",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = lunchDraft,
                        onValueChange = { lunchDraft = it },
                        label = "Nearby Lunch / Coffee",
                        modifier = Modifier.weight(1f),
                    )
                }
                ModernTextField(
                    value = notesDraft,
                    onValueChange = { notesDraft = it },
                    label = "Extra Rooming / Autoclave / Supply Notes",
                    modifier = Modifier.fillMaxWidth(),
                )
                ExpressivePrimaryButton(
                    text = "Save ${focus.clinic.name} Playbook",
                    icon = Icons.Default.Check,
                    onClick = {
                        viewModel.saveClinicPlaybook(
                            clinicId = focus.clinic.id,
                            doorCodes = doorDraft,
                            parkingNote = parkDraft,
                            providerPrefs = provDraft,
                            wifiInfo = wifiDraft,
                            lunchSpot = lunchDraft,
                            notes = notesDraft,
                        )
                        showQuickEdit = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ============================================================================
// WAVE 8.5: "PARTIAL BLUE CARDS WAITING ON SCOUTS" FOLLOW-UP QUEUE (YPT READY)
// ============================================================================

@Composable
fun PartialBlueCardFollowUpQueueCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onJumpToBadge: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val queue = remember(state.scoutProgress, state.meritBadges, state.mbSessions, state.settings) {
        BlueCardFollowUpQueueEngine.buildQueue(
            scoutProgress = state.scoutProgress,
            meritBadges = state.meritBadges,
            mbSessions = state.mbSessions,
            settings = state.settings,
        )
    }
    var filterMode by remember { mutableStateOf("all") } // all | aging
    var editingYptForItem by remember { mutableStateOf<BlueCardFollowUpItem?>(null) }

    val visibleQueue = remember(queue, filterMode) {
        if (filterMode == "aging") queue.filter { it.isAging30Days } else queue
    }
    val agingCount = queue.count { it.isAging30Days }

    fun launchYptCheckIn(item: BlueCardFollowUpItem) {
        if (!item.yptContact.isYptReady) {
            editingYptForItem = item
            return
        }
        val datedReqs = MeritBadgeRequirementCatalog
            .parseAllSignoffs(state.settings["mbReqSignoffsJson"])[item.progress.id]
            .orEmpty()
        val body = YptTwoDeepContactGuard.buildYptMessageBody(
            badge = item.badge,
            progress = item.progress,
            contact = item.yptContact,
            datedReqs = datedReqs,
        )
        val ccEmails = YptTwoDeepContactGuard.buildTwoDeepCcEmails(item.yptContact)
        if (ccEmails.isNotEmpty()) {
            val subject = YptTwoDeepContactGuard.buildYptEmailSubject(item.badge.name, item.progress.scoutName)
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_EMAIL, ccEmails.toTypedArray())
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            runCatching { context.startActivity(intent) }
        } else if (item.yptContact.parentPhone.isNotBlank()) {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(item.yptContact.parentPhone)}")
                putExtra("sms_body", body)
            }
            runCatching { context.startActivity(smsIntent) }
        }
        viewModel.touchScoutFollowUpToday(item.progress)
    }

    CollapsibleBentoCard(
        title = "Partial Blue Cards Follow-Up Queue",
        subtitle = if (queue.isEmpty()) {
            "Active Merit Badge partials appear here with YPT Two-Deep check-ins"
        } else {
            "${queue.size} open partials · ${if (agingCount > 0) "$agingCount waiting 21+ days" else "all checked in recently"}"
        },
        icon = Icons.Default.Badge,
        badgeText = "${queue.size} open",
        initiallyExpanded = queue.isNotEmpty(),
    ) {
        if (queue.isEmpty()) {
            TonalListTile {
                Text(
                    text = "No open partial Blue Cards right now — when you add a Scout under any of your 18 Merit Badges above, their remaining requirements, 12-week / 90-day logs, and 1-tap YPT Two-Deep check-ins queue up automatically here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            SegmentedPillRow(
                options = listOf(
                    "all" to "All Open (${queue.size})",
                    "aging" to "21+ Days Waiting ($agingCount)",
                ),
                selected = filterMode,
                onSelect = { filterMode = it },
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleQueue.forEach { item ->
                    TonalListTile(
                        onClick = { onJumpToBadge?.invoke(item.badge.id) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "${item.progress.scoutName} (${item.progress.troop.ifBlank { "Frontier" }})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    if (item.badge.isEagle) {
                                        StatusCapsule(
                                            text = "Eagle",
                                            containerColor = Gold500.copy(alpha = 0.25f),
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Text(
                                    text = "${item.badge.name} · ${item.completedReqCount}/${item.totalReqCount} reqs" +
                                        if (item.habitWeeksTotal > 0) " · Log ${item.habitWeeksDone}/${item.habitWeeksTotal}w" else "",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = buildString {
                                        append(if (item.daysSinceTouch == 0) "Checked in today" else "${item.daysSinceTouch}d since last touch")
                                        item.nextSessionDateIso?.let { append(" · Next session $it") }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isAging30Days) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            StatusCapsule(
                                text = item.progress.status,
                                containerColor = if (item.isAging30Days) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (item.isAging30Days) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { launchYptCheckIn(item) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Forest800,
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    if (item.yptContact.isYptReady) Icons.Default.Email else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Gold400,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (item.yptContact.isYptReady) "YPT Check-In" else "Set Adult CC (YPT)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.touchScoutFollowUpToday(item.progress) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    "Touched Today",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingYptForItem != null) {
        val target = editingYptForItem!!
        var pName by remember(target) { mutableStateOf(target.yptContact.parentName) }
        var pEmail by remember(target) { mutableStateOf(target.yptContact.parentEmail) }
        var pPhone by remember(target) { mutableStateOf(target.yptContact.parentPhone) }
        var lEmail by remember(target) { mutableStateOf(target.yptContact.leaderEmail) }

        AlertDialog(
            onDismissRequest = { editingYptForItem = null },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    "YPT Two-Deep Contact · ${target.progress.scoutName}",
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Scouting America Youth Protection requires copying a parent/guardian or unit leader on all digital Scout check-ins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModernTextField(value = pName, onValueChange = { pName = it }, label = "Parent / Guardian Name", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = pEmail, onValueChange = { pEmail = it }, label = "Parent Email (CC)", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = lEmail, onValueChange = { lEmail = it }, label = "Scoutmaster / Unit Leader Email (CC)", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = pPhone, onValueChange = { pPhone = it }, label = "Parent SMS Phone (optional)", modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedJson = YptTwoDeepContactGuard.saveContact(
                            rawJson = state.settings["yptTwoDeepJson"],
                            scoutProgressId = target.progress.id,
                            contact = YptTwoDeepContact(pName, pEmail, pPhone, lEmail),
                        )
                        viewModel.saveSetting("yptTwoDeepJson", updatedJson)
                        editingYptForItem = null
                    },
                    shape = CircleShape,
                ) {
                    Text("Save YPT Contact")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingYptForItem = null }) { Text("Cancel") }
            },
        )
    }
}

// ============================================================================
// WAVE 8.6: SCOUTING AMERICA VOLUNTEER TAX-DEDUCTION MILEAGE LEDGER ($0.14/MI)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScoutingVolunteerTaxMileageCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val currentYear = remember { LocalDate.now().year }
    val irsRate = state.settings["scoutingTaxRatePerMile"]?.toDoubleOrNull()
        ?: ScoutingVolunteerTaxMileageEngine.DEFAULT_IRS_CHARITABLE_RATE
    val trips = remember(state.settings["scoutingTaxTripsJson"]) {
        ScoutingVolunteerTaxMileageEngine.parseTrips(state.settings["scoutingTaxTripsJson"])
    }
    val summary = remember(trips, currentYear, irsRate) {
        ScoutingVolunteerTaxMileageEngine.summarizeYear(trips, currentYear, irsRate)
    }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"

    var tripDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var category by remember { mutableStateOf("Roundtable") }
    var purpose by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var milesText by remember { mutableStateOf("") }
    var applyOdometer by remember { mutableStateOf(true) }

    CollapsibleBentoCard(
        title = "Scouting Volunteer Tax Mileage (\$0.14/mi)",
        subtitle = "$currentYear YTD: ${summary.totalVolunteerMiles} mi · ${CommuteMath.formatUsd(summary.totalCharitableDeductionUsd)} IRS charitable log",
        icon = Icons.Default.DirectionsCar,
        badgeText = CommuteMath.formatUsd(summary.totalCharitableDeductionUsd),
        initiallyExpanded = false,
    ) {
        Text(
            text = "Separate from your \$0.76/mi Dermatology Partners work ledger: tracks Hawk Mountain Council / Frontier District volunteer miles at the statutory \$0.14/mi IRS charitable rate.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Quick-Fill Preset Chips from Birdsboro 19508
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ScoutingVolunteerTaxMileageEngine.PRESETS.forEach { preset ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            category = preset.category
                            purpose = preset.label
                            destination = preset.destination
                            milesText = preset.defaultRoundTripMiles.toString()
                        },
                ) {
                    Text(
                        text = "+ ${preset.label} (${preset.defaultRoundTripMiles} mi)",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DatePickerPill(
                label = "Trip Date",
                dateIso = tripDate,
                onDateSelected = { tripDate = it },
                modifier = Modifier.weight(1.1f),
            )
            ModernTextField(
                value = milesText,
                onValueChange = { milesText = it },
                label = "Round-Trip Mi",
                modifier = Modifier.weight(0.9f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ModernTextField(
                value = purpose,
                onValueChange = { purpose = it },
                label = "Volunteer Purpose (e.g. Frontier Roundtable)",
                modifier = Modifier.weight(1.1f),
            )
            ModernTextField(
                value = category,
                onValueChange = { category = it },
                label = "Category",
                modifier = Modifier.weight(0.9f),
            )
        }

        ModernTextField(
            value = destination,
            onValueChange = { destination = it },
            label = "Destination (optional)",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { applyOdometer = !applyOdometer },
        ) {
            Checkbox(checked = applyOdometer, onCheckedChange = { applyOdometer = it })
            Text(
                "Also add driven miles to Kia Soul odometer",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressivePrimaryButton(
                text = "Log Volunteer Trip",
                icon = Icons.Default.Add,
                onClick = {
                    val mi = milesText.trim().toDoubleOrNull() ?: 0.0
                    if (mi > 0.0 && purpose.isNotBlank()) {
                        viewModel.logScoutingTaxTrip(
                            dateIso = tripDate,
                            purpose = purpose,
                            category = category,
                            destination = destination,
                            roundTripMiles = mi,
                            vehicleId = activeVehicleId,
                            applyToOdometer = applyOdometer,
                            notes = "",
                        )
                        purpose = ""
                        destination = ""
                        milesText = ""
                    }
                },
                modifier = Modifier.weight(1.25f),
            )

            if (trips.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        val csv = ScoutingVolunteerTaxMileageEngine.buildTaxCsv(trips, currentYear, irsRate)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Scouting Tax Mileage CSV", csv))
                        Toast.makeText(context, "Copied $currentYear Scouting Tax CSV to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(0.75f),
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Tax CSV", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (trips.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                trips.take(12).forEach { trip ->
                    val usd = Math.round(trip.roundTripMiles * irsRate * 100.0) / 100.0
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${trip.purpose} (${trip.category})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${formatFriendlyDateLabel(trip.dateIso)} · ${trip.roundTripMiles} mi · ${CommuteMath.formatUsd(usd)}" +
                                        if (trip.odometerApplied) " · Kia Odo ✓" else "",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.deleteScoutingTaxTrip(trip.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete volunteer trip", modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
