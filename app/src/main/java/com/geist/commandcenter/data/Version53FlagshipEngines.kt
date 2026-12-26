package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

// ============================================================================
// VERSION 5.3.0 (WAVE 1) FLAGSHIP ENGINES — 100% PURE KOTLIN · SECTION-ISOLATED
// 1. ProviderTrayPreferencesEngine       (Work -> Per-Clinic Provider Tray & Rooming)
// 2. BusyNightDinnerAndGroceryEngine     (Family -> Busy-Night Dinner & Shared Grocery)
// 3. PaVehicleComplianceAndPaceEngine    (Driving -> PA Inspection/Reg & Milestone Pace)
// 4. BoardOfReviewAndEagleRefsEngine     (Scouting Kids -> BOR Coach & Eagle References)
// 5. FrontierUnitVisitAndRoundtableEngine(Scouting Frontier -> Unit Rotation & Agenda)
// 6. JournalRollupAndDynastyBoardEngine  (Journal & Downtime -> Win Rollup & CFB/Madden)
// ============================================================================

private fun cleanV53Token(raw: String): String =
    raw.replace("|", "/").replace(";;", ";").replace("\n", " ").replace("\r", " ").trim()

// ============================================================================
// 1. WORK SECTION: PER-CLINIC PROVIDER TRAY & ROOMING PREFERENCES (ZERO-PHI)
// ============================================================================

data class ProviderTrayPreference(
    val id: String,
    val clinicId: String,
    val providerName: String,
    val gloveSize: String,
    val traySetupNotes: String,
    val cryoAndPathologyNotes: String,
    val roomingFlowNotes: String,
)

object ProviderTrayPreferencesEngine {
    const val SETTINGS_KEY = "v53ProviderTrayPrefs"

    val TRAY_PRESETS: List<Pair<String, String>> = listOf(
        "Shave Biopsy" to "Dermablade / #15 blade, 1% lidocaine w/ epi (30g), aluminum chloride, sterile Q-tips, petrolatum + bandage",
        "Punch Biopsy" to "3mm/4mm punch, 1% lidocaine w/ epi, iris scissors, Adson pickups, 4-0/5-0 nylon + needle driver",
        "Standard Excision" to "Sterile drape, #15 blade, undermining scissors, electrocautery/hyfrecator ready, deep absorbable + top nylon",
        "Full-Body & Cryo" to "Paper gown ready, dermatoscope wiped, LN2 cryo canister topped off, biopsy tray on standby",
    )

    fun parseAll(raw: String?): List<ProviderTrayPreference> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 7) return@mapNotNull null
            if (p[2].isBlank()) return@mapNotNull null
            ProviderTrayPreference(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                clinicId = p[1].ifBlank { "exeter" },
                providerName = p[2],
                gloveSize = p[3].ifBlank { "7.0 / Med" },
                traySetupNotes = p[4],
                cryoAndPathologyNotes = p[5],
                roomingFlowNotes = p[6],
            )
        }
    }

    fun encodeAll(items: List<ProviderTrayPreference>): String =
        items.joinToString(";;") { item ->
            listOf(
                cleanV53Token(item.id),
                cleanV53Token(item.clinicId),
                cleanV53Token(item.providerName),
                cleanV53Token(item.gloveSize),
                cleanV53Token(item.traySetupNotes),
                cleanV53Token(item.cryoAndPathologyNotes),
                cleanV53Token(item.roomingFlowNotes),
            ).joinToString("|")
        }
}

// ============================================================================
// 2. FAMILY SECTION: BUSY-NIGHT DINNER & SHARED GROCERY RUN BOARD
// ============================================================================

data class DinnerNightPlan(
    val dateIso: String,
    val dayShort: String,
    val isBusyNight: Boolean,
    val busyReason: String,
    val recommendedStyle: String,
    val plannedMeal: String,
)

data class SharedGroceryItem(
    val id: String,
    val title: String,
    val category: String, // Produce & Meat | Crockpot & Pantry | Kids & Lunches | Household
    val storeTag: String, // Giant | Redner's | Weis | Target | Any
    val completed: Boolean,
)

