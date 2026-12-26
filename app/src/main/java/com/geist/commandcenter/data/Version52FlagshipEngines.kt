package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

// ============================================================================
// VERSION 5.2.0 FLAGSHIP ENGINES (100% PURE KOTLIN · SECTION-ISOLATED)
// 1. WeekLockInWizardEngine        (Today -> 60s Sunday Night Week Lock-In)
// 2. FloatShiftWorthItEngine       (Work -> Float Shift "Worth It?" Calculator)
// 3. DrivingFuelTollAndCorridorEngine (Driving -> PA Turnpike/Fuel Profit & Corridor Weather)
// 4. ScoutingYptMessageAndLoadoutEngine (Scouting -> 2-Deep YPT Message & Campout Packing)
// 5. BicyflScoreboardAndSchedulePasteEngine (Family -> BICYFL Scoreboard & Paste Schedule)
// ============================================================================

private fun sanitizePipeToken(raw: String): String =
    raw.replace("|", "/").replace("\n", " ").replace("\r", " ").trim()

// ============================================================================
// 1. TODAY SECTION: 60-SECOND SUNDAY NIGHT "WEEK LOCK-IN" WIZARD ENGINE
// ============================================================================

data class WeekLockInDayPlan(
    val dateIso: String,
    val dayShort: String,
    val guardrailLabel: String,
    val mbOpen: Boolean,
    val assignedClinicId: String,
    val assignedClinicName: String,
    val leaveBy12h: String,
    val roundTripMiles: Double,
    val mbSessionCount: Int,
    val familyEventTitles: List<String>,
    val suggestedKiaLabel: String,
)

data class WeekLockInSummary(
    val weekStartIso: String,
    val weekEndIso: String,
    val days: List<WeekLockInDayPlan>,
    val scheduledWorkDays: Int,
    val totalRoundTripMiles: Double,
    val estimatedGrossWagesUsd: Double,
    val estimatedReimbUsd: Double,
    val openMbSlotDates: List<String>,
    val overlapWarnings: List<String>,
    val coCaptainSmsDraft: String,
)

object WeekLockInWizardEngine {
    const val DEFAULT_HOURLY_RATE = 21.96
    const val DEFAULT_OT_RATE = 32.94

    fun nextMondayForLockIn(referenceDate: LocalDate = LocalDate.now()): LocalDate =
        if (referenceDate.dayOfWeek == DayOfWeek.SUNDAY || referenceDate.dayOfWeek == DayOfWeek.SATURDAY) {
            referenceDate.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        } else {
            referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }

