package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 · WAVES 6–9 (v7.1.0 → v7.4.0 · Build 70400)
// 100% Pure Kotlin (zero org.json dependency for JVM JUnit compatibility)
//   - Wave 6 (v7.1.0): Carpool Matrix, Paystub Mileage Variance Alert,
//     Zero-PHI Biopsy/Formalin Counter, >30d Blue-Card Aging YPT Alert,
//     PA Winter Salt-Wash Rust-Guard, CFB 27 Portal & Madden 27 53-Man Cutdown,
//     Android Auto Evening Kids' Pickup & Practice Field Drawer.
//   - Wave 7 (v7.2.0): Shared Pantry/Freezer/Bulk Par Tracker, 51-Clinic Access
//     Quick Strip, Kids' Merit Badge Pamphlet Progress, Corridor Gas Spread &
//     Top-Tier Log, Open-World Collectibles (Spider-Man / Hogwarts / Jedi),
//     Android Auto 1-Tap "Running 10 Min Late from Clinic" Co-Captain Flag.
//   - Wave 8 (v7.3.0): Kids' Routine Streaks, Zero-PHI LN2 Cryo & Room Stocking,
//     Holiday Pay & OT Optimizer ($21.96 / $32.94), Frontier Voice-to-Bullet
//     Commissioner Formatter, Dual-Kia Wiper/Cabin/Bulb Lifespan, Jurassic World
//     Evolution 1–3 Park Architect, Android Auto Hawk Mountain #528 / HMSR Sites.
//   - Wave 9 (v7.4.0): 19508 Home Filter/Softener/Smoke/HVAC Log, 1-Tap Lunch
//     Break Countdown w/ Pixel Watch 4 3-Min Buzz, Kittatinny Lodge #5 Patch
//     Trading Inventory, Tire PSI Cold-Snap Drop Calculator, Watch Dogs 2 & 3 +
//     Philly Big-3 Franchises (MLB 26 Phillies, NBA 2K Sixers, NHL Flyers),
//     Android Auto First-Ignition Morning Weather-Adjusted Leave-By Countdown.
// ============================================================================

private fun roundCentsV74(v: Double): Double = (v * 100.0).roundToInt() / 100.0
private fun roundTenthV74(v: Double): Double = (v * 10.0).roundToInt() / 10.0

private fun getBoolV74(raw: String, field: String, default: Boolean): Boolean {
    val m = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(raw) ?: return default
    return m.groupValues[1] == "true"
}

private fun extractArraySliceV74(rawJson: String, field: String): String {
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

private fun parseStringArrayV74(arraySlice: String): List<String> {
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

private fun encodeStringArrayV74(items: List<String>): String =
    items.joinToString(prefix = "[", postfix = "]", separator = ",") { "\"${Wave10JsonCodec.esc(it)}\"" }

// ============================================================================
// WAVE 6.1 · FAMILY CARPOOL WHO-DRIVES-WHO MATRIX (2-Way Co-Captain Synced)
// ============================================================================

data class CarpoolMatrixSlot(
    val id: String,
    val dayLabel: String,
    val youthName: String,
    val activityName: String,
    val timeWindow: String,
    val fieldOrSite: String,
    val dropoffDriver: String,
    val pickupDriver: String,
)

object FamilyCarpoolMatrixEngine {
    const val SETTINGS_KEY = "v74FamilyCarpoolMatrixJson"
    val DRIVERS = listOf("Chad · 2023 Kia", "Alyssa · 2016 Kia", "Grandma Donna")

    fun defaultSlots(): List<CarpoolMatrixSlot> = listOf(
        CarpoolMatrixSlot(
            id = "cp-mon-troop",
            dayLabel = "Mon",
            youthName = "Aubree & Chase",
            activityName = "Troop 595 Meeting",
            timeWindow = "7:00 PM – 8:30 PM",
            fieldOrSite = "Birdsboro Troop Meeting Hall, PA 19508",
            dropoffDriver = "Chad · 2023 Kia",
            pickupDriver = "Chad · 2023 Kia",
        ),
        CarpoolMatrixSlot(
            id = "cp-tue-softball",
            dayLabel = "Tue",
            youthName = "Aubree",
            activityName = "Fastpitch Softball Practice",
            timeWindow = "5:30 PM – 7:15 PM",
            fieldOrSite = "Daniel Boone Softball Diamond, Birdsboro PA",
            dropoffDriver = "Alyssa · 2016 Kia",
            pickupDriver = "Chad · 2023 Kia",
        ),
        CarpoolMatrixSlot(
            id = "cp-wed-baseball",
            dayLabel = "Wed",
            youthName = "Chase",
            activityName = "Baseball / BICYFL Practice",
            timeWindow = "5:30 PM – 7:00 PM",
            fieldOrSite = "Rustic Park Athletic Fields, Birdsboro PA",
            dropoffDriver = "Alyssa · 2016 Kia",
            pickupDriver = "Alyssa · 2016 Kia",
        ),
        CarpoolMatrixSlot(
            id = "cp-thu-band",
            dayLabel = "Thu",
            youthName = "Aubree",
            activityName = "Marching Band Rehearsal",
            timeWindow = "6:00 PM – 8:30 PM",
            fieldOrSite = "Daniel Boone Area High School Stadium, Birdsboro PA",
            dropoffDriver = "Grandma Donna",
            pickupDriver = "Chad · 2023 Kia",
        ),
        CarpoolMatrixSlot(
            id = "cp-sat-games",
            dayLabel = "Sat",
            youthName = "Aubree & Chase",
            activityName = "Weekend BICYFL / Diamond Gameday",
            timeWindow = "9:00 AM – 1:00 PM",
            fieldOrSite = "Exeter / Birdsboro Youth Complex, PA",
            dropoffDriver = "Chad · 2023 Kia",
            pickupDriver = "Alyssa · 2016 Kia",
        ),
    )

    fun cycleDriver(current: String): String {
        val idx = DRIVERS.indexOf(current)
        return DRIVERS[(idx + 1) % DRIVERS.size]
    }

    fun parseSlots(rawJson: String?): List<CarpoolMatrixSlot> {
        if (rawJson.isNullOrBlank()) return defaultSlots()
        val arr = extractArraySliceV74(rawJson, "slots").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultSlots()
        return objs.mapIndexed { idx, obj ->
            CarpoolMatrixSlot(
                id = Wave10JsonCodec.getString(obj, "id", "cp-$idx"),
                dayLabel = Wave10JsonCodec.getString(obj, "dayLabel", "Mon"),
                youthName = Wave10JsonCodec.getString(obj, "youthName", "Aubree"),
                activityName = Wave10JsonCodec.getString(obj, "activityName", "Practice"),
                timeWindow = Wave10JsonCodec.getString(obj, "timeWindow", "5:30 PM – 7:00 PM"),
                fieldOrSite = Wave10JsonCodec.getString(obj, "fieldOrSite", "Birdsboro, PA 19508"),
                dropoffDriver = Wave10JsonCodec.getString(obj, "dropoffDriver", DRIVERS[0]),
                pickupDriver = Wave10JsonCodec.getString(obj, "pickupDriver", DRIVERS[1]),
            )
        }
    }

    fun encodeSlots(slots: List<CarpoolMatrixSlot>): String = buildString {
        append("{\"slots\":[")
        slots.forEachIndexed { idx, s ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(s.id)}\",")
            append("\"dayLabel\":\"${Wave10JsonCodec.esc(s.dayLabel)}\",")
            append("\"youthName\":\"${Wave10JsonCodec.esc(s.youthName)}\",")
            append("\"activityName\":\"${Wave10JsonCodec.esc(s.activityName)}\",")
            append("\"timeWindow\":\"${Wave10JsonCodec.esc(s.timeWindow)}\",")
            append("\"fieldOrSite\":\"${Wave10JsonCodec.esc(s.fieldOrSite)}\",")
            append("\"dropoffDriver\":\"${Wave10JsonCodec.esc(s.dropoffDriver)}\",")
            append("\"pickupDriver\":\"${Wave10JsonCodec.esc(s.pickupDriver)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 6.2 · WORK: ANNUAL MILEAGE & PAYSTUB VARIANCE ALERT
// ============================================================================

data class PaystubCheckEntry(
    val id: String,
    val payDateIso: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val paidMileageUsd: Double,
)

data class PaystubVarianceReportRow(
    val entry: PaystubCheckEntry,
    val expectedUsd: Double,
    val varianceUsd: Double,
    val flaggedShort: Boolean,
    val inquiryNote: String,
)

object AnnualMileagePaystubVarianceEngine {
    const val SETTINGS_KEY = "v74PaystubVarianceLedgerJson"

    fun parseEntries(rawJson: String?): List<PaystubCheckEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arr = extractArraySliceV74(rawJson, "entries").ifBlank { rawJson }
        return Wave10JsonCodec.splitTopLevelObjects(arr).mapIndexed { idx, obj ->
            PaystubCheckEntry(
                id = Wave10JsonCodec.getString(obj, "id", "psv-$idx"),
                payDateIso = Wave10JsonCodec.getString(obj, "payDateIso", ""),
                periodStartIso = Wave10JsonCodec.getString(obj, "periodStartIso", ""),
                periodEndIso = Wave10JsonCodec.getString(obj, "periodEndIso", ""),
                paidMileageUsd = Wave10JsonCodec.getDouble(obj, "paidMileageUsd", 0.0),
            )
        }
    }

    fun encodeEntries(entries: List<PaystubCheckEntry>): String = buildString {
        append("{\"entries\":[")
        entries.forEachIndexed { idx, e ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(e.id)}\",")
            append("\"payDateIso\":\"${Wave10JsonCodec.esc(e.payDateIso)}\",")
            append("\"periodStartIso\":\"${Wave10JsonCodec.esc(e.periodStartIso)}\",")
            append("\"periodEndIso\":\"${Wave10JsonCodec.esc(e.periodEndIso)}\",")
            append("\"paidMileageUsd\":${roundCentsV74(e.paidMileageUsd)}")
            append("}")
        }
        append("]}")
    }

    fun computeExpectedWindowMileageUsd(
        shifts: List<ShiftEntity>,
        startIso: String,
        endIso: String,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        interOfficeTransfersRaw: String? = null,
    ): Double {
        val shiftUsd = shifts
            .filter { it.dateIso in startIso..endIso }
            .sumOf { sh ->
                CommuteMath.reimbursementDollars(sh.roundTripMiles, deductionMiles, ratePerMile, sh.clinicId)
            }
        val hopUsd = MissedPunchAndSplitShiftFixerEngine.parseTransfers(interOfficeTransfersRaw)
            .filter { it.dateIso in startIso..endIso }
            .sumOf { MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(it.transferMiles, ratePerMile) }
        return roundCentsV74(shiftUsd + hopUsd)
    }

    fun evaluateEntries(
        entries: List<PaystubCheckEntry>,
        shifts: List<ShiftEntity>,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        interOfficeTransfersRaw: String? = null,
    ): List<PaystubVarianceReportRow> = entries.map { entry ->
        val expected = computeExpectedWindowMileageUsd(
            shifts = shifts,
            startIso = entry.periodStartIso,
            endIso = entry.periodEndIso,
            deductionMiles = deductionMiles,
            ratePerMile = ratePerMile,
            interOfficeTransfersRaw = interOfficeTransfersRaw,
        )
        val variance = roundCentsV74(entry.paidMileageUsd - expected)
        val flagged = variance < -1.50
        val note = String.format(
            Locale.US,
            "Payroll Mileage Inquiry (%s to %s): Logged eligible travel clinics = $%.2f @ $%.2f/mi (-%.1f mi base), deposit received = $%.2f (short $%.2f).",
            entry.periodStartIso,
            entry.periodEndIso,
            expected,
            ratePerMile,
            deductionMiles,
            entry.paidMileageUsd,
            abs(variance),
        )
        PaystubVarianceReportRow(
            entry = entry,
            expectedUsd = expected,
            varianceUsd = variance,
            flaggedShort = flagged,
            inquiryNote = note,
        )
    }
}

// ============================================================================
// WAVE 6.3 · WORK (ZERO-PHI): BIOPSY BOTTLE & FORMALIN LOG RECONCILIATION
// ============================================================================

data class BiopsyFormalinCounterState(
    val dateIso: String,
    val clinicId: String = "exeter",
    val jarsFilled: Int = 0,
    val requisitionLabels: Int = 0,
    val courierBagCount: Int = 0,
    val signedOffTime: String = "",
) {
    val isReconciled: Boolean
        get() = jarsFilled == requisitionLabels && requisitionLabels == courierBagCount
}

object BiopsyFormalinReconciliationEngine {
    const val SETTINGS_KEY = "v74BiopsyFormalinCounterJson"

    fun parseForToday(rawJson: String?, todayIso: String, fallbackClinicId: String = "exeter"): BiopsyFormalinCounterState {
        if (rawJson.isNullOrBlank()) return BiopsyFormalinCounterState(dateIso = todayIso, clinicId = fallbackClinicId)
        val savedDate = Wave10JsonCodec.getString(rawJson, "dateIso", "")
        if (savedDate != todayIso) return BiopsyFormalinCounterState(dateIso = todayIso, clinicId = fallbackClinicId)
        return BiopsyFormalinCounterState(
            dateIso = todayIso,
            clinicId = Wave10JsonCodec.getString(rawJson, "clinicId", fallbackClinicId),
            jarsFilled = Wave10JsonCodec.getInt(rawJson, "jarsFilled", 0).coerceAtLeast(0),
            requisitionLabels = Wave10JsonCodec.getInt(rawJson, "requisitionLabels", 0).coerceAtLeast(0),
            courierBagCount = Wave10JsonCodec.getInt(rawJson, "courierBagCount", 0).coerceAtLeast(0),
            signedOffTime = Wave10JsonCodec.getString(rawJson, "signedOffTime", ""),
        )
    }

    fun encode(st: BiopsyFormalinCounterState): String = buildString {
        append("{")
        append("\"dateIso\":\"${Wave10JsonCodec.esc(st.dateIso)}\",")
        append("\"clinicId\":\"${Wave10JsonCodec.esc(st.clinicId)}\",")
        append("\"jarsFilled\":${st.jarsFilled},")
        append("\"requisitionLabels\":${st.requisitionLabels},")
        append("\"courierBagCount\":${st.courierBagCount},")
        append("\"signedOffTime\":\"${Wave10JsonCodec.esc(st.signedOffTime)}\"")
        append("}")
    }
}

// ============================================================================
// WAVE 6.4 · SCOUTING: MBC ACTIVE BLUE-CARD PIPELINE AGING ALERT (>30 DAYS)
// ============================================================================

data class BlueCardAgingScoutAlert(
    val progress: ScoutProgressEntity,
    val badgeName: String,
    val lastTouchIso: String,
    val daysInactive: Int,
    val isAging30Plus: Boolean,
    val yptSafeNudgeDraft: String,
)

object BlueCardPipelineAgingAlertEngine {
    const val SETTINGS_KEY = "v74BlueCardAgingNudgesJson"

    fun parseTouchMap(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        Regex("\"([^\"]+)\"\\s*:\\s*\"([^\"]+)\"").findAll(rawJson).forEach { m ->
            out[m.groupValues[1]] = m.groupValues[2]
        }
        return out
    }

    fun encodeTouchMap(map: Map<String, String>): String =
        map.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            "\"${Wave10JsonCodec.esc(k)}\":\"${Wave10JsonCodec.esc(v)}\""
        }

    fun evaluatePipeline(
        todayIso: String,
        scoutProgress: List<ScoutProgressEntity>,
        meritBadges: List<MeritBadgeEntity>,
        mbSessions: List<MbSessionEntity>,
        touchOverrides: Map<String, String>,
    ): List<BlueCardAgingScoutAlert> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val badgeMap = meritBadges.associateBy { it.id }
        return scoutProgress
            .filter { !it.status.equals("Completed", ignoreCase = true) }
            .map { sp ->
                val latestSessionIso = mbSessions
                    .filter { it.badgeId == sp.badgeId && it.scoutName.equals(sp.scoutName, ignoreCase = true) }
                    .maxOfOrNull { it.dateIso }
                val rawUpdatedIso = if (sp.updatedAt > 0L) {
                    runCatching {
                        java.time.Instant.ofEpochMilli(sp.updatedAt)
                            .atZone(java.time.ZoneOffset.UTC)
                            .toLocalDate()
                            .toString()
                    }.getOrNull()
                } else null
                val lastIso = touchOverrides[sp.id]
                    ?: latestSessionIso
                    ?: rawUpdatedIso
                    ?: today.minusDays(35).toString()
                val lastLd = runCatching { LocalDate.parse(lastIso) }.getOrDefault(today.minusDays(35))
                val days = ChronoUnit.DAYS.between(lastLd, today).toInt().coerceAtLeast(0)
                val bName = badgeMap[sp.badgeId]?.name ?: sp.badgeId
                val draft = "Hi ${sp.scoutName} (cc: Parent/Guardian & ${sp.troop} Advancement Chair for Scouting America YPT Two-Deep Youth Protection),\n\n" +
                    "Checking in on your $bName Merit Badge Blue Card! Let me know if you have questions on your remaining requirements or would like to schedule a Mon/Tue evening or Saturday check-in.\n\n" +
                    "Yours in Scouting,\nChad Geist — Merit Badge Counselor, Frontier District / Hawk Mountain Council #528"
                BlueCardAgingScoutAlert(
                    progress = sp,
                    badgeName = bName,
                    lastTouchIso = lastIso,
                    daysInactive = days,
                    isAging30Plus = days >= 30,
                    yptSafeNudgeDraft = draft,
                )
            }
            .sortedByDescending { it.daysInactive }
    }
}