object BusyNightDinnerAndGroceryEngine {
    const val SETTINGS_KEY_DINNERS = "v53WeeklyDinnerPlan"
    const val SETTINGS_KEY_GROCERIES = "v53SharedGroceryList"

    val GROCERY_CATEGORIES = listOf(
        "Produce & Meat",
        "Crockpot & Pantry",
        "Kids & Lunches",
        "Household",
    )

    val STORE_OPTIONS = listOf("Giant", "Redner's", "Weis", "Walmart", "Target")

    fun parseMealMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = linkedMapOf<String, String>()
        raw.split(";;").forEach { row ->
            val p = row.split("|")
            if (p.size >= 2 && p[0].isNotBlank() && p[1].isNotBlank()) {
                out[p[0].trim()] = p[1].trim()
            }
        }
        return out
    }

    fun encodeMealMap(map: Map<String, String>): String =
        map.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .sortedBy { it.key }
            .joinToString(";;") { (dateIso, meal) ->
                "${cleanV53Token(dateIso)}|${cleanV53Token(meal)}"
            }

    fun parseGroceries(raw: String?): List<SharedGroceryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 5 || p[1].isBlank()) return@mapNotNull null
            SharedGroceryItem(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                title = p[1],
                category = p[2].ifBlank { "Produce & Meat" },
                storeTag = p[3].ifBlank { "Giant" },
                completed = p[4] == "1" || p[4].equals("true", ignoreCase = true),
            )
        }
    }

    fun encodeGroceries(items: List<SharedGroceryItem>): String =
        items.joinToString(";;") { g ->
            listOf(
                cleanV53Token(g.id),
                cleanV53Token(g.title),
                cleanV53Token(g.category),
                cleanV53Token(g.storeTag),
                if (g.completed) "1" else "0",
            ).joinToString("|")
        }

    fun buildWeekDinnerBoard(
        mondayDate: LocalDate,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        familyItems: List<FamilyItemEntity>,
        savedMeals: Map<String, String>,
    ): List<DinnerNightPlan> {
        val clinicMap = clinics.associateBy { it.id }
        val shiftByDate = shifts.associateBy { it.dateIso }

        return (0L..6L).map { offset ->
            val d = mondayDate.plusDays(offset)
            val iso = d.toString()
            val dowShort = d.dayOfWeek.name.take(3).lowercase(Locale.US)
                .replaceFirstChar { it.titlecase(Locale.US) }
            val shift = shiftByDate[iso]
            val clinic = shift?.let { clinicMap[it.clinicId] }
            val dayFam = familyItems.filter { !it.completed && it.dueDateIso == iso }

            val reasons = mutableListOf<String>()
            if (d.dayOfWeek == DayOfWeek.WEDNESDAY) reasons.add("Frontier Roundtable")
            if (d.dayOfWeek == DayOfWeek.THURSDAY) reasons.add("Scouts Night")
            if (shift != null && (shift.roundTripMiles >= 60.0 || shift.endTime >= "17:00")) {
                reasons.add("Long Float (${clinic?.name ?: shift.clinicId})")
            }
            if (dayFam.isNotEmpty()) {
                reasons.add(dayFam.take(2).joinToString(" + ") { it.title })
            }

            val isBusy = reasons.isNotEmpty()
            val recStyle = when {
                d.dayOfWeek == DayOfWeek.FRIDAY -> "Rest Night / Pizza or Easy Favorite"
                d.dayOfWeek == DayOfWeek.SUNDAY -> "Sunday Family Dinner"
                isBusy -> "⚡ Crockpot / 20-Min Quick Meal"
                else -> "🏡 Home Cook Night"
            }

            DinnerNightPlan(
                dateIso = iso,
                dayShort = dowShort,
                isBusyNight = isBusy,
                busyReason = reasons.joinToString(" · ").ifBlank { "Open evening in Birdsboro" },
                recommendedStyle = recStyle,
                plannedMeal = savedMeals[iso].orEmpty(),
            )
        }
    }
}

