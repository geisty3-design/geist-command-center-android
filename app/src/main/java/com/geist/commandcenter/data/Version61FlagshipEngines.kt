package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — WAVE 9 (v6.1.0):
//   1. [Work -> Pay / Frontier Tax] YearEndTaxAndW2ReadinessEngine
//      (W-2 Gross Wage Check @ $21.96/hr + $32.94/hr OT, Tax-Free $0.76/mi
//       Reimbursed Clinic Mileage Rollup, IRS $0.14/mi Scouting Charitable
//       Packet & 7-Item CPA / TurboTax Year-End Folder Checklist)
//   2. [Work -> Clock & Planners]   DermAutoclaveSporeAndColdChainEngine
//      (100% Zero-PHI Weekly Autoclave Biological Spore Strip Indicator,
//       Med/Biologics Fridge 36°F–46°F Log & Eyewash / Sharps Safety Check)
//   3. [Scouting -> Frontier]       FrontierRoundtableProgramAndAgendaEngine
//      (Wednesday Frontier District Roundtable Agenda, Safety Moment,
//       Breakout Notes, Unit Roll-Call & 1-Tap District Recap)
//   4. [Scouting -> Kids]           YouthPositionOfResponsibilityTenureEngine
//      (Aubree & Chase Position of Responsibility Tenure Clock for Star [4m],
//       Life [6m] & Eagle [6m] with live elapsed days & target met date)
//   5. [Driving -> Cost & Garage]   DualKiaFuelFillUpAndMpgLogEngine
//      (2023 & 2016 Kia Soul Pump Fill-Up Log, Real-World Tank MPG, $/Mile
//       Fuel Cost & Net Profit Margin against $0.76/mi Reimbursement)
//   6. [Family -> Home & Mom/Danny] FamilyTripAndWeekendGetawayPlannerEngine
//      (Danny SC Visit / Beach / Tournament Weekend Planner + Birdsboro 19508
//       Pre-Departure House Lockup & Packing Checklist)
//   7. [Anchor Journal / Watch]     WeeklyWinsAndGratitudeTimeCapsuleEngine
//      (Pinned Family, Clinic & Scouting Wins Time Capsule + Recent Anchor
//       Reflection Highlights)
// ============================================================================

