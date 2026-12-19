package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// ============================================================================
// 1. ROUTE CORRIDOR MOM (DONNA) ERRAND PAIRING & DANNY (SC) CATCH-UP RING
// ============================================================================

data class CorridorErrandPairing(
    val corridorLabel: String,
    val shiftDateIso: String,
    val clinicName: String,
    val openErrands: List<FamilyItemEntity>,
)

data class DannyCatchUpRingStatus(
    val daysSinceLastCatchUp: Int,
    val ringFraction: Float, // 0f..1f toward 14-day target
    val isDue: Boolean,
    val statusShort: String,
)

object CorridorAndCatchUpEngine {

    fun classifyCorridor(clinicId: String, routeNote: String = ""): String {
        val id = clinicId.lowercase(Locale.US)
        val rn = routeNote.lowercase(Locale.US)
        return when {
            id in setOf("douglassville", "pottstown", "limerick", "collegeville", "king-of-prussia", "paoli", "exton", "west-chester", "bryn-mawr", "phoenixville") ||
                rn.contains("422 e") -> "US-422 East"
            id in setOf("exeter", "wyomissing", "west-lawn", "shillington", "muhlenberg", "reading") ||
                rn.contains("422 w") -> "US-422 West · Reading"
            id in setOf("kutztown", "macungie", "schnecksville", "allentown", "bethlehem", "center-valley", "trexlertown", "quakertown") ||
                rn.contains("222 n") -> "US-222 North · Lehigh"
            id in setOf("lancaster", "hanover", "york", "lititz", "ephrata") ||
                rn.contains("222 s") -> "US-222 South · Lancaster"
            id in setOf("lewisburg", "selinsgrove", "danville", "bloomsburg", "state-college") ||
                rn.contains("i-80") || rn.contains("61") -> "Susquehanna North"
            else -> "I-176 / Turnpike South"
        }
    }

    fun pairDonnaErrandsWithUpcomingShifts(
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        familyItems: List<FamilyItemEntity>,
        today: LocalDate = LocalDate.now(),
    ): CorridorErrandPairing? {
        val openDonna = familyItems.filter { it.lane == "donna" && !it.completed }
        if (openDonna.isEmpty()) return null

        val clinicMap = clinics.associateBy { it.id }
        val todayIso = today.toString()
        val nextShift = shifts
            .filter { it.dateIso >= todayIso }
            .minByOrNull { it.dateIso }

        val clinic = nextShift?.let { clinicMap[it.clinicId] }
            ?: clinicMap["exeter"]
            ?: clinics.firstOrNull()
            ?: return null

        val corridor = classifyCorridor(clinic.id, clinic.routeNote)
        return CorridorErrandPairing(
            corridorLabel = corridor,
            shiftDateIso = nextShift?.dateIso ?: todayIso,
            clinicName = clinic.name,
            openErrands = openDonna.take(3),
        )
    }

