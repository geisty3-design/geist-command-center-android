package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — WAVE 7 (v5.9.0):
//   1. [Work / Journal / Watch] NextDayOfficeBedtimePlannerEngine
//      (Calculates optimal bedtime, screens-off wind-down, wake-up alarm &
//       leave-by time from Birdsboro 19508 based on tomorrow's scheduled
//       Dermatology Partners office location — or What-If any of the 51 clinics!)
//   2. [Scouting -> Kids / OA]  KittatinnyOaAndServiceHoursEngine
//      (Kittatinny Lodge #5 · Hawk Mountain Council #528 OA tracker & editable
//       general + conservation Scouting service hours for Chad, Aubree & Chase)
//   3. [Scouting -> Kids]       EagleServiceProjectPlannerEngine
//      (Official 5-milestone Eagle Scout Service Project Workbook & volunteer
//       hours ledger for Aubree & Chase)
//   4. [Work -> Clock / Shifts] TravelClinicLunchAndBreakSpotEngine
//      (Per-clinic 30-min lunch breakroom fridge/microwave specs & <5m pickup spots)
//   5. [Driving -> Kia Garage]  DualKiaRoadsideAndTireKitEngine
//      (2023 & 2016 Kia Soul cold-PSI check, wiper specs & winter roadside kit)
//   6. [Family -> Home / Mom]   FamilyPhysicalsAndHealthPrepEngine
//      (PIAA sports physicals, BSA Parts A/B/C camp forms & Mom Donna ride prep)
//   7. [Downtime Locker]        DowntimeTrophyAndWatchlistEngine
//      (CFB 26 / Madden 26 Dynasty Trophy Case & Philly Big-4 Watchlist with
//       automatic Early-Clinic Bedtime Conflict alert!)
// ============================================================================

private fun roundTenthV59(v: Double): Double = (v * 10.0).roundToInt() / 10.0

private fun parseBoolV59(rawObj: String, field: String, defaultVal: Boolean): Boolean {
    val hit = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(rawObj)?.groupValues?.get(1)
    return when (hit) {
        "true" -> true
        "false" -> false
        else -> defaultVal
    }
}

private val hhMmFmtV59: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val h12FmtV59: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

private fun parseTimeOrDefaultV59(raw24: String, fallbackHour: Int, fallbackMin: Int): LocalTime =
    runCatching { LocalTime.parse(raw24.trim(), hhMmFmtV59) }
        .getOrElse { LocalTime.of(fallbackHour, fallbackMin) }

private fun format12hV59(time: LocalTime): String = time.format(h12FmtV59)
private fun format24hV59(time: LocalTime): String = time.format(hhMmFmtV59)

