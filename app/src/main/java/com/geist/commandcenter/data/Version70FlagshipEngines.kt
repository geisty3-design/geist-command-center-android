package com.geist.commandcenter.data

import com.geist.commandcenter.ui.GeistUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 WAVE 5 (v7.0.0 · Build 70000 · MAJOR UPGRADE #1)
//   1. [Android Home-Screen]      HomeScreenWidgetV70BriefEngine
//      (Upgraded 4x2 Morning Shift/Bedtime/Family Widget + Brand-New 4x1
//       1-Tap Time Clock & Dual-Kia Odometer Strip Widget)
//   2. [Pixel Watch 4 · v7.0.0]   PixelWatchCouchScoreEngine (+ Tile v700 & PS5 Deck)
//      (Wrist Couch Score Tapper for CFB 27, Madden 27, MLB 26, NBA 2K & NHL +
//       instant wrist 2-Minute Victory Kneel-Down check)
//   3. [Family Co-Captain]        CoCaptainLiveArrivalAndWeekendEngine
//      (Alyssa iPhone 15 Plus Live "Heading Home to 19508" Arrival Bar +
//       Shared Sat/Sun Weekend Gameplan Grid — 2-way Co-Captain synced)
//   4. [Autopilot]                SundayOneSwitchWeekAutoArmEngine
//      (Sunday Night 1-Switch Week Auto-Arm: 7-day shifts, tax-free mileage,
//       every night's office-based bedtime, Hawk Mountain/Frontier purview & Donna stops)
//   5. [Data Safety]              VersionedBackupDiffRestoreEngine
//      (Versioned .geistbackup Snapshot Diff & 6-Section Selective Restore Studio)
//   6. [PlayStation Hub]          PlayStationCareerStudioEngine
//      (CFB 27 Road to Glory, Madden 27 Superstar & MLB The Show 26 RTTS Career Studio)
//   7. [Android Auto Mirror 1.0]  AndroidAutoMirrorV1Engine
//      (2023 Kia Soul 10.25" MediaBrowserServiceCompat 1.0: Live Shift Elapsed
//       Now-Playing Bar + 1-Tap "Heading Home to 19508" ETA & Alyssa Dispatch)
// ============================================================================

private fun roundTenthV70(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun roundCentsV70(v: Double): Double = (v * 100.0).roundToInt() / 100.0

private fun getBoolV70(raw: String, field: String, default: Boolean): Boolean {
    val m = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(raw) ?: return default
    return m.groupValues[1] == "true"
}

private fun extractArraySliceV70(rawJson: String, field: String): String {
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

private fun extractObjectSliceV70(rawJson: String, field: String): String {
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

// ============================================================================
// 1. NATIVE PIXEL HOME-SCREEN WIDGETS 2.0 BRIEFING & 4x1 STRIP ENGINE
// ============================================================================

data class HomeScreenWidgetsV70Snapshot(
    val fourByTwoEyebrow: String,
    val fourByTwoHeadline: String,
    val fourByTwoSubline: String,
    val fourByTwoBedtimeBadge: String,
    val fourByOneStatusTitle: String,
    val fourByOneKiaOdoLine: String,
    val fourByOneButtonLabel: String,
    val isClockedIn: Boolean,
)

object HomeScreenWidgetV70BriefEngine {

    fun buildSnapshot(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        familyItems: List<FamilyItemEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): HomeScreenWidgetsV70Snapshot {
        val clinicMap = clinics.associateBy { it.id }
        val activeEntry = timeEntries.firstOrNull { it.isActive }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val isWorkDay = OrganizationSectionEngine.isScheduledToWorkOnDate(todayIso, shifts, timeEntries)

        val bedPrefs = NextDayOfficeBedtimePlannerEngine.parsePrefs(
            settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY],
            todayIso,
        )
        val tomorrowBedPlan = NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = todayIso,
            clinics = clinics,
            shifts = shifts,
            prefs = bedPrefs,
        )
        val bedtimeShort = "🌙 Bed ${tomorrowBedPlan.bedtime12h}"

        val activeVehId = settings["activeVehicleId"] ?: "kia-2023"
        val veh = vehicles.firstOrNull { it.id == activeVehId } ?: vehicles.firstOrNull()
        val vehShort = if (veh?.id == "kia-2016" || veh?.name?.contains("2016") == true) "2016 Soul" else "2023 Soul"
        val odoFmt = String.format(Locale.US, "%,d", veh?.odometer ?: 0)
        val oilRem = veh?.let { (it.lastOilOdometer + it.oilIntervalMiles) - it.odometer } ?: 3500
        val kiaLine = "$vehShort · $odoFmt mi (Oil ${String.format(Locale.US, "%,d", oilRem)} mi)"

        val arrival = CoCaptainLiveArrivalAndWeekendEngine.parseArrival(
            settings[CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY]
        )
        val nextFamily = familyItems.firstOrNull { !it.completed }

        return if (activeEntry != null) {
            val loc = if (activeEntry.clinicId == "admin") "Admin" else clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
            val worked = TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(activeEntry, nowEpochMs))
            HomeScreenWidgetsV70Snapshot(
                fourByTwoEyebrow = "WORK LIVE · $bedtimeShort",
                fourByTwoHeadline = if (activeEntry.isOnBreak) "⏸ Break · $loc ($worked)" else "● Clocked In · $loc ($worked)",
                fourByTwoSubline = if (arrival.updatedDateIso == todayIso && arrival.statusCode == "HEADING_HOME_19508") {
                    "ETA 19508 ~${arrival.etaTo19508Time12h} · Bed ${tomorrowBedPlan.bedtime12h} (${tomorrowBedPlan.officeName})"
                } else {
                    "Tonight: ${tomorrowBedPlan.bedtime12h} (${tomorrowBedPlan.officeName}) · ${nextFamily?.title ?: "Family clear"}"
                },
                fourByTwoBedtimeBadge = bedtimeShort,
                fourByOneStatusTitle = if (activeEntry.isOnBreak) "⏸ $loc · $worked" else "● $loc · $worked",
                fourByOneKiaOdoLine = kiaLine,
                fourByOneButtonLabel = "Clock Out",
                isClockedIn = true,
            )
        } else if (isWorkDay && todayShift != null) {
            val loc = clinicMap[todayShift.clinicId]?.name ?: todayShift.clinicId
            val leave12 = CommuteMath.formatTime12h(todayShift.leaveBy)
            HomeScreenWidgetsV70Snapshot(
                fourByTwoEyebrow = "WORK TODAY · $bedtimeShort",
                fourByTwoHeadline = "Work · $loc (Leave $leave12)",
                fourByTwoSubline = "${CommuteMath.formatTime12h(todayShift.startTime)}–${CommuteMath.formatTime12h(todayShift.endTime)} · Tonight bed ${tomorrowBedPlan.bedtime12h}",
                fourByTwoBedtimeBadge = bedtimeShort,
                fourByOneStatusTitle = "$loc · Leave $leave12",
                fourByOneKiaOdoLine = kiaLine,
                fourByOneButtonLabel = "Clock In",
                isClockedIn = false,
            )
        } else {
            HomeScreenWidgetsV70Snapshot(
                fourByTwoEyebrow = "OFF-DAY FAMILY · $bedtimeShort",
                fourByTwoHeadline = kiaLine,
                fourByTwoSubline = "${nextFamily?.let { "Family: ${it.title}" } ?: "Birdsboro 19508"} · Tonight bed ${tomorrowBedPlan.bedtime12h}",
                fourByTwoBedtimeBadge = bedtimeShort,
                fourByOneStatusTitle = "Off Clock · Birdsboro 19508",
                fourByOneKiaOdoLine = kiaLine,
                fourByOneButtonLabel = "Clock In",
                isClockedIn = false,
            )
        }
    }
}

// ============================================================================
// 2. PIXEL WATCH 4 WRIST PLAYSTATION COUCH SCORE TAPPER ENGINE
// ============================================================================

data class WristCouchMatchState(
    val gameTitle: String = "CFB 27",
    val myTeamLabel: String = "PSU",
    val oppTeamLabel: String = "OPP",
    val myScore: Int = 0,
    val oppScore: Int = 0,
    val periodLabel: String = "Q1",
    val secondsLeftInGame: Int = 105,
    val oppTimeouts: Int = 1,
)

object PixelWatchCouchScoreEngine {
    val SUPPORTED_GAMES: List<String> = listOf("CFB 27", "Madden 27", "MLB 26", "NBA 2K", "EA NHL")

    fun nextPeriod(gameTitle: String, current: String): String {
        val seq = if (gameTitle.contains("MLB")) {
            listOf("1st", "2nd", "3rd", "4th", "5th", "6th", "7th", "8th", "9th", "Extras")
        } else if (gameTitle.contains("NHL")) {
            listOf("P1", "P2", "P3", "OT")
        } else {
            listOf("Q1", "Q2", "Q3", "Q4", "OT")
        }
        val idx = seq.indexOf(current)
        return seq[(idx + 1) % seq.size]
    }

    fun scoreButtonsForGame(gameTitle: String): List<Int> = when {
        gameTitle.contains("CFB") || gameTitle.contains("Madden") -> listOf(7, 3, 2, 1)
        gameTitle.contains("NBA") -> listOf(3, 2, 1)
        else -> listOf(1, 2, 4)
    }

    fun evaluateWristVictoryKneel(state: WristCouchMatchState): String {
        if (!state.gameTitle.contains("CFB") && !state.gameTitle.contains("Madden")) {
            val lead = state.myScore - state.oppScore
            return if (lead > 0) "🟢 Up +$lead in ${state.periodLabel}" else if (lead == 0) "🟡 Tied ${state.myScore}-${state.oppScore}" else "🔴 Trail $lead in ${state.periodLabel}"
        }
        if (state.myScore <= state.oppScore) {
            return "🔴 Trail/Tied (${state.myScore}-${state.oppScore}) · Hurry-Up / 2-Min Drill"
        }
        val eval = PlayStationH2hAndClockLabEngine.evaluateVictoryKneelClock(
            secondsRemaining = state.secondsLeftInGame,
            opponentTimeouts = state.oppTimeouts,
        )
        return if (eval.canKneelOutToZero) {
            "🟢 KNEEL OUT 0:00 (${eval.kneelsRequired}x Kneel)"
        } else {
            "🟡 NEED 1ST DOWN (Chew Clock ON)"
        }
    }
}

// ============================================================================
// 3. FAMILY CO-CAPTAIN LIVE ARRIVAL BAR & SHARED WEEKEND GAMEPLAN ENGINE
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

data class CoCaptainLiveArrivalState(
    val statusCode: String = "HOME_AT_19508", // "AT_CLINIC" | "HEADING_HOME_19508" | "CORRIDOR_STOP" | "HOME_AT_19508"
    val statusHeadline: String = "Home in Birdsboro (19508)",
    val originOfficeName: String = "Birdsboro",
    val departedTime12h: String = "",
    val etaTo19508Time12h: String = "",
    val driveMinutes: Int = 0,
    val corridorStopNote: String = "",
    val updatedDateIso: String = "",
    val smsReadyBody: String = "",
)

data class SharedWeekendGameplanSlot(
    val slotId: String,           // "sat-am" | "sat-pm" | "sat-eve" | "sun-am" | "sun-pm" | "sun-eve"
    val slotLabel: String,        // "Sat Morning" .. "Sun Evening"
    val planTitle: String,
    val driverOrLead: String,     // "Chad & Alyssa" | "Chad (2023 Kia)" | "Alyssa (2016 Kia)" | "Whole Family"
    val categoryTag: String,      // "Sports & Band" | "Scouting #528" | "Mom Donna & Home" | "PS5 & Recharge"
    val readyChecked: Boolean = false,
)

object CoCaptainLiveArrivalAndWeekendEngine {
    const val ARRIVAL_SETTINGS_KEY = "v70CoCaptainLiveArrivalJson"
    const val WEEKEND_SETTINGS_KEY = "v70SharedWeekendGameplanJson"

    fun parseArrival(rawJson: String?): CoCaptainLiveArrivalState {
        if (rawJson.isNullOrBlank()) return CoCaptainLiveArrivalState()
        return CoCaptainLiveArrivalState(
            statusCode = Wave10JsonCodec.getString(rawJson, "statusCode", "HOME_AT_19508"),
            statusHeadline = Wave10JsonCodec.getString(rawJson, "statusHeadline", "Home in Birdsboro (19508)"),
            originOfficeName = Wave10JsonCodec.getString(rawJson, "originOfficeName", "Birdsboro"),
            departedTime12h = Wave10JsonCodec.getString(rawJson, "departedTime12h", ""),
            etaTo19508Time12h = Wave10JsonCodec.getString(rawJson, "etaTo19508Time12h", ""),
            driveMinutes = Wave10JsonCodec.getInt(rawJson, "driveMinutes", 0),
            corridorStopNote = Wave10JsonCodec.getString(rawJson, "corridorStopNote", ""),
            updatedDateIso = Wave10JsonCodec.getString(rawJson, "updatedDateIso", ""),
            smsReadyBody = Wave10JsonCodec.getString(rawJson, "smsReadyBody", ""),
        )
    }

    fun encodeArrival(st: CoCaptainLiveArrivalState): String = buildString {
        append("{")
        append("\"statusCode\":\"${Wave10JsonCodec.esc(st.statusCode)}\",")
        append("\"statusHeadline\":\"${Wave10JsonCodec.esc(st.statusHeadline)}\",")
        append("\"originOfficeName\":\"${Wave10JsonCodec.esc(st.originOfficeName)}\",")
        append("\"departedTime12h\":\"${Wave10JsonCodec.esc(st.departedTime12h)}\",")
        append("\"etaTo19508Time12h\":\"${Wave10JsonCodec.esc(st.etaTo19508Time12h)}\",")
        append("\"driveMinutes\":${st.driveMinutes},")
        append("\"corridorStopNote\":\"${Wave10JsonCodec.esc(st.corridorStopNote)}\",")
        append("\"updatedDateIso\":\"${Wave10JsonCodec.esc(st.updatedDateIso)}\",")
        append("\"smsReadyBody\":\"${Wave10JsonCodec.esc(st.smsReadyBody)}\"")
        append("}")
    }

    fun buildHeadingHomeDispatch(
        todayIso: String,
        nowTime24: String,
        clinic: ClinicEntity?,
        corridorStopNote: String = "",
        extraStopMinutes: Int = if (corridorStopNote.isNotBlank()) 12 else 0,
    ): CoCaptainLiveArrivalState {
        val officeName = clinic?.name ?: "Clinic"
        val baseDrive = (clinic?.estDriveMinutes ?: 25).coerceAtLeast(5)
        val totalMin = baseDrive + extraStopMinutes.coerceAtLeast(0)
        val nowLt = runCatching { LocalTime.parse(nowTime24) }.getOrDefault(LocalTime.of(17, 0))
        val etaLt = nowLt.plusMinutes(totalMin.toLong())
        val fmt24 = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        val dep12 = CommuteMath.formatTime12h(nowLt.format(fmt24))
        val eta12 = CommuteMath.formatTime12h(etaLt.format(fmt24))
        val code = if (corridorStopNote.isNotBlank()) "CORRIDOR_STOP" else "HEADING_HOME_19508"
        val headline = if (corridorStopNote.isNotBlank()) {
            "🚗 Heading 19508 via Stop · ETA ~$eta12"
        } else {
            "🚗 Heading Home from $officeName · ETA ~$eta12"
        }
        val stopClause = if (corridorStopNote.isNotBlank()) " Quick stop on corridor: $corridorStopNote." else ""
        val sms = "Hey Alyssa! Just wrapped up at Dermatology Partners $officeName ($dep12) — heading home to 19508 now!$stopClause ETA ~$eta12 (~${totalMin}m)."
        return CoCaptainLiveArrivalState(
            statusCode = code,
            statusHeadline = headline,
            originOfficeName = officeName,
            departedTime12h = dep12,
            etaTo19508Time12h = eta12,
            driveMinutes = totalMin,
            corridorStopNote = corridorStopNote,
            updatedDateIso = todayIso,
            smsReadyBody = sms,
        )
    }

    fun defaultWeekendSlots(): List<SharedWeekendGameplanSlot> = listOf(
        SharedWeekendGameplanSlot(
            slotId = "sat-am",
            slotLabel = "Sat Morning",
            planTitle = "Youth Sideline / Band / Campout Departure & Coffee",
            driverOrLead = "Chad & Alyssa",
            categoryTag = "Sports & Band",
            readyChecked = false,
        ),
        SharedWeekendGameplanSlot(
            slotId = "sat-pm",
            slotLabel = "Sat Afternoon",
            planTitle = "Aubree Softball / Chase Baseball-BICYFL & Grocery Run",
            driverOrLead = "Whole Family",
            categoryTag = "Sports & Band",
            readyChecked = false,
        ),
        SharedWeekendGameplanSlot(
            slotId = "sat-eve",
            slotLabel = "Sat Evening",
            planTitle = "Family Dinner + PS5 Couch H2H / Philly Game Night",
            driverOrLead = "Whole Family",
            categoryTag = "PS5 & Recharge",
            readyChecked = false,
        ),
        SharedWeekendGameplanSlot(
            slotId = "sun-am",
            slotLabel = "Sun Morning",
            planTitle = "Slow Breakfast, 19508 Reset & Check In on Mom (Donna)",
            driverOrLead = "Chad (2023 Kia)",
            categoryTag = "Mom Donna & Home",
            readyChecked = false,
        ),
        SharedWeekendGameplanSlot(
            slotId = "sun-pm",
            slotLabel = "Sun Afternoon",
            planTitle = "Aubree & Chase Scoutbook / BOR Prep + Meal & Scrubs Prep",
            driverOrLead = "Chad & Alyssa",
            categoryTag = "Scouting #528",
            readyChecked = false,
        ),
        SharedWeekendGameplanSlot(
            slotId = "sun-eve",
            slotLabel = "Sun Evening",
            planTitle = "Flip 1-Switch Week Auto-Arm & Early Monday Clinic Wind-Down",
            driverOrLead = "Chad & Alyssa",
            categoryTag = "Mom Donna & Home",
            readyChecked = false,
        ),
    )

    fun parseWeekendSlots(rawJson: String?): List<SharedWeekendGameplanSlot> {
        if (rawJson.isNullOrBlank()) return defaultWeekendSlots()
        val arr = extractArraySliceV70(rawJson, "slots").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultWeekendSlots()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "slotId", "").ifBlank { return@mapNotNull null }
            val label = Wave10JsonCodec.getString(o, "slotLabel", "").ifBlank { return@mapNotNull null }
            SharedWeekendGameplanSlot(
                slotId = id,
                slotLabel = label,
                planTitle = Wave10JsonCodec.getString(o, "planTitle", ""),
                driverOrLead = Wave10JsonCodec.getString(o, "driverOrLead", "Chad & Alyssa"),
                categoryTag = Wave10JsonCodec.getString(o, "categoryTag", "Mom Donna & Home"),
                readyChecked = getBoolV70(o, "readyChecked", false),
            )
        }.ifEmpty { defaultWeekendSlots() }
    }

    fun encodeWeekendSlots(slots: List<SharedWeekendGameplanSlot>): String = buildString {
        append("{\"slots\":[")
        slots.forEachIndexed { idx, s ->
            if (idx > 0) append(",")
            append("{")
            append("\"slotId\":\"${Wave10JsonCodec.esc(s.slotId)}\",")
            append("\"slotLabel\":\"${Wave10JsonCodec.esc(s.slotLabel)}\",")
            append("\"planTitle\":\"${Wave10JsonCodec.esc(s.planTitle)}\",")
            append("\"driverOrLead\":\"${Wave10JsonCodec.esc(s.driverOrLead)}\",")
            append("\"categoryTag\":\"${Wave10JsonCodec.esc(s.categoryTag)}\",")
            append("\"readyChecked\":${s.readyChecked}")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// 4. AUTOPILOT — SUNDAY NIGHT 1-SWITCH WEEK AUTO-ARM ENGINE
// ============================================================================

data class AutoArmDayRow(
    val dateIso: String,
    val dayLabel: String,
    val workOrOffSummary: String,
    val leaveBy12h: String,
    val priorNightBedtime12h: String,
    val scoutingPurviewNote: String,
    val guardrailShort: String,
)

data class SundayWeekAutoArmSummary(
    val targetMondayIso: String,
    val targetSundayIso: String,
    val isArmed: Boolean,
    val armedTimestampLabel: String,
    val scheduledShiftCount: Int,
    val totalCarMiles: Double,
    val projectedTaxFreeReimbUsd: Double,
    val inPurviewScoutingCount: Int,
    val bundledDonnaStopCount: Int,
    val dayRows: List<AutoArmDayRow>,
)

object SundayOneSwitchWeekAutoArmEngine {
    const val SETTINGS_KEY = "v70SundayWeekAutoArmJson"

    fun resolveUpcomingOrCurrentMonday(today: LocalDate): LocalDate {
        // On Friday/Saturday/Sunday, target the upcoming Monday; Mon-Thu targets current week's Monday
        return if (today.dayOfWeek.value >= DayOfWeek.FRIDAY.value) {
            today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        } else {
            today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
    }

    fun encodeArmedState(weekMondayIso: String, armed: Boolean, timestampLabel: String): String =
        "{\"armedMondayIso\":\"${Wave10JsonCodec.esc(weekMondayIso)}\"," +
            "\"isArmed\":$armed," +
            "\"armedTimestampLabel\":\"${Wave10JsonCodec.esc(timestampLabel)}\"}"

    fun evaluateWeekPlan(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        mbSessions: List<MbSessionEntity>,
        councilEvents: List<CouncilEventEntity>,
        settings: Map<String, String>,
        explicitMondayIso: String? = null,
    ): SundayWeekAutoArmSummary {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val monday = explicitMondayIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: resolveUpcomingOrCurrentMonday(today)
        val sunday = monday.plusDays(6)
        val clinicMap = clinics.associateBy { it.id }

        val rawArm = settings[SETTINGS_KEY].orEmpty()
        val savedMonday = Wave10JsonCodec.getString(rawArm, "armedMondayIso", "")
        val isArmed = savedMonday == monday.toString() && getBoolV70(rawArm, "isArmed", false)
        val stamp = if (isArmed) Wave10JsonCodec.getString(rawArm, "armedTimestampLabel", "Armed") else ""

        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val bedPrefs = NextDayOfficeBedtimePlannerEngine.parsePrefs(
            settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY],
            todayIso,
        )
        val dayFmt = DateTimeFormatter.ofPattern("EEE MMM d", Locale.US)

        val purviewCouncil = councilEvents.filter { CalendarPurviewFilter.isCouncilEventInPurview(it) }
        var shiftCnt = 0
        var carMi = 0.0
        var reimbUsd = 0.0
        var scoutCnt = 0
        val rows = ArrayList<AutoArmDayRow>(7)

        for (offset in 0L..6L) {
            val d = monday.plusDays(offset)
            val dIso = d.toString()
            val priorDayIso = d.minusDays(1).toString()
            val sh = shifts.filter { it.dateIso == dIso }.minByOrNull { it.startTime }
            val bedForThisMorning = NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
                todayIso = priorDayIso,
                clinics = clinics,
                shifts = shifts,
                mbSessions = mbSessions,
                councilEvents = purviewCouncil,
                prefs = bedPrefs,
            )

            val dayMbs = mbSessions.filter { it.dateIso == dIso }
            val dayCouncil = purviewCouncil.filter { it.dateIso == dIso }
            scoutCnt += dayMbs.size + dayCouncil.size
            val scoutNote = buildList {
                dayMbs.forEach { add("MBC: ${it.scoutName}") }
                dayCouncil.forEach { add("${it.district}: ${it.title}") }
            }.joinToString(" · ")

            val rule = WeeklyGuardrails.ruleFor(d.dayOfWeek)
            if (sh != null) {
                shiftCnt++
                carMi += sh.roundTripMiles
                val pay = CommuteMath.reimbursementDollars(sh.roundTripMiles, deduct, rate, sh.clinicId)
                reimbUsd += pay
                val cName = clinicMap[sh.clinicId]?.name ?: sh.clinicId
                rows += AutoArmDayRow(
                    dateIso = dIso,
                    dayLabel = d.format(dayFmt),
                    workOrOffSummary = "Work @ $cName (${CommuteMath.formatTime12h(sh.startTime)}–${CommuteMath.formatTime12h(sh.endTime)})",
                    leaveBy12h = CommuteMath.formatTime12h(sh.leaveBy),
                    priorNightBedtime12h = bedForThisMorning.bedtime12h,
                    scoutingPurviewNote = scoutNote,
                    guardrailShort = rule.shortLabel,
                )
            } else {
                rows += AutoArmDayRow(
                    dateIso = dIso,
                    dayLabel = d.format(dayFmt),
                    workOrOffSummary = "Off-Day Family & Kia Mode",
                    leaveBy12h = "—",
                    priorNightBedtime12h = bedForThisMorning.bedtime12h,
                    scoutingPurviewNote = scoutNote,
                    guardrailShort = rule.shortLabel,
                )
            }
        }

        val donnaMatches = DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
            todayIso = monday.toString(),
            errands = DonnaErrandAndShiftBundlerEngine.parseErrands(
                settings[DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY]
            ).filter { !it.completed },
            shifts = shifts.filter { it.dateIso in monday.toString()..sunday.toString() },
            clinics = clinics,
        )

        return SundayWeekAutoArmSummary(
            targetMondayIso = monday.toString(),
            targetSundayIso = sunday.toString(),
            isArmed = isArmed,
            armedTimestampLabel = stamp,
            scheduledShiftCount = shiftCnt,
            totalCarMiles = roundTenthV70(carMi),
            projectedTaxFreeReimbUsd = roundCentsV70(reimbUsd),
            inPurviewScoutingCount = scoutCnt,
            bundledDonnaStopCount = donnaMatches.size,
            dayRows = rows,
        )
    }
}