// ============================================================================
// WAVE 6.5 · DRIVING: PA WINTER SALT-WASH & UNDERCARRIAGE RUST-GUARD
// ============================================================================

data class WinterSaltUndercarriageState(
    val kia2023BrineTripsSinceWash: Int = 0,
    val kia2023LastWashIso: String = "",
    val kia2016BrineTripsSinceWash: Int = 0,
    val kia2016LastWashIso: String = "",
) {
    val kia2023WashDue: Boolean get() = kia2023BrineTripsSinceWash >= 3
    val kia2016WashDue: Boolean get() = kia2016BrineTripsSinceWash >= 3
}

object PaWinterSaltUndercarriageEngine {
    const val SETTINGS_KEY = "v74WinterSaltUndercarriageJson"

    fun parse(rawJson: String?, todayIso: String = LocalDate.now().toString()): WinterSaltUndercarriageState {
        if (rawJson.isNullOrBlank()) {
            return WinterSaltUndercarriageState(kia2023LastWashIso = todayIso, kia2016LastWashIso = todayIso)
        }
        return WinterSaltUndercarriageState(
            kia2023BrineTripsSinceWash = Wave10JsonCodec.getInt(rawJson, "kia2023BrineTripsSinceWash", 0).coerceAtLeast(0),
            kia2023LastWashIso = Wave10JsonCodec.getString(rawJson, "kia2023LastWashIso", todayIso),
            kia2016BrineTripsSinceWash = Wave10JsonCodec.getInt(rawJson, "kia2016BrineTripsSinceWash", 0).coerceAtLeast(0),
            kia2016LastWashIso = Wave10JsonCodec.getString(rawJson, "kia2016LastWashIso", todayIso),
        )
    }

    fun encode(st: WinterSaltUndercarriageState): String = buildString {
        append("{")
        append("\"kia2023BrineTripsSinceWash\":${st.kia2023BrineTripsSinceWash},")
        append("\"kia2023LastWashIso\":\"${Wave10JsonCodec.esc(st.kia2023LastWashIso)}\",")
        append("\"kia2016BrineTripsSinceWash\":${st.kia2016BrineTripsSinceWash},")
        append("\"kia2016LastWashIso\":\"${Wave10JsonCodec.esc(st.kia2016LastWashIso)}\"")
        append("}")
    }
}

// ============================================================================
// WAVE 6.6 · PLAYSTATION HUB: CFB 27 TRANSFER PORTAL & MADDEN 27 53-MAN CUTDOWN
// ============================================================================

data class CfbPortalTarget(
    val id: String,
    val playerName: String,
    val position: String,
    val stars: Int,
    val pipelineRegion: String,
    val status: String,
)

data class MaddenCapCutCandidate(
    val id: String,
    val playerName: String,
    val position: String,
    val ovr: Int,
    val capHitMillions: Double,
    val deadCapMillions: Double,
    val decision: String, // KEEP_53 | CUT_SAVE_CAP | PRACTICE_SQUAD
) {
    val netCapSavingsMillions: Double
        get() = roundCentsV74(max(0.0, capHitMillions - deadCapMillions))
}

data class OffseasonPortalAndCutState(
    val portal: List<CfbPortalTarget>,
    val cuts: List<MaddenCapCutCandidate>,
) {
    val totalCapFreedMillions: Double
        get() = roundCentsV74(
            cuts.filter { it.decision != "KEEP_53" }.sumOf { it.netCapSavingsMillions }
        )
}

object Cfb27PortalAndMadden53CutdownEngine {
    const val SETTINGS_KEY = "v74CfbPortalMadden53CutJson"