private fun extractArraySliceV59(rawJson: String, field: String): String {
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
// 1. TOMORROW'S OFFICE SLEEP & BEDTIME PLANNER ENGINE
// ============================================================================

data class BedtimePlannerPrefs(
    val targetSleepHours: Double = 7.5,          // 7.0, 7.5 (5x90m cycles), 8.0, 8.5
    val morningPrepMinutes: Int = 45,            // Coffee, scrubs, lunch cooler, Kia start
    val fallAsleepMinutes: Int = 15,             // Sleep onset latency
    val windDownMinutes: Int = 30,               // Screens-off & Evening Anchor reflection
    val winterFrostBufferMinutes: Int = 0,       // +15m early winter frost / de-ice buffer
    val defaultShiftStart24: String = "07:45",
    val offDayTargetWake24: String = "07:00",
    val nightPrepDateIso: String = "",
    val scrubsReady: Boolean = false,
    val lunchPacked: Boolean = false,
    val kiaKeysFuelReady: Boolean = false,
    val devicesCharging: Boolean = false,
)

data class TomorrowBedtimePlan(
    val tomorrowDateIso: String,
    val modeTag: String,                         // SCHEDULED_SHIFT | WHAT_IF_OFFICE | EARLY_EVENT | OFF_DAY
    val headlineLabel: String,
    val clinicId: String,
    val officeName: String,
    val shiftStart24: String,
    val shiftStart12h: String,
    val driveMinutes: Int,
    val bufferMinutes: Int,
    val winterFrostMinutes: Int,
    val oneWayMiles: Double,
    val roundTripMiles: Double,
    val isReimbursable: Boolean,
    val leaveBy24: String,
    val leaveBy12h: String,
    val wakeAlarm24: String,
    val wakeAlarm12h: String,
    val wakeHour24: Int,
    val wakeMinute: Int,
    val bedtime24: String,
    val bedtime12h: String,
    val bedtimeHour24: Int,
    val bedtimeMinute: Int,
    val windDown24: String,
    val windDown12h: String,
    val caffeineCutoff24: String,
    val caffeineCutoff12h: String,
    val targetSleepHours: Double,
    val sleepCyclesLabel: String,
    val prepChecklistDoneCount: Int,
    val isEarlyMorningCommute: Boolean,          // True if wake <= 05:45 or bedtime <= 22:00
    val summaryShareText: String,
)

object NextDayOfficeBedtimePlannerEngine {
    const val SETTINGS_KEY = "v59BedtimePlannerJson"

    fun parsePrefs(rawJson: String?, todayIso: String = LocalDate.now().toString()): BedtimePlannerPrefs {
        if (rawJson.isNullOrBlank()) return BedtimePlannerPrefs(nightPrepDateIso = todayIso)
        val savedPrepDate = Wave10JsonCodec.getString(rawJson, "nightPrepDateIso", todayIso)
        val sameNight = savedPrepDate == todayIso
        return BedtimePlannerPrefs(
            targetSleepHours = roundTenthV59(Wave10JsonCodec.getDouble(rawJson, "targetSleepHours", 7.5).coerceIn(5.5, 10.0)),
            morningPrepMinutes = Wave10JsonCodec.getInt(rawJson, "morningPrepMinutes", 45).coerceIn(15, 120),
            fallAsleepMinutes = Wave10JsonCodec.getInt(rawJson, "fallAsleepMinutes", 15).coerceIn(5, 45),
            windDownMinutes = Wave10JsonCodec.getInt(rawJson, "windDownMinutes", 30).coerceIn(10, 90),
            winterFrostBufferMinutes = Wave10JsonCodec.getInt(rawJson, "winterFrostBufferMinutes", 0).coerceIn(0, 30),
            defaultShiftStart24 = Wave10JsonCodec.getString(rawJson, "defaultShiftStart24", "07:45"),
            offDayTargetWake24 = Wave10JsonCodec.getString(rawJson, "offDayTargetWake24", "07:00"),
            nightPrepDateIso = todayIso,
            scrubsReady = if (sameNight) parseBoolV59(rawJson, "scrubsReady", false) else false,
            lunchPacked = if (sameNight) parseBoolV59(rawJson, "lunchPacked", false) else false,
            kiaKeysFuelReady = if (sameNight) parseBoolV59(rawJson, "kiaKeysFuelReady", false) else false,
            devicesCharging = if (sameNight) parseBoolV59(rawJson, "devicesCharging", false) else false,
        )
    }

    fun encodePrefs(prefs: BedtimePlannerPrefs): String =
        "{" +
            "\"targetSleepHours\":${String.format(Locale.US, "%.1f", roundTenthV59(prefs.targetSleepHours))}," +
            "\"morningPrepMinutes\":${prefs.morningPrepMinutes}," +
            "\"fallAsleepMinutes\":${prefs.fallAsleepMinutes}," +
            "\"windDownMinutes\":${prefs.windDownMinutes}," +
            "\"winterFrostBufferMinutes\":${prefs.winterFrostBufferMinutes}," +
            "\"defaultShiftStart24\":\"${Wave10JsonCodec.esc(prefs.defaultShiftStart24)}\"," +
            "\"offDayTargetWake24\":\"${Wave10JsonCodec.esc(prefs.offDayTargetWake24)}\"," +
            "\"nightPrepDateIso\":\"${Wave10JsonCodec.esc(prefs.nightPrepDateIso)}\"," +
            "\"scrubsReady\":${prefs.scrubsReady}," +
            "\"lunchPacked\":${prefs.lunchPacked}," +
            "\"kiaKeysFuelReady\":${prefs.kiaKeysFuelReady}," +
            "\"devicesCharging\":${prefs.devicesCharging}" +
            "}"

    fun computePlanForTomorrow(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        mbSessions: List<MbSessionEntity> = emptyList(),
        councilEvents: List<CouncilEventEntity> = emptyList(),
        prefs: BedtimePlannerPrefs,
        previewClinicIdOverride: String? = null,
        previewStart24Override: String? = null,
    ): TomorrowBedtimePlan {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val tomorrowIso = today.plusDays(1).toString()
        val clinicMap = clinics.associateBy { it.id }

        val scheduledTomorrow = shifts
            .filter { it.dateIso == tomorrowIso }
            .minByOrNull { it.startTime }

        val overrideClinic = previewClinicIdOverride?.takeIf { it.isNotBlank() }?.let { cid ->
            clinicMap[cid]
        }

        val prepDone = listOf(
            prefs.scrubsReady,
            prefs.lunchPacked,
            prefs.kiaKeysFuelReady,
            prefs.devicesCharging,
        ).count { it }

        val sleepMinutesTotal = (prefs.targetSleepHours * 60.0).roundToInt() + prefs.fallAsleepMinutes
        val cycles = prefs.targetSleepHours / 1.5
        val cyclesStr = if (kotlin.math.abs(cycles - cycles.roundToInt()) < 0.08) {
            "${cycles.roundToInt()} full 90m cycles"
        } else {
            String.format(Locale.US, "%.1f sleep cycles", cycles)
        }

        // Branch A: What-If Office Override OR Scheduled Tomorrow Shift
        if (overrideClinic != null || scheduledTomorrow != null) {
            val isOverride = overrideClinic != null
            val activeClinicId = overrideClinic?.id ?: scheduledTomorrow!!.clinicId
            val clinic = overrideClinic ?: clinicMap[activeClinicId]
            val officeName = clinic?.name ?: activeClinicId.replaceFirstChar { it.uppercase() }
            val start24 = when {
                !previewStart24Override.isNullOrBlank() -> previewStart24Override
                !isOverride && scheduledTomorrow != null -> scheduledTomorrow.startTime
                scheduledTomorrow != null -> scheduledTomorrow.startTime
                else -> prefs.defaultShiftStart24
            }
            val driveMin = clinic?.estDriveMinutes ?: 25
            val bufferMin = if (!isOverride && scheduledTomorrow != null) scheduledTomorrow.bufferMinutes else 15
            val frostMin = prefs.winterFrostBufferMinutes
            val oneWayMi = clinic?.oneWayMiles ?: ((scheduledTomorrow?.roundTripMiles ?: 20.0) / 2.0)
            val rtMi = if (!isOverride && scheduledTomorrow != null && scheduledTomorrow.roundTripMiles > 0.0) {
                scheduledTomorrow.roundTripMiles
            } else {
                CommuteMath.roundTripMiles(oneWayMi)
            }

            val startLocal = parseTimeOrDefaultV59(start24, 7, 45)
            // If scheduled shift has explicit leaveBy and no override/frost change, respect it cleanly
            val baseLeaveLocal = if (!isOverride && previewStart24Override.isNullOrBlank() && scheduledTomorrow != null && scheduledTomorrow.leaveBy.isNotBlank()) {
                parseTimeOrDefaultV59(scheduledTomorrow.leaveBy, 7, 0).minusMinutes(frostMin.toLong())
            } else {
                startLocal.minusMinutes((driveMin + bufferMin + frostMin).toLong())
            }

            val wakeLocal = baseLeaveLocal.minusMinutes(prefs.morningPrepMinutes.toLong())
            val bedLocal = wakeLocal.minusMinutes(sleepMinutesTotal.toLong())
            val windDownLocal = bedLocal.minusMinutes(prefs.windDownMinutes.toLong())
            val caffeineLocal = bedLocal.minusHours(8)

            val earlyCommute = (wakeLocal.hour < 5 || (wakeLocal.hour == 5 && wakeLocal.minute <= 45)) ||
                (bedLocal.hour in 18..21)

            val modeTag = if (isOverride) "WHAT_IF_OFFICE" else "SCHEDULED_SHIFT"
            val headline = if (isOverride) {
                "What-If Preview · $officeName"
            } else {
                "Tomorrow · $officeName"
            }
            val summary = "Tonight's Sleep Plan ($headline): Lights-out by ${format12hV59(bedLocal)} " +
                "(screens off ${format12hV59(windDownLocal)}) -> Wake ${format12hV59(wakeLocal)} -> " +
                "Leave Birdsboro 19508 by ${format12hV59(baseLeaveLocal)} for ${format12hV59(startLocal)} shift ($driveMin min drive)."

            return TomorrowBedtimePlan(
                tomorrowDateIso = tomorrowIso,
                modeTag = modeTag,
                headlineLabel = headline,
                clinicId = activeClinicId,
                officeName = officeName,
                shiftStart24 = format24hV59(startLocal),
                shiftStart12h = format12hV59(startLocal),
                driveMinutes = driveMin,
                bufferMinutes = bufferMin,
                winterFrostMinutes = frostMin,
                oneWayMiles = oneWayMi,
                roundTripMiles = rtMi,
                isReimbursable = CommuteMath.isClinicReimbursable(activeClinicId),
                leaveBy24 = format24hV59(baseLeaveLocal),
                leaveBy12h = format12hV59(baseLeaveLocal),
                wakeAlarm24 = format24hV59(wakeLocal),
                wakeAlarm12h = format12hV59(wakeLocal),
                wakeHour24 = wakeLocal.hour,
                wakeMinute = wakeLocal.minute,
                bedtime24 = format24hV59(bedLocal),
                bedtime12h = format12hV59(bedLocal),
                bedtimeHour24 = bedLocal.hour,
                bedtimeMinute = bedLocal.minute,
                windDown24 = format24hV59(windDownLocal),
                windDown12h = format12hV59(windDownLocal),
                caffeineCutoff24 = format24hV59(caffeineLocal),
                caffeineCutoff12h = format12hV59(caffeineLocal),
                targetSleepHours = prefs.targetSleepHours,
                sleepCyclesLabel = cyclesStr,
                prepChecklistDoneCount = prepDone,
                isEarlyMorningCommute = earlyCommute,
                summaryShareText = summary,
            )
        }

        // Branch B: Off-Day Tomorrow (check for early Scouting session/event before 10:00 AM, else Recovery Wake)
        val earlyMb = mbSessions
            .filter { it.dateIso == tomorrowIso }
            .minByOrNull { it.startTime }
        val earlyCouncil = councilEvents
            .filter { it.dateIso == tomorrowIso && it.time.matches(Regex("\\d{2}:\\d{2}")) }
            .minByOrNull { it.time }

        val earliestOffDayStart24 = listOfNotNull(earlyMb?.startTime, earlyCouncil?.time).minOrNull()
        val earlyTitle = when {
            earlyMb != null && earlyMb.startTime == earliestOffDayStart24 -> "MB Session (${earlyMb.scoutName})"
            earlyCouncil != null && earlyCouncil.time == earliestOffDayStart24 -> earlyCouncil.title
            else -> null
        }

        val wakeLocal: LocalTime
        val leaveLocal: LocalTime
        val startLocal: LocalTime
        val modeTag: String
        val headline: String

        if (earliestOffDayStart24 != null && parseTimeOrDefaultV59(earliestOffDayStart24, 9, 0).hour < 10) {
            startLocal = parseTimeOrDefaultV59(earliestOffDayStart24, 8, 30)
            leaveLocal = startLocal.minusMinutes(25)
            wakeLocal = leaveLocal.minusMinutes(prefs.morningPrepMinutes.toLong())
            modeTag = "EARLY_EVENT"
            headline = "Off-Day · ${earlyTitle ?: "Morning Event"}"
        } else {
            val guardrail = WeeklyGuardrails.ruleFor(today.plusDays(1).dayOfWeek)
            wakeLocal = parseTimeOrDefaultV59(prefs.offDayTargetWake24, 7, 0)
            leaveLocal = wakeLocal.plusMinutes(prefs.morningPrepMinutes.toLong())
            startLocal = leaveLocal
            modeTag = "OFF_DAY"
            headline = "Off-Day Recovery · ${guardrail.shortLabel}"
        }

        val bedLocal = wakeLocal.minusMinutes(sleepMinutesTotal.toLong())
        val windDownLocal = bedLocal.minusMinutes(prefs.windDownMinutes.toLong())
        val caffeineLocal = bedLocal.minusHours(8)

        val summary = "Tonight's Recovery Sleep Plan ($headline): Lights-out by ${format12hV59(bedLocal)} " +
            "(screens off ${format12hV59(windDownLocal)}) -> Target wake ${format12hV59(wakeLocal)} (${prefs.targetSleepHours}h sleep)."

        return TomorrowBedtimePlan(
            tomorrowDateIso = tomorrowIso,
            modeTag = modeTag,
            headlineLabel = headline,
            clinicId = "",
            officeName = earlyTitle ?: "No Clinic Shift Tomorrow",
            shiftStart24 = format24hV59(startLocal),
            shiftStart12h = format12hV59(startLocal),
            driveMinutes = 0,
            bufferMinutes = 0,
            winterFrostMinutes = 0,
            oneWayMiles = 0.0,
            roundTripMiles = 0.0,
            isReimbursable = false,
            leaveBy24 = format24hV59(leaveLocal),
            leaveBy12h = format12hV59(leaveLocal),
            wakeAlarm24 = format24hV59(wakeLocal),
            wakeAlarm12h = format12hV59(wakeLocal),
            wakeHour24 = wakeLocal.hour,
            wakeMinute = wakeLocal.minute,
            bedtime24 = format24hV59(bedLocal),
            bedtime12h = format12hV59(bedLocal),
            bedtimeHour24 = bedLocal.hour,
            bedtimeMinute = bedLocal.minute,
            windDown24 = format24hV59(windDownLocal),
            windDown12h = format12hV59(windDownLocal),
            caffeineCutoff24 = format24hV59(caffeineLocal),
            caffeineCutoff12h = format12hV59(caffeineLocal),
            targetSleepHours = prefs.targetSleepHours,
            sleepCyclesLabel = cyclesStr,
            prepChecklistDoneCount = prepDone,
            isEarlyMorningCommute = false,
            summaryShareText = summary,
        )
    }
}

// ============================================================================
// 2. KITTATINNY LODGE #5 (OA) & SCOUTING SERVICE HOURS VAULT ENGINE
// ============================================================================

data class OaFamilyMemberRecord(
    val memberId: String,                        // chad | aubree | chase
    val name: String,
    val roleLabel: String,
    val oaHonor: String,                         // Candidate / Non-Member | Ordeal | Brotherhood | Vigil
    val ordealDateIso: String = "",
    val brotherhoodDateIso: String = "",
    val duesYear: String = "2027",
    val duesPaid: Boolean = true,
    val hmsrServiceWeekends: Int = 0,
    val generalServiceHours: Double = 0.0,
    val conservationHours: Double = 0.0,
    val notes: String = "",
) {
    val totalServiceHours: Double
        get() = roundTenthV59(generalServiceHours + conservationHours)
}

data class KittatinnyLodgeEventItem(
    val id: String,
    val title: String,
    val location: String,
    val seasonLabel: String,
    val registeredOrAttended: Boolean = false,
)

data class KittatinnyOaVaultState(
    val lodgeTitle: String = "Kittatinny Lodge #5 · Hawk Mountain Council #528",
    val members: List<OaFamilyMemberRecord> = emptyList(),
    val lodgeEvents: List<KittatinnyLodgeEventItem> = emptyList(),
)

object KittatinnyOaAndServiceHoursEngine {
    const val SETTINGS_KEY = "v59KittatinnyOaServiceJson"

    val OA_HONOR_OPTIONS = listOf(
        "Candidate / Non-Member",
        "Ordeal",
        "Brotherhood",
        "Vigil",
    )

    fun defaultMembers(): List<OaFamilyMemberRecord> = listOf(
        OaFamilyMemberRecord(
            memberId = "chad",
            name = "Chad",
            roleLabel = "Frontier Unit Commissioner & MBC",
            oaHonor = "Brotherhood",
            duesYear = "2027",
            duesPaid = true,
            hmsrServiceWeekends = 2,
            generalServiceHours = 18.0,
            conservationHours = 6.0,
            notes = "Kittatinny Lodge #5 · Hawk Mountain Scout Reservation",
        ),
        OaFamilyMemberRecord(
            memberId = "aubree",
            name = "Aubree",
            roleLabel = "Star Scout · Path to Life & Eagle",
            oaHonor = "Ordeal",
            duesYear = "2027",
            duesPaid = true,
            hmsrServiceWeekends = 1,
            generalServiceHours = 9.0,
            conservationHours = 4.0,
            notes = "Life Rank requires 6 hrs service (at least 3 hrs conservation-related)",
        ),
        OaFamilyMemberRecord(
            memberId = "chase",
            name = "Chase",
            roleLabel = "Scout Advancement & Outdoor Service",
            oaHonor = "Candidate / Non-Member",
            duesYear = "2027",
            duesPaid = false,
            hmsrServiceWeekends = 0,
            generalServiceHours = 6.0,
            conservationHours = 2.0,
            notes = "Troop & conservation service hours toward rank advancement",
        ),
    )

    fun defaultLodgeEvents(): List<KittatinnyLodgeEventItem> = listOf(
        KittatinnyLodgeEventItem("kit5-spring", "Spring Service & Ordeal Weekend", "Hawk Mountain Scout Reservation", "Spring", false),
        KittatinnyLodgeEventItem("kit5-summer", "Summer Camp OA Call-Out & Ice Cream Social", "HMSR Parade Field", "Summer", false),
        KittatinnyLodgeEventItem("kit5-fall", "Fall Fellowship & Brotherhood Weekend", "Hawk Mountain Scout Reservation", "Fall", false),
        KittatinnyLodgeEventItem("kit5-banquet", "Kittatinny Lodge #5 Annual Winter Banquet", "Berks / Schuylkill Venue", "Winter", false),
    )

    fun parseState(rawJson: String?): KittatinnyOaVaultState {
        val defMembers = defaultMembers()
        val defEvents = defaultLodgeEvents()
        if (rawJson.isNullOrBlank()) {
            return KittatinnyOaVaultState(members = defMembers, lodgeEvents = defEvents)
        }
        val title = Wave10JsonCodec.getString(
            rawJson,
            "lodgeTitle",
            "Kittatinny Lodge #5 · Hawk Mountain Council #528",
        )
        val memSub = extractArraySliceV59(rawJson, "members")
        val evtSub = extractArraySliceV59(rawJson, "lodgeEvents")

        val parsedMembers = Wave10JsonCodec.splitTopLevelObjects(memSub).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "memberId")
            val name = Wave10JsonCodec.getString(obj, "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            OaFamilyMemberRecord(
                memberId = id,
                name = name,
                roleLabel = Wave10JsonCodec.getString(obj, "roleLabel"),
                oaHonor = Wave10JsonCodec.getString(obj, "oaHonor", "Ordeal"),
                ordealDateIso = Wave10JsonCodec.getString(obj, "ordealDateIso"),
                brotherhoodDateIso = Wave10JsonCodec.getString(obj, "brotherhoodDateIso"),
                duesYear = Wave10JsonCodec.getString(obj, "duesYear", "2027"),
                duesPaid = parseBoolV59(obj, "duesPaid", false),
                hmsrServiceWeekends = Wave10JsonCodec.getInt(obj, "hmsrServiceWeekends", 0).coerceAtLeast(0),
                generalServiceHours = roundTenthV59(Wave10JsonCodec.getDouble(obj, "generalServiceHours", 0.0).coerceAtLeast(0.0)),
                conservationHours = roundTenthV59(Wave10JsonCodec.getDouble(obj, "conservationHours", 0.0).coerceAtLeast(0.0)),
                notes = Wave10JsonCodec.getString(obj, "notes"),
            )
        }

        val parsedEvents = Wave10JsonCodec.splitTopLevelObjects(evtSub).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val t = Wave10JsonCodec.getString(obj, "title")
            if (id.isBlank() || t.isBlank()) return@mapNotNull null
            KittatinnyLodgeEventItem(
                id = id,
                title = t,
                location = Wave10JsonCodec.getString(obj, "location"),
                seasonLabel = Wave10JsonCodec.getString(obj, "seasonLabel"),
                registeredOrAttended = parseBoolV59(obj, "registeredOrAttended", false),
            )
        }

        return KittatinnyOaVaultState(
            lodgeTitle = title,
            members = parsedMembers.ifEmpty { defMembers },
            lodgeEvents = parsedEvents.ifEmpty { defEvents },
        )
    }

    fun encodeState(state: KittatinnyOaVaultState): String {
        val memJson = state.members.joinToString(",", "[", "]") { m ->
            "{" +
                "\"memberId\":\"${Wave10JsonCodec.esc(m.memberId)}\"," +
                "\"name\":\"${Wave10JsonCodec.esc(m.name)}\"," +
                "\"roleLabel\":\"${Wave10JsonCodec.esc(m.roleLabel)}\"," +
                "\"oaHonor\":\"${Wave10JsonCodec.esc(m.oaHonor)}\"," +
                "\"ordealDateIso\":\"${Wave10JsonCodec.esc(m.ordealDateIso)}\"," +
                "\"brotherhoodDateIso\":\"${Wave10JsonCodec.esc(m.brotherhoodDateIso)}\"," +
                "\"duesYear\":\"${Wave10JsonCodec.esc(m.duesYear)}\"," +
                "\"duesPaid\":${m.duesPaid}," +
                "\"hmsrServiceWeekends\":${m.hmsrServiceWeekends}," +
                "\"generalServiceHours\":${String.format(Locale.US, "%.1f", roundTenthV59(m.generalServiceHours))}," +
                "\"conservationHours\":${String.format(Locale.US, "%.1f", roundTenthV59(m.conservationHours))}," +
                "\"notes\":\"${Wave10JsonCodec.esc(m.notes)}\"" +
                "}"
        }
        val evtJson = state.lodgeEvents.joinToString(",", "[", "]") { e ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(e.id)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(e.title)}\"," +
                "\"location\":\"${Wave10JsonCodec.esc(e.location)}\"," +
                "\"seasonLabel\":\"${Wave10JsonCodec.esc(e.seasonLabel)}\"," +
                "\"registeredOrAttended\":${e.registeredOrAttended}" +
                "}"
        }
        return "{" +
            "\"lodgeTitle\":\"${Wave10JsonCodec.esc(state.lodgeTitle)}\"," +
            "\"members\":$memJson," +
            "\"lodgeEvents\":$evtJson" +
            "}"
    }

    fun adjustServiceHours(
        state: KittatinnyOaVaultState,
        memberId: String,
        generalDelta: Double = 0.0,
        conservationDelta: Double = 0.0,
        exactGeneral: Double? = null,
        exactConservation: Double? = null,
    ): KittatinnyOaVaultState = state.copy(
        members = state.members.map { m ->
            if (m.memberId != memberId) m else {
                val nextGen = exactGeneral ?: (m.generalServiceHours + generalDelta)
                val nextCons = exactConservation ?: (m.conservationHours + conservationDelta)
                m.copy(
                    generalServiceHours = roundTenthV59(nextGen.coerceIn(0.0, 999.0)),
                    conservationHours = roundTenthV59(nextCons.coerceIn(0.0, 999.0)),
                )
            }
        }
    )

    fun updateMember(
        state: KittatinnyOaVaultState,
        updated: OaFamilyMemberRecord,
    ): KittatinnyOaVaultState = state.copy(
        members = state.members.map { if (it.memberId == updated.memberId) updated else it }
    )

    fun toggleLodgeEvent(
        state: KittatinnyOaVaultState,
        eventId: String,
    ): KittatinnyOaVaultState = state.copy(
        lodgeEvents = state.lodgeEvents.map {
            if (it.id == eventId) it.copy(registeredOrAttended = !it.registeredOrAttended) else it
        }
    )
}

