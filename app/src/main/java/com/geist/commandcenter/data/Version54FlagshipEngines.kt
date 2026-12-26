package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// ============================================================================
// VERSION 5.4.0 (WAVE 2) FLAGSHIP ENGINES — 100% PURE KOTLIN · SECTION-ISOLATED
// 1. FirstUnlockMorningBriefingEngine      (Today -> After-5AM First-Unlock Briefing)
// 2. ClockOutWrapUpAndTomorrowPrepEngine   (Work -> Clock-Out Pay/Mileage & Tomorrow Prep)
// 3. OffDayKiaDestinationsEngine           (Driving & Android Auto -> Off-Day Camp/Family Stops)
// 4. AwayGameFieldDirectoryEngine          (Family Sports -> Away-Game Field & Stadium Directory)
// 5. PostSessionBlueCardSummaryEngine      (Scouting 18 Badges -> YPT 2-Deep Blue Card Update)
// 6. MomRideAndTellDannyEngine             (Family Support -> Mom Ride Tracker & Tell Danny Queue)
// 7. WristAutoRouterAndKiaBearingMath      (Pixel Watch 4 / Phone -> Voice Auto-Route & Kia Ring)
// ============================================================================

private fun cleanV54Token(raw: String): String =
    raw.replace("|", "/").replace(";;", ";").replace("\n", " ").replace("\r", " ").trim()

// ============================================================================
// 1. TODAY SECTION: FIRST-UNLOCK MORNING BRIEFING ENGINE (AFTER 5:00 AM)
// ============================================================================

data class MorningBriefingDigest(
    val dateIso: String,
    val isWorkDayToday: Boolean,
    val headline: String,
    val commuteOrKiaLine: String,
    val guardrailLine: String,
    val dinnerPlanLine: String,
    val agendaLine: String,
    val morningAnchorDone: Boolean,
    val spokenScript: String,
)

object FirstUnlockMorningBriefingEngine {
    const val SETTINGS_KEY_DISMISSED_DATE = "v54MorningBriefDismissedDate"

    fun shouldSurfaceMorningCard(
        todayIso: String,
        currentHour24: Int,
        dismissedDateIso: String?,
    ): Boolean {
        if (currentHour24 < 5) return false
        return dismissedDateIso?.trim() != todayIso.trim()
    }