private fun roundTenthV61(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun roundCentsV61(v: Double): Double = (v * 100.0).roundToInt() / 100.0

private fun parseBoolV61(rawObj: String, field: String, defaultVal: Boolean): Boolean {
    val hit = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(rawObj)?.groupValues?.get(1)
    return when (hit) {
        "true" -> true
        "false" -> false
        else -> defaultVal
    }
}

private fun extractArraySliceV61(rawJson: String, field: String): String {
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
// 1. YEAR-END TAX, W-2 & IRS CHARITABLE SCOUTING PACKET ENGINE
// ============================================================================

data class YearEndTaxVaultState(
    val selectedTaxYear: Int = 2026,
    val scoutingVolunteerMiles: Double = 240.0,
    val scoutingOutOfPocketReceiptsUsd: Double = 145.0,
    val w2Box1ReportedOverrideUsd: Double = 0.0,
    val checklistDonePipe: String = "mileage-export|scout-log",
    val cpaNotes: String = "Birdsboro PA 19508 · Berks EIT / Berkheimer + IRS Charitable Volunteer Mileage ($0.14/mi)",
)

data class YearEndTaxRollupReport(
    val taxYear: Int,
    val totalWorkedHours: Double,
    val estimatedRegularHours: Double,
    val estimatedOvertimeHours: Double,
    val estimatedGrossWagesUsd: Double,
    val totalActualClinicMiles: Double,
    val totalReimbursableClinicMiles: Double,
    val nonTaxableMileageReimbUsd: Double,
    val scoutingCharitableMilesUsd: Double,
    val totalScoutingCharitableDeductionUsd: Double,
    val checklistDoneCount: Int,
    val shareableTaxSummary: String,
)

object YearEndTaxAndW2ReadinessEngine {
    const val SETTINGS_KEY = "v61YearEndTaxVaultJson"
    const val IRS_CHARITABLE_RATE_PER_MILE = 0.14

    val TAX_FOLDER_CHECKLIST: List<Pair<String, String>> = listOf(
        "w2-dp" to "Dermatology Partners W-2 Received & Box 1 Verified",
        "final-stub" to "Final December Paystub Matched Against Time Clock Hours",
        "mileage-export" to "Non-Taxable $0.76/mi Expense Reimbursement Ledger Archived",
        "scout-log" to "Hawk Mountain #528 Scouting Volunteer Miles ($0.14/mi) & Receipts Saved",
        "hsa-med" to "HSA / 1099-SA & Family Out-of-Pocket Medical Summary",
        "pa-eit" to "PA State & Berks County Local EIT (Berkheimer) Ready",
        "prop-19508" to "Birdsboro (19508) Property / School Tax & Mortgage 1098 Filed",
    )

    fun parseState(rawJson: String?): YearEndTaxVaultState {
        if (rawJson.isNullOrBlank()) return YearEndTaxVaultState()
        return YearEndTaxVaultState(
            selectedTaxYear = Wave10JsonCodec.getInt(rawJson, "selectedTaxYear", 2026).coerceIn(2024, 2035),
            scoutingVolunteerMiles = roundTenthV61(Wave10JsonCodec.getDouble(rawJson, "scoutingVolunteerMiles", 240.0).coerceAtLeast(0.0)),
            scoutingOutOfPocketReceiptsUsd = roundCentsV61(Wave10JsonCodec.getDouble(rawJson, "scoutingOutOfPocketReceiptsUsd", 145.0).coerceAtLeast(0.0)),
            w2Box1ReportedOverrideUsd = roundCentsV61(Wave10JsonCodec.getDouble(rawJson, "w2Box1ReportedOverrideUsd", 0.0).coerceAtLeast(0.0)),
            checklistDonePipe = Wave10JsonCodec.getString(rawJson, "checklistDonePipe", "mileage-export|scout-log"),
            cpaNotes = Wave10JsonCodec.getString(rawJson, "cpaNotes"),
        )
    }

    fun encodeState(state: YearEndTaxVaultState): String =
        "{" +
            "\"selectedTaxYear\":${state.selectedTaxYear}," +
            "\"scoutingVolunteerMiles\":${String.format(Locale.US, "%.1f", roundTenthV61(state.scoutingVolunteerMiles))}," +
            "\"scoutingOutOfPocketReceiptsUsd\":${String.format(Locale.US, "%.2f", roundCentsV61(state.scoutingOutOfPocketReceiptsUsd))}," +
            "\"w2Box1ReportedOverrideUsd\":${String.format(Locale.US, "%.2f", roundCentsV61(state.w2Box1ReportedOverrideUsd))}," +
            "\"checklistDonePipe\":\"${Wave10JsonCodec.esc(state.checklistDonePipe)}\"," +
            "\"cpaNotes\":\"${Wave10JsonCodec.esc(state.cpaNotes)}\"" +
            "}"

    fun toggleTaxCheck(state: YearEndTaxVaultState, checkId: String): YearEndTaxVaultState {
        val set = state.checklistDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (checkId in set) set.remove(checkId) else set.add(checkId)
        return state.copy(checklistDonePipe = set.joinToString("|"))
    }

    fun computeAnnualRollup(
        state: YearEndTaxVaultState,
        timeEntries: List<TimeEntryEntity>,
        shifts: List<ShiftEntity>,
        hourlyRateUsd: Double = CommuteMath.DEFAULT_HOURLY_RATE_USD,
        ratePerMileUsd: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): YearEndTaxRollupReport {
        val prefix = "${state.selectedTaxYear}-"
        val yearEntries = timeEntries.filter { it.dateIso.startsWith(prefix) }
        val byWeek = yearEntries.groupBy { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrDefault(LocalDate.of(state.selectedTaxYear, 1, 1))
            TimeClockMath.mondayOfWeek(d).toString()
        }
        var regHrs = 0.0
        var otHrs = 0.0
        byWeek.values.forEach { wkEntries ->
            val sec = wkEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
            val hrs = TimeClockMath.decimalHours(sec)
            val (r, o) = TimeClockMath.splitRegularAndOvertimeHours(hrs, 40.0)
            regHrs += r
            otHrs += o
        }
        val totalHrs = roundCentsV61(regHrs + otHrs)
        val estWages = roundCentsV61((regHrs * hourlyRateUsd) + (otHrs * hourlyRateUsd * 1.5))

        val yearShifts = shifts.filter { it.dateIso.startsWith(prefix) && it.mileageApplied }
        val actualCarMi = roundTenthV61(yearShifts.sumOf { it.roundTripMiles })
        val reimbMi = roundTenthV61(
            yearShifts.sumOf { CommuteMath.reimbursableMiles(it.roundTripMiles, deductionMiles, it.clinicId) }
        )
        val reimbUsd = roundCentsV61(
            yearShifts.sumOf { CommuteMath.reimbursementDollars(it.roundTripMiles, deductionMiles, ratePerMileUsd, it.clinicId) }
        )

        val scoutMiUsd = roundCentsV61(state.scoutingVolunteerMiles * IRS_CHARITABLE_RATE_PER_MILE)
        val totalScoutDed = roundCentsV61(scoutMiUsd + state.scoutingOutOfPocketReceiptsUsd)
        val doneCount = state.checklistDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.distinct().size

        val summary = buildString {
            appendLine("Geist Command Center · ${state.selectedTaxYear} Tax & Mileage Packet")
            appendLine("• Clocked Clinic Hours: ${String.format(Locale.US, "%.2f", totalHrs)}h (${String.format(Locale.US, "%.2f", regHrs)}h Reg + ${String.format(Locale.US, "%.2f", otHrs)}h OT) -> Est. Gross Wages ${CommuteMath.formatUsd(estWages)}")
            appendLine("• Accountable Plan Clinic Mileage (Non-Taxable): ${actualCarMi} actual car mi · ${reimbMi} reimbursable mi @ ${CommuteMath.formatUsd(ratePerMileUsd)}/mi = ${CommuteMath.formatUsd(reimbUsd)}")
            appendLine("• IRS Charitable Volunteer Scouting (Hawk Mountain Council #528): ${state.scoutingVolunteerMiles} mi @ $0.14/mi (${CommuteMath.formatUsd(scoutMiUsd)}) + ${CommuteMath.formatUsd(state.scoutingOutOfPocketReceiptsUsd)} unreimbursed volunteer receipts = ${CommuteMath.formatUsd(totalScoutDed)}")
            appendLine("• Tax Folder Readiness: $doneCount/${TAX_FOLDER_CHECKLIST.size} items verified")
        }.trim()

        return YearEndTaxRollupReport(
            taxYear = state.selectedTaxYear,
            totalWorkedHours = totalHrs,
            estimatedRegularHours = roundCentsV61(regHrs),
            estimatedOvertimeHours = roundCentsV61(otHrs),
            estimatedGrossWagesUsd = estWages,
            totalActualClinicMiles = actualCarMi,
            totalReimbursableClinicMiles = reimbMi,
            nonTaxableMileageReimbUsd = reimbUsd,
            scoutingCharitableMilesUsd = scoutMiUsd,
            totalScoutingCharitableDeductionUsd = totalScoutDed,
            checklistDoneCount = doneCount,
            shareableTaxSummary = summary,
        )
    }
}

// ============================================================================
// 2. ZERO-PHI AUTOCLAVE SPORE STRIP, MED-FRIDGE COLD-CHAIN & SHARPS ENGINE
// ============================================================================

data class ClinicComplianceStationRecord(
    val clinicId: String,
    val medFridgeTempF: Double = 39.5,           // Normal cold-chain: 36.0°F .. 46.0°F
    val lastSporeTestIso: String = "2026-12-26",
    val sporeResultStatus: String = "PASS",      // PASS | INCUBATING | RETEST
    val lastEyewashFlushIso: String = "2026-12-26",
    val sharpsUnderThreeQuarters: Boolean = true,
    val ln2DewarToppedOff: Boolean = true,
) {
    val isFridgeInRange: Boolean
        get() = medFridgeTempF in 36.0..46.0

    fun isSporeTestDue(todayIso: String): Boolean {
        val last = runCatching { LocalDate.parse(lastSporeTestIso) }.getOrNull() ?: return true
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        return ChronoUnit.DAYS.between(last, today) >= 7L
    }
}

object DermAutoclaveSporeAndColdChainEngine {
    const val SETTINGS_KEY = "v61AutoclaveAndColdChainJson"

    fun parseMap(rawJson: String?): Map<String, ClinicComplianceStationRecord> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val cid = Wave10JsonCodec.getString(obj, "clinicId")
            if (cid.isBlank()) return@mapNotNull null
            cid to ClinicComplianceStationRecord(
                clinicId = cid,
                medFridgeTempF = roundTenthV61(Wave10JsonCodec.getDouble(obj, "medFridgeTempF", 39.5)),
                lastSporeTestIso = Wave10JsonCodec.getString(obj, "lastSporeTestIso", "2026-12-26"),
                sporeResultStatus = Wave10JsonCodec.getString(obj, "sporeResultStatus", "PASS"),
                lastEyewashFlushIso = Wave10JsonCodec.getString(obj, "lastEyewashFlushIso", "2026-12-26"),
                sharpsUnderThreeQuarters = parseBoolV61(obj, "sharpsUnderThreeQuarters", true),
                ln2DewarToppedOff = parseBoolV61(obj, "ln2DewarToppedOff", true),
            )
        }.toMap()
    }

    fun encodeMap(map: Map<String, ClinicComplianceStationRecord>): String =
        map.values.joinToString(",", "[", "]") { r ->
            "{" +
                "\"clinicId\":\"${Wave10JsonCodec.esc(r.clinicId)}\"," +
                "\"medFridgeTempF\":${String.format(Locale.US, "%.1f", roundTenthV61(r.medFridgeTempF))}," +
                "\"lastSporeTestIso\":\"${Wave10JsonCodec.esc(r.lastSporeTestIso)}\"," +
                "\"sporeResultStatus\":\"${Wave10JsonCodec.esc(r.sporeResultStatus)}\"," +
                "\"lastEyewashFlushIso\":\"${Wave10JsonCodec.esc(r.lastEyewashFlushIso)}\"," +
                "\"sharpsUnderThreeQuarters\":${r.sharpsUnderThreeQuarters}," +
                "\"ln2DewarToppedOff\":${r.ln2DewarToppedOff}" +
                "}"
        }

    fun forClinic(
        map: Map<String, ClinicComplianceStationRecord>,
        clinicId: String,
    ): ClinicComplianceStationRecord =
        map[clinicId] ?: ClinicComplianceStationRecord(clinicId = clinicId)
}