// ============================================================================
// 3. DRIVING SECTION: PA STATE INSPECTION / REG RADAR & SERVICE PACE PREDICTOR
// ============================================================================

data class KiaComplianceConfig(
    val vehicleId: String,
    val inspectionDueYm: String, // YYYY-MM (e.g. 2027-10 for 10/2027)
    val registrationDueYm: String, // YYYY-MM (e.g. 2027-09)
    val estimatedWeeklyMiles: Int,
    val regValidFromIso: String = "", // e.g. 2026-10-09
    val regExpiresIso: String = "", // e.g. 2027-09-30
    val insuranceCarrierCycle: String = "", // e.g. State Farm (Monthly)
    val insuranceEffectiveIso: String = "", // e.g. 2026-08-28
    val insuranceSixMonthExpiresIso: String = "", // e.g. 2027-02-28
    val nextGreaseOilDueDateIso: String = "", // Optional explicit sticker due date (YYYY-MM-DD)
)

data class KiaPacePrediction(
    val vehicleId: String,
    val vehicleName: String,
    val currentOdometer: Int,
    val weeklyMilesPace: Int,
    val inspectionDueYm: String,
    val inspectionMonthsLeft: Long,
    val inspectionStatusBadge: String,
    val registrationDueYm: String,
    val registrationMonthsLeft: Long,
    val regValidFromIso: String,
    val regExpiresIso: String,
    val registrationWindowLabel: String,
    val insuranceCarrierCycle: String,
    val insuranceEffectiveIso: String,
    val insuranceSixMonthExpiresIso: String,
    val insuranceSixMonthDaysLeft: Long?,
    val insuranceSummaryLine: String,
    val nextGreaseOilDueOdometer: Int,
    val nextGreaseOilCustomDateIso: String,
    val oilMilesRemaining: Int,
    val oilProjectedDateIso: String,
    val tireMilesRemaining: Int,
    val tireProjectedDateIso: String,
    val nextMajorMilestoneMiles: Int,
    val majorMilestoneProjectedDateIso: String,
)

object PaVehicleComplianceAndPaceEngine {
    const val SETTINGS_KEY = "v53PaKiaCompliance"
    private val MAJOR_MILESTONES = listOf(30_000, 60_000, 75_000, 90_000, 100_000, 120_000, 150_000, 180_000, 200_000)

    fun defaultConfigForKia2023(weeklyMiles: Int = 310): KiaComplianceConfig =
        KiaComplianceConfig(
            vehicleId = "kia-2023",
            inspectionDueYm = "2027-10",
            registrationDueYm = "2027-09",
            estimatedWeeklyMiles = weeklyMiles,
            regValidFromIso = "2026-10-09",
            regExpiresIso = "2027-09-30",
            insuranceCarrierCycle = "State Farm (Monthly)",
            insuranceEffectiveIso = "2026-08-28",
            insuranceSixMonthExpiresIso = "2027-02-28",
            nextGreaseOilDueDateIso = "",
        )

