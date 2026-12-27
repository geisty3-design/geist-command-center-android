package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — WAVE 5 (v5.7.0): TRAVEL CCMA CLINICAL MASTERY,
// DUAL-KIA LIFECYCLE, CAMPOUT GRUB/DUTY & FAMILY GEAR / BILLS SUITE
// Pure-Kotlin Offline Engines (Zero org.json dependency for 100% JVM JUnit +
// 1:1 Web PWA & Alyssa iPhone 15 Plus JSON compatibility):
//   1. [Work -> Shifts Planners] ClinicArrivalAndScrubsVaultEngine
//   2. [Work -> Clock & Shifts]  ClinicProcedureTallyEngine (100% Zero-PHI)
//   3. [Driving -> Garage & Odo] DualKiaSeasonalLifecycleEngine
//   4. [Scouting -> Outdoor]     CampoutDutyAndGrubPlannerEngine
//   5. [Family -> Sports]        YouthGearAndUniformReadinessEngine
//   6. [Family -> Meals & Dues]  HouseholdBillsAndAutopayEngine
// ============================================================================

private fun roundUsdV57(value: Double): Double = (value * 100.0).roundToInt() / 100.0

// ============================================================================
// 1. WORK -> SHIFTS: 51-CLINIC ARRIVAL, SCRUBS & BUILDING ACCESS VAULT
// ============================================================================

data class ClinicArrivalVaultEntry(
    val clinicId: String,
    val scrubRule: String = "Navy / Charcoal Derm Scrubs + Badge",
    val doorEntryNote: String = "Staff side entrance · check lead MA keypad note",
    val parkingNote: String = "Employee lot (rear/side rows · leave front row for patients)",
    val breakroomNote: String = "Fridge + microwave in staff breakroom",
    val chartingWifiNote: String = "EMA / ModMed iPad & rooming terminal",
    val leadContactNote: String = "Front Desk / Lead CCMA Pod",
)

object ClinicArrivalAndScrubsVaultEngine {
    const val SETTINGS_KEY = "v57ClinicArrivalVaultJson"

    private val PRESETS: Map<String, ClinicArrivalVaultEntry> = mapOf(
        "exeter" to ClinicArrivalVaultEntry(
            clinicId = "exeter",
            scrubRule = "Navy / Forest Derm Scrubs + DP Badge",
            doorEntryNote = "Home-cluster Berks office · staff rear door opens 7:15 AM",
            parkingNote = "Rear staff parking lane behind medical commons ($0 home cluster)",
            breakroomNote = "Full fridge, Keurig & microwave in rear staff lounge",
            chartingWifiNote = "DP Staff Wi-Fi · ModMed rooming stations in hallway pod",
            leadContactNote = "Exeter Lead MA / Charge Desk",
        ),
        "wyomissing" to ClinicArrivalVaultEntry(
            clinicId = "wyomissing",
            scrubRule = "Navy / Black Scrubs + Closed-Toe Clinical Sneakers",
            doorEntryNote = "Suite staff keypad entry · arrive 15m early on Mohs days",
            parkingNote = "Outer perimeter staff spaces ($0 home cluster)",
            breakroomNote = "Breakroom fridge + filtered water bottle filler",
            chartingWifiNote = "DP Clinical Wi-Fi · dual Mohs + general derm pods",
            leadContactNote = "Wyomissing Pod Lead",
        ),
        "west-lawn" to ClinicArrivalVaultEntry(
            clinicId = "west-lawn",
            scrubRule = "Navy / Charcoal Scrubs + Badge",
            doorEntryNote = "Side staff door off medical plaza drive",
            parkingNote = "Side lot employee spaces ($0 home cluster)",
            breakroomNote = "Compact breakroom — fridge + microwave",
            chartingWifiNote = "DP Staff Wi-Fi · hallway iPad docks",
            leadContactNote = "West Lawn Front Desk Lead",
        ),
        "pottstown" to ClinicArrivalVaultEntry(
            clinicId = "pottstown",
            scrubRule = "Navy / Pewter Scrubs + Warm Layer (AC runs cool)",
            doorEntryNote = "Staff entrance on side of professional building",
            parkingNote = "Open surface lot — outer row ($0 home cluster)",
            breakroomNote = "Full fridge + microwave + toaster oven",
            chartingWifiNote = "DP Staff Wi-Fi · verify biopsy label printer roll on arrival",
            leadContactNote = "Pottstown Lead CCMA",
        ),
        "douglassville" to ClinicArrivalVaultEntry(
            clinicId = "douglassville",
            scrubRule = "Navy / Charcoal Derm Scrubs",
            doorEntryNote = "5 min hop off Rt 422 from Birdsboro · side staff entry",
            parkingNote = "Rear employee spots ($0 home cluster)",
            breakroomNote = "Breakroom fridge & coffee station",
            chartingWifiNote = "DP Staff Wi-Fi · check LN2 Dewar fill first thing",
            leadContactNote = "Douglassville Charge MA",
        ),
        "kutztown" to ClinicArrivalVaultEntry(
            clinicId = "kutztown",
            scrubRule = "Navy / Black Scrubs + DP Badge",
            doorEntryNote = "Rt 222 N corridor · staff entry unlocks 7:30 AM ($0.76/mi reimbursable)",
            parkingNote = "Side employee lot — plenty of open spaces",
            breakroomNote = "Fridge + microwave · Weis/Sheetz 2 min away on Kutztown Rd",
            chartingWifiNote = "DP Staff Wi-Fi · check path pickup bin before 3:30 PM",
            leadContactNote = "Kutztown Office Lead",
        ),
        "macungie" to ClinicArrivalVaultEntry(
            clinicId = "macungie",
            scrubRule = "Navy / Charcoal Scrubs",
            doorEntryNote = "Lehigh Valley float · suite side door ($0.76/mi reimbursable)",
            parkingNote = "Rear/side employee spaces",
            breakroomNote = "Breakroom fridge + microwave",
            chartingWifiNote = "DP Staff Wi-Fi · confirm provider glove sizes at morning huddle",
            leadContactNote = "Macungie Lead MA",
        ),
        "schnecksville" to ClinicArrivalVaultEntry(
            clinicId = "schnecksville",
            scrubRule = "Navy / Black Scrubs",
            doorEntryNote = "Rt 309 N float · allow +10m winter frost buffer ($0.76/mi reimbursable)",
            parkingNote = "Open plaza staff spaces",
            breakroomNote = "Fridge + microwave in back lounge",
            chartingWifiNote = "DP Staff Wi-Fi · verify surgical packs & formalin jars",
            leadContactNote = "Schnecksville Charge Desk",
        ),
        "lancaster" to ClinicArrivalVaultEntry(
            clinicId = "lancaster",
            scrubRule = "Navy Scrubs + Lab Jacket Layer",
            doorEntryNote = "Rt 222 S travel float · check in at staff pod ($0.76/mi reimbursable)",
            parkingNote = "Designated staff lot — no garage fee",
            breakroomNote = "Large breakroom with 2 fridges + microwave",
            chartingWifiNote = "DP Staff Wi-Fi · high-volume biopsy & cryo pods",
            leadContactNote = "Lancaster Clinical Lead",
        ),
        "lewisburg" to ClinicArrivalVaultEntry(
            clinicId = "lewisburg",
            scrubRule = "Navy / Charcoal Scrubs + Travel Coffee Mug",
            doorEntryNote = "I-80 / US-15 long-haul float · top reimbursement shift ($0.76/mi)",
            parkingNote = "Medical plaza employee parking",
            breakroomNote = "Full breakroom — pack cooler bag for drive home",
            chartingWifiNote = "DP Staff Wi-Fi · confirm courier specimen pickup cutoff",
            leadContactNote = "Lewisburg Office Manager",
        ),
        "hanover" to ClinicArrivalVaultEntry(
            clinicId = "hanover",
            scrubRule = "Navy / Black Scrubs",
            doorEntryNote = "US-30 W long-haul float · arrive 15m before first patient ($0.76/mi)",
            parkingNote = "Surface lot staff row",
            breakroomNote = "Fridge + microwave in staff kitchen",
            chartingWifiNote = "DP Staff Wi-Fi · sync specimen log before end-of-day wrap",
            leadContactNote = "Hanover Lead MA",
        ),
    )

