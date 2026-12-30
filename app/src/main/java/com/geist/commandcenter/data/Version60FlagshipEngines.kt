package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — WAVE 8 (v6.0.0 MILESTONE RELEASE):
//   1. [Work -> Shifts Planners] ShiftSwapAndFloatCoverageEngine
//      (Shift swaps, trade-backs, float coverage pay/mileage @ $21.96/hr +
//       $0.76/mi [-6.9 mi RT, $0 local clinics] & non-PHI Clinic Lead contacts)
//   2. [Work -> Clock & Shifts]  ZeroPhiMohsAndSurgicalStageEngine
//      (100% Zero-PHI Mohs layer stages, closures, excisions & autoclave par)
//   3. [Scouting -> Outdoor/HMSR] HmsrSummerCampWeekPlannerEngine
//      (Hawk Mountain Scout Reservation week planner: Chad/Aubree/Chase swim
//       checks, daily MB blocks, Trading Post budget & Kittatinny #5 Call-Out)
//   4. [Scouting -> 18 Badges]   BadgeCounselorGrabAndGoKitEngine
//      (Per-badge physical demonstration & teaching tote checklist for all 18 MBs)
//   5. [Driving -> GPS & Stops]  WinterCorridorAdvisoryAndBufferEngine
//      (PennDOT corridor condition buffer + live adjusted Leave-By, Wake & Bedtime)
//   6. [Family -> Sports & Home] MarchingBandAndFamilySizeVaultEngine
//      (Aubree Marching Band uniform/competition hub + Family Size & Gift Vault)
// ============================================================================