// ============================================================================
// 3. WEDNESDAY FRONTIER DISTRICT ROUNDTABLE PROGRAM & AGENDA ENGINE
// ============================================================================

data class FrontierRoundtableState(
    val meetingMonthLabel: String = "January 2027 · Frontier District Roundtable",
    val safetyMomentTopic: String = "Winter Cabin & Cold-Weather Tent Camping Safety (Guide to Safe Scouting)",
    val bigRockAnnouncements: String = "Charter Renewal Sign-Offs · HMSR Early-Bird Camp Deposit · Kittatinny Lodge #5 Winter Banquet",
    val scoutsBsaBreakoutTopic: String = "Helping Star & Life Scouts Plan Spring Eagle Service Projects",
    val cubScoutBreakoutTopic: String = "Blue & Gold Banquet + Arrow of Light Crossover Coordination",
    val unitsRepresentedCount: Int = 14,
    val commissionersPresentCount: Int = 6,
    val agendaDonePipe: String = "opening-flag|safety-moment",
)

object FrontierRoundtableProgramAndAgendaEngine {
    const val SETTINGS_KEY = "v61FrontierRoundtableJson"

    val AGENDA_STEPS: List<Pair<String, String>> = listOf(
        "opening-flag" to "7:00 PM · Opening Flag, Oath, Law & Welcome New Unit Leaders",
        "safety-moment" to "7:08 PM · Scouting Safety Moment & YPT Two-Deep Reminder",
        "big-rocks" to "7:15 PM · Hawk Mountain #528 & Frontier District Big-Rock Dates",
        "oa-report" to "7:25 PM · Kittatinny Lodge #5 Youth Chapter Update & Unit Elections",
        "breakouts" to "7:35 PM · Cub Scout & Scouts BSA Program Breakouts",
        "commish-huddle" to "8:15 PM · Unit Commissioner Huddle & Follow-Up Action Items",
    )

