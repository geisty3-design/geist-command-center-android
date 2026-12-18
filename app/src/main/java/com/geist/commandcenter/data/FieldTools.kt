package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoCoord(val lat: Double, val lon: Double)

data class NearbyClinicMatch(
    val clinicId: String,
    val clinicName: String,
    val distanceMiles: Double,
)

object ClinicGeoRadar {
    // Birdsboro, PA 19508 Home Origin
    val BIRDSBORO_HOME = GeoCoord(40.2637, -75.8041)

    // Arrival radius (0.65 mi) & departure radius (0.85 mi) for 1-tap Clock In / Out prompts
    const val ARRIVAL_RADIUS_MILES = 0.65
    const val DEPARTURE_RADIUS_MILES = 0.85

    // Approximate coordinates for all 51 PA / DE / MD Dermatology Partners locations (used for GPS arrival & live NOAA/Open-Meteo weather)
    private val COORDS: Map<String, GeoCoord> = mapOf(
        "douglassville" to GeoCoord(40.2568, -75.7363),
        "exeter" to GeoCoord(40.3198, -75.8624),
        "pottstown" to GeoCoord(40.2464, -75.6115),
        "wyomissing" to GeoCoord(40.3304, -75.9660),
        "west-lawn" to GeoCoord(40.3248, -75.9955),
        "exton" to GeoCoord(40.0440, -75.6290),
        "oaks" to GeoCoord(40.1282, -75.4552),
        "kutztown" to GeoCoord(40.5184, -75.7885),
        "king-of-prussia" to GeoCoord(40.0895, -75.3910),
        "west-chester" to GeoCoord(39.9696, -75.5934),
        "macungie" to GeoCoord(40.5284, -75.5455),
        "lansdale" to GeoCoord(40.2429, -75.2846),
        "plymouth-meeting" to GeoCoord(40.1065, -75.2804),
        "lancaster" to GeoCoord(40.0548, -76.3578),
        "bryn-mawr" to GeoCoord(40.0148, -75.3168),
        "roxborough" to GeoCoord(40.0329, -75.2215),
        "whitehall" to GeoCoord(40.6354, -75.4924),
        "schnecksville" to GeoCoord(40.6687, -75.6085),
        "drexel-hill" to GeoCoord(39.9471, -75.2924),
        "laurys-station" to GeoCoord(40.7204, -75.5290),
        "hatboro" to GeoCoord(40.1807, -75.1074),
        "annville" to GeoCoord(40.3301, -76.5105),
        "ridley-park" to GeoCoord(39.8821, -75.3249),
        "doylestown" to GeoCoord(40.3282, -75.1077),
        "south-philly" to GeoCoord(39.9255, -75.1695),
        "port-richmond" to GeoCoord(39.9885, -75.1080),
        "lexington-park" to GeoCoord(40.0558, -75.0496),
        "nephi" to GeoCoord(40.0835, -75.0265),
        "bensalem-bristol" to GeoCoord(40.1296, -74.9465),
        "torresdale" to GeoCoord(40.0830, -74.9850),
        "bensalem-street" to GeoCoord(40.1068, -74.9498),
        "newtown" to GeoCoord(40.2335, -74.9318),
        "york-pine-grove" to GeoCoord(39.9315, -76.6880),
        "oxford-valley" to GeoCoord(40.1856, -74.8732),
        "york-powder-mill" to GeoCoord(39.9225, -76.6960),
        "yardley-floral-vale" to GeoCoord(40.2215, -74.8648),
        "hanover" to GeoCoord(39.8215, -76.9810),
        "east-stroudsburg" to GeoCoord(41.0012, -75.1815),
        "lewisburg" to GeoCoord(40.9645, -76.8844),
        "chambersburg" to GeoCoord(39.9592, -77.6415),
        "hockessin-de" to GeoCoord(39.7865, -75.6924),
        "north-wilmington-de" to GeoCoord(39.8065, -75.5468),
        "newark-de" to GeoCoord(39.6795, -75.7165),
        "middletown-de" to GeoCoord(39.4495, -75.7168),
        "dover-governors-de" to GeoCoord(39.1492, -75.5275),
        "dover-wolf-creek-de" to GeoCoord(39.1725, -75.5410),
        "lewes-de" to GeoCoord(38.7712, -75.1435),
        "sparks-md" to GeoCoord(39.5315, -76.6525),
        "westminster-md" to GeoCoord(39.5665, -76.9845),
        "owings-mills-md" to GeoCoord(39.4205, -76.7805),
        "catonsville-md" to GeoCoord(39.2721, -76.7318),
    )

    fun coordForClinic(clinicId: String): GeoCoord =
        COORDS[clinicId] ?: BIRDSBORO_HOME

    fun milesBetween(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusMiles = 3958.8
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return Math.round(earthRadiusMiles * c * 100.0) / 100.0
    }

    fun findNearestClinic(
        lat: Double,
        lon: Double,
        clinics: List<ClinicEntity>,
    ): NearbyClinicMatch? {
        if (clinics.isEmpty()) return null
        return clinics
            .map { c ->
                val coord = coordForClinic(c.id)
                NearbyClinicMatch(
                    clinicId = c.id,
                    clinicName = c.name,
                    distanceMiles = milesBetween(lat, lon, coord.lat, coord.lon),
                )
            }
            .minByOrNull { it.distanceMiles }
    }
}

object CredentialMath {
    enum class Status { VALID, DUE_SOON, EXPIRED, UNSET }