// ============================================================================
// 3. EAGLE SCOUT SERVICE PROJECT & WORKBOOK PLANNER ENGINE (AUBREE & CHASE)
// ============================================================================

data class EagleProjectPlanRecord(
    val youthId: String,                         // aubree | chase
    val youthName: String,
    val currentRankNote: String,
    val projectTitle: String,
    val beneficiaryOrg: String,
    val beneficiaryContact: String = "",
    val proposalDrafted: Boolean = false,
    val unitLeaderAndCommitteeSigned: Boolean = false,
    val beneficiarySigned: Boolean = false,
    val frontierDistrictApproved: Boolean = false,
    val finalReportSigned: Boolean = false,
    val candidateHours: Double = 0.0,
    val volunteerHours: Double = 0.0,
    val materialsBudgetNote: String = "",
    val nextStepNote: String = "",
) {
    val completedMilestonesCount: Int
        get() = listOf(
            proposalDrafted,
            unitLeaderAndCommitteeSigned,
            beneficiarySigned,
            frontierDistrictApproved,
            finalReportSigned,
        ).count { it }

    val totalProjectHours: Double
        get() = roundTenthV59(candidateHours + volunteerHours)
}

object EagleServiceProjectPlannerEngine {
    const val SETTINGS_KEY = "v59EagleProjectPlannerJson"

