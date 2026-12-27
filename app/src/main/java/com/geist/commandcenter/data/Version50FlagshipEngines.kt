package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ============================================================================
// GEIST COMMAND CENTER v5.0.0 — MAJOR GENERATION FLAGSHIP ENGINES
// 100% Pure Kotlin (zero org.json dependency so 100% of Cloud Co-Captain Room,
// Kia Dash Cockpit telemetry, Batch Monthly Clinic Rotation Painter & Pay/Mile
// Forecaster, 2026->2027 Year-End Tax/Payroll/Scouting Closeout Wizard, Eagle
// Scout Service Project Workbook & 3-Part Blue Card Studio, Family Season
// Schedule Importer & Carpool Conflict Solver, and Parked Kia GPS Pin + Compass
// run natively in host-JVM JUnit AND share 1:1 JSON schemas with Alyssa's
// iPhone 15 Plus & Pixel Watch 4!).
// ============================================================================

// ============================================================================
// 1. ZERO-TAP AUTOMATIC CLOUD SYNC ROOM (PIXEL <--> ALYSSA iPHONE 15 PLUS)
// ============================================================================

object CoCaptainCloudRoomEngine {
    const val DRIVE_ROOM_FILENAME = "geist-cocaptain-v5-room.json"
    const val SETTINGS_KEY_CLOUD_AUTO_ENABLED = "v50CoCaptainCloudAutoEnabled"
    const val SETTINGS_KEY_LAST_CLOUD_ROOM_STATUS = "v50CoCaptainCloudStatus"

    // Additional v5.0 family-safe keys synced automatically across Pixel & Alyssa's iPhone 15 Plus
    val V50_EXTRA_SAFE_KEYS: Set<String> = setOf(
        "v50CarpoolAssignmentsJson",
        "v50EagleWorkbook_aubree_json",
        "v50EagleWorkbook_chase_json",
        "v50LastParkedKiaJson",
        "drivingFuelAndTollsLedger_v52",
        "scoutingPackingChecks_v52",
        "bicyflLiveScoreboard_v52",
        "v53WeeklyDinnerPlan",
        "v53SharedGroceryList",
        "v53PaKiaCompliance",
        "v53BorMasteredPipe",
        "v53EagleRefsLedger",
        "v54CustomOffDayStops",
        "v54AwayFieldDirectory",
        "v54MomAppointments",
        "v54TellDannyQueue",
        "v55KidsDuesLedger",
        "v55PaydayAnchorIso",
        "v56CohLastDateIso",
        "v56EaglePalmExtra_aubree",
        "v56EaglePalmExtra_chase",
    )
}

// ============================================================================
// 2. KIA DASH COCKPIT TELEMETRY & PARKED KIA PIN FINDER
// ============================================================================

data class ParkedKiaPin(
    val vehicleId: String,
    val vehicleLabel: String,
    val lat: Double,
    val lon: Double,
    val placeLabel: String,
    val parkedAtEpochMs: Long,
    val parkedTime12h: String,
    val lastTripMiles: Double,
)

data class KiaDashCockpitMetrics(
    val isRecordingGps: Boolean,
    val vehicleLabel: String,
    val speedMph: Double,
    val runningGpsMiles: Double,
    val estimatedLiveReimbUsd: Double,
    val targetClinicName: String,
    val targetShiftWindow: String,
    val smartLeaveBy12h: String,
    val onRouteErrandsCount: Int,
    val onRouteErrandsSummary: String,
)

object KiaCockpitAndParkedPinEngine {
    const val SETTINGS_KEY_LAST_PARKED_KIA_JSON = "v50LastParkedKiaJson"
    const val SETTINGS_KEY_AUTO_OPEN_COCKPIT_ON_BT = "v50AutoCockpitNotifOnBt"

    fun encodeParkedPinJson(pin: ParkedKiaPin): String =
        "{" +
            "\"vehicleId\":\"${Wave10JsonCodec.esc(pin.vehicleId)}\"," +
            "\"vehicleLabel\":\"${Wave10JsonCodec.esc(pin.vehicleLabel)}\"," +
            "\"lat\":${String.format(Locale.US, "%.6f", pin.lat)}," +
            "\"lon\":${String.format(Locale.US, "%.6f", pin.lon)}," +
            "\"placeLabel\":\"${Wave10JsonCodec.esc(pin.placeLabel)}\"," +
            "\"parkedAtEpochMs\":${pin.parkedAtEpochMs}," +
            "\"parkedTime12h\":\"${Wave10JsonCodec.esc(pin.parkedTime12h)}\"," +
            "\"lastTripMiles\":${String.format(Locale.US, "%.2f", pin.lastTripMiles)}" +
            "}"

    fun parseParkedPinJson(rawJson: String?): ParkedKiaPin? {
        if (rawJson.isNullOrBlank() || !rawJson.contains("\"lat\"")) return null
        val lat = Wave10JsonCodec.getDouble(rawJson, "lat", 0.0)
        val lon = Wave10JsonCodec.getDouble(rawJson, "lon", 0.0)
        if (lat == 0.0 && lon == 0.0) return null
        val vehId = Wave10JsonCodec.getString(rawJson, "vehicleId", "kia-2023")
        return ParkedKiaPin(
            vehicleId = vehId,
            vehicleLabel = Wave10JsonCodec.getString(
                rawJson,
                "vehicleLabel",
                if (vehId == "kia-2016") "Alyssa's 2016 Kia Soul" else "2023 Kia Soul",
            ),
            lat = lat,
            lon = lon,
            placeLabel = Wave10JsonCodec.getString(rawJson, "placeLabel", "Parked Location"),
            parkedAtEpochMs = Wave10JsonCodec.getDouble(rawJson, "parkedAtEpochMs", 0.0).toLong(),
            parkedTime12h = Wave10JsonCodec.getString(rawJson, "parkedTime12h", ""),
            lastTripMiles = Wave10JsonCodec.getDouble(rawJson, "lastTripMiles", 0.0),
        )
    }

