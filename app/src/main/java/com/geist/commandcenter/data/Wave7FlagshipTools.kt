package com.geist.commandcenter.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

// ============================================================================
// WAVE 7 (v3.0.0 — FLAGSHIP EDITION)
// 0. Forward-Only + Manual Mileage Reimbursement Ledger (Zero Prior History Clutter)
// 1. Scout Med-Form (A/B/C), YPT Renewal Rings & Seasonal Campout Loadout Deck
// 2. Biweekly Pay-Period & Mileage "Expected vs. Paid" Audit Ring
// 3. Tap-to-Scan "Frontier Scouter & Counselor Pass" (Roundtable / Camporee QR)
// 4. Interactive "Tabletop Visual Aids" for Live Merit Badge Counseling
// 5. Evening "Clinic-to-Sideline Handoff Radar" (With 1-Tap Alyssa Heads-Up)
// 6. 2023 & 2016 Kia Soul "Reimbursement vs. Real Car Cost" Visual Gauge
// ============================================================================

data class ManualReimbursementEntry(
    val id: String,
    val dateIso: String,
    val label: String, // e.g., "Lancaster Cover" or "Exeter -> Pottstown -> Macungie Float"
    val reimbursableMiles: Double,
    val payoutUsd: Double,
    val notes: String = "",
)

data class ShiftReimbDecision(
    val included: Boolean,
    val reimbursableMiles: Double,
    val payoutUsd: Double,
    val statusBadge: String, // "Claimed +$38.15", "Prior ($0)", "Local $0", "Skipped ($0)", "Manual Mode ($0)"
    val isPriorHistory: Boolean,
    val isEligibleClinic: Boolean,
)

data class ScopedReimbursementSummary(
    val shiftReimbMiles: Double,
    val shiftPayoutUsd: Double,
    val manualReimbMiles: Double,
    val manualPayoutUsd: Double,
    val totalReimbMiles: Double,
    val totalPayoutUsd: Double,
    val totalActualCarMiles: Double,
    val countedShiftCount: Int,
    val manualEntryCount: Int,
)

/**
 * Enforces the user's strict v3.0.0 Mileage Reimbursement Rule:
 * - No historical/previous shifts prior to the v3.0.0 cutover (`reimbStartDateIso`, default `2026-12-20`,
 *   or snapshotted `reimbLegacyPreV3IdsPipe`) are ever auto-counted.
 * - Reimbursements are ONLY:
 *   (a) Manually added by the user (`reimbManualEntriesJson` or per-shift `+ Claim` override), OR
 *   (b) Auto-added from here forward (`dateIso >= reimbStartDateIso` and not in legacy pre-v3 snapshot)
 *       when `reimbAutoMode == "auto_from_here"` (default).
 * - Meanwhile, actual car miles (`roundTripMiles`) still track 100% accurately for Kia Soul maintenance!
 */
object ReimbursementLedgerEngine {

    const val DEFAULT_CUTOVER_DATE_ISO = "2026-12-20"
    const val MODE_AUTO_FROM_HERE = "auto_from_here"
    const val MODE_MANUAL_ONLY = "manual_only"

    fun parsePipeIds(raw: String?): Set<String> =
        if (raw.isNullOrBlank()) emptySet()
        else raw.split("||").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun encodePipeIds(ids: Set<String>): String =
        ids.filter { it.isNotBlank() }.sorted().joinToString("||")