    fun parseConfigs(raw: String?): Map<String, KiaComplianceConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = linkedMapOf<String, KiaComplianceConfig>()
        raw.split(";;").forEach { row ->
            val p = row.split("|")
            if (p.size >= 4 && p[0].isNotBlank()) {
                val vid = p[0]
                val is2023 = vid == "kia-2023"
                out[vid] = KiaComplianceConfig(
                    vehicleId = vid,
                    inspectionDueYm = p[1].ifBlank { if (is2023) "2027-10" else "" },
                    registrationDueYm = p[2].ifBlank { if (is2023) "2027-09" else "" },
                    estimatedWeeklyMiles = (p[3].toIntOrNull() ?: if (is2023) 310 else 140).coerceIn(25, 2500),
                    regValidFromIso = p.getOrNull(4)?.takeIf { it.isNotBlank() } ?: if (is2023) "2026-10-09" else "",
                    regExpiresIso = p.getOrNull(5)?.takeIf { it.isNotBlank() } ?: if (is2023) "2027-09-30" else "",
                    insuranceCarrierCycle = p.getOrNull(6)?.takeIf { it.isNotBlank() } ?: if (is2023) "State Farm (Monthly)" else "",
                    insuranceEffectiveIso = p.getOrNull(7)?.takeIf { it.isNotBlank() } ?: if (is2023) "2026-08-28" else "",
                    insuranceSixMonthExpiresIso = p.getOrNull(8)?.takeIf { it.isNotBlank() } ?: if (is2023) "2027-02-28" else "",
                    nextGreaseOilDueDateIso = p.getOrNull(9).orEmpty().trim(),
                )
            }
        }
        return out
    }

    fun encodeConfigs(configs: Map<String, KiaComplianceConfig>): String =
        configs.values.joinToString(";;") { c ->
            listOf(
                cleanV53Token(c.vehicleId),
                cleanV53Token(c.inspectionDueYm),
                cleanV53Token(c.registrationDueYm),
                c.estimatedWeeklyMiles.toString(),
                cleanV53Token(c.regValidFromIso),
                cleanV53Token(c.regExpiresIso),
                cleanV53Token(c.insuranceCarrierCycle),
                cleanV53Token(c.insuranceEffectiveIso),
                cleanV53Token(c.insuranceSixMonthExpiresIso),
                cleanV53Token(c.nextGreaseOilDueDateIso),
            ).joinToString("|")
        }

    fun computeMeasuredWeeklyMiles(
        vehicleId: String,
        shifts: List<ShiftEntity>,
        referenceDate: LocalDate = LocalDate.now(),
        fallbackWeeklyMiles: Int = if (vehicleId.contains("2016")) 140 else 310,
    ): Int {
        val windowStart = referenceDate.minusDays(27).toString()
        val todayIso = referenceDate.toString()
        val miles28d = shifts
            .filter { it.vehicleId == vehicleId && it.dateIso in windowStart..todayIso }
            .sumOf { it.roundTripMiles }
        return if (miles28d >= 40.0) {
            ceil(miles28d / 4.0).toInt().coerceIn(40, 2500)
        } else {
            fallbackWeeklyMiles
        }
    }

    fun predictForVehicle(
        vehicle: VehicleEntity,
        config: KiaComplianceConfig?,
        shifts: List<ShiftEntity>,
        today: LocalDate = LocalDate.now(),
    ): KiaPacePrediction {
        val is2023 = vehicle.id == "kia-2023"
        val currentYm = YearMonth.from(today)
        val fallbackInspStr = if (is2023) "2027-10" else currentYm.plusMonths(4).toString()
        val defaultInspYm = runCatching {
            YearMonth.parse(vehicle.inspectionDue.take(7).ifBlank { fallbackInspStr })
        }.getOrElse { YearMonth.parse(fallbackInspStr) }

        val inspYmStr = config?.inspectionDueYm?.takeIf { it.matches(Regex("""20\d{2}-\d{2}""")) }
            ?: defaultInspYm.toString()

        val regValidFrom = config?.regValidFromIso?.takeIf { it.isNotBlank() }
            ?: if (is2023) "2026-10-09" else ""
        val regExpires = config?.regExpiresIso?.takeIf { it.isNotBlank() }
            ?: if (is2023) "2027-09-30" else ""

        val derivedRegYmFromExpires = regExpires.take(7).takeIf { it.matches(Regex("""20\d{2}-\d{2}""")) }
        val regYmStr = config?.registrationDueYm?.takeIf { it.matches(Regex("""20\d{2}-\d{2}""")) }
            ?: derivedRegYmFromExpires
            ?: if (is2023) "2027-09" else defaultInspYm.plusMonths(2).toString()

        val inspYm = runCatching { YearMonth.parse(inspYmStr) }.getOrElse { defaultInspYm }
        val regYm = runCatching { YearMonth.parse(regYmStr) }.getOrElse { defaultInspYm }

        val inspMonthsLeft = ChronoUnit.MONTHS.between(currentYm, inspYm)
        val regMonthsLeft = ChronoUnit.MONTHS.between(currentYm, regYm)

        val inspBadge = when {
            inspMonthsLeft < 0 -> "OVERDUE ($inspYmStr)"
            inspMonthsLeft == 0L -> "DUE THIS MONTH"
            inspMonthsLeft == 1L -> "Due Next Month"
            else -> "In ${inspMonthsLeft} mo ($inspYmStr)"
        }

        val regWindowLabel = when {
            regValidFrom.isNotBlank() && regExpires.isNotBlank() ->
                "Valid $regValidFrom → $regExpires"
            regExpires.isNotBlank() ->
                "Expires $regExpires"
            else ->
                regYmStr
        }

        val insCarrier = config?.insuranceCarrierCycle?.takeIf { it.isNotBlank() }
            ?: if (is2023) "State Farm (Monthly)" else "State Farm"
        val insEff = config?.insuranceEffectiveIso?.takeIf { it.isNotBlank() }
            ?: if (is2023) "2026-08-28" else ""
        val insExp = config?.insuranceSixMonthExpiresIso?.takeIf { it.isNotBlank() }
            ?: if (is2023) "2027-02-28" else ""
        val insDaysLeft = runCatching {
            if (insExp.isNotBlank()) ChronoUnit.DAYS.between(today, LocalDate.parse(insExp)) else null
        }.getOrNull()
        val insSummary = buildString {
            append(insCarrier)
            if (insEff.isNotBlank() && insExp.isNotBlank()) {
                append(" · 6-Mo Term $insEff → $insExp")
                if (insDaysLeft != null) {
                    append(if (insDaysLeft >= 0) " (${insDaysLeft}d left)" else " (Term ended)")
                }
            } else if (insExp.isNotBlank()) {
                append(" · 6-Mo Expires $insExp")
            }
        }

        val weeklyPace = config?.estimatedWeeklyMiles
            ?: computeMeasuredWeeklyMiles(vehicle.id, shifts, today)
        val safePace = weeklyPace.coerceAtLeast(25)

        fun projectDateForMilesRemaining(remMiles: Int): String {
            if (remMiles <= 0) return today.toString()
            val days = ceil((remMiles.toDouble() / safePace.toDouble()) * 7.0).toLong()
            return today.plusDays(days).toString()
        }

        val nextOilDueOdo = vehicle.lastOilOdometer + vehicle.oilIntervalMiles
        val oilRem = nextOilDueOdo - vehicle.odometer
        val customOilDate = config?.nextGreaseOilDueDateIso.orEmpty().trim()
        val effectiveOilDate = customOilDate.ifBlank { projectDateForMilesRemaining(oilRem) }

        val tireRem = (vehicle.lastTireOdometer + vehicle.tireIntervalMiles) - vehicle.odometer
        val nextMajor = MAJOR_MILESTONES.firstOrNull { it > vehicle.odometer }
            ?: (((vehicle.odometer / 30_000) + 1) * 30_000)
        val majorRem = (nextMajor - vehicle.odometer).coerceAtLeast(0)

        return KiaPacePrediction(
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            currentOdometer = vehicle.odometer,
            weeklyMilesPace = safePace,
            inspectionDueYm = inspYmStr,
            inspectionMonthsLeft = inspMonthsLeft,
            inspectionStatusBadge = inspBadge,
            registrationDueYm = regYmStr,
            registrationMonthsLeft = regMonthsLeft,
            regValidFromIso = regValidFrom,
            regExpiresIso = regExpires,
            registrationWindowLabel = regWindowLabel,
            insuranceCarrierCycle = insCarrier,
            insuranceEffectiveIso = insEff,
            insuranceSixMonthExpiresIso = insExp,
            insuranceSixMonthDaysLeft = insDaysLeft,
            insuranceSummaryLine = insSummary,
            nextGreaseOilDueOdometer = nextOilDueOdo,
            nextGreaseOilCustomDateIso = customOilDate,
            oilMilesRemaining = oilRem,
            oilProjectedDateIso = effectiveOilDate,
            tireMilesRemaining = tireRem,
            tireProjectedDateIso = projectDateForMilesRemaining(tireRem),
            nextMajorMilestoneMiles = nextMajor,
            majorMilestoneProjectedDateIso = projectDateForMilesRemaining(majorRem),
        )
    }
}

