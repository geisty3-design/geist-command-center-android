package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 WAVE 1 (v6.3.0 · Build 60300):
//   1. [Work -> Timecard & Pay]   MissedPunchAndSplitShiftFixerEngine
//      (Detects unclosed/stale punches + logs 100% reimbursable $0.76/mi
//       clinic-to-clinic inter-office split-shift transfers with zero -6.9 mi
//       base deduction)
//   2. [Driving -> Corridor]      WeekdayCorridorBufferTunerEngine
//      (Per-weekday Mon..Sun corridor leave-by buffer tuner from 19508 for
//       Monday US-422 E rush vs. Friday US-222 S / Turnpike traffic)
//   3. [Work -> Clinic Floor]     ProviderFloatPreferenceMatrixEngine
//      (100% Zero-PHI provider rooming flow, biopsy/cryo pacing & lido/tray
//       preference matrix across Dermatology Partners offices)
//   4. [Scouting -> Blue Cards]   BlueCardBatchSignOffAndYptDraftEngine
//      (Multi-Scout batch Blue Card sign-off & YPT Two-Deep compliant Troop
//       Scoutmaster / Advancement Chair completion message generator)
//   5. [Family -> Home & Sync]    FamilyFridgeCoCaptainPinboardEngine
//      (Top-3 pinned family priorities, Who-Has-Which-Kia toggle & dinner/
//       pickup owner board synced 2-way with Alyssa's iPhone 15 Plus)
//   6. [Watch -> Break & Hop]     WristInterOfficeAndBreakTimerMath
//      (30-minute lunch break countdown & wrist clinic-hop mileage helper)
//   7. [Driving / Android Auto]   AndroidAutoHeadUnitMirrorEngine
//      (Live 2023 Kia Soul 10.25" Infotainment Android Auto Mirror Snapshot
//       powering both native GeistCarAppService & in-app Head-Unit Mirror)
// ============================================================================