// ============================================================================
// 5. DATA SAFETY — VERSIONED .GEISTBACKUP DIFF & SELECTIVE SECTION RESTORE STUDIO
// ============================================================================

data class BackupSectionDiffRow(
    val sectionId: String,        // "WORK" | "SCOUTING" | "FAMILY" | "DRIVING" | "PLAYSTATION" | "JOURNAL_PHILLY"
    val sectionTitle: String,
    val backupItemCount: Int,
    val liveItemCount: Int,
    val deltaCount: Int,
    val detailSummary: String,
)

data class SavedCheckpointMeta(
    val id: String,
    val label: String,
    val createdDateIso: String,
    val versionTag: String,
    val totalRecordsCount: Int,
)

object VersionedBackupDiffRestoreEngine {
    const val CHECKPOINTS_SETTINGS_KEY = "v70BackupCheckpointsMetaJson"

    val ALL_SECTION_IDS: List<String> = listOf(
        "WORK",
        "SCOUTING",
        "FAMILY",
        "DRIVING",
        "PLAYSTATION",
        "JOURNAL_PHILLY",
    )

    private fun countTopLevelArrayObjects(rawBackupJson: String, arrayKey: String): Int {
        val slice = extractArraySliceV70(rawBackupJson, arrayKey)
        if (slice.isBlank()) return 0
        return Wave10JsonCodec.splitTopLevelObjects(slice).size
    }