    fun buildDigest(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        vehicles: List<VehicleEntity>,
        activeVehicleId: String,
        mbSessions: List<MbSessionEntity>,
        meritBadges: List<MeritBadgeEntity>,
        familyItems: List<FamilyItemEntity>,
        journalEntries: List<JournalEntryEntity>,
        settings: Map<String, String>,
    ): MorningBriefingDigest {
        val date = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val guardrail = WeeklyGuardrails.ruleFor(date.dayOfWeek)
        val clinicMap = clinics.associateBy { it.id }
        val badgeMap = meritBadges.associateBy { it.id }

        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val shiftClinic = todayShift?.let { clinicMap[it.clinicId] }
        val isWorkDay = todayShift != null

        val deductionMiles = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val ratePerMile = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        val activeKia = vehicles.firstOrNull { it.id == activeVehicleId } ?: vehicles.firstOrNull()
        val oilLeft = activeKia?.let {
            (it.oilIntervalMiles - (it.odometer - it.lastOilOdometer)).coerceAtLeast(0)
        } ?: 0

        val headline: String
        val commuteOrKiaLine: String
        if (todayShift != null) {
            val cName = shiftClinic?.name ?: todayShift.clinicId.replaceFirstChar { it.uppercase() }
            val leave12 = CommuteMath.formatTime12h(todayShift.leaveBy)
            headline = "$cName · Leave 19508 by $leave12"
            val reimbUsd = CommuteMath.reimbursementDollars(
                todayShift.roundTripMiles,
                deductionMiles,
                ratePerMile,
                todayShift.clinicId,
            )
            val reimbTag = if (CommuteMath.isClinicReimbursable(todayShift.clinicId) && reimbUsd > 0.0) {
                "Est. mileage reimb ${CommuteMath.formatUsd(reimbUsd)}"
            } else {
                "Local clinic ($0.00 mileage reimb)"
            }
            commuteOrKiaLine = "${CommuteMath.formatTime12h(todayShift.startTime)}–${CommuteMath.formatTime12h(todayShift.endTime)} · ${String.format(Locale.US, "%.1f", todayShift.roundTripMiles)} mi RT · $reimbTag"
        } else {
            headline = "Off-Day Driving & Family Rhythm"
            commuteOrKiaLine = if (activeKia != null) {
                "${activeKia.name}: ${String.format(Locale.US, "%,d", activeKia.odometer)} mi · Oil in ${String.format(Locale.US, "%,d", oilLeft)} mi"
            } else {
                "No clinic shift scheduled today · Dual-Kia Garage ready"
            }
        }

        val guardrailLine = "${guardrail.shortLabel}: ${guardrail.label}"

        val mondayDate = TimeClockMath.mondayOfWeek(date)
        val dinnerPlans = BusyNightDinnerAndGroceryEngine.buildWeekDinnerBoard(
            mondayDate = mondayDate,
            shifts = shifts,
            clinics = clinics,
            familyItems = familyItems,
            savedMeals = BusyNightDinnerAndGroceryEngine.parseMealMap(
                settings[BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_DINNERS]
            ),
        )
        val tonight = dinnerPlans.firstOrNull { it.dateIso == todayIso }
        val dinnerPlanLine = when {
            tonight != null && tonight.plannedMeal.isNotBlank() ->
                "Tonight: ${tonight.plannedMeal} (${tonight.recommendedStyle})"
            tonight != null && tonight.isBusyNight ->
                "Busy Night (${tonight.busyReason}) → ${tonight.recommendedStyle}"
            else ->
                "Open Evening → Home Cook Night"
        }

        val todaySessions = mbSessions.filter { it.dateIso == todayIso }
        val dueFamily = familyItems.filter { !it.completed && it.dueDateIso == todayIso }
        val agendaParts = mutableListOf<String>()
        if (todaySessions.isNotEmpty()) {
            val names = todaySessions.joinToString(", ") { s ->
                "${badgeMap[s.badgeId]?.name ?: s.badgeId} (${s.scoutName})"
            }
            agendaParts.add("${todaySessions.size} MB session(s): $names")
        }
        if (dueFamily.isNotEmpty()) {
            agendaParts.add("${dueFamily.size} family item(s): ${dueFamily.take(2).joinToString(", ") { it.title }}")
        }
        val agendaLine = if (agendaParts.isEmpty()) {
            "Clear local docket — no Merit Badge sessions or dated family tasks due today"
        } else {
            agendaParts.joinToString(" · ")
        }

        val morningEntry = journalEntries.firstOrNull { it.entryDateIso == todayIso && it.mode == "morning" }
        val morningDone = morningEntry != null && listOf(
            morningEntry.prompt1,
            morningEntry.prompt2,
            morningEntry.prompt3,
            morningEntry.prompt4,
            morningEntry.prompt5,
        ).any { it.isNotBlank() }

        val spoken = buildString {
            append("Good morning Chad. ")
            append("$headline. ")
            append("$commuteOrKiaLine. ")
            append("Today's Scouting rhythm is ${guardrail.label}. ")
            append("$dinnerPlanLine. ")
            append("$agendaLine. ")
            if (!morningDone) {
                append("Your five-prompt Morning Anchor is ready whenever you have two quiet minutes.")
            }
        }

        return MorningBriefingDigest(
            dateIso = todayIso,
            isWorkDayToday = isWorkDay,
            headline = headline,
            commuteOrKiaLine = commuteOrKiaLine,
            guardrailLine = guardrailLine,
            dinnerPlanLine = dinnerPlanLine,
            agendaLine = agendaLine,
            morningAnchorDone = morningDone,
            spokenScript = spoken,
        )
    }
}

// ============================================================================
// 2. WORK SECTION: CLOCK-OUT WRAP-UP & TOMORROW PREP ENGINE
// ============================================================================

data class PrepChecklistItem(
    val key: String,
    val label: String,
    val checked: Boolean,
)

data class ClockOutTomorrowPrepDigest(
    val todayIso: String,
    val todayWorkedHours: Double,
    val weekWorkedHours: Double,
    val weekOvertimeHours: Double,
    val todayEstHourlyUsd: Double,
    val todayEstMileageUsd: Double,
    val todayTotalValueUsd: Double,
    val todayClinicId: String,
    val todayClinicName: String,
    val hasLoggedShiftForToday: Boolean,
    val todayShiftMileageApplied: Boolean,
    val tomorrowIso: String,
    val nextShift: ShiftEntity?,
    val isNextShiftTomorrow: Boolean,
    val nextClinicName: String,
    val nextLeaveBy12h: String,
    val nextProviderTraySummary: String,
    val prepChecklist: List<PrepChecklistItem>,
)