    fun defaultProjects(): List<EagleProjectPlanRecord> = listOf(
        EagleProjectPlanRecord(
            youthId = "aubree",
            youthName = "Aubree",
            currentRankNote = "Star Scout -> Life -> Eagle Workbook",
            projectTitle = "Community / Trail Improvement Project Ideas",
            beneficiaryOrg = "Birdsboro / Hawk Mountain Local Beneficiary",
            materialsBudgetNote = "Track donated lumber, hardware & fundraising materials",
            nextStepNote = "Complete Life Rank, then draft Eagle Project Proposal before fundraising or workdays",
        ),
        EagleProjectPlanRecord(
            youthId = "chase",
            youthName = "Chase",
            currentRankNote = "Scout -> First Class -> Star/Life/Eagle Pipeline",
            projectTitle = "Future Eagle Service Project Idea Bank",
            beneficiaryOrg = "Local Park, School, Church or Camp Beneficiary",
            materialsBudgetNote = "Idea scratchpad as Chase participates in Troop Eagle workdays",
            nextStepNote = "Log volunteer hours helping older Scouts' Eagle projects for inspiration",
        ),
    )

    fun parseProjects(rawJson: String?): List<EagleProjectPlanRecord> {
        val defaults = defaultProjects()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "youthId")
            val name = Wave10JsonCodec.getString(obj, "youthName")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            EagleProjectPlanRecord(
                youthId = id,
                youthName = name,
                currentRankNote = Wave10JsonCodec.getString(obj, "currentRankNote"),
                projectTitle = Wave10JsonCodec.getString(obj, "projectTitle"),
                beneficiaryOrg = Wave10JsonCodec.getString(obj, "beneficiaryOrg"),
                beneficiaryContact = Wave10JsonCodec.getString(obj, "beneficiaryContact"),
                proposalDrafted = parseBoolV59(obj, "proposalDrafted", false),
                unitLeaderAndCommitteeSigned = parseBoolV59(obj, "unitLeaderAndCommitteeSigned", false),
                beneficiarySigned = parseBoolV59(obj, "beneficiarySigned", false),
                frontierDistrictApproved = parseBoolV59(obj, "frontierDistrictApproved", false),
                finalReportSigned = parseBoolV59(obj, "finalReportSigned", false),
                candidateHours = roundTenthV59(Wave10JsonCodec.getDouble(obj, "candidateHours", 0.0).coerceAtLeast(0.0)),
                volunteerHours = roundTenthV59(Wave10JsonCodec.getDouble(obj, "volunteerHours", 0.0).coerceAtLeast(0.0)),
                materialsBudgetNote = Wave10JsonCodec.getString(obj, "materialsBudgetNote"),
                nextStepNote = Wave10JsonCodec.getString(obj, "nextStepNote"),
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodeProjects(list: List<EagleProjectPlanRecord>): String =
        list.joinToString(",", "[", "]") { p ->
            "{" +
                "\"youthId\":\"${Wave10JsonCodec.esc(p.youthId)}\"," +
                "\"youthName\":\"${Wave10JsonCodec.esc(p.youthName)}\"," +
                "\"currentRankNote\":\"${Wave10JsonCodec.esc(p.currentRankNote)}\"," +
                "\"projectTitle\":\"${Wave10JsonCodec.esc(p.projectTitle)}\"," +
                "\"beneficiaryOrg\":\"${Wave10JsonCodec.esc(p.beneficiaryOrg)}\"," +
                "\"beneficiaryContact\":\"${Wave10JsonCodec.esc(p.beneficiaryContact)}\"," +
                "\"proposalDrafted\":${p.proposalDrafted}," +
                "\"unitLeaderAndCommitteeSigned\":${p.unitLeaderAndCommitteeSigned}," +
                "\"beneficiarySigned\":${p.beneficiarySigned}," +
                "\"frontierDistrictApproved\":${p.frontierDistrictApproved}," +
                "\"finalReportSigned\":${p.finalReportSigned}," +
                "\"candidateHours\":${String.format(Locale.US, "%.1f", roundTenthV59(p.candidateHours))}," +
                "\"volunteerHours\":${String.format(Locale.US, "%.1f", roundTenthV59(p.volunteerHours))}," +
                "\"materialsBudgetNote\":\"${Wave10JsonCodec.esc(p.materialsBudgetNote)}\"," +
                "\"nextStepNote\":\"${Wave10JsonCodec.esc(p.nextStepNote)}\"" +
                "}"
        }
}

// ============================================================================
// 4. PER-CLINIC 30-MIN LUNCH BREAKROOM & FAST PICKUP DIRECTORY ENGINE
// ============================================================================

data class ClinicBreakAndLunchProfile(
    val clinicId: String,
    val hasFridge: Boolean = true,
    val hasMicrowave: Boolean = true,
    val hasFilteredWater: Boolean = true,
    val hasCoffeeMaker: Boolean = true,
    val fastLunchSpot1: String,
    val fastLunchSpot2: String,
    val pickupMinutesRoundTrip: Int = 6,
    val breakNote: String = "",
)

object TravelClinicLunchAndBreakSpotEngine {
    const val SETTINGS_KEY = "v59ClinicBreakLunchJson"

