package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure-Kotlin 4-Tab Browse Tree & Command Deck Engine for `GeistCarMediaBrowserService`
 * (`androidx.media.MediaBrowserServiceCompat`, `<uses name="media" />`).
 *
 * Why MediaBrowserServiceCompat:
 * Google Play Services' `CarProjectionValidator` in Android Auto 17/18 blocks sideloaded
 * `<uses name="template" />` (`CarAppService`) apps from appearing in `Customize launcher`
 * unless installed from Google Play, whereas `<uses name="media" />` (`MediaBrowserServiceCompat`)
 * is officially enumerated on real vehicle head units (including the 2023 Kia Soul 10.25" display
 * and Coolwalk split-screen card right next to Google Maps) when `Unknown sources` is enabled.
 */
data class CarMediaDeckItem(
    val mediaId: String,
    val title: String,
    val subtitle: String,
    val isBrowsable: Boolean,
    val spokenScript: String = "",
    val navigationQuery: String = "",
)

object AndroidAutoMediaDeckEngine {
    const val ROOT_ID = "__GEIST_AUTO_ROOT__"
    const val TAB_TODAY = "tab_today"
    const val TAB_CLINICS = "tab_clinics"
    const val TAB_SCOUTING = "tab_scouting"
    const val TAB_KIA = "tab_kia"

    const val CMD_SPEAK_TODAY = "cmd:speak_today"
    const val CMD_TOGGLE_CLOCK = "cmd:toggle_clock"
    const val CMD_TOGGLE_BREAK = "cmd:toggle_break"
    const val CMD_STAMP_CLINIC_HOP = "cmd:stamp_clinic_hop"
    const val CMD_ROUTE_PRIMARY = "cmd:route_primary"

    const val CUSTOM_ACTION_TOGGLE_CLOCK = "com.geist.commandcenter.car.ACTION_TOGGLE_CLOCK"
    const val CUSTOM_ACTION_ROUTE_PRIMARY = "com.geist.commandcenter.car.ACTION_ROUTE_PRIMARY"

    fun rootTabs(): List<CarMediaDeckItem> = listOf(
        CarMediaDeckItem(
            mediaId = TAB_TODAY,
            title = "Today & Clock",
            subtitle = "Morning briefing, Leave-By buffer, Clock In/Out & Route",
            isBrowsable = true,
        ),
        CarMediaDeckItem(
            mediaId = TAB_CLINICS,
            title = "7-Day & Clinics",
            subtitle = "Upcoming 7-day rotation & 51 Dermatology Partners offices",
            isBrowsable = true,
        ),
        CarMediaDeckItem(
            mediaId = TAB_SCOUTING,
            title = "Scouting #528",
            subtitle = "Strict Frontier District & Hawk Mountain Council #528 purview",
            isBrowsable = true,
        ),
        CarMediaDeckItem(
            mediaId = TAB_KIA,
            title = "Kia & Family",
            subtitle = "2023/2016 Kia Soul garage & Alyssa Co-Captain Fridge Pinboard",
            isBrowsable = true,
        ),
    )

