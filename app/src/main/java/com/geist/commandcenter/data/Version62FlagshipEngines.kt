package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — WAVE 10 CAPSTONE (v6.2.0 · Build 60200):
//   1. [Work -> Pay & Miles]        PaycheckStubAndDepositReconcilerEngine
//      (Biweekly CCMA Paycheck Stub & Direct-Deposit Reconciler @ $21.96/hr +
//       $32.94/hr OT + FLSA PTO/Holiday Straight-Time + $0.76/mi Reimbursement)
//   2. [Work -> Clinic Floor]       ClinicOpeningAndClosingRoomTurnEngine
//      (100% Zero-PHI Per-Office Morning Setup & End-of-Day Closeout Checklist
//       for all 51 Dermatology Partners Offices)
//   3. [Scouting -> Aubree & Chase] EagleCourtOfHonorAndBirthdayRunwayEngine
//      (Live 18th-Birthday / Target BOR Countdown Runway, Monthly Badge Pace &
//       7-Item Eagle Court of Honor Planning Checklist)
//   4. [Scouting -> Frontier]       FrontierCommissionerAnnualCharterRollupEngine
//      (Full-Year Frontier District · Hawk Mountain Council #528 Unit Visits,
//       Health Breakdown, Roundtable Touchpoints & Recharter Readiness Rollup)
//   5. [Driving -> Kia Garage]      DualKiaTireBatteryAndSeasonalHealthEngine
//      (2023 & 2016 Kia Soul Tire Tread 32nds PA Inspection Guard, 12V Battery
//       Age/Voltage Monitor & Winter/Summer Fluid Readiness)
//   6. [Family -> Home & Binder]    HouseholdEmergencyAndShutoffQuickCardEngine
//      (Birdsboro 19508 Utility Shutoffs, Breaker/Water/HVAC Quick-Card,
//       Storm Readiness Checklist & Donna/Danny Notes — Co-Captain Synced)
//   7. [Today & Anchor / Watch]     MasterCommandSearchAndVaultCapsuleEngine
//      (Instant Offline Search Across All 8 App Domains + Full-Year "Geist
//       Vault Capsule" Archive Summary)
// ============================================================================

private fun roundTenthV62(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun roundCentsV62(v: Double): Double = (v * 100.0).roundToInt() / 100.0

private fun extractArraySliceV62(rawJson: String, field: String): String {
    val keyIdx = rawJson.indexOf("\"$field\"")
    if (keyIdx < 0) return ""
    val bracketStart = rawJson.indexOf('[', keyIdx + field.length + 2)
    if (bracketStart < 0) return ""
    var depth = 0
    var inStr = false
    var escNext = false
    for (i in bracketStart until rawJson.length) {
        val c = rawJson[i]
        if (inStr) {
            if (escNext) escNext = false
            else if (c == '\\') escNext = true
            else if (c == '"') inStr = false
        } else {
            when (c) {
                '"' -> inStr = true
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) return rawJson.substring(bracketStart, i + 1)
                }
            }
        }
    }
    return rawJson.substring(bracketStart)
}

// ============================================================================
// 1. PAYCHECK STUB & BIWEEKLY DIRECT-DEPOSIT RECONCILER ENGINE
// ============================================================================

data class PaycheckStubEntry(
    val id: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val payDateIso: String,
    val actualGrossOnStubUsd: Double = 0.0,
    val actualNetDepositUsd: Double = 0.0,
    val actualMileageDepositUsd: Double = 0.0,
    val notes: String = "",
)

data class PaycheckReconcilerState(
    val estimatedWithholdingPct: Double = 22.0,
    val stubs: List<PaycheckStubEntry> = emptyList(),
)

data class PayPeriodReconciliationReport(
    val periodStartIso: String,
    val periodEndIso: String,
    val regularWorkedHours: Double,
    val overtimeWorkedHours: Double,
    val paidLeaveStraightHours: Double,
    val expectedGrossWagesUsd: Double,
    val expectedNetWagesUsd: Double,
    val reimbursableMiles: Double,
    val expectedMileageReimbursementUsd: Double,
    val actualGrossOnStubUsd: Double,
    val actualNetDepositUsd: Double,
    val actualMileageDepositUsd: Double,
    val grossVarianceUsd: Double,
    val mileageVarianceUsd: Double,
    val statusBadge: String, // "Pending Stub" | "Matched" | "Short Gross Alert" | "Unpaid Mileage Alert"
)

object PaycheckStubAndDepositReconcilerEngine {
    const val SETTINGS_KEY = "v62PaycheckStubReconcilerJson"