    fun defaultProfileForClinic(clinicId: String, clinicName: String = clinicId): ClinicBreakAndLunchProfile =
        when (clinicId) {
            "exeter" -> ClinicBreakAndLunchProfile(
                clinicId = "exeter",
                fastLunchSpot1 = "Wawa · Perkiomen Ave (Exeter)",
                fastLunchSpot2 = "Giant / Panera · Exeter Commons",
                pickupMinutesRoundTrip = 5,
                breakNote = "Easy <5 min pickup on US-422 Business",
            )
            "wyomissing" -> ClinicBreakAndLunchProfile(
                clinicId = "wyomissing",
                fastLunchSpot1 = "Wawa · Papermill Rd (Wyomissing)",
                fastLunchSpot2 = "Panera / Chipotle · Broadcasting Square",
                pickupMinutesRoundTrip = 6,
                breakNote = "Order ahead on mobile app before 11:45 AM",
            )
            "pottstown" -> ClinicBreakAndLunchProfile(
                clinicId = "pottstown",
                fastLunchSpot1 = "Wawa · High St / Armand Hammer Blvd",
                fastLunchSpot2 = "Chipotle / Giant · Upland Square",
                pickupMinutesRoundTrip = 6,
                breakNote = "Quick hop off US-422 Armand Hammer exit",
            )
            "douglassville" -> ClinicBreakAndLunchProfile(
                clinicId = "douglassville",
                fastLunchSpot1 = "Wawa · US-422 Douglassville",
                fastLunchSpot2 = "Redner's Quick Shoppe / Subway · Ben Franklin Hwy",
                pickupMinutesRoundTrip = 4,
                breakNote = "Closest home-corridor lunch run",
            )
            "kutztown" -> ClinicBreakAndLunchProfile(
                clinicId = "kutztown",
                fastLunchSpot1 = "Sheetz · US-222 Kutztown Rd",
                fastLunchSpot2 = "Weis Markets Deli / Dunkin' · Kutztown",
                pickupMinutesRoundTrip = 5,
                breakNote = "MTO mobile order saves 10 min on 30m lunch",
            )
            "macungie" -> ClinicBreakAndLunchProfile(
                clinicId = "macungie",
                fastLunchSpot1 = "Wawa · Hamilton Blvd (Trexlertown/Macungie)",
                fastLunchSpot2 = "Whole Foods / Chipotle · Hamilton Crossings",
                pickupMinutesRoundTrip = 7,
                breakNote = "Hamilton Blvd traffic peaks at 12:15 PM — pack cooler or mobile order",
            )
            "schnecksville" -> ClinicBreakAndLunchProfile(
                clinicId = "schnecksville",
                fastLunchSpot1 = "Wawa / Sheetz · Route 309 Schnecksville",
                fastLunchSpot2 = "Weis Deli · Route 873",
                pickupMinutesRoundTrip = 6,
                breakNote = "Pack cooler for fastest full 30-min break",
            )
            "lancaster" -> ClinicBreakAndLunchProfile(
                clinicId = "lancaster",
                fastLunchSpot1 = "Sheetz / Wawa · Oregon Pike / Rohrerstown Rd",
                fastLunchSpot2 = "Wegmans Market Cafe · Crossings Blvd",
                pickupMinutesRoundTrip = 8,
                breakNote = "Pack lunch cooler on busy Lancaster surgical/biopsy days",
            )
            "lewisburg" -> ClinicBreakAndLunchProfile(
                clinicId = "lewisburg",
                fastLunchSpot1 = "Sheetz · US-15 Lewisburg",
                fastLunchSpot2 = "Giant / Panera · US-15 Bucknell Plaza",
                pickupMinutesRoundTrip = 6,
                breakNote = "Long US-15 float day — pack extra protein + afternoon coffee",
            )
            "hanover" -> ClinicBreakAndLunchProfile(
                clinicId = "hanover",
                fastLunchSpot1 = "Sheetz / Rutter's · Carlisle St / Eisenhower Dr",
                fastLunchSpot2 = "Panera / Chipotle · North Hanover",
                pickupMinutesRoundTrip = 7,
                breakNote = "Long southern float — pack cooler + ice packs",
            )
            else -> ClinicBreakAndLunchProfile(
                clinicId = clinicId,
                fastLunchSpot1 = "Nearest Wawa / Sheetz ($clinicName)",
                fastLunchSpot2 = "Local Grocery Deli / Mobile Order Pickup",
                pickupMinutesRoundTrip = 7,
                breakNote = "30-min unpaid lunch · verify staff fridge on arrival",
            )
        }

