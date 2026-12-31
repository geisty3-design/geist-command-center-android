package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 WAVE 2 (v6.4.0 · Build 60400):
//   1. [Work -> Pay & OT]         NinetyDayPaycheckAndOtForecasterEngine
//      (6-biweekly-period / 90-day paycheck, $32.94/hr OT & tax-free $0.76/mi
//       mileage forecaster with What-If extra OT hours & float travel shifts)
//   2. [Work -> Clinic Floor]     DermSuturePunchExcisionTrayBuilderEngine
//      (100% Zero-PHI Dermatology procedure tray builder for Shave, Punch,
//       Elliptical Excision, ED&C & Mohs Repair + custom room recipes)
//   3. [Scouting -> Youth MBC]    KidsMbcContactDirectoryEngine
//      (Aubree & Chase external Merit Badge Counselor & Blue-Card mentor
//       directory with YPT Two-Deep Parent-CC intro draft, synced w/ Alyssa)
//   4. [Scouting -> Frontier]     FrontierSixtyDayCharterRadarEngine
//      (Strict Frontier District · Hawk Mountain Council #528 60-day unit
//       recharter & Key-3 YPT early-warning radar + check-in draft)
//   5. [Driving -> Corridor]      TurnpikeVsTollFreeComparatorEngine
//      (PA Turnpike E-ZPass vs. Toll-Free US-422/US-222/PA-100 time, fuel,
//       $0.76/mi net commute profit & $/hr time-saved comparator)
//   6. [Family -> School & Sync]  SchoolHalfDayAndClosureEngine
//      (19508 school half-day, early-dismissal, 2-hr delay & snow closure
//       14-day radar + pickup owner synced 2-way with Alyssa's iPhone 15 Plus)
//   7. [Driving / Android Auto]   AndroidAutoClinic51AndHopBrowserEngine
//      (Phase 2 2023 Kia Soul 10.25" Car Browser: All 51 PA/DE/MD Dermatology
//       Partners clinics + 1-tap 100% $0.76/mi inter-office split-shift hops)
// ============================================================================