    private fun extractSettingKeysInBackup(rawBackupJson: String): Set<String> {
        val settingsObj = extractObjectSliceV70(rawBackupJson, "settings")
        if (settingsObj.isBlank()) return emptySet()
        // Match top-level keys inside settings object
        return Regex("\"([A-Za-z0-9_]+)\"\\s*:").findAll(settingsObj)
            .map { it.groupValues[1] }
            .toSet()
    }

    fun classifySettingKeyToSection(key: String): String {
        val k = key.lowercase(Locale.US)
        return when {
            k.contains("playstation") || k.contains("cfb") || k.contains("madden") ||
                k.contains("dynasty") || k == "v59downtimetrophywatchjson" -> "PLAYSTATION"
            k.contains("scout") || k.contains("eagle") || k.contains("kittatinny") ||
                k.contains("bor") || k.contains("hmsr") || k.contains("frontier") ||
                k.contains("mbc") || k.contains("aubreeadvancement") || k.contains("chaseadvancement") ||
                k.contains("campout") -> "SCOUTING"
            k.contains("kia") || k.contains("vehicle") || k.contains("parked") ||
                k.contains("turnpike") || k.contains("fuel") || k.contains("androidauto") ||
                k.contains("corridorbuffer") -> "DRIVING"
            k.contains("family") || k.contains("alyssa") || k.contains("donna") ||
                k.contains("danny") || k.contains("household") || k.contains("dinner") ||
                k.contains("grocery") || k.contains("bicyfl") || k.contains("school") ||
                k.contains("carpool") || k.contains("cocaptain") || k.contains("weekendgameplan") ||
                k.contains("giftvault") -> "FAMILY"
            k.contains("journal") || k.contains("philly") || k.contains("bedtime") -> "JOURNAL_PHILLY"
            else -> "WORK"
        }
    }