    fun parseMap(rawJson: String?): Map<String, ClinicBreakAndLunchProfile> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val cid = Wave10JsonCodec.getString(obj, "clinicId")
            if (cid.isBlank()) return@mapNotNull null
            cid to ClinicBreakAndLunchProfile(
                clinicId = cid,
                hasFridge = parseBoolV59(obj, "hasFridge", true),
                hasMicrowave = parseBoolV59(obj, "hasMicrowave", true),
                hasFilteredWater = parseBoolV59(obj, "hasFilteredWater", true),
                hasCoffeeMaker = parseBoolV59(obj, "hasCoffeeMaker", true),
                fastLunchSpot1 = Wave10JsonCodec.getString(obj, "fastLunchSpot1"),
                fastLunchSpot2 = Wave10JsonCodec.getString(obj, "fastLunchSpot2"),
                pickupMinutesRoundTrip = Wave10JsonCodec.getInt(obj, "pickupMinutesRoundTrip", 6).coerceIn(1, 30),
                breakNote = Wave10JsonCodec.getString(obj, "breakNote"),
            )
        }.toMap()
    }

    fun encodeMap(map: Map<String, ClinicBreakAndLunchProfile>): String =
        map.values.joinToString(",", "[", "]") { p ->
            "{" +
                "\"clinicId\":\"${Wave10JsonCodec.esc(p.clinicId)}\"," +
                "\"hasFridge\":${p.hasFridge}," +
                "\"hasMicrowave\":${p.hasMicrowave}," +
                "\"hasFilteredWater\":${p.hasFilteredWater}," +
                "\"hasCoffeeMaker\":${p.hasCoffeeMaker}," +
                "\"fastLunchSpot1\":\"${Wave10JsonCodec.esc(p.fastLunchSpot1)}\"," +
                "\"fastLunchSpot2\":\"${Wave10JsonCodec.esc(p.fastLunchSpot2)}\"," +
                "\"pickupMinutesRoundTrip\":${p.pickupMinutesRoundTrip}," +
                "\"breakNote\":\"${Wave10JsonCodec.esc(p.breakNote)}\"" +
                "}"
        }

    fun profileFor(
        map: Map<String, ClinicBreakAndLunchProfile>,
        clinicId: String,
        clinicName: String = clinicId,
    ): ClinicBreakAndLunchProfile = map[clinicId] ?: defaultProfileForClinic(clinicId, clinicName)
}

// ============================================================================
// 5. DUAL-KIA ROADSIDE EMERGENCY KIT, COLD PSI & WIPER SPEC ENGINE
// ============================================================================

data class KiaRoadsideKitProfile(
    val vehicleId: String,                       // kia-2023 | kia-2016
    val vehicleTitle: String,
    val coldPsiSpec: String,
    val wiperSpec: String,
    val lastPsiCheckIso: String,
    val winterWasherFluidLoaded: Boolean = true,
    val checkedGearIds: List<String> = emptyList(),
    val gloveboxNote: String = "",
)

object DualKiaRoadsideAndTireKitEngine {
    const val SETTINGS_KEY = "v59DualKiaRoadsideKitJson"

    val STANDARD_KIT_ITEMS: List<Pair<String, String>> = listOf(
        "ice-scraper" to "Ice Scraper & Snow Brush",
        "jump-pack" to "Charged Lithium Jump Starter Pack",
        "headlamp" to "LED Headlamp / Flashlight",
        "first-aid" to "First Aid & Trauma Glove Pouch",
        "blanket" to "Thermal Blanket / Extra Gloves",
        "inflator" to "12V Tire Inflator & Digital PSI Gauge",
        "cable" to "Braided USB-C CarPlay / Android Auto Cable",
        "ins-card" to "State Farm Card & Registration in Glovebox",
    )

    fun defaultProfiles(): List<KiaRoadsideKitProfile> = listOf(
        KiaRoadsideKitProfile(
            vehicleId = "kia-2023",
            vehicleTitle = "Chad's 2023 Kia Soul",
            coldPsiSpec = "33 PSI Front · 33 PSI Rear (Cold)",
            wiperSpec = "24\" Driver · 18\" Passenger · 11\" Rear",
            lastPsiCheckIso = "2026-12-01",
            winterWasherFluidLoaded = true,
            checkedGearIds = listOf("ice-scraper", "jump-pack", "headlamp", "first-aid", "cable", "ins-card"),
            gloveboxNote = "PA Insp 10/2027 · PA Reg valid 10/9/2026–9/30/2027 · State Farm Monthly (6-Mo -> 2/28/2027)",
        ),
        KiaRoadsideKitProfile(
            vehicleId = "kia-2016",
            vehicleTitle = "Alyssa's 2016 Kia Soul",
            coldPsiSpec = "33 PSI Front · 33 PSI Rear (Cold)",
            wiperSpec = "24\" Driver · 20\" Passenger · 11\" Rear",
            lastPsiCheckIso = "2026-12-01",
            winterWasherFluidLoaded = true,
            checkedGearIds = listOf("ice-scraper", "first-aid", "cable", "ins-card"),
            gloveboxNote = "Co-Captain daily driver & family sports carpool",
        ),
    )

