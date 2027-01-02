package com.geist.commandcenter.data

import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 · WAVE 10 (v8.0.0 · Build 80000 · MAJOR UPGRADE #2)
// 100% Pure Kotlin (zero org.json dependency for JVM JUnit compatibility)
//   1. Family Co-Captain 2.0: Instant QR / Drive One-Tap Diff Merge Preview +
//      Role-Tailored Home Dashboards (Alyssa, Aubree, Chase, Mom Donna)
//   2. Work: Complete Bi-Weekly Payroll & Mileage Sign-Off Packet (Printable
//      HTML/Text Summary + CSV Bundle + Sign-Off Stamp Ledger)
//   3. Scouting: Interactive Youth Trail-to-Eagle Readiness Timeline Poster
//      (Printable & Shareable for Troop Committee / Scoutmaster Conferences)
//   4. PlayStation Hub 2.0: Custom Scheme & 4-Audible Tree Designer (CFB 27 &
//      Madden 27) + 12-Team CFP & NFL Eagles Playoff Bracket Simulator
//   5. Android Auto Mirror 2.0 (2023 Kia Soul 10.25" MediaBrowserServiceCompat):
//      Smart Workday vs. Off-Day Family Car Deck Mode, Hands-Free End-of-Week
//      Commute Recap & Steering-Wheel Voice-Tagged Family Errand Triage
// ============================================================================

private fun roundCentsV80(v: Double): Double = (v * 100.0).roundToInt() / 100.0
private fun roundTenthV80(v: Double): Double = (v * 10.0).roundToInt() / 10.0

private fun extractArraySliceV80(rawJson: String, field: String): String {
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

private fun extractObjectSliceV80(rawJson: String, field: String): String {
    val keyIdx = rawJson.indexOf("\"$field\"")
    if (keyIdx < 0) return ""
    val braceStart = rawJson.indexOf('{', keyIdx + field.length + 2)
    if (braceStart < 0) return ""
    var depth = 0
    var inStr = false
    var escNext = false
    for (i in braceStart until rawJson.length) {
        val c = rawJson[i]
        if (inStr) {
            if (escNext) escNext = false
            else if (c == '\\') escNext = true
            else if (c == '"') inStr = false
        } else {
            when (c) {
                '"' -> inStr = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return rawJson.substring(braceStart, i + 1)
                }
            }
        }
    }
    return rawJson.substring(braceStart)
}

private fun parseStringArrayV80(arraySlice: String): List<String> {
    if (arraySlice.isBlank()) return emptyList()
    return Regex("\"((?:\\\\.|[^\"\\\\])*)\"")
        .findAll(arraySlice)
        .map { m ->
            m.groupValues[1]
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .replace("\\n", "\n")
        }
        .toList()
}

private fun encodeStringArrayV80(items: List<String>): String =
    items.joinToString(prefix = "[", postfix = "]", separator = ",") { "\"${Wave10JsonCodec.esc(it)}\"" }

// ============================================================================
// 1. FAMILY CO-CAPTAIN 2.0: INSTANT DIFF MERGE BANNER & ROLE DASHBOARDS
// ============================================================================

data class CoCaptainDiffPreview(
    val senderDevice: String,
    val exportedAtIso: String,
    val newOrChangedFamilyTasks: Int,
    val kia2023DeltaMiles: Int,
    val kia2016DeltaMiles: Int,
    val changedSharedBoardsCount: Int,
    val changedSharedKeys: List<String>,
)

data class RoleTailoredDashboardView(
    val roleId: String, // alyssa | aubree | chase | donna
    val headline: String,
    val primaryTileTitle: String,
    val primaryTileLines: List<String>,
    val secondaryTileTitle: String,
    val secondaryTileLines: List<String>,
    val tertiaryTileTitle: String,
    val tertiaryTileLines: List<String>,
)

object CoCaptainSyncV2AndRoleDashboardsEngine {
    const val SETTINGS_KEY_ROLE_FOCUS = "v80RoleDashboardFocusJson"
    val VALID_ROLES = listOf("alyssa", "aubree", "chase", "donna")

    fun parseSavedRole(rawJson: String?, fallbackRole: String = "alyssa"): String {
        if (rawJson.isNullOrBlank()) return if (fallbackRole in VALID_ROLES) fallbackRole else "alyssa"
        val r = Wave10JsonCodec.getString(rawJson, "role", fallbackRole).lowercase(Locale.US)
        return if (r in VALID_ROLES) r else "alyssa"
    }

    fun encodeSavedRole(roleId: String, focusNote: String = ""): String {
        val cleanRole = if (roleId in VALID_ROLES) roleId else "alyssa"
        return "{\"role\":\"${Wave10JsonCodec.esc(cleanRole)}\",\"focusNote\":\"${Wave10JsonCodec.esc(focusNote)}\"}"
    }

    fun computeDiffPreview(
        rawShareInput: String,
        localVehicles: List<VehicleEntity>,
        localFamilyItems: List<FamilyItemEntity>,
        localSettings: Map<String, String>,
    ): CoCaptainDiffPreview? {
        val packet = CoCaptainTwoWaySyncEngine.decodeFromShareInput(rawShareInput) ?: return null
        val localById = localFamilyItems.associateBy { it.id }
        var taskDiffs = 0
        for (inc in packet.familyItems) {
            val loc = localById[inc.id]
            if (loc == null || loc.completed != inc.completed || loc.title != inc.title) {
                taskDiffs++
            }
        }
        val cur2023 = localVehicles.firstOrNull { it.id == "kia-2023" }?.odometer ?: 0
        val cur2016 = localVehicles.firstOrNull { it.id == "kia-2016" }?.odometer ?: 0
        val changedKeys = packet.sharedSafeSettings
            .filter { (k, v) -> v.isNotBlank() && localSettings[k] != v }
            .keys
            .toList()

        return CoCaptainDiffPreview(
            senderDevice = packet.senderDevice,
            exportedAtIso = packet.exportedAtIso,
            newOrChangedFamilyTasks = taskDiffs,
            kia2023DeltaMiles = max(0, packet.kia2023Odometer - cur2023),
            kia2016DeltaMiles = max(0, packet.kia2016Odometer - cur2016),
            changedSharedBoardsCount = changedKeys.size,
            changedSharedKeys = changedKeys,
        )
    }

    fun buildRoleDashboardSummary(
        roleId: String,
        vehicles: List<VehicleEntity>,
        familyItems: List<FamilyItemEntity>,
        settings: Map<String, String>,
    ): RoleTailoredDashboardView {
        val cleanRole = if (roleId in VALID_ROLES) roleId else "alyssa"
        val carpoolSlots = FamilyCarpoolMatrixEngine.parseSlots(settings[FamilyCarpoolMatrixEngine.SETTINGS_KEY])
        val pantryLow = SharedPantryParLevelEngine.parseItems(settings[SharedPantryParLevelEngine.SETTINGS_KEY])
            .filter { it.onHand < it.parTarget }
        val streaks = KidsRoutineStreaksEngine.parse(settings[KidsRoutineStreaksEngine.SETTINGS_KEY], LocalDate.now().toString())
        val pamphlets = KidsPamphletReadingProgressEngine.parseItems(settings[KidsPamphletReadingProgressEngine.SETTINGS_KEY])
        val home19508 = Home19508SeasonalApplianceEngine.parseTasks(settings[Home19508SeasonalApplianceEngine.SETTINGS_KEY])
        val arrival = CoCaptainLiveArrivalAndWeekendEngine.parseArrival(
            settings[CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY]
        )

        return when (cleanRole) {
            "aubree" -> {
                val openAubree = familyItems.count { it.lane == "aubree" && !it.completed }
                val aubreePamphlets = pamphlets.filter { it.youthKey == "aubree" }
                    .map { "${it.badgeName}: ${it.chaptersDone}/${it.totalChapters} ch" }
                    .ifEmpty { listOf("Star → Life → Eagle binder ready") }
                val aubreeRides = carpoolSlots.filter { it.youthName.contains("Aubree", ignoreCase = true) }
                    .map { "${it.dayLabel}: ${it.activityName} (Pick: ${it.pickupDriver})" }
                RoleTailoredDashboardView(
                    roleId = "aubree",
                    headline = "Aubree · Star → Eagle, Marching Band & Softball",
                    primaryTileTitle = "🔥 Routine & Open Tasks",
                    primaryTileLines = listOf(
                        "${streaks.aubreeStreakDays}-day routine streak",
                        "$openAubree open Aubree lane task(s)",
                    ),
                    secondaryTileTitle = "⚜️ Star → Life → Eagle Pamphlets",
                    secondaryTileLines = aubreePamphlets,
                    tertiaryTileTitle = "🥎🎺 Softball, Band & Troop Rides",
                    tertiaryTileLines = aubreeRides.ifEmpty { listOf("No assigned rides today") },
                )
            }
            "chase" -> {
                val openChase = familyItems.count { it.lane == "chase" && !it.completed }
                val chasePamphlets = pamphlets.filter { it.youthKey == "chase" }
                    .map { "${it.badgeName}: ${it.chaptersDone}/${it.totalChapters} ch" }
                    .ifEmpty { listOf("Trail to First Class skills active") }
                val chaseRides = carpoolSlots.filter { it.youthName.contains("Chase", ignoreCase = true) }
                    .map { "${it.dayLabel}: ${it.activityName} (Pick: ${it.pickupDriver})" }
                RoleTailoredDashboardView(
                    roleId = "chase",
                    headline = "Chase · Trail to Eagle, Baseball & BICYFL Football",
                    primaryTileTitle = "🔥 Routine & Open Tasks",
                    primaryTileLines = listOf(
                        "${streaks.chaseStreakDays}-day routine streak",
                        "$openChase open Chase lane task(s)",
                    ),
                    secondaryTileTitle = "🧭 Trail to First Class & Pamphlets",
                    secondaryTileLines = chasePamphlets,
                    tertiaryTileTitle = "⚾🏈 Baseball, BICYFL & Troop Rides",
                    tertiaryTileLines = chaseRides.ifEmpty { listOf("No assigned rides today") },
                )
            }
            "donna" -> {
                val donnaOpen = familyItems.filter { it.lane == "donna" && !it.completed }
                    .take(4)
                    .map { "• ${it.title}" }
                    .ifEmpty { listOf("All Mom Donna errands caught up!") }
                val donnaCarpool = carpoolSlots.filter {
                    it.dropoffDriver.contains("Donna", ignoreCase = true) ||
                        it.pickupDriver.contains("Donna", ignoreCase = true)
                }.map { "[${it.dayLabel}] ${it.youthName} · ${it.activityName} (${it.timeWindow})" }
                    .ifEmpty { listOf("No Grandma carpool legs assigned right now") }
                RoleTailoredDashboardView(
                    roleId = "donna",
                    headline = "Mom (Donna) · Birdsboro Support & Grandma Carpool View",
                    primaryTileTitle = "💐 Open Mom Donna Errands / Rides",
                    primaryTileLines = donnaOpen,
                    secondaryTileTitle = "🚙 Grandma Donna Carpool Legs",
                    secondaryTileLines = donnaCarpool,
                    tertiaryTileTitle = "🏠 Birdsboro Corridor Status",
                    tertiaryTileLines = listOf(arrival.statusHeadline.ifBlank { "Home in Birdsboro (19508)" }),
                )
            }
            else -> {
                val kia16 = vehicles.firstOrNull { it.id == "kia-2016" }
                val alyssaRides = carpoolSlots.filter {
                    it.dropoffDriver.startsWith("Alyssa", ignoreCase = true) ||
                        it.pickupDriver.startsWith("Alyssa", ignoreCase = true)
                }.take(3).map { "[${it.dayLabel}] ${it.youthName} · ${it.activityName} (${it.timeWindow})" }
                RoleTailoredDashboardView(
                    roleId = "alyssa",
                    headline = "Alyssa · Co-Captain Mode (iPhone 15 Plus & 2016 Kia Soul)",
                    primaryTileTitle = "🚗 Chad Arrival & 2016 Kia Soul",
                    primaryTileLines = listOf(
                        arrival.statusHeadline.ifBlank { "Home in Birdsboro (19508)" },
                        if (kia16 != null) "2016 Kia Soul: ${kia16.odometer} mi · Insp ${kia16.inspectionDue}" else "2016 Kia Soul Ready",
                    ),
                    secondaryTileTitle = "🚙 Alyssa's Carpool Legs",
                    secondaryTileLines = alyssaRides.ifEmpty { listOf("No Alyssa carpool legs assigned") },
                    tertiaryTileTitle = "🛒 Pantry Par & 19508 Home",
                    tertiaryTileLines = listOf(
                        "${pantryLow.size} staple(s) below par · ${home19508.size} 19508 home tasks tracked"
                    ),
                )
            }
        }
    }
}

// ============================================================================
// 2. WORK: COMPLETE BI-WEEKLY PAYROLL & MILEAGE SIGN-OFF PACKET
// ============================================================================

data class BiweeklyPayrollShiftLine(
    val dateIso: String,
    val clinicName: String,
    val isHomeRuleZero: Boolean,
    val carMiles: Double,
    val reimbMiles: Double,
    val payoutUsd: Double,
    val ruleLabel: String,
)

data class BiweeklyPayrollMileageSignoffPacket(
    val periodStartIso: String,
    val periodEndIso: String,
    val week1Hours: Double,
    val week2Hours: Double,
    val regularHours: Double,
    val overtimeHours: Double,
    val hourlyRateUsd: Double,
    val overtimeRateUsd: Double,
    val grossWagesUsd: Double,
    val totalCarMiles: Double,
    val totalReimbMiles: Double,
    val interOfficeHopMiles: Double,
    val totalMileageReimbUsd: Double,
    val combinedGrossAndMileageUsd: Double,
    val signedOffStamp: String,
    val shiftLines: List<BiweeklyPayrollShiftLine>,
)

object BiweeklyPayrollMileageSignoffPacketEngine {
    const val SETTINGS_KEY_STAMPS = "v80PayrollSignoffStampsJson"

    fun parseStamps(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        Regex("\"((?:\\\\.|[^\"\\\\])+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
            .findAll(rawJson)
            .forEach { m ->
                out[m.groupValues[1]] = m.groupValues[2].replace("\\\"", "\"")
            }
        return out
    }

    fun encodeStamps(stamps: Map<String, String>): String =
        stamps.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
                "\"${Wave10JsonCodec.esc(k)}\":\"${Wave10JsonCodec.esc(v)}\""
            }

    fun buildPacket(
        periodStartIso: String,
        periodEndIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): BiweeklyPayrollMileageSignoffPacket {
        val hourlyRate = settings["hourlyPayRate"]?.toDoubleOrNull() ?: 21.96
        val otRate = roundCentsV80(hourlyRate * 1.5) // $32.94/hr
        val mileageRate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val deductMiles = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val clinicMap = clinics.associateBy { it.id }

        val startLd = runCatching { LocalDate.parse(periodStartIso) }.getOrDefault(LocalDate.now().minusDays(13))
        val week1EndIso = startLd.plusDays(6).toString()

        val periodEntries = timeEntries
            .filter { it.dateIso in periodStartIso..periodEndIso }
            .sortedBy { it.dateIso }

        val w1Hrs = periodEntries
            .filter { it.dateIso <= week1EndIso }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) } / 3600.0
        val w2Hrs = periodEntries
            .filter { it.dateIso > week1EndIso }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) } / 3600.0

        val regHours = min(40.0, w1Hrs) + min(40.0, w2Hrs)
        val otHours = max(0.0, w1Hrs - 40.0) + max(0.0, w2Hrs - 40.0)
        val grossWages = roundCentsV80(regHours * hourlyRate + otHours * otRate)

        val periodShifts = shifts
            .filter { it.dateIso in periodStartIso..periodEndIso }
            .sortedBy { it.dateIso }

        var carMi = 0.0
        var reimbMi = 0.0
        var reimbUsd = 0.0

        val lines = ArrayList<BiweeklyPayrollShiftLine>()
        for (sh in periodShifts) {
            val cName = clinicMap[sh.clinicId]?.name ?: sh.clinicId
            val homeRuleZero = !CommuteMath.isClinicReimbursable(sh.clinicId)
            val eligible = if (homeRuleZero) 0.0 else max(0.0, sh.roundTripMiles - deductMiles)
            val payout = roundCentsV80(eligible * mileageRate)
            carMi += sh.roundTripMiles
            reimbMi += eligible
            reimbUsd += payout
            lines += BiweeklyPayrollShiftLine(
                dateIso = sh.dateIso,
                clinicName = cName,
                isHomeRuleZero = homeRuleZero,
                carMiles = roundTenthV80(sh.roundTripMiles),
                reimbMiles = roundTenthV80(eligible),
                payoutUsd = payout,
                ruleLabel = if (homeRuleZero) {
                    "Berks 5-Office Local Rule ($0.00)"
                } else {
                    "-${String.format(Locale.US, "%.1f", deductMiles)} mi base @ ${CommuteMath.formatUsd(mileageRate)}/mi"
                },
            )
        }

        // Include inter-office split-shift clinic hops (100% @ $0.76/mi, zero -6.9 mi deduction)
        val transfers = MissedPunchAndSplitShiftFixerEngine
            .parseTransfers(settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY])
            .filter { it.dateIso in periodStartIso..periodEndIso }
        var hopMilesTotal = 0.0
        for (hop in transfers) {
            val fromN = clinicMap[hop.fromClinicId]?.name ?: hop.fromClinicId
            val toN = clinicMap[hop.toClinicId]?.name ?: hop.toClinicId
            val hopUsd = roundCentsV80(hop.transferMiles * mileageRate)
            hopMilesTotal += hop.transferMiles
            carMi += hop.transferMiles
            reimbMi += hop.transferMiles
            reimbUsd += hopUsd
            lines += BiweeklyPayrollShiftLine(
                dateIso = hop.dateIso,
                clinicName = "Inter-Office Hop: $fromN -> $toN",
                isHomeRuleZero = false,
                carMiles = roundTenthV80(hop.transferMiles),
                reimbMiles = roundTenthV80(hop.transferMiles),
                payoutUsd = hopUsd,
                ruleLabel = "100% Inter-Office Split-Shift Hop @ ${CommuteMath.formatUsd(mileageRate)}/mi",
            )
        }

        val stamps = parseStamps(settings[SETTINGS_KEY_STAMPS])
        val periodKey = "${periodStartIso}_$periodEndIso"
        val stamp = stamps[periodKey].orEmpty()

        return BiweeklyPayrollMileageSignoffPacket(
            periodStartIso = periodStartIso,
            periodEndIso = periodEndIso,
            week1Hours = roundCentsV80(w1Hrs),
            week2Hours = roundCentsV80(w2Hrs),
            regularHours = roundCentsV80(regHours),
            overtimeHours = roundCentsV80(otHours),
            hourlyRateUsd = hourlyRate,
            overtimeRateUsd = otRate,
            grossWagesUsd = grossWages,
            totalCarMiles = roundTenthV80(carMi),
            totalReimbMiles = roundTenthV80(reimbMi),
            interOfficeHopMiles = roundTenthV80(hopMilesTotal),
            totalMileageReimbUsd = roundCentsV80(reimbUsd),
            combinedGrossAndMileageUsd = roundCentsV80(grossWages + reimbUsd),
            signedOffStamp = stamp,
            shiftLines = lines,
        )
    }

    fun exportCsvBundle(packet: BiweeklyPayrollMileageSignoffPacket): String {
        val sb = StringBuilder()
        sb.appendLine("Section,Date,Office_Or_Metric,Car_Miles_Or_RegHrs,Eligible_Miles_Or_OTHrs,Policy_Rule,Amount_USD")
        sb.appendLine(
            String.format(
                Locale.US,
                "PAYROLL_SUMMARY,%s..%s,\"Regular & OT Wages ($%.2f / $%.2f)\",%.2f,%.2f,\"40h/wk OT split (Wk1 %.2fh / Wk2 %.2fh)\",%.2f",
                packet.periodStartIso,
                packet.periodEndIso,
                packet.hourlyRateUsd,
                packet.overtimeRateUsd,
                packet.regularHours,
                packet.overtimeHours,
                packet.week1Hours,
                packet.week2Hours,
                packet.grossWagesUsd,
            )
        )
        for (line in packet.shiftLines) {
            sb.appendLine(
                String.format(
                    Locale.US,
                    "MILEAGE_SHIFT,%s,\"%s\",%.1f,%.1f,\"%s\",%.2f",
                    line.dateIso,
                    line.clinicName.replace("\"", "'"),
                    line.carMiles,
                    line.reimbMiles,
                    line.ruleLabel.replace("\"", "'"),
                    line.payoutUsd,
                )
            )
        }
        sb.appendLine(
            String.format(
                Locale.US,
                "PACKET_TOTAL,%s..%s,\"Gross Wages + Tax-Free Mileage\",%.1f,%.1f,\"%s\",%.2f",
                packet.periodStartIso,
                packet.periodEndIso,
                packet.totalCarMiles,
                packet.totalReimbMiles,
                packet.signedOffStamp.ifBlank { "Pending Sign-Off" }.replace("\"", "'"),
                packet.combinedGrossAndMileageUsd,
            )
        )
        return sb.toString()
    }

    fun buildPrintablePacketSummary(packet: BiweeklyPayrollMileageSignoffPacket): String {
        val sb = StringBuilder()
        sb.appendLine("CHAD GEIST · TRAVEL DERMATOLOGY CCMA — BI-WEEKLY PAYROLL & MILEAGE SIGN-OFF PACKET")
        sb.appendLine("Pay Period: ${packet.periodStartIso} to ${packet.periodEndIso} | Status: ${packet.signedOffStamp.ifBlank { "Pending Sign-Off" }}")
        sb.appendLine(
            String.format(
                Locale.US,
                "Worked Hours: %.2fh Regular ($%.2f/hr) + %.2fh OT ($%.2f/hr) = Est Gross Wages $%.2f",
                packet.regularHours,
                packet.hourlyRateUsd,
                packet.overtimeHours,
                packet.overtimeRateUsd,
                packet.grossWagesUsd,
            )
        )
        sb.appendLine(
            String.format(
                Locale.US,
                "Mileage: %.1f Actual Kia Miles | %.1f Eligible Travel Miles (incl %.1f Hop Mi) = +$%.2f Tax-Free",
                packet.totalCarMiles,
                packet.totalReimbMiles,
                packet.interOfficeHopMiles,
                packet.totalMileageReimbUsd,
            )
        )
        sb.appendLine(String.format(Locale.US, "Combined Gross + Mileage Packet Total: $%.2f", packet.combinedGrossAndMileageUsd))
        sb.appendLine("--------------------------------------------------------------------------------")
        packet.shiftLines.forEach { l ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    "%s | %-30s | RT %.1f mi | Reimb %.1f mi | +$%.2f (%s)",
                    l.dateIso,
                    l.clinicName,
                    l.carMiles,
                    l.reimbMiles,
                    l.payoutUsd,
                    l.ruleLabel,
                )
            )
        }
        return sb.toString()
    }
}