object ClockOutWrapUpAndTomorrowPrepEngine {
    const val SETTINGS_KEY_PREP_PIPE = "v54TomorrowPrepChecksPipe"
    const val DEFAULT_HOURLY_RATE = 21.96

    val PREP_STEPS: List<Pair<String, String>> = listOf(
        "scrubs" to "Scrubs & CCMA badge set out",
        "lunch" to "Lunch, coffee mug & water bottle packed",
        "kia" to "2023 Kia Soul fuel & keys ready for Leave-By",
        "trays" to "Tomorrow's provider tray & glove notes reviewed",
    )

    fun parseCheckedTokens(rawPipe: String?): Set<String> =
        if (rawPipe.isNullOrBlank()) emptySet()
        else rawPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()

    fun togglePrepCheck(rawPipe: String?, targetDateIso: String, stepKey: String): String {
        val token = "$targetDateIso:$stepKey"
        val current = parseCheckedTokens(rawPipe)
            .filter { it.startsWith("$targetDateIso:") } // auto-prune stale days so pipe stays tiny
            .toMutableSet()
        if (!current.add(token)) {
            current.remove(token)
        }
        return current.sorted().joinToString("||")
    }

    fun buildDigest(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ClockOutTomorrowPrepDigest {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val tomorrow = today.plusDays(1)
        val tomorrowIso = tomorrow.toString()
        val monday = TimeClockMath.mondayOfWeek(today)
        val sunday = monday.plusDays(6)
        val clinicMap = clinics.associateBy { it.id }

        val hourlyRate = settings["hourlyPayRate"]?.toDoubleOrNull() ?: DEFAULT_HOURLY_RATE
        val deductionMiles = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val ratePerMile = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        val todayEntries = timeEntries.filter { it.dateIso == todayIso }
        val todaySec = todayEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
        val todayHrs = TimeClockMath.decimalHours(todaySec)

        val weekEntries = timeEntries.filter { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
            !d.isBefore(monday) && !d.isAfter(sunday)
        }
        val weekSec = weekEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
        val weekHrs = TimeClockMath.decimalHours(weekSec)
        val weekOtHrs = (weekHrs - 40.0).coerceAtLeast(0.0)

        // Prior week hours before today determine how much of today's hours are regular vs 1.5x OT
        val priorWeekHrs = (weekHrs - todayHrs).coerceAtLeast(0.0)
        val todayOtHrs = ((priorWeekHrs + todayHrs) - 40.0).coerceAtLeast(0.0) - (priorWeekHrs - 40.0).coerceAtLeast(0.0)
        val todayRegHrs = (todayHrs - todayOtHrs).coerceAtLeast(0.0)
        val todayHourlyUsd = (todayRegHrs * hourlyRate) + (todayOtHrs * hourlyRate * 1.5)

        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val primaryTodayClinicId = todayEntries.firstOrNull()?.clinicId
            ?: todayShift?.clinicId
            ?: "exeter"
        val primaryTodayClinic = clinicMap[primaryTodayClinicId]
        val todayRtMiles = todayShift?.roundTripMiles
            ?: primaryTodayClinic?.let { CommuteMath.roundTripMiles(it.oneWayMiles) }
            ?: 0.0
        val todayMileageUsd = if (todayHrs > 0.0 || todayShift != null) {
            CommuteMath.reimbursementDollars(todayRtMiles, deductionMiles, ratePerMile, primaryTodayClinicId)
        } else {
            0.0
        }

        val upcomingShifts = shifts
            .filter { it.dateIso >= tomorrowIso }
            .sortedBy { it.dateIso }
        val nextShift = upcomingShifts.firstOrNull()
        val isTomorrow = nextShift?.dateIso == tomorrowIso
        val nextClinic = nextShift?.let { clinicMap[it.clinicId] }
        val nextClinicName = nextShift?.let {
            nextClinic?.name ?: it.clinicId.replaceFirstChar { c -> c.uppercase() }
        } ?: "Off Tomorrow"
        val nextLeave12 = nextShift?.let { CommuteMath.formatTime12h(it.leaveBy) } ?: ""

        val savedPrefs = ProviderTrayPreferencesEngine.parseAll(settings[ProviderTrayPreferencesEngine.SETTINGS_KEY])
        val matchingPrefs = nextShift?.let { ns -> savedPrefs.filter { it.clinicId == ns.clinicId } }.orEmpty()
        val traySummary = if (matchingPrefs.isNotEmpty()) {
            matchingPrefs.joinToString(" · ") { p ->
                "${p.providerName} (Gloves ${p.gloveSize}${if (p.traySetupNotes.isNotBlank()) ": ${p.traySetupNotes.take(48)}" else ""})"
            }
        } else if (nextShift != null) {
            "No custom provider tray card saved for $nextClinicName yet — add one below anytime"
        } else {
            "No clinic shift scheduled tomorrow — enjoy your off-day rhythm"
        }

        val targetPrepDate = nextShift?.dateIso ?: tomorrowIso
        val checkedSet = parseCheckedTokens(settings[SETTINGS_KEY_PREP_PIPE])
        val checklist = PREP_STEPS.map { (k, label) ->
            PrepChecklistItem(
                key = k,
                label = label,
                checked = checkedSet.contains("$targetPrepDate:$k"),
            )
        }

        return ClockOutTomorrowPrepDigest(
            todayIso = todayIso,
            todayWorkedHours = todayHrs,
            weekWorkedHours = weekHrs,
            weekOvertimeHours = weekOtHrs,
            todayEstHourlyUsd = todayHourlyUsd,
            todayEstMileageUsd = todayMileageUsd,
            todayTotalValueUsd = todayHourlyUsd + todayMileageUsd,
            todayClinicId = primaryTodayClinicId,
            todayClinicName = primaryTodayClinic?.name ?: primaryTodayClinicId,
            hasLoggedShiftForToday = todayShift != null,
            todayShiftMileageApplied = todayShift?.mileageApplied == true,
            tomorrowIso = tomorrowIso,
            nextShift = nextShift,
            isNextShiftTomorrow = isTomorrow,
            nextClinicName = nextClinicName,
            nextLeaveBy12h = nextLeave12,
            nextProviderTraySummary = traySummary,
            prepChecklist = checklist,
        )
    }
}

// ============================================================================
// 3. DRIVING & ANDROID AUTO: OFF-DAY FAMILY, SCOUTING CAMP & SIDELINE STOPS
// ============================================================================

data class OffDayKiaDestination(
    val id: String,
    val name: String,
    val category: String, // Scouting Camp | Family & Park | Sideline Field | Custom
    val address: String,
    val oneWayMilesFrom19508: Double,
    val notes: String,
    val isBuiltIn: Boolean = false,
) {
    val roundTripMilesFrom19508: Double
        get() = ((oneWayMilesFrom19508 * 2.0) * 10.0).roundToInt() / 10.0
}

object OffDayKiaDestinationsEngine {
    const val SETTINGS_KEY_CUSTOM_STOPS = "v54CustomOffDayStops"