    fun defaultForClinic(clinicId: String): ClinicArrivalVaultEntry =
        PRESETS[clinicId] ?: ClinicArrivalVaultEntry(clinicId = clinicId)

    fun parseVault(rawJson: String?): Map<String, ClinicArrivalVaultEntry> {
        val out = LinkedHashMap<String, ClinicArrivalVaultEntry>()
        PRESETS.forEach { (k, v) -> out[k] = v }
        if (rawJson.isNullOrBlank()) return out
        for (obj in Wave10JsonCodec.splitTopLevelObjects(rawJson)) {
            val cid = Wave10JsonCodec.getString(obj, "clinicId").trim()
            if (cid.isBlank()) continue
            val def = defaultForClinic(cid)
            out[cid] = ClinicArrivalVaultEntry(
                clinicId = cid,
                scrubRule = Wave10JsonCodec.getString(obj, "scrubRule", def.scrubRule),
                doorEntryNote = Wave10JsonCodec.getString(obj, "doorEntryNote", def.doorEntryNote),
                parkingNote = Wave10JsonCodec.getString(obj, "parkingNote", def.parkingNote),
                breakroomNote = Wave10JsonCodec.getString(obj, "breakroomNote", def.breakroomNote),
                chartingWifiNote = Wave10JsonCodec.getString(obj, "chartingWifiNote", def.chartingWifiNote),
                leadContactNote = Wave10JsonCodec.getString(obj, "leadContactNote", def.leadContactNote),
            )
        }
        return out
    }

    fun encodeVault(entries: Collection<ClinicArrivalVaultEntry>): String =
        entries.joinToString(",", "[", "]") { e ->
            "{\"clinicId\":\"${Wave10JsonCodec.esc(e.clinicId)}\"," +
                "\"scrubRule\":\"${Wave10JsonCodec.esc(e.scrubRule)}\"," +
                "\"doorEntryNote\":\"${Wave10JsonCodec.esc(e.doorEntryNote)}\"," +
                "\"parkingNote\":\"${Wave10JsonCodec.esc(e.parkingNote)}\"," +
                "\"breakroomNote\":\"${Wave10JsonCodec.esc(e.breakroomNote)}\"," +
                "\"chartingWifiNote\":\"${Wave10JsonCodec.esc(e.chartingWifiNote)}\"," +
                "\"leadContactNote\":\"${Wave10JsonCodec.esc(e.leadContactNote)}\"}"
        }

    fun upsertEntry(
        rawJson: String?,
        updated: ClinicArrivalVaultEntry,
    ): String {
        val map = LinkedHashMap(parseVault(rawJson))
        map[updated.clinicId] = updated
        return encodeVault(map.values)
    }

    fun resolveNextOrTodayShiftClinicId(
        shifts: List<ShiftEntity>,
        todayIso: String,
        fallbackClinicId: String = "exeter",
    ): String {
        val upcoming = shifts
            .filter { it.dateIso >= todayIso }
            .minByOrNull { "${it.dateIso}_${it.startTime}" }
        return upcoming?.clinicId ?: shifts.maxByOrNull { it.dateIso }?.clinicId ?: fallbackClinicId
    }
}

// ============================================================================
// 2. WORK -> CLOCK & SHIFTS: ZERO-PHI DAILY PROCEDURE & SPECIMEN TALLY ENGINE
// ============================================================================

data class DailyClinicProcedureTally(
    val dateIso: String,
    val clinicId: String,
    val biopsies: Int = 0,
    val cryoAssists: Int = 0,
    val excisionsSutures: Int = 0,
    val mohsStages: Int = 0,
    val injectionsPatch: Int = 0,
    val pathologyJarsVerified: Int = 0,
    val notes: String = "",
) {
    val totalAssists: Int
        get() = biopsies + cryoAssists + excisionsSutures + mohsStages + injectionsPatch
}