    fun evaluateDannyCatchUp(
        lastCatchUpIso: String?,
        today: LocalDate = LocalDate.now(),
        cadenceDays: Int = 14,
    ): DannyCatchUpRingStatus {
        val parsed = lastCatchUpIso?.takeIf { it.isNotBlank() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        val days = if (parsed == null) cadenceDays else ChronoUnit.DAYS.between(parsed, today).toInt().coerceAtLeast(0)
        val frac = (days.toFloat() / cadenceDays.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        val due = days >= cadenceDays
        val short = when {
            parsed == null -> "Due Now"
            days == 0 -> "Today"
            due -> "${days}d · Call Danny"
            else -> "${days}d ago"
        }
        return DannyCatchUpRingStatus(
            daysSinceLastCatchUp = days,
            ringFraction = frac,
            isDue = due,
            statusShort = short,
        )
    }
}

// ============================================================================
// 2. SUNDAY NIGHT "WEEK-AHEAD READINESS RITUAL" SNAPSHOT ENGINE
// ============================================================================

data class WeekDayVisualTile(
    val dateIso: String,
    val dayShort: String,
    val dayNum: String,
    val primaryTag: String, // Clinic Name or Guardrail Short
    val secondaryTag: String, // Leave-By or Rhythm
    val hasShift: Boolean,
    val mbOpen: Boolean,
)

data class WeekAheadReadinessSnapshot(
    val weekRangeLabel: String,
    val days: List<WeekDayVisualTile>,
    val shiftCount: Int,
    val totalRoundTripMiles: Double,
    val estReimbursementUsd: Double,
    val kiaOilRemainingMiles: Int,
    val kiaReadyForWeek: Boolean,
    val mbSessionsBooked: Int,
    val openCounselingSlots: Int,
    val frontierUnitsDueCount: Int,
    val gearPackedCount: Int,
)

object WeekAheadReadinessEngine {

    private val shortFmt = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun build(
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        vehicles: List<VehicleEntity>,
        mbSessions: List<MbSessionEntity>,
        commissionerLogs: List<CommissionerLogEntity>,
        settings: Map<String, String>,
        referenceDate: LocalDate = LocalDate.now(),
    ): WeekAheadReadinessSnapshot {
        // On Sat/Sun preview the upcoming Mon..Sun week; Mon..Fri preview current/rolling Mon..Sun
        val startMonday = if (referenceDate.dayOfWeek == DayOfWeek.SUNDAY || referenceDate.dayOfWeek == DayOfWeek.SATURDAY) {
            var d = referenceDate
            while (d.dayOfWeek != DayOfWeek.MONDAY) d = d.plusDays(1)
            d
        } else {
            TimeClockMath.mondayOfWeek(referenceDate)
        }
        val endSunday = startMonday.plusDays(6)
        val rangeLabel = "${startMonday.format(shortFmt)} – ${endSunday.format(shortFmt)}"

        val clinicMap = clinics.associateBy { it.id }
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        var shiftCount = 0
        var totalMiles = 0.0
        var totalReimb = 0.0
        var mbCount = 0
        var openMbDays = 0

        val dayTiles = (0L..6L).map { offset ->
            val d = startMonday.plusDays(offset)
            val iso = d.toString()
            val rule = WeeklyGuardrails.ruleFor(d.dayOfWeek)
            val dayShift = shifts.firstOrNull { it.dateIso == iso }
            val dayMbs = mbSessions.count { it.dateIso == iso }
            mbCount += dayMbs
            if (rule.allowed && dayMbs == 0) openMbDays++

            if (dayShift != null) {
                shiftCount++
                totalMiles += dayShift.roundTripMiles
                totalReimb += CommuteMath.reimbursementDollars(dayShift.roundTripMiles, deduct, rate, dayShift.clinicId)
                val cName = clinicMap[dayShift.clinicId]?.name ?: dayShift.clinicId
                WeekDayVisualTile(
                    dateIso = iso,
                    dayShort = d.dayOfWeek.name.take(3),
                    dayNum = d.dayOfMonth.toString(),
                    primaryTag = cName,
                    secondaryTag = CommuteMath.formatTime12h(dayShift.leaveBy),
                    hasShift = true,
                    mbOpen = rule.allowed,
                )
            } else {
                WeekDayVisualTile(
                    dateIso = iso,
                    dayShort = d.dayOfWeek.name.take(3),
                    dayNum = d.dayOfMonth.toString(),
                    primaryTag = rule.shortLabel,
                    secondaryTag = if (dayMbs > 0) "$dayMbs MB" else if (rule.allowed) "Open" else "Locked",
                    hasShift = false,
                    mbOpen = rule.allowed,
                )
            }
        }

        val activeVid = settings["activeVehicleId"] ?: "kia-2023"
        val kia = vehicles.firstOrNull { it.id == activeVid } ?: vehicles.firstOrNull()
        val oilLeft = kia?.let { (it.oilIntervalMiles - (it.odometer - it.lastOilOdometer)).coerceAtLeast(0) } ?: 5000

        val thirtyDaysAgo = referenceDate.minusDays(30).toString()
        val unitsByLatest = commissionerLogs.groupBy { it.unitName.trim() }
        val staleUnits = unitsByLatest.count { (_, logs) ->
            val newest = logs.maxOfOrNull { it.contactDateIso }.orEmpty()
            newest < thirtyDaysAgo
        }

        val gearCount = settings["shiftPackReadyPipe"].orEmpty()
            .split("||")
            .count { it.isNotBlank() }

        return WeekAheadReadinessSnapshot(
            weekRangeLabel = rangeLabel,
            days = dayTiles,
            shiftCount = shiftCount,
            totalRoundTripMiles = Math.round(totalMiles * 10.0) / 10.0,
            estReimbursementUsd = Math.round(totalReimb * 100.0) / 100.0,
            kiaOilRemainingMiles = oilLeft,
            kiaReadyForWeek = oilLeft.toDouble() > (totalMiles + 250.0),
            mbSessionsBooked = mbCount,
            openCounselingSlots = openMbDays,
            frontierUnitsDueCount = staleUnits,
            gearPackedCount = gearCount,
        )
    }
}