private fun roundTenthV60(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun roundCentsV60(v: Double): Double = (v * 100.0).roundToInt() / 100.0

private fun parseBoolV60(rawObj: String, field: String, defaultVal: Boolean): Boolean {
    val hit = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(rawObj)?.groupValues?.get(1)
    return when (hit) {
        "true" -> true
        "false" -> false
        else -> defaultVal
    }
}

private fun extractArraySliceV60(rawJson: String, field: String): String {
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

private val fmt24V60: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val fmt12V60: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

// ============================================================================
// 1. SHIFT SWAP, FLOAT COVERAGE & CLINIC LEAD DIRECTORY ENGINE
// ============================================================================

data class ShiftSwapEntry(
    val id: String,
    val dateIso: String,
    val clinicId: String,
    val clinicName: String,
    val coworkerName: String,
    val coverageKind: String,                    // EXTRA_FLOAT | SWAP_COVERED | SWAP_OWED
    val shiftHours: Double = 8.0,
    val isOvertime: Boolean = false,
    val tradeSettled: Boolean = false,
    val notes: String = "",
)

data class ClinicLeadContactEntry(
    val clinicId: String,
    val leadOrCoordinatorName: String,
    val deskOrTextHint: String,
    val floatTip: String = "",
)

data class ShiftSwapDirectoryState(
    val swaps: List<ShiftSwapEntry> = emptyList(),
    val contacts: List<ClinicLeadContactEntry> = emptyList(),
)

data class FloatCoveragePayoutEstimate(
    val wageUsd: Double,
    val mileageReimbUsd: Double,
    val totalGrossValueUsd: Double,
    val roundTripMiles: Double,
    val reimbursableMiles: Double,
)

object ShiftSwapAndFloatCoverageEngine {
    const val SETTINGS_KEY = "v60ShiftSwapDirectoryJson"

    fun defaultContacts(): List<ClinicLeadContactEntry> = listOf(
        ClinicLeadContactEntry("exeter", "Exeter Lead MA", "Front Pod / Back Nurse Station", "Home corridor · $0.00 mileage reimb"),
        ClinicLeadContactEntry("wyomissing", "Wyomissing Lead MA", "Main Clinical Pod", "Home corridor · $0.00 mileage reimb"),
        ClinicLeadContactEntry("lancaster", "Lancaster Lead MA", "Surgical / Medical Pod", "Reimbursable US-222 S float ($0.76/mi after 6.9 mi)"),
        ClinicLeadContactEntry("lewisburg", "Lewisburg Lead MA", "North Clinical Station", "High-mileage US-15 N float · confirm early arrival"),
    )

    fun parseState(rawJson: String?): ShiftSwapDirectoryState {
        val defContacts = defaultContacts()
        if (rawJson.isNullOrBlank()) {
            return ShiftSwapDirectoryState(swaps = emptyList(), contacts = defContacts)
        }
        val swapsSub = extractArraySliceV60(rawJson, "swaps")
        val contactsSub = extractArraySliceV60(rawJson, "contacts")

        val parsedSwaps = Wave10JsonCodec.splitTopLevelObjects(swapsSub).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val cid = Wave10JsonCodec.getString(obj, "clinicId")
            if (id.isBlank() || cid.isBlank()) return@mapNotNull null
            ShiftSwapEntry(
                id = id,
                dateIso = Wave10JsonCodec.getString(obj, "dateIso"),
                clinicId = cid,
                clinicName = Wave10JsonCodec.getString(obj, "clinicName", cid),
                coworkerName = Wave10JsonCodec.getString(obj, "coworkerName"),
                coverageKind = Wave10JsonCodec.getString(obj, "coverageKind", "EXTRA_FLOAT"),
                shiftHours = roundTenthV60(Wave10JsonCodec.getDouble(obj, "shiftHours", 8.0).coerceIn(1.0, 16.0)),
                isOvertime = parseBoolV60(obj, "isOvertime", false),
                tradeSettled = parseBoolV60(obj, "tradeSettled", false),
                notes = Wave10JsonCodec.getString(obj, "notes"),
            )
        }

        val parsedContacts = Wave10JsonCodec.splitTopLevelObjects(contactsSub).mapNotNull { obj ->
            val cid = Wave10JsonCodec.getString(obj, "clinicId")
            val lead = Wave10JsonCodec.getString(obj, "leadOrCoordinatorName")
            if (cid.isBlank() || lead.isBlank()) return@mapNotNull null
            ClinicLeadContactEntry(
                clinicId = cid,
                leadOrCoordinatorName = lead,
                deskOrTextHint = Wave10JsonCodec.getString(obj, "deskOrTextHint"),
                floatTip = Wave10JsonCodec.getString(obj, "floatTip"),
            )
        }

        return ShiftSwapDirectoryState(
            swaps = parsedSwaps,
            contacts = parsedContacts.ifEmpty { defContacts },
        )
    }

    fun encodeState(state: ShiftSwapDirectoryState): String {
        val swapsJson = state.swaps.joinToString(",", "[", "]") { s ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(s.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(s.dateIso)}\"," +
                "\"clinicId\":\"${Wave10JsonCodec.esc(s.clinicId)}\"," +
                "\"clinicName\":\"${Wave10JsonCodec.esc(s.clinicName)}\"," +
                "\"coworkerName\":\"${Wave10JsonCodec.esc(s.coworkerName)}\"," +
                "\"coverageKind\":\"${Wave10JsonCodec.esc(s.coverageKind)}\"," +
                "\"shiftHours\":${String.format(Locale.US, "%.1f", roundTenthV60(s.shiftHours))}," +
                "\"isOvertime\":${s.isOvertime}," +
                "\"tradeSettled\":${s.tradeSettled}," +
                "\"notes\":\"${Wave10JsonCodec.esc(s.notes)}\"" +
                "}"
        }
        val contactsJson = state.contacts.joinToString(",", "[", "]") { c ->
            "{" +
                "\"clinicId\":\"${Wave10JsonCodec.esc(c.clinicId)}\"," +
                "\"leadOrCoordinatorName\":\"${Wave10JsonCodec.esc(c.leadOrCoordinatorName)}\"," +
                "\"deskOrTextHint\":\"${Wave10JsonCodec.esc(c.deskOrTextHint)}\"," +
                "\"floatTip\":\"${Wave10JsonCodec.esc(c.floatTip)}\"" +
                "}"
        }
        return "{\"swaps\":$swapsJson,\"contacts\":$contactsJson}"
    }

    fun estimateFloatValue(
        entry: ShiftSwapEntry,
        clinicOneWayMiles: Double,
        hourlyRateUsd: Double = CommuteMath.DEFAULT_HOURLY_RATE_USD,
        ratePerMileUsd: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
    ): FloatCoveragePayoutEstimate {
        val rt = CommuteMath.roundTripMiles(clinicOneWayMiles)
        val reimbMiles = CommuteMath.reimbursableMiles(rt, deductionMiles, entry.clinicId)
        val reimbUsd = CommuteMath.reimbursementDollars(rt, deductionMiles, ratePerMileUsd, entry.clinicId)
        val mult = if (entry.isOvertime) 1.5 else 1.0
        val wage = if (entry.coverageKind == "EXTRA_FLOAT") {
            roundCentsV60(entry.shiftHours * hourlyRateUsd * mult)
        } else {
            0.0 // straight swap shifts hours between dates; extra mileage still counts!
        }
        return FloatCoveragePayoutEstimate(
            wageUsd = wage,
            mileageReimbUsd = reimbUsd,
            totalGrossValueUsd = roundCentsV60(wage + reimbUsd),
            roundTripMiles = rt,
            reimbursableMiles = reimbMiles,
        )
    }

    fun addSwapEntry(
        state: ShiftSwapDirectoryState,
        dateIso: String,
        clinicId: String,
        clinicName: String,
        coworkerName: String,
        coverageKind: String,
        shiftHours: Double = 8.0,
        isOvertime: Boolean = false,
        notes: String = "",
    ): ShiftSwapDirectoryState {
        val item = ShiftSwapEntry(
            id = "swap-${UUID.randomUUID().toString().take(8)}",
            dateIso = dateIso.ifBlank { LocalDate.now().toString() },
            clinicId = clinicId,
            clinicName = clinicName,
            coworkerName = coworkerName.trim().ifBlank { "Clinic Team" },
            coverageKind = coverageKind,
            shiftHours = roundTenthV60(shiftHours.coerceIn(1.0, 16.0)),
            isOvertime = isOvertime,
            tradeSettled = coverageKind == "EXTRA_FLOAT",
            notes = notes.trim(),
        )
        return state.copy(swaps = listOf(item) + state.swaps)
    }

    fun toggleSettled(state: ShiftSwapDirectoryState, id: String): ShiftSwapDirectoryState =
        state.copy(swaps = state.swaps.map { if (it.id == id) it.copy(tradeSettled = !it.tradeSettled) else it })

    fun upsertContact(
        state: ShiftSwapDirectoryState,
        updated: ClinicLeadContactEntry,
    ): ShiftSwapDirectoryState {
        val exists = state.contacts.any { it.clinicId == updated.clinicId }
        val next = if (exists) {
            state.contacts.map { if (it.clinicId == updated.clinicId) updated else it }
        } else {
            state.contacts + updated
        }
        return state.copy(contacts = next)
    }
}

// ============================================================================
// 2. ZERO-PHI MOHS & SURGICAL DAY STAGE & AUTOCLAVE PAR TRACKER
// ============================================================================

data class ZeroPhiSurgicalDayState(
    val dateIso: String = "",
    val clinicId: String = "exeter",
    val stageOneLayers: Int = 0,
    val stageTwoPlusLayers: Int = 0,
    val closuresAndRepairs: Int = 0,
    val standardExcisions: Int = 0,
    val sterilePacksReadyPar: Int = 10,
    val packsAutoclavedToday: Int = 0,
    val pressureDressingsApplied: Int = 0,
) {
    val traysUsedCount: Int
        get() = stageOneLayers + stageTwoPlusLayers + closuresAndRepairs + standardExcisions

    val estimatedRemainingSterilePacks: Int
        get() = (sterilePacksReadyPar + packsAutoclavedToday - traysUsedCount).coerceAtLeast(0)

    val needsAutoclaveTurnaround: Boolean
        get() = estimatedRemainingSterilePacks <= 2 && traysUsedCount > 0
}

object ZeroPhiMohsAndSurgicalStageEngine {
    const val SETTINGS_KEY = "v60MohsSurgicalStageJson"

    fun parseState(rawJson: String?, todayIso: String = LocalDate.now().toString()): ZeroPhiSurgicalDayState {
        if (rawJson.isNullOrBlank()) return ZeroPhiSurgicalDayState(dateIso = todayIso)
        return ZeroPhiSurgicalDayState(
            dateIso = Wave10JsonCodec.getString(rawJson, "dateIso", todayIso),
            clinicId = Wave10JsonCodec.getString(rawJson, "clinicId", "exeter"),
            stageOneLayers = Wave10JsonCodec.getInt(rawJson, "stageOneLayers", 0).coerceAtLeast(0),
            stageTwoPlusLayers = Wave10JsonCodec.getInt(rawJson, "stageTwoPlusLayers", 0).coerceAtLeast(0),
            closuresAndRepairs = Wave10JsonCodec.getInt(rawJson, "closuresAndRepairs", 0).coerceAtLeast(0),
            standardExcisions = Wave10JsonCodec.getInt(rawJson, "standardExcisions", 0).coerceAtLeast(0),
            sterilePacksReadyPar = Wave10JsonCodec.getInt(rawJson, "sterilePacksReadyPar", 10).coerceIn(1, 60),
            packsAutoclavedToday = Wave10JsonCodec.getInt(rawJson, "packsAutoclavedToday", 0).coerceAtLeast(0),
            pressureDressingsApplied = Wave10JsonCodec.getInt(rawJson, "pressureDressingsApplied", 0).coerceAtLeast(0),
        )
    }

    fun encodeState(state: ZeroPhiSurgicalDayState): String =
        "{" +
            "\"dateIso\":\"${Wave10JsonCodec.esc(state.dateIso)}\"," +
            "\"clinicId\":\"${Wave10JsonCodec.esc(state.clinicId)}\"," +
            "\"stageOneLayers\":${state.stageOneLayers}," +
            "\"stageTwoPlusLayers\":${state.stageTwoPlusLayers}," +
            "\"closuresAndRepairs\":${state.closuresAndRepairs}," +
            "\"standardExcisions\":${state.standardExcisions}," +
            "\"sterilePacksReadyPar\":${state.sterilePacksReadyPar}," +
            "\"packsAutoclavedToday\":${state.packsAutoclavedToday}," +
            "\"pressureDressingsApplied\":${state.pressureDressingsApplied}" +
            "}"

    fun adjustCounter(
        state: ZeroPhiSurgicalDayState,
        counterKey: String,
        delta: Int,
    ): ZeroPhiSurgicalDayState = when (counterKey) {
        "stage1" -> state.copy(stageOneLayers = (state.stageOneLayers + delta).coerceAtLeast(0))
        "stage2" -> state.copy(stageTwoPlusLayers = (state.stageTwoPlusLayers + delta).coerceAtLeast(0))
        "closures" -> state.copy(closuresAndRepairs = (state.closuresAndRepairs + delta).coerceAtLeast(0))
        "excisions" -> state.copy(standardExcisions = (state.standardExcisions + delta).coerceAtLeast(0))
        "par" -> state.copy(sterilePacksReadyPar = (state.sterilePacksReadyPar + delta).coerceIn(1, 60))
        "autoclave" -> state.copy(packsAutoclavedToday = (state.packsAutoclavedToday + delta).coerceAtLeast(0))
        "dressings" -> state.copy(pressureDressingsApplied = (state.pressureDressingsApplied + delta).coerceAtLeast(0))
        else -> state
    }

    fun resetForNewSurgicalDay(
        state: ZeroPhiSurgicalDayState,
        clinicId: String = state.clinicId,
        todayIso: String = LocalDate.now().toString(),
    ): ZeroPhiSurgicalDayState = ZeroPhiSurgicalDayState(
        dateIso = todayIso,
        clinicId = clinicId,
        sterilePacksReadyPar = state.sterilePacksReadyPar,
    )
}

// ============================================================================
// 3. HAWK MOUNTAIN SCOUT RESERVATION (HMSR) SUMMER CAMP WEEK PLANNER
// ============================================================================

data class HmsrYouthCampSchedule(
    val youthId: String,                         // aubree | chase
    val youthName: String,
    val swimClassification: String = "Swimmer",  // Swimmer | Beginner | Learner
    val block9am: String,
    val block10am: String,
    val block11am: String,
    val block2pm: String,
    val block3pm: String,
    val block4pmOpen: String,
    val tradingPostBudgetUsd: Double = 60.0,
    val tradingPostSpentUsd: Double = 0.0,
)

data class HmsrSummerCampState(
    val campWeekLabel: String = "HMSR Summer Camp · Hawk Mountain #528",
    val campsiteName: String = "Hawk Mountain Campsite",
    val chadSwimClassification: String = "Swimmer",
    val chadLeaderDutyNote: String = "Two-Deep Adult Coverage · Kittatinny Lodge #5 OA Call-Out & MBC Support",
    val youthSchedules: List<HmsrYouthCampSchedule> = emptyList(),
    val campChecklistDonePipe: String = "med-abc|swim-gear",
)

object HmsrSummerCampWeekPlannerEngine {
    const val SETTINGS_KEY = "v60HmsrSummerCampJson"

    val SWIM_LEVELS = listOf("Swimmer", "Beginner", "Learner")

    val CAMP_READY_CHECKLIST: List<Pair<String, String>> = listOf(
        "med-abc" to "BSA Health Forms Parts A, B & C Signed (Youth & Adult)",
        "swim-gear" to "Swim Trunks / Suit, Towel & Water Shoes for Sunday Swim Check",
        "oa-sash" to "Kittatinny Lodge #5 OA Sash Packed for Call-Out / Ice Cream Social",
        "class-a" to "Full Field Uniform (Class A) for Evening Retreat & Campfires",
        "rain-boots" to "Rain Jacket, Broken-In Hiking Boots & Extra Socks",
        "prereqs" to "Merit Badge Prerequisites Printed / Signed Before Monday 9 AM",
    )

    fun defaultYouthSchedules(): List<HmsrYouthCampSchedule> = listOf(
        HmsrYouthCampSchedule(
            youthId = "aubree",
            youthName = "Aubree",
            swimClassification = "Swimmer",
            block9am = "Environmental Science / Eagle Required",
            block10am = "Lifesaving / Aquatics",
            block11am = "Cooking / Trail to Eagle",
            block2pm = "Astronomy / Nature Lodge",
            block3pm = "Archery / Shooting Sports",
            block4pmOpen = "Open Aquatics / Handicraft",
            tradingPostBudgetUsd = 65.0,
            tradingPostSpentUsd = 0.0,
        ),
        HmsrYouthCampSchedule(
            youthId = "chase",
            youthName = "Chase",
            swimClassification = "Swimmer",
            block9am = "Trail to First Class Outdoor Skills",
            block10am = "Swimming Merit Badge",
            block11am = "First Aid / Scoutcraft",
            block2pm = "Space Exploration / STEM",
            block3pm = "Rifle / Archery Range",
            block4pmOpen = "GaGa Pit / Open Boating",
            tradingPostBudgetUsd = 65.0,
            tradingPostSpentUsd = 0.0,
        ),
    )

    fun parseState(rawJson: String?): HmsrSummerCampState {
        val defYouth = defaultYouthSchedules()
        if (rawJson.isNullOrBlank()) return HmsrSummerCampState(youthSchedules = defYouth)
        val youthSub = extractArraySliceV60(rawJson, "youthSchedules")
        val parsedYouth = Wave10JsonCodec.splitTopLevelObjects(youthSub).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "youthId")
            val name = Wave10JsonCodec.getString(obj, "youthName")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            HmsrYouthCampSchedule(
                youthId = id,
                youthName = name,
                swimClassification = Wave10JsonCodec.getString(obj, "swimClassification", "Swimmer"),
                block9am = Wave10JsonCodec.getString(obj, "block9am"),
                block10am = Wave10JsonCodec.getString(obj, "block10am"),
                block11am = Wave10JsonCodec.getString(obj, "block11am"),
                block2pm = Wave10JsonCodec.getString(obj, "block2pm"),
                block3pm = Wave10JsonCodec.getString(obj, "block3pm"),
                block4pmOpen = Wave10JsonCodec.getString(obj, "block4pmOpen"),
                tradingPostBudgetUsd = roundCentsV60(Wave10JsonCodec.getDouble(obj, "tradingPostBudgetUsd", 65.0).coerceAtLeast(0.0)),
                tradingPostSpentUsd = roundCentsV60(Wave10JsonCodec.getDouble(obj, "tradingPostSpentUsd", 0.0).coerceAtLeast(0.0)),
            )
        }
        return HmsrSummerCampState(
            campWeekLabel = Wave10JsonCodec.getString(rawJson, "campWeekLabel", "HMSR Summer Camp · Hawk Mountain #528"),
            campsiteName = Wave10JsonCodec.getString(rawJson, "campsiteName", "Hawk Mountain Campsite"),
            chadSwimClassification = Wave10JsonCodec.getString(rawJson, "chadSwimClassification", "Swimmer"),
            chadLeaderDutyNote = Wave10JsonCodec.getString(rawJson, "chadLeaderDutyNote", "Two-Deep Adult Coverage · Kittatinny Lodge #5 OA Call-Out"),
            youthSchedules = parsedYouth.ifEmpty { defYouth },
            campChecklistDonePipe = Wave10JsonCodec.getString(rawJson, "campChecklistDonePipe", "med-abc|swim-gear"),
        )
    }

    fun encodeState(state: HmsrSummerCampState): String {
        val youthJson = state.youthSchedules.joinToString(",", "[", "]") { y ->
            "{" +
                "\"youthId\":\"${Wave10JsonCodec.esc(y.youthId)}\"," +
                "\"youthName\":\"${Wave10JsonCodec.esc(y.youthName)}\"," +
                "\"swimClassification\":\"${Wave10JsonCodec.esc(y.swimClassification)}\"," +
                "\"block9am\":\"${Wave10JsonCodec.esc(y.block9am)}\"," +
                "\"block10am\":\"${Wave10JsonCodec.esc(y.block10am)}\"," +
                "\"block11am\":\"${Wave10JsonCodec.esc(y.block11am)}\"," +
                "\"block2pm\":\"${Wave10JsonCodec.esc(y.block2pm)}\"," +
                "\"block3pm\":\"${Wave10JsonCodec.esc(y.block3pm)}\"," +
                "\"block4pmOpen\":\"${Wave10JsonCodec.esc(y.block4pmOpen)}\"," +
                "\"tradingPostBudgetUsd\":${String.format(Locale.US, "%.2f", roundCentsV60(y.tradingPostBudgetUsd))}," +
                "\"tradingPostSpentUsd\":${String.format(Locale.US, "%.2f", roundCentsV60(y.tradingPostSpentUsd))}" +
                "}"
        }
        return "{" +
            "\"campWeekLabel\":\"${Wave10JsonCodec.esc(state.campWeekLabel)}\"," +
            "\"campsiteName\":\"${Wave10JsonCodec.esc(state.campsiteName)}\"," +
            "\"chadSwimClassification\":\"${Wave10JsonCodec.esc(state.chadSwimClassification)}\"," +
            "\"chadLeaderDutyNote\":\"${Wave10JsonCodec.esc(state.chadLeaderDutyNote)}\"," +
            "\"youthSchedules\":$youthJson," +
            "\"campChecklistDonePipe\":\"${Wave10JsonCodec.esc(state.campChecklistDonePipe)}\"" +
            "}"
    }

    fun toggleCampCheck(state: HmsrSummerCampState, checkId: String): HmsrSummerCampState {
        val set = state.campChecklistDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (checkId in set) set.remove(checkId) else set.add(checkId)
        return state.copy(campChecklistDonePipe = set.joinToString("|"))
    }
}

