package com.geist.commandcenter.wearapp.model

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class WatchClinicOption(
    val id: String,
    val name: String,
    val oneWayMiles: Double,
    val driveMinutes: Int,
    val reimbursable: Boolean,
)

data class WatchChecklistItem(
    val id: String,
    val lane: String,
    val title: String,
    val completed: Boolean,
)

data class WatchSnapshot(
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val syncLabel: String = "Standalone Ready",
    val isClockedIn: Boolean = false,
    val isOnBreak: Boolean = false,
    val activeEntryId: String = "",
    val activeClinicId: String = "exeter",
    val activeClinicName: String = "Exeter",
    val clockInTime24: String = "",
    val clockInEpochMs: Long = 0L,
    val accumulatedBreakMinutes: Int = 0,
    val breakStartEpochMs: Long = 0L,
    val todayCompletedSeconds: Long = 0L,
    val weekCompletedSeconds: Long = 0L,
    val guardrailAllowed: Boolean = computeGuardrailForToday().first,
    val guardrailShort: String = computeGuardrailForToday().second,
    val guardrailLabel: String = computeGuardrailForToday().third,
    val nextShiftDateIso: String = "",
    val nextShiftClinicId: String = "",
    val nextShiftClinicName: String = "",
    val nextShiftStart24: String = "",
    val nextShiftEnd24: String = "",
    val nextShiftLeaveBy24: String = "",
    val nextShiftLeaveBy12h: String = "",
    val nextShiftRoundTripMiles: Double = 0.0,
    val nextShiftReimbLabel: String = "",
    val arrivedClinicId: String = "",
    val arrivedClinicName: String = "",
    val nextEventTitle: String = "",
    val nextEventTimeLabel: String = "",
    val weatherSummary: String = "",
    val currentStreak: Int = 0,
    val morningDoneToday: Boolean = false,
    val eveningDoneToday: Boolean = false,
    val isGpsDriving: Boolean = false,
    val activeGpsDriveMiles: Double = 0.0,
    val activeGpsSpeedMph: Double = 0.0,
    val parkedKiaLabel: String = "",
    val parkedKiaPlace: String = "",
    val parkedKiaTime12h: String = "",
    val parkedKiaLat: Double = 0.0,
    val parkedKiaLon: Double = 0.0,
    val isScheduledWorkDayToday: Boolean = true,
    val checklist: List<WatchChecklistItem> = emptyList(),
    val clinics: List<WatchClinicOption> = defaultClinics(),
) {
    fun activeNetSeconds(nowEpochMs: Long = System.currentTimeMillis()): Long {
        if (!isClockedIn || clockInEpochMs <= 0L) return 0L
        val endMs = if (isOnBreak && breakStartEpochMs > 0L) breakStartEpochMs else nowEpochMs
        val grossSec = ((endMs - clockInEpochMs) / 1000L).coerceAtLeast(0L)
        val breakSec = accumulatedBreakMinutes.coerceAtLeast(0) * 60L
        return (grossSec - breakSec).coerceAtLeast(0L)
    }

    fun ongoingBreakMinutes(nowEpochMs: Long = System.currentTimeMillis()): Int {
        val current = if (isOnBreak && breakStartEpochMs > 0L && nowEpochMs > breakStartEpochMs) {
            ((nowEpochMs - breakStartEpochMs) / 60_000L).toInt()
        } else {
            0
        }
        return (accumulatedBreakMinutes + current).coerceAtLeast(0)
    }

    /**
     * v5.0.0: Remaining seconds in a 30-minute (1,800s) unpaid lunch break window.
     * Returns negative seconds once break exceeds 30:00 so the wrist can display overtime break.
     */
    fun breakRemainingSeconds30Min(nowEpochMs: Long = System.currentTimeMillis()): Long {
        if (!isOnBreak || breakStartEpochMs <= 0L) return 1_800L
        val currentBreakSec = ((nowEpochMs - breakStartEpochMs) / 1_000L).coerceAtLeast(0L)
        val priorSec = accumulatedBreakMinutes.coerceAtLeast(0) * 60L
        return 1_800L - (priorSec + currentBreakSec)
    }

    fun breakCountdownMmSs(nowEpochMs: Long = System.currentTimeMillis()): String {
        val rem = breakRemainingSeconds30Min(nowEpochMs)
        val absSec = kotlin.math.abs(rem)
        val mm = absSec / 60L
        val ss = absSec % 60L
        return if (rem >= 0L) {
            String.format(Locale.US, "%02d:%02d left", mm, ss)
        } else {
            String.format(Locale.US, "+%02d:%02d over", mm, ss)
        }
    }

    fun breakProgress30Min(nowEpochMs: Long = System.currentTimeMillis()): Float {
        if (!isOnBreak || breakStartEpochMs <= 0L) return 0f
        val elapsed = 1_800L - breakRemainingSeconds30Min(nowEpochMs)
        return (elapsed.toFloat() / 1_800f).coerceIn(0f, 1f)
    }

    fun todayTotalSeconds(nowEpochMs: Long = System.currentTimeMillis()): Long =
        todayCompletedSeconds + activeNetSeconds(nowEpochMs)

    fun weekTotalSeconds(nowEpochMs: Long = System.currentTimeMillis()): Long =
        weekCompletedSeconds + activeNetSeconds(nowEpochMs)

    fun weekTotalHours(nowEpochMs: Long = System.currentTimeMillis()): Float =
        (weekTotalSeconds(nowEpochMs) / 3600f).coerceAtLeast(0f)

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("updatedAtEpochMs", updatedAtEpochMs)
        obj.put("syncLabel", syncLabel)
        obj.put("isClockedIn", isClockedIn)
        obj.put("isOnBreak", isOnBreak)
        obj.put("activeEntryId", activeEntryId)
        obj.put("activeClinicId", activeClinicId)
        obj.put("activeClinicName", activeClinicName)
        obj.put("clockInTime24", clockInTime24)
        obj.put("clockInEpochMs", clockInEpochMs)
        obj.put("accumulatedBreakMinutes", accumulatedBreakMinutes)
        obj.put("breakStartEpochMs", breakStartEpochMs)
        obj.put("todayCompletedSeconds", todayCompletedSeconds)
        obj.put("weekCompletedSeconds", weekCompletedSeconds)
        obj.put("guardrailAllowed", guardrailAllowed)
        obj.put("guardrailShort", guardrailShort)
        obj.put("guardrailLabel", guardrailLabel)
        obj.put("nextShiftDateIso", nextShiftDateIso)
        obj.put("nextShiftClinicId", nextShiftClinicId)
        obj.put("nextShiftClinicName", nextShiftClinicName)
        obj.put("nextShiftStart24", nextShiftStart24)
        obj.put("nextShiftEnd24", nextShiftEnd24)
        obj.put("nextShiftLeaveBy24", nextShiftLeaveBy24)
        obj.put("nextShiftLeaveBy12h", nextShiftLeaveBy12h)
        obj.put("nextShiftRoundTripMiles", nextShiftRoundTripMiles)
        obj.put("nextShiftReimbLabel", nextShiftReimbLabel)
        obj.put("arrivedClinicId", arrivedClinicId)
        obj.put("arrivedClinicName", arrivedClinicName)
        obj.put("nextEventTitle", nextEventTitle)
        obj.put("nextEventTimeLabel", nextEventTimeLabel)
        obj.put("weatherSummary", weatherSummary)
        obj.put("currentStreak", currentStreak)
        obj.put("morningDoneToday", morningDoneToday)
        obj.put("eveningDoneToday", eveningDoneToday)
        obj.put("isGpsDriving", isGpsDriving)
        obj.put("activeGpsDriveMiles", activeGpsDriveMiles)
        obj.put("activeGpsSpeedMph", activeGpsSpeedMph)
        obj.put("parkedKiaLabel", parkedKiaLabel)
        obj.put("parkedKiaPlace", parkedKiaPlace)
        obj.put("parkedKiaTime12h", parkedKiaTime12h)
        obj.put("parkedKiaLat", parkedKiaLat)
        obj.put("parkedKiaLon", parkedKiaLon)
        obj.put("isScheduledWorkDayToday", isScheduledWorkDayToday)

        val clArr = JSONArray()
        checklist.forEach { item ->
            clArr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("lane", item.lane)
                    .put("title", item.title)
                    .put("completed", item.completed)
            )
        }
        obj.put("checklist", clArr)

        val clinArr = JSONArray()
        clinics.forEach { c ->
            clinArr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("oneWayMiles", c.oneWayMiles)
                    .put("driveMinutes", c.driveMinutes)
                    .put("reimbursable", c.reimbursable)
            )
        }
        obj.put("clinics", clinArr)
        return obj.toString()
    }

    companion object {
        fun computeGuardrailForToday(date: LocalDate = LocalDate.now()): Triple<Boolean, String, String> =
            when (date.dayOfWeek) {
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.SATURDAY ->
                    Triple(true, "MB Open", "Open for Merit Badges")
                DayOfWeek.WEDNESDAY ->
                    Triple(false, "Roundtable", "Frontier District Roundtable")
                DayOfWeek.THURSDAY ->
                    Triple(false, "Scouts Night", "Locked for Scouts Night")
                DayOfWeek.FRIDAY ->
                    Triple(false, "Rest Day", "Locked as Rest Day")
                DayOfWeek.SUNDAY ->
                    Triple(false, "Family Day", "Locked as Family Day")
            }

        fun defaultClinics(): List<WatchClinicOption> = listOf(
            WatchClinicOption("exeter", "Exeter", 6.5, 13, false),
            WatchClinicOption("wyomissing", "Wyomissing", 13.5, 22, false),
            WatchClinicOption("pottstown", "Pottstown", 11.2, 18, false),
            WatchClinicOption("douglassville", "Douglassville", 4.6, 9, false),
            WatchClinicOption("west-lawn", "West Lawn", 15.0, 24, false),
            WatchClinicOption("kutztown", "Kutztown", 25.0, 36, true),
            WatchClinicOption("lancaster", "Lancaster", 35.0, 48, true),
            WatchClinicOption("macungie", "Macungie", 32.0, 45, true),
            WatchClinicOption("schnecksville", "Schnecksville", 41.0, 56, true),
            WatchClinicOption("lewisburg", "Lewisburg", 86.0, 105, true),
            WatchClinicOption("hanover", "Hanover", 78.0, 96, true),
            WatchClinicOption("admin", "Admin / Training", 0.0, 0, false),
        )

        fun fromJson(raw: String): WatchSnapshot {
            if (raw.isBlank()) return WatchSnapshot()
            return runCatching {
                val obj = JSONObject(raw)
                val fallbackGr = computeGuardrailForToday()
                val clList = mutableListOf<WatchChecklistItem>()
                val clArr = obj.optJSONArray("checklist")
                if (clArr != null) {
                    for (i in 0 until clArr.length()) {
                        val item = clArr.optJSONObject(i) ?: continue
                        clList.add(
                            WatchChecklistItem(
                                id = item.optString("id"),
                                lane = item.optString("lane", "family"),
                                title = item.optString("title"),
                                completed = item.optBoolean("completed", false),
                            )
                        )
                    }
                }
                val clinList = mutableListOf<WatchClinicOption>()
                val clinArr = obj.optJSONArray("clinics")
                if (clinArr != null) {
                    for (i in 0 until clinArr.length()) {
                        val c = clinArr.optJSONObject(i) ?: continue
                        clinList.add(
                            WatchClinicOption(
                                id = c.optString("id"),
                                name = c.optString("name"),
                                oneWayMiles = c.optDouble("oneWayMiles", 0.0),
                                driveMinutes = c.optInt("driveMinutes", 0),
                                reimbursable = c.optBoolean("reimbursable", false),
                            )
                        )
                    }
                }
                WatchSnapshot(
                    updatedAtEpochMs = obj.optLong("updatedAtEpochMs", System.currentTimeMillis()),
                    syncLabel = obj.optString("syncLabel", "Synced with Pixel"),
                    isClockedIn = obj.optBoolean("isClockedIn", false),
                    isOnBreak = obj.optBoolean("isOnBreak", false),
                    activeEntryId = obj.optString("activeEntryId", ""),
                    activeClinicId = obj.optString("activeClinicId", "exeter"),
                    activeClinicName = obj.optString("activeClinicName", "Exeter"),
                    clockInTime24 = obj.optString("clockInTime24", ""),
                    clockInEpochMs = obj.optLong("clockInEpochMs", 0L),
                    accumulatedBreakMinutes = obj.optInt("accumulatedBreakMinutes", 0),
                    breakStartEpochMs = obj.optLong("breakStartEpochMs", 0L),
                    todayCompletedSeconds = obj.optLong("todayCompletedSeconds", 0L),
                    weekCompletedSeconds = obj.optLong("weekCompletedSeconds", 0L),
                    guardrailAllowed = obj.optBoolean("guardrailAllowed", fallbackGr.first),
                    guardrailShort = obj.optString("guardrailShort", fallbackGr.second),
                    guardrailLabel = obj.optString("guardrailLabel", fallbackGr.third),
                    nextShiftDateIso = obj.optString("nextShiftDateIso", ""),
                    nextShiftClinicId = obj.optString("nextShiftClinicId", ""),
                    nextShiftClinicName = obj.optString("nextShiftClinicName", ""),
                    nextShiftStart24 = obj.optString("nextShiftStart24", ""),
                    nextShiftEnd24 = obj.optString("nextShiftEnd24", ""),
                    nextShiftLeaveBy24 = obj.optString("nextShiftLeaveBy24", ""),
                    nextShiftLeaveBy12h = obj.optString("nextShiftLeaveBy12h", ""),
                    nextShiftRoundTripMiles = obj.optDouble("nextShiftRoundTripMiles", 0.0),
                    nextShiftReimbLabel = obj.optString("nextShiftReimbLabel", ""),
                    arrivedClinicId = obj.optString("arrivedClinicId", ""),
                    arrivedClinicName = obj.optString("arrivedClinicName", ""),
                    nextEventTitle = obj.optString("nextEventTitle", ""),
                    nextEventTimeLabel = obj.optString("nextEventTimeLabel", ""),
                    weatherSummary = obj.optString("weatherSummary", ""),
                    currentStreak = obj.optInt("currentStreak", 0),
                    morningDoneToday = obj.optBoolean("morningDoneToday", false),
                    eveningDoneToday = obj.optBoolean("eveningDoneToday", false),
                    isGpsDriving = obj.optBoolean("isGpsDriving", false),
                    activeGpsDriveMiles = obj.optDouble("activeGpsDriveMiles", 0.0),
                    activeGpsSpeedMph = obj.optDouble("activeGpsSpeedMph", 0.0),
                    parkedKiaLabel = obj.optString("parkedKiaLabel", ""),
                    parkedKiaPlace = obj.optString("parkedKiaPlace", ""),
                    parkedKiaTime12h = obj.optString("parkedKiaTime12h", ""),
                    parkedKiaLat = obj.optDouble("parkedKiaLat", 0.0),
                    parkedKiaLon = obj.optDouble("parkedKiaLon", 0.0),
                    isScheduledWorkDayToday = obj.optBoolean(
                        "isScheduledWorkDayToday",
                        obj.optBoolean("isClockedIn", false) ||
                            obj.optString("nextShiftDateIso", "") == LocalDate.now().toString(),
                    ),
                    checklist = clList,
                    clinics = clinList.ifEmpty { defaultClinics() },
                )
            }.getOrDefault(WatchSnapshot())
        }
    }
}