    fun parseState(rawJson: String?): PaycheckReconcilerState {
        if (rawJson.isNullOrBlank()) return PaycheckReconcilerState()
        val pct = Wave10JsonCodec.getDouble(rawJson, "estimatedWithholdingPct", 22.0).coerceIn(0.0, 55.0)
        val arrJson = extractArraySliceV62(rawJson, "stubs")
        val stubs = Wave10JsonCodec.splitTopLevelObjects(arrJson).mapNotNull { obj ->
            val start = Wave10JsonCodec.getString(obj, "periodStartIso", "").trim()
            val end = Wave10JsonCodec.getString(obj, "periodEndIso", "").trim()
            if (start.isBlank() || end.isBlank()) return@mapNotNull null
            PaycheckStubEntry(
                id = Wave10JsonCodec.getString(obj, "id", UUID.randomUUID().toString()),
                periodStartIso = start,
                periodEndIso = end,
                payDateIso = Wave10JsonCodec.getString(obj, "payDateIso", end),
                actualGrossOnStubUsd = Wave10JsonCodec.getDouble(obj, "actualGrossOnStubUsd", 0.0).coerceAtLeast(0.0),
                actualNetDepositUsd = Wave10JsonCodec.getDouble(obj, "actualNetDepositUsd", 0.0).coerceAtLeast(0.0),
                actualMileageDepositUsd = Wave10JsonCodec.getDouble(obj, "actualMileageDepositUsd", 0.0).coerceAtLeast(0.0),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }.sortedByDescending { it.periodEndIso }
        return PaycheckReconcilerState(
            estimatedWithholdingPct = pct,
            stubs = stubs,
        )
    }

    fun encodeState(state: PaycheckReconcilerState): String {
        val stubsJson = state.stubs.joinToString(",", prefix = "[", postfix = "]") { s ->
            buildString {
                append("{")
                append("\"id\":\"${Wave10JsonCodec.esc(s.id)}\",")
                append("\"periodStartIso\":\"${Wave10JsonCodec.esc(s.periodStartIso)}\",")
                append("\"periodEndIso\":\"${Wave10JsonCodec.esc(s.periodEndIso)}\",")
                append("\"payDateIso\":\"${Wave10JsonCodec.esc(s.payDateIso)}\",")
                append("\"actualGrossOnStubUsd\":${roundCentsV62(s.actualGrossOnStubUsd)},")
                append("\"actualNetDepositUsd\":${roundCentsV62(s.actualNetDepositUsd)},")
                append("\"actualMileageDepositUsd\":${roundCentsV62(s.actualMileageDepositUsd)},")
                append("\"notes\":\"${Wave10JsonCodec.esc(s.notes)}\"")
                append("}")
            }
        }
        return "{\"estimatedWithholdingPct\":${roundTenthV62(state.estimatedWithholdingPct)},\"stubs\":$stubsJson}"
    }

    fun upsertStub(
        state: PaycheckReconcilerState,
        entry: PaycheckStubEntry,
    ): PaycheckReconcilerState {
        val filtered = state.stubs.filterNot {
            it.id == entry.id || (it.periodStartIso == entry.periodStartIso && it.periodEndIso == entry.periodEndIso)
        }
        return state.copy(stubs = (listOf(entry) + filtered).sortedByDescending { it.periodEndIso })
    }

    fun reconcilePeriod(
        periodStartIso: String,
        periodEndIso: String,
        timeEntries: List<TimeEntryEntity>,
        shifts: List<ShiftEntity>,
        paidLeaveEntries: List<PaidLeaveEntry> = emptyList(),
        stub: PaycheckStubEntry? = null,
        hourlyRateUsd: Double = CommuteMath.DEFAULT_HOURLY_RATE_USD,
        mileageRateUsd: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        estimatedWithholdingPct: Double = 22.0,
    ): PayPeriodReconciliationReport {
        val otRate = roundCentsV62(hourlyRateUsd * 1.5)
        val inWindowEntries = timeEntries.filter {
            !it.isActive && it.dateIso >= periodStartIso && it.dateIso <= periodEndIso
        }
        val byWeek = inWindowEntries.groupBy { te ->
            val ld = runCatching { LocalDate.parse(te.dateIso) }.getOrDefault(LocalDate.now())
            TimeClockMath.mondayOfWeek(ld).toString()
        }
        var totalReg = 0.0
        var totalOt = 0.0
        byWeek.values.forEach { weekList ->
            val sec = weekList.sumOf { TimeClockMath.netWorkedSeconds(it) }
            val hrs = TimeClockMath.decimalHours(sec)
            val (reg, ot) = TimeClockMath.splitRegularAndOvertimeHours(hrs, 40.0)
            totalReg += reg
            totalOt += ot
        }

        val leaveHrs = roundCentsV62(
            paidLeaveEntries
                .filter { it.dateIso >= periodStartIso && it.dateIso <= periodEndIso }
                .sumOf { it.hours.coerceAtLeast(0.0) }
        )
        totalReg = roundCentsV62(totalReg)
        totalOt = roundCentsV62(totalOt)

        val expectedGross = roundCentsV62((totalReg + leaveHrs) * hourlyRateUsd + totalOt * otRate)
        val keepRatio = (1.0 - (estimatedWithholdingPct.coerceIn(0.0, 55.0) / 100.0))
        val expectedNet = roundCentsV62(expectedGross * keepRatio)

        val windowShifts = shifts.filter { it.dateIso >= periodStartIso && it.dateIso <= periodEndIso }
        val reimbMiles = roundTenthV62(
            windowShifts.sumOf { CommuteMath.reimbursableMiles(it.roundTripMiles, deductionMiles, it.clinicId) }
        )
        val expectedReimbUsd = roundCentsV62(
            windowShifts.sumOf { CommuteMath.reimbursementDollars(it.roundTripMiles, deductionMiles, mileageRateUsd, it.clinicId) }
        )

        val actualGross = roundCentsV62(stub?.actualGrossOnStubUsd ?: 0.0)
        val actualNet = roundCentsV62(stub?.actualNetDepositUsd ?: 0.0)
        val actualMil = roundCentsV62(stub?.actualMileageDepositUsd ?: 0.0)

        val hasStubAmounts = stub != null && (actualGross > 0.0 || actualNet > 0.0 || actualMil > 0.0)
        val grossVar = if (actualGross > 0.0) roundCentsV62(actualGross - expectedGross) else 0.0
        val milVar = if (stub != null && (actualMil > 0.0 || expectedReimbUsd > 0.0)) {
            roundCentsV62(actualMil - expectedReimbUsd)
        } else {
            0.0
        }

        val status = when {
            !hasStubAmounts -> "Pending Stub"
            actualGross > 0.0 && grossVar < -5.0 -> "Short Gross Alert"
            expectedReimbUsd > 0.0 && milVar < -1.0 -> "Unpaid Mileage Alert"
            else -> "Matched"
        }

        return PayPeriodReconciliationReport(
            periodStartIso = periodStartIso,
            periodEndIso = periodEndIso,
            regularWorkedHours = totalReg,
            overtimeWorkedHours = totalOt,
            paidLeaveStraightHours = leaveHrs,
            expectedGrossWagesUsd = expectedGross,
            expectedNetWagesUsd = expectedNet,
            reimbursableMiles = reimbMiles,
            expectedMileageReimbursementUsd = expectedReimbUsd,
            actualGrossOnStubUsd = actualGross,
            actualNetDepositUsd = actualNet,
            actualMileageDepositUsd = actualMil,
            grossVarianceUsd = grossVar,
            mileageVarianceUsd = milVar,
            statusBadge = status,
        )
    }

    fun formatPayrollInquiryText(report: PayPeriodReconciliationReport): String = buildString {
        appendLine("CCMA Pay Period Check (${report.periodStartIso} to ${report.periodEndIso})")
        appendLine("• Worked: ${String.format(Locale.US, "%.2f", report.regularWorkedHours)}h Reg + ${String.format(Locale.US, "%.2f", report.overtimeWorkedHours)}h OT (+ ${String.format(Locale.US, "%.2f", report.paidLeaveStraightHours)}h Leave)")
        appendLine("• Expected Gross: ${CommuteMath.formatUsd(report.expectedGrossWagesUsd)} | Stub Gross: ${CommuteMath.formatUsd(report.actualGrossOnStubUsd)} (Diff ${CommuteMath.formatUsd(report.grossVarianceUsd)})")
        appendLine("• Reimbursable Travel: ${report.reimbursableMiles} mi -> Expected ${CommuteMath.formatUsd(report.expectedMileageReimbursementUsd)} | Paid ${CommuteMath.formatUsd(report.actualMileageDepositUsd)}")
        append("• Status: ${report.statusBadge}")
    }
}

// ============================================================================
// 2. CLINIC OPENING & CLOSING ROOM-TURN CHECKLIST ENGINE (100% ZERO PHI)
// ============================================================================

data class ClinicRoomTurnItem(
    val id: String,
    val phase: String, // "opening" | "closing"
    val title: String,
    val detail: String,
)

data class ClinicRoomTurnState(
    val activeClinicId: String = "douglassville",
    val activeDateIso: String = "",
    val openingDonePipe: String = "",
    val closingDonePipe: String = "",
    val officeQuirkNote: String = "",
)

object ClinicOpeningAndClosingRoomTurnEngine {
    const val SETTINGS_KEY = "v62ClinicRoomTurnChecklistJson"