private fun roundTenthV63(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun roundCentsV63(v: Double): Double = (v * 100.0).roundToInt() / 100.0

private fun extractArraySliceV63(rawJson: String, field: String): String {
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
// 1. MISSED-PUNCH & SPLIT-SHIFT INTER-OFFICE TRANSFER ENGINE
// ============================================================================

data class StalePunchAlert(
    val entryId: String,
    val dateIso: String,
    val clinicId: String,
    val clockInTime: String,
    val elapsedHours: Double,
    val reason: String,
)

data class InterOfficeTransferEntry(
    val id: String,
    val dateIso: String,
    val fromClinicId: String,
    val toClinicId: String,
    val transferMiles: Double,
    val notes: String = "",
)

object MissedPunchAndSplitShiftFixerEngine {
    const val SETTINGS_KEY = "v63InterOfficeTransferLogJson"

    fun parseTransfers(rawJson: String?): List<InterOfficeTransferEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV63(rawJson, "transfers")
        return Wave10JsonCodec.splitTopLevelObjects(arrJson).mapNotNull { obj ->
            val fromId = Wave10JsonCodec.getString(obj, "fromClinicId", "").trim()
            val toId = Wave10JsonCodec.getString(obj, "toClinicId", "").trim()
            val miles = Wave10JsonCodec.getDouble(obj, "transferMiles", 0.0)
            if (fromId.isBlank() || toId.isBlank() || miles <= 0.0) return@mapNotNull null
            InterOfficeTransferEntry(
                id = Wave10JsonCodec.getString(obj, "id", UUID.randomUUID().toString()),
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", LocalDate.now().toString()),
                fromClinicId = fromId,
                toClinicId = toId,
                transferMiles = roundTenthV63(miles),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }.sortedByDescending { it.dateIso }
    }

    fun encodeTransfers(list: List<InterOfficeTransferEntry>): String {
        val arr = list.sortedByDescending { it.dateIso }.joinToString(",", "[", "]") { t ->
            buildString {
                append("{")
                append("\"id\":\"${Wave10JsonCodec.esc(t.id)}\",")
                append("\"dateIso\":\"${Wave10JsonCodec.esc(t.dateIso)}\",")
                append("\"fromClinicId\":\"${Wave10JsonCodec.esc(t.fromClinicId)}\",")
                append("\"toClinicId\":\"${Wave10JsonCodec.esc(t.toClinicId)}\",")
                append("\"transferMiles\":${roundTenthV63(t.transferMiles)},")
                append("\"notes\":\"${Wave10JsonCodec.esc(t.notes)}\"")
                append("}")
            }
        }
        return "{\"transfers\":$arr}"
    }

    fun addTransfer(
        existing: List<InterOfficeTransferEntry>,
        dateIso: String,
        fromClinicId: String,
        toClinicId: String,
        transferMiles: Double,
        notes: String = "",
    ): List<InterOfficeTransferEntry> {
        if (fromClinicId.isBlank() || toClinicId.isBlank() || transferMiles <= 0.0) return existing
        val entry = InterOfficeTransferEntry(
            id = "hop-${UUID.randomUUID()}",
            dateIso = dateIso,
            fromClinicId = fromClinicId,
            toClinicId = toClinicId,
            transferMiles = roundTenthV63(transferMiles),
            notes = notes.trim(),
        )
        return (listOf(entry) + existing).sortedByDescending { it.dateIso }
    }

    /**
     * Inter-office clinic-to-clinic hops during the workday are 100% reimbursable at $0.76/mi
     * with NO -6.9 mi home-commute deduction (even between two local Berks clinics!).
     */
    fun computeTransferReimbursementUsd(
        transferMiles: Double,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): Double = roundCentsV63(transferMiles.coerceAtLeast(0.0) * ratePerMile)

    fun estimateInterOfficeMiles(fromClinic: ClinicEntity?, toClinic: ClinicEntity?): Double {
        if (fromClinic == null || toClinic == null) return 12.0
        if (fromClinic.id == toClinic.id) return 0.0
        val diff = abs(fromClinic.oneWayMiles - toClinic.oneWayMiles)
        // Triangle corridor heuristic across Berks / SE PA clinics (minimum 4.5 mi hop)
        return roundTenthV63(max(4.5, diff + 6.0))
    }

    fun detectStaleOrMissedPunches(
        timeEntries: List<TimeEntryEntity>,
        todayIso: String = LocalDate.now().toString(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<StalePunchAlert> {
        val alerts = ArrayList<StalePunchAlert>()
        timeEntries.filter { it.isActive }.forEach { te ->
            val elapsedHrs = if (te.clockInEpochMs > 0L && nowEpochMs > te.clockInEpochMs) {
                roundTenthV63((nowEpochMs - te.clockInEpochMs) / 3_600_000.0)
            } else {
                0.0
            }
            if (te.dateIso < todayIso) {
                alerts += StalePunchAlert(
                    entryId = te.id,
                    dateIso = te.dateIso,
                    clinicId = te.clinicId,
                    clockInTime = te.clockInTime,
                    elapsedHours = elapsedHrs,
                    reason = "Unclosed punch from previous day (${te.dateIso} in @ ${te.clockInTime})",
                )
            } else if (elapsedHrs >= 13.5) {
                alerts += StalePunchAlert(
                    entryId = te.id,
                    dateIso = te.dateIso,
                    clinicId = te.clinicId,
                    clockInTime = te.clockInTime,
                    elapsedHours = elapsedHrs,
                    reason = "Open punch running ${elapsedHrs}h — verify clock-out time",
                )
            }
        }
        return alerts
    }
}

// ============================================================================
// 2. LIVE LEAVE-BY BUFFER TUNER BY DAY-OF-WEEK ENGINE
// ============================================================================

data class WeekdayBufferProfile(
    val monExtraMin: Int = 8,
    val tueExtraMin: Int = 5,
    val wedExtraMin: Int = 5,
    val thuExtraMin: Int = 6,
    val friExtraMin: Int = 10,
    val satExtraMin: Int = 0,
    val sunExtraMin: Int = 0,
    val corridorNote: String = "Mon US-422 E morning rush (+8m) · Fri US-222 S / PA Turnpike (+10m)",
) {
    fun extraMinutesFor(dow: DayOfWeek): Int = when (dow) {
        DayOfWeek.MONDAY -> monExtraMin
        DayOfWeek.TUESDAY -> tueExtraMin
        DayOfWeek.WEDNESDAY -> wedExtraMin
        DayOfWeek.THURSDAY -> thuExtraMin
        DayOfWeek.FRIDAY -> friExtraMin
        DayOfWeek.SATURDAY -> satExtraMin
        DayOfWeek.SUNDAY -> sunExtraMin
    }
}

data class TunedLeaveByResult(
    val dateIso: String,
    val dayOfWeekLabel: String,
    val standardLeaveBy24: String,
    val tunedLeaveBy24: String,
    val weekdayExtraMinutes: Int,
    val totalLeadMinutes: Int,
)

object WeekdayCorridorBufferTunerEngine {
    const val SETTINGS_KEY = "v63WeekdayLeaveBufferJson"
    private val fmt24 = DateTimeFormatter.ofPattern("HH:mm")

    fun parseProfile(rawJson: String?): WeekdayBufferProfile {
        if (rawJson.isNullOrBlank()) return WeekdayBufferProfile()
        val def = WeekdayBufferProfile()
        return WeekdayBufferProfile(
            monExtraMin = Wave10JsonCodec.getInt(rawJson, "monExtraMin", def.monExtraMin).coerceIn(0, 45),
            tueExtraMin = Wave10JsonCodec.getInt(rawJson, "tueExtraMin", def.tueExtraMin).coerceIn(0, 45),
            wedExtraMin = Wave10JsonCodec.getInt(rawJson, "wedExtraMin", def.wedExtraMin).coerceIn(0, 45),
            thuExtraMin = Wave10JsonCodec.getInt(rawJson, "thuExtraMin", def.thuExtraMin).coerceIn(0, 45),
            friExtraMin = Wave10JsonCodec.getInt(rawJson, "friExtraMin", def.friExtraMin).coerceIn(0, 45),
            satExtraMin = Wave10JsonCodec.getInt(rawJson, "satExtraMin", def.satExtraMin).coerceIn(0, 45),
            sunExtraMin = Wave10JsonCodec.getInt(rawJson, "sunExtraMin", def.sunExtraMin).coerceIn(0, 45),
            corridorNote = Wave10JsonCodec.getString(rawJson, "corridorNote", def.corridorNote),
        )
    }

    fun encodeProfile(p: WeekdayBufferProfile): String = buildString {
        append("{")
        append("\"monExtraMin\":${p.monExtraMin},")
        append("\"tueExtraMin\":${p.tueExtraMin},")
        append("\"wedExtraMin\":${p.wedExtraMin},")
        append("\"thuExtraMin\":${p.thuExtraMin},")
        append("\"friExtraMin\":${p.friExtraMin},")
        append("\"satExtraMin\":${p.satExtraMin},")
        append("\"sunExtraMin\":${p.sunExtraMin},")
        append("\"corridorNote\":\"${Wave10JsonCodec.esc(p.corridorNote)}\"")
        append("}")
    }

    fun computeTunedLeaveBy(
        dateIso: String,
        startTime24: String,
        estDriveMinutes: Int,
        baseBufferMinutes: Int = 15,
        profile: WeekdayBufferProfile = WeekdayBufferProfile(),
    ): TunedLeaveByResult {
        val ld = runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.now())
        val extra = profile.extraMinutesFor(ld.dayOfWeek)
        val stdLeave = CommuteMath.computeLeaveBy24(startTime24, estDriveMinutes, baseBufferMinutes)
        val totalLead = estDriveMinutes + baseBufferMinutes + extra
        val startLt = runCatching { LocalTime.parse(startTime24, fmt24) }.getOrDefault(LocalTime.of(8, 0))
        val tunedLeave = startLt.minusMinutes(totalLead.toLong()).format(fmt24)
        return TunedLeaveByResult(
            dateIso = ld.toString(),
            dayOfWeekLabel = ld.dayOfWeek.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() },
            standardLeaveBy24 = stdLeave,
            tunedLeaveBy24 = tunedLeave,
            weekdayExtraMinutes = extra,
            totalLeadMinutes = totalLead,
        )
    }
}

// ============================================================================
// 3. PROVIDER SCHEDULE & FLOAT PREFERENCE MATRIX ENGINE (100% ZERO PHI)
// ============================================================================

data class ProviderFloatProfile(
    val id: String,
    val providerTitle: String, // Staff/Provider name only — strictly zero patient PHI!
    val primaryClinicId: String,
    val biopsyAndTrayPace: String,
    val cryoAndLidoPref: String,
    val emaFlowNote: String,
)

object ProviderFloatPreferenceMatrixEngine {
    const val SETTINGS_KEY = "v63ProviderFloatMatrixJson"

    fun defaultProfiles(): List<ProviderFloatProfile> = listOf(
        ProviderFloatProfile(
            id = "prov-gen-derm",
            providerTitle = "General Derm Fast-Track Template",
            primaryClinicId = "douglassville",
            biopsyAndTrayPace = "Shave 15c blade + aluminum chloride · Punch 4mm w/ 4-0 nylon",
            cryoAndLidoPref = "1% Lido w/ Epi buffered · Cry-Ac fine B-tip ready",
            emaFlowNote = "Pre-stage pathology jars & consent iPad before entering room",
        ),
        ProviderFloatProfile(
            id = "prov-surgical-exc",
            providerTitle = "Surgical / Excision Float Template",
            primaryClinicId = "exeter",
            biopsyAndTrayPace = "Standard surgical pack + 3-0/4-0 absorbable deep & 5-0 top",
            cryoAndLidoPref = "2% Lido w/ Epi drawn & dated · Hyfrecator grounding checked",
            emaFlowNote = "Confirm dressing pressure-pack supplies & post-op care sheet printed",
        ),
    )

    fun parseProfiles(rawJson: String?): List<ProviderFloatProfile> {
        if (rawJson.isNullOrBlank()) return defaultProfiles()
        val arrJson = if (rawJson.trim().startsWith("[")) rawJson else extractArraySliceV63(rawJson, "providers")
        val parsed = Wave10JsonCodec.splitTopLevelObjects(arrJson).mapNotNull { obj ->
            val name = Wave10JsonCodec.getString(obj, "providerTitle", "").trim()
            if (name.isBlank()) return@mapNotNull null
            ProviderFloatProfile(
                id = Wave10JsonCodec.getString(obj, "id", UUID.randomUUID().toString()),
                providerTitle = name,
                primaryClinicId = Wave10JsonCodec.getString(obj, "primaryClinicId", "douglassville"),
                biopsyAndTrayPace = Wave10JsonCodec.getString(obj, "biopsyAndTrayPace", ""),
                cryoAndLidoPref = Wave10JsonCodec.getString(obj, "cryoAndLidoPref", ""),
                emaFlowNote = Wave10JsonCodec.getString(obj, "emaFlowNote", ""),
            )
        }
        return parsed.ifEmpty { defaultProfiles() }
    }

    fun encodeProfiles(list: List<ProviderFloatProfile>): String {
        val arr = list.joinToString(",", "[", "]") { p ->
            buildString {
                append("{")
                append("\"id\":\"${Wave10JsonCodec.esc(p.id)}\",")
                append("\"providerTitle\":\"${Wave10JsonCodec.esc(p.providerTitle)}\",")
                append("\"primaryClinicId\":\"${Wave10JsonCodec.esc(p.primaryClinicId)}\",")
                append("\"biopsyAndTrayPace\":\"${Wave10JsonCodec.esc(p.biopsyAndTrayPace)}\",")
                append("\"cryoAndLidoPref\":\"${Wave10JsonCodec.esc(p.cryoAndLidoPref)}\",")
                append("\"emaFlowNote\":\"${Wave10JsonCodec.esc(p.emaFlowNote)}\"")
                append("}")
            }
        }
        return "{\"providers\":$arr}"
    }

    fun upsertProfile(
        existing: List<ProviderFloatProfile>,
        profile: ProviderFloatProfile,
    ): List<ProviderFloatProfile> =
        listOf(profile) + existing.filterNot { it.id == profile.id }
}

// ============================================================================
// 4. BLUE CARD BATCH SIGN-OFF & YPT TROOP LEADER DRAFT ENGINE
// ============================================================================

data class BatchBlueCardScoutRow(
    val scoutName: String,
    val troop: String,
    val status: String, // "Completed" | "Partial"
    val completedReqsSummary: String = "All requirements verified",
)

object BlueCardBatchSignOffAndYptDraftEngine {
    const val SETTINGS_KEY = "v63BatchSignOffHistoryJson"

    fun buildYptSafeTroopLeaderDraft(
        badgeName: String,
        sessionDateIso: String,
        troopLabel: String,
        rows: List<BatchBlueCardScoutRow>,
        counselorName: String = "Chad Geist",
    ): String = buildString {
        appendLine("Subject: [${troopLabel.ifBlank { "Troop" }}] $badgeName Merit Badge Blue Card Sign-Off ($sessionDateIso)")
        appendLine()
        appendLine("YPT Two-Deep Adult Notice: Per Scouting America Youth Protection guidelines, please keep a parent/guardian or second registered adult leader copied on all Scout correspondence.")
        appendLine()
        appendLine("Hello Scoutmaster & Advancement Chair,")
        appendLine()
        appendLine("Here is the $badgeName Merit Badge counseling summary from $sessionDateIso:")
        if (rows.isEmpty()) {
            appendLine("• (Select or add Scouts to include in batch sign-off)")
        } else {
            rows.forEach { r ->
                val tag = if (r.status.equals("Completed", ignoreCase = true)) "COMPLETED (Blue Card Ready)" else "PARTIAL (${r.completedReqsSummary})"
                appendLine("• ${r.scoutName} (${r.troop.ifBlank { troopLabel.ifBlank { "Troop" } }}) — $tag")
            }
        }
        appendLine()
        appendLine(" ready for Scoutbook Plus / Internet Advancement 2.0 entry and physical/digital Blue Card signature.")
        appendLine()
        appendLine("Yours in Scouting,")
        appendLine(counselorName)
        append("Merit Badge Counselor & Unit Commissioner · Frontier District · Hawk Mountain Council #528")
    }
}

// ============================================================================
// 5. WEEKLY FAMILY FRIDGE & CO-CAPTAIN PINBOARD ENGINE (2-WAY SYNCED)
// ============================================================================

data class FamilyFridgePinboardState(
    val kia2023Driver: String = "Chad (Travel Clinic)",
    val kia2016Driver: String = "Alyssa (Home / Kids)",
    val dinnerPlanNote: String = "Quick weeknight dinner @ 19508",
    val kidsPickupOwner: String = "Alyssa afternoon / Chad evening handoff",
    val pin1: String = "Confirm this week's clinic & sports pickups",
    val pin2: String = "Check Aubree & Chase gear / band bags",
    val pin3: String = "Quick check-in call with Mom (Donna)",
    val updatedDateIso: String = "",
)

object FamilyFridgeCoCaptainPinboardEngine {
    const val SETTINGS_KEY = "v63FamilyFridgePinboardJson"

    fun parseState(rawJson: String?): FamilyFridgePinboardState {
        if (rawJson.isNullOrBlank()) return FamilyFridgePinboardState()
        val def = FamilyFridgePinboardState()
        return FamilyFridgePinboardState(
            kia2023Driver = Wave10JsonCodec.getString(rawJson, "kia2023Driver", def.kia2023Driver),
            kia2016Driver = Wave10JsonCodec.getString(rawJson, "kia2016Driver", def.kia2016Driver),
            dinnerPlanNote = Wave10JsonCodec.getString(rawJson, "dinnerPlanNote", def.dinnerPlanNote),
            kidsPickupOwner = Wave10JsonCodec.getString(rawJson, "kidsPickupOwner", def.kidsPickupOwner),
            pin1 = Wave10JsonCodec.getString(rawJson, "pin1", def.pin1),
            pin2 = Wave10JsonCodec.getString(rawJson, "pin2", def.pin2),
            pin3 = Wave10JsonCodec.getString(rawJson, "pin3", def.pin3),
            updatedDateIso = Wave10JsonCodec.getString(rawJson, "updatedDateIso", ""),
        )
    }

    fun encodeState(s: FamilyFridgePinboardState): String = buildString {
        append("{")
        append("\"kia2023Driver\":\"${Wave10JsonCodec.esc(s.kia2023Driver)}\",")
        append("\"kia2016Driver\":\"${Wave10JsonCodec.esc(s.kia2016Driver)}\",")
        append("\"dinnerPlanNote\":\"${Wave10JsonCodec.esc(s.dinnerPlanNote)}\",")
        append("\"kidsPickupOwner\":\"${Wave10JsonCodec.esc(s.kidsPickupOwner)}\",")
        append("\"pin1\":\"${Wave10JsonCodec.esc(s.pin1)}\",")
        append("\"pin2\":\"${Wave10JsonCodec.esc(s.pin2)}\",")
        append("\"pin3\":\"${Wave10JsonCodec.esc(s.pin3)}\",")
        append("\"updatedDateIso\":\"${Wave10JsonCodec.esc(s.updatedDateIso)}\"")
        append("}")
    }
}

// ============================================================================
// 6. WRIST INTER-OFFICE HOP & 30-MINUTE LUNCH BREAK COUNTDOWN HELPER
// ============================================================================

object WristInterOfficeAndBreakTimerMath {
    const val DEFAULT_LUNCH_BREAK_SECONDS = 30 * 60 // 1800s

    fun formatCountdownMmSs(remainingSeconds: Int): String {
        val clamped = remainingSeconds.coerceAtLeast(0)
        val mm = clamped / 60
        val ss = clamped % 60
        return String.format(Locale.US, "%02d:%02d", mm, ss)
    }
}

// ============================================================================
// 7. ANDROID AUTO MIRROR (PHASE 1) — 2023 KIA SOUL HEAD-UNIT SNAPSHOT ENGINE
// ============================================================================

data class AndroidAutoHeadUnitSnapshot(
    val headUnitTitle: String,
    val primaryDestinationTitle: String,
    val primarySubtitle: String,
    val navigationQuery: String,
    val tunedLeaveBy12h: String,
    val weekdayBufferMinutes: Int,
    val clockStatusLine: String,
    val kiaStatusLine: String,
    val purviewNextLine: String,
    val isWorkShiftDay: Boolean,
)

object AndroidAutoHeadUnitMirrorEngine {
    const val SETTINGS_KEY = "v63AndroidAutoMirrorPrefsJson"

    fun buildHeadUnitSnapshot(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        councilEvents: List<CouncilEventEntity>,
        settings: Map<String, String>,
    ): AndroidAutoHeadUnitSnapshot {
        val clinicMap = clinics.associateBy { it.id }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val activeEntry = timeEntries.firstOrNull { it.isActive }
        val bufferProfile = WeekdayCorridorBufferTunerEngine.parseProfile(
            settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]
        )

        val kia = vehicles.firstOrNull { it.id == (settings["activeVehicleId"] ?: "kia-2023") }
            ?: vehicles.firstOrNull()
        val oilLeft = kia?.let { (it.oilIntervalMiles - (it.odometer - it.lastOilOdometer)).coerceAtLeast(0) } ?: 5000
        val kiaLine = if (kia != null) {
            "${kia.name} · ${String.format(Locale.US, "%,d", kia.odometer)} mi · Oil ${String.format(Locale.US, "%,d", oilLeft)} mi left"
        } else {
            "2023 Kia Soul · Ready for Android Auto"
        }

        val nextPurview = councilEvents
            .filter { it.dateIso >= todayIso && CalendarPurviewFilter.isCouncilEventInPurview(it) }
            .minByOrNull { it.dateIso }
        val purviewLine = if (nextPurview != null) {
            "[${nextPurview.district}] ${nextPurview.title} (${nextPurview.dateIso})"
        } else {
            "Frontier & Hawk Mountain #528 Purview Clear"
        }

        val clockLine = if (activeEntry != null) {
            val cName = clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
            if (activeEntry.isOnBreak) "⏸ On Break · $cName" else "● Clocked In · $cName (since ${CommuteMath.formatTime12h(activeEntry.clockInTime)})"
        } else {
            "Off Clock · Tap 'Clock In' on Arrival"
        }

        if (todayShift != null) {
            val clinic = clinicMap[todayShift.clinicId]
            val cName = clinic?.name ?: todayShift.clinicId
            val driveMin = clinic?.estDriveMinutes ?: 25
            val tuned = WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
                dateIso = todayIso,
                startTime24 = todayShift.startTime,
                estDriveMinutes = driveMin,
                baseBufferMinutes = todayShift.bufferMinutes,
                profile = bufferProfile,
            )
            val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
            val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
            val reimbUsd = CommuteMath.reimbursementDollars(todayShift.roundTripMiles, deduct, rate, todayShift.clinicId)
            val tuned12 = CommuteMath.formatTime12h(tuned.tunedLeaveBy24)
            val destAddr = clinic?.address?.ifBlank { "Dermatology Partners $cName" } ?: "Dermatology Partners $cName"

            return AndroidAutoHeadUnitSnapshot(
                headUnitTitle = "Geist Auto · 2023 Kia Soul",
                primaryDestinationTitle = "Today: Derm Partners — $cName",
                primarySubtitle = "Leave 19508 by $tuned12 (+${tuned.weekdayExtraMinutes}m ${tuned.dayOfWeekLabel} buffer) · ~${driveMin}m · Reimb ${CommuteMath.formatUsd(reimbUsd)}",
                navigationQuery = destAddr,
                tunedLeaveBy12h = tuned12,
                weekdayBufferMinutes = tuned.weekdayExtraMinutes,
                clockStatusLine = clockLine,
                kiaStatusLine = kiaLine,
                purviewNextLine = purviewLine,
                isWorkShiftDay = true,
            )
        }

        val rule = runCatching { WeeklyGuardrails.ruleForDate(todayIso) }.getOrNull()
        return AndroidAutoHeadUnitSnapshot(
            headUnitTitle = "Geist Auto · 2023 Kia Soul",
            primaryDestinationTitle = "Off-Day Kia Mode · Birdsboro (19508)",
            primarySubtitle = "${rule?.label ?: "Off Clinic"} · 1-Tap Camps, Ballfields & Home Routing",
            navigationQuery = nextPurview?.location?.ifBlank { "Birdsboro, PA 19508" } ?: "Birdsboro, PA 19508",
            tunedLeaveBy12h = "Flexible",
            weekdayBufferMinutes = 0,
            clockStatusLine = clockLine,
            kiaStatusLine = kiaLine,
            purviewNextLine = purviewLine,
            isWorkShiftDay = false,
        )
    }
}