    fun buildTabItems(
        tabId: String,
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        councilEvents: List<CouncilEventEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<CarMediaDeckItem> {
        val snap = AndroidAutoHeadUnitMirrorEngine.buildHeadUnitSnapshot(
            todayIso = todayIso,
            clinics = clinics,
            shifts = shifts,
            timeEntries = timeEntries,
            vehicles = vehicles,
            councilEvents = councilEvents,
            settings = settings,
        )
        val clinicMap = clinics.associateBy { it.id }
        val activeEntry = timeEntries.firstOrNull { it.isActive }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val todayLd = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val bufferProfile = WeekdayCorridorBufferTunerEngine.parseProfile(
            settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]
        )

        return when (tabId) {
            TAB_TODAY -> {
                val items = ArrayList<CarMediaDeckItem>()
                items += CarMediaDeckItem(
                    mediaId = CMD_SPEAK_TODAY,
                    title = "▶ ${snap.primaryDestinationTitle}",
                    subtitle = "${snap.primarySubtitle} · Tap to hear over Kia speakers",
                    isBrowsable = false,
                    spokenScript = "${snap.primaryDestinationTitle}. ${snap.primarySubtitle}. ${snap.clockStatusLine}. ${snap.purviewNextLine}.",
                )

                if (activeEntry != null) {
                    val cName = clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                    val dur = TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(activeEntry, nowEpochMs))
                    items += CarMediaDeckItem(
                        mediaId = CMD_TOGGLE_CLOCK,
                        title = "● Clock Out Now ($cName · $dur)",
                        subtitle = "Active since ${CommuteMath.formatTime12h(activeEntry.clockInTime)} · Tap to punch out & sync Watch",
                        isBrowsable = false,
                    )
                    items += CarMediaDeckItem(
                        mediaId = CMD_TOGGLE_BREAK,
                        title = if (activeEntry.isOnBreak) "▶ End Lunch Break ($cName)" else "⏸ Start 30-Min Lunch Break",
                        subtitle = "Accumulated break today: ${activeEntry.breakMinutes}m · Tap to toggle",
                        isBrowsable = false,
                    )
                } else {
                    val targetId = todayShift?.clinicId ?: "exeter"
                    val targetName = clinicMap[targetId]?.name ?: targetId
                    val monday = TimeClockMath.mondayOfWeek(todayLd)
                    val sunday = monday.plusDays(6)
                    val weekSec = timeEntries
                        .filter { e ->
                            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                            !d.isBefore(monday) && !d.isAfter(sunday)
                        }
                        .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
                    val weekHrs = TimeClockMath.decimalHours(weekSec)
                    items += CarMediaDeckItem(
                        mediaId = CMD_TOGGLE_CLOCK,
                        title = "○ Clock In @ $targetName",
                        subtitle = String.format(Locale.US, "Off Clock · %.1f / 40.0 hrs this week · Tap to punch in", weekHrs),
                        isBrowsable = false,
                    )
                }

                items += CarMediaDeckItem(
                    mediaId = CMD_ROUTE_PRIMARY,
                    title = "📍 Route in Google Maps (${snap.navigationQuery.take(32)})",
                    subtitle = "Hands destination directly to Google Maps turn-by-turn",
                    isBrowsable = false,
                    navigationQuery = snap.navigationQuery,
                    spokenScript = "Opening Google Maps route to ${snap.navigationQuery}.",
                )

                items += CarMediaDeckItem(
                    mediaId = CMD_STAMP_CLINIC_HOP,
                    title = "+ Log Inter-Office Clinic Hop (100% @ ${CommuteMath.formatUsd(rate)}/mi)",
                    subtitle = "Stamps a 12.0 mi same-day clinic-to-clinic transfer (zero -6.9 mi deduction)",
                    isBrowsable = false,
                )
                items
            }

            TAB_CLINICS -> {
                val items = ArrayList<CarMediaDeckItem>()
                val dayFmt = DateTimeFormatter.ofPattern("EEE MMM d", Locale.US)
                for (offset in 0L..6L) {
                    val d = todayLd.plusDays(offset)
                    val iso = d.toString()
                    val label = d.format(dayFmt)
                    val sh = shifts.firstOrNull { it.dateIso == iso }
                    val rule = WeeklyGuardrails.ruleFor(d.dayOfWeek)
                    if (sh != null) {
                        val c = clinicMap[sh.clinicId]
                        val cName = c?.name ?: sh.clinicId
                        val driveMin = c?.estDriveMinutes ?: 25
                        val tuned = WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
                            dateIso = iso,
                            startTime24 = sh.startTime,
                            estDriveMinutes = driveMin,
                            baseBufferMinutes = sh.bufferMinutes,
                            profile = bufferProfile,
                        )
                        val reimb = CommuteMath.reimbursementDollars(sh.roundTripMiles, deduct, rate, sh.clinicId)
                        val addr = c?.address?.ifBlank { "Dermatology Partners $cName" } ?: "Dermatology Partners $cName"
                        val tuned12 = CommuteMath.formatTime12h(tuned.tunedLeaveBy24)
                        items += CarMediaDeckItem(
                            mediaId = "shift:$iso",
                            title = "$label · $cName",
                            subtitle = "Leave 19508 by $tuned12 (+${tuned.weekdayExtraMinutes}m) · ${CommuteMath.formatTime12h(sh.startTime)}–${CommuteMath.formatTime12h(sh.endTime)} · Reimb ${CommuteMath.formatUsd(reimb)}",
                            isBrowsable = false,
                            navigationQuery = addr,
                            spokenScript = "$label clinic is $cName. Leave 19508 by $tuned12, drive time about $driveMin minutes. Reimbursement estimate ${CommuteMath.formatUsd(reimb)}.",
                        )
                    } else {
                        items += CarMediaDeckItem(
                            mediaId = "offday:$iso",
                            title = "$label · Off-Day Kia Mode",
                            subtitle = "${rule.label} · Birdsboro 19508",
                            isBrowsable = false,
                            spokenScript = "$label is an off-clinic day. Weekly Scouting rhythm: ${rule.label}.",
                        )
                    }
                }

                // Include key Dermatology Partners offices sorted by distance from 19508
                clinics.sortedBy { it.oneWayMiles }.take(18).forEach { c ->
                    val rt = c.oneWayMiles * 2.0
                    val reimb = CommuteMath.reimbursementDollars(rt, deduct, rate, c.id)
                    val reimbTag = if (CommuteMath.isClinicReimbursable(c.id)) {
                        "Reimb ${CommuteMath.formatUsd(reimb)}"
                    } else {
                        "Local Home Rule ($0 reimb · ${String.format(Locale.US, "%.1f", rt)} car mi)"
                    }
                    items += CarMediaDeckItem(
                        mediaId = "clinic:${c.id}",
                        title = "🏥 ${c.name}",
                        subtitle = "${String.format(Locale.US, "%.1f", c.oneWayMiles)} mi (~${c.estDriveMinutes}m) · $reimbTag · Tap to Route",
                        isBrowsable = false,
                        navigationQuery = c.address.ifBlank { "Dermatology Partners ${c.name}" },
                        spokenScript = "Routing to Dermatology Partners ${c.name}, ${c.estDriveMinutes} minutes via ${c.routeNote}. $reimbTag.",
                    )
                }
                items
            }