    /**
     * Computes walking distance (in feet / miles) and 8-point compass direction
     * from current user GPS coordinates to the parked Kia Soul.
     */
    fun computeWalkingDistanceAndCompass(
        fromLat: Double,
        fromLon: Double,
        toLat: Double,
        toLon: Double,
    ): Pair<String, String> {
        val miles = ClinicGeoRadar.milesBetween(fromLat, fromLon, toLat, toLon)
        val distLabel = if (miles < 0.25) {
            "${(miles * 5280.0).roundToInt()} ft"
        } else {
            "${String.format(Locale.US, "%.2f", miles)} mi"
        }
        val lat1 = Math.toRadians(fromLat)
        val lat2 = Math.toRadians(toLat)
        val dLon = Math.toRadians(toLon - fromLon)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val brng = (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((brng + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
        return distLabel to dirs[idx]
    }

    fun computeLiveCockpitMetrics(
        activeSnap: ActiveGpsDriveSnapshot?,
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        familyItems: List<FamilyItemEntity>,
        settings: Map<String, String>,
    ): KiaDashCockpitMetrics {
        val clinicMap = clinics.associateBy { it.id }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val targetClinic = todayShift?.let { clinicMap[it.clinicId] }
        val weatherMode = PaRoadConditionMode.fromId(
            settings[LearnedCommuteAndWeatherEngine.SETTINGS_KEY_ROAD_WEATHER_MODE]
        )
        val gpsTrips = BluetoothGpsTripEngine.parseTripsJson(
            settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]
        )
        val smartLeave12h = if (todayShift != null && targetClinic != null) {
            val prof = LearnedCommuteAndWeatherEngine.computeSmartCommute(
                clinic = targetClinic,
                shiftStartHhMm = todayShift.startTime,
                shiftPrepBufferMinutes = todayShift.bufferMinutes,
                weatherMode = weatherMode,
                gpsTrips = gpsTrips,
            )
            CommuteMath.formatTime12h(prof.recommendedLeaveByHhMm)
        } else {
            "—"
        }

        val vehId = activeSnap?.vehicleId ?: settings["activeVehicleId"] ?: "kia-2023"
        val vehLabel = if (vehId == "kia-2016") "Alyssa's 2016 Kia Soul" else "2023 Kia Soul"
        val runningMiles = activeSnap?.totalMiles ?: 0.0
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val isLocalZero = todayShift != null && !CommuteMath.isClinicReimbursable(todayShift.clinicId)
        val priorTodayMiles = gpsTrips
            .filter { it.dateIso == todayIso && it.tripCategory == "WORK_CLINIC" && (it.matchedClinicId.isBlank() || CommuteMath.isClinicReimbursable(it.matchedClinicId)) }
            .sumOf { it.gpsMiles }
        val remDeduct = (deduct - priorTodayMiles.coerceAtMost(deduct)).coerceAtLeast(0.0)
        val liveReimbUsd = if (isLocalZero || runningMiles <= 0.0) {
            0.0
        } else {
            Math.round((runningMiles - remDeduct).coerceAtLeast(0.0) * rate * 100.0) / 100.0
        }

        val errands = CorridorErrandRadarEngine.parseErrandsJson(
            settings[CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON]
        )
        val onRoute = CorridorErrandRadarEngine.matchOnRouteErrandsForClinic(
            activeClinicId = todayShift?.clinicId,
            corridorErrands = errands,
            familyItems = familyItems,
        )

        return KiaDashCockpitMetrics(
            isRecordingGps = activeSnap != null,
            vehicleLabel = vehLabel,
            speedMph = activeSnap?.currentSpeedMph ?: 0.0,
            runningGpsMiles = runningMiles,
            estimatedLiveReimbUsd = liveReimbUsd,
            targetClinicName = targetClinic?.name ?: "No Shift Scheduled Today",
            targetShiftWindow = if (todayShift != null) {
                "${CommuteMath.formatTime12h(todayShift.startTime)}–${CommuteMath.formatTime12h(todayShift.endTime)}"
            } else {
                WeeklyGuardrails.ruleForDate(todayIso).label
            },
            smartLeaveBy12h = smartLeave12h,
            onRouteErrandsCount = onRoute.size,
            onRouteErrandsSummary = onRoute.take(2).joinToString(" · ") { "${it.title} (${it.forWho})" },
        )
    }
}

// ============================================================================
// 3. BATCH MONTHLY CLINIC ROTATION PAINTER + PAY & MILEAGE FORECASTER
// ============================================================================

data class MonthlyRotationForecast(
    val yearMonth: String,
    val scheduledShiftDays: Int,
    val regularHours: Double,
    val overtimeHours: Double,
    val projectedGrossWagesUsd: Double,
    val totalKiaMiles: Double,
    val reimbursableMiles: Double,
    val projectedMileageReimbUsd: Double,
    val projectedCombinedGrossUsd: Double,
    val clinicCounts: List<Pair<String, Int>>,
)

object MonthlyRotationPainterEngine {

    /**
     * Builds a 6-row x 7-column Monday-first calendar grid for [yearMonth] ("YYYY-MM").
     * Null entries represent leading/trailing padding cells outside the target month.
     */
    fun buildMonthCalendarCells(yearMonthStr: String): List<LocalDate?> {
        val ym = runCatching { YearMonth.parse(yearMonthStr) }.getOrElse { YearMonth.now() }
        val firstDay = ym.atDay(1)
        // Monday = 0 .. Sunday = 6
        val leadBlanks = firstDay.dayOfWeek.value - 1
        val cells = ArrayList<LocalDate?>()
        repeat(leadBlanks) { cells.add(null) }
        for (d in 1..ym.lengthOfMonth()) {
            cells.add(ym.atDay(d))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }

    /**
     * Forecasts exact monthly wages ($21.96/hr straight + $32.94/hr weekly >40h FLSA OT)
     * and exact mileage reimbursement ($0.76/mi after -6.9 mi daily deduction; $0 for 5 local clinics)
     * from a map of `dateIso -> clinicId`.
     */
    fun forecastPaintedMonth(
        yearMonthStr: String,
        dateToClinicId: Map<String, String>,
        clinics: List<ClinicEntity>,
        netHoursPerShift: Double = 8.0,
        hourlyRateUsd: Double = CommuteMath.DEFAULT_HOURLY_RATE_USD,
        ratePerMileUsd: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
    ): MonthlyRotationForecast {
        val clinicMap = clinics.associateBy { it.id }
        val activeDays = dateToClinicId.entries
            .filter { it.key.startsWith(yearMonthStr) && it.value.isNotBlank() }
            .sortedBy { it.key }

        // Group shifts by Monday-to-Sunday workweek for exact FLSA 40h overtime calculation!
        val hoursByMonday = LinkedHashMap<LocalDate, Double>()
        var totalCarMi = 0.0
        var totalReimbMi = 0.0
        var totalReimbUsd = 0.0
        val counts = LinkedHashMap<String, Int>()

        for ((dateIso, cid) in activeDays) {
            val d = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: continue
            val monday = TimeClockMath.mondayOfWeek(d)
            hoursByMonday[monday] = (hoursByMonday[monday] ?: 0.0) + netHoursPerShift

            val clinic = clinicMap[cid]
            val rtMiles = if (clinic != null) Math.round(clinic.oneWayMiles * 2.0 * 10.0) / 10.0 else 0.0
            totalCarMi += rtMiles
            val rMi = CommuteMath.reimbursableMiles(rtMiles, deductionMiles, cid)
            val rUsd = CommuteMath.reimbursementDollars(rtMiles, deductionMiles, ratePerMileUsd, cid)
            totalReimbMi += rMi
            totalReimbUsd += rUsd
            val cName = clinic?.name ?: cid
            counts[cName] = (counts[cName] ?: 0) + 1
        }

        var regHrs = 0.0
        var otHrs = 0.0
        for (wkHrs in hoursByMonday.values) {
            val (r, o) = TimeClockMath.splitRegularAndOvertimeHours(wkHrs, 40.0)
            regHrs += r
            otHrs += o
        }

        val grossWages = Math.round(((regHrs * hourlyRateUsd) + (otHrs * hourlyRateUsd * 1.5)) * 100.0) / 100.0
        val cleanCarMi = Math.round(totalCarMi * 10.0) / 10.0
        val cleanReimbMi = Math.round(totalReimbMi * 10.0) / 10.0
        val cleanReimbUsd = Math.round(totalReimbUsd * 100.0) / 100.0
        val combined = Math.round((grossWages + cleanReimbUsd) * 100.0) / 100.0

        return MonthlyRotationForecast(
            yearMonth = yearMonthStr,
            scheduledShiftDays = activeDays.size,
            regularHours = Math.round(regHrs * 100.0) / 100.0,
            overtimeHours = Math.round(otHrs * 100.0) / 100.0,
            projectedGrossWagesUsd = grossWages,
            totalKiaMiles = cleanCarMi,
            reimbursableMiles = cleanReimbMi,
            projectedMileageReimbUsd = cleanReimbUsd,
            projectedCombinedGrossUsd = combined,
            clinicCounts = counts.entries.sortedByDescending { it.value }.map { it.key to it.value },
        )
    }
}

// ============================================================================
// 4. 2026 -> 2027 YEAR-END TAX, PAYROLL & SCOUTING DEDUCTION CLOSEOUT WIZARD
// ============================================================================

data class YearEndMasterTaxReport(
    val taxYear: Int,
    val totalWorkedHours: Double,
    val regularWorkedHours: Double,
    val overtimeWorkedHours: Double,
    val paidLeaveHours: Double,
    val estimatedW2GrossWagesUsd: Double,
    val distinctClinicsWorked: Int,
    val totalShiftCount: Int,
    val totalWorkKiaMiles: Double,
    val reimbursedWorkMiles: Double,
    val unreimbursedWorkMiles: Double,
    val totalEmployerMileageReimbUsd: Double,
    val tollsAndParkingUsd: Double,
    val scoutingVolunteerMiles: Double,
    val scoutingIrsMileageDeductionUsd: Double, // $0.14/mi IRS charitable rate
    val scoutingOutOfPocketExpensesUsd: Double,
    val totalScoutingCharitableDeductionUsd: Double,
    val kia2023BusinessUsePercent: Double?,
)

object YearEndCloseoutEngine {
    const val SETTINGS_KEY_ARCHIVED_YEARS_JSON = "v50ArchivedYearCloseoutsJson"
    const val SETTINGS_KEY_SCOUT_OOP_EXPENSES_JSON = "v50ScoutingOutOfPocketJson"
    const val IRS_CHARITABLE_RATE_PER_MILE = 0.14

    data class ScoutingOutOfPocketItem(
        val id: String,
        val dateIso: String,
        val description: String,
        val category: String, // "Uniform / Patches" | "Campout / Event" | "MB Supplies"
        val amountUsd: Double,
    )

    fun parseScoutingExpenses(rawJson: String?): List<ScoutingOutOfPocketItem> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val desc = Wave10JsonCodec.getString(obj, "description")
            if (id.isBlank() || desc.isBlank()) null
            else ScoutingOutOfPocketItem(
                id = id,
                dateIso = Wave10JsonCodec.getString(obj, "dateIso"),
                description = desc,
                category = Wave10JsonCodec.getString(obj, "category", "MB Supplies"),
                amountUsd = Wave10JsonCodec.getDouble(obj, "amountUsd", 0.0),
            )
        }
    }

    fun encodeScoutingExpenses(items: List<ScoutingOutOfPocketItem>): String =
        items.joinToString(",", "[", "]") { i ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(i.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(i.dateIso)}\"," +
                "\"description\":\"${Wave10JsonCodec.esc(i.description)}\"," +
                "\"category\":\"${Wave10JsonCodec.esc(i.category)}\"," +
                "\"amountUsd\":${String.format(Locale.US, "%.2f", i.amountUsd)}" +
                "}"
        }

    fun compileYearReport(
        taxYear: Int,
        timeEntries: List<TimeEntryEntity>,
        shifts: List<ShiftEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): YearEndMasterTaxReport {
        val prefix = "$taxYear-"
        val hourlyRate = settings["hourlyPayRateUsd"]?.toDoubleOrNull()
            ?: settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()
            ?: CommuteMath.DEFAULT_HOURLY_RATE_USD

        // 1. Worked hours & FLSA weekly overtime
        val yearEntries = timeEntries.filter { it.dateIso.startsWith(prefix) }
        val byMonday = yearEntries.groupBy { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrElse { LocalDate.of(taxYear, 1, 1) }
            TimeClockMath.mondayOfWeek(d)
        }
        var regHrs = 0.0
        var otHrs = 0.0
        for (wkList in byMonday.values) {
            val wkSec = wkList.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
            val wkHrs = TimeClockMath.decimalHours(wkSec)
            val (r, o) = TimeClockMath.splitRegularAndOvertimeHours(wkHrs, 40.0)
            regHrs += r
            otHrs += o
        }

        // Paid Leave (PTO / Holiday / Sick @ straight time)
        val paidLeaveSummary = PaidLeaveLedgerEngine.summarizeWindow(
            entries = PaidLeaveLedgerEngine.parseEntries(settings[PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON]),
            startIso = "$taxYear-01-01",
            endIso = "$taxYear-12-31",
            hourlyRate = hourlyRate,
        )

        val grossW2 = Math.round(
            ((regHrs * hourlyRate) + (otHrs * hourlyRate * 1.5) + paidLeaveSummary.straightTimePayUsd) * 100.0
        ) / 100.0

        // 2. Clinic Mileage (ReimbursementLedgerEngine + GPS Trips on non-shift dates)
        val yearShifts = shifts.filter { it.dateIso.startsWith(prefix) }
        val reimbSummary = ReimbursementLedgerEngine.summarizeScope(
            shifts = shifts,
            settings = settings,
            datePredicate = { it.startsWith(prefix) },
        )
        val shiftDates = yearShifts.map { it.dateIso }.toSet()
        val gpsTrips = BluetoothGpsTripEngine.parseTripsJson(settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON])
            .filter { it.dateIso.startsWith(prefix) }

        val extraWorkGpsTrips = gpsTrips.filter { it.tripCategory == "WORK_CLINIC" && it.dateIso !in shiftDates }
        val totalWorkCarMi = Math.round((reimbSummary.totalActualCarMiles + extraWorkGpsTrips.sumOf { it.gpsMiles }) * 10.0) / 10.0
        val totalReimbMi = Math.round((reimbSummary.totalReimbMiles + extraWorkGpsTrips.sumOf { it.reimbursableMiles }) * 10.0) / 10.0
        val unreimbWorkMi = Math.round((totalWorkCarMi - totalReimbMi).coerceAtLeast(0.0) * 10.0) / 10.0
        val totalReimbUsd = Math.round((reimbSummary.totalPayoutUsd + extraWorkGpsTrips.sumOf { it.reimbursementUsd }) * 100.0) / 100.0

        // Tolls & Parking
        val tollsUsd = Math.round(
            NetPayAndExpensePacketEngine.parseTolls(settings[NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON])
                .filter { it.dateIso.startsWith(prefix) }
                .sumOf { it.amountUsd } * 100.0
        ) / 100.0

        // 3. IRS Schedule A Scouting America Charitable Mileage ($0.14/mi) + Out-of-Pocket
        var manualScoutMi = 0.0
        for (obj in Wave10JsonCodec.splitTopLevelObjects(settings["scoutingTaxTripsJson"])) {
            if (Wave10JsonCodec.getString(obj, "dateIso").startsWith(prefix)) {
                manualScoutMi += Wave10JsonCodec.getDouble(obj, "roundTripMiles", 0.0).coerceAtLeast(0.0)
            }
        }
        val gpsScoutTrips = gpsTrips.filter { it.tripCategory == "SCOUTING" }
        val scoutMi = Math.round((manualScoutMi + gpsScoutTrips.sumOf { it.gpsMiles }) * 10.0) / 10.0
        val scoutMileDeductUsd = Math.round(scoutMi * IRS_CHARITABLE_RATE_PER_MILE * 100.0) / 100.0
        val scoutOopUsd = Math.round(
            parseScoutingExpenses(settings[SETTINGS_KEY_SCOUT_OOP_EXPENSES_JSON])
                .filter { it.dateIso.startsWith(prefix) }
                .sumOf { it.amountUsd } * 100.0
        ) / 100.0

        // 4. Optional Kia 2023 Business-Use % from Jan 1 -> Dec 31 odometer settings
        val janOdo = settings["v50Kia2023Jan1Odo_$taxYear"]?.toIntOrNull() ?: 0
        val decOdo = settings["v50Kia2023Dec31Odo_$taxYear"]?.toIntOrNull() ?: 0
        val bizPct = if (decOdo > janOdo && (decOdo - janOdo) > 0) {
            Math.round(((totalWorkCarMi / (decOdo - janOdo).toDouble()) * 100.0).coerceIn(0.0, 100.0) * 10.0) / 10.0
        } else null

        val distinctClinics = (
            yearShifts.map { it.clinicId } +
                yearEntries.map { it.clinicId }.filter { it != "admin" } +
                gpsTrips.map { it.matchedClinicId }.filter { it.isNotBlank() }
            ).distinct().size

        return YearEndMasterTaxReport(
            taxYear = taxYear,
            totalWorkedHours = Math.round((regHrs + otHrs) * 100.0) / 100.0,
            regularWorkedHours = Math.round(regHrs * 100.0) / 100.0,
            overtimeWorkedHours = Math.round(otHrs * 100.0) / 100.0,
            paidLeaveHours = paidLeaveSummary.totalPaidLeaveHours,
            estimatedW2GrossWagesUsd = grossW2,
            distinctClinicsWorked = distinctClinics,
            totalShiftCount = maxOf(yearShifts.size, yearEntries.map { it.dateIso }.distinct().size),
            totalWorkKiaMiles = totalWorkCarMi,
            reimbursedWorkMiles = totalReimbMi,
            unreimbursedWorkMiles = unreimbWorkMi,
            totalEmployerMileageReimbUsd = totalReimbUsd,
            tollsAndParkingUsd = tollsUsd,
            scoutingVolunteerMiles = scoutMi,
            scoutingIrsMileageDeductionUsd = scoutMileDeductUsd,
            scoutingOutOfPocketExpensesUsd = scoutOopUsd,
            totalScoutingCharitableDeductionUsd = Math.round((scoutMileDeductUsd + scoutOopUsd) * 100.0) / 100.0,
            kia2023BusinessUsePercent = bizPct,
        )
    }