data class ProcedureVolumeRollup(
    val todayAssists: Int,
    val todayJarsVerified: Int,
    val monthAssists: Int,
    val monthBiopsies: Int,
    val monthCryo: Int,
    val monthExcisionsMohs: Int,
    val monthJarsVerified: Int,
    val ytdAssists: Int,
    val ytdBiopsies: Int,
    val ytdJarsVerified: Int,
    val distinctClinicsSupportedYtd: Int,
)

object ClinicProcedureTallyEngine {
    const val SETTINGS_KEY = "v57ClinicProcedureTalliesJson"

    fun parseRecords(rawJson: String?): List<DailyClinicProcedureTally> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val d = Wave10JsonCodec.getString(obj, "dateIso").trim()
            val cid = Wave10JsonCodec.getString(obj, "clinicId").trim()
            if (d.isBlank() || cid.isBlank()) return@mapNotNull null
            DailyClinicProcedureTally(
                dateIso = d,
                clinicId = cid,
                biopsies = Wave10JsonCodec.getInt(obj, "biopsies", 0).coerceAtLeast(0),
                cryoAssists = Wave10JsonCodec.getInt(obj, "cryoAssists", 0).coerceAtLeast(0),
                excisionsSutures = Wave10JsonCodec.getInt(obj, "excisionsSutures", 0).coerceAtLeast(0),
                mohsStages = Wave10JsonCodec.getInt(obj, "mohsStages", 0).coerceAtLeast(0),
                injectionsPatch = Wave10JsonCodec.getInt(obj, "injectionsPatch", 0).coerceAtLeast(0),
                pathologyJarsVerified = Wave10JsonCodec.getInt(obj, "pathologyJarsVerified", 0).coerceAtLeast(0),
                notes = Wave10JsonCodec.getString(obj, "notes"),
            )
        }.sortedByDescending { it.dateIso }
    }

    fun encodeRecords(records: List<DailyClinicProcedureTally>): String =
        records.sortedByDescending { it.dateIso }.joinToString(",", "[", "]") { r ->
            "{\"dateIso\":\"${Wave10JsonCodec.esc(r.dateIso)}\"," +
                "\"clinicId\":\"${Wave10JsonCodec.esc(r.clinicId)}\"," +
                "\"biopsies\":${r.biopsies.coerceAtLeast(0)}," +
                "\"cryoAssists\":${r.cryoAssists.coerceAtLeast(0)}," +
                "\"excisionsSutures\":${r.excisionsSutures.coerceAtLeast(0)}," +
                "\"mohsStages\":${r.mohsStages.coerceAtLeast(0)}," +
                "\"injectionsPatch\":${r.injectionsPatch.coerceAtLeast(0)}," +
                "\"pathologyJarsVerified\":${r.pathologyJarsVerified.coerceAtLeast(0)}," +
                "\"notes\":\"${Wave10JsonCodec.esc(r.notes)}\"}"
        }

    fun adjustCategory(
        records: List<DailyClinicProcedureTally>,
        dateIso: String,
        clinicId: String,
        category: String, // "biopsies" | "cryo" | "excisions" | "mohs" | "injections" | "jars"
        delta: Int,
        exactOverride: Int? = null,
    ): List<DailyClinicProcedureTally> {
        val existing = records.firstOrNull { it.dateIso == dateIso && it.clinicId == clinicId }
            ?: DailyClinicProcedureTally(dateIso = dateIso, clinicId = clinicId)
        fun nextVal(cur: Int): Int = (exactOverride ?: (cur + delta)).coerceAtLeast(0)
        val updated = when (category) {
            "biopsies" -> existing.copy(biopsies = nextVal(existing.biopsies))
            "cryo" -> existing.copy(cryoAssists = nextVal(existing.cryoAssists))
            "excisions" -> existing.copy(excisionsSutures = nextVal(existing.excisionsSutures))
            "mohs" -> existing.copy(mohsStages = nextVal(existing.mohsStages))
            "injections" -> existing.copy(injectionsPatch = nextVal(existing.injectionsPatch))
            "jars" -> existing.copy(pathologyJarsVerified = nextVal(existing.pathologyJarsVerified))
            else -> existing
        }
        val others = records.filterNot { it.dateIso == dateIso && it.clinicId == clinicId }
        return (listOf(updated) + others).sortedByDescending { it.dateIso }
    }

    fun summarize(
        records: List<DailyClinicProcedureTally>,
        todayIso: String,
    ): ProcedureVolumeRollup {
        val monthPrefix = todayIso.take(7)
        val yearPrefix = todayIso.take(4)
        val todayList = records.filter { it.dateIso == todayIso }
        val monthList = records.filter { it.dateIso.startsWith(monthPrefix) }
        val ytdList = records.filter { it.dateIso.startsWith(yearPrefix) }
        return ProcedureVolumeRollup(
            todayAssists = todayList.sumOf { it.totalAssists },
            todayJarsVerified = todayList.sumOf { it.pathologyJarsVerified },
            monthAssists = monthList.sumOf { it.totalAssists },
            monthBiopsies = monthList.sumOf { it.biopsies },
            monthCryo = monthList.sumOf { it.cryoAssists },
            monthExcisionsMohs = monthList.sumOf { it.excisionsSutures + it.mohsStages },
            monthJarsVerified = monthList.sumOf { it.pathologyJarsVerified },
            ytdAssists = ytdList.sumOf { it.totalAssists },
            ytdBiopsies = ytdList.sumOf { it.biopsies },
            ytdJarsVerified = ytdList.sumOf { it.pathologyJarsVerified },
            distinctClinicsSupportedYtd = ytdList.map { it.clinicId }.distinct().size,
        )
    }

    fun buildAnnualReviewSummary(rollup: ProcedureVolumeRollup, yearLabel: String): String =
        "Travel CCMA Clinical Volume Summary ($yearLabel · Zero-PHI)\n" +
            "• Distinct Dermatology Partners Offices Supported: ${rollup.distinctClinicsSupportedYtd}\n" +
            "• YTD Total Procedure Assists: ${rollup.ytdAssists} (including ${rollup.ytdBiopsies} Biopsies)\n" +
            "• YTD Pathology Specimen Jars Double-Checked & Verified: ${rollup.ytdJarsVerified}\n" +
            "• Current Month Volume: ${rollup.monthAssists} procedure assists (${rollup.monthBiopsies} biopsies, ${rollup.monthCryo} LN2 cryo, ${rollup.monthExcisionsMohs} excisions/Mohs, ${rollup.monthJarsVerified} verified jars)"
}