// ============================================================================
// 4. SCOUTING (KIDS): BOARD OF REVIEW COACH & EAGLE REFERENCE LETTER TRACKER
// ============================================================================

data class BorPracticeQuestion(
    val id: String,
    val rankTier: String, // trail_first_class | star_life | eagle
    val question: String,
    val coachingTip: String,
)

data class EagleReferenceSlot(
    val slotKey: String,
    val categoryLabel: String,
    val contactName: String = "",
    val status: String = "Not Requested", // Not Requested | Requested | Submitted
    val updatedDateIso: String = "",
)

object BoardOfReviewAndEagleRefsEngine {
    const val SETTINGS_KEY_BOR_DONE = "v53BorMasteredPipe"
    const val SETTINGS_KEY_EAGLE_REFS = "v53EagleRefsLedger"

    val REFERENCE_SLOTS = listOf(
        "parents" to "1. Parents / Guardians",
        "religious" to "2. Religious / Spiritual",
        "educational" to "3. Educational (Teacher / Band / Coach)",
        "employer" to "4. Employer (or Extra Mentor if unemp.)",
        "other1" to "5. Community / Scouting Reference #1",
        "other2" to "6. Community / Scouting Reference #2",
    )

    val PRACTICE_DECK: List<BorPracticeQuestion> = listOf(
        BorPracticeQuestion(
            id = "fc_1",
            rankTier = "trail_first_class",
            question = "Which point of the Scout Law means the most to you right now at school or on your sports teams?",
            coachingTip = "Pick one specific real-life example (baseball/football teammate, helping at home, or troop campout).",
        ),
        BorPracticeQuestion(
            id = "fc_2",
            rankTier = "trail_first_class",
            question = "Tell us about your favorite campout or outdoor skill you've learned on the Trail to First Class.",
            coachingTip = "Mention what went well, a challenge (weather, cooking, knots, first aid), and how your patrol worked together.",
        ),
        BorPracticeQuestion(
            id = "fc_3",
            rankTier = "trail_first_class",
            question = "What does 'Be Prepared' look like before a troop hike or campout?",
            coachingTip = "Connect Ten Essentials, checking weather, and packing gear the night before.",
        ),
        BorPracticeQuestion(
            id = "fc_4",
            rankTier = "trail_first_class",
            question = "How have you helped a younger or newer Scout in your patrol recently?",
            coachingTip = "EDGE method in action: Explain, Demonstrate, Guide, Enable.",
        ),
        BorPracticeQuestion(
            id = "sl_1",
            rankTier = "star_life",
            question = "What did you learn about leadership from your Position of Responsibility since earning Star?",
            coachingTip = "Share a moment where leading peers wasn't easy and how servant leadership helped solve it.",
        ),
        BorPracticeQuestion(
            id = "sl_2",
            rankTier = "star_life",
            question = "Which Eagle-required Merit Badge has stretched you the most so far, and why?",
            coachingTip = "Highlight real habits changed (Personal Fitness, Family Life, First Aid, Communication, etc.).",
        ),
        BorPracticeQuestion(
            id = "eg_1",
            rankTier = "eagle",
            question = "How did you demonstrate leadership of others during your Eagle Scout Service Project when plans had to adapt?",
            coachingTip = "Focus on how you directed volunteers, ensured safety, and communicated with the beneficiary.",
        ),
        BorPracticeQuestion(
            id = "eg_2",
            rankTier = "eagle",
            question = "How will you carry the Scout Oath and Law into adulthood after turning 18?",
            coachingTip = "Connect Scouting values to future career goals, community service, and mentoring younger youth.",
        ),
    )