    fun computeDiffAgainstLiveState(
        rawBackupJson: String,
        liveState: GeistUiState,
    ): List<BackupSectionDiffRow> {
        val backupSettingKeys = extractSettingKeysInBackup(rawBackupJson)

        val bShifts = countTopLevelArrayObjects(rawBackupJson, "shifts")
        val bTime = countTopLevelArrayObjects(rawBackupJson, "timeEntries")
        val bPlaybooks = countTopLevelArrayObjects(rawBackupJson, "clinicPlaybooks")
        val bCreds = countTopLevelArrayObjects(rawBackupJson, "credentials")
        val workBackup = bShifts + bTime + bPlaybooks + bCreds
        val workLive = liveState.shifts.size + liveState.timeEntries.size +
            liveState.clinicPlaybooks.size + liveState.credentials.size

        val bMb = countTopLevelArrayObjects(rawBackupJson, "mbSessions")
        val bProg = countTopLevelArrayObjects(rawBackupJson, "scoutProgress")
        val bCouncil = countTopLevelArrayObjects(rawBackupJson, "councilEvents")
        val bComm = countTopLevelArrayObjects(rawBackupJson, "commissionerLogs")
        val bScoutSettings = backupSettingKeys.count { classifySettingKeyToSection(it) == "SCOUTING" }
        val scoutBackup = bMb + bProg + bCouncil + bComm + bScoutSettings
        val scoutLive = liveState.mbSessions.size + liveState.scoutProgress.size +
            liveState.councilEvents.size + liveState.commissionerLogs.size +
            liveState.settings.keys.count { classifySettingKeyToSection(it) == "SCOUTING" }

        val bFam = countTopLevelArrayObjects(rawBackupJson, "familyItems")
        val bFamSettings = backupSettingKeys.count { classifySettingKeyToSection(it) == "FAMILY" }
        val famBackup = bFam + bFamSettings
        val famLive = liveState.familyItems.size +
            liveState.settings.keys.count { classifySettingKeyToSection(it) == "FAMILY" }

        val bVeh = countTopLevelArrayObjects(rawBackupJson, "vehicles")
        val bSvc = countTopLevelArrayObjects(rawBackupJson, "serviceLogs")
        val bDrvSettings = backupSettingKeys.count { classifySettingKeyToSection(it) == "DRIVING" }
        val drvBackup = bVeh + bSvc + bDrvSettings
        val drvLive = liveState.vehicles.size + liveState.serviceLogs.size +
            liveState.settings.keys.count { classifySettingKeyToSection(it) == "DRIVING" }

        val bGames = countTopLevelArrayObjects(rawBackupJson, "downtimeGames")
        val bPsSettings = backupSettingKeys.count { classifySettingKeyToSection(it) == "PLAYSTATION" }
        val psBackup = bGames + bPsSettings
        val psLive = liveState.downtimeGames.size +
            liveState.settings.keys.count { classifySettingKeyToSection(it) == "PLAYSTATION" }

        val bJournal = countTopLevelArrayObjects(rawBackupJson, "journalEntries")
        val bPhilly = countTopLevelArrayObjects(rawBackupJson, "phillyTeams")
        val jpBackup = bJournal + bPhilly
        val jpLive = liveState.journalEntries.size + liveState.phillyTeams.size

        return listOf(
            BackupSectionDiffRow(
                sectionId = "WORK",
                sectionTitle = "Work, Time Clock & 51-Clinic Playbooks",
                backupItemCount = workBackup,
                liveItemCount = workLive,
                deltaCount = workBackup - workLive,
                detailSummary = "$bShifts shifts · $bTime punches · $bPlaybooks playbooks",
            ),
            BackupSectionDiffRow(
                sectionId = "SCOUTING",
                sectionTitle = "Scouting #528, Youth Eagle & Kittatinny Lodge #5",
                backupItemCount = scoutBackup,
                liveItemCount = scoutLive,
                deltaCount = scoutBackup - scoutLive,
                detailSummary = "$bProg blue cards · $bCouncil council · $bScoutSettings binders",
            ),
            BackupSectionDiffRow(
                sectionId = "FAMILY",
                sectionTitle = "Family Hub, Alyssa Co-Captain & Mom Donna",
                backupItemCount = famBackup,
                liveItemCount = famLive,
                deltaCount = famBackup - famLive,
                detailSummary = "$bFam family items · $bFamSettings shared vaults",
            ),
            BackupSectionDiffRow(
                sectionId = "DRIVING",
                sectionTitle = "Driving, Dual-Kia Odometers & Android Auto",
                backupItemCount = drvBackup,
                liveItemCount = drvLive,
                deltaCount = drvBackup - drvLive,
                detailSummary = "$bVeh Kia Souls · $bSvc service logs",
            ),
            BackupSectionDiffRow(
                sectionId = "PLAYSTATION",
                sectionTitle = "PlayStation 16-Game Hub, CFB 27 & Madden 27",
                backupItemCount = psBackup,
                liveItemCount = psLive,
                deltaCount = psBackup - psLive,
                detailSummary = "$bGames dynasties · $bPsSettings PS5 shelf/career/H2H",
            ),
            BackupSectionDiffRow(
                sectionId = "JOURNAL_PHILLY",
                sectionTitle = "Anchor Journal & Philly Sports Hub",
                backupItemCount = jpBackup,
                liveItemCount = jpLive,
                deltaCount = jpBackup - jpLive,
                detailSummary = "$bJournal reflections · $bPhilly Philly teams",
            ),
        )
    }