    fun buildSummary(
        mondayDate: LocalDate,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        mbSessions: List<MbSessionEntity>,
        familyItems: List<FamilyItemEntity>,
        draftOverrides: Map<String, String> = emptyMap(), // dateIso -> clinicId ("off" to clear)
        hourlyRate: Double = DEFAULT_HOURLY_RATE,
        mileRate: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
    ): WeekLockInSummary {
        val clinicMap = clinics.associateBy { it.id }
        val shiftByDate = shifts.associateBy { it.dateIso }
        val days = mutableListOf<WeekLockInDayPlan>()
        val openMbDates = mutableListOf<String>()
        val overlaps = mutableListOf<String>()

        var totalMiles = 0.0
        var totalReimb = 0.0
        var totalShiftHours = 0.0
        var workDays = 0

        for (offset in 0L..6L) {
            val d = mondayDate.plusDays(offset)
            val iso = d.toString()
            val dowShort = d.dayOfWeek.name.take(3).lowercase(Locale.US)
                .replaceFirstChar { it.titlecase(Locale.US) }
            val guardrail = WeeklyGuardrails.ruleFor(d.dayOfWeek)
            val overrideCid = draftOverrides[iso]
            val existingShift = shiftByDate[iso]

            val resolvedCid = when {
                overrideCid == "off" -> ""
                !overrideCid.isNullOrBlank() -> overrideCid
                existingShift != null -> existingShift.clinicId
                else -> ""
            }
            val clinic = clinicMap[resolvedCid]
            val rt = if (clinic != null) CommuteMath.roundTripMiles(clinic.oneWayMiles) else 0.0
            val leave24 = when {
                clinic == null -> ""
                existingShift != null && existingShift.clinicId == clinic.id -> existingShift.leaveBy
                else -> CommuteMath.computeLeaveBy24("08:00", clinic.estDriveMinutes, 15)
            }
            val leave12 = if (leave24.isNotBlank()) CommuteMath.formatTime12h(leave24) else ""

            if (clinic != null) {
                workDays += 1
                totalMiles += rt
                totalShiftHours += 8.0
                totalReimb += CommuteMath.reimbursementDollars(rt, deductionMiles, mileRate, clinic.id)
            }

            val dayMbCount = mbSessions.count { it.dateIso == iso }
            if (guardrail.allowed && dayMbCount == 0) {
                openMbDates.add("$dowShort ${iso.takeLast(5)}")
            }

            val dayFamily = familyItems.filter { !it.completed && it.dueDateIso == iso }
            val famTitles = dayFamily.map { "${it.lane.replaceFirstChar { c -> c.uppercase() }}: ${it.title}" }

            if (dayFamily.size >= 2 || (clinic != null && rt >= 60.0 && dayFamily.isNotEmpty())) {
                val reason = if (dayFamily.size >= 2) {
                    "$dowShort ($iso): ${dayFamily.size} family/sport events (${dayFamily.joinToString(" + ") { it.title }})"
                } else {
                    "$dowShort ($iso): Long ${clinic?.name} float (${String.format(Locale.US, "%.0f", rt)} mi RT) + ${dayFamily.first().title}"
                }
                overlaps.add(reason)
            }

            val kiaAssignment = when {
                clinic != null && dayFamily.isNotEmpty() ->
                    "Chad -> 2023 Kia Soul (${clinic.name}) · Alyssa -> 2016 Kia Soul (Kids/Home)"
                clinic != null ->
                    "Chad -> 2023 Kia Soul (${clinic.name})"
                dayFamily.isNotEmpty() ->
                    "Off-Day Driving -> 2023 Kia Soul primary / 2016 Soul backup"
                else ->
                    "Both Kia Souls at Birdsboro 19508"
            }

            days.add(
                WeekLockInDayPlan(
                    dateIso = iso,
                    dayShort = dowShort,
                    guardrailLabel = guardrail.shortLabel,
                    mbOpen = guardrail.allowed,
                    assignedClinicId = resolvedCid,
                    assignedClinicName = clinic?.name ?: "Off / Driving",
                    leaveBy12h = leave12,
                    roundTripMiles = rt,
                    mbSessionCount = dayMbCount,
                    familyEventTitles = famTitles,
                    suggestedKiaLabel = kiaAssignment,
                )
            )
        }

        val regHrs = totalShiftHours.coerceAtMost(40.0)
        val otHrs = (totalShiftHours - 40.0).coerceAtLeast(0.0)
        val grossWages = (regHrs * hourlyRate) + (otHrs * (hourlyRate * 1.5))
        val sundayIso = mondayDate.plusDays(6).toString()

        val sms = buildString {
            appendLine("Geist Week Game Plan (${mondayDate} -> $sundayIso)")
            days.forEach { dp ->
                val workPart = if (dp.assignedClinicId.isNotBlank()) {
                    "Work: ${dp.assignedClinicName} (Leave ${dp.leaveBy12h})"
                } else {
                    "Off-Day"
                }
                val famPart = if (dp.familyEventTitles.isNotEmpty()) {
                    " | ${dp.familyEventTitles.joinToString(", ")}"
                } else {
                    ""
                }
                appendLine("• ${dp.dayShort}: $workPart · ${dp.guardrailLabel}$famPart")
            }
            if (overlaps.isNotEmpty()) {
                appendLine("Carpool Split: ${overlaps.first()}")
            }
        }.trim()

        return WeekLockInSummary(
            weekStartIso = mondayDate.toString(),
            weekEndIso = sundayIso,
            days = days,
            scheduledWorkDays = workDays,
            totalRoundTripMiles = totalMiles,
            estimatedGrossWagesUsd = grossWages,
            estimatedReimbUsd = totalReimb,
            openMbSlotDates = openMbDates,
            overlapWarnings = overlaps,
            coCaptainSmsDraft = sms,
        )
    }
}

// ============================================================================
// 2. WORK SECTION: FLOAT SHIFT "WORTH IT?" SWAP CALCULATOR ENGINE
// ============================================================================