    fun questionsForScout(scoutKey: String): List<BorPracticeQuestion> =
        if (scoutKey == "chase") {
            PRACTICE_DECK.filter { it.rankTier == "trail_first_class" || it.rankTier == "star_life" }
        } else {
            PRACTICE_DECK.filter { it.rankTier == "star_life" || it.rankTier == "eagle" }
        }

    fun parseRefs(raw: String?): List<EagleReferenceSlot> {
        val byKey = linkedMapOf<String, EagleReferenceSlot>()
        if (!raw.isNullOrBlank()) {
            raw.split(";;").forEach { row ->
                val p = row.split("|")
                if (p.size >= 5) {
                    byKey[p[0]] = EagleReferenceSlot(
                        slotKey = p[0],
                        categoryLabel = p[1],
                        contactName = p[2],
                        status = p[3].ifBlank { "Not Requested" },
                        updatedDateIso = p[4],
                    )
                }
            }
        }
        return REFERENCE_SLOTS.map { (key, label) ->
            byKey[key]?.copy(categoryLabel = label)
                ?: EagleReferenceSlot(slotKey = key, categoryLabel = label)
        }
    }

    fun encodeRefs(slots: List<EagleReferenceSlot>): String =
        slots.joinToString(";;") { s ->
            listOf(
                cleanV53Token(s.slotKey),
                cleanV53Token(s.categoryLabel),
                cleanV53Token(s.contactName),
                cleanV53Token(s.status),
                cleanV53Token(s.updatedDateIso),
            ).joinToString("|")
        }