    fun parseState(rawJson: String?): FrontierRoundtableState {
        if (rawJson.isNullOrBlank()) return FrontierRoundtableState()
        return FrontierRoundtableState(
            meetingMonthLabel = Wave10JsonCodec.getString(rawJson, "meetingMonthLabel", "January 2027 · Frontier District Roundtable"),
            safetyMomentTopic = Wave10JsonCodec.getString(rawJson, "safetyMomentTopic", "Winter Cabin & Cold-Weather Tent Camping Safety"),
            bigRockAnnouncements = Wave10JsonCodec.getString(rawJson, "bigRockAnnouncements"),
            scoutsBsaBreakoutTopic = Wave10JsonCodec.getString(rawJson, "scoutsBsaBreakoutTopic"),
            cubScoutBreakoutTopic = Wave10JsonCodec.getString(rawJson, "cubScoutBreakoutTopic"),
            unitsRepresentedCount = Wave10JsonCodec.getInt(rawJson, "unitsRepresentedCount", 14).coerceAtLeast(0),
            commissionersPresentCount = Wave10JsonCodec.getInt(rawJson, "commissionersPresentCount", 6).coerceAtLeast(0),
            agendaDonePipe = Wave10JsonCodec.getString(rawJson, "agendaDonePipe", "opening-flag|safety-moment"),
        )
    }

    fun encodeState(state: FrontierRoundtableState): String =
        "{" +
            "\"meetingMonthLabel\":\"${Wave10JsonCodec.esc(state.meetingMonthLabel)}\"," +
            "\"safetyMomentTopic\":\"${Wave10JsonCodec.esc(state.safetyMomentTopic)}\"," +
            "\"bigRockAnnouncements\":\"${Wave10JsonCodec.esc(state.bigRockAnnouncements)}\"," +
            "\"scoutsBsaBreakoutTopic\":\"${Wave10JsonCodec.esc(state.scoutsBsaBreakoutTopic)}\"," +
            "\"cubScoutBreakoutTopic\":\"${Wave10JsonCodec.esc(state.cubScoutBreakoutTopic)}\"," +
            "\"unitsRepresentedCount\":${state.unitsRepresentedCount}," +
            "\"commissionersPresentCount\":${state.commissionersPresentCount}," +
            "\"agendaDonePipe\":\"${Wave10JsonCodec.esc(state.agendaDonePipe)}\"" +
            "}"

    fun toggleAgendaStep(state: FrontierRoundtableState, stepId: String): FrontierRoundtableState {
        val set = state.agendaDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (stepId in set) set.remove(stepId) else set.add(stepId)
        return state.copy(agendaDonePipe = set.joinToString("|"))
    }