data class FloatShiftSwapEvaluation(
    val clinicId: String,
    val clinicName: String,
    val isLocalZeroReimbOffice: Boolean,
    val shiftHours: Double,
    val regularHours: Double,
    val overtimeHours: Double,
    val roundTripMiles: Double,
    val reimbursableMiles: Double,
    val roundTripDriveHours: Double,
    val grossWageUsd: Double,
    val taxFreeMileageUsd: Double,
    val estimatedFuelCostUsd: Double,
    val estimatedTollsUsd: Double,
    val netMileageProfitUsd: Double,
    val totalTakeHomeBeforeWageTaxUsd: Double,
    val effectiveHourlyWithDriveUsd: Double,
    val verdictBadge: String,
    val verdictSummary: String,
)

object FloatShiftWorthItEngine {
    fun evaluateShift(
        clinic: ClinicEntity,
        shiftHours: Double,
        existingWeekWorkedHours: Double = 0.0,
        hourlyRate: Double = 21.96,
        mileRate: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        kiaMpg: Double = 31.0,
        gasPricePerGallon: Double = 3.35,
        roundTripTollsUsd: Double = 0.0,
    ): FloatShiftSwapEvaluation {
        val cleanHours = shiftHours.coerceIn(1.0, 16.0)
        val priorReg = existingWeekWorkedHours.coerceAtLeast(0.0)
        val remainingRegCap = (40.0 - priorReg).coerceAtLeast(0.0)
        val regHrs = cleanHours.coerceAtMost(remainingRegCap)
        val otHrs = (cleanHours - regHrs).coerceAtLeast(0.0)

        val grossWage = (regHrs * hourlyRate) + (otHrs * (hourlyRate * 1.5))
        val rtMiles = CommuteMath.roundTripMiles(clinic.oneWayMiles)
        val isLocal = !CommuteMath.isClinicReimbursable(clinic.id)
        val reimbMiles = CommuteMath.reimbursableMiles(rtMiles, deductionMiles, clinic.id)
        val reimbUsd = CommuteMath.reimbursementDollars(rtMiles, deductionMiles, mileRate, clinic.id)

        val safeMpg = kiaMpg.coerceAtLeast(12.0)
        val fuelCost = (rtMiles / safeMpg) * gasPricePerGallon.coerceAtLeast(0.0)
        val tolls = roundTripTollsUsd.coerceAtLeast(0.0)
        val netMileageProfit = reimbUsd - fuelCost - tolls

        val totalPayoutAfterCarCost = grossWage + netMileageProfit
        val rtDriveHours = ((clinic.estDriveMinutes.coerceAtLeast(0) * 2).toDouble()) / 60.0
        val totalDoorToDoorHours = (cleanHours + rtDriveHours).coerceAtLeast(1.0)
        val effectiveHourly = totalPayoutAfterCarCost / totalDoorToDoorHours

        val (badge, summary) = when {
            otHrs > 0.0 && reimbUsd > 20.0 ->
                "OT + Float Bonus" to "Overtime ($32.94/hr) + tax-free mileage nets ${CommuteMath.formatUsd(netMileageProfit)} above gas."
            netMileageProfit >= 25.0 ->
                "High-Profit Float" to "Tax-free $0.76/mi clears ${CommuteMath.formatUsd(netMileageProfit)} profit after 2023 Kia Soul gas."
            isLocal ->
                "Local 5-Office Rule" to "$0.00 mileage rule, short ${clinic.estDriveMinutes * 2}m RT drive keeps door-to-door time low."
            else ->
                "Solid Coverage" to "Covers gas (${CommuteMath.formatUsd(fuelCost)}) with ${CommuteMath.formatUsd(netMileageProfit)} mileage surplus."
        }

        return FloatShiftSwapEvaluation(
            clinicId = clinic.id,
            clinicName = clinic.name,
            isLocalZeroReimbOffice = isLocal,
            shiftHours = cleanHours,
            regularHours = regHrs,
            overtimeHours = otHrs,
            roundTripMiles = rtMiles,
            reimbursableMiles = reimbMiles,
            roundTripDriveHours = rtDriveHours,
            grossWageUsd = grossWage,
            taxFreeMileageUsd = reimbUsd,
            estimatedFuelCostUsd = fuelCost,
            estimatedTollsUsd = tolls,
            netMileageProfitUsd = netMileageProfit,
            totalTakeHomeBeforeWageTaxUsd = totalPayoutAfterCarCost,
            effectiveHourlyWithDriveUsd = effectiveHourly,
            verdictBadge = badge,
            verdictSummary = summary,
        )
    }
}

// ============================================================================
// 3. DRIVING SECTION: PA TURNPIKE / FUEL PROFIT LEDGER & CORRIDOR WEATHER
// ============================================================================