// ============================================================================
// 4. 18-BADGE COUNSELOR GRAB-AND-GO TEACHING TOTE & DEMO KIT ENGINE
// ============================================================================

data class BadgeCounselorToteProfile(
    val badgeId: String,
    val gearItems: List<String>,
    val packedItems: List<String>,
)

object BadgeCounselorGrabAndGoKitEngine {
    const val SETTINGS_KEY = "v60BadgeCounselorKitJson"

    fun defaultGearForBadge(badgeId: String): List<String> = when (badgeId) {
        "first-aid" -> listOf(
            "Personal First Aid Kit Sample & Exam Gloves",
            "SAM Splint, Triangular Bandages & Roller Gauze",
            "EpiPen Trainer & Tourniquet / Hemostatic Demo",
            "AED Trainer Reference Cards & Blue Cards",
        )
        "emergency-preparedness" -> listOf(
            "72-Hour Family Go-Bag Demo Tote",
            "NOAA Weather Radio, Headlamp & Whistle",
            "Emergency Contact / ICS Chart Handouts",
        )
        "lifesaving" -> listOf(
            "Rescue Throw Bag & Ring Buoy Line",
            "Reach-Throw-Row-Go Scenario Cards",
            "Dry Towel, Whistle & Aquatics Safety Checklist",
        )
        "personal-fitness" -> listOf(
            "12-Week Fitness Log Templates & Stopwatch",
            "Sit-and-Reach Tape Measure & Push-Up Mat",
            "Nutrition & Target Heart-Rate Handout",
        )
        "communication" -> listOf(
            "5-Minute Speech Timer & Index Prompt Cards",
            "Town-Hall / Troop Court of Honor Script Examples",
            "Active Listening & Interview Rubric",
        )
        "family-life" -> listOf(
            "90-Day Chore Chart Templates",
            "Family Meeting Agenda & Home Project Examples",
        )
        "healthcare-professions" -> listOf(
            "Stethoscope, BP Cuff & Pulse Oximeter (Demo)",
            "CCMA / MD / PA / NP / RN Career Scope Matrix",
            "HIPAA & Sterile Technique Talking Points",
        )
        "disabilities-awareness" -> listOf(
            "ADA Accessibility Audit Checklist & Tape Measure",
            "Mobility / Visual / Hearing Empathy Exercise Kit",
        )
        "athletics" -> listOf(
            "Stopwatch, Measuring Tape & Agility Cones",
            "4-Month Training & Warm-Up Progress Sheets",
        )
        "artificial-intelligence" -> listOf(
            "Offline Prompt Engineering & Bias Case Cards",
            "Scouting Digital Safety & Academic Honesty Guide",
            "ML Decision-Tree Visual Diagram",
        )
        "astronomy" -> listOf(
            "Red-Beam Night Flashlight & Planisphere Star Wheel",
            "Binoculars / Telescope Finder Chart",
            "Light Pollution & Constellation Sketch Sheets",
        )
        "space-exploration" -> listOf(
            "Estes Model Rocket Demo, Engines & Igniters",
            "Launch Pad / Recovery Wadding Safety Checklist",
            "NASA / Artemis Mission Patch Design Templates",
        )
        "competitive-gaming" -> listOf(
            "Esports Sportsmanship, Ergonomics & Stretch Card",
            "Tournament Bracket Sheet & Balanced Screen-Time Plan",
        )
        "geocaching" -> listOf(
            "Handheld GPS / Compass & Practice Micro/Ammo Caches",
            "Travel Bug Sample, Logbook Strips & Leave No Trace Card",
        )
        "journalism" -> listOf(
            "5WsInverted-Pyramid News Lead Worksheet",
            "Fact-Checking vs. Editorial Comparison Clips",
        )
        "music" -> listOf(
            "Metronome / Tuner &Instrument Family Visual Chart",
            "Bugle Call / Marching Cadence Sheet Music",
        )
        "american-labor" -> listOf(
            "Workplace Safety (OSHA) & Collective Bargaining Timeline",
            "Youth Work Permit & Fair Labor Discussion Cards",
        )
        "truck-transportation" -> listOf(
            "CDL Pre-Trip Inspection & No-Zone Blind-Spot Diagram",
            "Supply-Chain Bill of Lading & Hours-of-Service Chart",
        )
        else -> listOf(
            "Current Scouting America Merit Badge Pamphlet & Workbook",
            "Blue Cards, Pens & Two-Deep Adult Sign-In Sheet",
        )
    }