    /**
     * Pure-Kotlin selective `.geistbackup.json` builder: keeps ONLY the top-level arrays and
     * section-matched settings from `rawBackupJson` corresponding to `selectedSections`, so
     * untouched sections in the user's live database remain 100% undisturbed!
     */
    fun filterBackupJsonBySections(
        rawBackupJson: String,
        selectedSections: Set<String>,
    ): String {
        val arrayToSection = mapOf(
            "shifts" to "WORK",
            "timeEntries" to "WORK",
            "clinicPlaybooks" to "WORK",
            "credentials" to "WORK",
            "mbSessions" to "SCOUTING",
            "scoutProgress" to "SCOUTING",
            "councilEvents" to "SCOUTING",
            "commissionerLogs" to "SCOUTING",
            "familyItems" to "FAMILY",
            "vehicles" to "DRIVING",
            "serviceLogs" to "DRIVING",
            "downtimeGames" to "PLAYSTATION",
            "journalEntries" to "JOURNAL_PHILLY",
            "phillyTeams" to "JOURNAL_PHILLY",
        )

        val parts = ArrayList<String>()
        parts += "\"schemaVersion\":70000"

        // Filter settings entries belonging to selectedSections
        val settingsSlice = extractObjectSliceV70(rawBackupJson, "settings")
        if (settingsSlice.isNotBlank()) {
            val keptSettings = ArrayList<String>()
            // Match `"key": "escapedValue"` pairs inside settings object
            val pairRegex = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
            pairRegex.findAll(settingsSlice).forEach { m ->
                val k = m.groupValues[1]
                val rawEscVal = m.groupValues[2]
                if (classifySettingKeyToSection(k) in selectedSections) {
                    keptSettings += "\"$k\":\"$rawEscVal\""
                }
            }
            if (keptSettings.isNotEmpty()) {
                parts += "\"settings\":{${keptSettings.joinToString(",")}}"
            }
        }

        arrayToSection.forEach { (arrKey, secId) ->
            if (secId in selectedSections) {
                val arrSlice = extractArraySliceV70(rawBackupJson, arrKey)
                if (arrSlice.isNotBlank()) {
                    parts += "\"$arrKey\":$arrSlice"
                }
            }
        }

        return "{${parts.joinToString(",")}}"
    }