data class DrivingExpenseEntry(
    val id: String,
    val dateIso: String,
    val vehicleId: String, // kia-2023 | kia-2016
    val kind: String, // fuel | toll
    val corridorOrStation: String,
    val amountUsd: Double,
    val gallons: Double = 0.0,
)

data class DrivingProfitSummary(
    val totalFuelUsd: Double,
    val totalTollsUsd: Double,
    val totalGallons: Double,
    val totalOutOfPocketUsd: Double,
    val totalReimbursementEarnedUsd: Double,
    val netTaxFreeSurplusUsd: Double,
    val actualFuelAndTollCostPerCarMile: Double,
)

data class CorridorRoadAdvisory(
    val corridorName: String,
    val statusBadge: String,
    val extraBufferMinutes: Int,
    val detail: String,
)

object DrivingFuelTollAndCorridorEngine {
    const val SETTINGS_KEY_FUEL_TOLLS = "drivingFuelAndTollsLedger_v52"

    val PA_CORRIDOR_PRESETS = listOf(
        "I-176 / PA Turnpike Morgantown",
        "PA Turnpike Reading / Lancaster",
        "PA Turnpike Lehigh Valley (476)",
        "US-422 Pottstown / Wyomissing",
        "US-222 Kutztown / Lancaster",
        "PA-100 Macungie / Pottstown",
    )

    fun parseEntries(raw: String?): List<DrivingExpenseEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;")
            .mapNotNull { row ->
                val parts = row.split("|")
                if (parts.size < 6) return@mapNotNull null
                val amt = parts[5].toDoubleOrNull() ?: return@mapNotNull null
                val gal = parts.getOrNull(6)?.toDoubleOrNull() ?: 0.0
                DrivingExpenseEntry(
                    id = parts[0].ifBlank { UUID.randomUUID().toString() },
                    dateIso = parts[1],
                    vehicleId = parts[2].ifBlank { "kia-2023" },
                    kind = parts[3].ifBlank { "fuel" },
                    corridorOrStation = parts[4],
                    amountUsd = amt,
                    gallons = gal,
                )
            }
            .sortedByDescending { it.dateIso }
    }

    fun encodeEntries(entries: List<DrivingExpenseEntry>): String =
        entries.joinToString(";;") { e ->
            listOf(
                sanitizePipeToken(e.id),
                sanitizePipeToken(e.dateIso),
                sanitizePipeToken(e.vehicleId),
                sanitizePipeToken(e.kind),
                sanitizePipeToken(e.corridorOrStation),
                String.format(Locale.US, "%.2f", e.amountUsd),
                String.format(Locale.US, "%.2f", e.gallons),
            ).joinToString("|")
        }

    fun summarizeProfit(
        entries: List<DrivingExpenseEntry>,
        totalReimbursementEarnedUsd: Double,
        totalCarMilesLogged: Double,
        vehicleFilterId: String? = null,
    ): DrivingProfitSummary {
        val scoped = if (vehicleFilterId.isNullOrBlank()) entries else entries.filter { it.vehicleId == vehicleFilterId }
        val fuel = scoped.filter { it.kind == "fuel" }.sumOf { it.amountUsd }
        val tolls = scoped.filter { it.kind == "toll" }.sumOf { it.amountUsd }
        val gallons = scoped.filter { it.kind == "fuel" }.sumOf { it.gallons }
        val outOfPocket = fuel + tolls
        val netSurplus = totalReimbursementEarnedUsd - outOfPocket
        val costPerMile = if (totalCarMilesLogged > 1.0) outOfPocket / totalCarMilesLogged else 0.0
        return DrivingProfitSummary(
            totalFuelUsd = fuel,
            totalTollsUsd = tolls,
            totalGallons = gallons,
            totalOutOfPocketUsd = outOfPocket,
            totalReimbursementEarnedUsd = totalReimbursementEarnedUsd,
            netTaxFreeSurplusUsd = netSurplus,
            actualFuelAndTollCostPerCarMile = costPerMile,
        )
    }

    fun evaluateBirdsboroCorridors(
        tempFahrenheit: Double?,
        precipProbabilityPct: Int?,
        weatherLabel: String?,
    ): List<CorridorRoadAdvisory> {
        val temp = tempFahrenheit ?: 56.0
        val precip = precipProbabilityPct ?: 10
        val desc = weatherLabel.orEmpty().lowercase(Locale.US)
        val isSnowOrIce = temp <= 33.0 && (precip >= 30 || desc.contains("snow") || desc.contains("ice") || desc.contains("sleet") || desc.contains("freez"))
        val isHeavyRain = !isSnowOrIce && (precip >= 55 || desc.contains("rain") || desc.contains("storm") || desc.contains("shower"))
        val isFrostRisk = !isSnowOrIce && temp <= 35.0

        val corridors = listOf(
            "US-422 (Exeter / Wyomissing / Pottstown)",
            "I-176 & PA Turnpike (Lancaster / Hanover)",
            "US-222 & PA-100 (Kutztown / Macungie / Schnecksville)",
            "US-15 / I-80 North (Lewisburg Float)",
        )

        return corridors.mapIndexed { idx, name ->
            val longHaulBonus = if (idx == 3 || idx == 1) 5 else 0
            when {
                isSnowOrIce -> CorridorRoadAdvisory(
                    corridorName = name,
                    statusBadge = "Freeze / Snow +${15 + longHaulBonus}m",
                    extraBufferMinutes = 15 + longHaulBonus,
                    detail = "${temp.toInt()}°F · Winter traction & bridge freeze buffer from 19508",
                )
                isHeavyRain -> CorridorRoadAdvisory(
                    corridorName = name,
                    statusBadge = "Wet Corridor +${10 + (longHaulBonus / 2)}m",
                    extraBufferMinutes = 10 + (longHaulBonus / 2),
                    detail = "$precip% precip · Add slower US-422 / 222 merge buffer",
                )
                isFrostRisk -> CorridorRoadAdvisory(
                    corridorName = name,
                    statusBadge = "Morning Frost +5m",
                    extraBufferMinutes = 5,
                    detail = "${temp.toInt()}°F · Quick Kia windshield defrost before leaving Birdsboro",
                )
                else -> CorridorRoadAdvisory(
                    corridorName = name,
                    statusBadge = "Clear · Standard",
                    extraBufferMinutes = 0,
                    detail = "${temp.toInt()}°F · Normal travel time from Birdsboro 19508",
                )
            }
        }
    }
}