    fun buildUnitRecapText(state: FrontierRoundtableState): String = buildString {
        appendLine("${state.meetingMonthLabel} — Hawk Mountain Council #528")
        appendLine("Units Represented: ${state.unitsRepresentedCount} · Commissioners: ${state.commissionersPresentCount}")
        appendLine("• Safety Moment: ${state.safetyMomentTopic}")
        appendLine("• Big Rocks: ${state.bigRockAnnouncements}")
        appendLine("• Scouts BSA Breakout: ${state.scoutsBsaBreakoutTopic}")
        appendLine("• Cub Scouts Breakout: ${state.cubScoutBreakoutTopic}")
    }.trim()
}

// ============================================================================
// 4. YOUTH POSITION OF RESPONSIBILITY (POR) TENURE CLOCK (AUBREE & CHASE)
// ============================================================================

data class YouthPorTenureRecord(
    val youthId: String,                         // aubree | chase
    val youthName: String,
    val targetRank: String,                      // Star (4 mo) | Life (6 mo) | Eagle (6 mo)
    val requiredMonths: Int,                     // 4 or 6
    val positionTitle: String,
    val startDateIso: String,
    val priorCompletedDaysCredit: Int = 0,       // Non-consecutive prior term days in same rank
    val pastTermsSummary: String = "",
)

data class PorTenureEvaluation(
    val record: YouthPorTenureRecord,
    val requiredDays: Int,
    val elapsedDaysTotal: Int,
    val remainingDays: Int,
    val progressPct: Int,
    val targetCompletionIso: String,
    val isRequirementMet: Boolean,
)

object YouthPositionOfResponsibilityTenureEngine {
    const val SETTINGS_KEY = "v61YouthPorTenureJson"

    val APPROVED_POSITIONS = listOf(
        "Patrol Leader",
        "Assistant Senior Patrol Leader",
        "Senior Patrol Leader",
        "Troop Guide",
        "Quartermaster",
        "Scribe",
        "Historian",
        "Librarian",
        "Instructor",
        "Chaplain Aide",
        "Den Chief",
        "Order of the Arrow Representative",
        "Outdoor Ethics Guide",
        "Bugler",
    )

    fun defaultRecords(): List<YouthPorTenureRecord> = listOf(
        YouthPorTenureRecord(
            youthId = "aubree",
            youthName = "Aubree",
            targetRank = "Life Rank (6 Months)",
            requiredMonths = 6,
            positionTitle = "Patrol Leader",
            startDateIso = "2026-09-01",
            priorCompletedDaysCredit = 0,
            pastTermsSummary = "Star Rank POR Completed (4+ mo)",
        ),
        YouthPorTenureRecord(
            youthId = "chase",
            youthName = "Chase",
            targetRank = "Star Rank (4 Months — starts after First Class)",
            requiredMonths = 4,
            positionTitle = "Quartermaster",
            startDateIso = "2026-11-01",
            priorCompletedDaysCredit = 0,
            pastTermsSummary = "Youth troop leadership & patrol duties",
        ),
    )

    fun parseRecords(rawJson: String?): List<YouthPorTenureRecord> {
        val defaults = defaultRecords()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "youthId")
            val name = Wave10JsonCodec.getString(obj, "youthName")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            YouthPorTenureRecord(
                youthId = id,
                youthName = name,
                targetRank = Wave10JsonCodec.getString(obj, "targetRank", "Life Rank (6 Months)"),
                requiredMonths = Wave10JsonCodec.getInt(obj, "requiredMonths", 6).coerceIn(4, 6),
                positionTitle = Wave10JsonCodec.getString(obj, "positionTitle", "Patrol Leader"),
                startDateIso = Wave10JsonCodec.getString(obj, "startDateIso", "2026-09-01"),
                priorCompletedDaysCredit = Wave10JsonCodec.getInt(obj, "priorCompletedDaysCredit", 0).coerceAtLeast(0),
                pastTermsSummary = Wave10JsonCodec.getString(obj, "pastTermsSummary"),
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodeRecords(list: List<YouthPorTenureRecord>): String =
        list.joinToString(",", "[", "]") { r ->
            "{" +
                "\"youthId\":\"${Wave10JsonCodec.esc(r.youthId)}\"," +
                "\"youthName\":\"${Wave10JsonCodec.esc(r.youthName)}\"," +
                "\"targetRank\":\"${Wave10JsonCodec.esc(r.targetRank)}\"," +
                "\"requiredMonths\":${r.requiredMonths}," +
                "\"positionTitle\":\"${Wave10JsonCodec.esc(r.positionTitle)}\"," +
                "\"startDateIso\":\"${Wave10JsonCodec.esc(r.startDateIso)}\"," +
                "\"priorCompletedDaysCredit\":${r.priorCompletedDaysCredit}," +
                "\"pastTermsSummary\":\"${Wave10JsonCodec.esc(r.pastTermsSummary)}\"" +
                "}"
        }

    fun evaluateTenure(
        record: YouthPorTenureRecord,
        todayIso: String = LocalDate.now().toString(),
    ): PorTenureEvaluation {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val start = runCatching { LocalDate.parse(record.startDateIso) }.getOrDefault(today)
        val requiredDays = if (record.requiredMonths <= 4) 122 else 183
        val currentTermDays = ChronoUnit.DAYS.between(start, today).toInt().coerceAtLeast(0)
        val totalDays = currentTermDays + record.priorCompletedDaysCredit
        val rem = (requiredDays - totalDays).coerceAtLeast(0)
        val pct = ((totalDays * 100.0) / requiredDays).roundToInt().coerceIn(0, 100)
        val targetDate = start.plusMonths(record.requiredMonths.toLong()).minusDays(record.priorCompletedDaysCredit.toLong())

        return PorTenureEvaluation(
            record = record,
            requiredDays = requiredDays,
            elapsedDaysTotal = totalDays,
            remainingDays = rem,
            progressPct = pct,
            targetCompletionIso = targetDate.toString(),
            isRequirementMet = totalDays >= requiredDays,
        )
    }
}

// ============================================================================
// 5. DUAL-KIA REAL-WORLD PUMP FILL-UP, MPG & $0.76/MI MARGIN ENGINE
// ============================================================================

data class KiaFuelFillEntry(
    val id: String,
    val vehicleId: String,                       // kia-2023 | kia-2016
    val dateIso: String,
    val odometer: Int,
    val gallons: Double,
    val pricePerGallonUsd: Double,
    val stationLabel: String = "Wawa / Sheetz",
) {
    val totalCostUsd: Double
        get() = roundCentsV61(gallons * pricePerGallonUsd)
}

data class KiaFuelSummaryStats(
    val vehicleId: String,
    val fillCount: Int,
    val totalGallons: Double,
    val totalFuelSpendUsd: Double,
    val averageMpg: Double,
    val fuelCostPerMileUsd: Double,
    val netFuelMarginPerReimbMileUsd: Double,
)

object DualKiaFuelFillUpAndMpgLogEngine {
    const val SETTINGS_KEY = "v61DualKiaFuelLogJson"