    fun parseAll(rawJson: String?): Map<String, BadgeCounselorToteProfile> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val bid = Wave10JsonCodec.getString(obj, "badgeId")
            if (bid.isBlank()) return@mapNotNull null
            val gearPipe = Wave10JsonCodec.getString(obj, "gearPipe")
            val packedPipe = Wave10JsonCodec.getString(obj, "packedPipe")
            val gear = gearPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }
                .ifEmpty { defaultGearForBadge(bid) }
            val packed = packedPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }
            bid to BadgeCounselorToteProfile(bid, gear, packed)
        }.toMap()
    }

    fun encodeAll(map: Map<String, BadgeCounselorToteProfile>): String =
        map.values.joinToString(",", "[", "]") { p ->
            "{" +
                "\"badgeId\":\"${Wave10JsonCodec.esc(p.badgeId)}\"," +
                "\"gearPipe\":\"${Wave10JsonCodec.esc(p.gearItems.joinToString("||"))}\"," +
                "\"packedPipe\":\"${Wave10JsonCodec.esc(p.packedItems.joinToString("||"))}\"" +
                "}"
        }

    fun forBadge(
        map: Map<String, BadgeCounselorToteProfile>,
        badgeId: String,
    ): BadgeCounselorToteProfile =
        map[badgeId] ?: BadgeCounselorToteProfile(
            badgeId = badgeId,
            gearItems = defaultGearForBadge(badgeId),
            packedItems = emptyList(),
        )

    fun togglePackedItem(
        profile: BadgeCounselorToteProfile,
        item: String,
    ): BadgeCounselorToteProfile {
        val next = if (item in profile.packedItems) profile.packedItems - item else profile.packedItems + item
        return profile.copy(packedItems = next)
    }
}