    val BUILT_IN_DESTINATIONS: List<OffDayKiaDestination> = listOf(
        OffDayKiaDestination(
            id = "hmsr-camp",
            name = "Hawk Mountain Scout Reservation",
            category = "Scouting Camp",
            address = "402 Blue Mountain Rd, Schuylkill Haven, PA 17972",
            oneWayMilesFrom19508 = 34.0,
            notes = "Camporee, summer camp & weekend troop cabins",
            isBuiltIn = true,
        ),
        OffDayKiaDestination(
            id = "hmc-council",
            name = "Hawk Mountain Council #528 Service Center",
            category = "Scouting Camp",
            address = "4909 Perkiomen Ave, Reading, PA 19606",
            oneWayMilesFrom19508 = 6.8,
            notes = "Scout Shop, Eagle Binder turn-in & Frontier District support",
            isBuiltIn = true,
        ),
        OffDayKiaDestination(
            id = "french-creek",
            name = "French Creek State Park (Hopewell Lake)",
            category = "Family & Park",
            address = "843 Park Rd, Elverson, PA 19520",
            oneWayMilesFrom19508 = 7.5,
            notes = "Close trail hikes, geocaching & family lake loop from 19508",
            isBuiltIn = true,
        ),
        OffDayKiaDestination(
            id = "camp-mack",
            name = "J. Edward Mack Scout Reservation",
            category = "Scouting Camp",
            address = "2 Scout Ln, Newmanstown, PA 17073",
            oneWayMilesFrom19508 = 29.5,
            notes = "Regional camporee & training weekend grounds",
            isBuiltIn = true,
        ),
    )

