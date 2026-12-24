package com.geist.commandcenter.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

// ============================================================================
// VERSION 4.1.0 — HANDS-FREE KIA BLUETOOTH-TO-GPS AUTO-MILEAGE & ROUTE INTAKE
// 100% Pure Kotlin (zero org.json dependency so 100% of breadcrumb jitter filtering,
// polyline encoding, 51-clinic + Birdsboro 19508 start/end snapping, once-per-day
// -6.9 mi deduction across multi-leg drives, Dual-Kia Bluetooth matching, and GPX
// route export run in JVM JUnit AND share 1:1 JSON schema with Web PWA!).
// ============================================================================

data class GpsBreadcrumb(
    val lat: Double,
    val lon: Double,
    val epochMs: Long,
    val accuracyMeters: Float = 8f,
    val speedMph: Double = 0.0,
)

data class ActiveGpsDriveSnapshot(
    val tripId: String,
    val vehicleId: String,
    val triggerSource: String, // "BLUETOOTH_AUTO" | "MANUAL_GPS"
    val bluetoothDeviceName: String,
    val startedAtEpochMs: Long,
    val totalMiles: Double,
    val currentSpeedMph: Double,
    val breadcrumbCount: Int,
    val startLat: Double,
    val startLon: Double,
    val lastLat: Double,
    val lastLon: Double,
    val startPlaceLabel: String,
    val currentNearestLabel: String,
    val recentPoints: List<Pair<Double, Double>>,
)

data class GpsDriveTripRecord(
    val id: String,
    val dateIso: String,
    val vehicleId: String,           // "kia-2023" | "kia-2016"
    val triggerSource: String,       // "BLUETOOTH_AUTO" | "MANUAL_GPS"
    val bluetoothDeviceName: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val startLat: Double,
    val startLon: Double,
    val endLat: Double,
    val endLon: Double,
    val startPlaceLabel: String,
    val endPlaceLabel: String,
    val matchedClinicId: String,     // "" if non-clinic drive
    val gpsMiles: Double,
    val durationMinutes: Int,
    val tripCategory: String,        // "WORK_CLINIC" | "SCOUTING" | "PERSONAL"
    val reimbursableMiles: Double,
    val reimbursementUsd: Double,
    val scoutingDeductibleUsd: Double,
    val odometerAppliedMiles: Int,
    val encodedPolyline: String,     // "lat,lon;lat,lon;..." up to 80 sampled points
    val notes: String = "",
)

object BluetoothGpsTripEngine {

    const val SETTINGS_KEY_TRIPS_JSON = "v41GpsTripsJson"
    const val SETTINGS_KEY_AUTO_BT_GPS_ENABLED = "v41AutoBluetoothGpsEnabled"
    const val SETTINGS_KEY_KIA_2023_BT_NAME = "kiaBluetoothKeyword"
    const val SETTINGS_KEY_KIA_2016_BT_NAME = "kia2016BluetoothKeyword"
    const val SETTINGS_KEY_AUTO_STOP_ON_BT_DISCONNECT = "v41AutoStopOnBtDisconnect"

    const val MAX_ACCEPTABLE_ACCURACY_METERS = 48f
    const val MIN_SEGMENT_MILES = 0.015       // ~79 feet: filters stationary red-light GPS drift
    const val MIN_MOVING_SPEED_MPH = 1.6      // ignore parked micro-drift
    const val MAX_PLAUSIBLE_SPEED_MPH = 125.0 // ignore cellular-tower teleport spikes
    const val PLACE_SNAP_RADIUS_MILES = 1.35  // snap radius around Birdsboro 19508 & 51 clinics

    /**
     * Matches an incoming connected/disconnected car Bluetooth device name against
     * Your 2023 Kia Soul and Alyssa's 2016 Kia Soul keywords.
     * Returns matched vehicleId ("kia-2023" or "kia-2016"), or null if unrelated Bluetooth (e.g. Pixel Buds).
     */
    fun resolveVehicleForBluetoothName(
        deviceName: String,
        settings: Map<String, String>,
    ): String? {
        val clean = deviceName.trim()
        if (clean.isBlank()) return null

        // Ignore obvious non-car audio accessories even if user typed a broad keyword
        val lower = clean.lowercase(Locale.US)
        if (listOf("buds", "airpods", "watch", "headphone", "speaker", "garmin").any { lower.contains(it) }) {
            return null
        }

        val kia2016Kw = settings[SETTINGS_KEY_KIA_2016_BT_NAME].orEmpty().trim()
        if (kia2016Kw.isNotBlank() &&
            kia2016Kw.split(",", "|").map { it.trim() }.filter { it.isNotBlank() }
                .any { kw -> clean.contains(kw, ignoreCase = true) }
        ) {
            return "kia-2016"
        }

        val kia2023Kw = (settings[SETTINGS_KEY_KIA_2023_BT_NAME] ?: "Kia").trim()
        if (kia2023Kw.isNotBlank() &&
            kia2023Kw.split(",", "|").map { it.trim() }.filter { it.isNotBlank() }
                .any { kw -> clean.contains(kw, ignoreCase = true) }
        ) {
            return "kia-2023"
        }

        return null
    }