// ============================================================================
// 5. WINTER WEATHER & PENNDOT CORRIDOR ADVISORY + LEAVE-BY / BEDTIME BUFFER
// ============================================================================

data class WinterCorridorState(
    val conditionCode: String = "CLEAR",         // CLEAR | RAIN_FOG | SNOW_ICE | PENNDOT_45MPH
    val activeCorridor: String = "US-422",       // US-422 | US-222 N | US-222 S | I-180 / US-15 | US-30 / PA-94
    val deIceKiaMinutes: Int = 0,
    val corridorNote: String = "",
)

data class AdjustedWinterCommutePlan(
    val conditionLabel: String,
    val baseDriveMinutes: Int,
    val addedWeatherMinutes: Int,
    val totalSafeDriveMinutes: Int,
    val safeLeaveBy24: String,
    val safeLeaveBy12h: String,
    val safeWake24: String,
    val safeWake12h: String,
    val safeBedtime24: String,
    val safeBedtime12h: String,
)

object WinterCorridorAdvisoryAndBufferEngine {
    const val SETTINGS_KEY = "v60WinterCorridorAdvisoryJson"

    val CONDITIONS: List<Pair<String, String>> = listOf(
        "CLEAR" to "Clear / Dry Roads (+0m)",
        "RAIN_FOG" to "Rain or Ridge Fog (+10m + 12%)",
        "SNOW_ICE" to "Wintry Mix / Snow (+20m + 25%)",
        "PENNDOT_45MPH" to "PennDOT Tier-1 45 MPH (+25m + 35%)",
    )