    fun parseCustomStops(raw: String?): List<OffDayKiaDestination> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 6 || p[1].isBlank()) return@mapNotNull null
            OffDayKiaDestination(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                name = p[1],
                category = p[2].ifBlank { "Custom" },
                address = p[3],
                oneWayMilesFrom19508 = p[4].toDoubleOrNull() ?: 10.0,
                notes = p[5],
                isBuiltIn = false,
            )
        }
    }

    fun encodeCustomStops(items: List<OffDayKiaDestination>): String =
        items.filter { !it.isBuiltIn }.joinToString(";;") { item ->
            listOf(
                cleanV54Token(item.id),
                cleanV54Token(item.name),
                cleanV54Token(item.category),
                cleanV54Token(item.address),
                String.format(Locale.US, "%.1f", item.oneWayMilesFrom19508),
                cleanV54Token(item.notes),
            ).joinToString("|")
        }

    fun mergedDestinations(
        customStopsRaw: String?,
        awayFieldsRaw: String?,
    ): List<OffDayKiaDestination> {
        val custom = parseCustomStops(customStopsRaw)
        val fieldStops = AwayGameFieldDirectoryEngine.parseVenues(awayFieldsRaw).map { f ->
            OffDayKiaDestination(
                id = "field-${f.id}",
                name = "${f.venueName} (${f.sportTag})",
                category = "Sideline Field",
                address = f.addressOrTown,
                oneWayMilesFrom19508 = f.estOneWayMiles,
                notes = listOf(
                    if (f.fieldNumber.isNotBlank()) "Field ${f.fieldNumber}" else "",
                    f.parkingTip,
                ).filter { it.isNotBlank() }.joinToString(" · "),
                isBuiltIn = true,
            )
        }
        return custom + BUILT_IN_DESTINATIONS + fieldStops
    }
}

// ============================================================================
// 4. FAMILY -> SPORTS: AWAY-GAME FIELD & STADIUM DIRECTORY
// ============================================================================

data class AwayGameFieldVenue(
    val id: String,
    val venueName: String,
    val sportTag: String, // BICYFL Football | Softball | Baseball | Marching Band
    val addressOrTown: String,
    val fieldNumber: String,
    val parkingTip: String,
    val chairCanopyRule: String,
    val estOneWayMiles: Double = 10.0,
)

object AwayGameFieldDirectoryEngine {
    const val SETTINGS_KEY = "v54AwayFieldDirectory"

    val SPORT_TAGS = listOf(
        "BICYFL Football",
        "Softball",
        "Baseball",
        "Marching Band",
    )

    val DEFAULT_VENUES: List<AwayGameFieldVenue> = listOf(
        AwayGameFieldVenue(
            id = "dbhs-stadium",
            venueName = "Daniel Boone Blazer Stadium",
            sportTag = "Marching Band",
            addressOrTown = "501 Chestnut St, Birdsboro, PA 19508",
            fieldNumber = "Main Turf Stadium",
            parkingTip = "Upper student lot behind home stands for quick band trailer exit",
            chairCanopyRule = "Metal bleachers — bring stadium seat cushions & blanket",
            estOneWayMiles = 2.0,
        ),
        AwayGameFieldVenue(
            id = "birdsboro-rustic",
            venueName = "Rustic Park & Youth Complex",
            sportTag = "Baseball",
            addressOrTown = "1314 Hay Creek Rd, Birdsboro, PA 19508",
            fieldNumber = "Upper & Lower Diamonds",
            parkingTip = "Gravel lot along Hay Creek Rd — watch foul-ball zone near 1B",
            chairCanopyRule = "Bring folding lawn chairs & pop-up canopy along outfield line",
            estOneWayMiles = 3.2,
        ),
        AwayGameFieldVenue(
            id = "exeter-lorane",
            venueName = "Exeter / Lorane Hollow Athletic Fields",
            sportTag = "BICYFL Football",
            addressOrTown = "400 Lorane Rd, Reading, PA 19606",
            fieldNumber = "BICYFL Game Field & Score Table",
            parkingTip = "Arrive 25m early on multi-level BICYFL Saturdays; overflow grass lot",
            chairCanopyRule = "Sideline folding chairs recommended; scorekeepers covered at table",
            estOneWayMiles = 6.5,
        ),
        AwayGameFieldVenue(
            id = "octorara-fastpitch",
            venueName = "Twin Valley / Morgantown Fastpitch Diamonds",
            sportTag = "Softball",
            addressOrTown = "4897 Twin Valley Rd, Elverson, PA 19520",
            fieldNumber = "Varsity / JV Fastpitch Diamond",
            parkingTip = "Lower athletic lot off Twin Valley Rd",
            chairCanopyRule = "Bring folding chairs + sun canopy; limited shade behind backstop",
            estOneWayMiles = 11.4,
        ),
    )