// ============================================================================
// 3. SCOUTING: INTERACTIVE YOUTH TRAIL-TO-EAGLE READINESS TIMELINE POSTER
// ============================================================================

data class EagleTimelineRankStop(
    val rankName: String,
    val status: String, // EARNED | IN_PROGRESS | UPCOMING
    val requirementFocus: String,
)

data class YouthEagleTimelinePoster(
    val youthKey: String, // aubree | chase
    val youthFullName: String,
    val councilHeader: String,
    val earnedMeritBadges: Int,
    val eagleRequiredEarned: Int,
    val campingNightsTotal: Int,
    val serviceHoursTotal: Double,
    val conferenceGoalNote: String,
    val rankStops: List<EagleTimelineRankStop>,
)

object YouthEagleTimelinePosterEngine {
    const val SETTINGS_KEY_NOTES = "v80EagleTimelinePosterNotesJson"

    fun parseNotes(rawJson: String?): Map<String, String> =
        BiweeklyPayrollMileageSignoffPacketEngine.parseStamps(rawJson)

    fun encodeNotes(notes: Map<String, String>): String =
        BiweeklyPayrollMileageSignoffPacketEngine.encodeStamps(notes)

    fun buildPoster(
        youthKey: String,
        settings: Map<String, String>,
    ): YouthEagleTimelinePoster {
        val cleanKid = if (youthKey.lowercase(Locale.US) == "chase") "chase" else "aubree"
        val fullName = if (cleanKid == "aubree") "Aubree Geist" else "Chase Geist"
        val sbRaw = settings["scoutbookPlus_${cleanKid}_json"].orEmpty()
        val badgesSlice = extractArraySliceV80(sbRaw, "completedBadges")
        val badgeObjs = Wave10JsonCodec.splitTopLevelObjects(badgesSlice)
        val earnedTotal = if (badgeObjs.isNotEmpty()) badgeObjs.size else if (cleanKid == "aubree") 9 else 3
        val eagleReq = if (badgeObjs.isNotEmpty()) {
            badgeObjs.count { Wave10JsonCodec.getBool(it, "isEagleRequired", false) }
        } else {
            if (cleanKid == "aubree") 6 else 2
        }
        val campingNights = Wave10JsonCodec.getInt(
            sbRaw,
            "campingNightsTotal",
            if (cleanKid == "aubree") 24 else 11,
        )
        val serviceHours = Wave10JsonCodec.getDouble(
            sbRaw,
            "serviceHoursTotal",
            if (cleanKid == "aubree") 18.0 else 8.0,
        )

        val notesMap = parseNotes(settings[SETTINGS_KEY_NOTES])
        val defaultGoal = if (cleanKid == "aubree") {
            "Target Life Scoutmaster Conference & BOR this season, then launch Eagle Service Project proposal."
        } else {
            "Complete Tenderfoot & Second Class outdoor skills at HMSR #528 & Troop campouts."
        }
        val goalNote = notesMap["${cleanKid}_conferenceGoal"]?.takeIf { it.isNotBlank() } ?: defaultGoal

        val rankStops = listOf(
            EagleTimelineRankStop(
                rankName = "Scout",
                status = "EARNED",
                requirementFocus = "Scout Oath, Law, Outdoor Code & Youth Protection",
            ),
            EagleTimelineRankStop(
                rankName = "Tenderfoot",
                status = if (cleanKid == "aubree") "EARNED" else "IN_PROGRESS",
                requirementFocus = "Campout tent pitching, patrol cooking, first aid & fitness benchmark",
            ),
            EagleTimelineRankStop(
                rankName = "Second Class",
                status = if (cleanKid == "aubree") "EARNED" else "UPCOMING",
                requirementFocus = "5-mile compass hike, Firem'n Chit, Safe Swim & 5 troop activities",
            ),
            EagleTimelineRankStop(
                rankName = "First Class",
                status = if (cleanKid == "aubree") "EARNED" else "UPCOMING",
                requirementFocus = "Patrol camp menu lead, lashings, orienteering & water rescue",
            ),
            EagleTimelineRankStop(
                rankName = "Star",
                status = if (cleanKid == "aubree") "EARNED" else "UPCOMING",
                requirementFocus = "6 Merit Badges (4 Eagle-req), 6h service & 4 mo POR tenure",
            ),
            EagleTimelineRankStop(
                rankName = "Life",
                status = if (cleanKid == "aubree") "IN_PROGRESS" else "UPCOMING",
                requirementFocus = "11 Merit Badges (7 Eagle-req), 6h service (3h conservation), Teaching EDGE & 4 mo POR",
            ),
            EagleTimelineRankStop(
                rankName = "Eagle Scout",
                status = "UPCOMING",
                requirementFocus = "21 Merit Badges (14 Eagle-req), 6 mo Life POR, Eagle Service Project & BOR",
            ),
        )

        return YouthEagleTimelinePoster(
            youthKey = cleanKid,
            youthFullName = fullName,
            councilHeader = "Hawk Mountain Council #528 · Frontier District · Kittatinny Lodge #5",
            earnedMeritBadges = earnedTotal,
            eagleRequiredEarned = eagleReq,
            campingNightsTotal = campingNights,
            serviceHoursTotal = roundTenthV80(serviceHours),
            conferenceGoalNote = goalNote,
            rankStops = rankStops,
        )
    }