    fun parseProfiles(rawJson: String?): List<KiaRoadsideKitProfile> {
        val defaults = defaultProfiles()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val vid = Wave10JsonCodec.getString(obj, "vehicleId")
            val title = Wave10JsonCodec.getString(obj, "vehicleTitle")
            if (vid.isBlank() || title.isBlank()) return@mapNotNull null
            val gearPipe = Wave10JsonCodec.getString(obj, "checkedGearPipe")
            KiaRoadsideKitProfile(
                vehicleId = vid,
                vehicleTitle = title,
                coldPsiSpec = Wave10JsonCodec.getString(obj, "coldPsiSpec", "33 PSI Front · 33 PSI Rear"),
                wiperSpec = Wave10JsonCodec.getString(obj, "wiperSpec", "24\" D · 18\" P · 11\" Rear"),
                lastPsiCheckIso = Wave10JsonCodec.getString(obj, "lastPsiCheckIso"),
                winterWasherFluidLoaded = parseBoolV59(obj, "winterWasherFluidLoaded", true),
                checkedGearIds = gearPipe.split("|").map { it.trim() }.filter { it.isNotBlank() },
                gloveboxNote = Wave10JsonCodec.getString(obj, "gloveboxNote"),
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodeProfiles(list: List<KiaRoadsideKitProfile>): String =
        list.joinToString(",", "[", "]") { p ->
            "{" +
                "\"vehicleId\":\"${Wave10JsonCodec.esc(p.vehicleId)}\"," +
                "\"vehicleTitle\":\"${Wave10JsonCodec.esc(p.vehicleTitle)}\"," +
                "\"coldPsiSpec\":\"${Wave10JsonCodec.esc(p.coldPsiSpec)}\"," +
                "\"wiperSpec\":\"${Wave10JsonCodec.esc(p.wiperSpec)}\"," +
                "\"lastPsiCheckIso\":\"${Wave10JsonCodec.esc(p.lastPsiCheckIso)}\"," +
                "\"winterWasherFluidLoaded\":${p.winterWasherFluidLoaded}," +
                "\"checkedGearPipe\":\"${Wave10JsonCodec.esc(p.checkedGearIds.distinct().joinToString("|"))}\"," +
                "\"gloveboxNote\":\"${Wave10JsonCodec.esc(p.gloveboxNote)}\"" +
                "}"
        }

    fun toggleGearItem(
        list: List<KiaRoadsideKitProfile>,
        vehicleId: String,
        gearId: String,
    ): List<KiaRoadsideKitProfile> = list.map { p ->
        if (p.vehicleId != vehicleId) p else {
            val next = if (gearId in p.checkedGearIds) p.checkedGearIds - gearId else p.checkedGearIds + gearId
            p.copy(checkedGearIds = next)
        }
    }

    fun stampPsiCheckedToday(
        list: List<KiaRoadsideKitProfile>,
        vehicleId: String,
        todayIso: String = LocalDate.now().toString(),
    ): List<KiaRoadsideKitProfile> = list.map { p ->
        if (p.vehicleId != vehicleId) p else p.copy(lastPsiCheckIso = todayIso)
    }
}

// ============================================================================
// 6. FAMILY SPORTS/CAMP PHYSICALS & MOM (DONNA) APPOINTMENT PREP ENGINE
// ============================================================================

data class FamilyHealthPrepItem(
    val id: String,
    val personName: String,                      // Aubree | Chase | Mom (Donna) | Chad & Alyssa
    val categoryLabel: String,                   // PIAA Physical | BSA Camp Form | Doctor Ride | Preventive
    val title: String,
    val lastCompletedIso: String,
    val nextDueIso: String,
    val questionsOrNotes: String = "",
)

data class AuditedFamilyHealthItem(
    val item: FamilyHealthPrepItem,
    val daysUntilDue: Long?,
    val statusBadge: String,                     // READY | DUE_60D | OVERDUE
)

object FamilyPhysicalsAndHealthPrepEngine {
    const val SETTINGS_KEY = "v59FamilyHealthPrepJson"

    fun defaultItems(): List<FamilyHealthPrepItem> = listOf(
        FamilyHealthPrepItem(
            id = "aubree-piaa",
            personName = "Aubree",
            categoryLabel = "PIAA CIPPE Physical",
            title = "PIAA Softball & Marching Band Physical (Sections 5 & 6)",
            lastCompletedIso = "2026-06-10",
            nextDueIso = "2027-06-01",
            questionsOrNotes = "Valid June 1 through spring softball postseason",
        ),
        FamilyHealthPrepItem(
            id = "aubree-bsa-abc",
            personName = "Aubree",
            categoryLabel = "BSA Medical A/B/C",
            title = "Scouting America Annual Health & Medical Record (Parts A, B & C)",
            lastCompletedIso = "2026-06-10",
            nextDueIso = "2027-06-10",
            questionsOrNotes = "Part C provider signature required annually for HMSR summer camp",
        ),
        FamilyHealthPrepItem(
            id = "chase-sports",
            personName = "Chase",
            categoryLabel = "Sports Physical",
            title = "BICYFL Youth Football & Spring Baseball Physical",
            lastCompletedIso = "2026-07-01",
            nextDueIso = "2027-07-01",
            questionsOrNotes = "Keep signed copy in Fridge Binder & Sports Bag",
        ),
        FamilyHealthPrepItem(
            id = "chase-bsa-abc",
            personName = "Chase",
            categoryLabel = "BSA Medical A/B/C",
            title = "Scouting America Annual Health & Medical Record (Parts A, B & C)",
            lastCompletedIso = "2026-07-01",
            nextDueIso = "2027-07-01",
            questionsOrNotes = "Required for Troop campouts & Hawk Mountain Scout Reservation",
        ),
        FamilyHealthPrepItem(
            id = "donna-appt-prep",
            personName = "Mom (Donna)",
            categoryLabel = "Doctor Ride & Questions",
            title = "Mom (Donna) Next Appointment & Pharmacy Refill Questions",
            lastCompletedIso = "2026-11-15",
            nextDueIso = "2027-02-15",
            questionsOrNotes = "Bring updated med list, insurance cards & follow-up questions",
        ),
        FamilyHealthPrepItem(
            id = "chad-alyssa-bsa",
            personName = "Chad & Alyssa",
            categoryLabel = "Adult Camp & Preventive",
            title = "Adult BSA Medical A/B/C & Annual Dental / Vision Checkups",
            lastCompletedIso = "2026-06-15",
            nextDueIso = "2027-06-15",
            questionsOrNotes = "Required for 72+ hr campouts / HMSR leadership",
        ),
    )

    fun parseItems(rawJson: String?): List<FamilyHealthPrepItem> {
        val defaults = defaultItems()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "title")
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            FamilyHealthPrepItem(
                id = id,
                personName = Wave10JsonCodec.getString(obj, "personName", "Family"),
                categoryLabel = Wave10JsonCodec.getString(obj, "categoryLabel", "Readiness"),
                title = title,
                lastCompletedIso = Wave10JsonCodec.getString(obj, "lastCompletedIso"),
                nextDueIso = Wave10JsonCodec.getString(obj, "nextDueIso"),
                questionsOrNotes = Wave10JsonCodec.getString(obj, "questionsOrNotes"),
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodeItems(list: List<FamilyHealthPrepItem>): String =
        list.joinToString(",", "[", "]") { i ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(i.id)}\"," +
                "\"personName\":\"${Wave10JsonCodec.esc(i.personName)}\"," +
                "\"categoryLabel\":\"${Wave10JsonCodec.esc(i.categoryLabel)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(i.title)}\"," +
                "\"lastCompletedIso\":\"${Wave10JsonCodec.esc(i.lastCompletedIso)}\"," +
                "\"nextDueIso\":\"${Wave10JsonCodec.esc(i.nextDueIso)}\"," +
                "\"questionsOrNotes\":\"${Wave10JsonCodec.esc(i.questionsOrNotes)}\"" +
                "}"
        }

    fun markCompletedOnDate(
        list: List<FamilyHealthPrepItem>,
        itemId: String,
        completedIso: String = LocalDate.now().toString(),
        monthsUntilNext: Long = 12L,
    ): List<FamilyHealthPrepItem> {
        val base = runCatching { LocalDate.parse(completedIso) }.getOrDefault(LocalDate.now())
        val nextDue = base.plusMonths(monthsUntilNext).toString()
        return list.map {
            if (it.id == itemId) it.copy(lastCompletedIso = base.toString(), nextDueIso = nextDue) else it
        }
    }

    fun auditItems(
        list: List<FamilyHealthPrepItem>,
        todayIso: String = LocalDate.now().toString(),
    ): List<AuditedFamilyHealthItem> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        return list.map { item ->
            val due = runCatching { LocalDate.parse(item.nextDueIso) }.getOrNull()
            if (due == null) {
                AuditedFamilyHealthItem(item, null, "READY")
            } else {
                val days = ChronoUnit.DAYS.between(today, due)
                val badge = when {
                    days < 0L -> "OVERDUE"
                    days <= 60L -> "DUE_60D"
                    else -> "READY"
                }
                AuditedFamilyHealthItem(item, days, badge)
            }
        }
    }
}

// ============================================================================
// 7. DOWNTIME LOCKER: DYNASTY TROPHY CASE & PHILLY WATCHLIST (+ BEDTIME ALERT)
// ============================================================================

data class DynastyTrophyEntry(
    val id: String,
    val gameTag: String,                         // CFB 26 | Madden 26
    val seasonYear: String,
    val trophyOrBowlTitle: String,
    val finalRecordOrScore: String,
    val mvpOrNote: String = "",
)

data class PhillyMustWatchItem(
    val id: String,
    val teamId: String,                          // eagles | phillies | sixers | flyers
    val matchupTitle: String,
    val tipoffOrKickoffLabel: String,
    val isLateNightGame: Boolean = false,        // 8:00 PM+ prime-time game
    val dvrSecondHalf: Boolean = false,
)

data class DowntimeTrophyAndWatchState(
    val trophies: List<DynastyTrophyEntry> = emptyList(),
    val watchlist: List<PhillyMustWatchItem> = emptyList(),
)

object DowntimeTrophyAndWatchlistEngine {
    const val SETTINGS_KEY = "v59DowntimeTrophyWatchJson"