    fun exportCsvSummary(report: YearEndMasterTaxReport): String = buildString {
        appendLine("Category,Metric,Value")
        appendLine("Tax Year,Year,${report.taxYear}")
        appendLine("Payroll,Regular Worked Hours ($21.96/hr),${report.regularWorkedHours}")
        appendLine("Payroll,FLSA Overtime Hours ($32.94/hr),${report.overtimeWorkedHours}")
        appendLine("Payroll,Paid Leave / PTO / Holiday Hours,${report.paidLeaveHours}")
        appendLine("Payroll,Estimated W-2 Gross Wages (USD),${String.format(Locale.US, "%.2f", report.estimatedW2GrossWagesUsd)}")
        appendLine("Clinic Mileage,Distinct Dermatology Partners Offices Worked,${report.distinctClinicsWorked}")
        appendLine("Clinic Mileage,Total Kia Work Miles Driven,${report.totalWorkKiaMiles}")
        appendLine("Clinic Mileage,Employer Reimbursed Miles ($0.76/mi),${report.reimbursedWorkMiles}")
        appendLine("Clinic Mileage,Unreimbursed Local & Deducted Work Miles,${report.unreimbursedWorkMiles}")
        appendLine("Clinic Mileage,Total Employer Mileage Reimbursement (USD),${String.format(Locale.US, "%.2f", report.totalEmployerMileageReimbUsd)}")
        appendLine("Travel Expenses,PA Turnpike Tolls & Parking (USD),${String.format(Locale.US, "%.2f", report.tollsAndParkingUsd)}")
        appendLine("Scouting Charitable,Volunteer Scouting Miles ($0.14/mi IRS),${report.scoutingVolunteerMiles}")
        appendLine("Scouting Charitable,IRS Charitable Mileage Deduction (USD),${String.format(Locale.US, "%.2f", report.scoutingIrsMileageDeductionUsd)}")
        appendLine("Scouting Charitable,Out-of-Pocket Scouting Volunteer Expenses (USD),${String.format(Locale.US, "%.2f", report.scoutingOutOfPocketExpensesUsd)}")
        appendLine("Scouting Charitable,Total Schedule A Scouting Charitable Deduction (USD),${String.format(Locale.US, "%.2f", report.totalScoutingCharitableDeductionUsd)}")
        if (report.kia2023BusinessUsePercent != null) {
            appendLine("Vehicle,2023 Kia Soul Business Use Percentage,${report.kia2023BusinessUsePercent}%")
        }
    }
}

