package com.geist.commandcenter.autopilot

import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CouncilEventEntity
import com.geist.commandcenter.data.FamilyItemEntity
import com.geist.commandcenter.data.GeistDao
import com.geist.commandcenter.data.MbSessionEntity
import com.geist.commandcenter.data.MeritBadgeEntity
import com.geist.commandcenter.data.SettingEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.network.GmailMessageSummary
import com.geist.commandcenter.network.UnifiedGoogleEvent
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

data class AutopilotRunSummary(
    val importedShifts: Int = 0,
    val importedMbSessions: Int = 0,
    val importedCouncilEvents: Int = 0,
    val importedFamilyItems: Int = 0,
    val mileageShiftsApplied: Int = 0,
    val mileageMilesAdded: Int = 0,
    val routinesCreated: Int = 0,
    val actions: List<String> = emptyList(),
) {
    val totalActions: Int
        get() = importedShifts + importedMbSessions + importedCouncilEvents + importedFamilyItems + mileageShiftsApplied + routinesCreated
}

object AutopilotEngine {

    private val CLINIC_CONTEXT_WORDS = listOf(
        "derm",
        "dermatology",
        "dp ",
        "dp-",
        "ccma",
        "clinic",
        "shift",
        "mohs",
        "office",
        "rotation",
        "work:",
        "work -",
    )

    private val MB_CONTEXT_WORDS = listOf(
        "merit badge",
        "mb counseling",
        "mb:",
        "mb -",
        "blue card",
        "counseling:",
        "scout counseling",
    )

    private val SCOUTING_COUNCIL_WORDS = listOf(
        "frontier",
        "roundtable",
        "unit commissioner",
        "commissioner",
        "hawk mountain",
        "camporee",
        "klondike",
        "court of honor",
        "oa ",
        "order of the arrow",
    )

    fun detectClinicForEvent(
        title: String,
        location: String,
        clinics: List<ClinicEntity>,
    ): ClinicEntity? {
        val combined = "$title $location".lowercase(Locale.US)
        val hasClinicContext = CLINIC_CONTEXT_WORDS.any { combined.contains(it) }
        for (clinic in clinics) {
            val baseCity = clinic.name.substringBefore("(").substringBefore("—").trim().lowercase(Locale.US)
            val streetToken = clinic.address.substringBefore(",").trim().lowercase(Locale.US)
            val addressMatch = streetToken.length >= 6 && location.lowercase(Locale.US).contains(streetToken)
            val cityMatch = baseCity.length >= 4 && combined.contains(baseCity)
            if (addressMatch || (hasClinicContext && cityMatch)) {
                return clinic
            }
        }
        return null
    }

    fun detectMeritBadgeForEvent(
        title: String,
        dateIso: String,
        badges: List<MeritBadgeEntity>,
    ): Pair<MeritBadgeEntity, String>? {
        val rule = runCatching { WeeklyGuardrails.ruleForDate(dateIso) }.getOrNull() ?: return null
        if (!rule.allowed) return null
        val lower = title.lowercase(Locale.US)
        val hasMbContext = MB_CONTEXT_WORDS.any { lower.contains(it) }
        if (!hasMbContext) return null

        val matchedBadge = badges.firstOrNull { lower.contains(it.name.lowercase(Locale.US)) }
            ?: badges.firstOrNull()
            ?: return null

        // Extract Scout name if formatted like "First Aid MB —Scout Name" or "MB with Scout Name"
        val scoutName = when {
            title.contains("—") -> title.substringAfter("—").substringBefore("(").trim()
            title.contains(" - ") -> title.substringAfterLast(" - ").substringBefore("(").trim()
            lower.contains(" with ") -> title.substringAfter(" with ", "").substringBefore("(").trim()
            else -> ""
        }.ifBlank { "Scout Session" }

        return matchedBadge to scoutName
    }

    fun detectCouncilEventKind(title: String, location: String): Pair<String, String>? {
        if (!com.geist.commandcenter.data.CalendarPurviewFilter.mentionsHawkMountainOrFrontier(
                title = title,
                location = location,
            )
        ) {
            return null
        }
        val combined = "$title $location".lowercase(Locale.US)
        val isFrontier = combined.contains("frontier")
        val district = if (isFrontier) "Frontier" else "Hawk Mountain"
        val role = when {
            combined.contains("roundtable") -> "Roundtable"
            combined.contains("commissioner") -> "Unit Commissioner"
            else -> "Council Event"
        }
        return district to role
    }