// ============================================================================
// 3. DRIVING -> GARAGE & ODO: DUAL-KIA SEASONAL & WEAR-PART LIFECYCLE ENGINE
// ============================================================================

data class KiaWearLifecycleState(
    val vehicleId: String,
    val treadDepth32nds: Int = 8,
    val brakePadMm: Int = 7,
    val batteryInstalledYm: String = "2024-09",
    val wiperReplacedIso: String = "2026-04-15",
    val cabinAirFilterOdo: Int = 30_000,
    val engineAirFilterOdo: Int = 30_000,
    val winterChecklistDonePipe: String = "washer_fluid|reg_ins_card",
)

data class KiaLifecycleAuditReport(
    val state: KiaWearLifecycleState,
    val treadStatusBadge: String, // "HEALTHY" | "WINTER_WATCH" | "PA_FAIL_RISK"
    val brakeStatusBadge: String, // "HEALTHY" | "SERVICE_SOON"
    val batteryAgeMonths: Int,
    val batteryStatusBadge: String, // "STRONG" | "TEST_BEFORE_WINTER" | "REPLACE_SOON"
    val cabinFilterMilesSince: Int,
    val engineFilterMilesSince: Int,
    val winterDoneCount: Int,
    val winterTotalCount: Int,
)

object DualKiaSeasonalLifecycleEngine {
    fun settingKey(vehicleId: String): String = "v57KiaLifecycle_$vehicleId"

    val WINTER_CHECKLIST_ITEMS: List<Pair<String, String>> = listOf(
        "washer_fluid" to "-20°F De-Icer Washer Fluid Topped Off",
        "scraper_brush" to "Snow Brush & Ice Scraper in Hatch",
        "tire_psi" to "Cold Tire PSI Checked (33–35 PSI + Spare/Inflator)",
        "jump_pack" to "12V Jump Pack / Cables Charged in Trunk",
        "blanket_kit" to "Emergency Blanket, Flashlight & First-Aid Kit",
        "reg_ins_card" to "Current PA Registration & State Farm Card in Glovebox",
    )

    fun defaultState(vehicleId: String, currentOdo: Int = 36_000): KiaWearLifecycleState =
        if (vehicleId == "kia-2016") {
            KiaWearLifecycleState(
                vehicleId = vehicleId,
                treadDepth32nds = 7,
                brakePadMm = 6,
                batteryInstalledYm = "2024-10",
                wiperReplacedIso = "2026-03-20",
                cabinAirFilterOdo = (currentOdo - 6_000).coerceAtLeast(0),
                engineAirFilterOdo = (currentOdo - 9_000).coerceAtLeast(0),
            )
        } else {
            KiaWearLifecycleState(
                vehicleId = vehicleId,
                treadDepth32nds = 8,
                brakePadMm = 7,
                batteryInstalledYm = "2023-08",
                wiperReplacedIso = "2026-05-01",
                cabinAirFilterOdo = (currentOdo - 5_000).coerceAtLeast(0),
                engineAirFilterOdo = (currentOdo - 8_000).coerceAtLeast(0),
            )
        }

    fun parseState(rawJson: String?, vehicleId: String, currentOdo: Int = 36_000): KiaWearLifecycleState {
        val def = defaultState(vehicleId, currentOdo)
        if (rawJson.isNullOrBlank()) return def
        return KiaWearLifecycleState(
            vehicleId = vehicleId,
            treadDepth32nds = Wave10JsonCodec.getInt(rawJson, "treadDepth32nds", def.treadDepth32nds).coerceIn(1, 12),
            brakePadMm = Wave10JsonCodec.getInt(rawJson, "brakePadMm", def.brakePadMm).coerceIn(1, 12),
            batteryInstalledYm = Wave10JsonCodec.getString(rawJson, "batteryInstalledYm", def.batteryInstalledYm),
            wiperReplacedIso = Wave10JsonCodec.getString(rawJson, "wiperReplacedIso", def.wiperReplacedIso),
            cabinAirFilterOdo = Wave10JsonCodec.getInt(rawJson, "cabinAirFilterOdo", def.cabinAirFilterOdo).coerceAtLeast(0),
            engineAirFilterOdo = Wave10JsonCodec.getInt(rawJson, "engineAirFilterOdo", def.engineAirFilterOdo).coerceAtLeast(0),
            winterChecklistDonePipe = Wave10JsonCodec.getString(rawJson, "winterChecklistDonePipe", def.winterChecklistDonePipe),
        )
    }

    fun encodeState(s: KiaWearLifecycleState): String =
        "{\"vehicleId\":\"${Wave10JsonCodec.esc(s.vehicleId)}\"," +
            "\"treadDepth32nds\":${s.treadDepth32nds.coerceIn(1, 12)}," +
            "\"brakePadMm\":${s.brakePadMm.coerceIn(1, 12)}," +
            "\"batteryInstalledYm\":\"${Wave10JsonCodec.esc(s.batteryInstalledYm)}\"," +
            "\"wiperReplacedIso\":\"${Wave10JsonCodec.esc(s.wiperReplacedIso)}\"," +
            "\"cabinAirFilterOdo\":${s.cabinAirFilterOdo.coerceAtLeast(0)}," +
            "\"engineAirFilterOdo\":${s.engineAirFilterOdo.coerceAtLeast(0)}," +
            "\"winterChecklistDonePipe\":\"${Wave10JsonCodec.esc(s.winterChecklistDonePipe)}\"}"