    val CHECKLIST_ITEMS: List<ClinicRoomTurnItem> = listOf(
        ClinicRoomTurnItem("autoclave-power", "opening", "Autoclave Distilled Water & Warmup", "Verify reservoir line & spore test log current"),
        ClinicRoomTurnItem("dewar-ln2-fill", "opening", "LN2 Cryo Canisters Filled", "Top off rooming Cry-Ac canisters from main Dewar"),
        ClinicRoomTurnItem("lido-epi-stock", "opening", "Lido w/ & w/o Epi + Bicarb Dated", "Verify multi-dose vial 28-day open date labels"),
        ClinicRoomTurnItem("biopsy-mohs-trays", "opening", "Shave / Punch / Excision Trays Stocked", "Formalin & Michel's media jars + 15c/3mm/4mm punches"),
        ClinicRoomTurnItem("sharps-capacity", "opening", "Sharps & Biohazard < 3/4 Full", "Swap wall sharps box before morning rush if near line"),
        ClinicRoomTurnItem("ipad-ema-terminals", "opening", "EMA iPads / Room Terminals Charged", "Check battery & pathology label printer roll"),
        ClinicRoomTurnItem("specimen-manifest-count", "closing", "Specimen Jar Count = Manifest Log", "Zero-PHI count match between pathology pickup bag & log"),
        ClinicRoomTurnItem("dirty-instruments-ultrasonic", "closing", "Instruments Soaked / Ultrasonic Run", "No hinged pickups or scissors left dry overnight"),
        ClinicRoomTurnItem("cryo-cannisters-vented", "closing", "Cryo Sprayers Depressurized / Secured", "Return canisters & verify main Dewar cap seated"),
        ClinicRoomTurnItem("cautery-hyfrecator-off", "closing", "Hyfrecator, Exam Lights & Scope Off", "Power down wall units & dock dermatoscopes"),
        ClinicRoomTurnItem("biohazard-red-bag", "closing", "Room Trash & Laundry Reset", "Restock exam table paper rolls & gloves (S/M/L)"),
        ClinicRoomTurnItem("exam-chairs-lights-off", "closing", "Doors Locked & Alarm / Exit Check", "Final sweep of procedure rooms & nurse station"),
    )

    fun parseState(rawJson: String?, todayIso: String = LocalDate.now().toString()): ClinicRoomTurnState {
        if (rawJson.isNullOrBlank()) {
            return ClinicRoomTurnState(activeDateIso = todayIso)
        }
        val savedDate = Wave10JsonCodec.getString(rawJson, "activeDateIso", todayIso)
        val sameDay = savedDate == todayIso
        return ClinicRoomTurnState(
            activeClinicId = Wave10JsonCodec.getString(rawJson, "activeClinicId", "douglassville").ifBlank { "douglassville" },
            activeDateIso = todayIso,
            openingDonePipe = if (sameDay) Wave10JsonCodec.getString(rawJson, "openingDonePipe", "") else "",
            closingDonePipe = if (sameDay) Wave10JsonCodec.getString(rawJson, "closingDonePipe", "") else "",
            officeQuirkNote = Wave10JsonCodec.getString(rawJson, "officeQuirkNote", ""),
        )
    }

    fun encodeState(state: ClinicRoomTurnState): String = buildString {
        append("{")
        append("\"activeClinicId\":\"${Wave10JsonCodec.esc(state.activeClinicId)}\",")
        append("\"activeDateIso\":\"${Wave10JsonCodec.esc(state.activeDateIso)}\",")
        append("\"openingDonePipe\":\"${Wave10JsonCodec.esc(state.openingDonePipe)}\",")
        append("\"closingDonePipe\":\"${Wave10JsonCodec.esc(state.closingDonePipe)}\",")
        append("\"officeQuirkNote\":\"${Wave10JsonCodec.esc(state.officeQuirkNote)}\"")
        append("}")
    }

    fun toggleItem(state: ClinicRoomTurnState, itemId: String, phase: String): ClinicRoomTurnState {
        val currentPipe = if (phase == "closing") state.closingDonePipe else state.openingDonePipe
        val set = currentPipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(itemId)) set.remove(itemId)
        val nextPipe = set.sorted().joinToString("|")
        return if (phase == "closing") state.copy(closingDonePipe = nextPipe) else state.copy(openingDonePipe = nextPipe)
    }

    fun completionSummary(state: ClinicRoomTurnState): Triple<Int, Int, Int> {
        val openDone = state.openingDonePipe.split("|").count { id -> CHECKLIST_ITEMS.any { it.phase == "opening" && it.id == id } }
        val closeDone = state.closingDonePipe.split("|").count { id -> CHECKLIST_ITEMS.any { it.phase == "closing" && it.id == id } }
        val pct = (((openDone + closeDone).toDouble() / CHECKLIST_ITEMS.size.toDouble()) * 100.0).roundToInt()
        return Triple(openDone, closeDone, pct)
    }
}

// ============================================================================
// 3. EAGLE COURT OF HONOR & 18TH-BIRTHDAY COUNTDOWN RUNWAY ENGINE
// ============================================================================

data class YouthEagleRunwayProfile(
    val youthKey: String, // "aubree" | "chase"
    val birthDateIso: String = "",
    val targetBorDateIso: String = "",
    val cohVenue: String = "Birdsboro / Troop Hall",
    val cohDonePipe: String = "",
    val notes: String = "",
)

data class EagleRunwayEvaluation(
    val youthKey: String,
    val eighteenthBirthdayIso: String,
    val daysUntilDeadline: Long,
    val monthsRemaining: Double,
    val remainingBadgesTo21: Int,
    val remainingEagleRequiredTo14: Int,
    val badgesPerMonthNeeded: Double,
    val cohCompletedCount: Int,
    val cohTotalCount: Int,
    val paceHeadline: String,
)