    fun parseManualEntries(rawJson: String?): List<ManualReimbursementEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ManualReimbursementEntry(
                            id = o.optString("id", "m-$i"),
                            dateIso = o.optString("dateIso", LocalDate.now().toString()),
                            label = o.optString("label", "Clinic Travel"),
                            reimbursableMiles = o.optDouble("reimbursableMiles", 0.0).coerceAtLeast(0.0),
                            payoutUsd = o.optDouble("payoutUsd", 0.0).coerceAtLeast(0.0),
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }.sortedByDescending { it.dateIso }
        }.getOrDefault(emptyList())
    }

    fun encodeManualEntries(entries: List<ManualReimbursementEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("dateIso", e.dateIso)
                    .put("label", e.label.trim())
                    .put("reimbursableMiles", round2(e.reimbursableMiles))
                    .put("payoutUsd", round2(e.payoutUsd))
                    .put("notes", e.notes.trim())
            )
        }
        return arr.toString()
    }

    fun evaluateShift(
        shift: ShiftEntity,
        settings: Map<String, String>,
        deductionMiles: Double = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES,
        ratePerMile: Double = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE,
    ): ShiftReimbDecision {
        val splitOverrideEligible = shift.notes.contains("[SPLIT_ELIGIBLE]")
        val eligibleClinic = CommuteMath.isClinicReimbursable(shift.clinicId) || splitOverrideEligible
        if (!eligibleClinic) {
            return ShiftReimbDecision(
                included = false,
                reimbursableMiles = 0.0,
                payoutUsd = 0.0,
                statusBadge = "Local $0",
                isPriorHistory = false,
                isEligibleClinic = false,
            )
        }

        val calcClinicId = if (splitOverrideEligible) null else shift.clinicId
        val potentialMi = CommuteMath.reimbursableMiles(shift.roundTripMiles, deductionMiles, calcClinicId)
        val potentialUsd = CommuteMath.reimbursementDollars(shift.roundTripMiles, deductionMiles, ratePerMile, calcClinicId)

        val mode = settings["reimbAutoMode"] ?: MODE_AUTO_FROM_HERE
        val startDateIso = settings["reimbStartDateIso"]?.takeIf { it.length >= 10 } ?: DEFAULT_CUTOVER_DATE_ISO
        val legacyIds = parsePipeIds(settings["reimbLegacyPreV3IdsPipe"])
        val createdFromHereIds = parsePipeIds(settings["reimbCreatedFromHereIdsPipe"])
        val manualClaimIds = parsePipeIds(settings["reimbManualClaimShiftIdsPipe"])
        val manualSkipIds = parsePipeIds(settings["reimbManualSkipShiftIdsPipe"])

        // Explicit user overrides always win
        if (shift.id in manualSkipIds) {
            return ShiftReimbDecision(
                included = false,
                reimbursableMiles = 0.0,
                payoutUsd = 0.0,
                statusBadge = "Skipped ($0)",
                isPriorHistory = false,
                isEligibleClinic = true,
            )
        }
        if (shift.id in manualClaimIds) {
            return ShiftReimbDecision(
                included = true,
                reimbursableMiles = potentialMi,
                payoutUsd = potentialUsd,
                statusBadge = "Claimed ${CommuteMath.formatUsd(potentialUsd)}",
                isPriorHistory = false,
                isEligibleClinic = true,
            )
        }

        val isPrior = (shift.id in legacyIds) || (shift.dateIso < startDateIso && shift.id !in createdFromHereIds)
        if (isPrior) {
            return ShiftReimbDecision(
                included = false,
                reimbursableMiles = 0.0,
                payoutUsd = 0.0,
                statusBadge = "Prior ($0)",
                isPriorHistory = true,
                isEligibleClinic = true,
            )
        }

        if (mode == MODE_MANUAL_ONLY) {
            return ShiftReimbDecision(
                included = false,
                reimbursableMiles = 0.0,
                payoutUsd = 0.0,
                statusBadge = "Tap +Claim",
                isPriorHistory = false,
                isEligibleClinic = true,
            )
        }

        // Auto-added from here forward!
        return ShiftReimbDecision(
            included = true,
            reimbursableMiles = potentialMi,
            payoutUsd = potentialUsd,
            statusBadge = "Auto ${CommuteMath.formatUsd(potentialUsd)}",
            isPriorHistory = false,
            isEligibleClinic = true,
        )
    }

    fun toggleShiftClaimOverride(
        shift: ShiftEntity,
        settings: Map<String, String>,
    ): Pair<String, String> {
        val decision = evaluateShift(shift, settings)
        val claims = parsePipeIds(settings["reimbManualClaimShiftIdsPipe"]).toMutableSet()
        val skips = parsePipeIds(settings["reimbManualSkipShiftIdsPipe"]).toMutableSet()
        if (decision.included) {
            claims.remove(shift.id)
            skips.add(shift.id)
        } else {
            skips.remove(shift.id)
            claims.add(shift.id)
        }
        return encodePipeIds(claims) to encodePipeIds(skips)
    }

    fun summarizeScope(
        shifts: List<ShiftEntity>,
        settings: Map<String, String>,
        datePredicate: (String) -> Boolean = { true },
    ): ScopedReimbursementSummary {
        val deduction = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        val matchingShifts = shifts.filter { datePredicate(it.dateIso) }
        var shiftMi = 0.0
        var shiftUsd = 0.0
        var countedShifts = 0
        var carMiles = 0.0

        matchingShifts.forEach { s ->
            carMiles += s.roundTripMiles
            val dec = evaluateShift(s, settings, deduction, rate)
            if (dec.included) {
                shiftMi += dec.reimbursableMiles
                shiftUsd += dec.payoutUsd
                countedShifts++
            }
        }

        val matchingManual = parseManualEntries(settings["reimbManualEntriesJson"])
            .filter { datePredicate(it.dateIso) }
        val manualMi = matchingManual.sumOf { it.reimbursableMiles }
        val manualUsd = matchingManual.sumOf { it.payoutUsd }

        return ScopedReimbursementSummary(
            shiftReimbMiles = round2(shiftMi),
            shiftPayoutUsd = round2(shiftUsd),
            manualReimbMiles = round2(manualMi),
            manualPayoutUsd = round2(manualUsd),
            totalReimbMiles = round2(shiftMi + manualMi),
            totalPayoutUsd = round2(shiftUsd + manualUsd),
            totalActualCarMiles = round2(carMiles),
            countedShiftCount = countedShifts,
            manualEntryCount = matchingManual.size,
        )
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 1. SCOUT MED-FORM (A/B/C), YPT EXPIRATION RINGS & CAMPOUT LOADOUT DECK
// ============================================================================

data class ScouterComplianceRing(
    val id: String,
    val title: String,
    val holder: String,
    val expiresIso: String,
    val validityDays: Int,
) {
    val isSet: Boolean get() = expiresIso.length >= 10

    fun daysRemaining(today: LocalDate = LocalDate.now()): Int =
        if (!isSet) 0
        else runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(expiresIso)).toInt() }
            .getOrDefault(0)

    fun healthFraction(today: LocalDate = LocalDate.now()): Float =
        if (!isSet) 0f
        else (daysRemaining(today).toFloat() / validityDays.coerceAtLeast(30).toFloat()).coerceIn(0.04f, 1f)
}