    fun defaultState(): OffseasonPortalAndCutState = OffseasonPortalAndCutState(
        portal = listOf(
            CfbPortalTarget("pt-1", "J. Vance (Transfer Portal)", "WR", 5, "Pennsylvania (Tier 5)", "Top-3 · Official Visit Week 2"),
            CfbPortalTarget("pt-2", "M. Kowalski (HS / Portal)", "EDGE", 4, "Big Ten East / NJ", "Leading · Hard Sell Pitch Armed"),
        ),
        cuts = listOf(
            MaddenCapCutCandidate("mc-1", "Veteran Depth CB #4", "CB", 76, 6.4, 1.2, "CUT_SAVE_CAP"),
            MaddenCapCutCandidate("mc-2", "Rookie 6th-Rd LB", "MLB", 71, 1.1, 0.2, "KEEP_53"),
            MaddenCapCutCandidate("mc-3", "Developmental Slot WR #6", "WR", 69, 0.95, 0.0, "PRACTICE_SQUAD"),
        ),
    )

    fun cycleDecision(current: String): String {
        val order = listOf("KEEP_53", "CUT_SAVE_CAP", "PRACTICE_SQUAD")
        return order[(order.indexOf(current) + 1) % order.size]
    }

    fun parse(rawJson: String?): OffseasonPortalAndCutState {
        if (rawJson.isNullOrBlank()) return defaultState()
        val def = defaultState()
        val portalObjs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "portal"))
        val cutObjs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "cuts"))
        val portal = if (portalObjs.isEmpty()) def.portal else portalObjs.mapIndexed { idx, obj ->
            CfbPortalTarget(
                id = Wave10JsonCodec.getString(obj, "id", "pt-$idx"),
                playerName = Wave10JsonCodec.getString(obj, "playerName", "Portal Target"),
                position = Wave10JsonCodec.getString(obj, "position", "WR"),
                stars = Wave10JsonCodec.getInt(obj, "stars", 4).coerceIn(2, 5),
                pipelineRegion = Wave10JsonCodec.getString(obj, "pipelineRegion", "Pennsylvania"),
                status = Wave10JsonCodec.getString(obj, "status", "Offered"),
            )
        }
        val cuts = if (cutObjs.isEmpty()) def.cuts else cutObjs.mapIndexed { idx, obj ->
            MaddenCapCutCandidate(
                id = Wave10JsonCodec.getString(obj, "id", "mc-$idx"),
                playerName = Wave10JsonCodec.getString(obj, "playerName", "Bubble Player"),
                position = Wave10JsonCodec.getString(obj, "position", "CB"),
                ovr = Wave10JsonCodec.getInt(obj, "ovr", 73),
                capHitMillions = Wave10JsonCodec.getDouble(obj, "capHitMillions", 2.0),
                deadCapMillions = Wave10JsonCodec.getDouble(obj, "deadCapMillions", 0.5),
                decision = Wave10JsonCodec.getString(obj, "decision", "KEEP_53"),
            )
        }
        return OffseasonPortalAndCutState(portal = portal, cuts = cuts)
    }

    fun encode(st: OffseasonPortalAndCutState): String = buildString {
        append("{\"portal\":[")
        st.portal.forEachIndexed { idx, p ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(p.id)}\",")
            append("\"playerName\":\"${Wave10JsonCodec.esc(p.playerName)}\",")
            append("\"position\":\"${Wave10JsonCodec.esc(p.position)}\",")
            append("\"stars\":${p.stars},")
            append("\"pipelineRegion\":\"${Wave10JsonCodec.esc(p.pipelineRegion)}\",")
            append("\"status\":\"${Wave10JsonCodec.esc(p.status)}\"")
            append("}")
        }
        append("],\"cuts\":[")
        st.cuts.forEachIndexed { idx, c ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(c.id)}\",")
            append("\"playerName\":\"${Wave10JsonCodec.esc(c.playerName)}\",")
            append("\"position\":\"${Wave10JsonCodec.esc(c.position)}\",")
            append("\"ovr\":${c.ovr},")
            append("\"capHitMillions\":${c.capHitMillions},")
            append("\"deadCapMillions\":${c.deadCapMillions},")
            append("\"decision\":\"${Wave10JsonCodec.esc(c.decision)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 7.1 · FAMILY: PANTRY, FREEZER & COSTCO/SAM'S BULK PAR TRACKER (2-Way Synced)
// ============================================================================

data class PantryParItem(
    val id: String,
    val name: String,
    val zone: String, // PANTRY | FREEZER | BULK_CLUB
    val onHand: Int,
    val parTarget: Int,
    val unitLabel: String,
) {
    val isBelowPar: Boolean get() = onHand < parTarget
}

object SharedPantryParLevelEngine {
    const val SETTINGS_KEY = "v74SharedPantryParJson"

    fun defaultItems(): List<PantryParItem> = listOf(
        PantryParItem("pp-1", "Paper Towels (Bulk Pack)", "BULK_CLUB", 6, 8, "rolls"),
        PantryParItem("pp-2", "Chicken Breasts / Tenders", "FREEZER", 2, 4, "bags"),
        PantryParItem("pp-3", "Ground Beef / Turkey (1 lb)", "FREEZER", 1, 4, "packs"),
        PantryParItem("pp-4", "Gatorade / Sideline Sports Drinks", "BULK_CLUB", 1, 2, "cases"),
        PantryParItem("pp-5", "Pasta & Marinara Jars", "PANTRY", 4, 4, "sets"),
        PantryParItem("pp-6", "Coffee Pods / Grounds (19508)", "PANTRY", 1, 2, "boxes"),
    )

    fun parseItems(rawJson: String?): List<PantryParItem> {
        if (rawJson.isNullOrBlank()) return defaultItems()
        val objs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "items").ifBlank { rawJson })
        if (objs.isEmpty()) return defaultItems()
        return objs.mapIndexed { idx, obj ->
            PantryParItem(
                id = Wave10JsonCodec.getString(obj, "id", "pp-$idx"),
                name = Wave10JsonCodec.getString(obj, "name", "Staple"),
                zone = Wave10JsonCodec.getString(obj, "zone", "PANTRY"),
                onHand = Wave10JsonCodec.getInt(obj, "onHand", 0).coerceAtLeast(0),
                parTarget = Wave10JsonCodec.getInt(obj, "parTarget", 2).coerceAtLeast(1),
                unitLabel = Wave10JsonCodec.getString(obj, "unitLabel", "units"),
            )
        }
    }

    fun encodeItems(items: List<PantryParItem>): String = buildString {
        append("{\"items\":[")
        items.forEachIndexed { idx, it ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(it.id)}\",")
            append("\"name\":\"${Wave10JsonCodec.esc(it.name)}\",")
            append("\"zone\":\"${Wave10JsonCodec.esc(it.zone)}\",")
            append("\"onHand\":${it.onHand},")
            append("\"parTarget\":${it.parTarget},")
            append("\"unitLabel\":\"${Wave10JsonCodec.esc(it.unitLabel)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 7.2 · WORK: FLOAT CLINIC PARKING, SUITE-ELEVATOR & RESTROOM CODE STRIP
// ============================================================================

data class ClinicAccessNote(
    val clinicId: String,
    val parkingNote: String = "Staff rear/side lot (free surface parking)",
    val suiteElevatorNote: String = "Main medical entrance · Check suite directory",
    val restroomBreakCode: String = "Ask charge MA / saved on arrival",
)

object FloatClinicAccessQuickStripEngine {
    const val SETTINGS_KEY = "v74FloatClinicAccessStripJson"

    fun parseAll(rawJson: String?): Map<String, ClinicAccessNote> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, ClinicAccessNote>()
        // Supports {"entries":[...]} OR keyed objects {"exeter":{...}}
        val arrSlice = extractArraySliceV74(rawJson, "entries")
        if (arrSlice.isNotBlank()) {
            Wave10JsonCodec.splitTopLevelObjects(arrSlice).forEach { obj ->
                val cid = Wave10JsonCodec.getString(obj, "clinicId", "")
                if (cid.isNotBlank()) {
                    out[cid] = ClinicAccessNote(
                        clinicId = cid,
                        parkingNote = Wave10JsonCodec.getString(obj, "parkingNote", ""),
                        suiteElevatorNote = Wave10JsonCodec.getString(obj, "suiteElevatorNote", ""),
                        restroomBreakCode = Wave10JsonCodec.getString(obj, "restroomBreakCode", ""),
                    )
                }
            }
            return out
        }
        Regex("\"([a-z0-9-]+)\"\\s*:\\s*(\\{[^}]*\\})").findAll(rawJson).forEach { m ->
            val cid = m.groupValues[1]
            val obj = m.groupValues[2]
            out[cid] = ClinicAccessNote(
                clinicId = cid,
                parkingNote = Wave10JsonCodec.getString(obj, "parkingNote", "Staff lot"),
                suiteElevatorNote = Wave10JsonCodec.getString(obj, "suiteElevatorNote", "Main entrance"),
                restroomBreakCode = Wave10JsonCodec.getString(obj, "restroomBreakCode", ""),
            )
        }
        return out
    }

    fun encodeAll(map: Map<String, ClinicAccessNote>): String =
        map.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (cid, note) ->
            "\"${Wave10JsonCodec.esc(cid)}\":{" +
                "\"parkingNote\":\"${Wave10JsonCodec.esc(note.parkingNote)}\"," +
                "\"suiteElevatorNote\":\"${Wave10JsonCodec.esc(note.suiteElevatorNote)}\"," +
                "\"restroomBreakCode\":\"${Wave10JsonCodec.esc(note.restroomBreakCode)}\"}"
        }
}

// ============================================================================
// WAVE 7.3 · SCOUTING: AUBREE & CHASE MERIT BADGE PAMPHLET READING PROGRESS
// ============================================================================

data class PamphletReadingItem(
    val id: String,
    val youthKey: String, // "aubree" | "chase"
    val badgeName: String,
    val chaptersDone: Int,
    val totalChapters: Int,
    val worksheetNote: String,
) {
    val progressPct: Int
        get() = ((chaptersDone.toDouble() / max(1, totalChapters)) * 100.0).roundToInt().coerceIn(0, 100)
}

object KidsPamphletReadingProgressEngine {
    const val SETTINGS_KEY = "v74KidsPamphletProgressJson"

    fun defaultItems(): List<PamphletReadingItem> = listOf(
        PamphletReadingItem("pam-aub-1", "aubree", "Personal Management (Eagle)", 5, 8, "13-week budget log & savings goal worksheet underway"),
        PamphletReadingItem("pam-aub-2", "aubree", "Environmental Science (Eagle)", 4, 6, "Outdoor study plot observations ready for MBC review"),
        PamphletReadingItem("pam-cha-1", "chase", "First Aid (Eagle)", 4, 7, "Home first-aid kit assembled & bandages practiced"),
        PamphletReadingItem("pam-cha-2", "chase", "Camping (Eagle)", 3, 6, "Pack checklist & HMSR camp nights logged"),
    )