    fun parseVenues(raw: String?): List<AwayGameFieldVenue> {
        if (raw.isNullOrBlank()) return DEFAULT_VENUES
        val parsed = raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 7 || p[1].isBlank()) return@mapNotNull null
            AwayGameFieldVenue(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                venueName = p[1],
                sportTag = p[2].ifBlank { "BICYFL Football" },
                addressOrTown = p[3],
                fieldNumber = p[4],
                parkingTip = p[5],
                chairCanopyRule = p[6],
                estOneWayMiles = p.getOrNull(7)?.toDoubleOrNull() ?: 10.0,
            )
        }
        return if (parsed.isEmpty()) DEFAULT_VENUES else parsed
    }

    fun encodeVenues(items: List<AwayGameFieldVenue>): String =
        items.joinToString(";;") { v ->
            listOf(
                cleanV54Token(v.id),
                cleanV54Token(v.venueName),
                cleanV54Token(v.sportTag),
                cleanV54Token(v.addressOrTown),
                cleanV54Token(v.fieldNumber),
                cleanV54Token(v.parkingTip),
                cleanV54Token(v.chairCanopyRule),
                String.format(Locale.US, "%.1f", v.estOneWayMiles),
            ).joinToString("|")
        }
}

// ============================================================================
// 5. SCOUTING -> 18 BADGES: POST-SESSION SUMMARY & BLUE CARD SENDER (YPT 2-DEEP)
// ============================================================================

data class PostSessionBlueCardLog(
    val id: String,
    val dateIso: String,
    val badgeId: String,
    val badgeName: String,
    val scoutFirstName: String,
    val troopLabel: String,
    val statusLabel: String, // Partial | Completed
    val completedReqsSummary: String,
    val remainingReqsSummary: String,
)

object PostSessionBlueCardSummaryEngine {
    const val SETTINGS_KEY_HISTORY = "v54PostSessionHistory"

    fun buildYptBlueCardSummary(
        scoutFirstName: String,
        troopLabel: String,
        badgeName: String,
        isEagleRequired: Boolean,
        sessionDateIso: String,
        sessionFormat: String,
        statusLabel: String, // Partial | Completed
        completedReqs: String,
        remainingReqs: String,
        nextStepNote: String,
        counselorName: String = "Chad Geist",
    ): String {
        val scout = scoutFirstName.trim().ifBlank { "Scout" }
        val troop = troopLabel.trim().ifBlank { "Unit" }
        val eagleTag = if (isEagleRequired) " (Eagle-Required)" else ""
        val doneClean = completedReqs.trim().ifBlank { "Reviewed core discussions and active requirements" }
        val remClean = if (statusLabel == "Completed") {
            "None — all Merit Badge requirements verified complete!"
        } else {
            remainingReqs.trim().ifBlank { "See remaining open prerequisites on Blue Card / Scoutbook Plus" }
        }
        val nextClean = nextStepNote.trim().ifBlank {
            if (statusLabel == "Completed") {
                "Ready for Counselor signature in Scoutbook Plus / Application for Merit Badge (34124) & Unit Leader review."
            } else {
                "Reply-all with a parent/guardian copied when ready to book a Mon, Tue, or Sat follow-up session."
            }
        }

        return buildString {
            appendLine("SCOUTING AMERICA — MERIT BADGE SESSION & BLUE CARD UPDATE")
            appendLine("YPT Two-Deep Notice: Please keep Parent/Guardian and Unit Leader / Advancement Chair copied on all replies.")
            appendLine("--------------------------------------------------")
            appendLine("Scout: $scout ($troop)")
            appendLine("Merit Badge: $badgeName$eagleTag")
            appendLine("Session Date: $sessionDateIso ($sessionFormat)")
            appendLine("Blue Card / Scoutbook Plus Status: ${statusLabel.uppercase(Locale.US)}")
            appendLine()
            appendLine("Completed Today:")
            appendLine("• $doneClean")
            appendLine()
            appendLine("Remaining Requirements:")
            appendLine("• $remClean")
            appendLine()
            appendLine("Next Steps:")
            appendLine("• $nextClean")
            appendLine()
            appendLine("Yours in Scouting,")
            append("$counselorName · Merit Badge Counselor, Hawk Mountain Council #528 (Frontier District)")
        }
    }