    val CORRIDORS = listOf(
        "US-422",
        "US-222 North",
        "US-222 South",
        "I-180 / US-15 (Lewisburg)",
        "US-30 / PA-94 (Hanover)",
    )

    fun parseState(rawJson: String?): WinterCorridorState {
        if (rawJson.isNullOrBlank()) return WinterCorridorState()
        return WinterCorridorState(
            conditionCode = Wave10JsonCodec.getString(rawJson, "conditionCode", "CLEAR"),
            activeCorridor = Wave10JsonCodec.getString(rawJson, "activeCorridor", "US-422"),
            deIceKiaMinutes = Wave10JsonCodec.getInt(rawJson, "deIceKiaMinutes", 0).coerceIn(0, 30),
            corridorNote = Wave10JsonCodec.getString(rawJson, "corridorNote"),
        )
    }

    fun encodeState(state: WinterCorridorState): String =
        "{" +
            "\"conditionCode\":\"${Wave10JsonCodec.esc(state.conditionCode)}\"," +
            "\"activeCorridor\":\"${Wave10JsonCodec.esc(state.activeCorridor)}\"," +
            "\"deIceKiaMinutes\":${state.deIceKiaMinutes}," +
            "\"corridorNote\":\"${Wave10JsonCodec.esc(state.corridorNote)}\"" +
            "}"