    fun buildShareablePosterText(poster: YouthEagleTimelinePoster): String {
        val sb = StringBuilder()
        sb.appendLine(poster.councilHeader.uppercase(Locale.US))
        sb.appendLine("${poster.youthFullName} — Trail-to-Eagle Readiness Timeline Poster")
        sb.appendLine(
            "Merit Badges: ${poster.earnedMeritBadges}/21 (${poster.eagleRequiredEarned}/14 Eagle-Req) | " +
                "Camping: ${poster.campingNightsTotal} nights | Service: ${poster.serviceHoursTotal} hrs"
        )
        sb.appendLine("Scoutmaster Conference / Committee Goal: ${poster.conferenceGoalNote}")
        sb.appendLine("------------------------------------------------------------------------")
        poster.rankStops.forEach { stop ->
            val icon = when (stop.status) {
                "EARNED" -> "[EARNED]"
                "IN_PROGRESS" -> "[ACTIVE]"
                else -> "[NEXT]  "
            }
            sb.appendLine("$icon ${stop.rankName} — ${stop.requirementFocus}")
        }
        return sb.toString()
    }
}

// ============================================================================
// 4. PLAYSTATION HUB 2.0: 4-AUDIBLE TREE DESIGNER & PLAYOFF BRACKET SIMULATOR
// ============================================================================

