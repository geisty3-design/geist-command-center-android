package com.geist.commandcenter.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.FloatShiftCalculator
import com.geist.commandcenter.data.MeritBadgeLessonCatalog
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

// ============================================================================
// 1. SMART FLOAT-SHIFT & SWAP "WHAT-IF" NET PROFIT CALCULATOR SHEET
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatShiftWhatIfModalSheet(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialClinicId: String = "lancaster",
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val today = remember { LocalDate.now() }
    val monday = remember(today) { TimeClockMath.mondayOfWeek(today) }
    val sunday = remember(monday) { monday.plusDays(6) }
    val realWeekHours = remember(state.timeEntries, monday, sunday) {
        val secs = state.timeEntries.filter { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
            !d.isBefore(monday) && !d.isAfter(sunday)
        }.sumOf { TimeClockMath.netWorkedSeconds(it) }
        TimeClockMath.decimalHours(secs)
    }

    var targetClinicId by remember { mutableStateOf(initialClinicId) }
    var compareClinicId by remember { mutableStateOf("exeter") }
    var searchQuery by remember { mutableStateOf("") }
    var shiftDateIso by remember { mutableStateOf(today.plusDays(1).toString()) }
    var shiftHoursText by remember { mutableStateOf("8.0") }
    var weekHoursBeforeText by remember(realWeekHours) {
        mutableStateOf(String.format(Locale.US, "%.1f", realWeekHours))
    }

    val savedRate = (state.settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
        ?: state.settings["hourlyPayRate"]?.toDoubleOrNull()?.takeIf { it > 0.0 })
        ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val savedOtMult = state.settings["overtimeMultiplier"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.5
    val savedMpg = state.settings["kiaSoulMpg"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 31.0
    val savedGas = state.settings["paGasPricePerGal"]?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 3.29

    var rateText by remember(savedRate) { mutableStateOf(String.format(Locale.US, "%.2f", savedRate)) }
    var mpgText by remember(savedMpg) { mutableStateOf(String.format(Locale.US, "%.1f", savedMpg)) }
    var gasText by remember(savedGas) { mutableStateOf(String.format(Locale.US, "%.2f", savedGas)) }

    val deductionMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val reimbRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

    val targetClinic = state.clinics.firstOrNull { it.id == targetClinicId } ?: state.clinics.firstOrNull()
    val compareClinic = state.clinics.firstOrNull { it.id == compareClinicId }

    val matchingClinics = remember(state.clinics, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isBlank()) {
            val quickIds = listOf("lancaster", "lewisburg", "hanover", "macungie", "kutztown", "schnecksville", "exeter", "wyomissing", "pottstown", "douglassville")
            val top = quickIds.mapNotNull { id -> state.clinics.firstOrNull { it.id == id } }
            (top + state.clinics).distinctBy { it.id }
        } else {
            state.clinics.filter {
                it.name.lowercase(Locale.US).contains(q) ||
                    it.state.lowercase(Locale.US).contains(q) ||
                    it.address.lowercase(Locale.US).contains(q)
            }
        }
    }

    val evalTarget = remember(targetClinic, shiftHoursText, weekHoursBeforeText, rateText, mpgText, gasText, deductionMiles, reimbRate) {
        targetClinic?.let {
            FloatShiftCalculator.evaluate(
                clinic = it,
                shiftHours = shiftHoursText.toDoubleOrNull() ?: 8.0,
                currentWeekHours = weekHoursBeforeText.toDoubleOrNull() ?: realWeekHours,
                hourlyRate = rateText.toDoubleOrNull() ?: savedRate,
                otMultiplier = savedOtMult,
                kiaMpg = mpgText.toDoubleOrNull() ?: 31.0,
                gasPricePerGal = gasText.toDoubleOrNull() ?: 3.29,
                deductionMiles = deductionMiles,
                reimbRatePerMile = reimbRate,
            )
        }
    }

    val evalCompare = remember(compareClinic, shiftHoursText, weekHoursBeforeText, rateText, mpgText, gasText, deductionMiles, reimbRate) {
        compareClinic?.let {
            FloatShiftCalculator.evaluate(
                clinic = it,
                shiftHours = shiftHoursText.toDoubleOrNull() ?: 8.0,
                currentWeekHours = weekHoursBeforeText.toDoubleOrNull() ?: realWeekHours,
                hourlyRate = rateText.toDoubleOrNull() ?: savedRate,
                otMultiplier = savedOtMult,
                kiaMpg = mpgText.toDoubleOrNull() ?: 31.0,
                gasPricePerGal = gasText.toDoubleOrNull() ?: 3.29,
                deductionMiles = deductionMiles,
                reimbRatePerMile = reimbRate,
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Calculate, contentDescription = null, tint = Gold500)
                Column {
                    Text(
                        text = "Float-Shift \"What-If\" Profit Calculator",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Net wages + mileage payout minus 2023 Kia Soul gas & drive time from 19508",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ModernTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Filter 51 PA / DE / MD Clinics...",
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                matchingClinics.take(14).forEach { c ->
                    FilterChip(
                        selected = c.id == targetClinic?.id,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            targetClinicId = c.id
                        },
                        label = { Text("${c.name} (${c.state})") },
                    )
                }
            }

            if (evalTarget != null && targetClinic != null) {
                ExpressiveHeroCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EST. NET TAKE-HOME · ${evalTarget.clinicName.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold400,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = CommuteMath.formatUsd(evalTarget.totalNetTakeHomeUsd),
                                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = evalTarget.verdictLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.14f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End,
                            ) {
                                Text("DOOR-TO-DOOR", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.Bold)
                                Text(
                                    "${CommuteMath.formatUsd(evalTarget.effectiveNetPerDoorToDoorHourUsd)}/hr",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    "${evalTarget.totalDoorToDoorHours}h total (${evalTarget.roundTripDriveMinutes}m drive)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.82f),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("GROSS WAGES", style = MaterialTheme.typography.labelSmall, color = Gold400)
                                Text(
                                    CommuteMath.formatUsd(evalTarget.grossWagesUsd),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Reg ${evalTarget.regularHoursAdded}h · OT ${evalTarget.overtimeHoursAdded}h",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.10f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("REIMB - KIA GAS", style = MaterialTheme.typography.labelSmall, color = Gold400)
                                val netCarGain = evalTarget.mileagePayoutUsd - evalTarget.estimatedFuelCostUsd
                                Text(
                                    "${if (netCarGain >= 0) "+" else ""}${CommuteMath.formatUsd(netCarGain)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "${CommuteMath.formatUsd(evalTarget.mileagePayoutUsd)} reimb - ${CommuteMath.formatUsd(evalTarget.estimatedFuelCostUsd)} gas (${evalTarget.estimatedGasGallons} gal)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }

                    // Side-by-Side Shift-Swap Delta vs Local Exeter Baseline
                    if (evalCompare != null && evalCompare.clinicId != evalTarget.clinicId) {
                        val diffUsd = evalTarget.totalNetTakeHomeUsd - evalCompare.totalNetTakeHomeUsd
                        val diffDriveMin = evalTarget.roundTripDriveMinutes - evalCompare.roundTripDriveMinutes
                        Text(
                            text = "Swap vs. ${evalCompare.clinicName}: ${if (diffUsd >= 0) "+" else ""}${CommuteMath.formatUsd(diffUsd)} net take-home (${if (diffDriveMin >= 0) "+" else ""}${diffDriveMin}m RT drive)",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = Gold400,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            BentoCard {
                Text("Shift & 2023 Kia Soul Assumptions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(
                        value = shiftHoursText,
                        onValueChange = { shiftHoursText = it },
                        label = "Shift Hours",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = weekHoursBeforeText,
                        onValueChange = { weekHoursBeforeText = it },
                        label = "Wk Hrs So Far",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = rateText,
                        onValueChange = {
                            rateText = it
                            it.toDoubleOrNull()?.let { r ->
                                viewModel.saveSetting("ccmaHourlyRateUsd", r.toString())
                                viewModel.saveSetting("hourlyPayRate", r.toString())
                            }
                        },
                        label = "Rate ($/hr)",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(
                        value = mpgText,
                        onValueChange = {
                            mpgText = it
                            it.toDoubleOrNull()?.let { m -> viewModel.saveSetting("kiaSoulMpg", m.toString()) }
                        },
                        label = "Kia Soul MPG",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = gasText,
                        onValueChange = {
                            gasText = it
                            it.toDoubleOrNull()?.let { g -> viewModel.saveSetting("paGasPricePerGal", g.toString()) }
                        },
                        label = "PA Gas ($/gal)",
                        modifier = Modifier.weight(1f),
                    )
                }

                Text("Compare Swap Against:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("exeter", "wyomissing", "pottstown", "douglassville", "kutztown", "lancaster").forEach { cid ->
                        val cObj = state.clinics.firstOrNull { it.id == cid } ?: return@forEach
                        FilterChip(
                            selected = compareClinicId == cid,
                            onClick = { compareClinicId = cid },
                            label = { Text(cObj.name) },
                        )
                    }
                }
            }

            if (targetClinic != null && evalTarget != null) {
                BentoCard {
                    DatePickerPill(
                        label = "Accept Float Shift Date",
                        dateIso = shiftDateIso,
                        onDateSelected = { shiftDateIso = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExpressivePrimaryButton(
                        text = "Accept & Log ${targetClinic.name} Shift (${CommuteMath.formatUsd(evalTarget.totalNetTakeHomeUsd)} Net)",
                        icon = Icons.Default.Check,
                        containerColor = Forest800,
                        contentColor = Color.White,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            viewModel.logClinicShift(
                                dateIso = shiftDateIso,
                                clinic = targetClinic,
                                startTime = "08:00",
                                endTime = "16:30",
                                bufferMinutes = 15,
                                vehicleId = state.settings["activeVehicleId"] ?: "kia-2023",
                                applyImmediately = false,
                                notes = "Float coverage (${CommuteMath.formatUsd(evalTarget.totalNetTakeHomeUsd)} est net)",
                            )
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. 18-MERIT-BADGE COUNSELOR LESSON DECK & LIVE SESSION STOPWATCH SHEET
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeritBadgeCounselorDeckModalSheet(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialBadgeId: String = "first-aid",
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedBadgeId by remember { mutableStateOf(initialBadgeId) }
    val selectedBadge = state.meritBadges.firstOrNull { it.id == selectedBadgeId }
        ?: state.meritBadges.firstOrNull()
    val plan = remember(selectedBadge?.id) {
        MeritBadgeLessonCatalog.planFor(selectedBadge?.id ?: "first-aid")
    }

    // Live Counseling Session Timer
    var timerRunning by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            delay(1_000L)
            elapsedSec += 1L
        }
    }

    val coveredChecks = remember { mutableStateMapOf<String, Boolean>() }
    var quickScoutName by remember { mutableStateOf("") }
    var quickSessionNote by remember { mutableStateOf("") }
    var savedBanner by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.MenuBook, contentDescription = null, tint = Gold500)
                Column {
                    Text(
                        text = "Merit Badge Counselor Lesson Deck",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Scouting America icebreakers, scenarios & sign-off checkpoints across your 18 badges",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 18-Badge Horizontal Selector
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.meritBadges.forEach { badge ->
                    FilterChip(
                        selected = badge.id == selectedBadge?.id,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            selectedBadgeId = badge.id
                            savedBanner = ""
                        },
                        label = {
                            Text(if (badge.isEagle) "★ ${badge.name}" else badge.name)
                        },
                    )
                }
            }

            // Counseling Session Stopwatch Hero
            ExpressiveHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = selectedBadge?.name?.uppercase() ?: "COUNSELING SESSION",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = TimeClockMath.formatHhMmSs(elapsedSec),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                timerRunning = !timerRunning
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF0F241A)),
                        ) {
                            Icon(
                                if (timerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (timerRunning) "Pause" else "Start Session", fontWeight = FontWeight.ExtraBold)
                        }
                        if (elapsedSec > 0L) {
                            OutlinedButton(
                                onClick = {
                                    timerRunning = false
                                    elapsedSec = 0L
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Reset", modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                Text(
                    text = "60-SECOND OPENING ICEBREAKER",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = plan.openingIcebreaker,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
            }

            // 3 Interactive Discussion & Practical Scenarios
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Practical Scenarios & Discussion Prompts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusCapsule(text = "${plan.scenarios.size} Cards")
                }

                plan.scenarios.forEachIndexed { idx, scenario ->
                    val checkKey = "${plan.badgeId}_scen_$idx"
                    val checked = coveredChecks[checkKey] == true
                    TonalListTile(
                        containerColor = if (checked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    coveredChecks[checkKey] = !checked
                                },
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { coveredChecks[checkKey] = it },
                            )
                            Text(
                                text = scenario,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            }

            // Counselor Sign-Off Checkpoints
            BentoCard {
                Text("Blue-Card Verification Checkpoints", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                plan.verificationCheckpoints.forEachIndexed { idx, cp ->
                    val cpKey = "${plan.badgeId}_cp_$idx"
                    val checked = coveredChecks[cpKey] == true
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { coveredChecks[cpKey] = !checked },
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { coveredChecks[cpKey] = it })
                        Text(text = cp, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Quick Add Scout Progress Note from Live Counseling Session
            if (selectedBadge != null) {
                BentoCard {
                    Text("Quick-Track Scout from This Session", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    ModernTextField(
                        value = quickScoutName,
                        onValueChange = { quickScoutName = it },
                        label = "Scout Name & Troop (e.g. Liam K. · Troop 595)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = quickSessionNote,
                        onValueChange = { quickSessionNote = it },
                        label = "Session Takeaways / Remaining Prereqs",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExpressivePrimaryButton(
                        text = "Save to ${selectedBadge.name} Scout Tracker",
                        icon = Icons.Default.Add,
                        enabled = quickScoutName.isNotBlank(),
                        containerColor = Forest800,
                        contentColor = Color.White,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            val parts = quickScoutName.split("·", "-", "(")
                            val sName = parts.firstOrNull()?.trim().orEmpty()
                            val sTroop = parts.getOrNull(1)?.replace(")", "")?.trim().orEmpty().ifBlank { "Frontier" }
                            val durNote = if (elapsedSec >= 60L) " (${TimeClockMath.formatHoursMinutes(elapsedSec)} session)" else ""
                            viewModel.addScoutProgress(
                                badgeId = selectedBadge.id,
                                scoutName = sName,
                                troop = sTroop,
                                notes = (quickSessionNote + durNote).trim(),
                            )
                            quickScoutName = ""
                            quickSessionNote = ""
                            savedBanner = "Added Scout progress under ${selectedBadge.name}!"
                        },
                    )
                    if (savedBanner.isNotBlank()) {
                        Text(
                            text = savedBanner,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