    fun parseCheckpoints(rawJson: String?): List<SavedCheckpointMeta> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arr = extractArraySliceV70(rawJson, "checkpoints").ifBlank { rawJson }
        return Wave10JsonCodec.splitTopLevelObjects(arr).mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            SavedCheckpointMeta(
                id = id,
                label = Wave10JsonCodec.getString(o, "label", "Snapshot"),
                createdDateIso = Wave10JsonCodec.getString(o, "createdDateIso", ""),
                versionTag = Wave10JsonCodec.getString(o, "versionTag", "v7.0.0"),
                totalRecordsCount = Wave10JsonCodec.getInt(o, "totalRecordsCount", 0),
            )
        }
    }

    fun encodeCheckpoints(list: List<SavedCheckpointMeta>): String = buildString {
        append("{\"checkpoints\":[")
        list.take(8).forEachIndexed { idx, c ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(c.id)}\",")
            append("\"label\":\"${Wave10JsonCodec.esc(c.label)}\",")
            append("\"createdDateIso\":\"${Wave10JsonCodec.esc(c.createdDateIso)}\",")
            append("\"versionTag\":\"${Wave10JsonCodec.esc(c.versionTag)}\",")
            append("\"totalRecordsCount\":${c.totalRecordsCount}")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// 6. PLAYSTATION HUB — CAREER MODE STUDIO (CFB 27 RTG, MADDEN 27 SUPERSTAR, MLB 26 RTTS)