    fun parseItems(rawJson: String?): List<PamphletReadingItem> {
        if (rawJson.isNullOrBlank()) return defaultItems()
        val objs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "items").ifBlank { rawJson })
        if (objs.isEmpty()) return defaultItems()
        return objs.mapIndexed { idx, obj ->
            PamphletReadingItem(
                id = Wave10JsonCodec.getString(obj, "id", "pam-$idx"),
                youthKey = Wave10JsonCodec.getString(obj, "youthKey", "aubree"),
                badgeName = Wave10JsonCodec.getString(obj, "badgeName", "Merit Badge"),
                chaptersDone = Wave10JsonCodec.getInt(obj, "chaptersDone", 0).coerceAtLeast(0),
                totalChapters = Wave10JsonCodec.getInt(obj, "totalChapters", 6).coerceAtLeast(1),
                worksheetNote = Wave10JsonCodec.getString(obj, "worksheetNote", ""),
            )
        }
    }

    fun encodeItems(items: List<PamphletReadingItem>): String = buildString {
        append("{\"items\":[")
        items.forEachIndexed { idx, it ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(it.id)}\",")
            append("\"youthKey\":\"${Wave10JsonCodec.esc(it.youthKey)}\",")
            append("\"badgeName\":\"${Wave10JsonCodec.esc(it.badgeName)}\",")
            append("\"chaptersDone\":${it.chaptersDone},")
            append("\"totalChapters\":${it.totalChapters},")
            append("\"worksheetNote\":\"${Wave10JsonCodec.esc(it.worksheetNote)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 7.4 · DRIVING: CORRIDOR GAS STATION PRICE-SPREAD & TOP-TIER FUEL LOG
// ============================================================================

data class CorridorGasStation(
    val id: String,
    val stationName: String,
    val corridorTag: String,
    val pricePerGal: Double,
    val isTopTier: Boolean,
)

object CorridorGasSpreadTopTierEngine {
    const val SETTINGS_KEY = "v74CorridorGasSpreadJson"

    fun defaultStations(): List<CorridorGasStation> = listOf(
        CorridorGasStation("gas-1", "Redner's Quick Shoppe · Birdsboro", "PA-724", 3.19, false),
        CorridorGasStation("gas-2", "Sunoco · Douglassville", "US-422", 3.25, true),
        CorridorGasStation("gas-3", "Costco / Top-Tier · Pottstown/Sanatoga", "US-422", 3.05, true),
        CorridorGasStation("gas-4", "Sheetz / Wawa · Exeter Commons", "US-422 / PA-562", 3.21, false),
        CorridorGasStation("gas-5", "Shell · PA-100 Exton Corridor", "PA-100", 3.34, true),
    )

    fun parseStations(rawJson: String?): List<CorridorGasStation> {
        if (rawJson.isNullOrBlank()) return defaultStations()
        val objs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "stations").ifBlank { rawJson })
        if (objs.isEmpty()) return defaultStations()
        return objs.mapIndexed { idx, obj ->
            CorridorGasStation(
                id = Wave10JsonCodec.getString(obj, "id", "gas-$idx"),
                stationName = Wave10JsonCodec.getString(obj, "stationName", "Station"),
                corridorTag = Wave10JsonCodec.getString(obj, "corridorTag", "US-422"),
                pricePerGal = Wave10JsonCodec.getDouble(obj, "pricePerGal", 3.19),
                isTopTier = getBoolV74(obj, "isTopTier", false),
            )
        }
    }

    fun encodeStations(stations: List<CorridorGasStation>): String = buildString {
        append("{\"stations\":[")
        stations.forEachIndexed { idx, s ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(s.id)}\",")
            append("\"stationName\":\"${Wave10JsonCodec.esc(s.stationName)}\",")
            append("\"corridorTag\":\"${Wave10JsonCodec.esc(s.corridorTag)}\",")
            append("\"pricePerGal\":${roundCentsV74(s.pricePerGal)},")
            append("\"isTopTier\":${s.isTopTier}")
            append("}")
        }
        append("]}")
    }

    fun computeTankSpreadSavingsUsd(stations: List<CorridorGasStation>, tankGallons: Double = 13.0): Double {
        if (stations.size < 2) return 0.0
        val minP = stations.minOf { it.pricePerGal }
        val maxP = stations.maxOf { it.pricePerGal }
        return roundCentsV74((maxP - minP) * tankGallons)
    }
}

// ============================================================================
// WAVE 7.5 · PLAYSTATION HUB: OPEN-WORLD COLLECTIBLE & DISTRICT TRACKER
// (Spider-Man 1 / Miles Morales / 2, Hogwarts Legacy, Jedi Fallen Order / Survivor)
// ============================================================================

data class OpenWorldTrackerRow(
    val id: String,
    val gameTitle: String,
    val categoryLabel: String,
    val collected: Int,
    val total: Int,
    val rewardNote: String,
) {
    val pct: Int get() = ((collected.toDouble() / max(1, total)) * 100.0).roundToInt().coerceIn(0, 100)
}

object OpenWorldCollectibleDistrictEngine {
    const val SETTINGS_KEY = "v74OpenWorldCollectiblesJson"

    fun defaultRows(): List<OpenWorldTrackerRow> = listOf(
        OpenWorldTrackerRow("ow-sm2-districts", "Marvel's Spider-Man 2", "NYC 14 Districts (100% Fast Travel & Suits)", 10, 14, "Spider-Bots (42), Marko Memories (14) & Symbiote Nests"),
        OpenWorldTrackerRow("ow-smmm-harlem", "Spider-Man: Miles Morales", "Sound Samples & Underground Caches", 8, 9, "Purple Reign Suit & Bodega Cat Suit unlocked"),
        OpenWorldTrackerRow("ow-sm1-backpacks", "Spider-Man Remastered", "Manhattan Backpacks & Black Cat Stakeouts", 52, 55, "Homemade Suit & Dark Suit completion"),
        OpenWorldTrackerRow("ow-hl-merlin", "Hogwarts Legacy", "Merlin Trials & Gear Inventory Slots", 54, 95, "Demiguise Statues (Alohomora III) & Field Guide Pages"),
        OpenWorldTrackerRow("ow-hl-demiguise", "Hogwarts Legacy", "Demiguise Moons (Alohomora I–III)", 22, 30, "Level III locks unlocked across Hogwarts & Hogsmeade"),
        OpenWorldTrackerRow("ow-js-stims", "Star Wars Jedi: Survivor", "BD-1 Stim Canisters & 7 Jedi Chambers", 9, 12, "Crossguard + Blaster stance perks & Map Upgrades"),
        OpenWorldTrackerRow("ow-jfo-holomap", "Star Wars Jedi: Fallen Order", "BD-1 Stim Canisters (Zeffo / Bogano / Dathomir)", 10, 10, "10/10 Stims Maxed · Holomap 100% Explorer"),
    )