            TAB_SCOUTING -> {
                val items = ArrayList<CarMediaDeckItem>()
                val purviewEvents = councilEvents
                    .filter { it.dateIso >= todayIso && CalendarPurviewFilter.isCouncilEventInPurview(it) }
                    .sortedBy { it.dateIso }

                if (purviewEvents.isEmpty()) {
                    items += CarMediaDeckItem(
                        mediaId = "scout:clear",
                        title = "Frontier District & Hawk Mountain #528 Clear",
                        subtitle = "Strict purview active (outside districts hidden) · Kittatinny Lodge #5",
                        isBrowsable = false,
                        spokenScript = "Your Frontier District and Hawk Mountain Council 528 purview schedule is clear. Outside districts are filtered out.",
                    )
                } else {
                    purviewEvents.take(10).forEach { ev ->
                        items += CarMediaDeckItem(
                            mediaId = "scout:${ev.id}",
                            title = "[${ev.district.ifBlank { "Frontier" }}] ${ev.title}",
                            subtitle = "${ev.dateIso} ${ev.time} · ${ev.location.ifBlank { "Hawk Mountain #528" }}",
                            isBrowsable = false,
                            navigationQuery = ev.location,
                            spokenScript = "${ev.title} on ${ev.dateIso} at ${ev.time.ifBlank { "scheduled time" }}, location ${ev.location.ifBlank { "Hawk Mountain Council" }}.",
                        )
                    }
                }

                // Off-day Scouting & Youth destinations quick routes
                OffDayKiaDestinationsEngine.mergedDestinations(
                    customStopsRaw = settings[OffDayKiaDestinationsEngine.SETTINGS_KEY_CUSTOM_STOPS],
                    awayFieldsRaw = settings[AwayGameFieldDirectoryEngine.SETTINGS_KEY],
                ).take(6).forEach { stop ->
                    items += CarMediaDeckItem(
                        mediaId = "stop:${stop.id}",
                        title = "🧭 ${stop.name}",
                        subtitle = "${stop.category} · ~${stop.roundTripMilesFrom19508} mi RT from 19508 · Tap to Route",
                        isBrowsable = false,
                        navigationQuery = stop.address.ifBlank { stop.name },
                        spokenScript = "Routing to ${stop.name}, about ${stop.roundTripMilesFrom19508} miles round trip from Birdsboro.",
                    )
                }
                items
            }

            TAB_KIA -> {
                val items = ArrayList<CarMediaDeckItem>()
                vehicles.forEach { v ->
                    val oilLeft = (v.oilIntervalMiles - (v.odometer - v.lastOilOdometer)).coerceAtLeast(0)
                    items += CarMediaDeckItem(
                        mediaId = "kia:${v.id}",
                        title = "🚗 ${v.name} (${String.format(Locale.US, "%,d", v.odometer)} mi)",
                        subtitle = "Oil: ${String.format(Locale.US, "%,d", oilLeft)} mi left · PA Insp: ${v.inspectionDue.ifBlank { "10/2027" }}",
                        isBrowsable = false,
                        spokenScript = "${v.name} is at ${v.odometer} miles with $oilLeft miles remaining until next oil change. Pennsylvania inspection due ${v.inspectionDue.ifBlank { "October 2027" }}.",
                    )
                }

                val fridge = FamilyFridgeCoCaptainPinboardEngine.parseState(
                    settings[FamilyFridgeCoCaptainPinboardEngine.SETTINGS_KEY]
                )
                items += CarMediaDeckItem(
                    mediaId = "family:kia_swap",
                    title = "🔑 Dual-Kia Assignment Today",
                    subtitle = "2023: ${fridge.kia2023Driver} · 2016: ${fridge.kia2016Driver}",
                    isBrowsable = false,
                    spokenScript = "Today's Kia assignment: 2023 Kia Soul with ${fridge.kia2023Driver}, 2016 Kia Soul with ${fridge.kia2016Driver}.",
                )
                items += CarMediaDeckItem(
                    mediaId = "family:dinner_pickup",
                    title = "🍽️ Dinner & Kids Pickup @ 19508",
                    subtitle = "${fridge.dinnerPlanNote} · ${fridge.kidsPickupOwner}",
                    isBrowsable = false,
                    spokenScript = "Tonight's dinner plan: ${fridge.dinnerPlanNote}. Pickup handoff: ${fridge.kidsPickupOwner}.",
                )
                items += CarMediaDeckItem(
                    mediaId = "family:pins",
                    title = "📌 Alyssa Co-Captain Fridge Pins",
                    subtitle = "1) ${fridge.pin1} · 2) ${fridge.pin2}",
                    isBrowsable = false,
                    spokenScript = "Top family fridge pins: First, ${fridge.pin1}. Second, ${fridge.pin2}. Third, ${fridge.pin3}.",
                )
                items
            }

            else -> emptyList()
        }
    }
}