// ============================================================================
// 5. EAGLE SCOUT SERVICE PROJECT WORKBOOK & 3-PART BLUE CARD STUDIO
// ============================================================================

data class EagleWorkdayLogEntry(
    val id: String,
    val dateIso: String,
    val activityNote: String,
    val candidateHours: Double, // Scout's own planning/leadership hours
    val youthHours: Double,     // Other youth Scouts / friends
    val adultHours: Double,     // Adult Scouters / parents
) {
    val totalHours: Double
        get() = Math.round((candidateHours + youthHours + adultHours) * 10.0) / 10.0
}

data class EagleMaterialCostItem(
    val id: String,
    val itemName: String,
    val sourceOrDonor: String,
    val costUsd: Double,
)

data class EagleProjectWorkbookState(
    val scoutKey: String, // "aubree" | "chase"
    val projectTitle: String = "",
    val beneficiaryName: String = "",
    val beneficiaryRep: String = "",
    val unitLeaderApprovalDate: String = "",
    val committeeApprovalDate: String = "",
    val beneficiaryApprovalDate: String = "",
    val councilDistrictApprovalDate: String = "",
    val finalCompletionSignOffDate: String = "",
    val workdayLogs: List<EagleWorkdayLogEntry> = emptyList(),
    val materials: List<EagleMaterialCostItem> = emptyList(),
) {
    val totalCandidateHours: Double
        get() = Math.round(workdayLogs.sumOf { it.candidateHours } * 10.0) / 10.0
    val totalYouthHours: Double
        get() = Math.round(workdayLogs.sumOf { it.youthHours } * 10.0) / 10.0
    val totalAdultHours: Double
        get() = Math.round(workdayLogs.sumOf { it.adultHours } * 10.0) / 10.0
    val grandTotalHours: Double
        get() = Math.round((totalCandidateHours + totalYouthHours + totalAdultHours) * 10.0) / 10.0
    val totalMaterialsUsd: Double
        get() = Math.round(materials.sumOf { it.costUsd } * 100.0) / 100.0
    val approvalsCompletedCount: Int
        get() = listOf(
            unitLeaderApprovalDate,
            committeeApprovalDate,
            beneficiaryApprovalDate,
            councilDistrictApprovalDate,
            finalCompletionSignOffDate,
        ).count { it.isNotBlank() }
}