    fun parseRows(rawJson: String?): List<OpenWorldTrackerRow> {
        if (rawJson.isNullOrBlank()) return defaultRows()
        val objs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "rows").ifBlank { rawJson })
        if (objs.isEmpty()) return defaultRows()
        return objs.mapIndexed { idx, obj ->
            OpenWorldTrackerRow(
                id = Wave10JsonCodec.getString(obj, "id", "ow-$idx"),
                gameTitle = Wave10JsonCodec.getString(obj, "gameTitle", "PS5 Open World"),
                categoryLabel = Wave10JsonCodec.getString(obj, "categoryLabel", "Collectibles"),
                collected = Wave10JsonCodec.getInt(obj, "collected", 0).coerceAtLeast(0),
                total = Wave10JsonCodec.getInt(obj, "total", 10).coerceAtLeast(1),
                rewardNote = Wave10JsonCodec.getString(obj, "rewardNote", ""),
            )
        }
    }

    fun encodeRows(rows: List<OpenWorldTrackerRow>): String = buildString {
        append("{\"rows\":[")
        rows.forEachIndexed { idx, r ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(r.id)}\",")
            append("\"gameTitle\":\"${Wave10JsonCodec.esc(r.gameTitle)}\",")
            append("\"categoryLabel\":\"${Wave10JsonCodec.esc(r.categoryLabel)}\",")
            append("\"collected\":${r.collected},")
            append("\"total\":${r.total},")
            append("\"rewardNote\":\"${Wave10JsonCodec.esc(r.rewardNote)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 8.1 · FAMILY: KIDS' MORNING & AFTER-SCHOOL ROUTINE STREAKS (2-Way Synced)
// ============================================================================

data class KidsRoutineStreaksState(
    val aubreeStreakDays: Int = 4,
    val aubreeLastCompletedIso: String = "",
    val aubreeChecksToday: List<String> = emptyList(),
    val chaseStreakDays: Int = 4,
    val chaseLastCompletedIso: String = "",
    val chaseChecksToday: List<String> = emptyList(),
    val checkDateIso: String = "",
)

object KidsRoutineStreaksEngine {
    const val SETTINGS_KEY = "v74KidsRoutineStreaksJson"

    val AUBREE_ITEMS = listOf(
        "Backpack & Chromebook Charged",
        "Marching Band Instrument & Folder",
        "Softball Uniform / Cleats / Water Bottle",
        "Homework & Troop 595 Leadership Check",
    )

    val CHASE_ITEMS = listOf(
        "Backpack & School Folder Packed",
        "Baseball Glove / Cleats or BICYFL Gear",
        "Scout Handbook & Merit Badge Worksheet",
        "Homework & Gear Bag by Front Door",
    )

    fun parse(rawJson: String?, todayIso: String): KidsRoutineStreaksState {
        if (rawJson.isNullOrBlank()) return KidsRoutineStreaksState(checkDateIso = todayIso)
        val savedDate = Wave10JsonCodec.getString(rawJson, "checkDateIso", "")
        val aubChecks = if (savedDate == todayIso) {
            parseStringArrayV74(extractArraySliceV74(rawJson, "aubreeChecksToday"))
        } else emptyList()
        val chaChecks = if (savedDate == todayIso) {
            parseStringArrayV74(extractArraySliceV74(rawJson, "chaseChecksToday"))
        } else emptyList()
        return KidsRoutineStreaksState(
            aubreeStreakDays = Wave10JsonCodec.getInt(rawJson, "aubreeStreakDays", 4).coerceAtLeast(0),
            aubreeLastCompletedIso = Wave10JsonCodec.getString(rawJson, "aubreeLastCompletedIso", ""),
            aubreeChecksToday = aubChecks,
            chaseStreakDays = Wave10JsonCodec.getInt(rawJson, "chaseStreakDays", 4).coerceAtLeast(0),
            chaseLastCompletedIso = Wave10JsonCodec.getString(rawJson, "chaseLastCompletedIso", ""),
            chaseChecksToday = chaChecks,
            checkDateIso = todayIso,
        )
    }

    fun toggleCheck(state: KidsRoutineStreaksState, youthKey: String, item: String, todayIso: String): KidsRoutineStreaksState {
        return if (youthKey == "aubree") {
            val next = if (item in state.aubreeChecksToday) state.aubreeChecksToday - item else state.aubreeChecksToday + item
            val allDone = next.size >= AUBREE_ITEMS.size && state.aubreeLastCompletedIso != todayIso
            state.copy(
                aubreeChecksToday = next,
                aubreeStreakDays = if (allDone) state.aubreeStreakDays + 1 else state.aubreeStreakDays,
                aubreeLastCompletedIso = if (allDone) todayIso else state.aubreeLastCompletedIso,
                checkDateIso = todayIso,
            )
        } else {
            val next = if (item in state.chaseChecksToday) state.chaseChecksToday - item else state.chaseChecksToday + item
            val allDone = next.size >= CHASE_ITEMS.size && state.chaseLastCompletedIso != todayIso
            state.copy(
                chaseChecksToday = next,
                chaseStreakDays = if (allDone) state.chaseStreakDays + 1 else state.chaseStreakDays,
                chaseLastCompletedIso = if (allDone) todayIso else state.chaseLastCompletedIso,
                checkDateIso = todayIso,
            )
        }
    }

    fun encode(st: KidsRoutineStreaksState): String = buildString {
        append("{")
        append("\"aubreeStreakDays\":${st.aubreeStreakDays},")
        append("\"aubreeLastCompletedIso\":\"${Wave10JsonCodec.esc(st.aubreeLastCompletedIso)}\",")
        append("\"aubreeChecksToday\":${encodeStringArrayV74(st.aubreeChecksToday)},")
        append("\"chaseStreakDays\":${st.chaseStreakDays},")
        append("\"chaseLastCompletedIso\":\"${Wave10JsonCodec.esc(st.chaseLastCompletedIso)}\",")
        append("\"chaseChecksToday\":${encodeStringArrayV74(st.chaseChecksToday)},")
        append("\"checkDateIso\":\"${Wave10JsonCodec.esc(st.checkDateIso)}\"")
        append("}")
    }
}

// ============================================================================
// WAVE 8.2 · WORK (ZERO-PHI): LN2 CRYO CANISTER REFILL & ROOM STOCKING
// ============================================================================

data class Ln2CryoStockState(
    val dateIso: String,
    val dewarPct: Int = 75,
    val done: List<String> = emptyList(),
)

object Ln2CryoAndRoomStockingEngine {
    const val SETTINGS_KEY = "v74Ln2CryoAndRoomStockJson"
    val STEPS = listOf(
        "Main LN2 Dewar Tank Level Checked (>25%)",
        "Brymill Cryo Guns Topped Off w/ PPE Gloves & Shield",
        "Spray Tips (A/B/C) & Cryo Cones Sanitized & Staged",
        "Exam Rooms 1–4 Lidocaine w/ & w/o Epi Multi-Dose Dated (28-Day Rule)",
        "Gauze, 4x4s, Biopsy Punch Sizes (2mm–6mm) & Band-Aids Par Full",
    )

    fun parseForToday(rawJson: String?, todayIso: String): Ln2CryoStockState {
        if (rawJson.isNullOrBlank()) return Ln2CryoStockState(dateIso = todayIso)
        if (Wave10JsonCodec.getString(rawJson, "dateIso", "") != todayIso) {
            return Ln2CryoStockState(dateIso = todayIso, dewarPct = Wave10JsonCodec.getInt(rawJson, "dewarPct", 75))
        }
        return Ln2CryoStockState(
            dateIso = todayIso,
            dewarPct = Wave10JsonCodec.getInt(rawJson, "dewarPct", 75).coerceIn(0, 100),
            done = parseStringArrayV74(extractArraySliceV74(rawJson, "done")),
        )
    }

    fun encode(st: Ln2CryoStockState): String = buildString {
        append("{")
        append("\"dateIso\":\"${Wave10JsonCodec.esc(st.dateIso)}\",")
        append("\"dewarPct\":${st.dewarPct},")
        append("\"done\":${encodeStringArrayV74(st.done)}")
        append("}")
    }
}

// ============================================================================
// WAVE 8.3 · WORK: HOLIDAY PAY, FLOATING HOLIDAY & OVERTIME WEEK OPTIMIZER
// ============================================================================

data class HolidayOtOptimizerState(
    val workedClinicHours: Double = 34.0,
    val holidayPaidHours: Double = 8.0,
    val floatingHolidaysRemaining: Int = 2,
    val workedOnHolidayHours: Double = 0.0,
)

data class HolidayOtEvaluation(
    val regularWorkedHours: Double,
    val trueOvertimeHours: Double,
    val totalGrossUsd: Double,
    val advisoryLine: String,
)

object HolidayPayAndOtOptimizerEngine {
    const val SETTINGS_KEY = "v74HolidayPayOtOptimizerJson"

    fun parse(rawJson: String?): HolidayOtOptimizerState {
        if (rawJson.isNullOrBlank()) return HolidayOtOptimizerState()
        return HolidayOtOptimizerState(
            workedClinicHours = Wave10JsonCodec.getDouble(rawJson, "workedClinicHours", 34.0).coerceAtLeast(0.0),
            holidayPaidHours = Wave10JsonCodec.getDouble(rawJson, "holidayPaidHours", 8.0).coerceAtLeast(0.0),
            floatingHolidaysRemaining = Wave10JsonCodec.getInt(rawJson, "floatingHolidaysRemaining", 2).coerceAtLeast(0),
            workedOnHolidayHours = Wave10JsonCodec.getDouble(rawJson, "workedOnHolidayHours", 0.0).coerceAtLeast(0.0),
        )
    }

    fun encode(st: HolidayOtOptimizerState): String = buildString {
        append("{")
        append("\"workedClinicHours\":${st.workedClinicHours},")
        append("\"holidayPaidHours\":${st.holidayPaidHours},")
        append("\"floatingHolidaysRemaining\":${st.floatingHolidaysRemaining},")
        append("\"workedOnHolidayHours\":${st.workedOnHolidayHours}")
        append("}")
    }

    fun evaluate(st: HolidayOtOptimizerState, baseHourlyUsd: Double = 21.96): HolidayOtEvaluation {
        val otRate = roundCentsV74(baseHourlyUsd * 1.5) // $32.94/hr
        val regWorked = min(40.0, st.workedClinicHours)
        val trueOt = max(0.0, st.workedClinicHours - 40.0)
        val gross = roundCentsV74(
            regWorked * baseHourlyUsd +
                trueOt * otRate +
                st.holidayPaidHours * baseHourlyUsd +
                st.workedOnHolidayHours * otRate
        )
        val advice = when {
            st.holidayPaidHours > 0.0 && st.workedClinicHours in 32.1..40.0 ->
                "${st.holidayPaidHours}h Holiday Pay + ${st.workedClinicHours}h worked pays straight time ($${String.format(Locale.US, "%.2f", baseHourlyUsd)}/hr) because non-worked holiday hours don't count toward 40h OT."
            trueOt > 0.0 ->
                "🔥 ${String.format(Locale.US, "%.1f", trueOt)}h true OT @ $${String.format(Locale.US, "%.2f", otRate)}/hr unlocked above 40h physical clinic hours!"
            else ->
                "Use your ${st.floatingHolidaysRemaining} Floating Holiday(s) on ≤32h worked weeks so extra float pick-ups in 40h+ weeks pay 100% @ $${String.format(Locale.US, "%.2f", otRate)}/hr OT."
        }
        return HolidayOtEvaluation(
            regularWorkedHours = regWorked,
            trueOvertimeHours = trueOt,
            totalGrossUsd = gross,
            advisoryLine = advice,
        )
    }
}

// ============================================================================
// WAVE 8.4 · SCOUTING: FRONTIER UNIT VISIT VOICE-TO-BULLET COMMISSIONER FORMATTER
// ============================================================================

object CommissionerVoiceToBulletEngine {
    const val SETTINGS_KEY = "v74CommissionerVoiceBulletsJson"

    fun formatToBullets(unitName: String, dateIso: String, rawTranscript: String): String {
        val clauses = rawTranscript
            .split(Regex("[.!?\n;]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val strengths = mutableListOf<String>()
        val youthLed = mutableListOf<String>()
        val charterYpt = mutableListOf<String>()
        val followUps = mutableListOf<String>()

        for (c in clauses) {
            val low = c.lowercase(Locale.US)
            when {
                low.contains("charter") || low.contains("ypt") || low.contains("recharter") || low.contains("key 3") || low.contains("committee") ->
                    charterYpt += c
                low.contains("spl") || low.contains("patrol") || low.contains("youth") || low.contains("plc") ->
                    youthLed += c
                low.contains("follow") || low.contains("next") || low.contains("need") || low.contains("check") ->
                    followUps += c
                else -> strengths += c
            }
        }
        if (strengths.isEmpty() && rawTranscript.isNotBlank()) strengths += rawTranscript.trim()

        return listOf(
            "FRONTIER DISTRICT · HAWK MOUNTAIN COUNCIL #528 — COMMISSIONER UNIT VISIT",
            "Unit: $unitName | Date: $dateIso | Commissioner: Chad Geist",
            "• Unit Strengths & Program: ${strengths.joinToString("; ").ifBlank { "Active meeting & welcoming atmosphere" }}",
            "• Youth-Led / Patrol Method: ${youthLed.joinToString("; ").ifBlank { "Youth leadership observed in opening & program" }}",
            "• Charter, YPT & Key-3 Health: ${charterYpt.joinToString("; ").ifBlank { "YPT & two-deep leadership verified current" }}",
            "• Next Commissioner Follow-Up: ${followUps.joinToString("; ").ifBlank { "Touch base before next Frontier Roundtable" }}",
        ).joinToString("\n")
    }
}

// ============================================================================
// WAVE 8.5 · DRIVING: DUAL-KIA WIPER BLADE, CABIN FILTER & HEADLIGHT LIFESPAN
// ============================================================================

data class KiaConsumablePart(
    val id: String,
    val vehicleLabel: String,
    val partName: String,
    val oemSpec: String,
    val monthsRemaining: Int,
    val intervalMonths: Int,
    val lastReplacedIso: String,
)

object DualKiaWiperCabinBulbEngine {
    const val SETTINGS_KEY = "v74KiaWiperCabinBulbJson"

    fun defaultParts(): List<KiaConsumablePart> = listOf(
        KiaConsumablePart("kc-23-wiper", "2023 Kia Soul", "Front & Rear Wiper Blades", "24\" Driver / 18\" Pass / 10\" Rear", 5, 12, "2026-06-01"),
        KiaConsumablePart("kc-23-cabin", "2023 Kia Soul", "Cabin HEPA Air Filter", "OEM 97133-F2000 (Glovebox 2-clip)", 4, 12, "2026-05-01"),
        KiaConsumablePart("kc-23-bulb", "2023 Kia Soul", "Headlight / Fog Bulbs Check", "9005 / H19 Halogen or LED Pack", 18, 24, "2026-07-01"),
        KiaConsumablePart("kc-16-wiper", "Alyssa's 2016 Kia Soul", "Front & Rear Wiper Blades", "24\" Driver / 20\" Pass / 11\" Rear", 3, 12, "2026-04-01"),
        KiaConsumablePart("kc-16-cabin", "Alyssa's 2016 Kia Soul", "Cabin Air Filter", "OEM 97133-B2000", 2, 12, "2026-03-01"),
        KiaConsumablePart("kc-16-bulb", "Alyssa's 2016 Kia Soul", "Headlight Low/High Bulbs", "H11B / 9005 Pair", 10, 24, "2025-11-01"),
    )

    fun parseParts(rawJson: String?): List<KiaConsumablePart> {
        if (rawJson.isNullOrBlank()) return defaultParts()
        val objs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "parts").ifBlank { rawJson })
        if (objs.isEmpty()) return defaultParts()
        return objs.mapIndexed { idx, obj ->
            KiaConsumablePart(
                id = Wave10JsonCodec.getString(obj, "id", "kc-$idx"),
                vehicleLabel = Wave10JsonCodec.getString(obj, "vehicleLabel", "2023 Kia Soul"),
                partName = Wave10JsonCodec.getString(obj, "partName", "Part"),
                oemSpec = Wave10JsonCodec.getString(obj, "oemSpec", ""),
                monthsRemaining = Wave10JsonCodec.getInt(obj, "monthsRemaining", 6),
                intervalMonths = Wave10JsonCodec.getInt(obj, "intervalMonths", 12),
                lastReplacedIso = Wave10JsonCodec.getString(obj, "lastReplacedIso", ""),
            )
        }
    }

    fun encodeParts(parts: List<KiaConsumablePart>): String = buildString {
        append("{\"parts\":[")
        parts.forEachIndexed { idx, p ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(p.id)}\",")
            append("\"vehicleLabel\":\"${Wave10JsonCodec.esc(p.vehicleLabel)}\",")
            append("\"partName\":\"${Wave10JsonCodec.esc(p.partName)}\",")
            append("\"oemSpec\":\"${Wave10JsonCodec.esc(p.oemSpec)}\",")
            append("\"monthsRemaining\":${p.monthsRemaining},")
            append("\"intervalMonths\":${p.intervalMonths},")
            append("\"lastReplacedIso\":\"${Wave10JsonCodec.esc(p.lastReplacedIso)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 8.6 · PLAYSTATION HUB: JURASSIC WORLD EVOLUTION 1–3 PARK ARCHITECT
// ============================================================================

data class JurassicParkArchitectState(
    val gameVersion: String = "Jurassic World Evolution 3",
    val dinoAppealPct: Int = 92,
    val amenityCoveragePct: Int = 88,
    val shelterCoveragePct: Int = 94,
    val transportPct: Int = 86,
    val checkedItems: List<String> = listOf("Emergency Storm Shelters ≥95% Guest Coverage"),
) {
    val projectedStarRating: Double
        get() {
            val weighted = (dinoAppealPct * 0.40 + amenityCoveragePct * 0.30 + shelterCoveragePct * 0.15 + transportPct * 0.15) / 20.0
            return roundCentsV74(weighted.coerceIn(0.5, 5.0))
        }
}

data class DinoCohabitationRule(
    val pairing: String,
    val verdict: String,
    val note: String,
)

object JurassicParkArchitectEngine {
    const val SETTINGS_KEY = "v74JurassicParkArchitectJson"

    val COHABITATION_RULES = listOf(
        DinoCohabitationRule("Brachiosaurus + Parasaurolophus + Gallimimus", "🟢 SAFE COHABITATION", "Sauropods + Hadrosaurs + Ornithomimids share tall/ground foliage peacefully."),
        DinoCohabitationRule("Triceratops + Stegosaurus", "🔴 TERRITORIAL FIGHT RISK", "Ceratopsids & Stegosaurids clash in JWE 2/3 — keep in separate paddocks!"),
        DinoCohabitationRule("Ankylosaurus + Corythosaurus / Struthiomimus", "🟢 SAFE COHABITATION", "Armored Ankylosaurids tolerate peaceful Hadrosaurs & small herbivores."),
        DinoCohabitationRule("Mosasaurus + Ichthyosaurus (Lagoon)", "🔴 PREDATION RISK", "Apex marine reptiles hunt small marine species — isolate Mosasaurus lagoon!"),
        DinoCohabitationRule("Quetzalcoatlus + Pteranodon (Aviary)", "🔴 AVIARY DOMINANCE CLASH", "Quetzalcoatlus attacks smaller pterosaurs; build multi-dome aviary."),
    )

    val SHELTER_CHECKLIST = listOf(
        "Emergency Storm Shelters ≥95% Guest Coverage",
        "Restrooms & Amenities (Food / Drink / Shopping) ≥90% Profit Coverage",
        "Backup Generators / Substations Storm-Protected (No Single-Pylon Failure)",
        "Ranger Post + MVU Medical Patrol Assigned to Every Paddock",
        "Monorail / Hyperloop Transport Rating ≥85% from Entrance",
    )

    fun parse(rawJson: String?): JurassicParkArchitectState {
        if (rawJson.isNullOrBlank()) return JurassicParkArchitectState()
        val checked = parseStringArrayV74(extractArraySliceV74(rawJson, "checkedItems"))
        return JurassicParkArchitectState(
            gameVersion = Wave10JsonCodec.getString(rawJson, "gameVersion", "Jurassic World Evolution 3"),
            dinoAppealPct = Wave10JsonCodec.getInt(rawJson, "dinoAppealPct", 92).coerceIn(0, 100),
            amenityCoveragePct = Wave10JsonCodec.getInt(rawJson, "amenityCoveragePct", 88).coerceIn(0, 100),
            shelterCoveragePct = Wave10JsonCodec.getInt(rawJson, "shelterCoveragePct", 94).coerceIn(0, 100),
            transportPct = Wave10JsonCodec.getInt(rawJson, "transportPct", 86).coerceIn(0, 100),
            checkedItems = checked,
        )
    }

    fun encode(st: JurassicParkArchitectState): String = buildString {
        append("{")
        append("\"gameVersion\":\"${Wave10JsonCodec.esc(st.gameVersion)}\",")
        append("\"dinoAppealPct\":${st.dinoAppealPct},")
        append("\"amenityCoveragePct\":${st.amenityCoveragePct},")
        append("\"shelterCoveragePct\":${st.shelterCoveragePct},")
        append("\"transportPct\":${st.transportPct},")
        append("\"checkedItems\":${encodeStringArrayV74(st.checkedItems)}")
        append("}")
    }
}

// ============================================================================
// WAVE 9.1 · FAMILY: 19508 HOME FILTER, SOFTENER, SMOKE BATTERY & HVAC LOG
// ============================================================================

data class Home19508SeasonalTask(
    val id: String,
    val taskTitle: String,
    val specNote: String,
    val intervalDays: Int,
    val lastDoneIso: String,
) {
    fun daysRemaining(todayIso: String): Int {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val last = runCatching { LocalDate.parse(lastDoneIso) }.getOrDefault(today)
        val elapsed = ChronoUnit.DAYS.between(last, today).toInt()
        return intervalDays - elapsed
    }
}

object Home19508SeasonalApplianceEngine {
    const val SETTINGS_KEY = "v74Home19508SeasonalLogJson"

    fun defaultTasks(): List<Home19508SeasonalTask> = listOf(
        Home19508SeasonalTask("h9-hvac", "HVAC Pleated Air Filter Swap (19508)", "MERV 11 Filter · Check furnace arrow direction", 90, "2026-11-01"),
        Home19508SeasonalTask("h9-softener", "Water Softener Salt Brine Tank Top-Off", "2x 40-lb Solar Salt Bags · Keep above water level", 45, "2026-12-01"),
        Home19508SeasonalTask("h9-smoke", "Smoke & CO Detector Battery Test / Swap", "All bedrooms, hallway & basement 9V / AA lithium", 180, "2026-10-15"),
        Home19508SeasonalTask("h9-dryer", "Dryer Vent Duct & Exterior Louver Cleanout", "Lint brush + vacuum rear hose for fire safety", 180, "2026-09-20"),
    )

    fun parseTasks(rawJson: String?): List<Home19508SeasonalTask> {
        if (rawJson.isNullOrBlank()) return defaultTasks()
        val objs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "tasks").ifBlank { rawJson })
        if (objs.isEmpty()) return defaultTasks()
        return objs.mapIndexed { idx, obj ->
            Home19508SeasonalTask(
                id = Wave10JsonCodec.getString(obj, "id", "h9-$idx"),
                taskTitle = Wave10JsonCodec.getString(obj, "taskTitle", "Home Task"),
                specNote = Wave10JsonCodec.getString(obj, "specNote", ""),
                intervalDays = Wave10JsonCodec.getInt(obj, "intervalDays", 90).coerceAtLeast(7),
                lastDoneIso = Wave10JsonCodec.getString(obj, "lastDoneIso", "2026-12-01"),
            )
        }
    }

    fun encodeTasks(tasks: List<Home19508SeasonalTask>): String = buildString {
        append("{\"tasks\":[")
        tasks.forEachIndexed { idx, t ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(t.id)}\",")
            append("\"taskTitle\":\"${Wave10JsonCodec.esc(t.taskTitle)}\",")
            append("\"specNote\":\"${Wave10JsonCodec.esc(t.specNote)}\",")
            append("\"intervalDays\":${t.intervalDays},")
            append("\"lastDoneIso\":\"${Wave10JsonCodec.esc(t.lastDoneIso)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 9.2 · WORK: QUICK 1-TAP LUNCH BREAK AUTO-COUNTDOWN (3-MIN WATCH 4 BUZZ)
// ============================================================================

data class LunchBreakCountdownState(
    val targetMinutes: Int = 30,
    val manualEndEpochMs: Long = 0L,
)

object QuickLunchBreakCountdownEngine {
    const val SETTINGS_KEY = "v74LunchBreakCountdownJson"
    const val THREE_MIN_BUZZ_SECONDS = 180L

    fun parse(rawJson: String?): LunchBreakCountdownState {
        if (rawJson.isNullOrBlank()) return LunchBreakCountdownState()
        val endLong = Regex("\"manualEndEpochMs\"\\s*:\\s*(\\d+)").find(rawJson)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return LunchBreakCountdownState(
            targetMinutes = Wave10JsonCodec.getInt(rawJson, "targetMinutes", 30).coerceIn(10, 90),
            manualEndEpochMs = endLong,
        )
    }

    fun encode(st: LunchBreakCountdownState): String =
        "{\"targetMinutes\":${st.targetMinutes},\"manualEndEpochMs\":${st.manualEndEpochMs}}"

    fun computeThreeMinWarningTriggerEpochMs(breakStartEpochMs: Long, targetMinutes: Int = 30): Long {
        val totalMs = targetMinutes.coerceAtLeast(5) * 60_000L
        return breakStartEpochMs + totalMs - (THREE_MIN_BUZZ_SECONDS * 1_000L)
    }
}

// ============================================================================
// WAVE 9.3 · SCOUTING: KITTATINNY LODGE #5 FLAP, SASH & PATCH TRADING INVENTORY
// ============================================================================

data class KittatinnyPatchItem(
    val id: String,
    val patchTitle: String,
    val ownerName: String, // Chad | Aubree | Chase | Family Trade Box
    val category: String,
    val qtyOwned: Int,
) {
    val tradeableDuplicates: Int get() = max(0, qtyOwned - 1)
}

object KittatinnyLodge5PatchTradingEngine {
    const val SETTINGS_KEY = "v74KittatinnyPatchVaultJson"

    fun defaultPatches(): List<KittatinnyPatchItem> = listOf(
        KittatinnyPatchItem("kp-1", "Kittatinny Lodge #5 Standard Pocket Flap", "Chad", "Lodge #5 Flap", 2),
        KittatinnyPatchItem("kp-2", "Hawk Mountain Council #528 CSP Shoulder Strip", "Family Trade Box", "Council CSP", 4),
        KittatinnyPatchItem("kp-3", "HMSR Summer Camp Week Crest", "Aubree", "HMSR Camp Patch", 2),
        KittatinnyPatchItem("kp-4", "HMSR Summer Camp & Frontier Camporee Patch", "Chase", "Camporee / HMSR", 2),
    )

    fun parsePatches(rawJson: String?): List<KittatinnyPatchItem> {
        if (rawJson.isNullOrBlank()) return defaultPatches()
        val objs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "patches").ifBlank { rawJson })
        if (objs.isEmpty()) return defaultPatches()
        return objs.mapIndexed { idx, obj ->
            KittatinnyPatchItem(
                id = Wave10JsonCodec.getString(obj, "id", "kp-$idx"),
                patchTitle = Wave10JsonCodec.getString(obj, "patchTitle", "Lodge #5 Flap"),
                ownerName = Wave10JsonCodec.getString(obj, "ownerName", "Chad"),
                category = Wave10JsonCodec.getString(obj, "category", "Lodge #5"),
                qtyOwned = Wave10JsonCodec.getInt(obj, "qtyOwned", 1).coerceAtLeast(0),
            )
        }
    }

    fun encodePatches(patches: List<KittatinnyPatchItem>): String = buildString {
        append("{\"patches\":[")
        patches.forEachIndexed { idx, p ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(p.id)}\",")
            append("\"patchTitle\":\"${Wave10JsonCodec.esc(p.patchTitle)}\",")
            append("\"ownerName\":\"${Wave10JsonCodec.esc(p.ownerName)}\",")
            append("\"category\":\"${Wave10JsonCodec.esc(p.category)}\",")
            append("\"qtyOwned\":${p.qtyOwned}")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVE 9.4 · DRIVING: TIRE PSI SEASONAL COLD-SNAP DROP CALCULATOR (33–35 PSI)
// ============================================================================

data class TirePsiColdSnapState(
    val doorJambTargetPsi: Double = 34.0,
    val lastFilledTempF: Int = 62,
    val morningTempF: Int = 26,
)

data class TirePsiColdSnapEvaluation(
    val tempDropF: Int,
    val psiDrop: Double,
    val estimatedMorningColdPsi: Double,
    val topOffPsiNeeded: Double,
    val tpmsWarningRisk: Boolean,
    val headline: String,
)

object TirePsiColdSnapDropEngine {
    const val SETTINGS_KEY = "v74TirePsiColdSnapJson"

    fun parse(rawJson: String?): TirePsiColdSnapState {
        if (rawJson.isNullOrBlank()) return TirePsiColdSnapState()
        return TirePsiColdSnapState(
            doorJambTargetPsi = Wave10JsonCodec.getDouble(rawJson, "doorJambTargetPsi", 34.0).coerceIn(28.0, 42.0),
            lastFilledTempF = Wave10JsonCodec.getInt(rawJson, "lastFilledTempF", 62),
            morningTempF = Wave10JsonCodec.getInt(rawJson, "morningTempF", 26),
        )
    }

    fun encode(st: TirePsiColdSnapState): String =
        "{\"doorJambTargetPsi\":${st.doorJambTargetPsi},\"lastFilledTempF\":${st.lastFilledTempF},\"morningTempF\":${st.morningTempF}}"

    fun evaluate(st: TirePsiColdSnapState): TirePsiColdSnapEvaluation {
        val dropF = st.lastFilledTempF - st.morningTempF
        val psiDrop = roundTenthV74(dropF * 0.1) // ~1.0 PSI per 10°F ambient drop
        val estCold = roundTenthV74(st.doorJambTargetPsi - psiDrop)
        val topOff = roundTenthV74(max(0.0, st.doorJambTargetPsi - estCold))
        val tpmsRisk = estCold <= 28.5
        val msg = if (topOff > 0.0) {
            "PA ${dropF}°F drop lowers tires ~${psiDrop} PSI to $estCold PSI — add +$topOff PSI cold air${if (tpmsRisk) " (TPMS light threshold!)" else "."}"
        } else {
            "Tires at/above ${st.doorJambTargetPsi} PSI cold target ($estCold PSI est)."
        }
        return TirePsiColdSnapEvaluation(
            tempDropF = dropF,
            psiDrop = psiDrop,
            estimatedMorningColdPsi = estCold,
            topOffPsiNeeded = topOff,
            tpmsWarningRisk = tpmsRisk,
            headline = msg,
        )
    }
}

// ============================================================================
// WAVE 9.5 · PLAYSTATION HUB: WATCH DOGS 2 & 3 + PHILLY FRANCHISE DESK
// ============================================================================

data class PhillyPs5Franchise(
    val id: String,
    val gameTitle: String,
    val teamName: String,
    val seasonLabel: String,
    val wins: Int,
    val losses: Int,
    val otLosses: Int,
    val starNote: String,
)

data class WatchDogsAndPhillyState(
    val doneNodes: List<String>,
    val franchises: List<PhillyPs5Franchise>,
)

object WatchDogsDedSecAndPhillyFranchiseEngine {
    const val SETTINGS_KEY = "v74WatchDogsAndPhillyFranchiseJson"

    val WATCHDOGS_NODES = listOf(
        "WD2 · Quadcopter Drone + Mass System Crash Research Node",
        "WD2 · RC Jumper Enhanced Spring + Remote Gadget Hack",
        "WD2 · Bay Area Key Data Pickups (San Francisco / Silicon Valley)",
        "WD3 Legion · Westminster & Camden Boroughs Turned Defiant",
        "WD3 Legion · Infiltrator Spiderbot Cloak + Deep Profiler Unlocked",
        "WD3 Legion · Pro Hitman + Albion Inside-Access Operative Recruited",
    )

    fun defaultState(): WatchDogsAndPhillyState = WatchDogsAndPhillyState(
        doneNodes = listOf(WATCHDOGS_NODES.first()),
        franchises = listOf(
            PhillyPs5Franchise("pf-phillies", "MLB The Show 26", "Philadelphia Phillies", "2026 Franchise · NL East", 18, 9, 0, "Harper / Turner top of order · Wheeler Ace rotation"),
            PhillyPs5Franchise("pf-sixers", "NBA 2K", "Philadelphia 76ers", "MyNBA · Atlantic Division", 14, 7, 0, "Maxey transition pace & Eastern playoff seeding push"),
            PhillyPs5Franchise("pf-flyers", "EA Sports NHL", "Philadelphia Flyers", "Franchise · Metropolitan Div", 13, 8, 3, "Michkov top-line PP1 & Wells Fargo Center home streak"),
        ),
    )

    fun parse(rawJson: String?): WatchDogsAndPhillyState {
        if (rawJson.isNullOrBlank()) return defaultState()
        val def = defaultState()
        val nodes = parseStringArrayV74(extractArraySliceV74(rawJson, "doneNodes"))
        val fObjs = Wave10JsonCodec.splitTopLevelObjects(extractArraySliceV74(rawJson, "franchises"))
        val franchises = if (fObjs.isEmpty()) def.franchises else fObjs.mapIndexed { idx, obj ->
            PhillyPs5Franchise(
                id = Wave10JsonCodec.getString(obj, "id", "pf-$idx"),
                gameTitle = Wave10JsonCodec.getString(obj, "gameTitle", "MLB The Show 26"),
                teamName = Wave10JsonCodec.getString(obj, "teamName", "Philadelphia"),
                seasonLabel = Wave10JsonCodec.getString(obj, "seasonLabel", "Franchise"),
                wins = Wave10JsonCodec.getInt(obj, "wins", 0).coerceAtLeast(0),
                losses = Wave10JsonCodec.getInt(obj, "losses", 0).coerceAtLeast(0),
                otLosses = Wave10JsonCodec.getInt(obj, "otLosses", 0).coerceAtLeast(0),
                starNote = Wave10JsonCodec.getString(obj, "starNote", ""),
            )
        }
        return WatchDogsAndPhillyState(doneNodes = nodes, franchises = franchises)
    }

    fun encode(st: WatchDogsAndPhillyState): String = buildString {
        append("{\"doneNodes\":${encodeStringArrayV74(st.doneNodes)},\"franchises\":[")
        st.franchises.forEachIndexed { idx, f ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(f.id)}\",")
            append("\"gameTitle\":\"${Wave10JsonCodec.esc(f.gameTitle)}\",")
            append("\"teamName\":\"${Wave10JsonCodec.esc(f.teamName)}\",")
            append("\"seasonLabel\":\"${Wave10JsonCodec.esc(f.seasonLabel)}\",")
            append("\"wins\":${f.wins},")
            append("\"losses\":${f.losses},")
            append("\"otLosses\":${f.otLosses},")
            append("\"starNote\":\"${Wave10JsonCodec.esc(f.starNote)}\"")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// WAVES 6–9 · 🚗 ANDROID AUTO 2023 KIA SOUL 10.25" MIRROR EXPANSION ENGINE
// Strictly `MediaBrowserServiceCompat` (`<uses name="media" />` ONLY!)
//   - Wave 6: Evening Kids' Pickup & Practice Field Quick-Nav Drawer
//   - Wave 7: 1-Tap "Running 10 Min Late from Clinic" Audio & Co-Captain Flag
//   - Wave 8: Hawk Mountain Council #528 / HMSR Camp & Troop Site Quick-Nav Drawer
//   - Wave 9: Morning Weather-Adjusted Leave-By Countdown Spoken on First Ignition
// ============================================================================

data class AutoMorningWeatherConfig(
    val weatherTier: String = "CLEAR", // CLEAR (+0m) | RAIN (+8m) | FROST_FOG (+12m) | PA_SNOW_BRINE (+22m)
    val autoSpeakFirstIgnition: Boolean = true,
) {
    val extraWeatherMinutes: Int
        get() = when (weatherTier) {
            "RAIN" -> 8
            "FROST_FOG" -> 12
            "PA_SNOW_BRINE" -> 22
            else -> 0
        }

    val tierLabel: String
        get() = when (weatherTier) {
            "RAIN" -> "🌧️ Rain (+8m)"
            "FROST_FOG" -> "🌫️ Frost/Fog (+12m)"
            "PA_SNOW_BRINE" -> "❄️ PA Snow/Brine (+22m)"
            else -> "☀️ Clear (+0m)"
        }
}

object AndroidAutoWaves6To9Engine {
    const val WEATHER_SETTINGS_KEY = "v74AutoMorningWeatherTierJson"
    const val LAST_MORNING_SPOKEN_DATE_KEY = "v74LastMorningAutoSpokenDateIso"

    const val FOLDER_EVENING_PICKUP = "folder:evening_kids_pickup"
    const val FOLDER_SCOUT_SITES_528 = "folder:scout_sites_528"
    const val CMD_RUNNING_10_LATE = "cmd:running_10_min_late"
    const val CMD_MORNING_WEATHER_LEAVE_BY = "cmd:morning_weather_leave_by"

    fun parseWeatherConfig(rawJson: String?): AutoMorningWeatherConfig {
        if (rawJson.isNullOrBlank()) return AutoMorningWeatherConfig()
        return AutoMorningWeatherConfig(
            weatherTier = Wave10JsonCodec.getString(rawJson, "weatherTier", "CLEAR"),
            autoSpeakFirstIgnition = getBoolV74(rawJson, "autoSpeakFirstIgnition", true),
        )
    }

    fun encodeWeatherConfig(cfg: AutoMorningWeatherConfig): String =
        "{\"weatherTier\":\"${Wave10JsonCodec.esc(cfg.weatherTier)}\",\"autoSpeakFirstIgnition\":${cfg.autoSpeakFirstIgnition}}"

    fun cycleWeatherTier(current: String): String {
        val tiers = listOf("CLEAR", "RAIN", "FROST_FOG", "PA_SNOW_BRINE")
        return tiers[(tiers.indexOf(current) + 1) % tiers.size]
    }

    /** Wave 6: Evening Kids' Pickup & Practice Field Quick-Nav Drawer Items */
    fun buildEveningPickupDrawerItems(settings: Map<String, String>): List<CarMediaDeckItem> {
        val slots = FamilyCarpoolMatrixEngine.parseSlots(settings[FamilyCarpoolMatrixEngine.SETTINGS_KEY])
        return slots.map { slot ->
            CarMediaDeckItem(
                mediaId = "pickup:${slot.id}",
                title = "⚾ [${slot.dayLabel}] ${slot.youthName} · ${slot.activityName}",
                subtitle = "${slot.timeWindow} · Pick: ${slot.pickupDriver} · Drop: ${slot.dropoffDriver} · Tap to Route",
                isBrowsable = false,
                navigationQuery = slot.fieldOrSite,
                spokenScript = "${slot.dayLabel} ${slot.activityName} for ${slot.youthName} at ${slot.fieldOrSite}. Drop-off ${slot.dropoffDriver}, pickup ${slot.pickupDriver}. Opening Google Maps.",
            )
        }
    }

    /** Wave 7: 1-Tap "Running 10 Min Late from Clinic" Car Deck Row + Dispatched State */
    fun buildRunning10LateCarRow(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
    ): CarMediaDeckItem {
        val clinicMap = clinics.associateBy { it.id }
        val activeOrTodayId = timeEntries.firstOrNull { it.isActive }?.clinicId
            ?: shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
            ?: "exeter"
        val clinicName = clinicMap[activeOrTodayId]?.name ?: activeOrTodayId
        return CarMediaDeckItem(
            mediaId = CMD_RUNNING_10_LATE,
            title = "⏱️ Running 10 Min Late from $clinicName",
            subtitle = "Adds +10m to Alyssa's Co-Captain Arrival Bar & confirms ETA over Kia speakers",
            isBrowsable = false,
            spokenScript = "Updated Alyssa's Co-Captain Arrival Bar: running 10 minutes late from Dermatology Partners $clinicName.",
        )
    }

    fun buildRunning10LateArrivalState(
        todayIso: String,
        nowTime24: String,
        clinic: ClinicEntity?,
    ): CoCaptainLiveArrivalState {
        val officeName = clinic?.name ?: "Clinic"
        val drivePlus10 = (clinic?.estDriveMinutes ?: 25) + 10
        val nowLt = runCatching { LocalTime.parse(nowTime24) }.getOrDefault(LocalTime.of(16, 30))
        val etaLt = nowLt.plusMinutes(drivePlus10.toLong())
        val hhmm = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        val departed12 = CommuteMath.formatTime12h(nowLt.format(hhmm))
        val eta12 = CommuteMath.formatTime12h(etaLt.format(hhmm))
        return CoCaptainLiveArrivalState(
            statusCode = "RUNNING_10_LATE",
            statusHeadline = "⏱️ Running ~10m Late from $officeName · ETA $eta12 @ 19508",
            originOfficeName = officeName,
            departedTime12h = departed12,
            etaTo19508Time12h = eta12,
            driveMinutes = drivePlus10,
            corridorStopNote = "Running ~10 min late wrapping clinic",
            updatedDateIso = todayIso,
            smsReadyBody = "Hey! Wrapping up ~10 min late at Dermatology Partners $officeName — heading home to Birdsboro 19508 shortly, new ETA ~$eta12.",
        )
    }

    /** Wave 8: Hawk Mountain Council #528 / HMSR Camp & Troop Site Quick-Nav Drawer */
    fun buildHawkMountain528QuickNavSites(): List<CarMediaDeckItem> = listOf(
        CarMediaDeckItem(
            mediaId = "scoutsite:hmsr",
            title = "🏕️ Hawk Mountain Scout Reservation (HMSR)",
            subtitle = "402 Blue Mountain Rd, Schuylkill Haven, PA 17972 · Lodge #5 & Summer Camp",
            isBrowsable = false,
            navigationQuery = "Hawk Mountain Scout Reservation, 402 Blue Mountain Rd, Schuylkill Haven, PA 17972",
            spokenScript = "Routing to Hawk Mountain Scout Reservation in Schuylkill Haven, home of Kittatinny Lodge 5 and summer camp.",
        ),
        CarMediaDeckItem(
            mediaId = "scoutsite:council528",
            title = "🦅 Hawk Mountain Council #528 Service Center",
            subtitle = "5027 Pottsville Pike, Reading, PA 19605 · Scout Shop & Council HQ",
            isBrowsable = false,
            navigationQuery = "Hawk Mountain Council, 5027 Pottsville Pike, Reading, PA 19605",
            spokenScript = "Routing to Hawk Mountain Council 528 Service Center and Scout Shop on Pottsville Pike in Reading.",
        ),
        CarMediaDeckItem(
            mediaId = "scoutsite:troop595",
            title = "⚜️ Troop 595 / Birdsboro Meeting Site",
            subtitle = "Birdsboro, PA 19508 · Weekly Troop & Patrol Leader Council",
            isBrowsable = false,
            navigationQuery = "Birdsboro, PA 19508",
            spokenScript = "Routing to Birdsboro Troop meeting location in 19508.",
        ),
        CarMediaDeckItem(
            mediaId = "scoutsite:frontier_rt",
            title = "🧭 Frontier District Roundtable Location",
            subtitle = "Frontier District · Hawk Mountain Council #528 Monthly Roundtable",
            isBrowsable = false,
            navigationQuery = "Daniel Boone Area High School, 501 Chestnut St, Birdsboro, PA 19508",
            spokenScript = "Routing to Frontier District Roundtable meeting site in Birdsboro.",
        ),
    )

    /** Wave 9: Morning Weather-Adjusted Leave-By Countdown Row & First-Ignition Script */
    fun buildMorningWeatherLeaveByRow(
        todayIso: String,
        nowTime24: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        settings: Map<String, String>,
    ): CarMediaDeckItem {
        val cfg = parseWeatherConfig(settings[WEATHER_SETTINGS_KEY])
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        if (todayShift == null) {
            return CarMediaDeckItem(
                mediaId = CMD_MORNING_WEATHER_LEAVE_BY,
                title = "🌅 First-Ignition Weather Mode: ${cfg.tierLabel}",
                subtitle = "No clinic shift today (Off-Day Kia Mode) · Tap to cycle weather buffer",
                isBrowsable = false,
                spokenScript = "Off-day Kia mode active. Current weather buffer preset is ${cfg.tierLabel}.",
            )
        }
        val clinic = clinics.firstOrNull { it.id == todayShift.clinicId }
        val cName = clinic?.name ?: todayShift.clinicId
        val driveMin = clinic?.estDriveMinutes ?: 25
        val bufferProfile = WeekdayCorridorBufferTunerEngine.parseProfile(
            settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]
        )
        val tuned = WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
            dateIso = todayIso,
            startTime24 = todayShift.startTime,
            estDriveMinutes = driveMin,
            baseBufferMinutes = todayShift.bufferMinutes + cfg.extraWeatherMinutes,
            profile = bufferProfile,
        )
        val leave12 = CommuteMath.formatTime12h(tuned.tunedLeaveBy24)
        val nowLt = runCatching { LocalTime.parse(nowTime24) }.getOrDefault(LocalTime.of(7, 0))
        val leaveLt = runCatching { LocalTime.parse(tuned.tunedLeaveBy24) }.getOrDefault(LocalTime.of(7, 15))
        val minsUntilLeave = ChronoUnit.MINUTES.between(nowLt, leaveLt).toInt()
        val countdownNote = when {
            minsUntilLeave > 0 -> "Leave in ${minsUntilLeave}m (by $leave12)"
            minsUntilLeave in -30..0 -> "Roll out now (target $leave12)"
            else -> "Target Leave-By $leave12"
        }
        return CarMediaDeckItem(
            mediaId = CMD_MORNING_WEATHER_LEAVE_BY,
            title = "🌅 $countdownNote · ${cfg.tierLabel}",
            subtitle = "$cName (${CommuteMath.formatTime12h(todayShift.startTime)}) · Tap to hear or cycle weather tier",
            isBrowsable = false,
            spokenScript = "Good morning Chad. Today's clinic is Dermatology Partners $cName starting at ${CommuteMath.formatTime12h(todayShift.startTime)}. With ${cfg.tierLabel} weather buffer, $countdownNote.",
        )
    }
}