data class FormationAudibleTree(
    val id: String,
    val gameTag: String, // CFB 27 | Madden 27
    val formationName: String,
    val squareQuickPass: String,
    val triangleRunRpo: String,
    val l1PlayActionShot: String,
    val r1ManBeaterScreen: String,
    val hotRouteAndRedZoneNote: String,
)

data class PlayoffBracketSimState(
    val mode: String, // CFP_12_TEAM | NFL_EAGLES_PLAYOFF
    val quarterfinalWinners: List<String>,
    val semifinalWinners: List<String>,
    val nationalOrSuperBowlChamp: String,
)

data class PlayStationClipboardV2State(
    val trees: List<FormationAudibleTree>,
    val bracket: PlayoffBracketSimState,
)

object PlayStationCoachClipboardV2Engine {
    const val SETTINGS_KEY = "v80Ps5SchemeAudibleBracketJson"

    val CFP_QUARTERFINAL_PAIRS: List<Pair<String, String>> = listOf(
        "#1 Penn State" to "#8 Notre Dame",
        "#4 Ohio State" to "#5 Georgia",
        "#2 Oregon" to "#7 Clemson",
        "#3 Texas" to "#6 Miami",
    )

    val NFL_DIVISIONAL_PAIRS: List<Pair<String, String>> = listOf(
        "#1 Philadelphia Eagles" to "#6 Tampa Bay",
        "#2 Detroit Lions" to "#5 Green Bay",
        "#1 Kansas City" to "#4 Houston",
        "#2 Buffalo Bills" to "#3 Baltimore",
    )