    fun detectFamilyLaneForEvent(title: String): Pair<String, String>? {
        val lower = title.lowercase(Locale.US)
        return when {
            lower.contains("aubree") || lower.contains("softball") || lower.contains("marching band") -> {
                val tag = when {
                    lower.contains("softball") -> "Softball"
                    lower.contains("band") -> "Marching Band"
                    else -> "Aubree"
                }
                "aubree" to tag
            }
            lower.contains("chase") || lower.contains("baseball") -> {
                val tag = if (lower.contains("baseball")) "Baseball" else "Chase"
                "chase" to tag
            }
            lower.contains("bicyfl") || lower.contains("scorekeep") || lower.contains("youth football") || lower.contains("football practice") -> {
                val tag = if (lower.contains("bicyfl") || lower.contains("scorekeep")) "BICYFL Scorekeeping" else "Youth Football"
                "football" to tag
            }
            lower.contains("donna") || lower.contains("mom's") || lower.contains("for mom") -> "donna" to "Mom Support"
            lower.contains("danny") -> "danny" to "Danny Catch-Up"
            lower.contains("alyssa") -> "alyssa" to "Shared Plan"
            else -> null
        }
    }

    private fun extract24hRange(ev: UnifiedGoogleEvent, defaultStart: String, defaultEnd: String): Pair<String, String> {
        if (ev.allDay || ev.startMillis <= 0L) return defaultStart to defaultEnd
        val zone = ZoneId.systemDefault()
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        val s = Instant.ofEpochMilli(ev.startMillis).atZone(zone).toLocalTime().format(fmt)
        val e = if (ev.endMillis > ev.startMillis) {
            Instant.ofEpochMilli(ev.endMillis).atZone(zone).toLocalTime().format(fmt)
        } else {
            defaultEnd
        }
        return s to e
    }

    private val ISO_DATE_IN_TEXT = Regex("""\b(202\d-\d{2}-\d{2})\b""")