    fun defaultTrophies(): List<DynastyTrophyEntry> = listOf(
        DynastyTrophyEntry(
            id = "cfb-trophy-1",
            gameTag = "CFB 27",
            seasonYear = "Year 1",
            trophyOrBowlTitle = "Conference Title & Bowl Victory",
            finalRecordOrScore = "12-2",
            mvpOrNote = "Top-15 Recruiting Class momentum",
        ),
        DynastyTrophyEntry(
            id = "madden-trophy-1",
            gameTag = "Madden 27",
            seasonYear = "Season 1",
            trophyOrBowlTitle = "NFC East Division Champs",
            finalRecordOrScore = "13-4",
            mvpOrNote = "Franchise playoff run",
        ),
    )

    fun defaultWatchlist(): List<PhillyMustWatchItem> = listOf(
        PhillyMustWatchItem(
            id = "watch-eagles",
            teamId = "eagles",
            matchupTitle = "Eagles NFC Division Matchup",
            tipoffOrKickoffLabel = "Sun 4:25 PM",
            isLateNightGame = false,
        ),
        PhillyMustWatchItem(
            id = "watch-sixers",
            teamId = "sixers",
            matchupTitle = "Sixers Prime-Time Eastern Conf Tipoff",
            tipoffOrKickoffLabel = "8:00 PM Prime-Time",
            isLateNightGame = true,
            dvrSecondHalf = true,
        ),
    )

    fun parseState(rawJson: String?): DowntimeTrophyAndWatchState {
        val defT = defaultTrophies()
        val defW = defaultWatchlist()
        if (rawJson.isNullOrBlank()) {
            return DowntimeTrophyAndWatchState(trophies = defT, watchlist = defW)
        }
        val tSub = extractArraySliceV59(rawJson, "trophies")
        val wSub = extractArraySliceV59(rawJson, "watchlist")

        val parsedT = Wave10JsonCodec.splitTopLevelObjects(tSub).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "trophyOrBowlTitle")
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            DynastyTrophyEntry(
                id = id,
                gameTag = Cfb27Madden27GamedayPlayEngine.normalizeLegacyGameTag(
                    Wave10JsonCodec.getString(obj, "gameTag", "CFB 27")
                ),
                seasonYear = Wave10JsonCodec.getString(obj, "seasonYear", "Year 1"),
                trophyOrBowlTitle = title,
                finalRecordOrScore = Wave10JsonCodec.getString(obj, "finalRecordOrScore"),
                mvpOrNote = Wave10JsonCodec.getString(obj, "mvpOrNote"),
            )
        }

        val parsedW = Wave10JsonCodec.splitTopLevelObjects(wSub).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "matchupTitle")
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            PhillyMustWatchItem(
                id = id,
                teamId = Wave10JsonCodec.getString(obj, "teamId", "eagles"),
                matchupTitle = title,
                tipoffOrKickoffLabel = Wave10JsonCodec.getString(obj, "tipoffOrKickoffLabel"),
                isLateNightGame = parseBoolV59(obj, "isLateNightGame", false),
                dvrSecondHalf = parseBoolV59(obj, "dvrSecondHalf", false),
            )
        }

        return DowntimeTrophyAndWatchState(
            trophies = parsedT.ifEmpty { defT },
            watchlist = parsedW,
        )
    }

    fun encodeState(state: DowntimeTrophyAndWatchState): String {
        val tJson = state.trophies.joinToString(",", "[", "]") { t ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(t.id)}\"," +
                "\"gameTag\":\"${Wave10JsonCodec.esc(t.gameTag)}\"," +
                "\"seasonYear\":\"${Wave10JsonCodec.esc(t.seasonYear)}\"," +
                "\"trophyOrBowlTitle\":\"${Wave10JsonCodec.esc(t.trophyOrBowlTitle)}\"," +
                "\"finalRecordOrScore\":\"${Wave10JsonCodec.esc(t.finalRecordOrScore)}\"," +
                "\"mvpOrNote\":\"${Wave10JsonCodec.esc(t.mvpOrNote)}\"" +
                "}"
        }
        val wJson = state.watchlist.joinToString(",", "[", "]") { w ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(w.id)}\"," +
                "\"teamId\":\"${Wave10JsonCodec.esc(w.teamId)}\"," +
                "\"matchupTitle\":\"${Wave10JsonCodec.esc(w.matchupTitle)}\"," +
                "\"tipoffOrKickoffLabel\":\"${Wave10JsonCodec.esc(w.tipoffOrKickoffLabel)}\"," +
                "\"isLateNightGame\":${w.isLateNightGame}," +
                "\"dvrSecondHalf\":${w.dvrSecondHalf}" +
                "}"
        }
        return "{\"trophies\":$tJson,\"watchlist\":$wJson}"
    }

    fun addTrophy(
        state: DowntimeTrophyAndWatchState,
        gameTag: String,
        seasonYear: String,
        trophyTitle: String,
        recordOrScore: String,
        mvpOrNote: String,
    ): DowntimeTrophyAndWatchState {
        if (trophyTitle.isBlank()) return state
        val item = DynastyTrophyEntry(
            id = "trophy-${UUID.randomUUID().toString().take(8)}",
            gameTag = gameTag,
            seasonYear = seasonYear.ifBlank { "Season" },
            trophyOrBowlTitle = trophyTitle.trim(),
            finalRecordOrScore = recordOrScore.trim(),
            mvpOrNote = mvpOrNote.trim(),
        )
        return state.copy(trophies = listOf(item) + state.trophies)
    }
}
