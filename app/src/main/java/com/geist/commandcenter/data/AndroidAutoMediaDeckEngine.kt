package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure-Kotlin 4-Tab Browse Tree & Command Deck Engine for `GeistCarMediaBrowserService`
 * (`androidx.media.MediaBrowserServiceCompat`, `<uses name="media" />`).
 *
 * Upgraded in Season 2 Wave 2 (v6.4.0):
 *  - `TAB_CLINICS` now exposes browsable sub-folders covering ALL 51 Dermatology Partners
 *    clinics (`Next 7-Day Rotation`, `Berks Home-Rule Offices (5)`, `PA Reimbursable Travel
 *    Offices (35)`, `Delaware & Maryland Float Offices (11)`, and `1-Tap Inter-Office
 *    Split-Shift Hops @ 100% $0.76/mi`), plus Turnpike vs. Toll-Free cues & School Half-Day alerts!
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
            title = "51 Clinics & Hops",
            subtitle = "7-day rotation, all 51 PA/DE/MD clinics & 1-tap $0.76/mi clinic hops",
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
            subtitle = "Dual-Kia garage, School Half-Day alerts & Alyssa Fridge Pinboard",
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
        phillyTeams: List<PhillyTeamEntity> = emptyList(),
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
        val anchorClinicId = activeEntry?.clinicId ?: todayShift?.clinicId
        val todayLd = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val bufferProfile = WeekdayCorridorBufferTunerEngine.parseProfile(
            settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY]
        )
        val catalog = AndroidAutoClinic51AndHopBrowserEngine.buildCatalog(
            clinics = clinics,
            activeOrTodayClinicId = anchorClinicId,
            ratePerMile = rate,
        )

        return when (tabId) {
            TAB_TODAY -> {
                val items = ArrayList<CarMediaDeckItem>()
                val nowHhMm = java.time.LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                val effectiveDeckMode = AndroidAutoMirrorV2Engine.resolveEffectiveDeckMode(
                    todayIso = todayIso,
                    shifts = shifts,
                    timeEntries = timeEntries,
                    settings = settings,
                )

                // v8.0.0 Android Auto Mirror 2.0: On off-clinic days, promote Family, Kids' Fields & Scouting #528 first!
                if (effectiveDeckMode == "OFF_DAY_FAMILY") {
                    items += AndroidAutoMirrorV2Engine.buildOffDayFamilyCarHeroRow(settings = settings)
                    items += CarMediaDeckItem(
                        mediaId = AndroidAutoWaves6To9Engine.FOLDER_EVENING_PICKUP,
                        title = "🥎⚾ Kids' Carpool & Practice Fields",
                        subtitle = "1-tap Google Maps navigation to Aubree & Chase fields & Mom Donna stops",
                        isBrowsable = true,
                    )
                    items += CarMediaDeckItem(
                        mediaId = AndroidAutoWaves6To9Engine.FOLDER_SCOUT_SITES_528,
                        title = "🏕️ Hawk Mountain #528 & HMSR Camp Sites",
                        subtitle = "Council Service Center, HMSR Summit Station & Frontier Roundtable sites",
                        isBrowsable = true,
                    )
                }

                val crisp12SecScript = CrispMorningCarBriefingEngine.buildTwelveSecondReadout(
                    todayIso = todayIso,
                    hour24 = java.time.LocalTime.now().hour,
                    clinics = clinics,
                    shifts = shifts,
                    timeEntries = timeEntries,
                    councilEvents = councilEvents,
                    settings = settings,
                )
                items += CarMediaDeckItem(
                    mediaId = CMD_SPEAK_TODAY,
                    title = "▶ ${snap.primaryDestinationTitle}",
                    subtitle = "${snap.primarySubtitle} · 12-sec spoken summary",
                    isBrowsable = false,
                    spokenScript = crisp12SecScript,
                )

                // v8.0.0 Android Auto Mirror 2.0: Hands-Free End-of-Week Commute Recap
                items += AndroidAutoMirrorV2Engine.buildEndOfWeekCommuteRecapCarRow(
                    todayIso = todayIso,
                    shifts = shifts,
                    timeEntries = timeEntries,
                    vehicles = vehicles,
                    settings = settings,
                    nowEpochMs = nowEpochMs,
                )

                // Wave 9: Morning Weather-Adjusted Leave-By Countdown
                items += AndroidAutoWaves6To9Engine.buildMorningWeatherLeaveByRow(
                    todayIso = todayIso,
                    nowTime24 = nowHhMm,
                    clinics = clinics,
                    shifts = shifts,
                    settings = settings,
                )

                val openVoiceCount = AndroidAutoVoiceCaptureAndAudioDeckEngine
                    .parseNotes(settings[AndroidAutoVoiceCaptureAndAudioDeckEngine.SETTINGS_KEY])
                    .count { !it.promoted }
                items += CarMediaDeckItem(
                    mediaId = AndroidAutoVoiceCaptureAndAudioDeckEngine.FOLDER_AUDIO_CHANNELS,
                    title = "🔊 4-Channel Audio Studio & Voice Inbox ($openVoiceCount)",
                    subtitle = "Morning Out-the-Door, Drive-Home & Mom Errands, Frontier #528 & Kia Specs",
                    isBrowsable = true,
                )

                // Turnpike vs Toll-Free advisory row when scheduled at a travel clinic today
                if (todayShift != null) {
                    clinicMap[todayShift.clinicId]?.let { todayClinic ->
                        if (CommuteMath.isClinicReimbursable(todayClinic.id)) {
                            val tpk = TurnpikeVsTollFreeComparatorEngine.compareClinic(
                                clinic = todayClinic,
                                mileageRateUsd = rate,
                                deductionMiles = deduct,
                            )
                            if (tpk.ezPassRoundTripTollUsd > 0.0) {
                                items += CarMediaDeckItem(
                                    mediaId = "cmd:speak_turnpike",
                                    title = "🛣️ ${if (tpk.recommendsTurnpike) "Turnpike Recommended" else "Toll-Free Route Recommended"}",
                                    subtitle = tpk.verdictHeadline,
                                    isBrowsable = false,
                                    spokenScript = tpk.verdictHeadline,
                                )
                            }
                        }
                    }
                }

                items += AndroidAutoParkedArrivalHandoffEngine.buildCarDeckRow(
                    todayIso = todayIso,
                    clinics = clinics,
                    shifts = shifts,
                    timeEntries = timeEntries,
                    settings = settings,
                )

                items += AndroidAutoMirrorV1Engine.buildHeadingHomeCarRow(
                    todayIso = todayIso,
                    clinics = clinics,
                    shifts = shifts,
                    timeEntries = timeEntries,
                    settings = settings,
                )

                // Wave 7: 1-Tap "Running 10 Min Late from Clinic" Audio Confirmation & Co-Captain Flag
                items += AndroidAutoWaves6To9Engine.buildRunning10LateCarRow(
                    todayIso = todayIso,
                    clinics = clinics,
                    shifts = shifts,
                    timeEntries = timeEntries,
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
                    mediaId = AndroidAutoClinic51AndHopBrowserEngine.FOLDER_CLINIC_HOPS,
                    title = "🔁 Inter-Office Clinic Hops (100% @ ${CommuteMath.formatUsd(rate)}/mi)",
                    subtitle = "${catalog.interOfficeHopPresets.size} split-shift clinic pairs · Stamp & route in 1 tap",
                    isBrowsable = true,
                )
                items
            }

            // Phase 2: All 51 Dermatology Partners Clinics & Inter-Office Hop Car Browser
            TAB_CLINICS -> listOf(
                CarMediaDeckItem(
                    mediaId = AndroidAutoClinic51AndHopBrowserEngine.FOLDER_7DAY,
                    title = "📅 Next 7-Day Clinic Rotation",
                    subtitle = "Upcoming shifts, weekday Leave-By buffers & Off-Day Kia rhythm",
                    isBrowsable = true,
                ),
                CarMediaDeckItem(
                    mediaId = AndroidAutoClinic51AndHopBrowserEngine.FOLDER_CLINIC_HOPS,
                    title = "🔁 Inter-Office Split-Shift Hops (100% ${CommuteMath.formatUsd(rate)}/mi)",
                    subtitle = "Logs full clinic-to-clinic miles (no -6.9 mi deduction) + opens Maps",
                    isBrowsable = true,
                ),
                CarMediaDeckItem(
                    mediaId = AndroidAutoClinic51AndHopBrowserEngine.FOLDER_PA_HOME,
                    title = "🏠 Berks Home-Rule Offices (${catalog.berksHomeRuleClinics.size})",
                    subtitle = "Douglassville, Exeter, Pottstown, Wyomissing & West Lawn",
                    isBrowsable = true,
                ),
                CarMediaDeckItem(
                    mediaId = AndroidAutoClinic51AndHopBrowserEngine.FOLDER_PA_TRAVEL,
                    title = "🛣️ PA Reimbursable Travel Clinics (${catalog.paReimbursableClinics.size})",
                    subtitle = "All PA travel offices sorted by distance from 19508 w/ live $0.76/mi payout",
                    isBrowsable = true,
                ),
                CarMediaDeckItem(
                    mediaId = AndroidAutoClinic51AndHopBrowserEngine.FOLDER_DE_MD,
                    title = "🌎 Delaware & Maryland Float Clinics (${catalog.deMdFloatClinics.size})",
                    subtitle = "All DE & MD float offices w/ round-trip miles & $0.76/mi payout",
                    isBrowsable = true,
                ),
            )

            AndroidAutoClinic51AndHopBrowserEngine.FOLDER_7DAY -> {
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
                items
            }

            AndroidAutoClinic51AndHopBrowserEngine.FOLDER_PA_HOME ->
                catalog.berksHomeRuleClinics.map { c -> formatClinicDeckRow(c, deduct, rate) }

            AndroidAutoClinic51AndHopBrowserEngine.FOLDER_PA_TRAVEL ->
                catalog.paReimbursableClinics.map { c -> formatClinicDeckRow(c, deduct, rate) }

            AndroidAutoClinic51AndHopBrowserEngine.FOLDER_DE_MD ->
                catalog.deMdFloatClinics.map { c -> formatClinicDeckRow(c, deduct, rate) }

            AndroidAutoClinic51AndHopBrowserEngine.FOLDER_CLINIC_HOPS ->
                catalog.interOfficeHopPresets.map { hop ->
                    CarMediaDeckItem(
                        mediaId = hop.mediaId,
                        title = "🔁 ${hop.fromClinicName.substringBefore(" (")} → ${hop.toClinicName.substringBefore(" (")}",
                        subtitle = "${String.format(Locale.US, "%.1f", hop.transferMiles)} mi · +${CommuteMath.formatUsd(hop.reimbursementUsd)} (100% @ ${CommuteMath.formatUsd(rate)}/mi) · Tap to Stamp & Route",
                        isBrowsable = false,
                        navigationQuery = hop.toAddress,
                        spokenScript = "Stamped inter-office hop from ${hop.fromClinicName} to ${hop.toClinicName}, ${hop.transferMiles} miles for ${CommuteMath.formatUsd(hop.reimbursementUsd)} reimbursement. Opening route.",
                    )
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

                // Frontier 60-Day Charter Early-Warning summary row
                val radarUnits = FrontierSixtyDayCharterRadarEngine.evaluateUnits(
                    FrontierSixtyDayCharterRadarEngine.parseUnits(settings[FrontierSixtyDayCharterRadarEngine.SETTINGS_KEY]),
                    todayLd,
                )
                val flaggedCount = radarUnits.count { it.urgencyTier != "CLEAR" }
                items += CarMediaDeckItem(
                    mediaId = "scout:charter_radar",
                    title = "🛡️ Frontier 60-Day Charter Radar ($flaggedCount Active)",
                    subtitle = radarUnits.firstOrNull()?.let { "${it.unit.unitName}: ${it.urgencyBadge}" } ?: "All Frontier units current",
                    isBrowsable = false,
                    spokenScript = "Frontier District 60 day charter radar has $flaggedCount units inside the 60 day window.",
                )

                // Wave 8: Hawk Mountain Council #528 / HMSR Camp & Troop Site Quick-Nav Drawer
                items += CarMediaDeckItem(
                    mediaId = AndroidAutoWaves6To9Engine.FOLDER_SCOUT_SITES_528,
                    title = "🏕️ Hawk Mountain #528 / HMSR & Troop Quick-Nav",
                    subtitle = "1-tap Maps to HMSR Camp, Council #528 HQ, Lodge #5 & Troop 595",
                    isBrowsable = true,
                )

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
                // Waves 11–14: Dinner & Missing Groceries, Berks Grocery Detours, Saturday Cooler Check & Takeout Readback
                items += AndroidAutoWaves11To14Engine.buildDinnerAndMissingGroceriesCarRow(settings)
                items += CarMediaDeckItem(
                    mediaId = AndroidAutoWaves11To14Engine.FOLDER_BERKS_GROCERY_DETOURS,
                    title = "🛒 Nearest Berks Grocery Detours (+2m to +5m)",
                    subtitle = "Redner's Douglassville, Giant Exeter, Weis & Walmart w/ 1-tap Maps",
                    isBrowsable = true,
                )
                items += AndroidAutoWaves11To14Engine.buildTournamentCoolerCarRow(settings)
                items += AndroidAutoWaves11To14Engine.buildTakeoutPickupWindowCarRow(settings)

                // Wave 6: Evening Kids' Pickup & Practice Field Quick-Nav Drawer
                val carpoolCount = FamilyCarpoolMatrixEngine
                    .parseSlots(settings[FamilyCarpoolMatrixEngine.SETTINGS_KEY])
                    .size
                items += CarMediaDeckItem(
                    mediaId = AndroidAutoWaves6To9Engine.FOLDER_EVENING_PICKUP,
                    title = "⚾🎺 Evening Kids' Pickup & Practice Fields ($carpoolCount)",
                    subtitle = "Softball, Marching Band, Baseball, BICYFL & Troop 595 Who-Drives-Who + Route",
                    isBrowsable = true,
                )

                // Upcoming School Half-Day / Closure warning row at top of Kia & Family tab!
                val schoolUpcoming = SchoolHalfDayAndClosureEngine.upcomingWithinDays(
                    alerts = SchoolHalfDayAndClosureEngine.parseAlerts(settings[SchoolHalfDayAndClosureEngine.SETTINGS_KEY]),
                    todayIso = todayIso,
                    horizonDays = 14L,
                )
                if (schoolUpcoming.isNotEmpty()) {
                    val nxt = schoolUpcoming.first()
                    items += CarMediaDeckItem(
                        mediaId = "family:school_alert",
                        title = "🎒 School Alert (${nxt.dateIso}): ${nxt.alertType}",
                        subtitle = "${nxt.dismissalOrStartNote} · Pickup: ${nxt.pickupOwner}",
                        isBrowsable = false,
                        spokenScript = "Upcoming school schedule alert on ${nxt.dateIso}: ${nxt.alertType}, ${nxt.dismissalOrStartNote}. Pickup owner is ${nxt.pickupOwner}.",
                    )
                }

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
                val donnaOpen = DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
                    todayIso = todayIso,
                    errands = DonnaErrandAndShiftBundlerEngine.parseErrands(settings[DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY])
                        .filter { !it.completed },
                    shifts = shifts,
                    clinics = clinics,
                )
                if (donnaOpen.isNotEmpty()) {
                    val topDonna = donnaOpen.first()
                    items += CarMediaDeckItem(
                        mediaId = "family:donna_errand",
                        title = "💐 Mom (Donna): ${topDonna.errand.title}",
                        subtitle = "${topDonna.recommendedShiftDateIso} (${topDonna.recommendedClinicName}) · ~${topDonna.estimatedPassBy12h} @ ${topDonna.errand.stopLocation}",
                        isBrowsable = false,
                        navigationQuery = topDonna.errand.stopLocation,
                        spokenScript = "Mom Donna corridor bundle: ${topDonna.errand.title} at ${topDonna.errand.stopLocation}, best zero detour shift is ${topDonna.recommendedShiftDateIso} after ${topDonna.recommendedClinicName} around ${topDonna.estimatedPassBy12h}.",
                    )
                }

                items += CarMediaDeckItem(
                    mediaId = "family:pins",
                    title = "📌 Alyssa Co-Captain Fridge Pins",
                    subtitle = "1) ${fridge.pin1} · 2) ${fridge.pin2}",
                    isBrowsable = false,
                    spokenScript = "Top family fridge pins: First, ${fridge.pin1}. Second, ${fridge.pin2}. Third, ${fridge.pin3}.",
                )
                items += AndroidAutoMirrorV1Engine.buildWeekendGameplanCarRow(settings)
                items
            }

            AndroidAutoWaves11To14Engine.FOLDER_BERKS_GROCERY_DETOURS ->
                AndroidAutoWaves11To14Engine.buildBerksGroceryDetourDrawerItems(settings)

            AndroidAutoWaves6To9Engine.FOLDER_EVENING_PICKUP ->
                AndroidAutoWaves6To9Engine.buildEveningPickupDrawerItems(settings)

            AndroidAutoWaves6To9Engine.FOLDER_SCOUT_SITES_528 ->
                AndroidAutoWaves6To9Engine.buildHawkMountain528QuickNavSites()

            AndroidAutoVoiceCaptureAndAudioDeckEngine.FOLDER_AUDIO_CHANNELS -> {
                AndroidAutoVoiceCaptureAndAudioDeckEngine.buildFourAudioChannels(
                    todayIso = todayIso,
                    clinics = clinics,
                    shifts = shifts,
                    timeEntries = timeEntries,
                    vehicles = vehicles,
                    councilEvents = councilEvents,
                    phillyTeams = phillyTeams,
                    settings = settings,
                ).map { ch ->
                    CarMediaDeckItem(
                        mediaId = ch.mediaId,
                        title = ch.channelTitle,
                        subtitle = ch.subtitle,
                        isBrowsable = false,
                        spokenScript = ch.spokenScript,
                    )
                }
            }

            else -> emptyList()
        }
    }

    private fun formatClinicDeckRow(
        c: ClinicEntity,
        deduct: Double,
        rate: Double,
    ): CarMediaDeckItem {
        val rt = c.oneWayMiles * 2.0
        val reimb = CommuteMath.reimbursementDollars(rt, deduct, rate, c.id)
        val reimbTag = if (CommuteMath.isClinicReimbursable(c.id)) {
            "Reimb ${CommuteMath.formatUsd(reimb)}"
        } else {
            "Home Rule ($0 reimb · ${String.format(Locale.US, "%.1f", rt)} car mi)"
        }
        return CarMediaDeckItem(
            mediaId = "clinic:${c.id}",
            title = "🏥 [${c.state}] ${c.name}",
            subtitle = "${String.format(Locale.US, "%.1f", c.oneWayMiles)} mi (~${c.estDriveMinutes}m) · $reimbTag · Tap to Route",
            isBrowsable = false,
            navigationQuery = c.address.ifBlank { "Dermatology Partners ${c.name}" },
            spokenScript = "Routing to Dermatology Partners ${c.name}, ${c.estDriveMinutes} minutes via ${c.routeNote}. $reimbTag.",
        )
    }
}