    fun nextRefStatus(current: String): String = when (current) {
        "Not Requested" -> "Requested"
        "Requested" -> "Submitted"
        else -> "Not Requested"
    }
}

// ============================================================================
// 5. SCOUTING (FRONTIER): UNIT-VISIT ROTATION & ROUNDTABLE TALKING-POINTS PAD
// ============================================================================

data class AssignedFrontierUnit(
    val id: String,
    val unitName: String, // e.g. "Troop 595" / "Pack 543"
    val meetingSchedule: String, // e.g. "Mondays 7:00 PM"
    val location: String,
    val key3Contact: String,
)

data class UnitVisitHealthRow(
    val unit: AssignedFrontierUnit,
    val lastVisitDateIso: String,
    val daysSinceVisit: Int,
    val isOverdue: Boolean,
)

object FrontierUnitVisitAndRoundtableEngine {
    const val SETTINGS_KEY_UNITS = "v53FrontierUnitsRoster"
    const val SETTINGS_KEY_ROUNDTABLE_PAD = "v53RoundtableAgendaPad"

    fun parseUnits(raw: String?): List<AssignedFrontierUnit> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 5 || p[1].isBlank()) return@mapNotNull null
            AssignedFrontierUnit(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                unitName = p[1],
                meetingSchedule = p[2],
                location = p[3],
                key3Contact = p[4],
            )
        }
    }

    fun encodeUnits(units: List<AssignedFrontierUnit>): String =
        units.joinToString(";;") { u ->
            listOf(
                cleanV53Token(u.id),
                cleanV53Token(u.unitName),
                cleanV53Token(u.meetingSchedule),
                cleanV53Token(u.location),
                cleanV53Token(u.key3Contact),
            ).joinToString("|")
        }

    fun evaluateVisitRotation(
        units: List<AssignedFrontierUnit>,
        logs: List<CommissionerLogEntity>,
        today: LocalDate = LocalDate.now(),
    ): List<UnitVisitHealthRow> {
        return units.map { unit ->
            val matching = logs
                .filter { it.unitName.equals(unit.unitName, ignoreCase = true) || it.unitName.contains(unit.unitName, ignoreCase = true) }
                .maxByOrNull { it.contactDateIso }
            val lastIso = matching?.contactDateIso.orEmpty()
            val days = if (lastIso.isNotBlank()) {
                runCatching { ChronoUnit.DAYS.between(LocalDate.parse(lastIso), today).toInt().coerceAtLeast(0) }
                    .getOrDefault(999)
            } else {
                999
            }
            UnitVisitHealthRow(
                unit = unit,
                lastVisitDateIso = lastIso,
                daysSinceVisit = days,
                isOverdue = days > 30,
            )
        }.sortedByDescending { it.daysSinceVisit }
    }
}