object EagleProjectWorkbookEngine {

    fun settingsKeyFor(scoutKey: String): String =
        "v50EagleWorkbook_${scoutKey.lowercase(Locale.US)}_json"

    private fun extractNestedArray(rawJson: String, key: String): String {
        val needle = "\"$key\""
        val idx = rawJson.indexOf(needle)
        if (idx < 0) return "[]"
        var i = idx + needle.length
        while (i < rawJson.length && rawJson[i] != '[') i++
        if (i >= rawJson.length) return "[]"
        val start = i
        var depth = 0
        var inStr = false
        var esc = false
        while (i < rawJson.length) {
            val c = rawJson[i]
            if (inStr) {
                if (esc) esc = false
                else if (c == '\\') esc = true
                else if (c == '"') inStr = false
            } else {
                if (c == '"') inStr = true
                else if (c == '[') depth++
                else if (c == ']') {
                    depth--
                    if (depth == 0) return rawJson.substring(start, i + 1)
                }
            }
            i++
        }
        return "[]"
    }

    fun parseWorkbookJson(rawJson: String?, scoutKey: String): EagleProjectWorkbookState {
        val cleanKey = scoutKey.lowercase(Locale.US)
        if (rawJson.isNullOrBlank()) return EagleProjectWorkbookState(scoutKey = cleanKey)

        val logsArr = extractNestedArray(rawJson, "workdayLogs")
        val logs = Wave10JsonCodec.splitTopLevelObjects(logsArr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            if (id.isBlank()) null
            else EagleWorkdayLogEntry(
                id = id,
                dateIso = Wave10JsonCodec.getString(obj, "dateIso"),
                activityNote = Wave10JsonCodec.getString(obj, "activityNote"),
                candidateHours = Wave10JsonCodec.getDouble(obj, "candidateHours", 0.0),
                youthHours = Wave10JsonCodec.getDouble(obj, "youthHours", 0.0),
                adultHours = Wave10JsonCodec.getDouble(obj, "adultHours", 0.0),
            )
        }

        val matsArr = extractNestedArray(rawJson, "materials")
        val mats = Wave10JsonCodec.splitTopLevelObjects(matsArr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val name = Wave10JsonCodec.getString(obj, "itemName")
            if (id.isBlank() || name.isBlank()) null
            else EagleMaterialCostItem(
                id = id,
                itemName = name,
                sourceOrDonor = Wave10JsonCodec.getString(obj, "sourceOrDonor"),
                costUsd = Wave10JsonCodec.getDouble(obj, "costUsd", 0.0),
            )
        }

        return EagleProjectWorkbookState(
            scoutKey = cleanKey,
            projectTitle = Wave10JsonCodec.getString(rawJson, "projectTitle"),
            beneficiaryName = Wave10JsonCodec.getString(rawJson, "beneficiaryName"),
            beneficiaryRep = Wave10JsonCodec.getString(rawJson, "beneficiaryRep"),
            unitLeaderApprovalDate = Wave10JsonCodec.getString(rawJson, "unitLeaderApprovalDate"),
            committeeApprovalDate = Wave10JsonCodec.getString(rawJson, "committeeApprovalDate"),
            beneficiaryApprovalDate = Wave10JsonCodec.getString(rawJson, "beneficiaryApprovalDate"),
            councilDistrictApprovalDate = Wave10JsonCodec.getString(rawJson, "councilDistrictApprovalDate"),
            finalCompletionSignOffDate = Wave10JsonCodec.getString(rawJson, "finalCompletionSignOffDate"),
            workdayLogs = logs,
            materials = mats,
        )
    }