    /**
     * Evaluates whether a new GPS fix represents real vehicle movement vs. parked/red-light drift.
     * Returns segment miles (> 0.0) if accepted, or null if rejected.
     */
    fun evaluateBreadcrumbSegmentMiles(
        previous: GpsBreadcrumb?,
        candidate: GpsBreadcrumb,
    ): Double? {
        if (candidate.accuracyMeters > MAX_ACCEPTABLE_ACCURACY_METERS) return null
        if (abs(candidate.lat) < 0.01 && abs(candidate.lon) < 0.01) return null
        if (previous == null) return 0.0

        val dtHours = ((candidate.epochMs - previous.epochMs).coerceAtLeast(1L)) / 3_600_000.0
        val segMiles = haversineMilesPrecise(previous.lat, previous.lon, candidate.lat, candidate.lon)
        if (segMiles < MIN_SEGMENT_MILES) return null

        val impliedMph = if (dtHours > 0.0) segMiles / dtHours else 0.0
        if (impliedMph > MAX_PLAUSIBLE_SPEED_MPH) return null
        if (impliedMph < MIN_MOVING_SPEED_MPH && candidate.speedMph < MIN_MOVING_SPEED_MPH) return null

        return segMiles
    }

    fun haversineMilesPrecise(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusMiles = 3958.8
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt((1.0 - a).coerceAtLeast(0.0)))
        return earthRadiusMiles * c
    }

    data class SnappedPlace(
        val label: String,
        val clinicId: String, // "" if Birdsboro Home or generic coordinate
        val isBirdsboroHome: Boolean,
    )

    fun snapCoordinateToPlace(
        lat: Double,
        lon: Double,
        clinics: List<ClinicEntity>,
    ): SnappedPlace {
        if (abs(lat) < 0.01 && abs(lon) < 0.01) {
            return SnappedPlace("GPS Point", "", false)
        }
        val distHome = haversineMilesPrecise(
            lat,
            lon,
            ClinicGeoRadar.BIRDSBORO_HOME.lat,
            ClinicGeoRadar.BIRDSBORO_HOME.lon,
        )
        val nearestClinic = ClinicGeoRadar.findNearestClinic(lat, lon, clinics)

        if (nearestClinic != null && nearestClinic.distanceMiles <= PLACE_SNAP_RADIUS_MILES &&
            (nearestClinic.distanceMiles < distHome || distHome > 0.8)
        ) {
            return SnappedPlace(
                label = "Derm Partners ${nearestClinic.clinicName}",
                clinicId = nearestClinic.clinicId,
                isBirdsboroHome = false,
            )
        }
        if (distHome <= PLACE_SNAP_RADIUS_MILES) {
            return SnappedPlace(
                label = "Birdsboro Home (19508)",
                clinicId = "",
                isBirdsboroHome = true,
            )
        }
        return SnappedPlace(
            label = String.format(Locale.US, "GPS (%.3f, %.3f)", lat, lon),
            clinicId = "",
            isBirdsboroHome = false,
        )
    }

    fun encodePolyline(points: List<Pair<Double, Double>>, maxPoints: Int = 80): String {
        if (points.isEmpty()) return ""
        val sampled = if (points.size <= maxPoints) {
            points
        } else {
            val step = (points.size - 1).toDouble() / (maxPoints - 1).toDouble()
            (0 until maxPoints).map { idx ->
                val srcIdx = Math.round(idx * step).toInt().coerceIn(0, points.lastIndex)
                points[srcIdx]
            }
        }
        return sampled.joinToString(";") { (lat, lon) ->
            String.format(Locale.US, "%.5f,%.5f", lat, lon)
        }
    }

    fun decodePolyline(encoded: String?): List<Pair<Double, Double>> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split(";").mapNotNull { token ->
            val parts = token.split(",")
            if (parts.size != 2) null
            else {
                val lat = parts[0].trim().toDoubleOrNull()
                val lon = parts[1].trim().toDoubleOrNull()
                if (lat != null && lon != null) lat to lon else null
            }
        }
    }

    /**
     * Finalizes a live breadcrumb stream when the car stops / Bluetooth disconnects,
     * snapping start & end points to Birdsboro 19508 or any of the 51 Dermatology Partners offices,
     * and computing exact once-per-day -6.9 mi deduction & $0.76/mi reimbursement!
     */
    fun finalizeTrip(
        tripId: String = UUID.randomUUID().toString(),
        vehicleId: String,
        triggerSource: String,
        bluetoothDeviceName: String,
        breadcrumbs: List<GpsBreadcrumb>,
        clinics: List<ClinicEntity>,
        existingTrips: List<GpsDriveTripRecord>,
        settings: Map<String, String>,
        categoryOverride: String? = null,
        notes: String = "",
    ): GpsDriveTripRecord? {
        if (breadcrumbs.isEmpty()) return null

        var acceptedPrev: GpsBreadcrumb? = null
        var rawMilesSum = 0.0
        val cleanPoints = ArrayList<Pair<Double, Double>>()

        for (pt in breadcrumbs) {
            if (acceptedPrev == null) {
                if (pt.accuracyMeters <= MAX_ACCEPTABLE_ACCURACY_METERS) {
                    acceptedPrev = pt
                    cleanPoints.add(pt.lat to pt.lon)
                }
            } else {
                val seg = evaluateBreadcrumbSegmentMiles(acceptedPrev, pt)
                if (seg != null && seg > 0.0) {
                    rawMilesSum += seg
                    acceptedPrev = pt
                    cleanPoints.add(pt.lat to pt.lon)
                }
            }
        }

        val firstPt = breadcrumbs.first()
        val lastPt = acceptedPrev ?: breadcrumbs.last()
        if (cleanPoints.size == 1 && (firstPt.lat != lastPt.lat || firstPt.lon != lastPt.lon)) {
            cleanPoints.add(lastPt.lat to lastPt.lon)
        }

        val gpsMiles = round2(rawMilesSum)
        val startEpoch = firstPt.epochMs
        val endEpoch = maxOf(lastPt.epochMs, startEpoch + 1_000L)
        val durationMin = (((endEpoch - startEpoch) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)

        val dateIso = runCatching {
            Instant.ofEpochMilli(startEpoch).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        }.getOrDefault(LocalDate.now().toString())

        val startSnap = snapCoordinateToPlace(firstPt.lat, firstPt.lon, clinics)
        val endSnap = snapCoordinateToPlace(lastPt.lat, lastPt.lon, clinics)

        // Matched clinic: destination clinic (morning drive) OR origin clinic (afternoon drive home)!
        val matchedClinicId = when {
            endSnap.clinicId.isNotBlank() -> endSnap.clinicId
            startSnap.clinicId.isNotBlank() -> startSnap.clinicId
            else -> ""
        }

        val category = categoryOverride?.takeIf { it.isNotBlank() }
            ?: if (matchedClinicId.isNotBlank()) "WORK_CLINIC" else "PERSONAL"

        val financials = computeFinancialsForTrip(
            dateIso = dateIso,
            tripId = tripId,
            gpsMiles = gpsMiles,
            matchedClinicId = matchedClinicId,
            tripCategory = category,
            existingTrips = existingTrips,
            settings = settings,
        )

        return GpsDriveTripRecord(
            id = tripId,
            dateIso = dateIso,
            vehicleId = vehicleId.ifBlank { "kia-2023" },
            triggerSource = triggerSource,
            bluetoothDeviceName = bluetoothDeviceName,
            startEpochMs = startEpoch,
            endEpochMs = endEpoch,
            startLat = round5(firstPt.lat),
            startLon = round5(firstPt.lon),
            endLat = round5(lastPt.lat),
            endLon = round5(lastPt.lon),
            startPlaceLabel = startSnap.label,
            endPlaceLabel = endSnap.label,
            matchedClinicId = matchedClinicId,
            gpsMiles = gpsMiles,
            durationMinutes = durationMin,
            tripCategory = category,
            reimbursableMiles = financials.first,
            reimbursementUsd = financials.second,
            scoutingDeductibleUsd = financials.third,
            odometerAppliedMiles = Math.round(gpsMiles).toInt().coerceAtLeast(0),
            encodedPolyline = encodePolyline(cleanPoints),
            notes = notes.trim(),
        )
    }

    /**
     * Computes (reimbursableMiles, reimbursementUsd, scoutingDeductibleUsd) while enforcing:
     * 1. 5 Local Home-Cluster offices (Pottstown, Douglassville, Exeter, Wyomissing, West Lawn) = $0.00 reimb.
     * 2. Daily -6.9 mi commute deduction applied ONCE per calendar day across multi-leg WORK_CLINIC drives!
     * 3. Scouting volunteer drives = $0.14/mi IRS charitable rate.
     */
    fun computeFinancialsForTrip(
        dateIso: String,
        tripId: String,
        gpsMiles: Double,
        matchedClinicId: String,
        tripCategory: String,
        existingTrips: List<GpsDriveTripRecord>,
        settings: Map<String, String>,
    ): Triple<Double, Double, Double> {
        val ratePerMile = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val dailyDeduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val irsScoutingRate = settings["scoutingIrsRatePerMile"]?.toDoubleOrNull() ?: 0.14

        return when (tripCategory.uppercase(Locale.US)) {
            "SCOUTING" -> {
                Triple(0.0, 0.0, round2(gpsMiles * irsScoutingRate))
            }
            "WORK_CLINIC" -> {
                if (matchedClinicId.isNotBlank() && !CommuteMath.isClinicReimbursable(matchedClinicId)) {
                    // 5-Office Local Home-Cluster Rule ($0.00 reimbursement, car still gets full odometer miles)
                    Triple(0.0, 0.0, 0.0)
                } else {
                    // How much of today's -6.9 mi deduction was already absorbed by earlier eligible work legs today?
                    val priorEligibleWorkMilesToday = existingTrips
                        .filter {
                            it.id != tripId &&
                                it.dateIso == dateIso &&
                                it.tripCategory == "WORK_CLINIC" &&
                                (it.matchedClinicId.isBlank() || CommuteMath.isClinicReimbursable(it.matchedClinicId))
                        }
                        .sumOf { it.gpsMiles }

                    val deductionAlreadyAbsorbed = minOf(dailyDeduct, priorEligibleWorkMilesToday)
                    val remainingDeductionForToday = (dailyDeduct - deductionAlreadyAbsorbed).coerceAtLeast(0.0)
                    val netReimbMi = round2((gpsMiles - remainingDeductionForToday).coerceAtLeast(0.0))
                    val payoutUsd = round2(netReimbMi * ratePerMile)
                    Triple(netReimbMi, payoutUsd, 0.0)
                }
            }
            else -> Triple(0.0, 0.0, 0.0)
        }
    }

    fun reclassifyTrip(
        trip: GpsDriveTripRecord,
        newCategory: String,
        newClinicId: String = trip.matchedClinicId,
        allTrips: List<GpsDriveTripRecord>,
        settings: Map<String, String>,
    ): GpsDriveTripRecord {
        val fin = computeFinancialsForTrip(
            dateIso = trip.dateIso,
            tripId = trip.id,
            gpsMiles = trip.gpsMiles,
            matchedClinicId = newClinicId,
            tripCategory = newCategory,
            existingTrips = allTrips,
            settings = settings,
        )
        return trip.copy(
            tripCategory = newCategory,
            matchedClinicId = newClinicId,
            reimbursableMiles = fin.first,
            reimbursementUsd = fin.second,
            scoutingDeductibleUsd = fin.third,
        )
    }

    fun exportTripGpx(trip: GpsDriveTripRecord): String {
        val pts = decodePolyline(trip.encodedPolyline)
        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<gpx version="1.1" creator="Geist Command Center v4.1.0">""")
            appendLine("  <trk>")
            appendLine("    <name>${xmlEsc("${trip.dateIso} ${trip.startPlaceLabel} to ${trip.endPlaceLabel} (${trip.gpsMiles} mi)")}</name>")
            appendLine("    <type>${xmlEsc(trip.tripCategory)}</type>")
            appendLine("    <trkseg>")
            pts.forEach { (lat, lon) ->
                appendLine("""      <trkpt lat="$lat" lon="$lon" />""")
            }
            appendLine("    </trkseg>")
            appendLine("  </trk>")
            append("</gpx>")
        }
    }

    fun parseTripsJson(rawJson: String?): List<GpsDriveTripRecord> {
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapIndexedNotNull { idx, obj ->
            val miles = Wave10JsonCodec.getDouble(obj, "gpsMiles", -1.0)
            if (miles < 0.0) null
            else GpsDriveTripRecord(
                id = Wave10JsonCodec.getString(obj, "id", "gps-$idx"),
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", LocalDate.now().toString()),
                vehicleId = Wave10JsonCodec.getString(obj, "vehicleId", "kia-2023"),
                triggerSource = Wave10JsonCodec.getString(obj, "triggerSource", "BLUETOOTH_AUTO"),
                bluetoothDeviceName = Wave10JsonCodec.getString(obj, "bluetoothDeviceName", ""),
                startEpochMs = Wave10JsonCodec.getDouble(obj, "startEpochMs", 0.0).toLong(),
                endEpochMs = Wave10JsonCodec.getDouble(obj, "endEpochMs", 0.0).toLong(),
                startLat = Wave10JsonCodec.getDouble(obj, "startLat", 0.0),
                startLon = Wave10JsonCodec.getDouble(obj, "startLon", 0.0),
                endLat = Wave10JsonCodec.getDouble(obj, "endLat", 0.0),
                endLon = Wave10JsonCodec.getDouble(obj, "endLon", 0.0),
                startPlaceLabel = Wave10JsonCodec.getString(obj, "startPlaceLabel", "Start"),
                endPlaceLabel = Wave10JsonCodec.getString(obj, "endPlaceLabel", "End"),
                matchedClinicId = Wave10JsonCodec.getString(obj, "matchedClinicId", ""),
                gpsMiles = round2(miles),
                durationMinutes = Wave10JsonCodec.getInt(obj, "durationMinutes", 1).coerceAtLeast(1),
                tripCategory = Wave10JsonCodec.getString(obj, "tripCategory", "PERSONAL"),
                reimbursableMiles = Wave10JsonCodec.getDouble(obj, "reimbursableMiles", 0.0),
                reimbursementUsd = Wave10JsonCodec.getDouble(obj, "reimbursementUsd", 0.0),
                scoutingDeductibleUsd = Wave10JsonCodec.getDouble(obj, "scoutingDeductibleUsd", 0.0),
                odometerAppliedMiles = Wave10JsonCodec.getInt(obj, "odometerAppliedMiles", 0),
                encodedPolyline = Wave10JsonCodec.getString(obj, "encodedPolyline", ""),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }.sortedWith(compareByDescending<GpsDriveTripRecord> { it.dateIso }.thenByDescending { it.startEpochMs })
    }

    fun encodeTripsJson(trips: List<GpsDriveTripRecord>): String {
        if (trips.isEmpty()) return "[]"
        return trips
            .sortedWith(compareByDescending<GpsDriveTripRecord> { it.dateIso }.thenByDescending { it.startEpochMs })
            .joinToString(",", "[", "]") { t ->
                "{" +
                    "\"id\":\"${Wave10JsonCodec.esc(t.id)}\"," +
                    "\"dateIso\":\"${Wave10JsonCodec.esc(t.dateIso)}\"," +
                    "\"vehicleId\":\"${Wave10JsonCodec.esc(t.vehicleId)}\"," +
                    "\"triggerSource\":\"${Wave10JsonCodec.esc(t.triggerSource)}\"," +
                    "\"bluetoothDeviceName\":\"${Wave10JsonCodec.esc(t.bluetoothDeviceName)}\"," +
                    "\"startEpochMs\":${t.startEpochMs}," +
                    "\"endEpochMs\":${t.endEpochMs}," +
                    "\"startLat\":${t.startLat}," +
                    "\"startLon\":${t.startLon}," +
                    "\"endLat\":${t.endLat}," +
                    "\"endLon\":${t.endLon}," +
                    "\"startPlaceLabel\":\"${Wave10JsonCodec.esc(t.startPlaceLabel)}\"," +
                    "\"endPlaceLabel\":\"${Wave10JsonCodec.esc(t.endPlaceLabel)}\"," +
                    "\"matchedClinicId\":\"${Wave10JsonCodec.esc(t.matchedClinicId)}\"," +
                    "\"gpsMiles\":${String.format(Locale.US, "%.2f", t.gpsMiles)}," +
                    "\"durationMinutes\":${t.durationMinutes}," +
                    "\"tripCategory\":\"${Wave10JsonCodec.esc(t.tripCategory)}\"," +
                    "\"reimbursableMiles\":${String.format(Locale.US, "%.2f", t.reimbursableMiles)}," +
                    "\"reimbursementUsd\":${String.format(Locale.US, "%.2f", t.reimbursementUsd)}," +
                    "\"scoutingDeductibleUsd\":${String.format(Locale.US, "%.2f", t.scoutingDeductibleUsd)}," +
                    "\"odometerAppliedMiles\":${t.odometerAppliedMiles}," +
                    "\"encodedPolyline\":\"${Wave10JsonCodec.esc(t.encodedPolyline)}\"," +
                    "\"notes\":\"${Wave10JsonCodec.esc(t.notes)}\"" +
                    "}"
            }
    }

    private fun xmlEsc(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
    private fun round5(v: Double): Double = Math.round(v * 100_000.0) / 100_000.0
}
