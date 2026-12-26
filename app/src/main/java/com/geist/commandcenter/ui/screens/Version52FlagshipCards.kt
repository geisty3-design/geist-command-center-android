package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SportsFootball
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.BicyflScoreboardAndSchedulePasteEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DrivingExpenseEntry
import com.geist.commandcenter.data.DrivingFuelTollAndCorridorEngine
import com.geist.commandcenter.data.FloatShiftWorthItEngine
import com.geist.commandcenter.data.ReimbursementLedgerEngine
import com.geist.commandcenter.data.ScoutingYptMessageAndLoadoutEngine
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.WeekLockInWizardEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyPlainText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

private fun shareSmsOrText(context: Context, body: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }
}

// ============================================================================
// 1. TODAY SECTION: 60-SECOND SUNDAY NIGHT "WEEK LOCK-IN" WIZARD CARD
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SundayWeekLockInWizardCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val isSundayOrSaturday = remember {
        val dow = LocalDate.now().dayOfWeek
        dow == DayOfWeek.SUNDAY || dow == DayOfWeek.SATURDAY
    }
    var stepIdx by remember { mutableIntStateOf(0) }
    var weekOffset by remember { mutableIntStateOf(0) }
    val draftOverrides = remember { mutableStateMapOf<String, String>() }
    val baseMonday = remember(weekOffset) {
        WeekLockInWizardEngine.nextMondayForLockIn(LocalDate.now()).plusWeeks(weekOffset.toLong())
    }

    val hourlyRate = state.settings["hourlyWageRate"]?.toDoubleOrNull() ?: 21.96
    val mileRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deductMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    val summary = remember(
        baseMonday,
        state.shifts,
        state.clinics,
        state.mbSessions,
        state.familyItems,
        draftOverrides.toMap(),
        hourlyRate,
        mileRate,
        deductMiles,
    ) {
        WeekLockInWizardEngine.buildSummary(
            mondayDate = baseMonday,
            shifts = state.shifts,
            clinics = state.clinics,
            mbSessions = state.mbSessions,
            familyItems = state.familyItems,
            draftOverrides = draftOverrides.toMap(),
            hourlyRate = hourlyRate,
            mileRate = mileRate,
            deductionMiles = deductMiles,
        )
    }

    val quickClinics = remember(state.clinics) {
        val favIds = listOf(
            "exeter", "wyomissing", "pottstown", "douglassville", "west-lawn",
            "kutztown", "lancaster", "macungie", "schnecksville", "lewisburg", "hanover",
        )
        val map = state.clinics.associateBy { it.id }
        favIds.mapNotNull { map[it] }
    }

    var activePaintClinicId by remember { mutableStateOf("exeter") }

    CollapsibleBentoCard(
        title = "60-Second Sunday Week Lock-In",
        badgeText = "${summary.scheduledWorkDays}d Work · ${CommuteMath.formatUsd(summary.estimatedReimbUsd)} Reimb",
        initiallyExpanded = isSundayOrSaturday,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Week of ${summary.weekStartIso} -> ${summary.weekEndIso}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            weekOffset -= 1
                            draftOverrides.clear()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = CircleShape,
                    ) {
                        Text("← Prev", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            weekOffset += 1
                            draftOverrides.clear()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = CircleShape,
                    ) {
                        Text("Next →", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            SegmentedPillRow(
                options = listOf(
                    "0" to "1. Clinics",
                    "1" to "2. Badges",
                    "2" to "3. Carpool",
                    "3" to "4. Send Plan",
                ),
                selected = stepIdx.toString(),
                onSelect = { stepIdx = it.toIntOrNull() ?: 0 },
            )

            when (stepIdx) {
                0 -> {
                    Text(
                        text = "Tap a clinic brush below, then tap Monday–Friday to paint or clear shifts:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = activePaintClinicId == "off",
                            onClick = { activePaintClinicId = "off" },
                            label = { Text("Off-Day") },
                        )
                        quickClinics.forEach { c ->
                            FilterChip(
                                selected = activePaintClinicId == c.id,
                                onClick = { activePaintClinicId = c.id },
                                label = { Text(c.name) },
                            )
                        }
                    }

                    summary.days.take(6).forEach { dp ->
                        TonalListTile {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        draftOverrides[dp.dateIso] = activePaintClinicId
                                    },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${dp.dayShort} (${dp.dateIso.takeLast(5)}) · ${dp.assignedClinicName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (dp.assignedClinicId.isNotBlank()) {
                                            "Leave 19508 ${dp.leaveBy12h} · ${String.format(Locale.US, "%.1f", dp.roundTripMiles)} mi RT"
                                        } else {
                                            "Automatic Driving & Family Mode"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "Tap to Paint",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Est: ${CommuteMath.formatUsd(summary.estimatedGrossWagesUsd)} wages + ${CommuteMath.formatUsd(summary.estimatedReimbUsd)} mileage",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Button(
                            onClick = {
                                val toCreate = draftOverrides.filterValues { it != "off" && it.isNotBlank() }
                                val toRemoveDates = draftOverrides.filterValues { it == "off" }.keys
                                toRemoveDates.forEach { dIso ->
                                    state.shifts.filter { it.dateIso == dIso }.forEach { sh ->
                                        viewModel.deleteShift(sh.id)
                                    }
                                }
                                if (toCreate.isNotEmpty()) {
                                    viewModel.batchLogWeekShifts(
                                        dateToClinicId = toCreate,
                                        startTime = "08:00",
                                        endTime = "16:30",
                                        bufferMinutes = 15,
                                        vehicleId = state.settings["activeVehicleId"] ?: "kia-2023",
                                    )
                                }
                                draftOverrides.clear()
                                stepIdx = 1
                                Toast.makeText(context, "Locked in week clinic rotation!", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Shifts & Next")
                        }
                    }
                }

                1 -> {
                    val partialCount = state.scoutProgress.count { it.status != "Completed" }
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Open Mon / Tue / Sat Merit Badge Slots (${summary.openMbSlotDates.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = if (summary.openMbSlotDates.isEmpty()) {
                                    "All Mon/Tue/Sat counseling days already have sessions booked!"
                                } else {
                                    "Available: ${summary.openMbSlotDates.joinToString(" · ")}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "$partialCount active/partial Scouts in your 18-Badge queue · Wed Roundtable, Thu Scouts Night, Fri Rest & Sun Family locked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = { stepIdx = 2 },
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Next: Dual-Kia Carpool →")
                    }
                }

                2 -> {
                    if (summary.overlapWarnings.isEmpty()) {
                        TonalListTile {
                            Text(
                                text = "✓ Zero carpool collisions detected this week across Work, Aubree, Chase & BICYFL.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        summary.overlapWarnings.forEach { warn ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Text(
                                    text = "⚠️ $warn",
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    summary.days.forEach { dp ->
                        if (dp.assignedClinicId.isNotBlank() || dp.familyEventTitles.isNotEmpty()) {
                            TonalListTile {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${dp.dayShort} (${dp.dateIso.takeLast(5)})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = dp.suggestedKiaLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { stepIdx = 3 },
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Next: Send to Alyssa →")
                    }
                }

                else -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = summary.coCaptainSmsDraft,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                shareSmsOrText(context, summary.coCaptainSmsDraft, "Send Week Game Plan to Alyssa")
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share to Alyssa's iPhone")
                        }
                        OutlinedButton(
                            onClick = { copyPlainText(context, "Week Game Plan", summary.coCaptainSmsDraft) },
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
}

// ============================================================================
// 2. WORK SECTION: FLOAT SHIFT "WORTH IT?" SWAP CALCULATOR CARD
// ============================================================================

@Composable
fun FloatShiftWorthItCalculatorCard(
    state: GeistUiState,
    defaultClinicId: String = "lancaster",
) {
    val context = LocalContext.current
    var pickedClinicId by remember(defaultClinicId) {
        mutableStateOf(
            if (defaultClinicId == "exeter" && state.clinics.any { it.id == "lancaster" }) "lancaster"
            else defaultClinicId
        )
    }
    var hoursText by remember { mutableStateOf("8.5") }
    var gasPriceText by remember { mutableStateOf(state.settings["kiaGasPriceUsd"] ?: "3.35") }
    var mpgText by remember { mutableStateOf(state.settings["kia2023AvgMpg"] ?: "31.0") }
    var tollsText by remember { mutableStateOf("0.00") }
    var includeWeekHoursForOt by remember { mutableStateOf(true) }

    val weekWorkedHours = remember(state.timeEntries) {
        val today = LocalDate.now()
        val mon = TimeClockMath.mondayOfWeek(today)
        val sun = mon.plusDays(6)
        val nowMs = System.currentTimeMillis()
        val secs = state.timeEntries
            .filter { e ->
                val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                !d.isBefore(mon) && !d.isAfter(sun)
            }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
        TimeClockMath.decimalHours(secs)
    }

    val clinic = state.clinics.firstOrNull { it.id == pickedClinicId } ?: state.clinics.firstOrNull()
    val hourlyRate = state.settings["hourlyWageRate"]?.toDoubleOrNull() ?: 21.96
    val mileRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deductMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    val eval = remember(
        clinic,
        hoursText,
        gasPriceText,
        mpgText,
        tollsText,
        includeWeekHoursForOt,
        weekWorkedHours,
        hourlyRate,
        mileRate,
        deductMiles,
    ) {
        clinic?.let { c ->
            FloatShiftWorthItEngine.evaluateShift(
                clinic = c,
                shiftHours = hoursText.toDoubleOrNull() ?: 8.5,
                existingWeekWorkedHours = if (includeWeekHoursForOt) weekWorkedHours else 0.0,
                hourlyRate = hourlyRate,
                mileRate = mileRate,
                deductionMiles = deductMiles,
                kiaMpg = mpgText.toDoubleOrNull() ?: 31.0,
                gasPricePerGallon = gasPriceText.toDoubleOrNull() ?: 3.35,
                roundTripTollsUsd = tollsText.toDoubleOrNull() ?: 0.0,
            )
        }
    }

    CollapsibleBentoCard(
        title = "Float Shift \"Worth It?\" Swap Calculator",
        badgeText = eval?.let { "${CommuteMath.formatUsd(it.effectiveHourlyWithDriveUsd)}/hr eff" } ?: "51 Clinics",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Pick any of the 51 Dermatology Partners offices before accepting a float or shift swap to see exact pay + tax-free mileage minus 2023 Kia Soul gas & drive time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.clinics.forEach { c ->
                    FilterChip(
                        selected = pickedClinicId == c.id,
                        onClick = { pickedClinicId = c.id },
                        label = { Text("${c.name} (${String.format(Locale.US, "%.0f", c.oneWayMiles * 2)}m)") },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it },
                    label = "Shift Hrs",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = gasPriceText,
                    onValueChange = { gasPriceText = it },
                    label = "Gas $/gal",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = tollsText,
                    onValueChange = { tollsText = it },
                    label = "RT Tolls $",
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { includeWeekHoursForOt = !includeWeekHoursForOt },
            ) {
                Checkbox(
                    checked = includeWeekHoursForOt,
                    onCheckedChange = { includeWeekHoursForOt = it },
                )
                Text(
                    text = "Factor in this week's logged hours (${String.format(Locale.US, "%.1f", weekWorkedHours)}h) for 1.5x OT ($32.94/hr)",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (eval != null) {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${eval.clinicName} · ${eval.verdictBadge}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Gold400,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${CommuteMath.formatUsd(eval.effectiveHourlyWithDriveUsd)}/hr door-to-door",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }

                        Text(
                            text = "Total Net Payout (after gas/tolls): ${CommuteMath.formatUsd(eval.totalTakeHomeBeforeWageTaxUsd)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )

                        Text(
                            text = "Wages: ${CommuteMath.formatUsd(eval.grossWageUsd)} (${String.format(Locale.US, "%.1f", eval.regularHours)}h reg${if (eval.overtimeHours > 0.0) " + ${String.format(Locale.US, "%.1f", eval.overtimeHours)}h OT" else ""}) · Tax-Free Mileage: ${CommuteMath.formatUsd(eval.taxFreeMileageUsd)} · Est Kia Gas/Tolls: -${CommuteMath.formatUsd(eval.estimatedFuelCostUsd + eval.estimatedTollsUsd)} · Net Mileage Surplus: ${CommuteMath.formatUsd(eval.netMileageProfitUsd)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E6DC),
                        )

                        Text(
                            text = eval.verdictSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold500,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        copyPlainText(
                            context,
                            "Float Shift Quote",
                            "${eval.clinicName} (${eval.shiftHours}h): ${CommuteMath.formatUsd(eval.totalTakeHomeBeforeWageTaxUsd)} after gas (${CommuteMath.formatUsd(eval.effectiveHourlyWithDriveUsd)}/hr incl. ${String.format(Locale.US, "%.1f", eval.roundTripDriveHours)}h RT drive)",
                        )
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Shift Payout Breakdown")
                }
            }
        }
    }
}

// ============================================================================
// 3. DRIVING SECTION: PA TURNPIKE / FUEL PROFIT LEDGER & CORRIDOR WEATHER STRIP
// ============================================================================

@Composable
fun PaTurnpikeFuelProfitAndCorridorCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val weatherReport by viewModel.weatherReport.collectAsState()
    val entries = remember(state.settings[DrivingFuelTollAndCorridorEngine.SETTINGS_KEY_FUEL_TOLLS]) {
        DrivingFuelTollAndCorridorEngine.parseEntries(
            state.settings[DrivingFuelTollAndCorridorEngine.SETTINGS_KEY_FUEL_TOLLS]
        )
    }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"

    val allTimeReimb = remember(state.shifts, state.settings) {
        ReimbursementLedgerEngine.summarizeScope(shifts = state.shifts, settings = state.settings)
    }

    val profitSummary = remember(entries, allTimeReimb) {
        DrivingFuelTollAndCorridorEngine.summarizeProfit(
            entries = entries,
            totalReimbursementEarnedUsd = allTimeReimb.totalPayoutUsd,
            totalCarMilesLogged = allTimeReimb.totalActualCarMiles,
        )
    }

    val advisories = remember(weatherReport) {
        val hw = weatherReport?.homeWeather
        val precipPct = if ((weatherReport?.recommendedExtraBufferMinutes ?: 0) >= 10) 65 else 15
        DrivingFuelTollAndCorridorEngine.evaluateBirdsboroCorridors(
            tempFahrenheit = hw?.tempFahrenheit?.toDouble(),
            precipProbabilityPct = precipPct,
            weatherLabel = hw?.conditionLabel,
        )
    }

    var entryKind by remember { mutableStateOf("fuel") } // fuel | toll
    var stationOrCorridor by remember { mutableStateOf("Sheetz Birdsboro 422") }
    var amountText by remember { mutableStateOf("") }
    var gallonsText by remember { mutableStateOf("") }

    CollapsibleBentoCard(
        title = "PA Turnpike, Fuel Profit & 19508 Corridors",
        badgeText = "${CommuteMath.formatUsd(profitSummary.netTaxFreeSurplusUsd)} Net",
        initiallyExpanded = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Part A: Birdsboro 19508 PA Corridor Weather Advisory Strip
            Text(
                text = "Birdsboro (19508) Corridor Road Conditions",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            advisories.forEach { adv ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = adv.corridorName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = adv.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (adv.extraBufferMinutes > 0) Forest800 else MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = adv.statusBadge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (adv.extraBufferMinutes > 0) Gold400 else MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Part B: Reimbursement vs Actual Gas & PA Turnpike Profit Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Forest800,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "TAX-FREE MILEAGE VS. ACTUAL KIA GAS & E-ZPASS",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Net Surplus Pocketed: ${CommuteMath.formatUsd(profitSummary.netTaxFreeSurplusUsd)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Earned: ${CommuteMath.formatUsd(profitSummary.totalReimbursementEarnedUsd)} · Gas: ${CommuteMath.formatUsd(profitSummary.totalFuelUsd)} (${String.format(Locale.US, "%.1f", profitSummary.totalGallons)} gal) · E-ZPass Tolls: ${CommuteMath.formatUsd(profitSummary.totalTollsUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                    )
                }
            }

            SegmentedPillRow(
                options = listOf(
                    "fuel" to "⛽ Gas Fill-Up",
                    "toll" to "🛣️ PA Turnpike / E-ZPass",
                ),
                selected = entryKind,
                onSelect = {
                    entryKind = it
                    stationOrCorridor = if (it == "toll") {
                        DrivingFuelTollAndCorridorEngine.PA_CORRIDOR_PRESETS.first()
                    } else {
                        "Sheetz Birdsboro 422"
                    }
                },
            )

            if (entryKind == "toll") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DrivingFuelTollAndCorridorEngine.PA_CORRIDOR_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = stationOrCorridor == preset,
                            onClick = { stationOrCorridor = preset },
                            label = { Text(preset, maxLines = 1) },
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = stationOrCorridor,
                    onValueChange = { stationOrCorridor = it },
                    label = if (entryKind == "toll") "Interchange / Corridor" else "Station",
                    modifier = Modifier.weight(1.4f),
                )
                ModernTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Amount $",
                    modifier = Modifier.weight(0.9f),
                )
                if (entryKind == "fuel") {
                    ModernTextField(
                        value = gallonsText,
                        onValueChange = { gallonsText = it },
                        label = "Gallons",
                        modifier = Modifier.weight(0.9f),
                    )
                }
            }

            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: return@Button
                    if (amt <= 0.0) return@Button
                    val created = DrivingExpenseEntry(
                        id = UUID.randomUUID().toString(),
                        dateIso = LocalDate.now().toString(),
                        vehicleId = activeVehicleId,
                        kind = entryKind,
                        corridorOrStation = stationOrCorridor.ifBlank { if (entryKind == "toll") "PA Turnpike" else "Fuel Fill-Up" },
                        amountUsd = amt,
                        gallons = if (entryKind == "fuel") (gallonsText.toDoubleOrNull() ?: 0.0) else 0.0,
                    )
                    val encoded = DrivingFuelTollAndCorridorEngine.encodeEntries(listOf(created) + entries)
                    viewModel.saveSetting(DrivingFuelTollAndCorridorEngine.SETTINGS_KEY_FUEL_TOLLS, encoded)
                    amountText = ""
                    gallonsText = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (entryKind == "toll") "Log PA Turnpike Toll" else "Log Kia Gas Fill-Up")
            }

            entries.take(5).forEach { e ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val kiaShort = if (e.vehicleId.contains("2016")) "2016 Soul" else "2023 Soul"
                            Text(
                                text = "${if (e.kind == "toll") "🛣️" else "⛽"} ${e.corridorOrStation} · ${CommuteMath.formatUsd(e.amountUsd)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${e.dateIso} · $kiaShort${if (e.gallons > 0.0) " · ${String.format(Locale.US, "%.2f", e.gallons)} gal" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = entries.filterNot { it.id == e.id }
                                viewModel.saveSetting(
                                    DrivingFuelTollAndCorridorEngine.SETTINGS_KEY_FUEL_TOLLS,
                                    DrivingFuelTollAndCorridorEngine.encodeEntries(next),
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
    }
}

// ============================================================================
// 4A. SCOUTING (18 BADGES): YPT-SAFE 2-DEEP PREREQUISITE MESSAGE BUILDER CARD
// ============================================================================

@Composable
fun YptSafePrerequisiteMessageCard(
    state: GeistUiState,
) {
    val context = LocalContext.current
    var selectedBadgeId by remember(state.meritBadges) {
        mutableStateOf(state.meritBadges.firstOrNull()?.id.orEmpty())
    }
    var scoutName by remember { mutableStateOf("") }
    var troopLabel by remember { mutableStateOf("Troop ") }
    var parentOrLeaderName by remember { mutableStateOf("") }
    var parentEmail by remember { mutableStateOf("") }
    var formatPref by remember { mutableStateOf("In-Person or Virtual") }

    val badge = state.meritBadges.firstOrNull { it.id == selectedBadgeId } ?: state.meritBadges.firstOrNull()
    val draft = remember(badge, scoutName, troopLabel, parentOrLeaderName, formatPref) {
        badge?.let {
            ScoutingYptMessageAndLoadoutEngine.buildTwoDeepPrerequisiteMessage(
                badge = it,
                scoutName = scoutName,
                troopLabel = troopLabel,
                parentOrLeaderName = parentOrLeaderName,
                preferredFormat = formatPref,
            )
        }
    }

    CollapsibleBentoCard(
        title = "YPT 2-Deep Parent & Scout Prereq Message Builder",
        badgeText = "No 1-on-1 Safe",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Generates a Scouting America Youth Protection (2-deep) compliant prerequisite & Blue Card brief addressed jointly to the Scout + Parent/Unit Leader with your next open Mon / Tue / Sat dates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.meritBadges.forEach { b ->
                    FilterChip(
                        selected = badge?.id == b.id,
                        onClick = { selectedBadgeId = b.id },
                        label = { Text(b.name) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = scoutName,
                    onValueChange = { scoutName = it },
                    label = "Scout First Name",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = troopLabel,
                    onValueChange = { troopLabel = it },
                    label = "Troop #",
                    modifier = Modifier.weight(0.9f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = parentOrLeaderName,
                    onValueChange = { parentOrLeaderName = it },
                    label = "Parent / Leader Name (Required 2-Deep)",
                    modifier = Modifier.weight(1.1f),
                )
                ModernTextField(
                    value = parentEmail,
                    onValueChange = { parentEmail = it },
                    label = "Parent/Leader Email (CC)",
                    modifier = Modifier.weight(1f),
                )
            }

            if (draft != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "🛡️ ${draft.yptComplianceNotice}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Text(
                        text = draft.messageBody,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:")
                                if (parentEmail.isNotBlank()) {
                                    putExtra(Intent.EXTRA_EMAIL, arrayOf(parentEmail.trim()))
                                }
                                putExtra(Intent.EXTRA_SUBJECT, draft.subjectLine)
                                putExtra(Intent.EXTRA_TEXT, draft.messageBody)
                            }
                            runCatching { context.startActivity(mailIntent) }
                                .onFailure { shareSmsOrText(context, "${draft.subjectLine}\n\n${draft.messageBody}", "Send YPT 2-Deep Prerequisite Brief") }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Email / Group Text")
                    }
                    OutlinedButton(
                        onClick = { copyPlainText(context, "YPT Prerequisite Message", "${draft.subjectLine}\n\n${draft.messageBody}") },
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
// 4B. SCOUTING (KIDS' SCOUTING): REUSABLE CAMPOUT FAMILY PACKING LOADOUTS CARD
// ============================================================================

@Composable
fun CampoutFamilyPackingLoadoutCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    var loadoutId by remember { mutableStateOf(ScoutingYptMessageAndLoadoutEngine.LOADOUT_TEMPLATES.first().id) }
    val rawPipe = state.settings[ScoutingYptMessageAndLoadoutEngine.SETTINGS_KEY_PACKING]
    val checkedSet = remember(rawPipe) {
        ScoutingYptMessageAndLoadoutEngine.parseCheckedKeys(rawPipe)
    }
    val template = ScoutingYptMessageAndLoadoutEngine.LOADOUT_TEMPLATES.firstOrNull { it.id == loadoutId }
        ?: ScoutingYptMessageAndLoadoutEngine.LOADOUT_TEMPLATES.first()

    val people = listOf("chad" to "You", "aubree" to "Aubree", "chase" to "Chase")
    val totalBoxes = template.gearItems.size * people.size
    val checkedCount = remember(checkedSet, template.id) {
        var count = 0
        template.gearItems.indices.forEach { idx ->
            people.forEach { (pKey, _) ->
                if (checkedSet.contains(ScoutingYptMessageAndLoadoutEngine.checkKey(template.id, pKey, idx))) {
                    count += 1
                }
            }
        }
        count
    }

    CollapsibleBentoCard(
        title = "Campout & Court of Honor Packing Loadouts",
        badgeText = "$checkedCount/$totalBoxes Packed",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScoutingYptMessageAndLoadoutEngine.LOADOUT_TEMPLATES.forEach { t ->
                    FilterChip(
                        selected = loadoutId == t.id,
                        onClick = { loadoutId = t.id },
                        label = { Text(t.title) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = template.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = {
                        val cleared = ScoutingYptMessageAndLoadoutEngine.clearLoadout(rawPipe, template.id)
                        viewModel.saveSetting(ScoutingYptMessageAndLoadoutEngine.SETTINGS_KEY_PACKING, cleared)
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("Reset Trip", style = MaterialTheme.typography.labelSmall)
                }
            }

            template.gearItems.forEachIndexed { idx, gearLabel ->
                TonalListTile {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = gearLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            people.forEach { (pKey, pLabel) ->
                                val key = ScoutingYptMessageAndLoadoutEngine.checkKey(template.id, pKey, idx)
                                val isDone = checkedSet.contains(key)
                                FilterChip(
                                    selected = isDone,
                                    onClick = {
                                        val next = ScoutingYptMessageAndLoadoutEngine.toggleCheckedKey(rawPipe, key)
                                        viewModel.saveSetting(ScoutingYptMessageAndLoadoutEngine.SETTINGS_KEY_PACKING, next)
                                    },
                                    label = { Text(if (isDone) "✓ $pLabel" else pLabel) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5A. FAMILY (SPORTS & CARPOOL): LIVE BICYFL SIDELINE SCOREBOARD CONSOLE CARD
// ============================================================================

@Composable
fun BicyflSidelineScoreboardConsoleCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawGame = state.settings[BicyflScoreboardAndSchedulePasteEngine.SETTINGS_KEY_BICYFL_GAME]
    val game = remember(rawGame) { BicyflScoreboardAndSchedulePasteEngine.parseGame(rawGame) }

    fun persist(next: com.geist.commandcenter.data.BicyflLiveGameState) {
        viewModel.saveSetting(
            BicyflScoreboardAndSchedulePasteEngine.SETTINGS_KEY_BICYFL_GAME,
            BicyflScoreboardAndSchedulePasteEngine.encodeGame(next),
        )
    }

    CollapsibleBentoCard(
        title = "BICYFL Live Sideline Scorekeeper Console",
        badgeText = "${game.homeScore}-${game.awayScore} · ${game.quarterLabel()}",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = game.homeTeam,
                    onValueChange = { persist(game.copy(homeTeam = it)) },
                    label = "Home Team",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = game.awayTeam,
                    onValueChange = { persist(game.copy(awayTeam = it)) },
                    label = "Away Team",
                    modifier = Modifier.weight(1f),
                )
            }

            // Outdoor-Readable Stadium Scoreboard Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Forest800,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(
                                text = game.homeTeam.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelMedium,
                                color = Gold400,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = game.homeScore.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "TO: ${"●".repeat(game.homeTimeouts)}${"○".repeat(3 - game.homeTimeouts)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E6DC),
                                modifier = Modifier.clickable {
                                    val nextTo = if (game.homeTimeouts <= 0) 3 else game.homeTimeouts - 1
                                    persist(game.copy(homeTimeouts = nextTo))
                                },
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = Gold500,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        persist(game.copy(quarterIdx = (game.quarterIdx + 1) % 5))
                                    },
                            ) {
                                Text(
                                    text = game.quarterLabel(),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF0A1A13),
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = game.downAndDistance(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    persist(game.copy(down = if (game.down >= 4) 1 else game.down + 1))
                                },
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(
                                text = game.awayTeam.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelMedium,
                                color = Gold400,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = game.awayScore.toString(),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "TO: ${"●".repeat(game.awayTimeouts)}${"○".repeat(3 - game.awayTimeouts)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E6DC),
                                modifier = Modifier.clickable {
                                    val nextTo = if (game.awayTimeouts <= 0) 3 else game.awayTimeouts - 1
                                    persist(game.copy(awayTimeouts = nextTo))
                                },
                            )
                        }
                    }
                }
            }

            // Home Scoring Pad
            Text(
                text = "${game.homeTeam} Scoring",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple(6, "TD", "+6 TD"),
                    Triple(1, "PAT", "+1 PAT"),
                    Triple(2, "2PT/Saf", "+2 2PT/Saf"),
                    Triple(3, "FG", "+3 FG"),
                    Triple(-1, "Adj", "-1"),
                ).forEach { (pts, tag, btnLabel) ->
                    OutlinedButton(
                        onClick = {
                            persist(BicyflScoreboardAndSchedulePasteEngine.applyScore(game, true, pts, tag))
                        },
                        shape = CircleShape,
                    ) {
                        Text(btnLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Away Scoring Pad
            Text(
                text = "${game.awayTeam} Scoring",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple(6, "TD", "+6 TD"),
                    Triple(1, "PAT", "+1 PAT"),
                    Triple(2, "2PT/Saf", "+2 2PT/Saf"),
                    Triple(3, "FG", "+3 FG"),
                    Triple(-1, "Adj", "-1"),
                ).forEach { (pts, tag, btnLabel) ->
                    OutlinedButton(
                        onClick = {
                            persist(BicyflScoreboardAndSchedulePasteEngine.applyScore(game, false, pts, tag))
                        },
                        shape = CircleShape,
                    ) {
                        Text(btnLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (game.recentPlays.isNotEmpty()) {
                TonalListTile {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Recent Scoring Log", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                        game.recentPlays.take(4).forEach { p ->
                            Text("• $p", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val recap = BicyflScoreboardAndSchedulePasteEngine.buildPostGameSmsRecap(game)
                        shareSmsOrText(context, recap, "Share BICYFL Game Recap")
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.SportsFootball, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Text Game Recap")
                }
                OutlinedButton(
                    onClick = {
                        viewModel.addFamilyItem(
                            lane = "football",
                            title = "BICYFL Final: ${game.homeTeam} ${game.homeScore} - ${game.awayTeam} ${game.awayScore}",
                            subtag = "BICYFL Scorekeeping",
                            dueDateIso = LocalDate.now().toString(),
                            notes = game.recentPlays.take(5).joinToString(" | "),
                        )
                        Toast.makeText(context, "Saved game score to BICYFL lane!", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                ) {
                    Text("Save to BICYFL Lane")
                }
                OutlinedButton(
                    onClick = {
                        persist(
                            game.copy(
                                homeScore = 0,
                                awayScore = 0,
                                quarterIdx = 0,
                                down = 1,
                                yardsToGo = 10,
                                homeTimeouts = 3,
                                awayTimeouts = 3,
                                recentPlays = emptyList(),
                            )
                        )
                    },
                    shape = CircleShape,
                ) {
                    Text("New Game")
                }
            }
        }
    }
}

// ============================================================================
// 5B. FAMILY (SPORTS & CARPOOL): PASTE-ANY-SCHEDULE IMPORTER CARD
// ============================================================================

@Composable
fun PasteAnyScheduleImporterCard(
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    var targetLane by remember { mutableStateOf("aubree") }
    var sportTag by remember { mutableStateOf("Softball") }
    var rawPaste by remember { mutableStateOf("") }

    val parsedRows = remember(rawPaste, sportTag) {
        BicyflScoreboardAndSchedulePasteEngine.parsePastedSchedule(
            rawText = rawPaste,
            defaultSubtag = sportTag,
        )
    }

    CollapsibleBentoCard(
        title = "Paste-Any-Schedule Importer (TeamSnap / Email / Band)",
        badgeText = if (parsedRows.isNotEmpty()) "${parsedRows.size} Ready" else "Bulk Add",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Paste a coaching email, GroupMe message, TeamSnap list, or marching band calendar (e.g., \"5/14 vs Exeter 6:00 PM\" or \"Oct 10 @ Daniel Boone 7pm\") to add the whole season at once.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Triple("aubree", "Aubree · Softball", "Softball"),
                    Triple("aubree", "Aubree · Marching Band", "Marching Band"),
                    Triple("chase", "Chase · Baseball", "Baseball"),
                    Triple("chase", "Chase · Football", "Football"),
                    Triple("football", "BICYFL Scorekeeping", "BICYFL Scorekeeping"),
                    Triple("alyssa", "Alyssa & Family", "Shared Plan"),
                ).forEach { (lane, chipLabel, defaultSub) ->
                    FilterChip(
                        selected = targetLane == lane && sportTag == defaultSub,
                        onClick = {
                            targetLane = lane
                            sportTag = defaultSub
                        },
                        label = { Text(chipLabel) },
                    )
                }
            }

            ModernTextField(
                value = rawPaste,
                onValueChange = { rawPaste = it },
                label = "Paste Schedule Lines Here (one event per line)",
                singleLine = false,
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            if (parsedRows.isNotEmpty()) {
                parsedRows.take(6).forEach { row ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${row.dateIso} · ${row.subtag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (parsedRows.size > 6) {
                    Text(
                        text = "+ ${parsedRows.size - 6} more dated events ready to import",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Button(
                    onClick = {
                        val count = parsedRows.size
                        parsedRows.forEach { r ->
                            viewModel.addFamilyItem(
                                lane = targetLane,
                                title = r.title,
                                subtag = r.subtag,
                                dueDateIso = r.dateIso,
                                notes = r.notes,
                            )
                        }
                        rawPaste = ""
                        Toast.makeText(context, "Imported $count events into Family Hub!", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import All ${parsedRows.size} Events")
                }
            }
        }
    }
}