    suspend fun runFullCycle(
        dao: GeistDao,
        unifiedEvents: List<UnifiedGoogleEvent>,
        gmailMessages: List<GmailMessageSummary>,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now(),
    ): AutopilotRunSummary {
        val settings = dao.observeSettings().first().associate { it.key to it.value }
        val importEnabled = settings["autopilotImportEnabled"] == "true"
        val mileageEnabled = settings["autopilotMileageEnabled"] == "true"
        val routinesEnabled = settings["autopilotRoutinesEnabled"] == "true"
        val activeVehicleId = settings["activeVehicleId"] ?: "kia-2023"

        val clinics = dao.observeClinics().first()
        val badges = dao.observeMeritBadges().first()
        val existingShifts = dao.observeShifts().first().toMutableList()
        val existingMb = dao.observeMbSessions().first().toMutableList()
        val existingCouncil = dao.observeCouncilEvents().first().toMutableList()
        val existingFamily = dao.observeFamilyItems().first().toMutableList()

        val actions = mutableListOf<String>()
        var importedShifts = 0
        var importedMb = 0
        var importedCouncil = 0
        var importedFamily = 0
        var mileageAppliedCount = 0
        var mileageMilesAdded = 0
        var routinesCreated = 0

        val todayStr = today.toString()

        // 1. Auto-Detect & Import from Linked Google Calendar Events & Gmail
        if (importEnabled) {
            for (ev in unifiedEvents) {
                if (ev.geistSyncKey.isNotBlank()) continue
                if (!ev.dateIso.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) continue
                if (ev.dateIso < today.minusDays(7).toString()) continue

                // A. Clinic Shift?
                val matchedClinic = detectClinicForEvent(ev.title, ev.location, clinics)
                if (matchedClinic != null) {
                    val alreadyExists = existingShifts.any {
                        it.dateIso == ev.dateIso && it.clinicId == matchedClinic.id
                    }
                    if (!alreadyExists) {
                        val (sTime, eTime) = extract24hRange(ev, "08:00", "16:30")
                        val rt = CommuteMath.roundTripMiles(matchedClinic.oneWayMiles)
                        val leaveBy = CommuteMath.computeLeaveBy24(sTime, matchedClinic.estDriveMinutes, 15)
                        val newShift = ShiftEntity(
                            id = UUID.randomUUID().toString(),
                            dateIso = ev.dateIso,
                            clinicId = matchedClinic.id,
                            startTime = sTime,
                            endTime = eTime,
                            bufferMinutes = 15,
                            vehicleId = activeVehicleId,
                            roundTripMiles = rt,
                            leaveBy = leaveBy,
                            mileageApplied = false,
                            notes = "Auto-imported from Google Calendar (${ev.title})",
                        )
                        dao.upsertShift(newShift)
                        existingShifts.add(newShift)
                        importedShifts++
                        actions.add("Auto-added ${matchedClinic.name} shift on ${ev.dateIso} (Leave by ${CommuteMath.formatTime12h(leaveBy)})")
                    }
                    continue
                }

                // B. Merit Badge Counseling Session?
                val matchedMb = detectMeritBadgeForEvent(ev.title, ev.dateIso, badges)
                if (matchedMb != null) {
                    val (badge, scoutName) = matchedMb
                    val (sTime, eTime) = extract24hRange(ev, "18:30", "19:30")
                    val alreadyExists = existingMb.any {
                        it.dateIso == ev.dateIso && (it.badgeId == badge.id || it.startTime == sTime)
                    }
                    if (!alreadyExists) {
                        val format = if (ev.location.contains("zoom", true) || ev.location.contains("meet", true) || ev.title.contains("virtual", true)) {
                            "Virtual"
                        } else {
                            "In-Person"
                        }
                        val sess = MbSessionEntity(
                            id = UUID.randomUUID().toString(),
                            dateIso = ev.dateIso,
                            startTime = sTime,
                            endTime = eTime,
                            scoutName = scoutName,
                            badgeId = badge.id,
                            format = format,
                            locationOrLink = ev.location.ifBlank { "Google Calendar Sync" },
                            notes = "Auto-imported from Google Calendar",
                        )
                        dao.upsertMbSession(sess)
                        existingMb.add(sess)
                        importedMb++
                        actions.add("Auto-booked ${badge.name} session on ${ev.dateIso}")
                    }
                    continue
                }

                // C. Frontier District / Hawk Mountain Council Event?
                val councilKind = detectCouncilEventKind(ev.title, ev.location)
                if (councilKind != null) {
                    val (district, roleTag) = councilKind
                    val alreadyExists = existingCouncil.any {
                        it.dateIso == ev.dateIso && it.title.equals(ev.title, ignoreCase = true)
                    }
                    if (!alreadyExists) {
                        val (sTime, _) = extract24hRange(ev, "19:00", "20:30")
                        val cEv = CouncilEventEntity(
                            id = UUID.randomUUID().toString(),
                            title = ev.title,
                            dateIso = ev.dateIso,
                            time = sTime,
                            location = ev.location,
                            district = district,
                            roleTag = roleTag,
                            notes = "Auto-imported from Google Calendar",
                        )
                        dao.upsertCouncilEvent(cEv)
                        existingCouncil.add(cEv)
                        importedCouncil++
                        actions.add("Auto-imported [$district] ${ev.title} on ${ev.dateIso}")
                    }
                    continue
                }

                // D. Family & Sports Schedule Item?
                val familyKind = detectFamilyLaneForEvent(ev.title)
                if (familyKind != null) {
                    val (lane, subtag) = familyKind
                    val alreadyExists = existingFamily.any {
                        it.dueDateIso == ev.dateIso && it.title.equals(ev.title, ignoreCase = true)
                    }
                    if (!alreadyExists) {
                        val fItem = FamilyItemEntity(
                            id = UUID.randomUUID().toString(),
                            lane = lane,
                            title = ev.title,
                            subtag = subtag,
                            dueDateIso = ev.dateIso,
                            completed = false,
                            notes = ev.location.ifBlank { "Auto-imported from Google Calendar" },
                            createdAt = System.currentTimeMillis(),
                        )
                        dao.upsertFamilyItem(fItem)
                        existingFamily.add(fItem)
                        importedFamily++
                        actions.add("Auto-added '${ev.title}' to ${lane.replaceFirstChar { it.uppercase() }} lane (${ev.dateIso})")
                    }
                }
            }

            // E. Scan recent Gmail subjects/snippets for explicit YYYY-MM-DD clinic shift confirmations
            for (msg in gmailMessages) {
                val combinedText = "${msg.subject} ${msg.snippet}"
                val isoDate = ISO_DATE_IN_TEXT.find(combinedText)?.groupValues?.getOrNull(1) ?: continue
                if (isoDate < todayStr) continue
                val clinic = detectClinicForEvent(msg.subject, msg.snippet, clinics) ?: continue
                val alreadyExists = existingShifts.any { it.dateIso == isoDate && it.clinicId == clinic.id }
                if (!alreadyExists) {
                    val rt = CommuteMath.roundTripMiles(clinic.oneWayMiles)
                    val leaveBy = CommuteMath.computeLeaveBy24("08:00", clinic.estDriveMinutes, 15)
                    val newShift = ShiftEntity(
                        id = UUID.randomUUID().toString(),
                        dateIso = isoDate,
                        clinicId = clinic.id,
                        startTime = "08:00",
                        endTime = "16:30",
                        bufferMinutes = 15,
                        vehicleId = activeVehicleId,
                        roundTripMiles = rt,
                        leaveBy = leaveBy,
                        mileageApplied = false,
                        notes = "Auto-detected from Gmail: ${msg.subject}",
                    )
                    dao.upsertShift(newShift)
                    existingShifts.add(newShift)
                    importedShifts++
                    actions.add("Auto-detected ${clinic.name} shift on $isoDate from Gmail")
                }
            }
        }

        // 2. Auto-Apply Completed Shift Mileage to Assigned Kia Soul Odometer
        if (mileageEnabled) {
            val nowHHmm = nowTime.format(DateTimeFormatter.ofPattern("HH:mm"))
            for (shift in existingShifts.toList()) {
                if (shift.mileageApplied) continue
                val endHHmm = shift.endTime.ifBlank { "16:30" }
                val isCompleted = shift.dateIso < todayStr || (shift.dateIso == todayStr && nowHHmm >= endHHmm)
                if (isCompleted) {
                    val veh = dao.getVehicleById(shift.vehicleId)
                    val addedMi = Math.round(shift.roundTripMiles).toInt()
                    if (veh != null && addedMi > 0) {
                        dao.updateVehicle(veh.copy(odometer = veh.odometer + addedMi))
                    }
                    dao.upsertShift(shift.copy(mileageApplied = true))
                    mileageAppliedCount++
                    mileageMilesAdded += addedMi
                }
            }
            if (mileageAppliedCount > 0) {
                actions.add("Auto-applied $mileageMilesAdded mi across $mileageAppliedCount completed shift(s) to Kia Soul odometer")
            }
        }

        // 3. Weekly Recurring Routines (Frontier Wednesday Roundtable + Danny South Carolina Catch-Up)
        if (routinesEnabled) {
            val nextWed = if (today.dayOfWeek == DayOfWeek.WEDNESDAY) {
                today
            } else {
                today.with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY))
            }
            val nextWedIso = nextWed.toString()
            val hasUpcomingRoundtable = existingCouncil.any {
                it.dateIso >= todayStr && it.title.contains("Roundtable", ignoreCase = true)
            }
            if (!hasUpcomingRoundtable) {
                val rtEvent = CouncilEventEntity(
                    id = "auto-rt-$nextWedIso",
                    title = "Frontier District Roundtable",
                    dateIso = nextWedIso,
                    time = "19:00",
                    location = "Frontier District Gathering Hall",
                    district = "Frontier",
                    roleTag = "Roundtable Staff",
                    notes = "Auto-scheduled Wednesday Frontier guardrail routine.",
                )
                dao.upsertCouncilEvent(rtEvent)
                routinesCreated++
                actions.add("Auto-scheduled Wednesday Frontier District Roundtable ($nextWedIso)")
            }