object EagleCourtOfHonorAndBirthdayRunwayEngine {
    const val SETTINGS_KEY = "v62EagleRunwayAndCohJson"

    val COH_CHECKLIST: List<Pair<String, String>> = listOf(
        "national-cert-verify" to "National Eagle Application (#512-728) Verified by Hawk Mountain #528",
        "eagle-kit-hmc528" to "Eagle Presentation Kit & Parent/Mentor Pins Picked Up",
        "venue-reserve" to "Court of Honor Venue & Date Reserved",
        "invitations-sent" to "Family, Troop Key 3 & Frontier Dignitary Invitations Sent",
        "eagle-charge-script" to "Eagle Charge, Trail to Eagle Speaker & Honor Guard Assigned",
        "mentor-pins-ready" to "Scout's Mentor Pin & Parent Pin Remarks Prepared",
        "refreshments-program" to "Printed Program, Display Table & Reception Ready",
    )

    fun parseProfiles(rawJson: String?): Map<String, YouthEagleRunwayProfile> {
        val defaults = mutableMapOf(
            "aubree" to YouthEagleRunwayProfile(youthKey = "aubree"),
            "chase" to YouthEagleRunwayProfile(youthKey = "chase"),
        )
        if (rawJson.isNullOrBlank()) return defaults
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV62(rawJson, "profiles")
        Wave10JsonCodec.splitTopLevelObjects(arrJson).forEach { obj ->
            val key = Wave10JsonCodec.getString(obj, "youthKey", "").lowercase(Locale.US)
            if (key == "aubree" || key == "chase") {
                defaults[key] = YouthEagleRunwayProfile(
                    youthKey = key,
                    birthDateIso = Wave10JsonCodec.getString(obj, "birthDateIso", ""),
                    targetBorDateIso = Wave10JsonCodec.getString(obj, "targetBorDateIso", ""),
                    cohVenue = Wave10JsonCodec.getString(obj, "cohVenue", "Birdsboro / Troop Hall"),
                    cohDonePipe = Wave10JsonCodec.getString(obj, "cohDonePipe", ""),
                    notes = Wave10JsonCodec.getString(obj, "notes", ""),
                )
            }
        }
        return defaults
    }

    fun encodeProfiles(profiles: Map<String, YouthEagleRunwayProfile>): String {
        val list = listOf("aubree", "chase").map { k -> profiles[k] ?: YouthEagleRunwayProfile(youthKey = k) }
        val arr = list.joinToString(",", prefix = "[", postfix = "]") { p ->
            buildString {
                append("{")
                append("\"youthKey\":\"${Wave10JsonCodec.esc(p.youthKey)}\",")
                append("\"birthDateIso\":\"${Wave10JsonCodec.esc(p.birthDateIso)}\",")
                append("\"targetBorDateIso\":\"${Wave10JsonCodec.esc(p.targetBorDateIso)}\",")
                append("\"cohVenue\":\"${Wave10JsonCodec.esc(p.cohVenue)}\",")
                append("\"cohDonePipe\":\"${Wave10JsonCodec.esc(p.cohDonePipe)}\",")
                append("\"notes\":\"${Wave10JsonCodec.esc(p.notes)}\"")
                append("}")
            }
        }
        return "{\"profiles\":$arr}"
    }

    fun toggleCohStep(profile: YouthEagleRunwayProfile, stepId: String): YouthEagleRunwayProfile {
        val set = profile.cohDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(stepId)) set.remove(stepId)
        return profile.copy(cohDonePipe = set.sorted().joinToString("|"))
    }

    fun evaluateRunway(
        profile: YouthEagleRunwayProfile,
        earnedTotalBadges: Int,
        earnedEagleRequiredBadges: Int,
        today: LocalDate = LocalDate.now(),
    ): EagleRunwayEvaluation {
        val rem21 = (21 - earnedTotalBadges.coerceAtLeast(0)).coerceAtLeast(0)
        val rem14 = (14 - earnedEagleRequiredBadges.coerceAtLeast(0)).coerceAtLeast(0)
        val eighteenth = runCatching {
            if (profile.birthDateIso.isNotBlank()) LocalDate.parse(profile.birthDateIso).plusYears(18) else null
        }.getOrNull()
        val targetBor = runCatching {
            if (profile.targetBorDateIso.isNotBlank()) LocalDate.parse(profile.targetBorDateIso) else null
        }.getOrNull()

        val activeDeadline = targetBor ?: eighteenth ?: today.plusMonths(24)
        val daysLeft = ChronoUnit.DAYS.between(today, activeDeadline).coerceAtLeast(0L)
        val monthsLeft = roundTenthV62((daysLeft / 30.4375).coerceAtLeast(0.5))
        val pace = if (rem21 == 0) 0.0 else roundTenthV62(rem21.toDouble() / monthsLeft)
        val cohDone = profile.cohDonePipe.split("|").count { id -> COH_CHECKLIST.any { it.first == id } }

        val headline = when {
            rem21 == 0 && rem14 == 0 -> "All 21 Badges Met — Ready for Eagle Project / BOR & Court of Honor"
            eighteenth == null && targetBor == null -> "$rem21 badge(s) left ($rem14 Eagle-req) · Set birthday or target BOR date for exact pace"
            pace <= 0.6 -> "Comfortable Pace ($pace badges/mo · $daysLeft days to runway target)"
            pace <= 1.2 -> "Steady Focus ($pace badges/mo · $daysLeft days to runway target)"
            else -> "Sprint Window ($pace badges/mo · $daysLeft days remaining)"
        }

        return EagleRunwayEvaluation(
            youthKey = profile.youthKey,
            eighteenthBirthdayIso = eighteenth?.toString().orEmpty(),
            daysUntilDeadline = daysLeft,
            monthsRemaining = monthsLeft,
            remainingBadgesTo21 = rem21,
            remainingEagleRequiredTo14 = rem14,
            badgesPerMonthNeeded = pace,
            cohCompletedCount = cohDone,
            cohTotalCount = COH_CHECKLIST.size,
            paceHeadline = headline,
        )
    }
}

// ============================================================================
// 4. FRONTIER COMMISSIONER ANNUAL UNIT CHARTER & VISIT ROLLUP ENGINE
// ============================================================================

data class FrontierAnnualCharterState(
    val selectedYear: Int = 2026,
    val assignedUnitsCsv: String = "Troop 595, Pack 595",
    val recharterCompletedUnitsPipe: String = "",
    val annualCommissionerNotes: String = "Frontier District · Hawk Mountain Council #528 Annual Commissioner Service Summary",
)