    fun computeAdjustedCommute(
        state: WinterCorridorState,
        shiftStart24: String,
        baseDriveMinutes: Int,
        arrivalBufferMinutes: Int = 15,
        morningPrepMinutes: Int = 45,
        targetSleepHours: Double = 7.5,
    ): AdjustedWinterCommutePlan {
        val (pctExtra, flatExtra, label) = when (state.conditionCode) {
            "RAIN_FOG" -> Triple(0.12, 10, "Rain / Ridge Fog")
            "SNOW_ICE" -> Triple(0.25, 20, "Snow / Wintry Mix")
            "PENNDOT_45MPH" -> Triple(0.35, 25, "PennDOT 45 MPH Restriction")
            else -> Triple(0.0, 0, "Clear Corridor")
        }
        val scaledExtra = (baseDriveMinutes * pctExtra).roundToInt() + flatExtra + state.deIceKiaMinutes
        val totalDrive = baseDriveMinutes + scaledExtra
        val startLocal = runCatching { LocalTime.parse(shiftStart24.trim(), fmt24V60) }
            .getOrDefault(LocalTime.of(8, 0))
        val leaveLocal = startLocal.minusMinutes((totalDrive + arrivalBufferMinutes).toLong())
        val wakeLocal = leaveLocal.minusMinutes(morningPrepMinutes.toLong())
        val sleepTotalMin = (targetSleepHours * 60.0).roundToInt() + 15
        val bedLocal = wakeLocal.minusMinutes(sleepTotalMin.toLong())

        return AdjustedWinterCommutePlan(
            conditionLabel = label,
            baseDriveMinutes = baseDriveMinutes,
            addedWeatherMinutes = scaledExtra,
            totalSafeDriveMinutes = totalDrive,
            safeLeaveBy24 = leaveLocal.format(fmt24V60),
            safeLeaveBy12h = leaveLocal.format(fmt12V60),
            safeWake24 = wakeLocal.format(fmt24V60),
            safeWake12h = wakeLocal.format(fmt12V60),
            safeBedtime24 = bedLocal.format(fmt24V60),
            safeBedtime12h = bedLocal.format(fmt12V60),
        )
    }
}

// ============================================================================
// 6. AUBREE MARCHING BAND HUB & FAMILY SIZES / GIFT VAULT ENGINE
// ============================================================================

data class FamilySizeAndGiftProfile(
    val personId: String,                        // alyssa | aubree | chase | donna | danny
    val personName: String,
    val shirtSize: String,
    val pantsOrShortsSize: String,
    val shoeOrCleatSize: String,
    val gloveOrHatSpec: String = "",
    val giftIdeasNote: String = "",
)

data class MarchingBandAndSizesState(
    val showTitle: String = "Aubree Marching Band · Field Show & Halftime",
    val nextEventVenue: String = "Friday Halftime / Cavalcade Competition",
    val callTime12h: String = "5:15 PM",
    val uniformCheckedPipe: String = "dinkles|black-socks",
    val latestScoreOrPlacement: String = "",
    val familySizes: List<FamilySizeAndGiftProfile> = emptyList(),
)

object MarchingBandAndFamilySizeVaultEngine {
    const val SETTINGS_KEY = "v60BandAndFamilySizesJson"

    val BAND_UNIFORM_ITEMS: List<Pair<String, String>> = listOf(
        "shako-plume" to "Shako Box & Uniform Garment Bag",
        "gauntlets-gloves" to "Clean Marching Gloves (+ Spare Pair) & Gauntlets",
        "dinkles" to "Polished Dinkles Marching Shoes",
        "black-socks" to "Calf-Length Plain Black Socks (No Logos)",
        "show-shirt" to "Band Show Shirt & Compression Shorts Underneath",
        "instrument-lyre" to "Instrument, Extra Reeds/Valve Oil, Flip Folder & Lyre",
        "water-jug" to "Labeled Insulated 1/2-Gallon Band Water Jug",
    )