object ScoutMedAndCampoutEngine {

    fun defaultComplianceRings(): List<ScouterComplianceRing> = listOf(
        ScouterComplianceRing("ypt-chad", "Youth Protection (YPT)", "Chad", "", 730),
        ScouterComplianceRing("med-chad", "BSA Med Form A/B/C", "Chad", "", 365),
        ScouterComplianceRing("med-aubree", "BSA Med Form A/B/C", "Aubree", "", 365),
        ScouterComplianceRing("med-chase", "BSA Med Form A/B/C", "Chase", "", 365),
        ScouterComplianceRing("med-alyssa", "BSA Med Form A/B", "Alyssa", "", 365),
        ScouterComplianceRing("haz-wx", "Hazardous Weather", "Chad", "", 730),
    )

    fun parseRings(rawJson: String?): List<ScouterComplianceRing> {
        if (rawJson.isNullOrBlank()) return defaultComplianceRings()
        return runCatching {
            val overrides = JSONObject(rawJson)
            defaultComplianceRings().map { base ->
                val customExp = overrides.optString(base.id, "")
                if (customExp.length >= 10) base.copy(expiresIso = customExp) else base
            }
        }.getOrDefault(defaultComplianceRings())
    }

    fun setRingExpiration(
        rawJson: String?,
        ringId: String,
        expiresIso: String,
    ): String {
        val obj = runCatching {
            if (rawJson.isNullOrBlank()) JSONObject() else JSONObject(rawJson)
        }.getOrDefault(JSONObject())
        if (expiresIso.isBlank()) obj.remove(ringId) else obj.put(ringId, expiresIso.trim())
        return obj.toString()
    }