    fun toggleChecklistItem(state: KiaWearLifecycleState, itemKey: String): KiaWearLifecycleState {
        val set = state.winterChecklistDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (!set.add(itemKey)) set.remove(itemKey)
        return state.copy(winterChecklistDonePipe = set.joinToString("|"))
    }

    fun audit(
        state: KiaWearLifecycleState,
        currentOdometer: Int,
        todayIso: String = LocalDate.now().toString(),
    ): KiaLifecycleAuditReport {
        val treadBadge = when {
            state.treadDepth32nds <= 2 -> "PA_FAIL_RISK" // PA State Inspection legal minimum is 2/32"
            state.treadDepth32nds <= 4 -> "WINTER_WATCH"
            else -> "HEALTHY"
        }
        val brakeBadge = if (state.brakePadMm <= 3) "SERVICE_SOON" else "HEALTHY"
        val batteryMonths = runCatching {
            val installed = YearMonth.parse(state.batteryInstalledYm.take(7))
            val nowYm = YearMonth.parse(todayIso.take(7))
            ChronoUnit.MONTHS.between(installed, nowYm).toInt().coerceAtLeast(0)
        }.getOrDefault(24)
        val batteryBadge = when {
            batteryMonths >= 48 -> "REPLACE_SOON"
            batteryMonths >= 36 -> "TEST_BEFORE_WINTER"
            else -> "STRONG"
        }
        val doneSet = state.winterChecklistDonePipe.split("|").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val validKeys = WINTER_CHECKLIST_ITEMS.map { it.first }.toSet()
        return KiaLifecycleAuditReport(
            state = state,
            treadStatusBadge = treadBadge,
            brakeStatusBadge = brakeBadge,
            batteryAgeMonths = batteryMonths,
            batteryStatusBadge = batteryBadge,
            cabinFilterMilesSince = (currentOdometer - state.cabinAirFilterOdo).coerceAtLeast(0),
            engineFilterMilesSince = (currentOdometer - state.engineAirFilterOdo).coerceAtLeast(0),
            winterDoneCount = doneSet.count { it in validKeys },
            winterTotalCount = WINTER_CHECKLIST_ITEMS.size,
        )
    }
}

// ============================================================================
// 4. SCOUTING -> OUTDOOR: CAMPOUT DUTY ROSTER & PATROL GRUB PLANNER ENGINE
// ============================================================================

data class CampoutDutyAndGrubPlan(
    val id: String = "campgrub-${UUID.randomUUID().toString().take(8)}",
    val eventName: String = "Hawk Mountain Weekend Campout",
    val campground: String = "Hawk Mountain Scout Reservation (HMSR)",
    val weekendDateIso: String = LocalDate.now().plusDays(14).toString(),
    val headcount: Int = 8,
    val totalGrubBudgetUsd: Double = 120.0,
    val fridayCrackerBarrel: String = "Cheese, crackers, pepperoni & hot cocoa",
    val saturdayBreakfast: String = "Pancakes, sausage links & fruit",
    val saturdayLunch: String = "Trail subs, chips, apples & trail mix",
    val saturdayDinner: String = "Dutch-oven chili, cornbread & cobbler",
    val sundayBreakfast: String = "Oatmeal packets, bagels & camp breakdown",
    val headCook: String = "Patrol Cook Rotation",
    val cleanupCrew: String = "3-Bucket Wash Crew (Hot Wash / Rinse / Sanitize)",
    val waterAndFiremn: String = "Firem'n Chit & Water Jug Crew",
    val groceryItemsPipe: String = "Ground beef / turkey||Chili beans & diced tomatoes||Cornbread mix||Pancake mix & syrup||Sub rolls & deli meat||Apples & trail mix",
    val packedGroceryPipe: String = "",
) {
    val perScoutFeeUsd: Double
        get() = roundUsdV57(totalGrubBudgetUsd.coerceAtLeast(0.0) / headcount.coerceAtLeast(1))

    fun groceryItems(): List<String> =
        groceryItemsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }

    fun packedSet(): Set<String> =
        packedGroceryPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

object CampoutDutyAndGrubPlannerEngine {
    const val SETTINGS_KEY = "v57CampoutGrubPlansJson"