data class FrontierAnnualRollupReport(
    val year: Int,
    val totalTouchpoints: Int,
    val uniqueUnitsServed: Int,
    val strongHealthCount: Int,
    val needsAttentionCount: Int,
    val purviewCouncilEventsCount: Int,
    val roundtableEventsCount: Int,
    val assignedUnits: List<String>,
    val recharterReadyCount: Int,
)

object FrontierCommissionerAnnualCharterRollupEngine {
    const val SETTINGS_KEY = "v62FrontierAnnualCharterRollupJson"

    fun parseState(rawJson: String?, defaultYear: Int = LocalDate.now().year): FrontierAnnualCharterState {
        if (rawJson.isNullOrBlank()) return FrontierAnnualCharterState(selectedYear = defaultYear)
        return FrontierAnnualCharterState(
            selectedYear = Wave10JsonCodec.getInt(rawJson, "selectedYear", defaultYear),
            assignedUnitsCsv = Wave10JsonCodec.getString(rawJson, "assignedUnitsCsv", "Troop 595, Pack 595"),
            recharterCompletedUnitsPipe = Wave10JsonCodec.getString(rawJson, "recharterCompletedUnitsPipe", ""),
            annualCommissionerNotes = Wave10JsonCodec.getString(
                rawJson,
                "annualCommissionerNotes",
                "Frontier District · Hawk Mountain Council #528 Annual Commissioner Service Summary",
            ),
        )
    }

    fun encodeState(state: FrontierAnnualCharterState): String = buildString {
        append("{")
        append("\"selectedYear\":${state.selectedYear},")
        append("\"assignedUnitsCsv\":\"${Wave10JsonCodec.esc(state.assignedUnitsCsv)}\",")
        append("\"recharterCompletedUnitsPipe\":\"${Wave10JsonCodec.esc(state.recharterCompletedUnitsPipe)}\",")
        append("\"annualCommissionerNotes\":\"${Wave10JsonCodec.esc(state.annualCommissionerNotes)}\"")
        append("}")
    }

    fun toggleUnitRecharter(state: FrontierAnnualCharterState, unitName: String): FrontierAnnualCharterState {
        val clean = unitName.trim()
        if (clean.isBlank()) return state
        val set = state.recharterCompletedUnitsPipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(clean)) set.remove(clean)
        return state.copy(recharterCompletedUnitsPipe = set.sorted().joinToString("|"))
    }

    fun buildAnnualRollup(
        state: FrontierAnnualCharterState,
        commissionerLogs: List<CommissionerLogEntity>,
        councilEvents: List<CouncilEventEntity>,
    ): FrontierAnnualRollupReport {
        val yrPrefix = "${state.selectedYear}-"
        val yearLogs = commissionerLogs.filter { it.contactDateIso.startsWith(yrPrefix) }
        val yearEvents = councilEvents.filter {
            it.dateIso.startsWith(yrPrefix) && CalendarPurviewFilter.isCouncilEventInPurview(it)
        }
        val assigned = state.assignedUnitsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("Troop 595", "Pack 595") }
        val doneSet = state.recharterCompletedUnitsPipe.split("|").map { it.trim().lowercase(Locale.US) }.toSet()
        val recharterCount = assigned.count { it.lowercase(Locale.US) in doneSet }

        val uniqueUnits = (yearLogs.map { it.unitName.trim() }.filter { it.isNotBlank() } + assigned)
            .map { it.lowercase(Locale.US) }
            .distinct()
            .size

        val strongCount = yearLogs.count { it.healthStatus.equals("Strong", ignoreCase = true) }
        val needsAttnCount = yearLogs.count {
            it.healthStatus.contains("Attention", ignoreCase = true) ||
                it.healthStatus.contains("At Risk", ignoreCase = true)
        }
        val rtCount = yearEvents.count {
            it.title.contains("Roundtable", ignoreCase = true) ||
                it.roleTag.contains("Roundtable", ignoreCase = true)
        }

        return FrontierAnnualRollupReport(
            year = state.selectedYear,
            totalTouchpoints = yearLogs.size,
            uniqueUnitsServed = uniqueUnits,
            strongHealthCount = strongCount,
            needsAttentionCount = needsAttnCount,
            purviewCouncilEventsCount = yearEvents.size,
            roundtableEventsCount = rtCount,
            assignedUnits = assigned,
            recharterReadyCount = recharterCount,
        )
    }

    fun formatShareableCommissionerPacket(
        state: FrontierAnnualCharterState,
        report: FrontierAnnualRollupReport,
    ): String = buildString {
        appendLine("Frontier District · Hawk Mountain Council #528 (${report.year} Commissioner Rollup)")
        appendLine("• Unit Visits & Touchpoints Logged: ${report.totalTouchpoints} across ${report.uniqueUnitsServed} Frontier unit(s)")
        appendLine("• Charter Renewal Readiness: ${report.recharterReadyCount}/${report.assignedUnits.size} assigned units complete")
        appendLine("• Frontier Roundtables & Purview Events: ${report.roundtableEventsCount} Roundtable(s) / ${report.purviewCouncilEventsCount} total")
        append("• Notes: ${state.annualCommissionerNotes}")
    }
}

// ============================================================================
// 5. DUAL-KIA TIRE TREAD, 12V BATTERY & SEASONAL READINESS ENGINE
// ============================================================================

data class KiaTireAndBatterySpec(
    val vehicleId: String, // "kia-2023" | "kia-2016"
    val treadFront32nds: Int = 8,
    val treadRear32nds: Int = 8,
    val batteryInstallYm: String = "2023-03",
    val batteryRestingVolts: Double = 12.6,
    val washerFluidMode: String = "Winter -20°F De-Icer",
    val wiperBladesStatus: String = "Clear / Streak-Free",
    val notes: String = "",
)

data class KiaTireBatteryEvaluation(
    val vehicleId: String,
    val minTread32nds: Int,
    val treadStatusBadge: String, // "PA Pass · Winter Ready" | "Caution · Replace Before Snow" | "PA Fail Risk (< 3/32\")"
    val estRemainingTireMiles: Int,
    val batteryAgeMonths: Int,
    val batteryStatusBadge: String, // "Healthy 12V" | "Load-Test Before Freeze"
)

object DualKiaTireBatteryAndSeasonalHealthEngine {
    const val SETTINGS_KEY = "v62DualKiaTireBatteryJson"