    fun defaultEntries(): List<KiaFuelFillEntry> = listOf(
        KiaFuelFillEntry(
            id = "fill-2023-2",
            vehicleId = "kia-2023",
            dateIso = "2026-12-28",
            odometer = 32340,
            gallons = 10.4,
            pricePerGallonUsd = 3.29,
            stationLabel = "Wawa · US-422 Douglassville",
        ),
        KiaFuelFillEntry(
            id = "fill-2023-1",
            vehicleId = "kia-2023",
            dateIso = "2026-12-20",
            odometer = 32007,
            gallons = 10.1,
            pricePerGallonUsd = 3.35,
            stationLabel = "Sheetz · US-222 Kutztown",
        ),
    )

    fun parseEntries(rawJson: String?): List<KiaFuelFillEntry> {
        val defaults = defaultEntries()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val vid = Wave10JsonCodec.getString(obj, "vehicleId")
            if (id.isBlank() || vid.isBlank()) return@mapNotNull null
            KiaFuelFillEntry(
                id = id,
                vehicleId = vid,
                dateIso = Wave10JsonCodec.getString(obj, "dateIso"),
                odometer = Wave10JsonCodec.getInt(obj, "odometer", 0).coerceAtLeast(0),
                gallons = roundCentsV61(Wave10JsonCodec.getDouble(obj, "gallons", 10.0).coerceAtLeast(0.1)),
                pricePerGallonUsd = roundCentsV61(Wave10JsonCodec.getDouble(obj, "pricePerGallonUsd", 3.29).coerceAtLeast(0.5)),
                stationLabel = Wave10JsonCodec.getString(obj, "stationLabel", "Wawa / Sheetz"),
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodeEntries(list: List<KiaFuelFillEntry>): String =
        list.joinToString(",", "[", "]") { e ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(e.id)}\"," +
                "\"vehicleId\":\"${Wave10JsonCodec.esc(e.vehicleId)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(e.dateIso)}\"," +
                "\"odometer\":${e.odometer}," +
                "\"gallons\":${String.format(Locale.US, "%.2f", roundCentsV61(e.gallons))}," +
                "\"pricePerGallonUsd\":${String.format(Locale.US, "%.2f", roundCentsV61(e.pricePerGallonUsd))}," +
                "\"stationLabel\":\"${Wave10JsonCodec.esc(e.stationLabel)}\"" +
                "}"
        }

    fun addFillEntry(
        list: List<KiaFuelFillEntry>,
        vehicleId: String,
        dateIso: String,
        odometer: Int,
        gallons: Double,
        pricePerGallonUsd: Double,
        stationLabel: String,
    ): List<KiaFuelFillEntry> {
        val entry = KiaFuelFillEntry(
            id = "fill-${UUID.randomUUID().toString().take(8)}",
            vehicleId = vehicleId,
            dateIso = dateIso.ifBlank { LocalDate.now().toString() },
            odometer = odometer.coerceAtLeast(0),
            gallons = roundCentsV61(gallons.coerceAtLeast(0.1)),
            pricePerGallonUsd = roundCentsV61(pricePerGallonUsd.coerceAtLeast(0.5)),
            stationLabel = stationLabel.trim().ifBlank { "Wawa / Sheetz" },
        )
        return (listOf(entry) + list).sortedByDescending { it.odometer }
    }

    fun summarizeVehicleFuel(
        list: List<KiaFuelFillEntry>,
        vehicleId: String,
        reimbRatePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): KiaFuelSummaryStats {
        val vehFills = list.filter { it.vehicleId == vehicleId }.sortedBy { it.odometer }
        val totalGal = roundCentsV61(vehFills.sumOf { it.gallons })
        val totalSpend = roundCentsV61(vehFills.sumOf { it.totalCostUsd })

        val avgMpg = if (vehFills.size >= 2) {
            val milesSpan = (vehFills.last().odometer - vehFills.first().odometer).coerceAtLeast(0)
            val gallonsAfterFirst = vehFills.drop(1).sumOf { it.gallons }.coerceAtLeast(0.1)
            if (milesSpan > 0) roundTenthV61(milesSpan / gallonsAfterFirst) else 31.0
        } else {
            31.0 // 2023 Kia Soul combined highway/suburban baseline
        }

        val avgPricePerGal = if (totalGal > 0.0) totalSpend / totalGal else 3.30
        val fuelCostPerMi = roundCentsV61(avgPricePerGal / avgMpg.coerceAtLeast(10.0))
        val marginPerMi = roundCentsV61(reimbRatePerMile - fuelCostPerMi)

        return KiaFuelSummaryStats(
            vehicleId = vehicleId,
            fillCount = vehFills.size,
            totalGallons = totalGal,
            totalFuelSpendUsd = totalSpend,
            averageMpg = avgMpg,
            fuelCostPerMileUsd = fuelCostPerMi,
            netFuelMarginPerReimbMileUsd = marginPerMi,
        )
    }
}

// ============================================================================
// 6. FAMILY TRIP, DANNY SC VISIT & WEEKEND GETAWAY LOCKUP PLANNER
// ============================================================================

data class FamilyGetawayState(
    val tripPreset: String = "DANNY_SC",         // DANNY_SC | SHORE_BEACH | TOURNAMENT | CUSTOM
    val tripTitle: String = "Visit Brother Danny in South Carolina",
    val departDateIso: String = "",
    val returnDateIso: String = "",
    val estimatedBudgetUsd: Double = 650.0,
    val homeLockupDonePipe: String = "",
    val suitcaseDonePipe: String = "",
    val itineraryNote: String = "I-81 / I-77 or I-95 South · Share ETA with Danny & Mom (Donna)",
)

object FamilyTripAndWeekendGetawayPlannerEngine {
    const val SETTINGS_KEY = "v61FamilyGetawayJson"