    fun defaultTrees(): List<FormationAudibleTree> = listOf(
        FormationAudibleTree(
            id = "aud-cfb-gun-trips",
            gameTag = "CFB 27",
            formationName = "Gun Trips TE (Penn State Spread)",
            squareQuickPass = "Mesh Spot / Stick (TE flat + Slot drag)",
            triangleRunRpo = "Inside Zone Split / RPO Alert Bubble",
            l1PlayActionShot = "PA Boot Over (Deep Crosser vs Cover 3/4)",
            r1ManBeaterScreen = "HB Slip Screen / Texas Angle",
            hotRouteAndRedZoneNote = "Vs Cover 0 Blitz: Hot-route TE to Delay Drag & RB to Pass Block",
        ),
        FormationAudibleTree(
            id = "aud-cfb-bunch-quads",
            gameTag = "CFB 27",
            formationName = "Gun Bunch Quads Open (2-Minute / 3rd & Medium)",
            squareQuickPass = "Z-Spot & Corner Flood",
            triangleRunRpo = "QB Power Read / Draw",
            l1PlayActionShot = "Verticals (Seam wheel vs Cover 2)",
            r1ManBeaterScreen = "WR Tunnel Screen",
            hotRouteAndRedZoneNote = "Inside 10-yd line: Point WR on Return Zig + RB Option Route",
        ),
        FormationAudibleTree(
            id = "aud-mad-bunch-offset",
            gameTag = "Madden 27",
            formationName = "Gun Bunch Offset (Philadelphia Eagles)",
            squareQuickPass = "Double Post (C-Route + RB In-Route)",
            triangleRunRpo = "Inside Zone (Barkley Weak-Box Audible)",
            l1PlayActionShot = "PA Read (Deep Crosser to A.J. Brown)",
            r1ManBeaterScreen = "Z-Spot / Mesh Post",
            hotRouteAndRedZoneNote = "Red Zone Inside 5: Audible to Goal Line Tush Push / Stick Nod TE",
        ),
    )