    fun parsePlans(rawJson: String?): List<CampoutDutyAndGrubPlan> {
        if (rawJson.isNullOrBlank()) return listOf(CampoutDutyAndGrubPlan(id = "campgrub-default"))
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id").ifBlank { "campgrub-${UUID.randomUUID().toString().take(6)}" }
            val name = Wave10JsonCodec.getString(obj, "eventName").trim()
            if (name.isBlank()) return@mapNotNull null
            CampoutDutyAndGrubPlan(
                id = id,
                eventName = name,
                campground = Wave10JsonCodec.getString(obj, "campground", "Hawk Mountain Scout Reservation"),
                weekendDateIso = Wave10JsonCodec.getString(obj, "weekendDateIso"),
                headcount = Wave10JsonCodec.getInt(obj, "headcount", 8).coerceAtLeast(1),
                totalGrubBudgetUsd = Wave10JsonCodec.getDouble(obj, "totalGrubBudgetUsd", 120.0).coerceAtLeast(0.0),
                fridayCrackerBarrel = Wave10JsonCodec.getString(obj, "fridayCrackerBarrel"),
                saturdayBreakfast = Wave10JsonCodec.getString(obj, "saturdayBreakfast"),
                saturdayLunch = Wave10JsonCodec.getString(obj, "saturdayLunch"),
                saturdayDinner = Wave10JsonCodec.getString(obj, "saturdayDinner"),
                sundayBreakfast = Wave10JsonCodec.getString(obj, "sundayBreakfast"),
                headCook = Wave10JsonCodec.getString(obj, "headCook"),
                cleanupCrew = Wave10JsonCodec.getString(obj, "cleanupCrew"),
                waterAndFiremn = Wave10JsonCodec.getString(obj, "waterAndFiremn"),
                groceryItemsPipe = Wave10JsonCodec.getString(obj, "groceryItemsPipe"),
                packedGroceryPipe = Wave10JsonCodec.getString(obj, "packedGroceryPipe"),
            )
        }
        return parsed.ifEmpty { listOf(CampoutDutyAndGrubPlan(id = "campgrub-default")) }
    }

    fun encodePlans(plans: List<CampoutDutyAndGrubPlan>): String =
        plans.joinToString(",", "[", "]") { p ->
            "{\"id\":\"${Wave10JsonCodec.esc(p.id)}\"," +
                "\"eventName\":\"${Wave10JsonCodec.esc(p.eventName)}\"," +
                "\"campground\":\"${Wave10JsonCodec.esc(p.campground)}\"," +
                "\"weekendDateIso\":\"${Wave10JsonCodec.esc(p.weekendDateIso)}\"," +
                "\"headcount\":${p.headcount.coerceAtLeast(1)}," +
                "\"totalGrubBudgetUsd\":${roundUsdV57(p.totalGrubBudgetUsd)}," +
                "\"fridayCrackerBarrel\":\"${Wave10JsonCodec.esc(p.fridayCrackerBarrel)}\"," +
                "\"saturdayBreakfast\":\"${Wave10JsonCodec.esc(p.saturdayBreakfast)}\"," +
                "\"saturdayLunch\":\"${Wave10JsonCodec.esc(p.saturdayLunch)}\"," +
                "\"saturdayDinner\":\"${Wave10JsonCodec.esc(p.saturdayDinner)}\"," +
                "\"sundayBreakfast\":\"${Wave10JsonCodec.esc(p.sundayBreakfast)}\"," +
                "\"headCook\":\"${Wave10JsonCodec.esc(p.headCook)}\"," +
                "\"cleanupCrew\":\"${Wave10JsonCodec.esc(p.cleanupCrew)}\"," +
                "\"waterAndFiremn\":\"${Wave10JsonCodec.esc(p.waterAndFiremn)}\"," +
                "\"groceryItemsPipe\":\"${Wave10JsonCodec.esc(p.groceryItemsPipe)}\"," +
                "\"packedGroceryPipe\":\"${Wave10JsonCodec.esc(p.packedGroceryPipe)}\"}"
        }

    fun toggleGroceryBought(plan: CampoutDutyAndGrubPlan, item: String): CampoutDutyAndGrubPlan {
        val set = plan.packedSet().toMutableSet()
        if (!set.add(item)) set.remove(item)
        return plan.copy(packedGroceryPipe = set.joinToString("||"))
    }

    fun addGroceryItem(plan: CampoutDutyAndGrubPlan, newItem: String): CampoutDutyAndGrubPlan {
        val clean = newItem.replace("||", " ").trim()
        if (clean.isBlank()) return plan
        val next = (plan.groceryItems() + clean).distinct()
        return plan.copy(groceryItemsPipe = next.joinToString("||"))
    }

    fun buildShareableDutyAndGrubSheet(plan: CampoutDutyAndGrubPlan): String =
        "⚜️ ${plan.eventName} (${plan.campground} · ${plan.weekendDateIso})\n" +
            "Headcount: ${plan.headcount} Scouts/Scouters · Total Grub: $${String.format(Locale.US, "%.2f", plan.totalGrubBudgetUsd)} ($${String.format(Locale.US, "%.2f", plan.perScoutFeeUsd)}/person)\n" +
            "Menu:\n" +
            "• Fri Cracker Barrel: ${plan.fridayCrackerBarrel}\n" +
            "• Sat Breakfast: ${plan.saturdayBreakfast}\n" +
            "• Sat Lunch: ${plan.saturdayLunch}\n" +
            "• Sat Dinner: ${plan.saturdayDinner}\n" +
            "• Sun Breakfast: ${plan.sundayBreakfast}\n" +
            "Duty Roster:\n" +
            "• Head Cook: ${plan.headCook}\n" +
            "• 3-Bucket Cleanup: ${plan.cleanupCrew}\n" +
            "• Water & Firem'n: ${plan.waterAndFiremn}"
}

// ============================================================================
// 5. FAMILY -> SPORTS: AUBREE & CHASE GEAR BAG, JERSEY & INSTRUMENT READINESS
// ============================================================================

data class YouthGearBagLocker(
    val id: String,
    val childKey: String, // "aubree" | "chase"
    val bagTitle: String,
    val jerseyOrUniformLabel: String,
    val shoeOrCleatSize: String,
    val equipmentSpecNote: String,
    val itemsPipe: String,
    val packedItemsPipe: String = "",
) {
    fun items(): List<String> = itemsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }
    fun packedSet(): Set<String> = packedItemsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()
    val packedCount: Int get() = items().count { it in packedSet() }
    val isReadyToRoll: Boolean get() = items().isNotEmpty() && packedCount == items().size
}

object YouthGearAndUniformReadinessEngine {
    const val SETTINGS_KEY = "v57YouthGearLockersJson"