    fun renewRingFromToday(
        rawJson: String?,
        ring: ScouterComplianceRing,
        today: LocalDate = LocalDate.now(),
    ): String = setRingExpiration(rawJson, ring.id, today.plusDays(ring.validityDays.toLong()).toString())

    val SEASONAL_LOADOUTS: Map<String, List<String>> = mapOf(
        "winter" to listOf(
            "0°F Sleeping Bag + Pad",
            "Wool Base Layers & Spare Socks",
            "CCMA Trauma & Blister First-Aid Kit",
            "Red-Beam Headlamp + Lithium Spares",
            "Insulated Nalgene + Hot Gear",
            "Signed Med Forms A/B/C Folder",
        ),
        "tent" to listOf(
            "3-Season Tent, Footprint & Stakes",
            "Rain Shell & Pack Cover",
            "CCMA Trail First-Aid & Tick Kit",
            "2L Water + Electrolytes",
            "Compass, Topo Map & Pocket Knife",
            "Blue Cards & Pen in Dry Bag",
        ),
        "summer" to listOf(
            "HMSR Footlocker & Mosquito Net",
            "Class A Uniform + Merit Badge Sash",
            "Swimmer Towel & Closed-Toe Shoes",
            "Sunscreen SPF 50 + Bug Spray",
            "CCMA Med-Kit & Hydration Packs",
            "Signed Part C Camp Physical",
        ),
    )
}

// ============================================================================
// 2. BIWEEKLY PAY-PERIOD & MILEAGE "EXPECTED VS. PAID" AUDIT RING
// ============================================================================

data class BiweeklyPayAuditSummary(
    val periodKey: String,
    val periodLabel: String,
    val startIso: String,
    val endIso: String,
    val regularHours: Double,
    val overtimeHours: Double,
    val hourlyRate: Double,
    val expectedGrossWagesUsd: Double,
    val reimbursableMiles: Double,
    val expectedMileagePayoutUsd: Double,
    val expectedTotalCombinedUsd: Double,
    val isMarkedPaid: Boolean,
    val paidLeaveHours: Double = 0.0,
    val paidLeaveWagesUsd: Double = 0.0,
)

object BiweeklyPayAuditEngine {

    // Fixed anchor Monday so 14-day biweekly windows stay deterministic across weeks
    private val ANCHOR_MONDAY = LocalDate.of(2026, 12, 7)