    fun defaultBracket(mode: String = "CFP_12_TEAM"): PlayoffBracketSimState {
        val pairs = if (mode == "NFL_EAGLES_PLAYOFF") NFL_DIVISIONAL_PAIRS else CFP_QUARTERFINAL_PAIRS
        return PlayoffBracketSimState(
            mode = if (mode == "NFL_EAGLES_PLAYOFF") "NFL_EAGLES_PLAYOFF" else "CFP_12_TEAM",
            quarterfinalWinners = pairs.map { it.first },
            semifinalWinners = listOf(pairs[0].first, pairs[2].first),
            nationalOrSuperBowlChamp = pairs[0].first,
        )
    }

    fun parse(rawJson: String?): PlayStationClipboardV2State {
        if (rawJson.isNullOrBlank()) {
            return PlayStationClipboardV2State(trees = defaultTrees(), bracket = defaultBracket())
        }
        val treesArr = extractArraySliceV80(rawJson, "trees")
        val parsedTrees = Wave10JsonCodec.splitTopLevelObjects(treesArr).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val form = Wave10JsonCodec.getString(obj, "formationName")
            if (id.isBlank() || form.isBlank()) null
            else FormationAudibleTree(
                id = id,
                gameTag = Wave10JsonCodec.getString(obj, "gameTag", "CFB 27"),
                formationName = form,
                squareQuickPass = Wave10JsonCodec.getString(obj, "squareQuickPass", "Mesh / Stick"),
                triangleRunRpo = Wave10JsonCodec.getString(obj, "triangleRunRpo", "Inside Zone"),
                l1PlayActionShot = Wave10JsonCodec.getString(obj, "l1PlayActionShot", "PA Crossers"),
                r1ManBeaterScreen = Wave10JsonCodec.getString(obj, "r1ManBeaterScreen", "HB Screen"),
                hotRouteAndRedZoneNote = Wave10JsonCodec.getString(obj, "hotRouteAndRedZoneNote", ""),
            )
        }.ifEmpty { defaultTrees() }