    fun parseSpecs(rawJson: String?): Map<String, KiaTireAndBatterySpec> {
        val defaults = mutableMapOf(
            "kia-2023" to KiaTireAndBatterySpec(
                vehicleId = "kia-2023",
                treadFront32nds = 8,
                treadRear32nds = 8,
                batteryInstallYm = "2023-03",
                batteryRestingVolts = 12.6,
                notes = "My 2023 Kia Soul · Primary Travel CCMA Commuter",
            ),
            "kia-2016" to KiaTireAndBatterySpec(
                vehicleId = "kia-2016",
                treadFront32nds = 7,
                treadRear32nds = 7,
                batteryInstallYm = "2024-09",
                batteryRestingVolts = 12.5,
                notes = "Alyssa's 2016 Kia Soul · Family & Co-Captain",
            ),
        )
        if (rawJson.isNullOrBlank()) return defaults
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV62(rawJson, "vehicles")
        Wave10JsonCodec.splitTopLevelObjects(arrJson).forEach { obj ->
            val vid = Wave10JsonCodec.getString(obj, "vehicleId", "")
            if (vid == "kia-2023" || vid == "kia-2016") {
                defaults[vid] = KiaTireAndBatterySpec(
                    vehicleId = vid,
                    treadFront32nds = Wave10JsonCodec.getInt(obj, "treadFront32nds", 8).coerceIn(1, 12),
                    treadRear32nds = Wave10JsonCodec.getInt(obj, "treadRear32nds", 8).coerceIn(1, 12),
                    batteryInstallYm = Wave10JsonCodec.getString(obj, "batteryInstallYm", "2023-03"),
                    batteryRestingVolts = Wave10JsonCodec.getDouble(obj, "batteryRestingVolts", 12.6).coerceIn(10.0, 14.8),
                    washerFluidMode = Wave10JsonCodec.getString(obj, "washerFluidMode", "Winter -20°F De-Icer"),
                    wiperBladesStatus = Wave10JsonCodec.getString(obj, "wiperBladesStatus", "Clear / Streak-Free"),
                    notes = Wave10JsonCodec.getString(obj, "notes", ""),
                )
            }
        }
        return defaults
    }

    fun encodeSpecs(specs: Map<String, KiaTireAndBatterySpec>): String {
        val list = listOf("kia-2023", "kia-2016").map { id -> specs[id] ?: KiaTireAndBatterySpec(vehicleId = id) }
        val arr = list.joinToString(",", prefix = "[", postfix = "]") { s ->
            buildString {
                append("{")
                append("\"vehicleId\":\"${Wave10JsonCodec.esc(s.vehicleId)}\",")
                append("\"treadFront32nds\":${s.treadFront32nds},")
                append("\"treadRear32nds\":${s.treadRear32nds},")
                append("\"batteryInstallYm\":\"${Wave10JsonCodec.esc(s.batteryInstallYm)}\",")
                append("\"batteryRestingVolts\":${roundCentsV62(s.batteryRestingVolts)},")
                append("\"washerFluidMode\":\"${Wave10JsonCodec.esc(s.washerFluidMode)}\",")
                append("\"wiperBladesStatus\":\"${Wave10JsonCodec.esc(s.wiperBladesStatus)}\",")
                append("\"notes\":\"${Wave10JsonCodec.esc(s.notes)}\"")
                append("}")
            }
        }
        return "{\"vehicles\":$arr}"
    }

    fun evaluateVehicle(
        spec: KiaTireAndBatterySpec,
        today: LocalDate = LocalDate.now(),
    ): KiaTireBatteryEvaluation {
        val minTread = minOf(spec.treadFront32nds, spec.treadRear32nds)
        val treadStatus = when {
            minTread <= 2 -> "PA Fail Risk (< 3/32\")"
            minTread <= 4 -> "Caution · Replace Before Snow"
            else -> "PA Pass · Winter Ready"
        }
        val usable32ndsAbove2 = (minTread - 2).coerceAtLeast(0)
        val estMiles = usable32ndsAbove2 * 3500

        val installYm = runCatching { YearMonth.parse(spec.batteryInstallYm) }.getOrDefault(YearMonth.from(today).minusMonths(24))
        val ageMonths = ChronoUnit.MONTHS.between(installYm, YearMonth.from(today)).toInt().coerceAtLeast(0)
        val battBadge = if (ageMonths >= 42 || spec.batteryRestingVolts < 12.35) {
            "Load-Test Before Freeze"
        } else {
            "Healthy 12V"
        }

        return KiaTireBatteryEvaluation(
            vehicleId = spec.vehicleId,
            minTread32nds = minTread,
            treadStatusBadge = treadStatus,
            estRemainingTireMiles = estMiles,
            batteryAgeMonths = ageMonths,
            batteryStatusBadge = battBadge,
        )
    }
}

// ============================================================================
// 6. HOUSEHOLD EMERGENCY, UTILITY SHUTOFF & BINDER QUICK-CARD ENGINE (19508)
// ============================================================================

data class HouseholdEmergencyShutoffState(
    val mainWaterShutoffLoc: String = "Basement front wall (quarter-turn ball valve)",
    val electricalPanelLoc: String = "Basement utility wall — 200A main breaker at top",
    val hvacAndFilterSpec: String = "Emergency switch at stairs · 16x25x1 pleated filter",
    val internetRouterNote: String = "Modem + Wi-Fi router power strip (unplug 30s to reset)",
    val localEmergencyContacts: String = "Birdsboro / Berks Non-Emergency · Alyssa Co-Captain · Mom (Donna)",
    val donnaAndDannyQuickNote: String = "Donna local errand check-in · Danny (SC) weekly call",
    val stormReadyDonePipe: String = "flashlights-charged|kia-gas-half-tank",
)

object HouseholdEmergencyAndShutoffQuickCardEngine {
    const val SETTINGS_KEY = "v62HouseholdEmergencyShutoffJson"

    val STORM_CHECKLIST: List<Pair<String, String>> = listOf(
        "flashlights-charged" to "Headlamps, Lanterns & Power Banks Charged",
        "sump-backup-ok" to "Basement / Sump & Gutters Clear Before Heavy Rain/Ice",
        "kia-gas-half-tank" to "2023 & 2016 Kia Souls >= 1/2 Tank Before Winter Storm",
        "water-jugs-stocked" to "Drinking Water & Easy Pantry Meals Stocked",
        "med-cooler-packs" to "Ice Packs Frozen & Home First-Aid Kit Stocked",
        "donna-checkin-call" to "Check In on Mom (Donna) Before / After Severe Weather",
    )