    val HOME_LOCKUP_19508_ITEMS: List<Pair<String, String>> = listOf(
        "donna-itinerary" to "Share Trip Dates, Hotel & Emergency Numbers with Mom (Donna)",
        "mail-packages" to "USPS Mail Hold or Neighbor / Donna Porch Package Check",
        "thermostat" to "Set Birdsboro (19508) Thermostat to Away Eco Mode",
        "trash-fridge" to "Empty Kitchen Trash, Dishwasher & Perishables",
        "unplug-locks" to "Unplug Counter Appliances, Lock Windows & Check Garage Door",
        "kia-ready" to "Kia Cold PSI (33 PSI), Washer Fluid & EZ-Pass Transponder Ready",
    )

    val FAMILY_PACKING_ITEMS: List<Pair<String, String>> = listOf(
        "chargers" to "Phone / Pixel Watch 4 / iPhone 15 Plus Chargers & Power Bank",
        "meds-firstaid" to "Family Medications, Ibuprofen & Kia First-Aid Pouch",
        "snacks-cooler" to "Road-Trip Cooler, Water Bottles & Kid Snacks",
        "kids-gear" to "Aubree & Chase Clothes, Hoodies, Headphones & pillows",
    )

    fun parseState(rawJson: String?): FamilyGetawayState {
        if (rawJson.isNullOrBlank()) return FamilyGetawayState()
        return FamilyGetawayState(
            tripPreset = Wave10JsonCodec.getString(rawJson, "tripPreset", "DANNY_SC"),
            tripTitle = Wave10JsonCodec.getString(rawJson, "tripTitle", "Visit Brother Danny in South Carolina"),
            departDateIso = Wave10JsonCodec.getString(rawJson, "departDateIso"),
            returnDateIso = Wave10JsonCodec.getString(rawJson, "returnDateIso"),
            estimatedBudgetUsd = roundCentsV61(Wave10JsonCodec.getDouble(rawJson, "estimatedBudgetUsd", 650.0).coerceAtLeast(0.0)),
            homeLockupDonePipe = Wave10JsonCodec.getString(rawJson, "homeLockupDonePipe"),
            suitcaseDonePipe = Wave10JsonCodec.getString(rawJson, "suitcaseDonePipe"),
            itineraryNote = Wave10JsonCodec.getString(rawJson, "itineraryNote"),
        )
    }