            // Danny Catch-Up Cadence Check
            val lastDannyStr = settings["dannyLastContact"].orEmpty()
            val cadenceDays = settings["dannyCadenceDays"]?.toLongOrNull() ?: 7L
            val daysSinceDanny = runCatching {
                ChronoUnit.DAYS.between(LocalDate.parse(lastDannyStr), today)
            }.getOrDefault(cadenceDays)

            val hasOpenDannyTask = existingFamily.any { it.lane == "danny" && !it.completed }
            if (daysSinceDanny >= cadenceDays && !hasOpenDannyTask) {
                val nextSun = if (today.dayOfWeek == DayOfWeek.SUNDAY) today else today.with(TemporalAdjusters.next(DayOfWeek.SUNDAY))
                val dannyItem = FamilyItemEntity(
                    id = "auto-danny-$nextSun",
                    lane = "danny",
                    title = "Catch up with Danny (South Carolina)",
                    subtag = "Auto-Routine",
                    dueDateIso = nextSun.toString(),
                    completed = false,
                    notes = "It's been $daysSinceDanny days since last check-in — quick call or text.",
                    createdAt = System.currentTimeMillis(),
                )
                dao.upsertFamilyItem(dannyItem)
                routinesCreated++
                actions.add("Auto-queued Danny (SC) catch-up reminder for Sunday ($nextSun)")
            }
        }

        val stamp = nowTime.format(DateTimeFormatter.ofPattern("h:mm a"))
        if (actions.isNotEmpty()) {
            dao.upsertSetting(
                SettingEntity(
                    "lastAutopilotLog",
                    actions.take(6).joinToString(" • "),
                )
            )
        }
        dao.upsertSetting(SettingEntity("lastAutopilotRunLabel", "Autopilot active · Checked $stamp"))

        return AutopilotRunSummary(
            importedShifts = importedShifts,
            importedMbSessions = importedMb,
            importedCouncilEvents = importedCouncil,
            importedFamilyItems = importedFamily,
            mileageShiftsApplied = mileageAppliedCount,
            mileageMilesAdded = mileageMilesAdded,
            routinesCreated = routinesCreated,
            actions = actions,
        )
    }
}