// ============================================================================
// 4. SCOUTING SECTION: 2-DEEP YPT PREREQ MESSAGE BUILDER & CAMPOUT PACKING
// ============================================================================

data class YptPrerequisiteDraft(
    val subjectLine: String,
    val messageBody: String,
    val openSlotDates: List<String>,
    val yptComplianceNotice: String,
)

data class CampoutLoadoutTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val gearItems: List<String>,
)

object ScoutingYptMessageAndLoadoutEngine {
    const val SETTINGS_KEY_PACKING = "scoutingPackingChecks_v52"

    val LOADOUT_TEMPLATES = listOf(
        CampoutLoadoutTemplate(
            id = "weekend_tent",
            title = "Weekend Tent Campout",
            subtitle = "Hawk Mountain Troop Weekend Patrol Loadout",
            gearItems = listOf(
                "Class A Field Uniform & Neckerchief",
                "BSA Annual Health & Medical Record (Parts A & B)",
                "Scouts BSA Handbook & Pen in Ziploc",
                "Tent, Ground Cloth & Stakes",
                "Sleeping Bag & Insulated Pad",
                "Headlamp + Spare Batteries",
                "Rain Jacket & Extra Wool Socks",
                "Mess Kit, Mug & Filled Water Bottle",
                "Personal First Aid Kit & Ten Essentials",
            ),
        ),
        CampoutLoadoutTemplate(
            id = "summer_camp",
            title = "Hawk Mountain Summer Camp",
            subtitle = "Full Week Resident Camp + Part C Physical",
            gearItems = listOf(
                "Signed Medical Form Parts A, B & Physician Part C",
                "Class A Uniform + 3 Activity Class B Tees",
                "Signed Blue Cards & Merit Badge Prerequisites",
                "Footlocker / Pack, Sleeping Bag & Mosquito Net",
                "Swim Trunks, Towel & Closed-Toe Water Shoes",
                "Rain Gear, Poncho & Broken-In Hiking Boots",
                "2 Refillable Water Bottles, Sunscreen & Bug Spray",
                "Headlamp, Watch & Camp Chair",
            ),
        ),
        CampoutLoadoutTemplate(
            id = "winter_cabin",
            title = "Winter Cabin / Klondike",
            subtitle = "Cold-Weather Layering & Zero-Cotton Gear",
            gearItems = listOf(
                "Synthetic/Fleece Base Layers (Zero Cotton)",
                "Insulated Winter Coat, Hat & Waterproof Gloves",
                "0°F–20°F Sleeping Bag + Extra Blanket",
                "Insulated Waterproof Boots & 3 Pairs Wool Socks",
                "Class A Uniform & Medical Form Parts A & B",
                "Thermos, Mess Kit & Headlamp",
            ),
        ),
        CampoutLoadoutTemplate(
            id = "court_roundtable",
            title = "Court of Honor / Roundtable",
            subtitle = "Dress Class A, Sash, Blue Cards & Binder",
            gearItems = listOf(
                "Pressed Class A Uniform & Merit Badge Sash",
                "Scoutbook Plus / Advancement Binder & Blue Cards",
                "Signed Rank / Eagle Workbook Signatures",
                "Frontier District Commissioner Notes & QR Pass",
            ),
        ),
    )