    val DEFAULT_LOCKERS: List<YouthGearBagLocker> = listOf(
        YouthGearBagLocker(
            id = "aubree-softball",
            childKey = "aubree",
            bagTitle = "Aubree · Fastpitch Softball Game Bag",
            jerseyOrUniformLabel = "Home/Away Jersey + Belt & Softball Pants",
            shoeOrCleatSize = "Softball Cleats + Turf Sneakers",
            equipmentSpecNote = "Fielding Glove, Batting Helmet w/ Mask, Bat & Batting Gloves",
            itemsPipe = "Game Jersey & Softball Pants||Cleats & Team Socks||Glove & Batting Helmet||Bat & Batting Gloves||Filled Water Jug & Hair Ties",
        ),
        YouthGearBagLocker(
            id = "aubree-band",
            childKey = "aubree",
            bagTitle = "Aubree · Marching Band Performance Kit",
            jerseyOrUniformLabel = "Band Uniform, Shako/Plume & Gauntlets",
            shoeOrCleatSize = "Black Marching Shoes + Tall Black Socks",
            equipmentSpecNote = "Instrument, Lyre, Flip Folder & Show Music",
            itemsPipe = "Instrument & Mouthpiece/Reeds||Flip Folder & Lyre||Black Marching Shoes & Tall Black Socks||Band Show Shirt & Garment Bag||Water Bottle for Stands",
        ),
        YouthGearBagLocker(
            id = "chase-baseball",
            childKey = "chase",
            bagTitle = "Chase · Baseball Game & Practice Bag",
            jerseyOrUniformLabel = "Team Jersey, Hat, Belt & Baseball Pants",
            shoeOrCleatSize = "Molded Baseball Cleats",
            equipmentSpecNote = "Glove, USA Bat, Helmet & Protective Cup",
            itemsPipe = "Game Jersey, Hat & Baseball Pants||Baseball Cleats & Belt||Fielding Glove & Batting Helmet||Bat & Batting Gloves||Water Jug & Sunflower/Snack",
        ),
        YouthGearBagLocker(
            id = "chase-football",
            childKey = "chase",
            bagTitle = "Chase & Chad · Youth Football & BICYFL Sideline Kit",
            jerseyOrUniformLabel = "Game/Practice Jersey + Integrated Pads",
            shoeOrCleatSize = "Football Cleats + Mouthguard (plus Backup Mouthguard)",
            equipmentSpecNote = "Helmet, Shoulder Pads + Chad's BICYFL Scorebook/Clipboard",
            itemsPipe = "Helmet & Chinstrap||Shoulder Pads & Padded Pants||2 Mouthguards & Cleats||Water Bottle||BICYFL Scorekeeping Clipboard & Extra Pens",
        ),
    )

    fun parseLockers(rawJson: String?): List<YouthGearBagLocker> {
        if (rawJson.isNullOrBlank()) return DEFAULT_LOCKERS
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id").trim()
            val title = Wave10JsonCodec.getString(obj, "bagTitle").trim()
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            YouthGearBagLocker(
                id = id,
                childKey = Wave10JsonCodec.getString(obj, "childKey", "aubree"),
                bagTitle = title,
                jerseyOrUniformLabel = Wave10JsonCodec.getString(obj, "jerseyOrUniformLabel"),
                shoeOrCleatSize = Wave10JsonCodec.getString(obj, "shoeOrCleatSize"),
                equipmentSpecNote = Wave10JsonCodec.getString(obj, "equipmentSpecNote"),
                itemsPipe = Wave10JsonCodec.getString(obj, "itemsPipe"),
                packedItemsPipe = Wave10JsonCodec.getString(obj, "packedItemsPipe"),
            )
        }
        return parsed.ifEmpty { DEFAULT_LOCKERS }
    }

    fun encodeLockers(lockers: List<YouthGearBagLocker>): String =
        lockers.joinToString(",", "[", "]") { l ->
            "{\"id\":\"${Wave10JsonCodec.esc(l.id)}\"," +
                "\"childKey\":\"${Wave10JsonCodec.esc(l.childKey)}\"," +
                "\"bagTitle\":\"${Wave10JsonCodec.esc(l.bagTitle)}\"," +
                "\"jerseyOrUniformLabel\":\"${Wave10JsonCodec.esc(l.jerseyOrUniformLabel)}\"," +
                "\"shoeOrCleatSize\":\"${Wave10JsonCodec.esc(l.shoeOrCleatSize)}\"," +
                "\"equipmentSpecNote\":\"${Wave10JsonCodec.esc(l.equipmentSpecNote)}\"," +
                "\"itemsPipe\":\"${Wave10JsonCodec.esc(l.itemsPipe)}\"," +
                "\"packedItemsPipe\":\"${Wave10JsonCodec.esc(l.packedItemsPipe)}\"}"
        }

    fun togglePackedItem(locker: YouthGearBagLocker, item: String): YouthGearBagLocker {
        val set = locker.packedSet().toMutableSet()
        if (!set.add(item)) set.remove(item)
        return locker.copy(packedItemsPipe = set.joinToString("||"))
    }

    fun packAllOrReset(locker: YouthGearBagLocker, packAll: Boolean): YouthGearBagLocker =
        locker.copy(packedItemsPipe = if (packAll) locker.items().joinToString("||") else "")

    fun addBagItem(locker: YouthGearBagLocker, newItem: String): YouthGearBagLocker {
        val clean = newItem.replace("||", " ").trim()
        if (clean.isBlank()) return locker
        val next = (locker.items() + clean).distinct()
        return locker.copy(itemsPipe = next.joinToString("||"))
    }
}

// ============================================================================
// 6. FAMILY -> MEALS & DUES / TODAY: HOUSEHOLD RECURRING BILLS & AUTOPAY ENGINE
// ============================================================================

data class HouseholdRecurringBill(
    val id: String = "bill-${UUID.randomUUID().toString().take(8)}",
    val title: String,
    val category: String = "Utilities & Home",
    val amountUsd: Double,
    val dueDayOfMonth: Int = 15,
    val isAutoPay: Boolean = true,
    val lastPaidYm: String = "",
    val notes: String = "",
)

data class HouseholdBillsDigest(
    val currentYm: String,
    val totalMonthlyUsd: Double,
    val paidThisMonthUsd: Double,
    val remainingThisMonthUsd: Double,
    val autoPayMonthlyUsd: Double,
    val manualPayRemainingUsd: Double,
    val dueWithin14DaysCount: Int,
)

object HouseholdBillsAndAutopayEngine {
    const val SETTINGS_KEY = "v57HouseholdBillsJson"