    fun parseHistory(raw: String?): List<PostSessionBlueCardLog> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 9 || p[3].isBlank()) return@mapNotNull null
            PostSessionBlueCardLog(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                dateIso = p[1],
                badgeId = p[2],
                badgeName = p[3],
                scoutFirstName = p[4],
                troopLabel = p[5],
                statusLabel = p[6],
                completedReqsSummary = p[7],
                remainingReqsSummary = p[8],
            )
        }
    }

    fun encodeHistory(items: List<PostSessionBlueCardLog>): String =
        items.take(25).joinToString(";;") { l ->
            listOf(
                cleanV54Token(l.id),
                cleanV54Token(l.dateIso),
                cleanV54Token(l.badgeId),
                cleanV54Token(l.badgeName),
                cleanV54Token(l.scoutFirstName),
                cleanV54Token(l.troopLabel),
                cleanV54Token(l.statusLabel),
                cleanV54Token(l.completedReqsSummary),
                cleanV54Token(l.remainingReqsSummary),
            ).joinToString("|")
        }
}

// ============================================================================
// 6. FAMILY -> MOM & DANNY: MOM APPOINTMENT RIDE TRACKER & "TELL DANNY" QUEUE
// ============================================================================

data class MomAppointmentRide(
    val id: String,
    val dateIso: String,
    val timeLabel: String,
    val title: String,
    val location: String,
    val driverAssigned: String, // Chad | Alyssa | Shared
    val pickupBufferMin: Int,
    val completed: Boolean,
)

data class TellDannyTopic(
    val id: String,
    val addedDateIso: String,
    val category: String, // Kids & Sports | Scouting | Family | Philly Sports
    val topicText: String,
    val discussed: Boolean,
)

object MomRideAndTellDannyEngine {
    const val SETTINGS_KEY_MOM_RIDES = "v54MomAppointments"
    const val SETTINGS_KEY_DANNY_QUEUE = "v54TellDannyQueue"

    val DRIVER_OPTIONS = listOf("Chad", "Alyssa", "Shared")
    val DANNY_CATEGORIES = listOf("Kids & Sports", "Scouting", "Family", "Philly Sports")

    fun parseMomRides(raw: String?): List<MomAppointmentRide> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 8 || p[3].isBlank()) return@mapNotNull null
            MomAppointmentRide(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                dateIso = p[1],
                timeLabel = p[2],
                title = p[3],
                location = p[4],
                driverAssigned = p[5].ifBlank { "Chad" },
                pickupBufferMin = p[6].toIntOrNull() ?: 20,
                completed = p[7] == "1",
            )
        }.sortedWith(compareBy<MomAppointmentRide> { it.completed }.thenBy { it.dateIso })
    }

    fun encodeMomRides(items: List<MomAppointmentRide>): String =
        items.joinToString(";;") { m ->
            listOf(
                cleanV54Token(m.id),
                cleanV54Token(m.dateIso),
                cleanV54Token(m.timeLabel),
                cleanV54Token(m.title),
                cleanV54Token(m.location),
                cleanV54Token(m.driverAssigned),
                m.pickupBufferMin.toString(),
                if (m.completed) "1" else "0",
            ).joinToString("|")
        }

    fun parseDannyQueue(raw: String?): List<TellDannyTopic> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 5 || p[3].isBlank()) return@mapNotNull null
            TellDannyTopic(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                addedDateIso = p[1],
                category = p[2].ifBlank { "Family" },
                topicText = p[3],
                discussed = p[4] == "1",
            )
        }
    }

    fun encodeDannyQueue(items: List<TellDannyTopic>): String =
        items.joinToString(";;") { t ->
            listOf(
                cleanV54Token(t.id),
                cleanV54Token(t.addedDateIso),
                cleanV54Token(t.category),
                cleanV54Token(t.topicText),
                if (t.discussed) "1" else "0",
            ).joinToString("|")
        }
}