    fun parseState(rawJson: String?): HouseholdEmergencyShutoffState {
        if (rawJson.isNullOrBlank()) return HouseholdEmergencyShutoffState()
        val def = HouseholdEmergencyShutoffState()
        return HouseholdEmergencyShutoffState(
            mainWaterShutoffLoc = Wave10JsonCodec.getString(rawJson, "mainWaterShutoffLoc", def.mainWaterShutoffLoc),
            electricalPanelLoc = Wave10JsonCodec.getString(rawJson, "electricalPanelLoc", def.electricalPanelLoc),
            hvacAndFilterSpec = Wave10JsonCodec.getString(rawJson, "hvacAndFilterSpec", def.hvacAndFilterSpec),
            internetRouterNote = Wave10JsonCodec.getString(rawJson, "internetRouterNote", def.internetRouterNote),
            localEmergencyContacts = Wave10JsonCodec.getString(rawJson, "localEmergencyContacts", def.localEmergencyContacts),
            donnaAndDannyQuickNote = Wave10JsonCodec.getString(rawJson, "donnaAndDannyQuickNote", def.donnaAndDannyQuickNote),
            stormReadyDonePipe = Wave10JsonCodec.getString(rawJson, "stormReadyDonePipe", def.stormReadyDonePipe),
        )
    }

    fun encodeState(state: HouseholdEmergencyShutoffState): String = buildString {
        append("{")
        append("\"mainWaterShutoffLoc\":\"${Wave10JsonCodec.esc(state.mainWaterShutoffLoc)}\",")
        append("\"electricalPanelLoc\":\"${Wave10JsonCodec.esc(state.electricalPanelLoc)}\",")
        append("\"hvacAndFilterSpec\":\"${Wave10JsonCodec.esc(state.hvacAndFilterSpec)}\",")
        append("\"internetRouterNote\":\"${Wave10JsonCodec.esc(state.internetRouterNote)}\",")
        append("\"localEmergencyContacts\":\"${Wave10JsonCodec.esc(state.localEmergencyContacts)}\",")
        append("\"donnaAndDannyQuickNote\":\"${Wave10JsonCodec.esc(state.donnaAndDannyQuickNote)}\",")
        append("\"stormReadyDonePipe\":\"${Wave10JsonCodec.esc(state.stormReadyDonePipe)}\"")
        append("}")
    }

    fun toggleStormItem(state: HouseholdEmergencyShutoffState, itemId: String): HouseholdEmergencyShutoffState {
        val set = state.stormReadyDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(itemId)) set.remove(itemId)
        return state.copy(stormReadyDonePipe = set.sorted().joinToString("|"))
    }
}

// ============================================================================
// 7. MASTER GLOBAL COMMAND SEARCH & "GEIST VAULT CAPSULE" ARCHIVE ENGINE
// ============================================================================

data class GlobalCommandSearchHit(
    val id: String,
    val domain: String, // "Clinic" | "Playbook" | "Shift" | "Merit Badge" | "Frontier" | "Kia Garage" | "Family" | "Journal"
    val title: String,
    val subtitle: String,
    val dateIso: String = "",
)

data class GeistVaultYearCapsule(
    val year: Int,
    val shiftsCompleted: Int,
    val distinctClinicsWorked: Int,
    val totalCommuteMiles: Double,
    val reimbursableMiles: Double,
    val taxFreeReimbursementUsd: Double,
    val meritBadgesCounseledCompleted: Int,
    val mbSessionsHosted: Int,
    val frontierCommissionerVisits: Int,
    val purviewCouncilEvents: Int,
    val kiaServiceRecords: Int,
    val journalReflectionsLogged: Int,
)

object MasterCommandSearchAndVaultCapsuleEngine {
    const val SETTINGS_KEY = "v62VaultCapsuleNotesJson"

    fun searchAllDomains(
        query: String,
        clinics: List<ClinicEntity>,
        playbooks: List<ClinicPlaybookEntity>,
        shifts: List<ShiftEntity>,
        meritBadges: List<MeritBadgeEntity>,
        scoutProgress: List<ScoutProgressEntity>,
        mbSessions: List<MbSessionEntity>,
        councilEvents: List<CouncilEventEntity>,
        commissionerLogs: List<CommissionerLogEntity>,
        serviceLogs: List<ServiceLogEntity>,
        familyItems: List<FamilyItemEntity>,
        journalEntries: List<JournalEntryEntity>,
        maxHits: Int = 25,
    ): List<GlobalCommandSearchHit> {
        val q = query.trim().lowercase(Locale.US)
        if (q.length < 2) return emptyList()
        val clinicMap = clinics.associateBy { it.id }
        val badgeMap = meritBadges.associateBy { it.id }
        val hits = ArrayList<GlobalCommandSearchHit>()

        clinics.forEach { c ->
            if ("${c.name} ${c.address} ${c.routeNote} ${c.state}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "clinic-${c.id}",
                    domain = "Clinic",
                    title = "${c.name} (${c.state})",
                    subtitle = "${c.oneWayMiles} mi one-way · ${c.estDriveMinutes} min · ${c.address}",
                )
            }
        }