    val DEFAULT_BILLS: List<HouseholdRecurringBill> = listOf(
        HouseholdRecurringBill(
            id = "bill-state-farm",
            title = "State Farm Auto Insurance (Dual Kia Soul Policy)",
            category = "Auto & Insurance",
            amountUsd = 185.00,
            dueDayOfMonth = 28,
            isAutoPay = true,
            notes = "Monthly billing · 6-Mo Policy Term 8/28/2026 → 2/28/2027",
        ),
        HouseholdRecurringBill(
            id = "bill-electric",
            title = "Electric & Home Heating / Utility",
            category = "Utilities & Home",
            amountUsd = 165.00,
            dueDayOfMonth = 12,
            isAutoPay = true,
            notes = "Birdsboro 19508 monthly utility cycle",
        ),
        HouseholdRecurringBill(
            id = "bill-internet-mobile",
            title = "Home Fiber/Cable Internet & Family Mobile",
            category = "Internet & Mobile",
            amountUsd = 145.00,
            dueDayOfMonth = 18,
            isAutoPay = true,
            notes = "Pixel + Alyssa iPhone 15 Plus & home Wi-Fi",
        ),
        HouseholdRecurringBill(
            id = "bill-activities",
            title = "Kids' Band, Sports & Scouting Monthly Reserve",
            category = "Family & Youth",
            amountUsd = 75.00,
            dueDayOfMonth = 5,
            isAutoPay = false,
            notes = "Aubree & Chase tournament / campout reserve",
        ),
    )

    fun parseBills(rawJson: String?): List<HouseholdRecurringBill> {
        if (rawJson.isNullOrBlank()) return DEFAULT_BILLS
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id").ifBlank { "bill-${UUID.randomUUID().toString().take(6)}" }
            val title = Wave10JsonCodec.getString(obj, "title").trim()
            if (title.isBlank()) return@mapNotNull null
            HouseholdRecurringBill(
                id = id,
                title = title,
                category = Wave10JsonCodec.getString(obj, "category", "Utilities & Home"),
                amountUsd = roundUsdV57(Wave10JsonCodec.getDouble(obj, "amountUsd", 0.0).coerceAtLeast(0.0)),
                dueDayOfMonth = Wave10JsonCodec.getInt(obj, "dueDayOfMonth", 15).coerceIn(1, 31),
                isAutoPay = Regex("\"isAutoPay\"\\s*:\\s*(true|false)").find(obj)?.groupValues?.get(1)?.toBooleanStrictOrNull() ?: true,
                lastPaidYm = Wave10JsonCodec.getString(obj, "lastPaidYm"),
                notes = Wave10JsonCodec.getString(obj, "notes"),
            )
        }
        return parsed.ifEmpty { DEFAULT_BILLS }.sortedBy { it.dueDayOfMonth }
    }

    fun encodeBills(bills: List<HouseholdRecurringBill>): String =
        bills.sortedBy { it.dueDayOfMonth }.joinToString(",", "[", "]") { b ->
            "{\"id\":\"${Wave10JsonCodec.esc(b.id)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(b.title)}\"," +
                "\"category\":\"${Wave10JsonCodec.esc(b.category)}\"," +
                "\"amountUsd\":${roundUsdV57(b.amountUsd)}," +
                "\"dueDayOfMonth\":${b.dueDayOfMonth.coerceIn(1, 31)}," +
                "\"isAutoPay\":${b.isAutoPay}," +
                "\"lastPaidYm\":\"${Wave10JsonCodec.esc(b.lastPaidYm)}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(b.notes)}\"}"
        }

    fun togglePaidForMonth(
        bills: List<HouseholdRecurringBill>,
        billId: String,
        targetYm: String,
    ): List<HouseholdRecurringBill> =
        bills.map { b ->
            if (b.id == billId) {
                b.copy(lastPaidYm = if (b.lastPaidYm == targetYm) "" else targetYm)
            } else b
        }

    fun adjustBillAmount(
        bills: List<HouseholdRecurringBill>,
        billId: String,
        deltaUsd: Double,
        exactOverrideUsd: Double? = null,
    ): List<HouseholdRecurringBill> =
        bills.map { b ->
            if (b.id == billId) {
                val nextAmt = roundUsdV57((exactOverrideUsd ?: (b.amountUsd + deltaUsd)).coerceAtLeast(0.0))
                b.copy(amountUsd = nextAmt)
            } else b
        }

    fun evaluateDigest(
        bills: List<HouseholdRecurringBill>,
        todayIso: String = LocalDate.now().toString(),
    ): HouseholdBillsDigest {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val ym = today.toString().take(7)
        val total = roundUsdV57(bills.sumOf { it.amountUsd })
        val paid = roundUsdV57(bills.filter { it.lastPaidYm == ym }.sumOf { it.amountUsd })
        val unpaidList = bills.filter { it.lastPaidYm != ym }
        val remaining = roundUsdV57(unpaidList.sumOf { it.amountUsd })
        val autoPayTotal = roundUsdV57(bills.filter { it.isAutoPay }.sumOf { it.amountUsd })
        val manualRemaining = roundUsdV57(unpaidList.filter { !it.isAutoPay }.sumOf { it.amountUsd })

        val due14Count = unpaidList.count { bill ->
            val ymObj = YearMonth.from(today)
            val thisMonthDue = ymObj.atDay(bill.dueDayOfMonth.coerceAtMost(ymObj.lengthOfMonth()))
            val nextDate = if (thisMonthDue.isBefore(today)) {
                val nextYm = ymObj.plusMonths(1)
                nextYm.atDay(bill.dueDayOfMonth.coerceAtMost(nextYm.lengthOfMonth()))
            } else thisMonthDue
            val daysAway = ChronoUnit.DAYS.between(today, nextDate)
            daysAway in 0..14
        }

        return HouseholdBillsDigest(
            currentYm = ym,
            totalMonthlyUsd = total,
            paidThisMonthUsd = paid,
            remainingThisMonthUsd = remaining,
            autoPayMonthlyUsd = autoPayTotal,
            manualPayRemainingUsd = manualRemaining,
            dueWithin14DaysCount = due14Count,
        )
    }
}