        val brObj = extractObjectSliceV80(rawJson, "bracket")
        val bracket = if (brObj.isBlank()) {
            defaultBracket()
        } else {
            val mode = Wave10JsonCodec.getString(brObj, "mode", "CFP_12_TEAM")
            val def = defaultBracket(mode)
            val qf = parseStringArrayV80(extractArraySliceV80(brObj, "quarterfinalWinners"))
            val sf = parseStringArrayV80(extractArraySliceV80(brObj, "semifinalWinners"))
            val champ = Wave10JsonCodec.getString(brObj, "nationalOrSuperBowlChamp", def.nationalOrSuperBowlChamp)
            PlayoffBracketSimState(
                mode = def.mode,
                quarterfinalWinners = if (qf.size == 4) qf else def.quarterfinalWinners,
                semifinalWinners = if (sf.size == 2) sf else def.semifinalWinners,
                nationalOrSuperBowlChamp = champ.ifBlank { def.nationalOrSuperBowlChamp },
            )
        }
        return PlayStationClipboardV2State(trees = parsedTrees, bracket = bracket)
    }

    fun encode(state: PlayStationClipboardV2State): String {
        val treesJson = state.trees.joinToString(",", "[", "]") { t ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(t.id)}\"," +
                "\"gameTag\":\"${Wave10JsonCodec.esc(t.gameTag)}\"," +
                "\"formationName\":\"${Wave10JsonCodec.esc(t.formationName)}\"," +
                "\"squareQuickPass\":\"${Wave10JsonCodec.esc(t.squareQuickPass)}\"," +
                "\"triangleRunRpo\":\"${Wave10JsonCodec.esc(t.triangleRunRpo)}\"," +
                "\"l1PlayActionShot\":\"${Wave10JsonCodec.esc(t.l1PlayActionShot)}\"," +
                "\"r1ManBeaterScreen\":\"${Wave10JsonCodec.esc(t.r1ManBeaterScreen)}\"," +
                "\"hotRouteAndRedZoneNote\":\"${Wave10JsonCodec.esc(t.hotRouteAndRedZoneNote)}\"" +
                "}"
        }
        val b = state.bracket
        val brJson = "{" +
            "\"mode\":\"${Wave10JsonCodec.esc(b.mode)}\"," +
            "\"quarterfinalWinners\":${encodeStringArrayV80(b.quarterfinalWinners)}," +
            "\"semifinalWinners\":${encodeStringArrayV80(b.semifinalWinners)}," +
            "\"nationalOrSuperBowlChamp\":\"${Wave10JsonCodec.esc(b.nationalOrSuperBowlChamp)}\"" +
            "}"
        return "{\"trees\":$treesJson,\"bracket\":$brJson}"
    }

    fun advanceQuarterfinalWinner(
        current: PlayStationClipboardV2State,
        matchIndex: Int,
        winnerTeam: String,
    ): PlayStationClipboardV2State {
        if (matchIndex !in 0..3) return current
        val nextQf = current.bracket.quarterfinalWinners.toMutableList()
        while (nextQf.size < 4) nextQf += "#1 Penn State"
        nextQf[matchIndex] = winnerTeam
        val nextSf = listOf(nextQf[0], nextQf[2])
        return current.copy(
            bracket = current.bracket.copy(
                quarterfinalWinners = nextQf,
                semifinalWinners = nextSf,
                nationalOrSuperBowlChamp = nextSf[0],
            )
        )
    }
}

// ============================================================================
// 5. ANDROID AUTO MIRROR 2.0: SMART WORKDAY VS. OFF-DAY CAR DECK,
//    END-OF-WEEK COMMUTE RECAP & VOICE-TAGGED FAMILY ERRAND TRIAGE
// ============================================================================

data class TriagedCarFamilyErrand(
    val lane: String, // alyssa | aubree | chase | donna | danny
    val subtag: String,
    val cleanedTitle: String,
    val familyItem: FamilyItemEntity,
    val spokenConfirmation: String,
)

data class WeekCommuteRecapMetrics(
    val mondayIso: String,
    val sundayIso: String,
    val shiftsCount: Int,
    val workedHours: Double,
    val carMiles: Double,
    val reimbursableMiles: Double,
    val taxFreeMileageUsd: Double,
)

object AndroidAutoMirrorV2Engine {
    const val SETTINGS_KEY_DECK_MODE = "v80AutoDeckModeOverride" // AUTO_SMART | WORKDAY | OFF_DAY_FAMILY
    const val CMD_SPEAK_WEEK_COMMUTE_RECAP = "cmd:v80_speak_week_commute_recap"
    const val CMD_SPEAK_OFF_DAY_FAMILY_DECK = "cmd:v80_speak_off_day_family_deck"

    fun resolveEffectiveDeckMode(
        todayIso: String,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
    ): String {
        val overrideVal = settings[SETTINGS_KEY_DECK_MODE].orEmpty().uppercase(Locale.US)
        if (overrideVal == "WORKDAY") return "WORKDAY"
        if (overrideVal == "OFF_DAY_FAMILY") return "OFF_DAY_FAMILY"
        val isWorkday = OrganizationSectionEngine.isScheduledToWorkOnDate(
            dateIso = todayIso,
            shifts = shifts,
            timeEntries = timeEntries,
        )
        return if (isWorkday) "WORKDAY" else "OFF_DAY_FAMILY"
    }

    fun computeWeekCommuteRecap(
        todayIso: String,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): WeekCommuteRecapMetrics {
        val todayLd = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val mondayLd = TimeClockMath.mondayOfWeek(todayLd)
        val sundayLd = mondayLd.plusDays(6)
        val monIso = mondayLd.toString()
        val sunIso = sundayLd.toString()

        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

        val wkShifts = shifts.filter { it.dateIso in monIso..sunIso }
        val carMi = wkShifts.sumOf { it.roundTripMiles }
        val reimbMi = wkShifts.sumOf { sh ->
            if (!CommuteMath.isClinicReimbursable(sh.clinicId)) 0.0 else max(0.0, sh.roundTripMiles - deduct)
        }
        val hops = MissedPunchAndSplitShiftFixerEngine
            .parseTransfers(settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY])
            .filter { it.dateIso in monIso..sunIso }
        val hopMi = hops.sumOf { it.transferMiles }

        val totalCar = roundTenthV80(carMi + hopMi)
        val totalReimbMi = roundTenthV80(reimbMi + hopMi)
        val totalUsd = roundCentsV80(totalReimbMi * rate)