    fun upcomingOpenCounselingDates(
        fromDate: LocalDate = LocalDate.now(),
        count: Int = 4,
    ): List<String> {
        val fmt = DateTimeFormatter.ofPattern("EEE MMM d", Locale.US)
        val out = mutableListOf<String>()
        var cursor = fromDate
        var safety = 0
        while (out.size < count && safety < 28) {
            if (WeeklyGuardrails.ruleFor(cursor.dayOfWeek).allowed) {
                out.add(cursor.format(fmt))
            }
            cursor = cursor.plusDays(1)
            safety += 1
        }
        return out
    }

    fun buildTwoDeepPrerequisiteMessage(
        badge: MeritBadgeEntity,
        scoutName: String,
        troopLabel: String,
        parentOrLeaderName: String,
        preferredFormat: String = "In-Person or Virtual",
        fromDate: LocalDate = LocalDate.now(),
    ): YptPrerequisiteDraft {
        val cleanScout = scoutName.trim().ifBlank { "Scout" }
        val cleanParent = parentOrLeaderName.trim().ifBlank { "Parent/Guardian & Unit Leader" }
        val cleanTroop = troopLabel.trim().ifBlank { "Hawk Mountain Council" }
        val openDates = upcomingOpenCounselingDates(fromDate, 4)
        val prereqs = badge.prerequisitesList()

        val subject = "Scouting America ${badge.name} Merit Badge — $cleanScout ($cleanTroop) [Parent/Leader CC'd]"
        val body = buildString {
            appendLine("Hi $cleanScout and $cleanParent,")
            appendLine()
            appendLine("I'm looking forward to working with you on the ${badge.name}${if (badge.isEagle) " (Eagle-Required)" else ""} Merit Badge!")
            appendLine("Per Scouting America Youth Protection two-deep digital communication guidelines, please keep a parent/guardian or unit leader copied on all replies and present for sessions.")
            appendLine()
            appendLine("Before our session, please review these prerequisites & bring your unit-leader signed Blue Card (or Scoutbook Plus readiness):")
            if (prereqs.isEmpty()) {
                appendLine("• Review current ${badge.name} Merit Badge requirements and bring notes/questions.")
            } else {
                prereqs.forEach { pr -> appendLine("• $pr") }
            }
            appendLine()
            appendLine("My next open Merit Badge counseling days ($preferredFormat — Mon / Tue / Sat schedule):")
            openDates.forEach { d -> appendLine("• $d") }
            appendLine()
            appendLine("Let me know which day works best for your family!")
            appendLine()
            appendLine("Yours in Scouting,")
            appendLine("Chad Geist")
            appendLine("Merit Badge Counselor & Frontier District Unit Commissioner")
            appendLine("Hawk Mountain Council · Scouting America")
        }.trim()

        return YptPrerequisiteDraft(
            subjectLine = subject,
            messageBody = body,
            openSlotDates = openDates,
            yptComplianceNotice = "Scouting America YPT 2-Deep Compliant: Addresses Scout + $cleanParent together (no 1-on-1 youth messaging).",
        )
    }

    fun checkKey(loadoutId: String, personKey: String, itemIndex: Int): String =
        "$loadoutId:$personKey:$itemIndex"

    fun parseCheckedKeys(rawPipe: String?): Set<String> =
        if (rawPipe.isNullOrBlank()) emptySet()
        else rawPipe.split("||").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun toggleCheckedKey(rawPipe: String?, key: String): String {
        val current = parseCheckedKeys(rawPipe).toMutableSet()
        if (!current.add(key)) current.remove(key)
        return current.sorted().joinToString("||")
    }