    fun encodeState(state: FamilyGetawayState): String =
        "{" +
            "\"tripPreset\":\"${Wave10JsonCodec.esc(state.tripPreset)}\"," +
            "\"tripTitle\":\"${Wave10JsonCodec.esc(state.tripTitle)}\"," +
            "\"departDateIso\":\"${Wave10JsonCodec.esc(state.departDateIso)}\"," +
            "\"returnDateIso\":\"${Wave10JsonCodec.esc(state.returnDateIso)}\"," +
            "\"estimatedBudgetUsd\":${String.format(Locale.US, "%.2f", roundCentsV61(state.estimatedBudgetUsd))}," +
            "\"homeLockupDonePipe\":\"${Wave10JsonCodec.esc(state.homeLockupDonePipe)}\"," +
            "\"suitcaseDonePipe\":\"${Wave10JsonCodec.esc(state.suitcaseDonePipe)}\"," +
            "\"itineraryNote\":\"${Wave10JsonCodec.esc(state.itineraryNote)}\"" +
            "}"

    fun applyPreset(state: FamilyGetawayState, preset: String): FamilyGetawayState = when (preset) {
        "DANNY_SC" -> state.copy(
            tripPreset = "DANNY_SC",
            tripTitle = "Visit Brother Danny in South Carolina",
            itineraryNote = "I-81 / I-77 or I-95 South · Share ETA with Danny & Mom (Donna)",
        )
        "SHORE_BEACH" -> state.copy(
            tripPreset = "SHORE_BEACH",
            tripTitle = "Family Shore / Beach Weekend",
            itineraryNote = "Pack beach chairs, sunscreen, cooler & EZ-Pass",
        )
        "TOURNAMENT" -> state.copy(
            tripPreset = "TOURNAMENT",
            tripTitle = "Away Softball / Baseball / Band Weekend",
            itineraryNote = "Uniforms, cleats, folding chairs, wagon & team hotel check-in",
        )
        else -> state.copy(tripPreset = "CUSTOM")
    }

    fun togglePipe(pipe: String, id: String): String {
        val set = pipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (id in set) set.remove(id) else set.add(id)
        return set.joinToString("|")
    }
}

// ============================================================================
// 7. ANCHOR JOURNAL: WEEKLY WINS & GRATITUDE TIME CAPSULE ENGINE
// ============================================================================

data class PinnedWinCapsuleEntry(
    val id: String,
    val dateIso: String,
    val categoryTag: String,                     // Family | Scouting | Clinic | Personal
    val headline: String,
)

object WeeklyWinsAndGratitudeTimeCapsuleEngine {
    const val SETTINGS_KEY = "v61GratitudeCapsuleJson"

    val CATEGORIES = listOf("Family", "Scouting", "Clinic", "Personal")

    fun defaultPins(): List<PinnedWinCapsuleEntry> = listOf(
        PinnedWinCapsuleEntry(
            id = "win-seed-1",
            dateIso = "2026-12-27",
            categoryTag = "Scouting",
            headline = "Aubree & Chase Merit Badge & Eagle Trail milestones synced cleanly",
        ),
        PinnedWinCapsuleEntry(
            id = "win-seed-2",
            dateIso = "2026-12-28",
            categoryTag = "Family",
            headline = "Protected Sunday Family Day & caught up on the week ahead",
        ),
    )

    fun parsePins(rawJson: String?): List<PinnedWinCapsuleEntry> {
        val defaults = defaultPins()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val head = Wave10JsonCodec.getString(obj, "headline")
            if (id.isBlank() || head.isBlank()) return@mapNotNull null
            PinnedWinCapsuleEntry(
                id = id,
                dateIso = Wave10JsonCodec.getString(obj, "dateIso"),
                categoryTag = Wave10JsonCodec.getString(obj, "categoryTag", "Family"),
                headline = head,
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodePins(list: List<PinnedWinCapsuleEntry>): String =
        list.joinToString(",", "[", "]") { p ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(p.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(p.dateIso)}\"," +
                "\"categoryTag\":\"${Wave10JsonCodec.esc(p.categoryTag)}\"," +
                "\"headline\":\"${Wave10JsonCodec.esc(p.headline)}\"" +
                "}"
        }

    fun addPin(
        list: List<PinnedWinCapsuleEntry>,
        dateIso: String,
        categoryTag: String,
        headline: String,
    ): List<PinnedWinCapsuleEntry> {
        if (headline.isBlank()) return list
        val item = PinnedWinCapsuleEntry(
            id = "win-${UUID.randomUUID().toString().take(8)}",
            dateIso = dateIso.ifBlank { LocalDate.now().toString() },
            categoryTag = categoryTag,
            headline = headline.trim(),
        )
        return listOf(item) + list
    }
}