    fun encodeWorkbookJson(wb: EagleProjectWorkbookState): String {
        val logsJson = wb.workdayLogs.joinToString(",", "[", "]") { l ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(l.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(l.dateIso)}\"," +
                "\"activityNote\":\"${Wave10JsonCodec.esc(l.activityNote)}\"," +
                "\"candidateHours\":${String.format(Locale.US, "%.1f", l.candidateHours)}," +
                "\"youthHours\":${String.format(Locale.US, "%.1f", l.youthHours)}," +
                "\"adultHours\":${String.format(Locale.US, "%.1f", l.adultHours)}" +
                "}"
        }
        val matsJson = wb.materials.joinToString(",", "[", "]") { m ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(m.id)}\"," +
                "\"itemName\":\"${Wave10JsonCodec.esc(m.itemName)}\"," +
                "\"sourceOrDonor\":\"${Wave10JsonCodec.esc(m.sourceOrDonor)}\"," +
                "\"costUsd\":${String.format(Locale.US, "%.2f", m.costUsd)}" +
                "}"
        }
        return "{" +
            "\"scoutKey\":\"${Wave10JsonCodec.esc(wb.scoutKey)}\"," +
            "\"projectTitle\":\"${Wave10JsonCodec.esc(wb.projectTitle)}\"," +
            "\"beneficiaryName\":\"${Wave10JsonCodec.esc(wb.beneficiaryName)}\"," +
            "\"beneficiaryRep\":\"${Wave10JsonCodec.esc(wb.beneficiaryRep)}\"," +
            "\"unitLeaderApprovalDate\":\"${Wave10JsonCodec.esc(wb.unitLeaderApprovalDate)}\"," +
            "\"committeeApprovalDate\":\"${Wave10JsonCodec.esc(wb.committeeApprovalDate)}\"," +
            "\"beneficiaryApprovalDate\":\"${Wave10JsonCodec.esc(wb.beneficiaryApprovalDate)}\"," +
            "\"councilDistrictApprovalDate\":\"${Wave10JsonCodec.esc(wb.councilDistrictApprovalDate)}\"," +
            "\"finalCompletionSignOffDate\":\"${Wave10JsonCodec.esc(wb.finalCompletionSignOffDate)}\"," +
            "\"workdayLogs\":$logsJson," +
            "\"materials\":$matsJson" +
            "}"
    }
}