// ============================================================================

data class PlayStationCareerSlot(
    val id: String,
    val gameTag: String,          // "CFB 27" | "Madden 27" | "MLB The Show 26" | "NBA 2K" | "EA NHL"
    val modeTitle: String,        // "Road to Glory" | "Superstar" | "Road to the Show (RTTS)"
    val playerAndPosition: String,
    val teamOrOrg: String,
    val ovrRating: Int = 80,      // 60..99
    val trustOrCallUpPct: Int = 75, // 0..100
    val tierOrLevelLabel: String,
    val seasonStatLine: String,
    val abilitiesAndPerksNote: String,
    val highlightMomentsCount: Int = 0,
)

object PlayStationCareerStudioEngine {
    const val SETTINGS_KEY = "v70PlayStationCareerStudioJson"

    fun defaultCareerSlots(): List<PlayStationCareerSlot> = listOf(
        PlayStationCareerSlot(
            id = "rtg-cfb27",
            gameTag = "CFB 27",
            modeTitle = "Road to Glory",
            playerAndPosition = "QB1 · Field General",
            teamOrOrg = "Penn State Nittany Lions",
            ovrRating = 84,
            trustOrCallUpPct = 88,
            tierOrLevelLabel = "QB1 Starter · Big Ten Heisman Watch · 3.7 GPA",
            seasonStatLine = "28 Pass TD · 6 Rush TD · 3,140 Yds",
            abilitiesAndPerksNote = "Dot! + Field General + Platinum NIL Brand Tier",
            highlightMomentsCount = 6,
        ),
        PlayStationCareerSlot(
            id = "superstar-madden27",
            gameTag = "Madden 27",
            modeTitle = "Superstar · The League",
            playerAndPosition = "QB / Franchise Playmaker",
            teamOrOrg = "Philadelphia Eagles",
            ovrRating = 86,
            trustOrCallUpPct = 90,
            tierOrLevelLabel = "Coach Grade A · NFC Pro Bowl Track",
            seasonStatLine = "31 TD · 5 INT · 108.4 Rating",
            abilitiesAndPerksNote = "Pass Lead Elite + Gunslinger X-Factor",
            highlightMomentsCount = 5,
        ),
        PlayStationCareerSlot(
            id = "rtts-mlb26",
            gameTag = "MLB The Show 26",
            modeTitle = "Road to the Show (RTTS)",
            playerAndPosition = "SS · Power / Contact Slugger",
            teamOrOrg = "Phillies Org (Reading AA -> Lehigh AAA -> MLB Philly)",
            ovrRating = 82,
            trustOrCallUpPct = 85,
            tierOrLevelLabel = "Citizens Bank Park Call-Up Window",
            seasonStatLine = ".318 AVG · 24 HR · 74 RBI · .962 OPS",
            abilitiesAndPerksNote = "Diamond Bat + Clutch Perk + Pinpoint Arm",
            highlightMomentsCount = 8,
        ),
    )

    fun parseCareers(rawJson: String?): List<PlayStationCareerSlot> {
        if (rawJson.isNullOrBlank()) return defaultCareerSlots()
        val arr = extractArraySliceV70(rawJson, "careers").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultCareerSlots()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val game = Wave10JsonCodec.getString(o, "gameTag", "").ifBlank { return@mapNotNull null }
            PlayStationCareerSlot(
                id = id,
                gameTag = game,
                modeTitle = Wave10JsonCodec.getString(o, "modeTitle", "Career Mode"),
                playerAndPosition = Wave10JsonCodec.getString(o, "playerAndPosition", "Starter"),
                teamOrOrg = Wave10JsonCodec.getString(o, "teamOrOrg", ""),
                ovrRating = Wave10JsonCodec.getInt(o, "ovrRating", 80).coerceIn(50, 99),
                trustOrCallUpPct = Wave10JsonCodec.getInt(o, "trustOrCallUpPct", 75).coerceIn(0, 100),
                tierOrLevelLabel = Wave10JsonCodec.getString(o, "tierOrLevelLabel", ""),
                seasonStatLine = Wave10JsonCodec.getString(o, "seasonStatLine", ""),
                abilitiesAndPerksNote = Wave10JsonCodec.getString(o, "abilitiesAndPerksNote", ""),
                highlightMomentsCount = Wave10JsonCodec.getInt(o, "highlightMomentsCount", 0).coerceAtLeast(0),
            )
        }.ifEmpty { defaultCareerSlots() }
    }

    fun encodeCareers(list: List<PlayStationCareerSlot>): String = buildString {
        append("{\"careers\":[")
        list.forEachIndexed { idx, c ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(c.id)}\",")
            append("\"gameTag\":\"${Wave10JsonCodec.esc(c.gameTag)}\",")
            append("\"modeTitle\":\"${Wave10JsonCodec.esc(c.modeTitle)}\",")
            append("\"playerAndPosition\":\"${Wave10JsonCodec.esc(c.playerAndPosition)}\",")
            append("\"teamOrOrg\":\"${Wave10JsonCodec.esc(c.teamOrOrg)}\",")
            append("\"ovrRating\":${c.ovrRating.coerceIn(50, 99)},")
            append("\"trustOrCallUpPct\":${c.trustOrCallUpPct.coerceIn(0, 100)},")
            append("\"tierOrLevelLabel\":\"${Wave10JsonCodec.esc(c.tierOrLevelLabel)}\",")
            append("\"seasonStatLine\":\"${Wave10JsonCodec.esc(c.seasonStatLine)}\",")
            append("\"abilitiesAndPerksNote\":\"${Wave10JsonCodec.esc(c.abilitiesAndPerksNote)}\",")
            append("\"highlightMomentsCount\":${max(0, c.highlightMomentsCount)}")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// 7. ANDROID AUTO MIRROR 1.0 — LIVE SHIFT NOW-PLAYING BAR & HEADING-HOME 19508 DISPATCH
