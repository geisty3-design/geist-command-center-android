package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.R
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.SwipeActionTile
import com.geist.commandcenter.ui.components.TimePickerPill
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.VehicleAndMileageCraftCard
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClinicCommuteScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    sectionFilter: String = "work_shifts", // driving | work_shifts | work_pay
) {
    val showDriving = sectionFilter == "driving"
    val showWorkShifts = sectionFilter == "work_shifts"
    val showWorkPay = sectionFilter == "work_pay"
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()
    val syncedGeistKeys = remember(hubState.unifiedEvents) {
        hubState.unifiedEvents.mapNotNull { it.geistSyncKey.takeIf(String::isNotBlank) }.toSet()
    }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val activeVehicle = state.vehicles.find { it.id == activeVehicleId } ?: state.vehicles.firstOrNull()
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    // Reimbursement Policy Settings (Default: -6.9 mi round-trip deduction, $0.76/mi rate)
    val deductionMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val ratePerMile = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

    var reimbScope by remember { mutableStateOf("month") } // month | all
    var showPolicyEditor by remember { mutableStateOf(false) }
    var deductDraft by remember(deductionMiles) { mutableStateOf(deductionMiles.toString()) }
    var rateDraft by remember(ratePerMile) { mutableStateOf(String.format(Locale.US, "%.2f", ratePerMile)) }
    var copiedExpenseReport by remember { mutableStateOf(false) }

    var selectedClinicId by remember { mutableStateOf("exeter") }
    var clinicSearchQuery by remember { mutableStateOf("") }
    var selectedStateFilter by remember { mutableStateOf("ALL") }
    var showFullDirectory by remember { mutableStateOf(false) }
    var showShiftComposer by remember { mutableStateOf(false) }

    var shiftDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("16:30") }
    var bufferText by remember { mutableStateOf("15") }
    var shiftNotes by remember { mutableStateOf("") }
    var applyImmediately by remember { mutableStateOf(false) }

    var odoInput by remember { mutableStateOf("") }
    var showServiceDialog by remember { mutableStateOf(false) }

    val paCount = remember(state.clinics) { state.clinics.count { it.state == "PA" } }
    val deCount = remember(state.clinics) { state.clinics.count { it.state == "DE" } }
    val mdCount = remember(state.clinics) { state.clinics.count { it.state == "MD" } }

    val filteredClinics = remember(state.clinics, selectedStateFilter, clinicSearchQuery) {
        val q = clinicSearchQuery.trim().lowercase(Locale.US)
        state.clinics.filter { c ->
            val matchesState = selectedStateFilter == "ALL" || c.state.equals(selectedStateFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                c.name.lowercase(Locale.US).contains(q) ||
                c.address.lowercase(Locale.US).contains(q) ||
                c.routeNote.lowercase(Locale.US).contains(q) ||
                c.state.lowercase(Locale.US).contains(q)
            matchesState && matchesQuery
        }
    }

    fun openMapsDirections(clinic: ClinicEntity) {
        val dest = clinic.address.ifBlank { "Dermatology Partners ${clinic.name}" }
        val url = "https://www.google.com/maps/dir/?api=1&origin=" +
            Uri.encode("Birdsboro, PA 19508") +
            "&destination=" + Uri.encode(dest)
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val selectedClinic = clinicMap[selectedClinicId] ?: state.clinics.firstOrNull()
    val selectedClinicEligible = CommuteMath.isClinicReimbursable(selectedClinic?.id)
    val bufferMin = bufferText.toIntOrNull() ?: 15
    val previewRt = selectedClinic?.let { CommuteMath.roundTripMiles(it.oneWayMiles) } ?: 0.0
    val previewReimbMi = CommuteMath.reimbursableMiles(previewRt, deductionMiles, selectedClinic?.id)
    val previewReimbUsd = CommuteMath.reimbursementDollars(previewRt, deductionMiles, ratePerMile, selectedClinic?.id)
    val previewLeave = selectedClinic?.let { CommuteMath.computeLeaveBy24(startTime, it.estDriveMinutes, bufferMin) } ?: ""

    // Period filtering for Reimbursement Bento Card (v3.0.0 Forward-Only + Manual Reimbursement Ledger!)
    val currentMonthPrefix = remember { LocalDate.now().toString().take(7) } // YYYY-MM
    val scopeDatePredicate: (String) -> Boolean = remember(reimbScope, currentMonthPrefix) {
        if (reimbScope == "month") {
            { d -> d.startsWith(currentMonthPrefix) }
        } else {
            { true }
        }
    }
    val scopedShifts = remember(state.shifts, scopeDatePredicate) {
        state.shifts.filter { scopeDatePredicate(it.dateIso) }
    }
    val scopedReimbSummary = remember(state.shifts, state.settings, scopeDatePredicate) {
        com.geist.commandcenter.data.ReimbursementLedgerEngine.summarizeScope(
            shifts = state.shifts,
            settings = state.settings,
            datePredicate = scopeDatePredicate,
        )
    }
    val allTimeReimbSummary = remember(state.shifts, state.settings) {
        com.geist.commandcenter.data.ReimbursementLedgerEngine.summarizeScope(
            shifts = state.shifts,
            settings = state.settings,
        )
    }
    val scopedCarMiles = scopedReimbSummary.totalActualCarMiles
    val scopedReimbMiles = scopedReimbSummary.totalReimbMiles
    val scopedReimbDollars = scopedReimbSummary.totalPayoutUsd

    val totalCarMilesAll = allTimeReimbSummary.totalActualCarMiles
    val totalReimbDollarsAll = allTimeReimbSummary.totalPayoutUsd

    var drivingSubView by remember { mutableStateOf("garage") }   // garage | cockpit | costs
    var shiftsSubView by remember { mutableStateOf("schedule") }  // schedule | planners
    var paySubView by remember { mutableStateOf("reimb") }        // reimb | ledgers

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Header + Capsule Vehicle Switcher + Clean Sub-Category Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExpressiveScreenHeader(
                    eyebrow = when {
                        showDriving -> "Dual-Kia Garage · Birdsboro 19508"
                        showWorkPay -> "$21.96/hr · $0.76/mi (-6.9 mi RT)"
                        else -> "${state.clinics.size} Offices · Birdsboro 19508"
                    },
                    title = when {
                        showDriving -> "Driving & Kia Garage"
                        showWorkPay -> "Pay, Mileage & Tax"
                        else -> "Shifts & 51 Clinics"
                    },
                )

                if ((showDriving || showWorkShifts) && state.vehicles.size >= 2) {
                    SegmentedPillRow(
                        options = state.vehicles.map { v ->
                            val shortName = if (v.name.contains("2023")) "2023 Kia Soul" else if (v.name.contains("2016")) "Alyssa's 2016 Soul" else v.name
                            v.id to shortName
                        },
                        selected = activeVehicle?.id ?: activeVehicleId,
                        onSelect = { viewModel.saveSetting("activeVehicleId", it) },
                    )
                }

                when {
                    showDriving -> SegmentedPillRow(
                        options = listOf(
                            "garage" to "Garage & Odo",
                            "cockpit" to "GPS & Routes",
                            "costs" to "Cost & Tolls",
                        ),
                        selected = drivingSubView,
                        onSelect = { drivingSubView = it },
                    )
                    showWorkShifts -> SegmentedPillRow(
                        options = listOf(
                            "schedule" to "Schedule & Shifts",
                            "planners" to "Planners, Map & Tray",
                        ),
                        selected = shiftsSubView,
                        onSelect = { shiftsSubView = it },
                    )
                    showWorkPay -> SegmentedPillRow(
                        options = listOf(
                            "reimb" to "Mileage & Paystubs",
                            "ledgers" to "Raises, PTO & Tax",
                        ),
                        selected = paySubView,
                        onSelect = { paySubView = it },
                    )
                }

                // Pro Field Tools Pill Strip
                val pdfScope = androidx.compose.runtime.rememberCoroutineScope()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showDriving || showWorkShifts) {
                        Button(
                            onClick = { viewModel.requestOpenWave2Sheet("hop-in") },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                        ) {
                            Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hop-In Kia", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (showWorkShifts || showWorkPay) {
                        OutlinedButton(
                            onClick = {
                                val targetId = selectedClinic?.id?.takeIf { it != "exeter" } ?: "lancaster"
                                viewModel.requestOpenWave2Sheet("what-if:$targetId")
                            },
                            shape = CircleShape,
                        ) {
                            Text("Shift Profit", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { viewModel.requestOpenWave2Sheet("scan") },
                            shape = CircleShape,
                        ) {
                            Text("Scan Schedule", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                pdfScope.launch {
                                    val title = if (reimbScope == "month") "$currentMonthPrefix Mileage & Hours" else "All Logged Shifts & Hours"
                                    val pdf = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        com.geist.commandcenter.pdf.GeistPdfExporter.exportTravelCcmaAnnualPacketPdf(
                                            context = context,
                                            periodTitle = title,
                                            shifts = scopedShifts,
                                            clinics = state.clinics,
                                            timeEntries = state.timeEntries,
                                            vehicles = state.vehicles,
                                            serviceLogs = state.serviceLogs,
                                            deductionMiles = deductionMiles,
                                            ratePerMile = ratePerMile,
                                            settings = state.settings,
                                            datePredicate = scopeDatePredicate,
                                        )
                                    }
                                    com.geist.commandcenter.pdf.GeistPdfExporter.sharePdfFile(
                                        context,
                                        pdf,
                                        "Share Travel CCMA Mileage & Payroll PDF",
                                    )
                                }
                            },
                            shape = CircleShape,
                        ) {
                            Text("Export PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (showDriving && drivingSubView == "cockpit") {
            item {
                KiaDashCockpitAndParkedPinCard(
                    state = state,
                    viewModel = viewModel,
                    selectedClinic = selectedClinic,
                )
            }
            item {
                BluetoothGpsAutoMileageCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                OffDayKiaDestinationsCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                PaWeatherLearnedLeaveByAndNavCard(
                    state = state,
                    viewModel = viewModel,
                    selectedClinic = selectedClinic,
                    shiftStartHhMm = startTime,
                    shiftBufferMinutes = bufferText.toIntOrNull() ?: 15,
                )
            }
            item {
                CorridorOnTheWayHomeErrandRadarCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                BerksCorridorFuelAndPitStopCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                WinterCorridorAdvisoryAndBufferCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FastCurbsidePickupTimerAndAnchorCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        if (showDriving && drivingSubView == "costs") {
            item {
                AndroidAutoWaves11To14MirrorCard(
                    state = state,
                )
            }
            item {
                MonthlyFuelVsReimbursementChartCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AndroidAutoMirrorV2Card(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AndroidAutoWaves6To9MirrorCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                CorridorGasSpreadTopTierCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AndroidAutoHeadUnitMirrorCard(
                    state = state,
                )
            }
            item {
                AndroidAutoClinic51AndHopMirrorCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AndroidAutoPhase3AudioAndVoiceInboxCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AndroidAutoMirrorV1Card(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AndroidAutoParkedArrivalHandoffCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                TurnpikeVsTollFreeComparatorCard(
                    state = state,
                )
            }
            item {
                WeekdayCorridorBufferTunerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                DualKiaTrueCostAnalyzerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                DualKiaFuelFillUpAndMpgLogCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                DualKiaTireBatteryAndSeasonalHealthCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                PaTurnpikeFuelProfitAndCorridorCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        if (showWorkPay && paySubView == "ledgers") {
            item {
                BiweeklyPayrollMileageSignoffPacketCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AnnualMileagePaystubVarianceCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                HolidayPayAndOtOptimizerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                MonthlyMileageAuditSheetCard(
                    state = state,
                )
            }
            item {
                NinetyDayPaycheckAndOtForecasterCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                MissedPunchAndSplitShiftFixerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                PayRateHistoryRaiseLedgerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                PaycheckStubAndDepositReconcilerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                YearEndTaxAndW2ReadinessCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                MileageDepositMatcherCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                BiweeklyPaydayAndRenewalRadarCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FloatShiftWorthItCalculatorCard(
                    state = state,
                    defaultClinicId = selectedClinic?.id ?: "lancaster",
                )
            }
            item {
                CcmaCredentialAndCeuVaultCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        if (showWorkShifts && shiftsSubView == "planners") {
            item {
                FarClinicThermosMealPrepCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                PatchTestingRoomPrepCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ClinicPotluckAndAppreciationCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                BiopsyFormalinReconciliationCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                Ln2CryoAndRoomStockingCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FloatClinicAccessQuickStripCard(
                    state = state,
                    viewModel = viewModel,
                    defaultClinicId = selectedClinic?.id ?: "exeter",
                )
            }
            item {
                OutTheDoorMorningChecklistCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ScrubsAndSneakerWearTrackerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                TopicalSteroidPotencyPocketCard()
            }
            item {
                MonthlyClinicRotationPainterCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                DermSuturePunchExcisionTrayBuilderCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ProviderFloatPreferenceMatrixCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ProviderTrayAndRoomingPrefsCard(
                    state = state,
                    viewModel = viewModel,
                    defaultClinicId = selectedClinic?.id ?: "exeter",
                )
            }
            item {
                ClockOutWrapUpAndTomorrowPrepCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FloatShiftWorthItCalculatorCard(
                    state = state,
                    defaultClinicId = selectedClinic?.id ?: "lancaster",
                )
            }
            item {
                ClinicArrivalAndScrubsVaultCard(
                    state = state,
                    viewModel = viewModel,
                    defaultClinicId = selectedClinic?.id ?: "exeter",
                )
            }
            item {
                ClinicProcedureTallyCard(
                    state = state,
                    viewModel = viewModel,
                    defaultClinicId = selectedClinic?.id ?: "exeter",
                )
            }
            item {
                DermRoomConsumablesAndSpecimenParCard(
                    state = state,
                    viewModel = viewModel,
                    defaultClinicId = selectedClinic?.id ?: "exeter",
                )
            }
            item {
                DermAutoclaveSporeAndColdChainCard(
                    state = state,
                    viewModel = viewModel,
                    defaultClinicId = selectedClinic?.id ?: "exeter",
                )
            }
            item {
                ClinicOpeningAndClosingRoomTurnCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                CcmaCredentialAndCeuVaultCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                NextDayOfficeBedtimePlannerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                TravelClinicLunchAndBreakSpotCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ShiftSwapAndFloatCoverageCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ZeroPhiMohsAndSurgicalStageCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        if (showWorkShifts && shiftsSubView == "schedule") {
            // Photographic 2023 Kia Soul Commute & Shift Scheduler Hero
            item {
            PhotographicHeroCard(
                photoRes = R.drawable.photo_kia_soul,
                minHeight = 236.dp,
                scrimTopAlpha = 0.24f,
                scrimMidAlpha = 0.58f,
                scrimBottomAlpha = 0.91f,
            ) {
                if (selectedClinic != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FrostedGlassPill(text = "LEAVE 19508 BY")
                            Text(
                                CommuteMath.formatTime12h(previewLeave),
                                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.46f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    if (selectedClinicEligible) "REIMB · ${CommuteMath.formatUsd(ratePerMile)}/MI" else "HOME CLUSTER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold400,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    CommuteMath.formatUsd(previewReimbUsd),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    if (selectedClinicEligible) "$previewReimbMi mi net" else "Car +$previewRt mi",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color(0xFFD5E6DC),
                                )
                            }
                        }
                    }

                    // Dual Frosted Telemetry Strip: Car Odometer Miles vs Reimbursable Miles
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.42f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Text("KIA ODOMETER", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD5E6DC))
                                Text(
                                    "$previewRt mi RT · ${selectedClinic.estDriveMinutes}m",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.48f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Text("PAYOUT", style = MaterialTheme.typography.labelSmall, color = Gold400)
                                Text(
                                    if (selectedClinicEligible) "$previewReimbMi mi · ${CommuteMath.formatUsd(previewReimbUsd)}" else "$0.00 · Local Office",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = Gold400,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Black.copy(alpha = 0.44f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${selectedClinic.name} · ${selectedClinic.state}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (selectedClinic.address.isNotBlank()) {
                                    Text(
                                        selectedClinic.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFD5E6DC),
                                    )
                                }
                                Text(
                                    selectedClinic.routeNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold400,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                shape = CircleShape,
                                color = Gold500,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { openMapsDirections(selectedClinic) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = null, tint = Color(0xFF14221B), modifier = Modifier.size(16.dp))
                                    Text("Route", style = MaterialTheme.typography.labelLarge, color = Color(0xFF14221B), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }

                // Quick Clinic Picker Strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    filteredClinics.take(16).forEach { c ->
                        val picked = c.id == selectedClinicId
                        val rt = CommuteMath.roundTripMiles(c.oneWayMiles)
                        val payout = if (CommuteMath.isClinicReimbursable(c.id)) {
                            CommuteMath.formatUsd(CommuteMath.reimbursementDollars(rt, deductionMiles, ratePerMile, c.id))
                        } else {
                            "No Reimb"
                        }
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedClinicId = c.id },
                            shape = CircleShape,
                            color = if (picked) Gold500 else Color.White.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = "${c.name} ($payout)",
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (picked) Color(0xFF14221B) else Color.White,
                                fontWeight = if (picked) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                        }
                    }
                }

                if (!showShiftComposer) {
                    var showBatchWeekPlanner by remember { mutableStateOf(false) }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ExpressivePrimaryButton(
                            text = "+ Log Shift (${selectedClinic?.name ?: "Clinic"})",
                            icon = Icons.Default.Add,
                            containerColor = Gold500,
                            contentColor = Color(0xFF14221B),
                            onClick = { showShiftComposer = true },
                            modifier = Modifier.weight(1.15f),
                        )
                        ExpressivePrimaryButton(
                            text = "Batch Week",
                            icon = Icons.Default.CalendarMonth,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            onClick = { showBatchWeekPlanner = !showBatchWeekPlanner },
                            modifier = Modifier.weight(0.85f),
                        )
                    }

                    AnimatedVisibility(visible = showBatchWeekPlanner) {
                        var weekOffset by remember { mutableStateOf(0L) } // 0 = This Week, 1 = Next Week
                        var batchStart by remember { mutableStateOf("08:00") }
                        var batchEnd by remember { mutableStateOf("16:30") }
                        val mondayOfTargetWeek = remember(weekOffset) {
                            val now = LocalDate.now()
                            val mon = now.minusDays(((now.dayOfWeek.value - 1).toLong()))
                            mon.plusWeeks(weekOffset)
                        }
                        val weekDates = remember(mondayOfTargetWeek) {
                            (0L..5L).map { mondayOfTargetWeek.plusDays(it) } // Mon..Sat
                        }
                        var dayPicks by remember(mondayOfTargetWeek) {
                            mutableStateOf<Map<String, String>>(emptyMap()) // dateIso -> clinicId ("off" or clinic.id)
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White.copy(alpha = 0.11f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            "1-Tap Batch Week Planner",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            "Assign Mon–Sat clinics once — auto-calculates all Leave-By times & syncs Calendar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFD5E6DC),
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (weekOffset == 0L) Gold500 else Color.White.copy(alpha = 0.12f),
                                            modifier = Modifier.clip(CircleShape).clickable { weekOffset = 0L },
                                        ) {
                                            Text(
                                                "This Wk",
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (weekOffset == 0L) Color(0xFF14221B) else Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = if (weekOffset == 1L) Gold500 else Color.White.copy(alpha = 0.12f),
                                            modifier = Modifier.clip(CircleShape).clickable { weekOffset = 1L },
                                        ) {
                                            Text(
                                                "Next Wk",
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (weekOffset == 1L) Color(0xFF14221B) else Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }

                                weekDates.forEach { d ->
                                    val iso = d.toString()
                                    val existingForDay = state.shifts.find { it.dateIso == iso }
                                    val currentCid = dayPicks[iso] ?: existingForDay?.clinicId ?: "off"
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                "${d.dayOfWeek.name.take(3)} · $iso",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Gold400,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                if (currentCid == "off") "Off / No Shift" else (clinicMap[currentCid]?.name ?: currentCid),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (currentCid == "off") Gold500 else Color.White.copy(alpha = 0.10f),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { dayPicks = dayPicks + (iso to "off") },
                                            ) {
                                                Text(
                                                    "Off",
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (currentCid == "off") Color(0xFF14221B) else Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            filteredClinics.take(14).forEach { c ->
                                                val activePick = currentCid == c.id
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (activePick) Gold500 else Color.White.copy(alpha = 0.10f),
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable { dayPicks = dayPicks + (iso to c.id) },
                                                ) {
                                                    Text(
                                                        c.name,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (activePick) Color(0xFF14221B) else Color.White,
                                                        fontWeight = if (activePick) FontWeight.ExtraBold else FontWeight.Normal,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TimePickerPill(
                                        label = "Shift Start",
                                        time24 = batchStart,
                                        onTimeSelected = { batchStart = it },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TimePickerPill(
                                        label = "Shift End",
                                        time24 = batchEnd,
                                        onTimeSelected = { batchEnd = it },
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                ExpressivePrimaryButton(
                                    text = "Save & Auto-Sync Entire Week",
                                    icon = Icons.Default.Check,
                                    containerColor = Gold500,
                                    contentColor = Color(0xFF14221B),
                                    onClick = {
                                        val chosen = dayPicks.filterValues { it != "off" }
                                        if (chosen.isNotEmpty() && activeVehicle != null) {
                                            viewModel.batchLogWeekShifts(
                                                dateToClinicId = chosen,
                                                startTime = batchStart,
                                                endTime = batchEnd,
                                                bufferMinutes = bufferMin,
                                                vehicleId = activeVehicle.id,
                                            )
                                            showBatchWeekPlanner = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        // =====================================================================
        // WAVE 5.1: INTERACTIVE 51-CLINIC PA–DE–MD HIGHWAY PIN MAP (PLANNERS)
        // =====================================================================
        if (showWorkShifts && shiftsSubView == "planners") {
            item {
                InteractiveClinicPinMapCard(
                    clinics = state.clinics,
                    selectedClinic = selectedClinic,
                    startTime24 = startTime,
                    bufferMin = bufferMin,
                    deductionMiles = deductionMiles,
                    ratePerMile = ratePerMile,
                    onSelectClinic = { c -> selectedClinicId = c.id },
                    onNavigateClinic = { c -> openMapsDirections(c) },
                    onOpenWhatIf = { c -> viewModel.requestOpenWave2Sheet("what-if:${c.id}") },
                )
            }
            item {
                SplitFloatDayRouteCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        // =====================================================================
        // MILEAGE REIMBURSEMENT & PAYOUT TRACKER BENTO CARD (WORK PAY & TAX)
        // =====================================================================
        if (showWorkPay && paySubView == "reimb") {
            item {
                BentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mileage Reimbursement", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "-${deductionMiles} mi RT base deduction · ${CommuteMath.formatUsd(ratePerMile)}/mi · Car keeps 100% miles",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showPolicyEditor = !showPolicyEditor },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("Rate", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    SegmentedPillRow(
                        options = listOf(
                            "month" to "This Month ($currentMonthPrefix)",
                            "all" to "All Shifts (${state.shifts.size})",
                        ),
                        selected = reimbScope,
                        onSelect = {
                            reimbScope = it
                            copiedExpenseReport = false
                        },
                    )

                    // 3-Column Bento Summary: Est Payout | Reimbursable Mi | Actual Car Mi
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier.weight(1.1f),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "EST. PAYOUT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    CommuteMath.formatUsd(scopedReimbDollars),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "REIMB MILES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    String.format(Locale.US, "%.1f mi", scopedReimbMiles),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "CAR MILES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    String.format(Locale.US, "%.1f mi", scopedCarMiles),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showPolicyEditor) {
                        TonalListTile {
                            Text(
                                "Reimbursement Formula Settings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                ModernTextField(
                                    value = deductDraft,
                                    onValueChange = { deductDraft = it },
                                    label = "RT Deduction (mi)",
                                    modifier = Modifier.weight(1f),
                                )
                                ModernTextField(
                                    value = rateDraft,
                                    onValueChange = { rateDraft = it },
                                    label = "Rate ($/mi)",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Button(
                                onClick = {
                                    deductDraft.toDoubleOrNull()?.let {
                                        viewModel.saveSetting("reimbDeductionMiles", it.toString())
                                    }
                                    rateDraft.toDoubleOrNull()?.let {
                                        viewModel.saveSetting("reimbRatePerMile", it.toString())
                                    }
                                    showPolicyEditor = false
                                },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Save Reimbursement Policy") }
                        }
                    }

                    ReimbursementForwardAndManualControls(
                        state = state,
                        viewModel = viewModel,
                        deductionMiles = deductionMiles,
                        ratePerMile = ratePerMile,
                        datePredicate = scopeDatePredicate,
                    )

                    if (scopedShifts.isNotEmpty() || scopedReimbSummary.manualEntryCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .clickable {
                                    val manualEntries = com.geist.commandcenter.data.ReimbursementLedgerEngine
                                        .parseManualEntries(state.settings["reimbManualEntriesJson"])
                                        .filter { scopeDatePredicate(it.dateIso) }
                                    val report = buildString {
                                        appendLine(
                                            "Dermatology Partners Mileage Reimbursement (${if (reimbScope == "month") currentMonthPrefix else "Forward & Manual Ledger"})"
                                        )
                                        appendLine("Origin: Birdsboro, PA 19508 | Base Deduction: -$deductionMiles mi RT | Rate: ${CommuteMath.formatUsd(ratePerMile)}/mi")
                                        appendLine("Rule: Pottstown, Douglassville, Exeter, Wyomissing & West Lawn = $0.00 reimb (home cluster)")
                                        appendLine("------------------------------------------------------------")
                                        scopedShifts.sortedBy { it.dateIso }.forEach { s ->
                                            val cName = clinicMap[s.clinicId]?.name ?: s.clinicId
                                            val dec = com.geist.commandcenter.data.ReimbursementLedgerEngine.evaluateShift(
                                                shift = s,
                                                settings = state.settings,
                                                deductionMiles = deductionMiles,
                                                ratePerMile = ratePerMile,
                                            )
                                            if (dec.included) {
                                                appendLine("${s.dateIso} | $cName | Car: ${s.roundTripMiles} mi RT - $deductionMiles = ${dec.reimbursableMiles} reimb mi | ${CommuteMath.formatUsd(dec.payoutUsd)}")
                                            } else {
                                                appendLine("${s.dateIso} | $cName | Car: ${s.roundTripMiles} mi RT | ${dec.statusBadge} ($0.00)")
                                            }
                                        }
                                        manualEntries.sortedBy { it.dateIso }.forEach { m ->
                                            appendLine("${m.dateIso} | [Manual] ${m.label} | Reimb: ${m.reimbursableMiles} mi | ${CommuteMath.formatUsd(m.payoutUsd)}")
                                        }
                                        appendLine("------------------------------------------------------------")
                                        append(
                                            String.format(
                                                Locale.US,
                                                "TOTAL (%d claimed + %d manual): Car %.1f mi | Reimbursable %.1f mi | Payout %s",
                                                scopedReimbSummary.countedShiftCount,
                                                scopedReimbSummary.manualEntryCount,
                                                scopedCarMiles,
                                                scopedReimbMiles,
                                                CommuteMath.formatUsd(scopedReimbDollars),
                                            )
                                        )
                                    }
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("Mileage Reimbursement Report", report))
                                    copiedExpenseReport = true
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (copiedExpenseReport) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (copiedExpenseReport) "Copied Expense Log to Clipboard!" else "Copy Expense Report (${CommuteMath.formatUsd(scopedReimbDollars)})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            item {
                BiweeklyPayAndMileageAuditCard(
                    state = state,
                    viewModel = viewModel,
                )
            }

            item {
                PaystubExpectedVsDepositedCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        if (showWorkPay && paySubView == "ledgers") {
            item {
                PaidLeaveAndPtoBankCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                NetPayForecasterAndExpensePacketCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                YearEndTaxPayrollScoutingCloseoutCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AnnualCommandDossierCard(state = state)
            }
        }

        if (showWorkShifts && shiftsSubView == "schedule") {
            // Check & Edit Previous / Upcoming Shifts Inspector (with Odometer Delta Reconciliation & Time Clock Audit)
            item {
                PreviousAndUpcomingShiftsInspectorCard(
                    state = state,
                    viewModel = viewModel,
                    syncedGeistKeys = syncedGeistKeys,
                )
            }

            // Complete 51-Office PA / DE / MD Directory Collapsible Card
            item {
                CollapsibleBentoCard(
                    title = "All ${state.clinics.size} Clinic Locations",
                    subtitle = "PA ($paCount) · DE ($deCount) · MD ($mdCount) directory, mileage & 1-tap Maps routes",
                    icon = Icons.Default.Map,
                    badgeText = "${state.clinics.size} offices",
                    initiallyExpanded = false,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "5 home cluster offices = $0.00 reimb; 46 reimburse @ ${CommuteMath.formatUsd(ratePerMile)}/mi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showFullDirectory = !showFullDirectory }) {
                            Text(if (showFullDirectory) "Show Top 10" else "Show All ${filteredClinics.size}")
                        }
                    }

                    SegmentedPillRow(
                        options = listOf(
                            "ALL" to "All (${state.clinics.size})",
                            "PA" to "PA ($paCount)",
                            "DE" to "DE ($deCount)",
                            "MD" to "MD ($mdCount)",
                        ),
                        selected = selectedStateFilter,
                        onSelect = { selectedStateFilter = it },
                    )

                    ModernTextField(
                        value = clinicSearchQuery,
                        onValueChange = { clinicSearchQuery = it },
                        label = "Search city, street, zip or route",
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (clinicSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { clinicSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val visibleClinics = if (showFullDirectory || clinicSearchQuery.isNotBlank() || selectedStateFilter != "ALL") {
                        filteredClinics
                    } else {
                        filteredClinics.take(10)
                    }

                    visibleClinics.forEach { c ->
                        val picked = c.id == selectedClinicId
                        val rt = CommuteMath.roundTripMiles(c.oneWayMiles)
                        val eligible = CommuteMath.isClinicReimbursable(c.id)
                        val rMi = CommuteMath.reimbursableMiles(rt, deductionMiles, c.id)
                        val rUsd = if (eligible) {
                            CommuteMath.formatUsd(CommuteMath.reimbursementDollars(rt, deductionMiles, ratePerMile, c.id))
                        } else {
                            "No Reimb"
                        }

                        TonalListTile(
                            containerColor = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            onClick = { selectedClinicId = c.id },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "${c.name} · ${c.state}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        StatusCapsule(text = rUsd)
                                    }
                                    if (c.address.isNotBlank()) {
                                        Text(
                                            c.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        "Car: $rt mi RT · Reimb: $rMi mi · ~${c.estDriveMinutes}m 1-way",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable { openMapsDirections(c) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Map, contentDescription = "Directions to ${c.name}", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

        }

        if (showWorkShifts && shiftsSubView == "planners") {
            item {
                Clinic51CoverageAnalyticsCard(
                    state = state,
                )
            }

            item {
                ThreeInOneCameraOcrScannerCard(
                    state = state,
                    viewModel = viewModel,
                    defaultMode = "SCHEDULE",
                    initiallyExpanded = false,
                )
            }

            item {
                DermClinicalPocketReferenceCard(
                    state = state,
                    viewModel = viewModel,
                )
            }

            val isVaultOwner = com.geist.commandcenter.data.FamilyProfile.fromId(state.settings["activeFamilyProfile"]).isVaultOwner
            if (isVaultOwner) {
                item {
                    val activePb = state.clinicPlaybooks.firstOrNull { it.clinicId == selectedClinic?.id }
                    ClinicSitePlaybookAndGearCard(
                        selectedClinic = selectedClinic,
                        playbook = activePb,
                        settings = state.settings,
                        viewModel = viewModel,
                    )
                }

                item {
                    CredentialsAndCeuVaultCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }
        }

        if (showDriving && drivingSubView == "costs") {
            activeVehicle?.let { veh ->
                item {
                    KiaMarginVsCostVisualCard(
                        vehicleName = veh.name,
                        reimbSummary = scopedReimbSummary,
                        scopeLabel = if (reimbScope == "month") "This Month ($currentMonthPrefix)" else "All Logged Mileage",
                        mpg = if (veh.year >= 2020) 31.0 else 28.0,
                    )
                }

                item {
                    VehicleAndMileageCraftCard(
                        vehicle = veh,
                        shifts = scopedShifts,
                        deductionMiles = deductionMiles,
                        ratePerMile = ratePerMile,
                        settings = state.settings,
                        datePredicate = scopeDatePredicate,
                    )
                }
            }
        }

        // Visual Kia Soul Odometer (+/- & Set Exact), Oil & Tire Due Editors, PA Compliance & Glovebox (GARAGE & ODO DEFAULT!)
        if (showDriving && drivingSubView == "garage") {
            item {
                DualKiaTrunkGroceryLoadoutCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                SundayBackseatCleanoutAndGearResetCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                PaWinterSaltUndercarriageCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                DualKiaWiperCabinBulbCountdownCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                TirePsiColdSnapDropCalculatorCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            activeVehicle?.let { veh ->
                item {
                    val oilDriven = (veh.odometer - veh.lastOilOdometer).coerceAtLeast(0)
                    val oilLeft = veh.oilIntervalMiles - oilDriven
                    val oilProgress = (oilDriven.toFloat() / veh.oilIntervalMiles.coerceAtLeast(1)).coerceIn(0f, 1f)

                    val tireDriven = (veh.odometer - veh.lastTireOdometer).coerceAtLeast(0)
                    val tireLeft = veh.tireIntervalMiles - tireDriven
                    val tireProgress = (tireDriven.toFloat() / veh.tireIntervalMiles.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val vehLogs = state.serviceLogs.filter { it.vehicleId == veh.id }

                    CollapsibleBentoCard(
                        title = "${veh.name} Odometer & Service Log",
                        subtitle = "${String.format(Locale.US, "%,d", veh.odometer)} mi · PA Insp ${veh.inspectionDue}",
                        icon = Icons.Default.Build,
                        badgeText = "${vehLogs.size} logs",
                        initiallyExpanded = true,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showServiceDialog = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text("+ Log Service", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        TonalListTile {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text("CURRENT ODOMETER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            String.format(Locale.US, "%,d mi", veh.odometer),
                                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ModernTextField(
                                            value = odoInput,
                                            onValueChange = { odoInput = it },
                                            label = "Exact mi",
                                            modifier = Modifier.width(110.dp),
                                        )
                                        Button(
                                            onClick = {
                                                odoInput.toIntOrNull()?.let { viewModel.updateVehicleOdometer(veh, it) }
                                                odoInput = ""
                                            },
                                            shape = CircleShape,
                                        ) { Text("Set") }
                                    }
                                }

                                // Quick Add / Subtract Odometer Miles Row
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    listOf(-50 to "-50 mi", -10 to "-10 mi", -1 to "-1 mi", 1 to "+1 mi", 10 to "+10 mi", 50 to "+50 mi").forEach { (delta, lbl) ->
                                        FilterChip(
                                            selected = delta > 0,
                                            onClick = { viewModel.adjustVehicleOdometer(veh, delta) },
                                            label = { Text(lbl, fontWeight = FontWeight.Bold) },
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val nextGreaseOilOdo = veh.lastOilOdometer + veh.oilIntervalMiles
                            var showInlineOilEdit by remember(veh.id) { mutableStateOf(false) }
                            var nextOilDueDraft by remember(veh.id, nextGreaseOilOdo) {
                                mutableStateOf(nextGreaseOilOdo.toString())
                            }
                            var oilIntervalDraft by remember(veh.id, veh.oilIntervalMiles) {
                                mutableStateOf(veh.oilIntervalMiles.toString())
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        "Grease & Oil Change (Due @ ${String.format(Locale.US, "%,d", nextGreaseOilOdo)} mi)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (showInlineOilEdit) "Close due-mileage editor" else "Tap to edit when next grease & oil is due",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { showInlineOilEdit = !showInlineOilEdit },
                                    )
                                }
                                StatusCapsule(
                                    text = if (oilLeft <= 0) "Overdue ${-oilLeft} mi" else "$oilLeft mi left",
                                    containerColor = if (oilLeft <= 500) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (oilLeft <= 500) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { oilProgress },
                                modifier = Modifier.fillMaxWidth().height(10.dp),
                                color = if (oilLeft <= 500) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                            )
                            if (showInlineOilEdit) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ModernTextField(
                                        value = nextOilDueDraft,
                                        onValueChange = { nextOilDueDraft = it },
                                        label = "Next Due (mi)",
                                        modifier = Modifier.weight(1f),
                                    )
                                    ModernTextField(
                                        value = oilIntervalDraft,
                                        onValueChange = { oilIntervalDraft = it },
                                        label = "Interval (mi)",
                                        modifier = Modifier.weight(0.85f),
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.updateVehicleGreaseAndOilSchedule(
                                                vehicle = veh,
                                                nextGreaseOilDueOdometer = nextOilDueDraft.trim().toIntOrNull(),
                                                oilIntervalMiles = oilIntervalDraft.trim().toIntOrNull(),
                                            )
                                            showInlineOilEdit = false
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val nextTireOdo = veh.lastTireOdometer + veh.tireIntervalMiles
                            var showInlineTireEdit by remember(veh.id) { mutableStateOf(false) }
                            var nextTireDueDraft by remember(veh.id, nextTireOdo) {
                                mutableStateOf(nextTireOdo.toString())
                            }
                            var tireIntervalDraft by remember(veh.id, veh.tireIntervalMiles) {
                                mutableStateOf(veh.tireIntervalMiles.toString())
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        "Tire Rotation (Due @ ${String.format(Locale.US, "%,d", nextTireOdo)} mi)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (showInlineTireEdit) "Close tire rotation editor" else "Tap to edit when next tire rotation is due",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { showInlineTireEdit = !showInlineTireEdit },
                                    )
                                }
                                Text(
                                    if (tireLeft <= 0) "Due now" else "$tireLeft mi left",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { tireProgress },
                                modifier = Modifier.fillMaxWidth().height(10.dp),
                                color = Gold500,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                            )
                            if (showInlineTireEdit) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ModernTextField(
                                        value = nextTireDueDraft,
                                        onValueChange = { nextTireDueDraft = it },
                                        label = "Next Due (mi)",
                                        modifier = Modifier.weight(1f),
                                    )
                                    ModernTextField(
                                        value = tireIntervalDraft,
                                        onValueChange = { tireIntervalDraft = it },
                                        label = "Interval (mi)",
                                        modifier = Modifier.weight(0.85f),
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.updateVehicleTireRotationSchedule(
                                                vehicle = veh,
                                                nextTireDueOdometer = nextTireDueDraft.trim().toIntOrNull(),
                                                tireIntervalMiles = tireIntervalDraft.trim().toIntOrNull(),
                                            )
                                            showInlineTireEdit = false
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }

                        if (vehLogs.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("Recent Service History", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            vehLogs.forEach { log ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.serviceType} (${formatFriendlyDateLabel(log.dateIso)})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text("${String.format(Locale.US, "%,d", log.odometer)} mi", style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                PaInspectionAndMilestonePaceCard(
                    state = state,
                    viewModel = viewModel,
                )
            }

            item {
                DualKiaSeasonalLifecycleCard(
                    state = state,
                    viewModel = viewModel,
                )
            }

            item {
                KiaFactoryMilestonePredictorCard(
                    state = state,
                )
            }

            item {
                DualKiaPartsAndTorqueGloveboxCard(
                    state = state,
                    viewModel = viewModel,
                )
            }

            item {
                DualKiaGloveboxAndFuelMpgCard(
                    state = state,
                    viewModel = viewModel,
                )
            }

            item {
                DualKiaRoadsideAndTireKitCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }

    // Spacious Modal Bottom Sheet for Logging a Single Rotating Clinic Shift
    if (showShiftComposer) {
        val shiftSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showShiftComposer = false },
            sheetState = shiftSheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Schedule Shift · ${selectedClinic?.name ?: "Clinic"}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Car logs $previewRt mi RT · Reimb ${CommuteMath.formatUsd(previewReimbUsd)} ($previewReimbMi mi)",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DatePickerPill(
                        label = "Shift Date",
                        dateIso = shiftDate,
                        onDateSelected = { shiftDate = it },
                        modifier = Modifier.weight(1.35f),
                    )
                    ModernTextField(
                        value = bufferText,
                        onValueChange = { bufferText = it },
                        label = "Buffer (m)",
                        modifier = Modifier.weight(0.65f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TimePickerPill(
                        label = "Shift Start",
                        time24 = startTime,
                        onTimeSelected = { startTime = it },
                        modifier = Modifier.weight(1f),
                    )
                    TimePickerPill(
                        label = "Shift End",
                        time24 = endTime,
                        onTimeSelected = { endTime = it },
                        modifier = Modifier.weight(1f),
                    )
                }

                ModernTextField(
                    value = shiftNotes,
                    onValueChange = { shiftNotes = it },
                    label = "Provider / Clinic Notes (optional)",
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { applyImmediately = !applyImmediately },
                ) {
                    Checkbox(checked = applyImmediately, onCheckedChange = { applyImmediately = it })
                    Text(
                        "Add $previewRt mi to ${activeVehicle?.name ?: "vehicle"} odometer immediately",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                ExpressivePrimaryButton(
                    text = "Save Shift & Sync Calendar",
                    icon = Icons.Default.Check,
                    onClick = {
                        if (selectedClinic != null && activeVehicle != null) {
                            viewModel.logClinicShift(
                                dateIso = shiftDate,
                                clinic = selectedClinic,
                                startTime = startTime,
                                endTime = endTime,
                                bufferMinutes = bufferMin,
                                vehicleId = activeVehicle.id,
                                applyImmediately = applyImmediately,
                                notes = shiftNotes,
                            )
                            shiftNotes = ""
                            showShiftComposer = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showServiceDialog && activeVehicle != null) {
        val serviceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var sType by remember { mutableStateOf("Oil & Filter Change") }
        var sDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var sOdo by remember { mutableStateOf(activeVehicle.odometer.toString()) }
        var sNotes by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showServiceDialog = false },
            sheetState = serviceSheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Log Service · ${activeVehicle.name}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    listOf("Oil & Filter Change", "Tire Rotation", "PA State Inspection", "Brake Service").forEach { opt ->
                        FilterChip(selected = sType == opt, onClick = { sType = opt }, label = { Text(opt) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DatePickerPill(
                        label = "Service Date",
                        dateIso = sDate,
                        onDateSelected = { sDate = it },
                        modifier = Modifier.weight(1.15f),
                    )
                    ModernTextField(
                        value = sOdo,
                        onValueChange = { sOdo = it },
                        label = "Odometer",
                        modifier = Modifier.weight(0.85f),
                    )
                }
                ModernTextField(
                    value = sNotes,
                    onValueChange = { sNotes = it },
                    label = "Shop / Notes (optional)",
                    modifier = Modifier.fillMaxWidth(),
                )
                ExpressivePrimaryButton(
                    text = "Save Service Record",
                    icon = Icons.Default.Check,
                    onClick = {
                        viewModel.logVehicleService(activeVehicle, sType, sDate, sOdo.toIntOrNull() ?: activeVehicle.odometer, sNotes)
                        showServiceDialog = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