    fun clearLoadout(rawPipe: String?, loadoutId: String): String =
        parseCheckedKeys(rawPipe)
            .filterNot { it.startsWith("$loadoutId:") }
            .sorted()
            .joinToString("||")
}

// ============================================================================
// 5. FAMILY SECTION: LIVE BICYFL SCOREBOARD & PASTE-ANY-SCHEDULE IMPORTER
// ============================================================================

data class BicyflLiveGameState(
    val homeTeam: String = "Birdsboro",
    val awayTeam: String = "Visitor",
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val quarterIdx: Int = 0, // 0=Q1, 1=Q2, 2=Q3, 3=Q4, 4=OT
    val down: Int = 1,
    val yardsToGo: Int = 10,
    val homeTimeouts: Int = 3,
    val awayTimeouts: Int = 3,
    val recentPlays: List<String> = emptyList(),
) {
    fun quarterLabel(): String = listOf("Q1", "Q2", "Q3", "Q4", "OT").getOrElse(quarterIdx) { "Q1" }
    fun downAndDistance(): String = when (down) {
        1 -> "1st & $yardsToGo"
        2 -> "2nd & $yardsToGo"
        3 -> "3rd & $yardsToGo"
        else -> "4th & $yardsToGo"
    }
}

data class ParsedScheduleRow(
    val dateIso: String,
    val title: String,
    val subtag: String,
    val notes: String,
)

object BicyflScoreboardAndSchedulePasteEngine {
    const val SETTINGS_KEY_BICYFL_GAME = "bicyflLiveScoreboard_v52"

    fun encodeGame(state: BicyflLiveGameState): String =
        listOf(
            sanitizePipeToken(state.homeTeam),
            sanitizePipeToken(state.awayTeam),
            state.homeScore.toString(),
            state.awayScore.toString(),
            state.quarterIdx.toString(),
            state.down.toString(),
            state.yardsToGo.toString(),
            state.homeTimeouts.toString(),
            state.awayTimeouts.toString(),
            state.recentPlays.take(8).joinToString("~") { sanitizePipeToken(it).replace("~", "-") },
        ).joinToString("|")

    fun parseGame(raw: String?): BicyflLiveGameState {
        if (raw.isNullOrBlank()) return BicyflLiveGameState()
        val p = raw.split("|")
        if (p.size < 9) return BicyflLiveGameState()
        val plays = p.getOrNull(9)
            ?.split("~")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        return BicyflLiveGameState(
            homeTeam = p[0].ifBlank { "Birdsboro" },
            awayTeam = p[1].ifBlank { "Visitor" },
            homeScore = p[2].toIntOrNull() ?: 0,
            awayScore = p[3].toIntOrNull() ?: 0,
            quarterIdx = (p[4].toIntOrNull() ?: 0).coerceIn(0, 4),
            down = (p[5].toIntOrNull() ?: 1).coerceIn(1, 4),
            yardsToGo = (p[6].toIntOrNull() ?: 10).coerceIn(1, 99),
            homeTimeouts = (p[7].toIntOrNull() ?: 3).coerceIn(0, 3),
            awayTimeouts = (p[8].toIntOrNull() ?: 3).coerceIn(0, 3),
            recentPlays = plays,
        )
    }

    fun applyScore(
        current: BicyflLiveGameState,
        isHome: Boolean,
        points: Int,
        label: String,
    ): BicyflLiveGameState {
        val team = if (isHome) current.homeTeam else current.awayTeam
        val nextHome = if (isHome) (current.homeScore + points).coerceAtLeast(0) else current.homeScore
        val nextAway = if (!isHome) (current.awayScore + points).coerceAtLeast(0) else current.awayScore
        val sign = if (points >= 0) "+$points" else "$points"
        val playEntry = "${current.quarterLabel()} · $team $label ($sign) -> $nextHome-$nextAway"
        return current.copy(
            homeScore = nextHome,
            awayScore = nextAway,
            recentPlays = listOf(playEntry) + current.recentPlays.take(7),
        )
    }

    fun buildPostGameSmsRecap(state: BicyflLiveGameState, dateIso: String = LocalDate.now().toString()): String =
        buildString {
            appendLine("🏈 BICYFL Scoreboard Recap ($dateIso · ${state.quarterLabel()})")
            appendLine("${state.homeTeam}: ${state.homeScore}  |  ${state.awayTeam}: ${state.awayScore}")
            appendLine("Timeouts Left: ${state.homeTeam} ${state.homeTimeouts} · ${state.awayTeam} ${state.awayTimeouts}")
            if (state.recentPlays.isNotEmpty()) {
                appendLine("Scoring Log:")
                state.recentPlays.take(5).reversed().forEach { appendLine("• $it") }
            }
        }.trim()