//    (Strictly MediaBrowserServiceCompat `<uses name="media" />` Sideload-Safe!)
// ============================================================================

data class LiveCarNowPlayingBar(
    val title: String,
    val subtitle: String,
)

object AndroidAutoMirrorV1Engine {
    const val CMD_HEADING_HOME_19508 = "cmd:heading_home_19508"
    const val CMD_SPEAK_WEEKEND_GAMEPLAN = "cmd:speak_weekend_gameplan"
    const val CUSTOM_ACTION_HEADING_HOME = "com.geist.commandcenter.car.ACTION_HEADING_HOME_19508"

    fun buildLiveCarNowPlayingBar(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        councilEvents: List<CouncilEventEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): LiveCarNowPlayingBar {
        val clinicMap = clinics.associateBy { it.id }
        val activeEntry = timeEntries.firstOrNull { it.isActive }
        val todayLd = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val monday = TimeClockMath.mondayOfWeek(todayLd)
        val sunday = monday.plusDays(6)
        val weekSec = timeEntries
            .filter { e ->
                val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                !d.isBefore(monday) && !d.isAfter(sunday)
            }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
        val weekHrs = String.format(Locale.US, "%.1f", TimeClockMath.decimalHours(weekSec))

        if (activeEntry != null) {
            val cName = if (activeEntry.clinicId == "admin") "Admin" else clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
            val elapsedHm = TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(activeEntry, nowEpochMs))
            return LiveCarNowPlayingBar(
                title = if (activeEntry.isOnBreak) "⏸ On Break · $cName ($elapsedHm)" else "● Shift Live · $cName ($elapsedHm)",
                subtitle = "Week: ${weekHrs}h / 40.0h · Tap Home 19508 when heading out",
            )
        }

        val arrival = CoCaptainLiveArrivalAndWeekendEngine.parseArrival(
            settings[CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY]
        )
        if (arrival.updatedDateIso == todayIso && arrival.statusCode in setOf("HEADING_HOME_19508", "CORRIDOR_STOP")) {
            return LiveCarNowPlayingBar(
                title = arrival.statusHeadline,
                subtitle = "From ${arrival.originOfficeName} · ${arrival.corridorStopNote.ifBlank { "Direct to Birdsboro 19508" }}",
            )
        }

        val snap = AndroidAutoHeadUnitMirrorEngine.buildHeadUnitSnapshot(
            todayIso = todayIso,
            clinics = clinics,
            shifts = shifts,
            timeEntries = timeEntries,
            vehicles = vehicles,
            councilEvents = councilEvents,
            settings = settings,
        )
        return LiveCarNowPlayingBar(
            title = snap.primaryDestinationTitle,
            subtitle = "${snap.primarySubtitle} · ${weekHrs}h wk",
        )
    }

    fun buildHeadingHomeCarRow(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
    ): CarMediaDeckItem {
        val clinicMap = clinics.associateBy { it.id }
        val activeOrTodayId = timeEntries.firstOrNull { it.isActive }?.clinicId
            ?: shifts.firstOrNull { it.dateIso == todayIso }?.clinicId
            ?: "exeter"
        val clinic = clinicMap[activeOrTodayId]
        val officeName = clinic?.name ?: activeOrTodayId
        val driveMin = clinic?.estDriveMinutes ?: 25
        val donnaMatches = DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
            todayIso = todayIso,
            errands = DonnaErrandAndShiftBundlerEngine.parseErrands(
                settings[DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY]
            ).filter { !it.completed },
            shifts = shifts,
            clinics = clinics,
        ).filter { it.recommendedShiftDateIso == todayIso }
        val stopHint = if (donnaMatches.isNotEmpty()) {
            " · +${donnaMatches.first().errand.title} on corridor"
        } else ""

        return CarMediaDeckItem(
            mediaId = CMD_HEADING_HOME_19508,
            title = "🏠 Heading Home to Birdsboro (19508) · Stamp Alyssa ETA",
            subtitle = "From $officeName (~${driveMin}m)$stopHint · Updates Co-Captain Bar + Routes Maps",
            isBrowsable = false,
            navigationQuery = "Birdsboro, PA 19508",
        )
    }

    fun buildWeekendGameplanCarRow(settings: Map<String, String>): CarMediaDeckItem {
        val slots = CoCaptainLiveArrivalAndWeekendEngine.parseWeekendSlots(
            settings[CoCaptainLiveArrivalAndWeekendEngine.WEEKEND_SETTINGS_KEY]
        )
        val readyCnt = slots.count { it.readyChecked }
        val topTwo = slots.take(2).joinToString(" · ") { "${it.slotLabel}: ${it.planTitle.take(26)}" }
        val spoken = "Shared Weekend Gameplan with Alyssa. " +
            slots.joinToString(". ") { "${it.slotLabel}, ${it.planTitle}, lead ${it.driverOrLead}" }
        return CarMediaDeckItem(
            mediaId = CMD_SPEAK_WEEKEND_GAMEPLAN,
            title = "📅 Shared Weekend Gameplan ($readyCnt/${slots.size} Ready)",
            subtitle = topTwo,
            isBrowsable = false,
            spokenScript = spoken,
        )
    }
}