        playbooks.filter { it.hasAnyContent }.forEach { pb ->
            val cName = clinicMap[pb.clinicId]?.name ?: pb.clinicId
            val hay = "$cName ${pb.parkingNote} ${pb.providerPrefs} ${pb.lunchSpot} ${pb.notes}".lowercase(Locale.US)
            if (hay.contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "pb-${pb.clinicId}",
                    domain = "Playbook",
                    title = "$cName Office Playbook",
                    subtitle = listOf(pb.providerPrefs, pb.parkingNote, pb.lunchSpot).filter { it.isNotBlank() }.joinToString(" · "),
                )
            }
        }

        shifts.forEach { sh ->
            val cName = clinicMap[sh.clinicId]?.name ?: sh.clinicId
            if ("$cName ${sh.dateIso} ${sh.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "shift-${sh.id}",
                    domain = "Shift",
                    title = "Derm Partners — $cName (${sh.dateIso})",
                    subtitle = "${sh.startTime}–${sh.endTime} · ${sh.roundTripMiles} mi RT · ${sh.notes}".trimEnd(' ', '·'),
                    dateIso = sh.dateIso,
                )
            }
        }

        meritBadges.forEach { mb ->
            if ("${mb.name} ${mb.category} ${mb.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "mb-${mb.id}",
                    domain = "Merit Badge",
                    title = "${mb.name}${if (mb.isEagle) " (Eagle Required)" else ""}",
                    subtitle = "${mb.category} · ${mb.notes}",
                )
            }
        }

        scoutProgress.forEach { sp ->
            val bName = badgeMap[sp.badgeId]?.name ?: sp.badgeId
            if ("${sp.scoutName} ${sp.troop} $bName ${sp.status} ${sp.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "sp-${sp.id}",
                    domain = "Merit Badge",
                    title = "${sp.scoutName} — $bName (${sp.status})",
                    subtitle = "${sp.troop} · ${sp.notes}".trimEnd(' ', '·'),
                )
            }
        }

        mbSessions.forEach { sess ->
            val bName = badgeMap[sess.badgeId]?.name ?: sess.badgeId
            if ("${sess.scoutName} $bName ${sess.dateIso} ${sess.locationOrLink} ${sess.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "mbs-${sess.id}",
                    domain = "Merit Badge",
                    title = "$bName Session — ${sess.scoutName}",
                    subtitle = "${sess.dateIso} · ${sess.format} · ${sess.locationOrLink}",
                    dateIso = sess.dateIso,
                )
            }
        }

        councilEvents.filter { CalendarPurviewFilter.isCouncilEventInPurview(it) }.forEach { ce ->
            if ("${ce.title} ${ce.district} ${ce.roleTag} ${ce.location} ${ce.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "ce-${ce.id}",
                    domain = "Frontier",
                    title = "[${ce.district}] ${ce.title}",
                    subtitle = "${ce.dateIso} · ${ce.location}",
                    dateIso = ce.dateIso,
                )
            }
        }

        commissionerLogs.forEach { cl ->
            if ("${cl.unitName} ${cl.touchpointType} ${cl.healthStatus} ${cl.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "cl-${cl.id}",
                    domain = "Frontier",
                    title = "${cl.unitName} — ${cl.touchpointType}",
                    subtitle = "${cl.contactDateIso} · Health: ${cl.healthStatus} · ${cl.notes}",
                    dateIso = cl.contactDateIso,
                )
            }
        }

        serviceLogs.forEach { sl ->
            val kiaLabel = if (sl.vehicleId == "kia-2016") "2016 Kia Soul" else "2023 Kia Soul"
            if ("$kiaLabel ${sl.serviceType} ${sl.dateIso} ${sl.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "sl-${sl.id}",
                    domain = "Kia Garage",
                    title = "$kiaLabel — ${sl.serviceType}",
                    subtitle = "${sl.dateIso} @ ${sl.odometer} mi · ${sl.notes}",
                    dateIso = sl.dateIso,
                )
            }
        }

        familyItems.forEach { fi ->
            if ("${fi.title} ${fi.lane} ${fi.subtag} ${fi.notes}".lowercase(Locale.US).contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "fam-${fi.id}",
                    domain = "Family",
                    title = "[${fi.lane.uppercase(Locale.US)}] ${fi.title}",
                    subtitle = "${fi.subtag} ${fi.dueDateIso} · ${fi.notes}".trim(),
                    dateIso = fi.dueDateIso,
                )
            }
        }

        journalEntries.forEach { je ->
            val hay = "${je.entryDateIso} ${je.prompt1} ${je.prompt2} ${je.prompt3} ${je.prompt4} ${je.prompt5}".lowercase(Locale.US)
            if (hay.contains(q)) {
                hits += GlobalCommandSearchHit(
                    id = "je-${je.id}",
                    domain = "Journal",
                    title = "Anchor ${je.mode.replaceFirstChar { it.uppercase() }} (${je.entryDateIso})",
                    subtitle = listOf(je.prompt1, je.prompt2).filter { it.isNotBlank() }.joinToString(" · "),
                    dateIso = je.entryDateIso,
                )
            }
        }

        return hits.take(maxHits)
    }

    fun buildYearCapsule(
        year: Int,
        shifts: List<ShiftEntity>,
        scoutProgress: List<ScoutProgressEntity>,
        mbSessions: List<MbSessionEntity>,
        councilEvents: List<CouncilEventEntity>,
        commissionerLogs: List<CommissionerLogEntity>,
        serviceLogs: List<ServiceLogEntity>,
        journalEntries: List<JournalEntryEntity>,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        reimbRatePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): GeistVaultYearCapsule {
        val prefix = "$year-"
        val yrShifts = shifts.filter { it.dateIso.startsWith(prefix) }
        val totalMiles = roundTenthV62(yrShifts.sumOf { it.roundTripMiles })
        val reimbMiles = roundTenthV62(
            yrShifts.sumOf { CommuteMath.reimbursableMiles(it.roundTripMiles, deductionMiles, it.clinicId) }
        )
        val reimbUsd = roundCentsV62(
            yrShifts.sumOf { CommuteMath.reimbursementDollars(it.roundTripMiles, deductionMiles, reimbRatePerMile, it.clinicId) }
        )
        val completedBadges = scoutProgress.count { it.status.equals("Completed", ignoreCase = true) }
        val yrSessions = mbSessions.count { it.dateIso.startsWith(prefix) }
        val yrComm = commissionerLogs.count { it.contactDateIso.startsWith(prefix) }
        val yrCouncil = councilEvents.count {
            it.dateIso.startsWith(prefix) && CalendarPurviewFilter.isCouncilEventInPurview(it)
        }
        val yrKia = serviceLogs.count { it.dateIso.startsWith(prefix) }
        val yrJournal = journalEntries.count { it.entryDateIso.startsWith(prefix) }

        return GeistVaultYearCapsule(
            year = year,
            shiftsCompleted = yrShifts.size,
            distinctClinicsWorked = yrShifts.map { it.clinicId }.distinct().size,
            totalCommuteMiles = totalMiles,
            reimbursableMiles = reimbMiles,
            taxFreeReimbursementUsd = reimbUsd,
            meritBadgesCounseledCompleted = completedBadges,
            mbSessionsHosted = yrSessions,
            frontierCommissionerVisits = yrComm,
            purviewCouncilEvents = yrCouncil,
            kiaServiceRecords = yrKia,
            journalReflectionsLogged = yrJournal,
        )
    }

    fun formatShareableCapsuleText(c: GeistVaultYearCapsule): String = buildString {
        appendLine("Geist Command Center — ${c.year} Vault Capsule")
        appendLine("• Travel CCMA: ${c.shiftsCompleted} shift(s) across ${c.distinctClinicsWorked} Derm Partners office(s) (${c.totalCommuteMiles} total mi · ${c.reimbursableMiles} reimb mi = ${CommuteMath.formatUsd(c.taxFreeReimbursementUsd)})")
        appendLine("• Scouting & Frontier #528: ${c.meritBadgesCounseledCompleted} Merit Badge sign-off(s), ${c.mbSessionsHosted} session(s), ${c.frontierCommissionerVisits} Frontier unit visit(s), ${c.purviewCouncilEvents} purview schedule item(s)")
        append("• Garage & Anchor: ${c.kiaServiceRecords} Kia Soul service log(s) · ${c.journalReflectionsLogged} Anchor reflection(s)")
    }
}