// ============================================================================
// 6. JOURNAL & DOWNTIME: WEEKLY WIN/GRATITUDE ROLLUP & CFB 26 / MADDEN 26 BOARD
// ============================================================================

data class WeeklyAnchorDigest(
    val entriesThisWeek: Int,
    val gratitudes: List<String>,
    val winsAndHighlights: List<String>,
)

data class DynastyProspectTarget(
    val id: String,
    val gameKey: String, // cfb26 | madden26
    val prospectName: String,
    val position: String,
    val tierOrRound: String, // e.g. "5★ PA" or "Rd 1 / FA Cap"
    val status: String, // Offered | Top 3 | Committed | Scouted | Drafted
)

object JournalRollupAndDynastyBoardEngine {
    const val SETTINGS_KEY_DYNASTY_BOARD = "v53DynastyRecruitingDraftBoard"

    fun buildWeeklyDigest(
        entries: List<JournalEntryEntity>,
        today: LocalDate = LocalDate.now(),
    ): WeeklyAnchorDigest {
        val windowStart = today.minusDays(6).toString()
        val todayIso = today.toString()
        val recent = entries
            .filter { it.entryDateIso in windowStart..todayIso }
            .sortedByDescending { it.entryDateIso }

        val gratitudes = mutableListOf<String>()
        val wins = mutableListOf<String>()

        recent.forEach { e ->
            if (e.mode == "morning") {
                if (e.prompt1.isNotBlank()) gratitudes.add("${e.entryDateIso.takeLast(5)}: ${e.prompt1.trim()}")
                if (e.prompt5.isNotBlank()) wins.add("${e.entryDateIso.takeLast(5)} (Looking forward): ${e.prompt5.trim()}")
            } else {
                if (e.prompt1.isNotBlank()) wins.add("${e.entryDateIso.takeLast(5)} (Win): ${e.prompt1.trim()}")
                if (e.prompt4.isNotBlank()) gratitudes.add("${e.entryDateIso.takeLast(5)}: ${e.prompt4.trim()}")
            }
        }

        return WeeklyAnchorDigest(
            entriesThisWeek = recent.size,
            gratitudes = gratitudes.distinct().take(5),
            winsAndHighlights = wins.distinct().take(5),
        )
    }

    fun parseTargets(raw: String?): List<DynastyProspectTarget> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 6 || p[2].isBlank()) return@mapNotNull null
            DynastyProspectTarget(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                gameKey = p[1].ifBlank { "cfb26" },
                prospectName = p[2],
                position = p[3].ifBlank { "QB" },
                tierOrRound = p[4],
                status = p[5].ifBlank { "Offered" },
            )
        }
    }

    fun encodeTargets(items: List<DynastyProspectTarget>): String =
        items.joinToString(";;") { t ->
            listOf(
                cleanV53Token(t.id),
                cleanV53Token(t.gameKey),
                cleanV53Token(t.prospectName),
                cleanV53Token(t.position),
                cleanV53Token(t.tierOrRound),
                cleanV53Token(t.status),
            ).joinToString("|")
        }

    fun cycleTargetStatus(gameKey: String, current: String): String {
        val list = if (gameKey == "madden26") {
            listOf("Scouted", "Trade/FA Target", "Drafted / Signed")
        } else {
            listOf("Offered", "Top 3 / Visit", "Committed")
        }
        val idx = list.indexOf(current)
        return list[(idx + 1) % list.size]
    }
}