// ============================================================================
// 6. FAMILY SEASON SCHEDULE IMPORTER & CARPOOL / DRIVER CONFLICT SOLVER
// ============================================================================

data class ParsedSeasonEventDraft(
    val dateIso: String,
    val lane: String, // "aubree" | "chase" | "football" | "alyssa"
    val subtag: String,
    val title: String,
    val notes: String,
)

data class EveningCarpoolConflictDay(
    val dateIso: String,
    val weekdayLabel: String,
    val guardrailNotice: String, // e.g., "Frontier District Roundtable" | "Scouts Night" | ""
    val chadClinicLabel: String, // e.g., "Chad @ Lancaster until 4:30 PM" | ""
    val events: List<FamilyItemEntity>,
)

object SeasonScheduleAndCarpoolConflictEngine {

    const val SETTINGS_KEY_CARPOOL_MAP_JSON = "v50CarpoolAssignmentsJson"

    val DRIVER_OPTIONS = listOf(
        "CHAD_2023" to "Chad (2023 Soul)",
        "ALYSSA_2016" to "Alyssa (2016 Soul)",
        "DONNA_CARPOOL" to "Mom (Donna) / Carpool",
    )

    /**
     * Parses multi-line team schedule emails/texts into structured Family Hub schedule rows.
     * Supports ISO dates (`2027-04-12`), US slash dates (`4/12/2027`, `04/12`), and Month-Day (`Apr 12`, `May 3`).
     */
    fun parseRawSeasonScheduleText(
        rawText: String,
        defaultLane: String = "aubree",
        defaultSubtag: String = "Softball",
        referenceYear: Int = LocalDate.now().year,
    ): List<ParsedSeasonEventDraft> {
        if (rawText.isBlank()) return emptyList()
        val monthMap = mapOf(
            "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
            "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
        )
        val isoRegex = Regex("""\b(20\d{2})-(\d{1,2})-(\d{1,2})\b""")
        val slashRegex = Regex("""\b(\d{1,2})/(\d{1,2})(?:/(20\d{2}|\d{2}))?\b""")
        val wordMonthRegex = Regex("""\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?\s+(\d{1,2})(?:,?\s*(20\d{2}))?\b""", RegexOption.IGNORE_CASE)
        val timeRegex = Regex("""\b(\d{1,2}:\d{2}\s*(?:AM|PM|am|pm)?|\d{1,2}\s*(?:AM|PM|am|pm))\b""")

        val out = ArrayList<ParsedSeasonEventDraft>()
        for (rawLine in rawText.lines()) {
            val line = rawLine.trim().trimStart('-', '•', '*')
            if (line.length < 5) continue

            var dateIso: String? = null
            var stripped = line

            val mIso = isoRegex.find(line)
            if (mIso != null) {
                val y = mIso.groupValues[1].toInt()
                val mo = mIso.groupValues[2].toInt()
                val da = mIso.groupValues[3].toInt()
                dateIso = runCatching { LocalDate.of(y, mo, da).toString() }.getOrNull()
                stripped = line.removeRange(mIso.range).trim()
            } else {
                val mSlash = slashRegex.find(line)
                if (mSlash != null) {
                    val mo = mSlash.groupValues[1].toIntOrNull() ?: 0
                    val da = mSlash.groupValues[2].toIntOrNull() ?: 0
                    val yrRaw = mSlash.groupValues[3]
                    val yr = when {
                        yrRaw.length == 4 -> yrRaw.toInt()
                        yrRaw.length == 2 -> 2000 + yrRaw.toInt()
                        else -> referenceYear
                    }
                    if (mo in 1..12 && da in 1..31) {
                        dateIso = runCatching { LocalDate.of(yr, mo, da).toString() }.getOrNull()
                        stripped = line.removeRange(mSlash.range).trim()
                    }
                } else {
                    val mWord = wordMonthRegex.find(line)
                    if (mWord != null) {
                        val key = mWord.groupValues[1].take(3).lowercase(Locale.US)
                        val mo = monthMap[key] ?: 0
                        val da = mWord.groupValues[2].toIntOrNull() ?: 0
                        val yr = mWord.groupValues[3].toIntOrNull() ?: referenceYear
                        if (mo in 1..12 && da in 1..31) {
                            dateIso = runCatching { LocalDate.of(yr, mo, da).toString() }.getOrNull()
                            stripped = line.removeRange(mWord.range).trim()
                        }
                    }
                }
            }

            if (dateIso == null) continue

            val timeHit = timeRegex.find(stripped)?.value?.trim().orEmpty()
            val lower = line.lowercase(Locale.US)
            val lane = when {
                lower.contains("chase") || lower.contains("baseball") -> "chase"
                lower.contains("bicyfl") || lower.contains("football") -> "football"
                lower.contains("aubree") || lower.contains("softball") || lower.contains("band") -> "aubree"
                else -> defaultLane
            }
            val subtag = when {
                lower.contains("band") -> "Marching Band"
                lower.contains("softball") -> "Softball"
                lower.contains("baseball") -> "Baseball"
                lower.contains("bicyfl") || lower.contains("football") -> "BICYFL Football"
                else -> defaultSubtag
            }

            val cleanTitle = stripped
                .trimStart(':', '-', '–', '—', '|', ',', ' ')
                .ifBlank { "$subtag Event" }

            out.add(
                ParsedSeasonEventDraft(
                    dateIso = dateIso,
                    lane = lane,
                    subtag = subtag,
                    title = cleanTitle,
                    notes = if (timeHit.isNotBlank() && !cleanTitle.contains(timeHit)) "Start: $timeHit" else "",
                )
            )
        }
        return out
    }