private fun roundTenthV64(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun roundCentsV64(v: Double): Double = (v * 100.0).roundToInt() / 100.0
private fun getBoolV64(raw: String, field: String, default: Boolean): Boolean {
    val m = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(raw) ?: return default
    return m.groupValues[1] == "true"
}

private fun extractArraySliceV64(rawJson: String, field: String): String {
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
// 1. 90-DAY PAYCHECK & OVERTIME FORECASTER ENGINE
// ============================================================================

data class NinetyDayForecastConfig(
    val baseWeeklyRegHours: Double = 40.0,
    val whatIfExtraOtHoursPerWeek: Double = 0.0,
    val whatIfExtraFloatShiftsPerPeriod: Int = 0,
    val assumedFloatRoundTripMiles: Double = 64.0,
    val effectiveWithholdingPct: Double = 22.0,
)

data class BiweeklyForecastPeriod(
    val periodIndex: Int,
    val periodStartIso: String,
    val periodEndIso: String,
    val payDateIso: String,
    val regularHours: Double,
    val overtimeHours: Double,
    val grossWageUsd: Double,
    val estNetWageUsd: Double,
    val taxFreeMileageUsd: Double,
    val totalTakeHomeInflowUsd: Double,
    val scheduledShiftsCount: Int,
)

data class NinetyDayForecastReport(
    val hourlyRateUsd: Double,
    val overtimeRateUsd: Double,
    val mileageRateUsd: Double,
    val periods: List<BiweeklyForecastPeriod>,
    val total90DayGrossWageUsd: Double,
    val total90DayEstNetWageUsd: Double,
    val total90DayTaxFreeMileageUsd: Double,
    val total90DayCombinedInflowUsd: Double,
)

object NinetyDayPaycheckAndOtForecasterEngine {
    const val SETTINGS_KEY = "v64NinetyDayPayForecastJson"
    const val DEFAULT_HOURLY_RATE = 21.96

    fun parseConfig(rawJson: String?): NinetyDayForecastConfig {
        if (rawJson.isNullOrBlank()) return NinetyDayForecastConfig()
        val def = NinetyDayForecastConfig()
        return NinetyDayForecastConfig(
            baseWeeklyRegHours = Wave10JsonCodec.getDouble(rawJson, "baseWeeklyRegHours", def.baseWeeklyRegHours).coerceIn(8.0, 40.0),
            whatIfExtraOtHoursPerWeek = Wave10JsonCodec.getDouble(rawJson, "whatIfExtraOtHoursPerWeek", def.whatIfExtraOtHoursPerWeek).coerceIn(0.0, 30.0),
            whatIfExtraFloatShiftsPerPeriod = Wave10JsonCodec.getInt(rawJson, "whatIfExtraFloatShiftsPerPeriod", def.whatIfExtraFloatShiftsPerPeriod).coerceIn(0, 10),
            assumedFloatRoundTripMiles = Wave10JsonCodec.getDouble(rawJson, "assumedFloatRoundTripMiles", def.assumedFloatRoundTripMiles).coerceIn(10.0, 260.0),
            effectiveWithholdingPct = Wave10JsonCodec.getDouble(rawJson, "effectiveWithholdingPct", def.effectiveWithholdingPct).coerceIn(0.0, 45.0),
        )
    }

    fun encodeConfig(cfg: NinetyDayForecastConfig): String = buildString {
        append("{")
        append("\"baseWeeklyRegHours\":${roundTenthV64(cfg.baseWeeklyRegHours)},")
        append("\"whatIfExtraOtHoursPerWeek\":${roundTenthV64(cfg.whatIfExtraOtHoursPerWeek)},")
        append("\"whatIfExtraFloatShiftsPerPeriod\":${cfg.whatIfExtraFloatShiftsPerPeriod},")
        append("\"assumedFloatRoundTripMiles\":${roundTenthV64(cfg.assumedFloatRoundTripMiles)},")
        append("\"effectiveWithholdingPct\":${roundTenthV64(cfg.effectiveWithholdingPct)}")
        append("}")
    }

    fun build90DayForecast(
        anchorDate: LocalDate,
        shifts: List<ShiftEntity>,
        interOfficeTransfers: List<InterOfficeTransferEntry>,
        config: NinetyDayForecastConfig,
        hourlyRateUsd: Double = DEFAULT_HOURLY_RATE,
        mileageRateUsd: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
    ): NinetyDayForecastReport {
        val otRate = roundCentsV64(hourlyRateUsd * 1.5)
        val mondayStart = TimeClockMath.mondayOfWeek(anchorDate)
        val periods = ArrayList<BiweeklyForecastPeriod>()

        val extraFloatReimbPerShift = CommuteMath.reimbursementDollars(
            roundTripMiles = config.assumedFloatRoundTripMiles,
            deductionMiles = deductionMiles,
            ratePerMile = mileageRateUsd,
            clinicId = "king-of-prussia",
        )

        for (idx in 0 until 6) {
            val pStart = mondayStart.plusDays(idx * 14L)
            val pEnd = pStart.plusDays(13L)
            val payDate = pEnd.plusDays(5L) // Friday payday following 14-day period close
            val pStartIso = pStart.toString()
            val pEndIso = pEnd.toString()

            val periodShifts = shifts.filter { it.dateIso in pStartIso..pEndIso }
            val periodHops = interOfficeTransfers.filter { it.dateIso in pStartIso..pEndIso }

            val regHrs = roundTenthV64(config.baseWeeklyRegHours * 2.0)
            val otHrs = roundTenthV64(config.whatIfExtraOtHoursPerWeek * 2.0)
            val gross = roundCentsV64(regHrs * hourlyRateUsd + otHrs * otRate)
            val net = roundCentsV64(gross * (1.0 - config.effectiveWithholdingPct / 100.0))

            val scheduledMileageUsd = periodShifts.sumOf { s ->
                CommuteMath.reimbursementDollars(s.roundTripMiles, deductionMiles, mileageRateUsd, s.clinicId)
            }
            val hopMileageUsd = periodHops.sumOf { h ->
                MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(h.transferMiles, mileageRateUsd)
            }
            val extraFloatUsd = config.whatIfExtraFloatShiftsPerPeriod * extraFloatReimbPerShift
            val totalMileage = roundCentsV64(scheduledMileageUsd + hopMileageUsd + extraFloatUsd)

            periods += BiweeklyForecastPeriod(
                periodIndex = idx + 1,
                periodStartIso = pStartIso,
                periodEndIso = pEndIso,
                payDateIso = payDate.toString(),
                regularHours = regHrs,
                overtimeHours = otHrs,
                grossWageUsd = gross,
                estNetWageUsd = net,
                taxFreeMileageUsd = totalMileage,
                totalTakeHomeInflowUsd = roundCentsV64(net + totalMileage),
                scheduledShiftsCount = periodShifts.size + config.whatIfExtraFloatShiftsPerPeriod,
            )
        }

        return NinetyDayForecastReport(
            hourlyRateUsd = hourlyRateUsd,
            overtimeRateUsd = otRate,
            mileageRateUsd = mileageRateUsd,
            periods = periods,
            total90DayGrossWageUsd = roundCentsV64(periods.sumOf { it.grossWageUsd }),
            total90DayEstNetWageUsd = roundCentsV64(periods.sumOf { it.estNetWageUsd }),
            total90DayTaxFreeMileageUsd = roundCentsV64(periods.sumOf { it.taxFreeMileageUsd }),
            total90DayCombinedInflowUsd = roundCentsV64(periods.sumOf { it.totalTakeHomeInflowUsd }),
        )
    }
}

// ============================================================================
// 2. DERM SUTURE, PUNCH & EXCISION TRAY BUILDER ENGINE (100% ZERO PHI)
// ============================================================================

data class DermProcedureTrayRecipe(
    val id: String,
    val procedureTitle: String,
    val bladeOrPunchSpec: String,
    val sutureSpec: String,
    val anesthesiaAndHemostasis: String,
    val instrumentsAndPathJar: String,
    val checkedStepsPipe: String = "",
) {
    fun checkedSet(): Set<String> =
        if (checkedStepsPipe.isBlank()) emptySet() else checkedStepsPipe.split("|").filter { it.isNotBlank() }.toSet()
}

object DermSuturePunchExcisionTrayBuilderEngine {
    const val SETTINGS_KEY = "v64DermProcedureTrayRecipesJson"

    val STAGE_KEYS: List<Pair<String, String>> = listOf(
        "anesthesia" to "Lido / Epi Drawn & Labeled",
        "blade_punch" to "Blade / Punch & Sterile Pack Staged",
        "suture" to "Deep & Top Sutures Pulled",
        "hemostasis" to "AlCl3 / Hyfrecator Grounded",
        "path_jar" to "Formalin Jar & Zero-PHI Room Ready",
    )

    fun defaultRecipes(): List<DermProcedureTrayRecipe> = listOf(
        DermProcedureTrayRecipe(
            id = "tray-shave-bx",
            procedureTitle = "Shave Biopsy Setup",
            bladeOrPunchSpec = "DermaBlade / #15c blade + sterile gauze",
            sutureSpec = "None (Spot bandage + white petrolatum)",
            anesthesiaAndHemostasis = "1% Lido w/ Epi (3 mL, 30G) · Aluminum Chloride + cotton-tip applicators",
            instrumentsAndPathJar = "Formalin pathology jar + specimen biohazard bag + consent iPad",
        ),
        DermProcedureTrayRecipe(
            id = "tray-punch-bx",
            procedureTitle = "Punch Biopsy Setup (3mm / 4mm / 6mm)",
            bladeOrPunchSpec = "4mm (or 3mm) disposable biopsy punch",
            sutureSpec = "4-0 Nylon (trunk/ext) or 5-0 Nylon (face/neck) simple interrupted",
            anesthesiaAndHemostasis = "1% Lido w/ Epi · Gauze pressure + petrolatum dressing",
            instrumentsAndPathJar = "Adson toothed forceps + Iris scissors + needle driver + Formalin jar",
        ),
        DermProcedureTrayRecipe(
            id = "tray-elliptical-exc",
            procedureTitle = "Standard Elliptical Excision",
            bladeOrPunchSpec = "#15 Bard-Parker scalpel + surgical skin marker + ruler",
            sutureSpec = "Deep: 3-0 or 4-0 Vicryl/PDS · Top: 4-0 or 5-0 Nylon/Prolene",
            anesthesiaAndHemostasis = "1% or 2% Buffered Lido w/ Epi · Hyfrecator + grounding plate",
            instrumentsAndPathJar = "Full sterile surgical pack + fenestrated drape + pressure dressing + post-op sheet",
        ),
        DermProcedureTrayRecipe(
            id = "tray-edc",
            procedureTitle = "ED&C (Electrodesiccation & Curettage)",
            bladeOrPunchSpec = "3mm & 4mm disposable Fox dermal curettes",
            sutureSpec = "None (Pressure dressing + wound care sheet)",
            anesthesiaAndHemostasis = "1% Lido w/ Epi · Hyfrecator w/ sterile desiccation tip + AlCl3",
            instrumentsAndPathJar = "Formalin jar (if pre-ED&C shave specimen taken) + 4x4 gauze",
        ),
        DermProcedureTrayRecipe(
            id = "tray-mohs-repair",
            procedureTitle = "Mohs Closure / Flap-Graft Tray",
            bladeOrPunchSpec = "#15 / #15c blades + fine skin hooks",
            sutureSpec = "Deep: 4-0/5-0 Monocryl/Vicryl · Top: 5-0/6-0 Prolene or Fast-Gut",
            anesthesiaAndHemostasis = "1% Buffered Lido w/ Epi + Bupivacaine option · Bipolar/Hyfrecator",
            instrumentsAndPathJar = "Fine Adson/Bishop-Harmon forceps + Webster needle driver + Telfa bolster pack",
        ),
    )

    fun parseRecipes(rawJson: String?): List<DermProcedureTrayRecipe> {
        if (rawJson.isNullOrBlank()) return defaultRecipes()
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV64(rawJson, "trays")
        val parsed = Wave10JsonCodec.splitTopLevelObjects(arrJson).mapNotNull { obj ->
            val title = Wave10JsonCodec.getString(obj, "procedureTitle", "").trim()
            if (title.isBlank()) return@mapNotNull null
            DermProcedureTrayRecipe(
                id = Wave10JsonCodec.getString(obj, "id", UUID.randomUUID().toString()),
                procedureTitle = title,
                bladeOrPunchSpec = Wave10JsonCodec.getString(obj, "bladeOrPunchSpec", ""),
                sutureSpec = Wave10JsonCodec.getString(obj, "sutureSpec", ""),
                anesthesiaAndHemostasis = Wave10JsonCodec.getString(obj, "anesthesiaAndHemostasis", ""),
                instrumentsAndPathJar = Wave10JsonCodec.getString(obj, "instrumentsAndPathJar", ""),
                checkedStepsPipe = Wave10JsonCodec.getString(obj, "checkedStepsPipe", ""),
            )
        }
        return parsed.ifEmpty { defaultRecipes() }
    }

    fun encodeRecipes(list: List<DermProcedureTrayRecipe>): String {
        val arr = list.joinToString(",", "[", "]") { r ->
            buildString {
                append("{")
                append("\"id\":\"${Wave10JsonCodec.esc(r.id)}\",")
                append("\"procedureTitle\":\"${Wave10JsonCodec.esc(r.procedureTitle)}\",")
                append("\"bladeOrPunchSpec\":\"${Wave10JsonCodec.esc(r.bladeOrPunchSpec)}\",")
                append("\"sutureSpec\":\"${Wave10JsonCodec.esc(r.sutureSpec)}\",")
                append("\"anesthesiaAndHemostasis\":\"${Wave10JsonCodec.esc(r.anesthesiaAndHemostasis)}\",")
                append("\"instrumentsAndPathJar\":\"${Wave10JsonCodec.esc(r.instrumentsAndPathJar)}\",")
                append("\"checkedStepsPipe\":\"${Wave10JsonCodec.esc(r.checkedStepsPipe)}\"")
                append("}")
            }
        }
        return "{\"trays\":$arr}"
    }

    fun toggleStageCheck(
        recipes: List<DermProcedureTrayRecipe>,
        trayId: String,
        stageKey: String,
    ): List<DermProcedureTrayRecipe> = recipes.map { r ->
        if (r.id != trayId) r
        else {
            val cur = r.checkedSet().toMutableSet()
            if (stageKey in cur) cur.remove(stageKey) else cur.add(stageKey)
            r.copy(checkedStepsPipe = cur.joinToString("|"))
        }
    }

    fun resetTrayChecks(
        recipes: List<DermProcedureTrayRecipe>,
        trayId: String,
    ): List<DermProcedureTrayRecipe> = recipes.map { r ->
        if (r.id == trayId) r.copy(checkedStepsPipe = "") else r
    }
}

// ============================================================================
// 3. KIDS' MERIT BADGE COUNSELOR (MBC) DIRECTORY ENGINE (2-WAY SYNCED)
// ============================================================================

data class KidsMbcContactEntry(
    val id: String,
    val youthTarget: String, // "Aubree" | "Chase" | "Both"
    val badgeName: String,
    val isEagleRequired: Boolean,
    val counselorName: String,
    val troopOrDistrict: String,
    val email: String,
    val phone: String,
    val blueCardStatus: String, // "Need to Contact" | "In Progress" | "Blue Card Signed"
    val notes: String = "",
)

object KidsMbcContactDirectoryEngine {
    const val SETTINGS_KEY = "v64KidsMbcDirectoryJson"

    fun defaultEntries(): List<KidsMbcContactEntry> = listOf(
        KidsMbcContactEntry(
            id = "mbc-eagle-cit-society",
            youthTarget = "Aubree",
            badgeName = "Citizenship in Society",
            isEagleRequired = true,
            counselorName = "Troop 595 / Frontier District MBC",
            troopOrDistrict = "Frontier District · Hawk Mountain Council #528",
            email = "",
            phone = "",
            blueCardStatus = "Need to Contact",
            notes = "Confirm Scoutmaster unit Blue Card approval & Two-Deep parent CC",
        ),
        KidsMbcContactEntry(
            id = "mbc-eagle-camping",
            youthTarget = "Both",
            badgeName = "Camping",
            isEagleRequired = true,
            counselorName = "Troop 595 Outdoor MBC",
            troopOrDistrict = "Troop 595 · Frontier District",
            email = "",
            phone = "",
            blueCardStatus = "In Progress",
            notes = "Sync 20 nights camping log & HMSR summer camp nights",
        ),
    )

    fun parseEntries(rawJson: String?): List<KidsMbcContactEntry> {
        if (rawJson.isNullOrBlank()) return defaultEntries()
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV64(rawJson, "mentors")
        val parsed = Wave10JsonCodec.splitTopLevelObjects(arrJson).mapNotNull { obj ->
            val badge = Wave10JsonCodec.getString(obj, "badgeName", "").trim()
            if (badge.isBlank()) return@mapNotNull null
            KidsMbcContactEntry(
                id = Wave10JsonCodec.getString(obj, "id", UUID.randomUUID().toString()),
                youthTarget = Wave10JsonCodec.getString(obj, "youthTarget", "Aubree"),
                badgeName = badge,
                isEagleRequired = getBoolV64(obj, "isEagleRequired", true),
                counselorName = Wave10JsonCodec.getString(obj, "counselorName", ""),
                troopOrDistrict = Wave10JsonCodec.getString(obj, "troopOrDistrict", "Frontier District · Hawk Mountain Council #528"),
                email = Wave10JsonCodec.getString(obj, "email", ""),
                phone = Wave10JsonCodec.getString(obj, "phone", ""),
                blueCardStatus = Wave10JsonCodec.getString(obj, "blueCardStatus", "Need to Contact"),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }
        return parsed.ifEmpty { defaultEntries() }
    }

    fun encodeEntries(list: List<KidsMbcContactEntry>): String {
        val arr = list.joinToString(",", "[", "]") { e ->
            buildString {
                append("{")
                append("\"id\":\"${Wave10JsonCodec.esc(e.id)}\",")
                append("\"youthTarget\":\"${Wave10JsonCodec.esc(e.youthTarget)}\",")
                append("\"badgeName\":\"${Wave10JsonCodec.esc(e.badgeName)}\",")
                append("\"isEagleRequired\":${e.isEagleRequired},")
                append("\"counselorName\":\"${Wave10JsonCodec.esc(e.counselorName)}\",")
                append("\"troopOrDistrict\":\"${Wave10JsonCodec.esc(e.troopOrDistrict)}\",")
                append("\"email\":\"${Wave10JsonCodec.esc(e.email)}\",")
                append("\"phone\":\"${Wave10JsonCodec.esc(e.phone)}\",")
                append("\"blueCardStatus\":\"${Wave10JsonCodec.esc(e.blueCardStatus)}\",")
                append("\"notes\":\"${Wave10JsonCodec.esc(e.notes)}\"")
                append("}")
            }
        }
        return "{\"mentors\":$arr}"
    }

    fun buildYptParentCcIntroDraft(entry: KidsMbcContactEntry): String = buildString {
        val scoutLabel = if (entry.youthTarget.equals("Both", ignoreCase = true)) "Aubree & Chase Geist" else "${entry.youthTarget} Geist"
        appendLine("Subject: [${entry.badgeName} Merit Badge] $scoutLabel — Two-Deep YPT Parent-CC Intro")
        appendLine()
        appendLine("Hello ${entry.counselorName.ifBlank { "Merit Badge Counselor" }},")
        appendLine()
        appendLine("$scoutLabel (${entry.troopOrDistrict}) has Scoutmaster Blue Card approval to begin working on the ${entry.badgeName} Merit Badge and would love to schedule an initial check-in with you.")
        appendLine()
        appendLine("YPT Two-Deep Adult Notice: Per Scouting America Youth Protection rules, Chad and/or Alyssa Geist (parents) are copied on this thread and will remain copied on all messages and present for virtual/in-person sessions.")
        appendLine()
        appendLine("Thank you for volunteering with Frontier District · Hawk Mountain Council #528!")
        append("— Chad & Alyssa Geist (Birdsboro, PA 19508)")
    }
}

// ============================================================================
// 4. FRONTIER DISTRICT 60-DAY CHARTER & KEY-3 EARLY-WARNING RADAR ENGINE
// ============================================================================

data class FrontierCharterRadarUnit(
    val id: String,
    val unitName: String,
    val charterExpireIso: String,
    val key3YptCurrent: Boolean = true,
    val minRosterMet: Boolean = true,
    val renewalSubmitted: Boolean = false,
    val commissionerNote: String = "",
)

data class EvaluatedFrontierCharterUnit(
    val unit: FrontierCharterRadarUnit,
    val daysUntilExpiration: Long,
    val urgencyTier: String, // "URGENT_14D" | "WARNING_30D" | "RADAR_60D" | "CLEAR"
    val urgencyBadge: String,
)

object FrontierSixtyDayCharterRadarEngine {
    const val SETTINGS_KEY = "v64FrontierCharterRadarJson"

    fun defaultUnits(): List<FrontierCharterRadarUnit> = listOf(
        FrontierCharterRadarUnit(
            id = "fc-troop-595",
            unitName = "Troop 595 (Frontier District)",
            charterExpireIso = "2027-02-28",
            key3YptCurrent = true,
            minRosterMet = true,
            renewalSubmitted = false,
            commissionerNote = "Verify adult YPT expirations & my.Scouting renewal cart 60 days out",
        ),
        FrontierCharterRadarUnit(
            id = "fc-pack-595",
            unitName = "Pack 595 (Frontier District)",
            charterExpireIso = "2027-02-28",
            key3YptCurrent = true,
            minRosterMet = true,
            renewalSubmitted = false,
            commissionerNote = "Confirm COR digital signature readiness in my.Scouting",
        ),
        FrontierCharterRadarUnit(
            id = "fc-troop-537",
            unitName = "Troop 537 (Frontier District)",
            charterExpireIso = "2027-01-31",
            key3YptCurrent = true,
            minRosterMet = true,
            renewalSubmitted = false,
            commissionerNote = "30-day Frontier Commissioner Key-3 touchpoint",
        ),
    )

    fun parseUnits(rawJson: String?): List<FrontierCharterRadarUnit> {
        if (rawJson.isNullOrBlank()) return defaultUnits()
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV64(rawJson, "units")
        val parsed = Wave10JsonCodec.splitTopLevelObjects(arrJson).mapNotNull { obj ->
            val name = Wave10JsonCodec.getString(obj, "unitName", "").trim()
            if (name.isBlank()) return@mapNotNull null
            // Enforce strict Frontier / Hawk Mountain purview (drop explicit outside districts)
            if (CalendarPurviewFilter.isExplicitOutsideScoutingDistrict(title = name)) {
                return@mapNotNull null
            }
            FrontierCharterRadarUnit(
                id = Wave10JsonCodec.getString(obj, "id", UUID.randomUUID().toString()),
                unitName = name,
                charterExpireIso = Wave10JsonCodec.getString(obj, "charterExpireIso", "2027-02-28"),
                key3YptCurrent = getBoolV64(obj, "key3YptCurrent", true),
                minRosterMet = getBoolV64(obj, "minRosterMet", true),
                renewalSubmitted = getBoolV64(obj, "renewalSubmitted", false),
                commissionerNote = Wave10JsonCodec.getString(obj, "commissionerNote", ""),
            )
        }
        return parsed.ifEmpty { defaultUnits() }
    }

    fun encodeUnits(list: List<FrontierCharterRadarUnit>): String {
        val arr = list.joinToString(",", "[", "]") { u ->
            buildString {
                append("{")
                append("\"id\":\"${Wave10JsonCodec.esc(u.id)}\",")
                append("\"unitName\":\"${Wave10JsonCodec.esc(u.unitName)}\",")
                append("\"charterExpireIso\":\"${Wave10JsonCodec.esc(u.charterExpireIso)}\",")
                append("\"key3YptCurrent\":${u.key3YptCurrent},")
                append("\"minRosterMet\":${u.minRosterMet},")
                append("\"renewalSubmitted\":${u.renewalSubmitted},")
                append("\"commissionerNote\":\"${Wave10JsonCodec.esc(u.commissionerNote)}\"")
                append("}")
            }
        }
        return "{\"units\":$arr}"
    }

    fun evaluateUnits(
        units: List<FrontierCharterRadarUnit>,
        today: LocalDate = LocalDate.now(),
    ): List<EvaluatedFrontierCharterUnit> = units.map { u ->
        val exp = runCatching { LocalDate.parse(u.charterExpireIso) }.getOrDefault(today.plusDays(60))
        val days = ChronoUnit.DAYS.between(today, exp)
        val (tier, badge) = when {
            u.renewalSubmitted -> "CLEAR" to "Submitted ✓"
            days <= 14L || !u.key3YptCurrent -> "URGENT_14D" to if (!u.key3YptCurrent) "YPT Gap (${days}d)" else "Urgent ${days}d"
            days <= 30L -> "WARNING_30D" to "30d Window (${days}d)"
            days <= 60L -> "RADAR_60D" to "60d Radar (${days}d)"
            else -> "CLEAR" to "${days}d Out"
        }
        EvaluatedFrontierCharterUnit(
            unit = u,
            daysUntilExpiration = days,
            urgencyTier = tier,
            urgencyBadge = badge,
        )
    }.sortedBy { it.daysUntilExpiration }

    fun buildKey3CheckInDraft(eval: EvaluatedFrontierCharterUnit): String = buildString {
        appendLine("Subject: [Frontier District · Hawk Mountain #528] ${eval.unit.unitName} Charter Renewal Check-In (${eval.unit.charterExpireIso})")
        appendLine()
        appendLine("Hello ${eval.unit.unitName} Key 3 (Unit Leader, Committee Chair & Chartered Org Rep),")
        appendLine()
        appendLine("Checking in as your Frontier District Unit Commissioner — your unit charter renewal date (${eval.unit.charterExpireIso}) is ${eval.daysUntilExpiration} day(s) away.")
        appendLine("• Key-3 & Adult YPT Current: ${if (eval.unit.key3YptCurrent) "Verified ✓" else "Needs YPT Renewal Check"}")
        appendLine("• Youth/Adult Roster Minimums: ${if (eval.unit.minRosterMet) "Verified ✓" else "Needs Roster Review"}")
        appendLine("• my.Scouting Renewal Submitted: ${if (eval.unit.renewalSubmitted) "Submitted ✓" else "In Progress"}")
        if (eval.unit.commissionerNote.isNotBlank()) {
            appendLine("• Note: ${eval.unit.commissionerNote}")
        }
        appendLine()
        appendLine("Let me know how I can help clear any my.Scouting or YPT blockers before Frontier Roundtable!")
        append("— Chad Geist · Unit Commissioner, Frontier District · Hawk Mountain Council #528")
    }
}

// ============================================================================
// 5. PA TURNPIKE VS. TOLL-FREE BACKROUTE COMPARATOR ENGINE
// ============================================================================

data class TurnpikeComparisonResult(
    val clinicId: String,
    val clinicName: String,
    val roundTripMiles: Double,
    val reimbursementUsd: Double,
    val ezPassRoundTripTollUsd: Double,
    val roundTripMinutesSavedOnTurnpike: Int,
    val fuelCostUsd: Double,
    val turnpikeNetProfitUsd: Double,
    val tollFreeNetProfitUsd: Double,
    val effectiveCostPerHourSavedUsd: Double,
    val turnpikeRouteSummary: String,
    val tollFreeRouteSummary: String,
    val verdictHeadline: String,
    val recommendsTurnpike: Boolean,
)

object TurnpikeVsTollFreeComparatorEngine {
    const val SETTINGS_KEY = "v64TurnpikeComparatorPrefsJson"

    private data class CorridorSpec(
        val ezPassRtUsd: Double,
        val rtMinSaved: Int,
        val tpkLabel: String,
        val freeLabel: String,
    )

    private val CORRIDOR_SPECS: Map<String, CorridorSpec> = mapOf(
        "king-of-prussia" to CorridorSpec(8.60, 14, "I-176 S → I-76 E PA Turnpike (Morgantown ↔ Valley Forge)", "US-422 E direct to Mall Blvd ($0 toll)"),
        "plymouth-meeting" to CorridorSpec(11.80, 22, "I-176 S → I-76 E / I-276 E (Morgantown ↔ Norristown)", "US-422 E → Egypt Rd / Germantown Pike ($0 toll)"),
        "bryn-mawr" to CorridorSpec(10.40, 18, "I-176 S → I-76 E → I-476 S", "US-422 E → US-202 S / County Line ($0 toll)"),
        "hatboro" to CorridorSpec(14.60, 28, "I-176 S → I-76 E / I-276 E (Willow Grove Exit)", "US-422 E → PA-29 N / PA-63 E ($0 toll)"),
        "bensalem-bristol" to CorridorSpec(17.80, 34, "I-176 S → I-276 E PA Turnpike (Bensalem Exit)", "US-422 E → US-202 N / PA-132 E Street Rd ($0 toll)"),
        "bensalem-street" to CorridorSpec(17.80, 34, "I-176 S → I-276 E PA Turnpike (Bensalem Exit)", "US-422 E → PA-63 E / Street Rd ($0 toll)"),
        "newtown" to CorridorSpec(17.80, 32, "I-176 S → I-276 E PA Turnpike → PA-332 E", "PA-100 N / PA-663 → US-202 N → PA-332 ($0 toll)"),
        "oxford-valley" to CorridorSpec(18.90, 36, "I-176 S → I-276 E PA Turnpike → US-1 N", "US-422 E → PA-63 E → US-1 N ($0 toll)"),
        "yardley-floral-vale" to CorridorSpec(18.90, 36, "I-176 S → I-276 E PA Turnpike → I-295", "US-422 E → PA-63 E → US-1 N ($0 toll)"),
        "lancaster" to CorridorSpec(7.40, 10, "I-176 S → I-76 W (Morgantown ↔ Reading/Lancaster Exit 286)", "PA-568 W → US-222 S → US-30 W ($0 toll)"),
        "exton" to CorridorSpec(6.20, 9, "I-176 S → I-76 E (Morgantown ↔ Downingtown Exit 312)", "PA-345 S → PA-100 S through Eagle ($0 toll)"),
        "chambersburg" to CorridorSpec(26.40, 44, "I-176 S → I-76 W PA Turnpike → I-81 S", "US-422 W → I-81 S via Harrisburg ($0 toll)"),
    )

    fun compareClinic(
        clinic: ClinicEntity,
        gasPricePerGalUsd: Double = 3.35,
        kiaMpg: Double = 31.0,
        hourlyWageUsd: Double = NinetyDayPaycheckAndOtForecasterEngine.DEFAULT_HOURLY_RATE,
        mileageRateUsd: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
    ): TurnpikeComparisonResult {
        val rtMiles = roundTenthV64(clinic.oneWayMiles * 2.0)
        val reimbUsd = CommuteMath.reimbursementDollars(rtMiles, deductionMiles, mileageRateUsd, clinic.id)
        val fuelUsd = roundCentsV64((rtMiles / kiaMpg.coerceAtLeast(10.0)) * gasPricePerGalUsd.coerceAtLeast(1.50))

        val spec = CORRIDOR_SPECS[clinic.id] ?: run {
            val usesTpk = clinic.routeNote.contains("I-276") || clinic.routeNote.contains("Turnpike") || clinic.oneWayMiles >= 45.0
            if (usesTpk) {
                CorridorSpec(
                    ezPassRtUsd = roundCentsV64((clinic.oneWayMiles * 0.28).coerceIn(6.0, 28.0)),
                    rtMinSaved = ((clinic.oneWayMiles * 0.45).roundToInt()).coerceIn(8, 42),
                    tpkLabel = "PA Turnpike E-ZPass Express (${clinic.routeNote})",
                    freeLabel = "Toll-Free US-422 / US-222 / PA-100 Backroute ($0 toll)",
                )
            } else {
                CorridorSpec(
                    ezPassRtUsd = 0.0,
                    rtMinSaved = 0,
                    tpkLabel = "Direct Toll-Free Corridor (${clinic.routeNote})",
                    freeLabel = "Direct Toll-Free Corridor (${clinic.routeNote})",
                )
            }
        }

        val tollFreeNet = roundCentsV64(reimbUsd - fuelUsd)
        val turnpikeNet = roundCentsV64(reimbUsd - fuelUsd - spec.ezPassRtUsd)
        val hrsSaved = spec.rtMinSaved / 60.0
        val costPerHrSaved = if (hrsSaved > 0.0 && spec.ezPassRtUsd > 0.0) {
            roundCentsV64(spec.ezPassRtUsd / hrsSaved)
        } else {
            0.0
        }

        // Recommend Turnpike if it saves >= 12 min RT and effective $/hr of saved time <= Chad's $21.96/hr value (and leaves positive net profit)
        val recTpk = spec.ezPassRtUsd > 0.0 && spec.rtMinSaved >= 12 && costPerHrSaved <= (hourlyWageUsd * 1.35) && turnpikeNet > 0.0
        val verdict = when {
            spec.ezPassRtUsd <= 0.0 -> "Direct Toll-Free Corridor — $0 tolls · Net ${CommuteMath.formatUsd(tollFreeNet)}"
            recTpk -> "Take E-ZPass Turnpike — saves ${spec.rtMinSaved}m RT (${CommuteMath.formatUsd(costPerHrSaved)}/hr saved) & still nets ${CommuteMath.formatUsd(turnpikeNet)}"
            else -> "Take Toll-Free Route — saves ${CommuteMath.formatUsd(spec.ezPassRtUsd)} E-ZPass toll & nets ${CommuteMath.formatUsd(tollFreeNet)}"
        }

        return TurnpikeComparisonResult(
            clinicId = clinic.id,
            clinicName = clinic.name,
            roundTripMiles = rtMiles,
            reimbursementUsd = reimbUsd,
            ezPassRoundTripTollUsd = spec.ezPassRtUsd,
            roundTripMinutesSavedOnTurnpike = spec.rtMinSaved,
            fuelCostUsd = fuelUsd,
            turnpikeNetProfitUsd = turnpikeNet,
            tollFreeNetProfitUsd = tollFreeNet,
            effectiveCostPerHourSavedUsd = costPerHrSaved,
            turnpikeRouteSummary = spec.tpkLabel,
            tollFreeRouteSummary = spec.freeLabel,
            verdictHeadline = verdict,
            recommendsTurnpike = recTpk,
        )
    }
}

// ============================================================================
// 6. SCHOOL HALF-DAY, EARLY-DISMISSAL & SNOW/CLOSURE STRIP ENGINE (SYNCED)
// ============================================================================

data class SchoolScheduleAlertEntry(
    val id: String,
    val dateIso: String,
    val alertType: String, // "Half-Day / Early Dismissal" | "No School / Holiday" | "2-Hour Delay / Snow" | "Band / Activity Release"
    val dismissalOrStartNote: String,
    val pickupOwner: String, // "Alyssa" | "Chad" | "Mom (Donna)" | "Bus / Normal"
    val notes: String = "",
)

object SchoolHalfDayAndClosureEngine {
    const val SETTINGS_KEY = "v64SchoolClosureStripJson"

    fun defaultAlerts(): List<SchoolScheduleAlertEntry> = listOf(
        SchoolScheduleAlertEntry(
            id = "sch-winter-break",
            dateIso = "2027-01-01",
            alertType = "No School / Holiday",
            dismissalOrStartNote = "New Year's Day — Schools Closed",
            pickupOwner = "Alyssa",
            notes = "Daniel Boone / 19508 Winter Holiday",
        ),
        SchoolScheduleAlertEntry(
            id = "sch-mlk-inservice",
            dateIso = "2027-01-18",
            alertType = "No School / Holiday",
            dismissalOrStartNote = "MLK Jr. Day / In-Service",
            pickupOwner = "Alyssa",
            notes = "Confirm Aubree & Chase daytime plans if Chad has clinic",
        ),
    )

    fun parseAlerts(rawJson: String?): List<SchoolScheduleAlertEntry> {
        if (rawJson.isNullOrBlank()) return defaultAlerts()
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV64(rawJson, "alerts")
        val parsed = Wave10JsonCodec.splitTopLevelObjects(arrJson).mapNotNull { obj ->
            val date = Wave10JsonCodec.getString(obj, "dateIso", "").trim()
            if (date.isBlank()) return@mapNotNull null
            SchoolScheduleAlertEntry(
                id = Wave10JsonCodec.getString(obj, "id", UUID.randomUUID().toString()),
                dateIso = date,
                alertType = Wave10JsonCodec.getString(obj, "alertType", "Half-Day / Early Dismissal"),
                dismissalOrStartNote = Wave10JsonCodec.getString(obj, "dismissalOrStartNote", "11:30 AM Early Dismissal"),
                pickupOwner = Wave10JsonCodec.getString(obj, "pickupOwner", "Alyssa"),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }.sortedBy { it.dateIso }
        return parsed.ifEmpty { defaultAlerts() }
    }

    fun encodeAlerts(list: List<SchoolScheduleAlertEntry>): String {
        val arr = list.sortedBy { it.dateIso }.joinToString(",", "[", "]") { a ->
            buildString {
                append("{")
                append("\"id\":\"${Wave10JsonCodec.esc(a.id)}\",")
                append("\"dateIso\":\"${Wave10JsonCodec.esc(a.dateIso)}\",")
                append("\"alertType\":\"${Wave10JsonCodec.esc(a.alertType)}\",")
                append("\"dismissalOrStartNote\":\"${Wave10JsonCodec.esc(a.dismissalOrStartNote)}\",")
                append("\"pickupOwner\":\"${Wave10JsonCodec.esc(a.pickupOwner)}\",")
                append("\"notes\":\"${Wave10JsonCodec.esc(a.notes)}\"")
                append("}")
            }
        }
        return "{\"alerts\":$arr}"
    }

    fun upcomingWithinDays(
        alerts: List<SchoolScheduleAlertEntry>,
        todayIso: String = LocalDate.now().toString(),
        horizonDays: Long = 21L,
    ): List<SchoolScheduleAlertEntry> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val maxIso = today.plusDays(horizonDays).toString()
        return alerts.filter { it.dateIso in todayIso..maxIso }.sortedBy { it.dateIso }
    }
}

// ============================================================================
// 7. ANDROID AUTO MIRROR (PHASE 2) — ALL 51 CLINICS & INTER-OFFICE HOP BROWSER
// ============================================================================

data class InterOfficeCarHopPreset(
    val mediaId: String,
    val fromClinicId: String,
    val fromClinicName: String,
    val toClinicId: String,
    val toClinicName: String,
    val toAddress: String,
    val transferMiles: Double,
    val reimbursementUsd: Double,
)

data class Clinic51CarBrowserCatalog(
    val berksHomeRuleClinics: List<ClinicEntity>,
    val paReimbursableClinics: List<ClinicEntity>,
    val deMdFloatClinics: List<ClinicEntity>,
    val interOfficeHopPresets: List<InterOfficeCarHopPreset>,
)

object AndroidAutoClinic51AndHopBrowserEngine {
    const val FOLDER_7DAY = "folder:7day"
    const val FOLDER_PA_HOME = "folder:pa_home"
    const val FOLDER_PA_TRAVEL = "folder:pa_travel"
    const val FOLDER_DE_MD = "folder:de_md"
    const val FOLDER_CLINIC_HOPS = "folder:clinic_hops"

    fun buildCatalog(
        clinics: List<ClinicEntity>,
        activeOrTodayClinicId: String? = null,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): Clinic51CarBrowserCatalog {
        val sorted = clinics.sortedBy { it.oneWayMiles }
        val clinicMap = sorted.associateBy { it.id }

        val homeRule = sorted.filter { it.state.equals("PA", ignoreCase = true) && !CommuteMath.isClinicReimbursable(it.id) }
        val paTravel = sorted.filter { it.state.equals("PA", ignoreCase = true) && CommuteMath.isClinicReimbursable(it.id) }
        val deMd = sorted.filter { !it.state.equals("PA", ignoreCase = true) }

        val pairs = LinkedHashSet<Pair<String, String>>()
        val anchor = activeOrTodayClinicId?.takeIf { clinicMap.containsKey(it) }
        if (anchor != null) {
            listOf("exeter", "wyomissing", "douglassville", "pottstown", "king-of-prussia", "oaks")
                .filter { it != anchor && clinicMap.containsKey(it) }
                .take(3)
                .forEach { target -> pairs += (anchor to target) }
        }
        pairs += ("exeter" to "wyomissing")
        pairs += ("douglassville" to "pottstown")
        pairs += ("exeter" to "west-lawn")
        pairs += ("douglassville" to "king-of-prussia")
        pairs += ("pottstown" to "oaks")
        pairs += ("lancaster" to "york-pine-grove")

        val hopPresets = pairs.mapNotNull { (fromId, toId) ->
            val fromC = clinicMap[fromId] ?: return@mapNotNull null
            val toC = clinicMap[toId] ?: return@mapNotNull null
            val mi = MissedPunchAndSplitShiftFixerEngine.estimateInterOfficeMiles(fromC, toC)
            val usd = MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(mi, ratePerMile)
            InterOfficeCarHopPreset(
                mediaId = "hop:$fromId:$toId",
                fromClinicId = fromId,
                fromClinicName = fromC.name,
                toClinicId = toId,
                toClinicName = toC.name,
                toAddress = toC.address.ifBlank { "Dermatology Partners ${toC.name}" },
                transferMiles = max(4.5, mi),
                reimbursementUsd = usd,
            )
        }

        return Clinic51CarBrowserCatalog(
            berksHomeRuleClinics = homeRule,
            paReimbursableClinics = paTravel,
            deMdFloatClinics = deMd,
            interOfficeHopPresets = hopPresets,
        )
    }
}