    private val isoDateRegex = Regex("""\b(20\d{2})-(\d{1,2})-(\d{1,2})\b""")
    private val slashDateRegex = Regex("""\b(\d{1,2})/(\d{1,2})(?:/(20\d{2}|\d{2}))?\b""")
    private val monthNameRegex = Regex(
        """\b(Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\.?\s+(\d{1,2})(?:,?\s*(20\d{2}))?\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun monthNumber(token: String): Int = when (token.take(3).lowercase(Locale.US)) {
        "jan" -> 1
        "feb" -> 2
        "mar" -> 3
        "apr" -> 4
        "may" -> 5
        "jun" -> 6
        "jul" -> 7
        "aug" -> 8
        "sep" -> 9
        "oct" -> 10
        "nov" -> 11
        "dec" -> 12
        else -> 1
    }

    /**
     * Parses raw pasted TeamSnap / GroupMe / coaching emails / band schedules into dated lane items.
     */
    fun parsePastedSchedule(
        rawText: String,
        defaultSubtag: String,
        referenceYear: Int = LocalDate.now().year,
    ): List<ParsedScheduleRow> {
        if (rawText.isBlank()) return emptyList()
        val out = mutableListOf<ParsedScheduleRow>()

        for (rawLine in rawText.lines()) {
            val cleaned = rawLine.trim().removePrefix("•").removePrefix("-").removePrefix("*").trim()
            if (cleaned.length < 4) continue

            var matchedIso: String? = null
            var remainder = cleaned

            val isoMatch = isoDateRegex.find(cleaned)
            if (isoMatch != null) {
                val y = isoMatch.groupValues[1].toIntOrNull() ?: referenceYear
                val m = isoMatch.groupValues[2].toIntOrNull() ?: 1
                val d = isoMatch.groupValues[3].toIntOrNull() ?: 1
                matchedIso = runCatching { LocalDate.of(y, m, d).toString() }.getOrNull()
                remainder = cleaned.removeRange(isoMatch.range).trim()
            }

            if (matchedIso == null) {
                val slashMatch = slashDateRegex.find(cleaned)
                if (slashMatch != null) {
                    val m = slashMatch.groupValues[1].toIntOrNull() ?: 0
                    val d = slashMatch.groupValues[2].toIntOrNull() ?: 0
                    val rawY = slashMatch.groupValues[3]
                    val y = when {
                        rawY.length == 4 -> rawY.toIntOrNull() ?: referenceYear
                        rawY.length == 2 -> 2000 + (rawY.toIntOrNull() ?: (referenceYear % 100))
                        else -> referenceYear
                    }
                    if (m in 1..12 && d in 1..31) {
                        matchedIso = runCatching { LocalDate.of(y, m, d).toString() }.getOrNull()
                        remainder = cleaned.removeRange(slashMatch.range).trim()
                    }
                }
            }

            if (matchedIso == null) {
                val monthMatch = monthNameRegex.find(cleaned)
                if (monthMatch != null) {
                    val m = monthNumber(monthMatch.groupValues[1])
                    val d = monthMatch.groupValues[2].toIntOrNull() ?: 1
                    val y = monthMatch.groupValues[3].toIntOrNull() ?: referenceYear
                    matchedIso = runCatching { LocalDate.of(y, m, d).toString() }.getOrNull()
                    remainder = cleaned.removeRange(monthMatch.range).trim()
                }
            }

            val dateIso = matchedIso ?: continue
            val strippedTitle = remainder
                .replace(Regex("""^(Mon|Tue|Tues|Wed|Thu|Thur|Thurs|Fri|Sat|Sun)[a-z]*[.,:;\-\s]*""", RegexOption.IGNORE_CASE), "")
                .trim(' ', '-', '–', '—', ':', ',', '|')
                .ifBlank { "$defaultSubtag Event" }

            out.add(
                ParsedScheduleRow(
                    dateIso = dateIso,
                    title = strippedTitle,
                    subtag = defaultSubtag.ifBlank { "Schedule" },
                    notes = "Imported via Paste-Schedule",
                )
            )
        }

        return out.distinctBy { "${it.dateIso}|${it.title.lowercase(Locale.US)}" }
    }
}