    /**
     * Detects upcoming dates where 2+ youth/family schedule items collide on the same day,
     * OR where a youth game/practice collides with Wednesday Frontier Roundtable,
     * Thursday Scouts Night, or a long-distance Dermatology Partners shift!
     */
    fun detectCarpoolConflicts(
        familyItems: List<FamilyItemEntity>,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        fromDateIso: String = LocalDate.now().toString(),
    ): List<EveningCarpoolConflictDay> {
        val clinicMap = clinics.associateBy { it.id }
        val datedOpen = familyItems
            .filter { !it.completed && it.dueDateIso >= fromDateIso && it.lane in setOf("aubree", "chase", "football", "alyssa") }
            .groupBy { it.dueDateIso }

        val conflicts = ArrayList<EveningCarpoolConflictDay>()
        for ((dateIso, items) in datedOpen.entries.sortedBy { it.key }) {
            val d = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: continue
            val guardrailNotice = when (d.dayOfWeek) {
                DayOfWeek.WEDNESDAY -> "Wed Frontier District Roundtable"
                DayOfWeek.THURSDAY -> "Thu Scouts Night"
                else -> ""
            }
            val dayShift = shifts.firstOrNull { it.dateIso == dateIso }
            val shiftClinic = dayShift?.let { clinicMap[it.clinicId] }
            val lateOrFarClinic = if (dayShift != null && shiftClinic != null && (shiftClinic.estDriveMinutes >= 40 || dayShift.endTime >= "16:30")) {
                "Chad @ ${shiftClinic.name} until ${CommuteMath.formatTime12h(dayShift.endTime)} (~${shiftClinic.estDriveMinutes}m drive)"
            } else ""

            // Flag if 2+ family/kid events on same day OR 1+ kid event on Wed Roundtable / Thu Scouts Night / Far Clinic Day
            if (items.size >= 2 || (items.isNotEmpty() && (guardrailNotice.isNotBlank() || lateOrFarClinic.isNotBlank()))) {
                conflicts.add(
                    EveningCarpoolConflictDay(
                        dateIso = dateIso,
                        weekdayLabel = d.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)),
                        guardrailNotice = guardrailNotice,
                        chadClinicLabel = lateOrFarClinic,
                        events = items,
                    )
                )
            }
        }
        return conflicts
    }

    fun parseAssignmentsMap(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (obj in Wave10JsonCodec.splitTopLevelObjects(rawJson)) {
            val itemId = Wave10JsonCodec.getString(obj, "itemId")
            val driver = Wave10JsonCodec.getString(obj, "driver")
            if (itemId.isNotBlank() && driver.isNotBlank()) {
                out[itemId] = driver
            }
        }
        return out
    }

    fun encodeAssignmentsMap(map: Map<String, String>): String =
        map.entries.joinToString(",", "[", "]") { (k, v) ->
            "{\"itemId\":\"${Wave10JsonCodec.esc(k)}\",\"driver\":\"${Wave10JsonCodec.esc(v)}\"}"
        }
}

// ============================================================================
// 7. v5.1.0 ORGANIZATION SECTION ISOLATION & DAY-AWARE WORK vs DRIVING ENGINE
// ============================================================================

object OrganizationSectionEngine {
    const val SECTION_TODAY = "TODAY"
    const val SECTION_WORK = "WORK"
    const val SECTION_DRIVING = "DRIVING"
    const val SECTION_SCOUTING = "SCOUTING"
    const val SECTION_FAMILY = "FAMILY"
    const val SECTION_JOURNAL = "JOURNAL"

    /**
     * Returns true when Chad has a scheduled Dermatology Partners clinic shift on [dateIso]
     * OR has an active / logged time-clock punch on [dateIso].
     * When false, the primary navigation automatically promotes the clean Off-Day "Driving"
     * section in place of "Work" (while keeping Work 1 tap away for advance shift planning).
     */
    fun isScheduledToWorkOnDate(
        dateIso: String,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
    ): Boolean {
        return shifts.any { it.dateIso == dateIso } ||
            timeEntries.any { it.isActive || it.dateIso == dateIso }
    }

    fun resolvePrimaryWorkOrDrivingSection(
        dateIso: String,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
    ): String = if (isScheduledToWorkOnDate(dateIso, shifts, timeEntries)) SECTION_WORK else SECTION_DRIVING
}