        val wkHrs = timeEntries
            .filter { it.dateIso in monIso..sunIso }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) } / 3600.0

        return WeekCommuteRecapMetrics(
            mondayIso = monIso,
            sundayIso = sunIso,
            shiftsCount = wkShifts.size,
            workedHours = roundTenthV80(wkHrs),
            carMiles = totalCar,
            reimbursableMiles = totalReimbMi,
            taxFreeMileageUsd = totalUsd,
        )
    }

    fun buildEndOfWeekCommuteRecapCarRow(
        todayIso: String,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): CarMediaDeckItem {
        val recap = computeWeekCommuteRecap(todayIso, shifts, timeEntries, settings, nowEpochMs)
        val kia23 = vehicles.firstOrNull { it.id == "kia-2023" }
        val odoPart = if (kia23 != null) " 2023 Kia Soul odometer ${kia23.odometer} miles." else ""
        return CarMediaDeckItem(
            mediaId = CMD_SPEAK_WEEK_COMMUTE_RECAP,
            title = String.format(
                Locale.US,
                "📊 Week Commute Recap: +%s (%.1f mi · %.1fh)",
                CommuteMath.formatUsd(recap.taxFreeMileageUsd),
                recap.carMiles,
                recap.workedHours,
            ),
            subtitle = "${recap.shiftsCount} shifts (${recap.mondayIso}..${recap.sundayIso}) · ${recap.reimbursableMiles} reimb mi · Tap to hear",
            isBrowsable = false,
            spokenScript = String.format(
                Locale.US,
                "End of week commute recap. You logged %d clinic shifts, %.1f worked hours, and %.1f car miles, earning %s in tax free travel mileage.%s",
                recap.shiftsCount,
                recap.workedHours,
                recap.carMiles,
                CommuteMath.formatUsd(recap.taxFreeMileageUsd),
                odoPart,
            ),
        )
    }

    fun buildOffDayFamilyCarHeroRow(
        settings: Map<String, String>,
    ): CarMediaDeckItem {
        val weekendSlots = CoCaptainLiveArrivalAndWeekendEngine.parseWeekendSlots(
            settings[CoCaptainLiveArrivalAndWeekendEngine.WEEKEND_SETTINGS_KEY]
        )
        val leadPlan = weekendSlots.firstOrNull { it.planTitle.isNotBlank() }
        val planText = if (leadPlan != null) {
            "${leadPlan.slotLabel}: ${leadPlan.planTitle}"
        } else {
            "Kids' ballfields, Mom Donna errands & Hawk Mountain #528 sites ready"
        }
        return CarMediaDeckItem(
            mediaId = CMD_SPEAK_OFF_DAY_FAMILY_DECK,
            title = "🏕️ Off-Day Family & Scouting Car Deck Active",
            subtitle = "$planText · Tap to hear weekend family briefing",
            isBrowsable = false,
            spokenScript = "Off clinic day family car deck active. $planText. Open Kia and Family or Scouting 5 2 8 for 1 tap field and camp navigation.",
        )
    }

    /**
     * Steering-wheel mic phrases starting with or addressing Alyssa, Aubree, Chase,
     * Mom / Donna, Danny, or Grocery auto-create a structured `FamilyItemEntity`
     * directly in that Family Hub lane!
     */
    fun triageSpokenFamilyErrand(
        rawTranscript: String,
        todayIso: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TriagedCarFamilyErrand? {
        val trimmed = rawTranscript.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase(Locale.US)

        data class MatchSpec(
            val prefixes: List<String>,
            val lane: String,
            val laneDisplay: String,
            val subtag: String,
        )

        val specs = listOf(
            MatchSpec(
                prefixes = listOf("for alyssa ", "tell alyssa ", "alyssa: ", "alyssa "),
                lane = "alyssa",
                laneDisplay = "Alyssa Co-Captain",
                subtag = "Kia Voice Errand",
            ),
            MatchSpec(
                prefixes = listOf("for aubree ", "tell aubree ", "aubree: ", "aubree "),
                lane = "aubree",
                laneDisplay = "Aubree",
                subtag = "Kia Voice Note",
            ),
            MatchSpec(
                prefixes = listOf("for chase ", "tell chase ", "chase: ", "chase "),
                lane = "chase",
                laneDisplay = "Chase",
                subtag = "Kia Voice Note",
            ),
            MatchSpec(
                prefixes = listOf("for mom donna ", "mom donna ", "for mom ", "for donna ", "mom: ", "donna: ", "mom ", "donna "),
                lane = "donna",
                laneDisplay = "Mom Donna",
                subtag = "Corridor Errand",
            ),
            MatchSpec(
                prefixes = listOf("tell danny ", "for danny ", "brother danny ", "danny: ", "danny "),
                lane = "danny",
                laneDisplay = "Brother Danny",
                subtag = "Catch-Up",
            ),
            MatchSpec(
                prefixes = listOf("grocery ", "groceries ", "buy "),
                lane = "alyssa",
                laneDisplay = "Alyssa Shared Grocery",
                subtag = "Grocery / Pantry",
            ),
        )

        for (spec in specs) {
            val hit = spec.prefixes.firstOrNull { lower.startsWith(it) }
            if (hit != null) {
                val body = trimmed.substring(hit.length).trim().trimStart(':', '-', ',').trim()
                    .ifBlank { trimmed }
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                val entity = FamilyItemEntity(
                    id = "auto-v80-${UUID.randomUUID()}",
                    lane = spec.lane,
                    title = body,
                    subtag = spec.subtag,
                    dueDateIso = todayIso,
                    completed = false,
                    notes = "Voice-triaged from 2023 Kia Soul Steering-Wheel Mic",
                    createdAt = nowEpochMs,
                )
                return TriagedCarFamilyErrand(
                    lane = spec.lane,
                    subtag = spec.subtag,
                    cleanedTitle = body,
                    familyItem = entity,
                    spokenConfirmation = "Added to ${spec.laneDisplay} lane: $body.",
                )
            }
        }
        return null
    }
}