data class WatchActionCommand(
    val commandId: String = UUID.randomUUID().toString(),
    val type: String, // CLOCK_IN | TOGGLE_BREAK | CLOCK_OUT | TOGGLE_FAMILY_ITEM | ADD_SIDELINE_RECAP | REQUEST_SNAPSHOT
    val clinicId: String = "",
    val entryId: String = "",
    val itemId: String = "",
    val completed: Boolean = false,
    val applyMileage: Boolean = true,
    val lane: String = "",
    val title: String = "",
    val subtag: String = "",
    val notes: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
) {
    fun toJson(): String = JSONObject()
        .put("commandId", commandId)
        .put("type", type)
        .put("clinicId", clinicId)
        .put("entryId", entryId)
        .put("itemId", itemId)
        .put("completed", completed)
        .put("applyMileage", applyMileage)
        .put("lane", lane)
        .put("title", title)
        .put("subtag", subtag)
        .put("notes", notes)
        .put("createdAtEpochMs", createdAtEpochMs)
        .toString()

    companion object {
        fun fromJson(raw: String): WatchActionCommand? = runCatching {
            val obj = JSONObject(raw)
            WatchActionCommand(
                commandId = obj.optString("commandId", UUID.randomUUID().toString()),
                type = obj.optString("type"),
                clinicId = obj.optString("clinicId"),
                entryId = obj.optString("entryId"),
                itemId = obj.optString("itemId"),
                completed = obj.optBoolean("completed", false),
                applyMileage = obj.optBoolean("applyMileage", true),
                lane = obj.optString("lane"),
                title = obj.optString("title"),
                subtag = obj.optString("subtag"),
                notes = obj.optString("notes"),
                createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis()),
            )
        }.getOrNull()
    }
}