    fun evaluateExpiration(expirationDateIso: String, today: LocalDate = LocalDate.now()): Pair<Status, Long> {
        if (expirationDateIso.isBlank()) return Status.UNSET to 0L
        val exp = runCatching { LocalDate.parse(expirationDateIso.trim()) }.getOrNull() ?: return Status.UNSET to 0L
        val daysLeft = ChronoUnit.DAYS.between(today, exp)
        val status = when {
            daysLeft < 0 -> Status.EXPIRED
            daysLeft <= 60 -> Status.DUE_SOON
            else -> Status.VALID
        }
        return status to daysLeft
    }
}

object BlueCardMessageBuilder {
    private val niceDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d")

    fun nextOpenCounselingDates(fromDate: LocalDate = LocalDate.now(), count: Int = 3): List<LocalDate> {
        val list = mutableListOf<LocalDate>()
        var cursor = fromDate.plusDays(1)
        while (list.size < count) {
            if (WeeklyGuardrails.ruleFor(cursor.dayOfWeek).allowed) {
                list.add(cursor)
            }
            cursor = cursor.plusDays(1)
        }
        return list
    }

    fun buildYptCompliantProgressMessage(
        scoutName: String,
        troop: String,
        badge: MeritBadgeEntity,
        donePrereqs: List<String>,
        statusLabel: String,
        fromDate: LocalDate = LocalDate.now(),
    ): String {
        val allPrereqs = badge.prerequisitesList()
        val remaining = allPrereqs.filterNot { it in donePrereqs }
        val openDates = nextOpenCounselingDates(fromDate, 3).joinToString(", ") { it.format(niceDateFmt) }
        val troopTag = if (troop.isNotBlank()) " ($troop)" else ""

        return buildString {
            appendLine("Hi $scoutName$troopTag & Parent/Leader,")
            appendLine()
            appendLine("Here is your Scouting America ${badge.name} Merit Badge update (Status: $statusLabel):")
            if (donePrereqs.isNotEmpty()) {
                appendLine("• Completed Prerequisites:")
                donePrereqs.forEach { appendLine("  ✓ $it") }
            }
            if (remaining.isNotEmpty()) {
                appendLine("• Remaining Prerequisites to Review:")
                remaining.forEach { appendLine("  ○ $it") }
            } else {
                appendLine("• All listed prerequisites are checked off and ready for final sign-off review!")
            }
            appendLine()
            appendLine("Next open Merit Badge counseling days (Mon / Tue / Sat): $openDates.")
            appendLine()
            append("(Youth Protection Reminder: Per Scouting America two-deep leadership, please keep a parent/guardian or unit leader copied on all replies.)")
        }
    }
}

object PayrollExportFormatter {
    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\"", "\"\"")
        return if (clean.contains(",") || clean.contains("\"") || clean.contains("\n")) "\"$clean\"" else clean
    }

    fun buildTimesheetCsv(
        entries: List<TimeEntryEntity>,
        clinicNameLookup: (String) -> String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Location,Clock In,Clock Out,Break (min),Net Hours,Status,Notes")
        entries
            .sortedWith(compareBy<TimeEntryEntity> { it.dateIso }.thenBy { it.clockInTime })
            .forEach { e ->
                val sec = TimeClockMath.netWorkedSeconds(e, nowEpochMs)
                val hrs = String.format(Locale.US, "%.2f", TimeClockMath.decimalHours(sec))
                val brk = TimeClockMath.totalBreakMinutes(e, nowEpochMs)
                val status = if (e.isActive) "ACTIVE" else "COMPLETED"
                sb.appendLine(
                    listOf(
                        e.dateIso,
                        csvEscape(clinicNameLookup(e.clinicId)),
                        e.clockInTime,
                        e.clockOutTime.ifBlank { "ACTIVE" },
                        brk.toString(),
                        hrs,
                        status,
                        csvEscape(e.notes),
                    ).joinToString(",")
                )
            }
        return sb.toString()
    }

    fun buildMileageExpenseCsv(
        shifts: List<ShiftEntity>,
        clinicNameLookup: (String) -> String,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Clinic,Car Round-Trip Miles,Base Deduction,Reimbursable Miles,Rate Per Mile,Reimbursement USD,Policy Rule,Notes")
        shifts
            .sortedBy { it.dateIso }
            .forEach { s ->
                val eligible = CommuteMath.isClinicReimbursable(s.clinicId)
                val reimbMi = CommuteMath.reimbursableMiles(s.roundTripMiles, deductionMiles, s.clinicId)
                val usd = CommuteMath.reimbursementDollars(s.roundTripMiles, deductionMiles, ratePerMile, s.clinicId)
                val rule = if (eligible) "Eligible Travel Clinic" else "Excluded Home Office ($0.00)"
                sb.appendLine(
                    listOf(
                        s.dateIso,
                        csvEscape(clinicNameLookup(s.clinicId)),
                        String.format(Locale.US, "%.1f", s.roundTripMiles),
                        if (eligible) String.format(Locale.US, "%.1f", deductionMiles) else "0.0",
                        String.format(Locale.US, "%.1f", reimbMi),
                        String.format(Locale.US, "%.2f", ratePerMile),
                        String.format(Locale.US, "%.2f", usd),
                        csvEscape(rule),
                        csvEscape(s.notes),
                    ).joinToString(",")
                )
            }
        return sb.toString()
    }

    fun estimateGrossPay(
        regularHours: Double,
        overtimeHours: Double,
        hourlyRate: Double,
        overtimeMultiplier: Double = 1.5,
    ): Triple<Double, Double, Double> {
        if (hourlyRate <= 0.0) return Triple(0.0, 0.0, 0.0)
        val regPay = Math.round(regularHours.coerceAtLeast(0.0) * hourlyRate * 100.0) / 100.0
        val otPay = Math.round(overtimeHours.coerceAtLeast(0.0) * hourlyRate * overtimeMultiplier * 100.0) / 100.0
        val total = Math.round((regPay + otPay) * 100.0) / 100.0
        return Triple(regPay, otPay, total)
    }
}