    fun evaluateCurrentAndPreviousPeriod(
        timeEntries: List<TimeEntryEntity>,
        shifts: List<ShiftEntity>,
        settings: Map<String, String>,
        today: LocalDate = LocalDate.now(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<BiweeklyPayAuditSummary> {
        val daysSinceAnchor = ChronoUnit.DAYS.between(ANCHOR_MONDAY, today)
        val periodIndex = Math.floorDiv(daysSinceAnchor, 14L)
        val currentStart = ANCHOR_MONDAY.plusDays(periodIndex * 14L)
        val prevStart = currentStart.minusDays(14L)

        return listOf(
            computeForWindow(currentStart, currentStart.plusDays(13), "Current Biweekly", timeEntries, shifts, settings, nowEpochMs),
            computeForWindow(prevStart, prevStart.plusDays(13), "Prior Biweekly", timeEntries, shifts, settings, nowEpochMs),
        )
    }

    private fun computeForWindow(
        start: LocalDate,
        end: LocalDate,
        prefix: String,
        timeEntries: List<TimeEntryEntity>,
        shifts: List<ShiftEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long,
    ): BiweeklyPayAuditSummary {
        val startIso = start.toString()
        val endIso = end.toString()
        val periodKey = "${startIso}_${endIso}"
        val rate = (settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: settings["hourlyPayRate"]?.toDoubleOrNull()?.takeIf { it > 0.0 })
            ?: CommuteMath.DEFAULT_HOURLY_RATE_USD

        val wk1End = start.plusDays(6)
        val wk1Sec = timeEntries.filter { it.dateIso in startIso..wk1End.toString() }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
        val wk2Sec = timeEntries.filter { it.dateIso in wk1End.plusDays(1).toString()..endIso }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }

        val (r1, o1) = TimeClockMath.splitRegularAndOvertimeHours(TimeClockMath.decimalHours(wk1Sec))
        val (r2, o2) = TimeClockMath.splitRegularAndOvertimeHours(TimeClockMath.decimalHours(wk2Sec))
        val regHrs = round2(r1 + r2)
        val otHrs = round2(o1 + o2)

        // Wave 10.1: FLSA non-worked Holiday / PTO / Sick hours pay straight-time ($21.96/hr) and NEVER trigger 1.5x OT
        val leaveEntries = PaidLeaveLedgerEngine.parseEntries(settings[PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON])
        val leaveSummary = PaidLeaveLedgerEngine.summarizeWindow(leaveEntries, startIso, endIso, rate)

        val grossWages = round2((regHrs * rate) + (otHrs * rate * 1.5) + leaveSummary.straightTimePayUsd)

        val reimbSummary = ReimbursementLedgerEngine.summarizeScope(
            shifts = shifts,
            settings = settings,
            datePredicate = { d -> d in startIso..endIso },
        )

        val paidIds = ReimbursementLedgerEngine.parsePipeIds(settings["paidBiweeklyPeriodsPipe"])
        return BiweeklyPayAuditSummary(
            periodKey = periodKey,
            periodLabel = "$prefix (${start.monthValue}/${start.dayOfMonth}–${end.monthValue}/${end.dayOfMonth})",
            startIso = startIso,
            endIso = endIso,
            regularHours = regHrs,
            overtimeHours = otHrs,
            hourlyRate = rate,
            expectedGrossWagesUsd = grossWages,
            reimbursableMiles = reimbSummary.totalReimbMiles,
            expectedMileagePayoutUsd = reimbSummary.totalPayoutUsd,
            expectedTotalCombinedUsd = round2(grossWages + reimbSummary.totalPayoutUsd),
            isMarkedPaid = periodKey in paidIds,
            paidLeaveHours = leaveSummary.totalPaidLeaveHours,
            paidLeaveWagesUsd = leaveSummary.straightTimePayUsd,
        )
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 3. TAP-TO-SCAN "FRONTIER SCOUTER & COUNSELOR PASS" (ROUNDTABLE / CAMPOREE)
// ============================================================================

object FrontierScouterPassBuilder {
    // Kept <= 128 UTF-8 bytes so ISO QR Version 6-L encodes cleanly & scans from 3 feet away!
    fun buildQrPayload(email: String = "Geisty3@gmail.com"): String =
        "SCOUTER|Chad Geist|Frontier Dist UC & MBC (18 Badges)|Hawk Mtn #528|Open:Mon/Tue/Sat|$email"
}

// ============================================================================
// 4. INTERACTIVE "TABLETOP VISUAL AIDS" FOR LIVE MERIT BADGE COUNSELING
// ============================================================================

data class TabletopDiagramZone(
    val id: String,
    val title: String,
    val callout: String,
)

data class TabletopDiagramSpec(
    val id: String,
    val badgeTitle: String,
    val diagramName: String,
    val zones: List<TabletopDiagramZone>,
)

object TabletopVisualAidsCatalog {
    val DIAGRAMS: List<TabletopDiagramSpec> = listOf(
        TabletopDiagramSpec(
            id = "no-zones",
            badgeTitle = "Truck Transportation",
            diagramName = "Tractor-Trailer 4 Blind-Spot No-Zones",
            zones = listOf(
                TabletopDiagramZone("front", "Front No-Zone (20 ft)", "Hood blocks cars cutting in close — wait until full cab is visible in rearview mirror."),
                TabletopDiagramZone("right", "Right Side (Wide 2-Lane)", "Largest blind spot! Sweeps wide on right turns — never pass or linger on a rig's right."),
                TabletopDiagramZone("left", "Left Side (Cab -> Mid-Trailer)", "If you can't see the driver's face in their side mirror, they cannot see you."),
                TabletopDiagramZone("rear", "Rear No-Zone (200 ft)", "Zero rear-window visibility + air-brake stopping distance needs 4+ seconds following gap."),
            ),
        ),
        TabletopDiagramSpec(
            id = "hurry-cases",
            badgeTitle = "First Aid",
            diagramName = "4 Hurry-Cases Clinical Triage Wheel",
            zones = listOf(
                TabletopDiagramZone("breathing", "1. Stopped Breathing", "Scene safe -> Check response -> Call 911/AED -> Open airway & start 30:2 CPR."),
                TabletopDiagramZone("bleeding", "2. Severe Bleeding", "Gloves on -> Firm direct pressure w/ sterile gauze -> High-and-tight tourniquet if arterial limb bleed."),
                TabletopDiagramZone("poison", "3. Internal Poisoning", "Identify substance -> Call 911 & Poison Control (800-222-1222) -> Never induce vomiting unless told."),
                TabletopDiagramZone("cardiac", "4. Heart Attack / Stroke", "Chest pressure or FAST stroke signs -> Rapid 911 + AED ready + calm seated rest."),
            ),
        ),
        TabletopDiagramSpec(
            id = "polaris",
            badgeTitle = "Astronomy",
            diagramName = "Big Dipper Pointer Stars → Polaris (True North)",
            zones = listOf(
                TabletopDiagramZone("dipper", "Big Dipper Bowl (Ursa Major)", "Locate the 4 bowl stars and 3 handle stars in the northern sky."),
                TabletopDiagramZone("pointers", "Dubhe & Merak (Outer Wall)", "Draw an imaginary line through the 2 outer bowl stars and extend 5× their spacing."),
                TabletopDiagramZone("polaris", "Polaris (North Star · Tip of Little Dipper)", "Sits within 1° of True North all year; altitude above horizon equals your PA latitude (~40.3° N)!"),
                TabletopDiagramZone("cassiopeia", "Cassiopeia 'W' Cross-Check", "Opposite the Big Dipper across Polaris — confirms True North when trees block low horizon."),
            ),
        ),
        TabletopDiagramSpec(
            id = "eprep-cycle",
            badgeTitle = "Emergency Preparedness",
            diagramName = "5-Phase Emergency Management Cycle",
            zones = listOf(
                TabletopDiagramZone("prevent", "1. Prevention", "Stop hazards before they start: smoke alarms, chimney cleaning, safe camp stove fuel storage."),
                TabletopDiagramZone("protect", "2. Protection", "Shield people in the moment: storm shelter plan, bike/football helmets, NOAA weather alerts."),
                TabletopDiagramZone("mitigate", "3. Mitigation", "Reduce damage severity: sump backup battery, 72-hr water/meds pack, flood grading."),
                TabletopDiagramZone("respond", "4. Response", "Execute calmly: accountability roll-call, first-aid triage, utility shutoff if ordered."),
                TabletopDiagramZone("recover", "5. Recovery", "Restore & debrief: welfare check on neighbors/Donna, restock 72-hr kit, update family plan."),
            ),
        ),
    )
}

// ============================================================================
// 5. EVENING "CLINIC-TO-SIDELINE HANDOFF RADAR" (WITH 1-TAP ALYSSA HEADS-UP)
// ============================================================================

data class EveningHandoffAlert(
    val dateIso: String,
    val clinicName: String,
    val shiftEnd24: String,
    val estHomeArrival24: String,
    val eveningEventTitle: String,
    val eveningEventStart24: String,
    val bufferMinutes: Int, // negative means overlap!
    val severity: String, // TIGHT | OVERLAP | COMFORTABLE
    val alyssaSmsDraft: String,
)

object EveningHandoffRadarEngine {

    fun scanUpcomingHandoffs(
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        mbSessions: List<MbSessionEntity>,
        councilEvents: List<CouncilEventEntity>,
        familyItems: List<FamilyItemEntity>,
        today: LocalDate = LocalDate.now(),
    ): List<EveningHandoffAlert> {
        val clinicMap = clinics.associateBy { it.id }
        val maxDateIso = today.plusDays(10).toString()
        val todayIso = today.toString()

        val upcomingShifts = shifts
            .filter { it.dateIso in todayIso..maxDateIso }
            .sortedBy { it.dateIso }

        val out = ArrayList<EveningHandoffAlert>()
        for (sh in upcomingShifts) {
            val clinic = clinicMap[sh.clinicId] ?: continue
            val endLt = runCatching { LocalTime.parse(sh.endTime) }.getOrNull() ?: continue
            val homeLt = endLt.plusMinutes(clinic.estDriveMinutes.toLong())
            val home24 = String.format(Locale.US, "%02d:%02d", homeLt.hour, homeLt.minute)

            // Collect same-evening commitments (starting >= 15:30)
            val candidates = ArrayList<Pair<String, String>>() // start24 to title
            mbSessions.filter { it.dateIso == sh.dateIso }.forEach {
                candidates.add(it.startTime to "MB Session (${it.scoutName})")
            }
            councilEvents.filter { it.dateIso == sh.dateIso }.forEach {
                candidates.add(it.time.ifBlank { "19:00" } to it.title)
            }
            familyItems.filter { !it.completed && it.dueDateIso == sh.dateIso }.forEach {
                candidates.add("17:45" to "${it.lane.replaceFirstChar { c -> c.uppercase() }}: ${it.title}")
            }
            val dow = runCatching { LocalDate.parse(sh.dateIso).dayOfWeek }.getOrNull()
            if (dow == java.time.DayOfWeek.WEDNESDAY && candidates.none { it.second.contains("Roundtable", true) }) {
                candidates.add("19:00" to "Frontier District Roundtable")
            }
            if (dow == java.time.DayOfWeek.THURSDAY && candidates.none { it.second.contains("Scout", true) }) {
                candidates.add("18:30" to "Thursday Scouts Night")
            }

            val firstEvening = candidates
                .mapNotNull { (t, title) ->
                    val lt = runCatching { LocalTime.parse(t.take(5)) }.getOrNull()
                    if (lt != null && lt.hour >= 15) Triple(lt, t.take(5), title) else null
                }
                .minByOrNull { it.first } ?: continue

            val bufferMin = ChronoUnit.MINUTES.between(homeLt, firstEvening.first).toInt()
            val severity = when {
                bufferMin < 0 -> "OVERLAP"
                bufferMin <= 35 -> "TIGHT"
                else -> "COMFORTABLE"
            }
            val sms = "Hey! Wrapping at ${clinic.name} at ${CommuteMath.formatTime12h(sh.endTime)} (${sh.dateIso}) — ETA home to Birdsboro ~${CommuteMath.formatTime12h(home24)} before ${firstEvening.third} at ${CommuteMath.formatTime12h(firstEvening.second)} (${if (bufferMin >= 0) "${bufferMin}m window" else "${-bufferMin}m overlap"})."

            out.add(
                EveningHandoffAlert(
                    dateIso = sh.dateIso,
                    clinicName = clinic.name,
                    shiftEnd24 = sh.endTime,
                    estHomeArrival24 = home24,
                    eveningEventTitle = firstEvening.third,
                    eveningEventStart24 = firstEvening.second,
                    bufferMinutes = bufferMin,
                    severity = severity,
                    alyssaSmsDraft = sms,
                )
            )
        }
        return out
    }
}

// ============================================================================
// 6. 2023 & 2016 KIA SOUL "REIMBURSEMENT VS. REAL CAR COST" VISUAL GAUGE
// ============================================================================

data class KiaMarginEvaluation(
    val vehicleName: String,
    val actualCarMiles: Double,
    val reimbursableMiles: Double,
    val reimbursementEarnedUsd: Double,
    val estimatedGallons: Double,
    val estimatedFuelCostUsd: Double,
    val estimatedWearCostUsd: Double, // oil + tires wear reserve ($0.045/mi)
    val totalOperatingCostUsd: Double,
    val netMarginUsd: Double,
)

object KiaMarginVsCostEngine {

    fun evaluate(
        vehicleName: String,
        reimbSummary: ScopedReimbursementSummary,
        mpg: Double = 31.0,
        gasPriceUsd: Double = 3.29,
        wearPerMileUsd: Double = 0.045,
    ): KiaMarginEvaluation {
        val cleanMpg = mpg.coerceAtLeast(12.0)
        val carMi = reimbSummary.totalActualCarMiles
        val gallons = round2(carMi / cleanMpg)
        val fuelUsd = round2(gallons * gasPriceUsd.coerceAtLeast(0.0))
        val wearUsd = round2(carMi * wearPerMileUsd.coerceAtLeast(0.0))
        val totalCost = round2(fuelUsd + wearUsd)
        val net = round2(reimbSummary.totalPayoutUsd - totalCost)

        return KiaMarginEvaluation(
            vehicleName = vehicleName,
            actualCarMiles = carMi,
            reimbursableMiles = reimbSummary.totalReimbMiles,
            reimbursementEarnedUsd = reimbSummary.totalPayoutUsd,
            estimatedGallons = gallons,
            estimatedFuelCostUsd = fuelUsd,
            estimatedWearCostUsd = wearUsd,
            totalOperatingCostUsd = totalCost,
            netMarginUsd = net,
        )
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 7. PREVIOUS SHIFTS INSPECTOR, ODOMETER RECONCILIATION & TIME CLOCK CROSS-AUDIT
// ============================================================================

data class ShiftAuditRow(
    val shift: ShiftEntity,
    val reimbDecision: ShiftReimbDecision,
    val matchingPunchIds: List<String>,
    val clockedHours: Double,
    val estimatedWageUsd: Double,
    val isPastShift: Boolean,
    val isTodayShift: Boolean,
    val missingTimePunch: Boolean,
    val missingOdometerApply: Boolean,
    val needsAudit: Boolean,
)

object PastShiftAuditEngine {

    /**
     * Computes exact integer mile adjustments per vehicleId when editing a shift's
     * clinic, custom round-trip miles, vehicle, or mileageApplied toggle so Kia Soul
     * odometers never drift or double-count.
     */
    fun computeVehicleOdometerAdjustments(
        oldShift: ShiftEntity?,
        newShift: ShiftEntity,
    ): Map<String, Int> {
        val deltas = mutableMapOf<String, Int>()
        if (oldShift != null && oldShift.mileageApplied && oldShift.vehicleId.isNotBlank()) {
            val oldMi = Math.round(oldShift.roundTripMiles).toInt()
            deltas[oldShift.vehicleId] = (deltas[oldShift.vehicleId] ?: 0) - oldMi
        }
        if (newShift.mileageApplied && newShift.vehicleId.isNotBlank()) {
            val newMi = Math.round(newShift.roundTripMiles).toInt()
            deltas[newShift.vehicleId] = (deltas[newShift.vehicleId] ?: 0) + newMi
        }
        return deltas.filterValues { it != 0 }
    }

    fun auditShifts(
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
        todayIso: String = LocalDate.now().toString(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<ShiftAuditRow> {
        val deduction = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val ratePerMile = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val hourlyRate = (settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: settings["hourlyPayRate"]?.toDoubleOrNull()?.takeIf { it > 0.0 })
            ?: CommuteMath.DEFAULT_HOURLY_RATE_USD

        val entriesByDate = timeEntries.groupBy { it.dateIso }

        return shifts
            .sortedWith(compareByDescending<ShiftEntity> { it.dateIso }.thenByDescending { it.startTime })
            .map { shift ->
                val reimbDec = ReimbursementLedgerEngine.evaluateShift(
                    shift = shift,
                    settings = settings,
                    deductionMiles = deduction,
                    ratePerMile = ratePerMile,
                )
                val sameDayEntries = entriesByDate[shift.dateIso].orEmpty()
                val sameClinicEntries = sameDayEntries.filter { it.clinicId == shift.clinicId }
                val matched = sameClinicEntries.ifEmpty { sameDayEntries }
                val workedSeconds = matched.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
                val hrs = TimeClockMath.decimalHours(workedSeconds)
                val estWages = Math.round(hrs * hourlyRate * 100.0) / 100.0
                val isPast = shift.dateIso < todayIso
                val isToday = shift.dateIso == todayIso
                val missingPunch = isPast && matched.isEmpty()
                val missingOdo = isPast && !shift.mileageApplied

                ShiftAuditRow(
                    shift = shift,
                    reimbDecision = reimbDec,
                    matchingPunchIds = matched.map { it.id },
                    clockedHours = hrs,
                    estimatedWageUsd = estWages,
                    isPastShift = isPast,
                    isTodayShift = isToday,
                    missingTimePunch = missingPunch,
                    missingOdometerApply = missingOdo,
                    needsAudit = missingPunch || missingOdo,
                )
            }
    }
}