    fun defaultFamilySizes(): List<FamilySizeAndGiftProfile> = listOf(
        FamilySizeAndGiftProfile("alyssa", "Alyssa", "Women's M", "M / 8", "Women's 8", "", "Date night spots, cozy hoodies & travel tumbler ideas"),
        FamilySizeAndGiftProfile("aubree", "Aubree", "Youth XL / Adult S", "Adult S", "Women's 7.5 (Softball Cleat 8)", "12\" Fastpitch Glove", "Softball batting gloves, band merch & Scout camp gear"),
        FamilySizeAndGiftProfile("chase", "Chase", "Youth L", "Youth L", "Youth 5.5 (Baseball/Football Cleat 6)", "11.5\" Infield Glove · Youth M Football Gloves", "Baseball gear, Phillies/Eagles hoodie & Scout pocketknife/headlamp"),
        FamilySizeAndGiftProfile("donna", "Mom (Donna)", "Women's L", "L", "Women's 8.5", "", "Favorite snacks, framed grandkids photos & garden/porch items"),
        FamilySizeAndGiftProfile("danny", "Danny (SC)", "Men's XL", "36x32", "Men's 11", "Fitted / Snapback Hat", "Philly sports gear care package & birthday ideas"),
    )

    fun parseState(rawJson: String?): MarchingBandAndSizesState {
        val defSizes = defaultFamilySizes()
        if (rawJson.isNullOrBlank()) return MarchingBandAndSizesState(familySizes = defSizes)
        val sizesSub = extractArraySliceV60(rawJson, "familySizes")
        val parsedSizes = Wave10JsonCodec.splitTopLevelObjects(sizesSub).mapNotNull { obj ->
            val pid = Wave10JsonCodec.getString(obj, "personId")
            val name = Wave10JsonCodec.getString(obj, "personName")
            if (pid.isBlank() || name.isBlank()) return@mapNotNull null
            FamilySizeAndGiftProfile(
                personId = pid,
                personName = name,
                shirtSize = Wave10JsonCodec.getString(obj, "shirtSize"),
                pantsOrShortsSize = Wave10JsonCodec.getString(obj, "pantsOrShortsSize"),
                shoeOrCleatSize = Wave10JsonCodec.getString(obj, "shoeOrCleatSize"),
                gloveOrHatSpec = Wave10JsonCodec.getString(obj, "gloveOrHatSpec"),
                giftIdeasNote = Wave10JsonCodec.getString(obj, "giftIdeasNote"),
            )
        }
        return MarchingBandAndSizesState(
            showTitle = Wave10JsonCodec.getString(rawJson, "showTitle", "Aubree Marching Band · Field Show & Halftime"),
            nextEventVenue = Wave10JsonCodec.getString(rawJson, "nextEventVenue", "Friday Halftime / Cavalcade Competition"),
            callTime12h = Wave10JsonCodec.getString(rawJson, "callTime12h", "5:15 PM"),
            uniformCheckedPipe = Wave10JsonCodec.getString(rawJson, "uniformCheckedPipe", "dinkles|black-socks"),
            latestScoreOrPlacement = Wave10JsonCodec.getString(rawJson, "latestScoreOrPlacement"),
            familySizes = parsedSizes.ifEmpty { defSizes },
        )
    }

    fun encodeState(state: MarchingBandAndSizesState): String {
        val sizesJson = state.familySizes.joinToString(",", "[", "]") { p ->
            "{" +
                "\"personId\":\"${Wave10JsonCodec.esc(p.personId)}\"," +
                "\"personName\":\"${Wave10JsonCodec.esc(p.personName)}\"," +
                "\"shirtSize\":\"${Wave10JsonCodec.esc(p.shirtSize)}\"," +
                "\"pantsOrShortsSize\":\"${Wave10JsonCodec.esc(p.pantsOrShortsSize)}\"," +
                "\"shoeOrCleatSize\":\"${Wave10JsonCodec.esc(p.shoeOrCleatSize)}\"," +
                "\"gloveOrHatSpec\":\"${Wave10JsonCodec.esc(p.gloveOrHatSpec)}\"," +
                "\"giftIdeasNote\":\"${Wave10JsonCodec.esc(p.giftIdeasNote)}\"" +
                "}"
        }
        return "{" +
            "\"showTitle\":\"${Wave10JsonCodec.esc(state.showTitle)}\"," +
            "\"nextEventVenue\":\"${Wave10JsonCodec.esc(state.nextEventVenue)}\"," +
            "\"callTime12h\":\"${Wave10JsonCodec.esc(state.callTime12h)}\"," +
            "\"uniformCheckedPipe\":\"${Wave10JsonCodec.esc(state.uniformCheckedPipe)}\"," +
            "\"latestScoreOrPlacement\":\"${Wave10JsonCodec.esc(state.latestScoreOrPlacement)}\"," +
            "\"familySizes\":$sizesJson" +
            "}"
    }

    fun toggleBandUniformItem(state: MarchingBandAndSizesState, itemId: String): MarchingBandAndSizesState {
        val set = state.uniformCheckedPipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (itemId in set) set.remove(itemId) else set.add(itemId)
        return state.copy(uniformCheckedPipe = set.joinToString("|"))
    }

    fun updatePersonSizes(
        state: MarchingBandAndSizesState,
        updated: FamilySizeAndGiftProfile,
    ): MarchingBandAndSizesState = state.copy(
        familySizes = state.familySizes.map { if (it.personId == updated.personId) updated else it }
    )
}