// ============================================================================
// 7. PIXEL WATCH 4 & PHONE: WRIST VOICE AUTO-ROUTER & WALK-TO-KIA BEARING RING
// ============================================================================

enum class WristAutoRouteBucket(val label: String, val badge: String) {
    GROCERY("Shared Grocery Board", "Grocery"),
    TELL_DANNY("Tell Danny (SC) Queue", "Danny"),
    MOM_SUPPORT("Mom (Donna) Support", "Mom"),
    CLINIC_WORK("Clinic Work Note", "Work"),
    SCOUTING("Scouting Note", "Scouting"),
    ANCHOR_WIN("Evening Anchor Win", "Journal"),
}

data class KiaWalkVector(
    val distanceMeters: Double,
    val distanceYards: Int,
    val distanceFeet: Int,
    val bearingDegrees: Double,
    val cardinal8: String,
    val proximityProgress: Float, // 0f..1f where 1f = right at the Kia (<10m)
)

object WristAutoRouterAndKiaBearingMath {

    fun classifyTranscript(rawTranscript: String): Pair<WristAutoRouteBucket, String> {
        val text = rawTranscript.trim()
        val low = text.lowercase(Locale.US)
        return when {
            low.startsWith("grocery ") || low.startsWith("groceries ") ||
                low.startsWith("buy ") || low.contains("grocery list") ||
                low.contains("redner") || low.contains("giant ") || low.contains("weis ") -> {
                val cleaned = text
                    .replace(Regex("^(?i)(?:(?:grocery|groceries|add to grocery list|buy)\\s*:?\\s*)+"), "")
                    .trim()
                    .ifBlank { text }
                WristAutoRouteBucket.GROCERY to cleaned
            }
            low.contains("tell danny") || low.startsWith("danny ") || low.contains("brother danny") -> {
                val cleaned = text
                    .replace(Regex("^(?i)(?:(?:tell danny|danny)\\s*:?\\s*)+"), "")
                    .trim()
                    .ifBlank { text }
                WristAutoRouteBucket.TELL_DANNY to cleaned
            }
            low.startsWith("mom ") || low.startsWith("donna ") || low.contains("for mom") || low.contains("mom's ") -> {
                WristAutoRouteBucket.MOM_SUPPORT to text
            }
            low.contains("merit badge") || low.contains("roundtable") || low.contains("troop") ||
                low.contains("pack ") || low.contains("eagle") || low.contains("blue card") || low.contains("scout") -> {
                WristAutoRouteBucket.SCOUTING to text
            }
            low.contains("biopsy") || low.contains("glove") || low.contains("clinic") ||
                low.contains("door code") || low.contains("rooming") || low.contains("tray") || low.contains("provider") -> {
                WristAutoRouteBucket.CLINIC_WORK to text
            }
            else -> {
                WristAutoRouteBucket.ANCHOR_WIN to text
            }
        }
    }

    fun computeWalkToKia(
        currentLat: Double,
        currentLon: Double,
        parkedLat: Double,
        parkedLon: Double,
    ): KiaWalkVector {
        val earthRadiusM = 6_371_000.0
        val dLat = Math.toRadians(parkedLat - currentLat)
        val dLon = Math.toRadians(parkedLon - currentLon)
        val lat1 = Math.toRadians(currentLat)
        val lat2 = Math.toRadians(parkedLat)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))
        val meters = (earthRadiusM * c).coerceAtLeast(0.0)
        val yards = (meters * 1.09361).roundToInt()
        val feet = (meters * 3.28084).roundToInt()

        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val bearing = ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0)

        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((bearing + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)

        // 500m (~545 yd) -> 0.12f ring, 10m -> 1.0f full ring
        val progress = (1.0 - ((meters - 10.0).coerceAtLeast(0.0) / 490.0)).toFloat().coerceIn(0.12f, 1.0f)

        return KiaWalkVector(
            distanceMeters = meters,
            distanceYards = yards,
            distanceFeet = feet,
            bearingDegrees = bearing,
            cardinal8 = dirs[idx],
            proximityProgress = progress,
        )
    }
}