data class WatchSidelineState(
    val sportMode: String = "bicyfl", // bicyfl | diamond
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val quarterIdx: Int = 0,
    val down: Int = 1,
    val homeTimeouts: Int = 3,
    val awayTimeouts: Int = 3,
    val playerLane: String = "chase", // chase | aubree
    val inning: Int = 1,
    val pitchCount: Int = 0,
    val balls: Int = 0,
    val strikes: Int = 0,
    val outs: Int = 0,
    val ourRuns: Int = 0,
    val oppRuns: Int = 0,
) {
    fun quarterLabel(): String = listOf("Q1", "Q2", "Q3", "Q4", "OT").getOrElse(quarterIdx) { "Q1" }
    fun downLabel(): String = when (down) {
        1 -> "1st"
        2 -> "2nd"
        3 -> "3rd"
        else -> "4th"
    }

    fun toJson(): String = JSONObject()
        .put("sportMode", sportMode)
        .put("homeScore", homeScore)
        .put("awayScore", awayScore)
        .put("quarterIdx", quarterIdx)
        .put("down", down)
        .put("homeTimeouts", homeTimeouts)
        .put("awayTimeouts", awayTimeouts)
        .put("playerLane", playerLane)
        .put("inning", inning)
        .put("pitchCount", pitchCount)
        .put("balls", balls)
        .put("strikes", strikes)
        .put("outs", outs)
        .put("ourRuns", ourRuns)
        .put("oppRuns", oppRuns)
        .toString()

    companion object {
        fun fromJson(raw: String): WatchSidelineState = runCatching {
            if (raw.isBlank()) return WatchSidelineState()
            val o = JSONObject(raw)
            WatchSidelineState(
                sportMode = o.optString("sportMode", "bicyfl"),
                homeScore = o.optInt("homeScore", 0),
                awayScore = o.optInt("awayScore", 0),
                quarterIdx = o.optInt("quarterIdx", 0),
                down = o.optInt("down", 1),
                homeTimeouts = o.optInt("homeTimeouts", 3),
                awayTimeouts = o.optInt("awayTimeouts", 3),
                playerLane = o.optString("playerLane", "chase"),
                inning = o.optInt("inning", 1),
                pitchCount = o.optInt("pitchCount", 0),
                balls = o.optInt("balls", 0),
                strikes = o.optInt("strikes", 0),
                outs = o.optInt("outs", 0),
                ourRuns = o.optInt("ourRuns", 0),
                oppRuns = o.optInt("oppRuns", 0),
            )
        }.getOrDefault(WatchSidelineState())
    }
}

object WatchFormatters {
    private val fmt24 = DateTimeFormatter.ofPattern("HH:mm")
    private val fmt12 = DateTimeFormatter.ofPattern("h:mm a")

    fun formatHhMmSs(totalSeconds: Long): String {
        val clean = totalSeconds.coerceAtLeast(0L)
        val h = clean / 3600L
        val m = (clean % 3600L) / 60L
        val s = clean % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatShortHm(totalSeconds: Long): String {
        val mins = (totalSeconds.coerceAtLeast(0L) + 30L) / 60L
        val h = mins / 60L
        val m = mins % 60L
        return "${h}h ${String.format(Locale.US, "%02d", m)}m"
    }

    fun formatCompactHm(totalSeconds: Long): String {
        val mins = (totalSeconds.coerceAtLeast(0L) + 30L) / 60L
        val h = mins / 60L
        val m = mins % 60L
        return "${h}h${String.format(Locale.US, "%02d", m)}m"
    }

    fun formatTime12h(time24: String): String =
        runCatching { LocalTime.parse(time24, fmt24).format(fmt12) }.getOrDefault(time24)
}
