package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

// ============================================================================
// GEIST COMMAND CENTER v4.0.0 — MAJOR GENERATION UPGRADE ENGINES
// 100% Pure Kotlin (zero org.json dependency so 100% of JSON codecs, Scoutbook-to-
// Eagle Readiness live sync, Cub Scout Adventures, Eagle Form 512-728 Auditor,
// 3-in-1 OCR parsers, Net Take-Home & Tolls Forecaster, Dual-Kia Glovebox/MPG,
// .geistbackup Selective Share, and Ask Command Center Analytics run in JVM JUnit
// AND share 1:1 JSON schemas with Web PWA via Google Drive sync!).
// ============================================================================

// ============================================================================
// 0. LIVE TWO-WAY BRIDGE: SCOUTBOOK PLUS <--> KIDS' PATH TO EAGLE READINESS
// ============================================================================

data class LiveEagleMedallionSlot(
    val slotNumber: Int,
    val slotId: String,
    val displayTitle: String,
    val isEagleRequired: Boolean,
    val isEarned: Boolean,
    val earnedDateIso: String = "",
    val syncedFromScoutbook: Boolean = false,
    val badgeId: String = "",
    val badgeFullName: String = "",
    val awardedDateIso: String = "",
    val counselorName: String = "",
    val status: String = "",
    val notes: String = "",
)

data class LiveEagleReadinessState(
    val scoutKey: String,
    val scoutName: String,
    val slots: List<LiveEagleMedallionSlot>,
    val earnedTotal: Int,
    val eagleRequiredEarned: Int,
    val electiveEarned: Int,
    val porMonthsCompleted: Int,
    val projectPhaseIndex: Int,
    val projectHoursLogged: Double,
    val projectTitle: String,
    val currentRankName: String,
)

object ScoutbookEagleReadinessBridge {

    fun binderSettingKeyFor(scoutKey: String): String =
        if (scoutKey.equals("chase", ignoreCase = true)) "chaseEagleBinderJson" else "aubreeEagleBinderJson"

    // Pure-Kotlin parser/encoder for EagleBinderState so JVM JUnit tests never hit org.json Stub!
    fun parseBinderPure(rawJson: String?): EagleBinderState {
        if (rawJson.isNullOrBlank()) return EagleBinderState()
        val pipe = Wave10JsonCodec.getString(rawJson, "earnedSlotIdsPipe", "")
        val pipeSet = if (pipe.isNotBlank()) {
            pipe.split("||").filter { it.isNotBlank() }.toSet()
        } else {
            // Backward-compatible parse of JSON array "earnedSlotIds":["first-aid",...]
            val arrIdx = rawJson.indexOf("\"earnedSlotIds\"")
            if (arrIdx >= 0) {
                val sub = rawJson.substring(arrIdx)
                val open = sub.indexOf('[')
                val close = sub.indexOf(']')
                if (open in 0 until close) {
                    Regex("\"([^\"]+)\"").findAll(sub.substring(open, close + 1))
                        .map { it.groupValues[1] }
                        .toSet()
                } else emptySet()
            } else emptySet()
        }
        return EagleBinderState(
            earnedSlotIds = pipeSet,
            porMonthsCompleted = Wave10JsonCodec.getInt(rawJson, "porMonthsCompleted", 0).coerceIn(0, 6),
            projectPhaseIndex = Wave10JsonCodec.getInt(rawJson, "projectPhaseIndex", 0).coerceIn(0, 4),
            projectHoursLogged = Wave10JsonCodec.getDouble(rawJson, "projectHoursLogged", 0.0).coerceAtLeast(0.0),
            projectTitle = Wave10JsonCodec.getString(rawJson, "projectTitle", ""),
        )
    }

    fun encodeBinderPure(state: EagleBinderState): String {
        val arrJson = state.earnedSlotIds.sorted().joinToString(",", "[", "]") { "\"${Wave10JsonCodec.esc(it)}\"" }
        val pipe = state.earnedSlotIds.sorted().joinToString("||")
        return "{" +
            "\"earnedSlotIds\":$arrJson," +
            "\"earnedSlotIdsPipe\":\"${Wave10JsonCodec.esc(pipe)}\"," +
            "\"porMonthsCompleted\":${state.porMonthsCompleted.coerceIn(0, 6)}," +
            "\"projectPhaseIndex\":${state.projectPhaseIndex.coerceIn(0, 4)}," +
            "\"projectHoursLogged\":${String.format(Locale.US, "%.1f", state.projectHoursLogged.coerceAtLeast(0.0))}," +
            "\"projectTitle\":\"${Wave10JsonCodec.esc(state.projectTitle.trim())}\"" +
            "}"
    }

    /**
     * Maps every badge, rank, POR leadership term, and Eagle service project marked in
     * Scoutbook Plus (`scoutbookPlus_<scout>_json`) directly onto the 21-slot Path to Eagle
     * Readiness board (including BSA overflow rules when a Scout earns 2+ badges from an
     * Eagle alternative group such as Emergency Preparedness + Lifesaving!).
     */
    fun deriveLiveEagleReadiness(
        scoutKey: String,
        settings: Map<String, String>,
        today: LocalDate = LocalDate.now(),
    ): LiveEagleReadinessState {
        val cleanKey = scoutKey.lowercase(Locale.US)
        val profile = ScoutbookPlusYouthEngine.parseProfileJson(
            settings[ScoutbookPlusYouthEngine.settingsKeyFor(cleanKey)],
            cleanKey,
        )
        val manualBinder = parseBinderPure(settings[binderSettingKeyFor(cleanKey)])
        val audit = ScoutbookPlusYouthEngine.calculateAudit(profile, today)

        val completedMbs = profile.meritBadges.filter {
            it.status == "COMPLETED" || it.status == "AWARDED"
        }

        // Map Scoutbook Plus completed badges -> Eagle Binder slot IDs + overflow Electives
        val sbSlotToBadge = LinkedHashMap<String, YouthMeritBadgeRecord>()
        val overflowAndElectives = ArrayList<YouthMeritBadgeRecord>()

        for (mb in completedMbs) {
            val targetEagleSlotId: String? = when (mb.badgeId) {
                "first-aid" -> "first-aid"
                "cit-community" -> "cit-community"
                "cit-nation" -> "cit-nation"
                "cit-world" -> "cit-world"
                "cit-society" -> "cit-society"
                "communication" -> "communication"
                "cooking" -> "cooking"
                "personal-fitness" -> "personal-fitness"
                "emergency-preparedness", "lifesaving" -> "eprep-lifesaving"
                "environmental-science", "sustainability" -> "enviro-sustain"
                "personal-management", "personal-mgmt" -> "personal-mgmt"
                "swimming", "hiking", "cycling" -> "swimming-hike-cycle"
                "camping" -> "camping"
                "family-life" -> "family-life"
                else -> null
            }
            if (targetEagleSlotId != null && !sbSlotToBadge.containsKey(targetEagleSlotId)) {
                sbSlotToBadge[targetEagleSlotId] = mb
            } else {
                overflowAndElectives.add(mb)
            }
        }

        // Pass 1 for Elective slots: pin any earned elective matching a slot's canonical badgeId directly to that slot!
        val electiveSpecs = EagleBinderEngine.TWENTY_ONE_SLOTS.filter { !it.isEagleRequired }
        val directElectiveBySlot = LinkedHashMap<String, YouthMeritBadgeRecord>()
        val remainingElectives = ArrayList<YouthMeritBadgeRecord>(overflowAndElectives)
        for (eSpec in electiveSpecs) {
            val canonicalId = mapBinderSlotToCanonicalBadgeId(eSpec.id) ?: continue
            val idx = remainingElectives.indexOfFirst { it.badgeId == canonicalId }
            if (idx >= 0) {
                directElectiveBySlot[eSpec.id] = remainingElectives.removeAt(idx)
            }
        }

        var electiveCursor = 0
        val liveSlots = EagleBinderEngine.TWENTY_ONE_SLOTS.map { spec ->
            if (spec.isEagleRequired) {
                val sbMatch = sbSlotToBadge[spec.id]
                val manualEarned = spec.id in manualBinder.earnedSlotIds
                val earned = sbMatch != null || manualEarned
                val fallbackBadgeId = mapBinderSlotToCanonicalBadgeId(spec.id).orEmpty()
                val fallbackCat = ScoutbookPlusYouthEngine.findCatalogBadgeByNameOrId(fallbackBadgeId)
                val label = when {
                    sbMatch != null && spec.id in setOf("eprep-lifesaving", "enviro-sustain", "swimming-hike-cycle") ->
                        sbMatch.badgeName.take(15)
                    else -> spec.shortTitle
                }
                LiveEagleMedallionSlot(
                    slotNumber = spec.slotNumber,
                    slotId = spec.id,
                    displayTitle = label,
                    isEagleRequired = true,
                    isEarned = earned,
                    earnedDateIso = sbMatch?.completedDateIso.orEmpty(),
                    syncedFromScoutbook = sbMatch != null,
                    badgeId = sbMatch?.badgeId ?: fallbackBadgeId,
                    badgeFullName = sbMatch?.badgeName ?: fallbackCat?.name ?: spec.shortTitle,
                    awardedDateIso = sbMatch?.awardedDateIso.orEmpty(),
                    counselorName = sbMatch?.counselorName.orEmpty(),
                    status = sbMatch?.status ?: if (earned) "COMPLETED" else "",
                    notes = sbMatch?.notes.orEmpty(),
                )
            } else {
                val sbElec = directElectiveBySlot[spec.id] ?: remainingElectives.getOrNull(electiveCursor)?.also {
                    electiveCursor++
                }
                val manualEarned = spec.id in manualBinder.earnedSlotIds
                val earned = sbElec != null || manualEarned
                val fallbackBadgeId = mapBinderSlotToCanonicalBadgeId(spec.id).orEmpty()
                val fallbackCat = ScoutbookPlusYouthEngine.findCatalogBadgeByNameOrId(fallbackBadgeId)
                LiveEagleMedallionSlot(
                    slotNumber = spec.slotNumber,
                    slotId = spec.id,
                    displayTitle = sbElec?.badgeName?.take(15) ?: spec.shortTitle,
                    isEagleRequired = false,
                    isEarned = earned,
                    earnedDateIso = sbElec?.completedDateIso.orEmpty(),
                    syncedFromScoutbook = sbElec != null,
                    badgeId = sbElec?.badgeId ?: fallbackBadgeId,
                    badgeFullName = sbElec?.badgeName ?: fallbackCat?.name ?: spec.shortTitle,
                    awardedDateIso = sbElec?.awardedDateIso.orEmpty(),
                    counselorName = sbElec?.counselorName.orEmpty(),
                    status = sbElec?.status ?: if (earned) "COMPLETED" else "",
                    notes = sbElec?.notes.orEmpty(),
                )
            }
        }

        val porMonths = maxOf(
            manualBinder.porMonthsCompleted,
            audit.totalLeadershipMonths.toInt().coerceIn(0, 6),
        )
        val projHours = maxOf(manualBinder.projectHoursLogged, audit.totalEagleProjectHours)
        val projTitle = profile.eagleProjectTitle.ifBlank { manualBinder.projectTitle }
        val projPhase = when {
            manualBinder.projectPhaseIndex > 0 -> manualBinder.projectPhaseIndex
            projHours >= 20.0 -> 3
            projTitle.isNotBlank() -> 1
            else -> 0
        }

        return LiveEagleReadinessState(
            scoutKey = cleanKey,
            scoutName = profile.displayName,
            slots = liveSlots,
            earnedTotal = liveSlots.count { it.isEarned },
            eagleRequiredEarned = liveSlots.count { it.isEagleRequired && it.isEarned },
            electiveEarned = liveSlots.count { !it.isEagleRequired && it.isEarned },
            porMonthsCompleted = porMonths,
            projectPhaseIndex = projPhase,
            projectHoursLogged = projHours,
            projectTitle = projTitle,
            currentRankName = audit.currentRankName,
        )
    }

    /**
     * Reverse two-way sync: tapping an Eagle-Required or Elective medallion on the Path to Eagle Readiness
     * card maps directly to canonical Merit Badges in Scoutbook Plus!
     */
    fun mapBinderSlotToCanonicalBadgeId(slotId: String): String? = when (slotId) {
        "first-aid" -> "first-aid"
        "cit-community" -> "cit-community"
        "cit-nation" -> "cit-nation"
        "cit-world" -> "cit-world"
        "cit-society" -> "cit-society"
        "communication" -> "communication"
        "cooking" -> "cooking"
        "personal-fitness" -> "personal-fitness"
        "eprep-lifesaving" -> "emergency-preparedness"
        "enviro-sustain" -> "environmental-science"
        "personal-mgmt" -> "personal-management"
        "swimming-hike-cycle" -> "swimming"
        "camping" -> "camping"
        "family-life" -> "family-life"
        "elec-1" -> "music"
        "elec-2" -> "athletics"
        "elec-3" -> "healthcare-professions"
        "elec-4" -> "astronomy"
        "elec-5" -> "geocaching"
        "elec-6" -> "artificial-intelligence"
        "elec-7" -> "space-exploration"
        else -> null
    }

    fun candidateBadgeIdsForSlot(slotId: String): List<String> = when (slotId) {
        "eprep-lifesaving" -> listOf("emergency-preparedness", "lifesaving")
        "enviro-sustain" -> listOf("environmental-science", "sustainability")
        "swimming-hike-cycle" -> listOf("swimming", "hiking", "cycling")
        "personal-mgmt" -> listOf("personal-management")
        else -> listOfNotNull(mapBinderSlotToCanonicalBadgeId(slotId))
    }

    /**
     * Saves or edits Aubree's / Chase's Merit Badge completion date, COH awarded date,
     * counselor name, status, and badge selection from the 21-slot Eagle Readiness board
     * directly into BOTH Scoutbook Plus and the Eagle Binder!
     */
    fun saveMedallionBadgeCompletionTwoWay(
        scoutKey: String,
        slotId: String,
        badgeId: String,
        completedDateIso: String,
        settings: Map<String, String>,
        awardedDateIso: String = "",
        counselorName: String = "",
        notes: String = "",
        status: String = "COMPLETED",
    ): Map<String, String> {
        val cleanKey = scoutKey.lowercase(Locale.US)
        val binderKey = binderSettingKeyFor(cleanKey)
        val sbKey = ScoutbookPlusYouthEngine.settingsKeyFor(cleanKey)

        val resolvedBadgeId = badgeId.ifBlank { mapBinderSlotToCanonicalBadgeId(slotId).orEmpty() }
        val cat = ScoutbookPlusYouthEngine.findCatalogBadgeByNameOrId(resolvedBadgeId)
        val cleanStatus = status.uppercase(Locale.US).let {
            if (it in setOf("IN_PROGRESS", "COMPLETED", "AWARDED")) it else "COMPLETED"
        }
        val isEarnedStatus = cleanStatus == "COMPLETED" || cleanStatus == "AWARDED"

        val binder = parseBinderPure(settings[binderKey])
        val nextSlots = binder.earnedSlotIds.toMutableSet()
        if (isEarnedStatus) nextSlots.add(slotId) else nextSlots.remove(slotId)

        val profile = ScoutbookPlusYouthEngine.parseProfileJson(settings[sbKey], cleanKey)
        val existing = profile.meritBadges.firstOrNull { it.badgeId == resolvedBadgeId }
        val updatedRec = YouthMeritBadgeRecord(
            id = existing?.id ?: UUID.randomUUID().toString(),
            badgeId = resolvedBadgeId,
            badgeName = cat?.name ?: existing?.badgeName ?: resolvedBadgeId,
            isEagleRequired = cat?.isEagleRequired ?: existing?.isEagleRequired ?: !slotId.startsWith("elec-"),
            status = cleanStatus,
            completedDateIso = completedDateIso.trim(),
            awardedDateIso = awardedDateIso.trim(),
            counselorName = counselorName.trim(),
            notes = notes.trim(),
        )
        // If changing between alternative badges in a multi-option Eagle slot (e.g. Lifesaving <-> E-Prep),
        // only replace existing if there wasn't already an explicit record for that badgeId.
        val nextBadges = if (existing != null) {
            profile.meritBadges.map { if (it.badgeId == resolvedBadgeId) updatedRec else it }
        } else {
            profile.meritBadges + updatedRec
        }

        val outPatch = LinkedHashMap<String, String>()
        outPatch[binderKey] = encodeBinderPure(binder.copy(earnedSlotIds = nextSlots))
        outPatch[sbKey] = ScoutbookPlusYouthEngine.encodeProfileJson(profile.copy(meritBadges = nextBadges))
        return outPatch
    }

    fun removeMedallionBadgeTwoWay(
        scoutKey: String,
        slotId: String,
        badgeId: String,
        settings: Map<String, String>,
    ): Map<String, String> {
        val cleanKey = scoutKey.lowercase(Locale.US)
        val binderKey = binderSettingKeyFor(cleanKey)
        val sbKey = ScoutbookPlusYouthEngine.settingsKeyFor(cleanKey)

        val binder = parseBinderPure(settings[binderKey])
        val nextSlots = binder.earnedSlotIds.toMutableSet().apply { remove(slotId) }

        val profile = ScoutbookPlusYouthEngine.parseProfileJson(settings[sbKey], cleanKey)
        val groupIds = if (badgeId.isNotBlank()) {
            setOf(badgeId)
        } else {
            candidateBadgeIdsForSlot(slotId).toSet()
        }
        val nextBadges = profile.meritBadges.filterNot { it.badgeId in groupIds }

        return mapOf(
            binderKey to encodeBinderPure(binder.copy(earnedSlotIds = nextSlots)),
            sbKey to ScoutbookPlusYouthEngine.encodeProfileJson(profile.copy(meritBadges = nextBadges)),
        )
    }

    fun toggleMedallionTwoWay(
        scoutKey: String,
        slotId: String,
        settings: Map<String, String>,
        todayIso: String = LocalDate.now().toString(),
    ): Map<String, String> {
        val cleanKey = scoutKey.lowercase(Locale.US)
        val binderKey = binderSettingKeyFor(cleanKey)
        val sbKey = ScoutbookPlusYouthEngine.settingsKeyFor(cleanKey)

        val live = deriveLiveEagleReadiness(cleanKey, settings)
        val slot = live.slots.firstOrNull { it.slotId == slotId } ?: return emptyMap()
        val nowEarned = !slot.isEarned

        val binder = parseBinderPure(settings[binderKey])
        val nextSlots = binder.earnedSlotIds.toMutableSet()
        if (nowEarned) nextSlots.add(slotId) else nextSlots.remove(slotId)
        val outPatch = LinkedHashMap<String, String>()
        outPatch[binderKey] = encodeBinderPure(binder.copy(earnedSlotIds = nextSlots))

        val canonicalBadgeId = mapBinderSlotToCanonicalBadgeId(slotId)
        if (canonicalBadgeId != null) {
            val profile = ScoutbookPlusYouthEngine.parseProfileJson(settings[sbKey], cleanKey)
            val cat = ScoutbookPlusYouthEngine.findCatalogBadgeByNameOrId(canonicalBadgeId)
            val nextBadges = if (nowEarned) {
                if (profile.meritBadges.any { it.badgeId == canonicalBadgeId && (it.status == "COMPLETED" || it.status == "AWARDED") }) {
                    profile.meritBadges
                } else {
                    profile.meritBadges.filterNot { it.badgeId == canonicalBadgeId } + YouthMeritBadgeRecord(
                        id = UUID.randomUUID().toString(),
                        badgeId = canonicalBadgeId,
                        badgeName = cat?.name ?: canonicalBadgeId,
                        isEagleRequired = cat?.isEagleRequired ?: !slotId.startsWith("elec-"),
                        status = "COMPLETED",
                        completedDateIso = todayIso,
                    )
                }
            } else {
                // Remove badges belonging to that Eagle slot group
                val groupIds = when (slotId) {
                    "eprep-lifesaving" -> setOf("emergency-preparedness", "lifesaving")
                    "enviro-sustain" -> setOf("environmental-science", "sustainability")
                    "swimming-hike-cycle" -> setOf("swimming", "hiking", "cycling")
                    "personal-mgmt" -> setOf("personal-management", "personal-mgmt")
                    else -> setOf(canonicalBadgeId)
                }
                profile.meritBadges.filterNot { it.badgeId in groupIds }
            }
            outPatch[sbKey] = ScoutbookPlusYouthEngine.encodeProfileJson(profile.copy(meritBadges = nextBadges))
        }
        return outPatch
    }

    /**
     * Connects Chase's Scoutbook Plus record directly into Chase's Trail-to-Eagle Rank Board!
     * Any Rank marked EARNED or AWARDED in Chase's Scoutbook Plus auto-completes its rank
     * milestones, and earned Merit Badges / POR / Camping / Hiking / Service auto-sync!
     */
    fun deriveLiveChaseRankBoard(
        settings: Map<String, String>,
        today: LocalDate = LocalDate.now(),
    ): ChaseRankBoardState {
        val manual = ChaseRankBoardEngine.parseState(settings[ChaseRankBoardEngine.SETTINGS_KEY_JSON])
        val chaseProfile = ScoutbookPlusYouthEngine.parseProfileJson(
            settings[ScoutbookPlusYouthEngine.settingsKeyFor("chase")],
            "chase",
        )
        val audit = ScoutbookPlusYouthEngine.calculateAudit(chaseProfile, today)
        val mergedKeys = manual.completedKeys.toMutableSet()

        val earnedRankIds = chaseProfile.ranks
            .filter { it.status == "EARNED" || it.status == "AWARDED" || it.earnedDateIso.isNotBlank() }
            .map { it.rankId }
            .toSet()

        // Auto-check all milestones for any rank Chase has already earned in Scoutbook Plus
        for (spec in ChaseRankBoardEngine.RANKS) {
            if (spec.rankId in earnedRankIds) {
                spec.milestones.forEach { mergedKeys.add(it.key) }
            }
        }

        // Auto-check badge, leadership, & service milestones on Chase's Path to Eagle
        if (audit.completedBadgesCount >= 6 && audit.eagleRequiredSlotsFilled >= 4) mergedKeys.add("star:badges")
        if (audit.completedBadgesCount >= 11 && audit.eagleRequiredSlotsFilled >= 7) mergedKeys.add("life:badges")
        if (audit.totalBadgesTowardEagle21 >= 21 && audit.eagleRequiredSlotsFilled >= 14) mergedKeys.add("eagle:badges")

        if (audit.totalServiceHours >= 1.0) mergedKeys.add("tf:flag-service")
        if (audit.totalServiceHours >= 3.0) mergedKeys.add("2c:fitness-service")
        if (audit.totalServiceHours >= 6.0) mergedKeys.add("1c:citizenship-service")
        if (audit.totalServiceHours >= 12.0) mergedKeys.add("star:service")
        if (audit.totalServiceHours >= 18.0 && audit.totalConservationHours >= 3.0) mergedKeys.add("life:service")
        if (audit.totalEagleProjectHours > 0.0 || chaseProfile.eagleProjectTitle.isNotBlank()) mergedKeys.add("eagle:project")

        if (audit.totalLeadershipMonths >= 4.0) mergedKeys.add("star:leadership")
        if (audit.totalLeadershipMonths >= 10.0) mergedKeys.add("life:leadership-edge")
        if (audit.totalLeadershipMonths >= 16.0) mergedKeys.add("eagle:leadership")

        val hasTotin = chaseProfile.awards.any { it.awardName.contains("Totin", ignoreCase = true) }
        if (hasTotin) {
            mergedKeys.add("scout:knife-safety")
            mergedKeys.add("tf:woods-tools")
        }

        return manual.copy(
            completedKeys = mergedKeys,
            campingNights = maxOf(manual.campingNights, audit.totalCampingNights),
            hikingMiles = maxOf(manual.hikingMiles, audit.totalHikingMiles),
            serviceHours = maxOf(manual.serviceHours, audit.totalServiceHours),
        )
    }

    /**
     * Connects Scoutbook Plus Camping Trips, Hikes & Service Projects directly into the
     * Outdoor & Service Locker rings for both Aubree and Chase!
     */
    fun deriveLiveOutdoorLog(
        scoutKey: String,
        settings: Map<String, String>,
    ): ScoutOutdoorLogState {
        val cleanKey = scoutKey.lowercase(Locale.US)
        val manual = OutdoorActivityLockerEngine.parse(settings["scoutOutdoorLogsJson"], cleanKey)
        val profile = ScoutbookPlusYouthEngine.parseProfileJson(
            settings[ScoutbookPlusYouthEngine.settingsKeyFor(cleanKey)],
            cleanKey,
        )
        val audit = ScoutbookPlusYouthEngine.calculateAudit(profile)
        val sbHeadlines = buildList {
            profile.campingTrips.take(2).forEach { add("${it.startDateIso}: Campout — ${it.tripName} (${it.tentNights}n)") }
            profile.hikes.take(2).forEach { add("${it.dateIso}: Hike — ${it.trailName} (${it.miles} mi)") }
            profile.serviceProjects.take(2).forEach { add("${it.dateIso}: Service — ${it.projectTitle} (${it.hours}h)") }
        }
        return ScoutOutdoorLogState(
            tentNights = maxOf(manual.tentNights, audit.totalTentNights),
            cabinNights = maxOf(manual.cabinNights, audit.totalCabinNights),
            hikingMiles = maxOf(manual.hikingMiles, audit.totalHikingMiles),
            serviceHours = maxOf(manual.serviceHours, audit.totalServiceHours),
            conservationHours = maxOf(manual.conservationHours, audit.totalConservationHours),
            recentEntries = (sbHeadlines + manual.recentEntries).distinct().take(6),
        )
    }
}

// ============================================================================
// 1. PILLAR 1 — v4.0 ADAPTIVE "COMMAND DECK" FOCUS MODES & LAYOUT ENGINE
// ============================================================================

enum class CommandDeckFocusMode(val id: String, val label: String, val subtitle: String) {
    AUTO("AUTO", "Auto Smart Deck", "Adapts automatically to Clinic Shift, Scouting Guardrail, or Family Sideline"),
    CLINIC_WORKDAY("CLINIC_WORKDAY", "Clinic Workday", "Prioritizes Leave-By, Kia Soul, Time Clock, Clinic Playbook & 7 Derm Trays"),
    SCOUTING_EVENING("SCOUTING_EVENING", "Scouting & Eagle", "Prioritizes Guardrails, Scoutbook Plus, Path to Eagle, Blue Cards & Roundtable"),
    SIDELINE_FAMILY("SIDELINE_FAMILY", "Family & Sideline", "Prioritizes Family Lanes, BICYFL/Diamond Game Vault, Handoff Radar & Philly"),
}

object AdaptiveCommandDeckEngine {

    const val SETTINGS_KEY_MODE = "v4CommandDeckMode"
    const val SETTINGS_KEY_PINNED_PIPE = "v4PinnedCardsPipe"

    fun resolveEffectiveMode(
        configuredMode: String?,
        dayOfWeek: DayOfWeek = LocalDate.now().dayOfWeek,
        hourOfDay: Int = LocalTime.now().hour,
        hasActivePunch: Boolean = false,
        hasShiftToday: Boolean = false,
    ): CommandDeckFocusMode {
        val explicit = CommandDeckFocusMode.entries.firstOrNull { it.id == configuredMode }
        if (explicit != null && explicit != CommandDeckFocusMode.AUTO) return explicit

        if (hasActivePunch || (hasShiftToday && hourOfDay in 5..16)) {
            return CommandDeckFocusMode.CLINIC_WORKDAY
        }
        if (dayOfWeek in setOf(DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY) && hourOfDay >= 16) {
            return CommandDeckFocusMode.SCOUTING_EVENING
        }
        if (dayOfWeek in setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY) && hourOfDay >= 17) {
            return CommandDeckFocusMode.SCOUTING_EVENING
        }
        if (dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) {
            return CommandDeckFocusMode.SIDELINE_FAMILY
        }
        return if (hourOfDay < 16) CommandDeckFocusMode.CLINIC_WORKDAY else CommandDeckFocusMode.SIDELINE_FAMILY
    }
}

// ============================================================================
// 2. PILLAR 2 — 3-IN-1 ON-DEVICE CAMERA OCR & SMART SCHEDULE/RECEIPT PARSER
// ============================================================================

data class ScannedShiftCandidate(
    val id: String,
    val dateIso: String,
    val clinicId: String,
    val clinicName: String,
    val startTime24: String,
    val endTime24: String,
    val sourceLine: String,
)

data class ScannedReceiptResult(
    val dateIso: String,
    val kind: String, // "FUEL" | "TOLL_PARKING" | "KIA_SERVICE"
    val totalAmountUsd: Double,
    val gallons: Double = 0.0,
    val odometer: Int = 0,
    val merchantOrSummary: String,
)

object ThreeInOneOcrParserEngine {

    private val monthMap = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
    )

    fun parseWorkScheduleOcr(
        rawText: String,
        clinics: List<ClinicEntity>,
        defaultYear: Int = LocalDate.now().year,
    ): List<ScannedShiftCandidate> {
        if (rawText.isBlank() || clinics.isEmpty()) return emptyList()
        val clinicsSorted = clinics.sortedByDescending { it.name.length }
        val lines = rawText.lines().map { it.trim() }.filter { it.length >= 5 }
        val out = ArrayList<ScannedShiftCandidate>()

        for ((idx, line) in lines.withIndex()) {
            val lower = line.lowercase(Locale.US)
            val matchedClinic = clinicsSorted.firstOrNull { c ->
                val shortName = c.name
                    .removePrefix("Dermatology Partners - ")
                    .removePrefix("Dermatology Partners ")
                    .trim()
                    .lowercase(Locale.US)
                (shortName.length >= 4 && lower.contains(shortName)) || lower.contains(c.id.replace("-", " "))
            } ?: continue

            val dateIso = extractDateWithFallbackYear(line, defaultYear) ?: continue
            val (start24, end24) = extractShiftTimeRange(line)

            if (out.none { it.dateIso == dateIso && it.clinicId == matchedClinic.id }) {
                out.add(
                    ScannedShiftCandidate(
                        id = "ocr-sh-$idx",
                        dateIso = dateIso,
                        clinicId = matchedClinic.id,
                        clinicName = matchedClinic.name,
                        startTime24 = start24,
                        endTime24 = end24,
                        sourceLine = line.take(90),
                    )
                )
            }
        }
        return out.sortedBy { it.dateIso }
    }

    fun parseReceiptOcr(
        rawText: String,
        defaultDateIso: String = LocalDate.now().toString(),
    ): ScannedReceiptResult {
        val clean = rawText.trim()
        val lower = clean.lowercase(Locale.US)
        val dateIso = extractDateWithFallbackYear(clean, LocalDate.now().year) ?: defaultDateIso

        val kind = when {
            lower.contains("turnpike") || lower.contains("e-zpass") || lower.contains("ezpass") ||
                lower.contains("toll") || lower.contains("parking") || lower.contains("garage") -> "TOLL_PARKING"
            lower.contains("oil") || lower.contains("tire") || lower.contains("rotation") ||
                lower.contains("inspection") || lower.contains("brake") -> "KIA_SERVICE"
            lower.contains("gal") || lower.contains("unleaded") || lower.contains("regular 87") ||
                lower.contains("pump") || lower.contains("wawa") || lower.contains("sheetz") ||
                lower.contains("sunoco") -> "FUEL"
            else -> "TOLL_PARKING"
        }

        // Extract dollar amounts (prefer "total" line if present, else max reasonable dollar figure)
        val totalLineMatch = Regex("""(?:total|amount|charged|sale)\D{0,12}\$?\s*(\d{1,4}\.\d{2})""", RegexOption.IGNORE_CASE)
            .findAll(clean)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .maxOrNull()
        val anyDollar = Regex("""\$\s*(\d{1,4}\.\d{2})|\b(\d{1,3}\.\d{2})\b""")
            .findAll(clean)
            .mapNotNull { (it.groupValues[1].ifBlank { it.groupValues[2] }).toDoubleOrNull() }
            .maxOrNull() ?: 0.0
        val amountUsd = totalLineMatch ?: anyDollar

        val gallons = Regex("""(\d{1,2}\.\d{2,3})\s*(?:gal|gallons?|g)\b""", RegexOption.IGNORE_CASE)
            .find(clean)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0

        val odo = Regex("""(?:odo(?:meter)?|mileage|miles)\D{0,10}(\d{4,6})\b""", RegexOption.IGNORE_CASE)
            .find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val firstNonBlank = clean.lines().firstOrNull { it.trim().length >= 3 }?.trim()?.take(48) ?: "Scanned Receipt"
        return ScannedReceiptResult(
            dateIso = dateIso,
            kind = kind,
            totalAmountUsd = Math.round(amountUsd * 100.0) / 100.0,
            gallons = Math.round(gallons * 1000.0) / 1000.0,
            odometer = odo,
            merchantOrSummary = firstNonBlank,
        )
    }

    private fun extractDateWithFallbackYear(line: String, defaultYear: Int): String? {
        Regex("""\b(20\d{2})-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])\b""").find(line)?.let {
            return it.value
        }
        Regex("""\b(0?[1-9]|1[0-2])/(0?[1-9]|[12]\d|3[01])(?:/(20\d{2}|\d{2}))?\b""").find(line)?.let { m ->
            val mm = m.groupValues[1].toInt()
            val dd = m.groupValues[2].toInt()
            val yyStr = m.groupValues[3]
            val yyyy = when {
                yyStr.isBlank() -> defaultYear
                yyStr.length == 2 -> 2000 + yyStr.toInt()
                else -> yyStr.toInt()
            }
            return String.format(Locale.US, "%04d-%02d-%02d", yyyy, mm, dd)
        }
        Regex("""\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\s+(\d{1,2})(?:,?\s*(20\d{2}))?\b""", RegexOption.IGNORE_CASE)
            .find(line)?.let { m ->
                val monKey = m.groupValues[1].take(3).lowercase(Locale.US)
                val mm = monthMap[monKey] ?: return null
                val dd = m.groupValues[2].toInt()
                val yyyy = m.groupValues[3].toIntOrNull() ?: defaultYear
                return String.format(Locale.US, "%04d-%02d-%02d", yyyy, mm, dd)
            }
        return null
    }

    private fun extractShiftTimeRange(line: String): Pair<String, String> {
        val withoutDates = line
            .replace(Regex("""\b20\d{2}-\d{1,2}-\d{1,2}\b"""), " ")
            .replace(Regex("""\b\d{1,2}/\d{1,2}(?:/\d{2,4})?\b"""), " ")
        val m = Regex(
            """\b(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\s*(?:[-–]|to)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""",
            RegexOption.IGNORE_CASE,
        ).findAll(withoutDates).firstOrNull { hit ->
            // Must look like a real time range (has ':' or 'am'/'pm', and hours <= 23)
            val hasColonOrMeridiem = hit.value.contains(':') ||
                hit.groupValues[3].isNotBlank() ||
                hit.groupValues[6].isNotBlank()
            val h1 = hit.groupValues[1].toIntOrNull() ?: 99
            val h2 = hit.groupValues[4].toIntOrNull() ?: 99
            hasColonOrMeridiem && h1 in 0..23 && h2 in 0..23
        } ?: return "08:00" to "16:30"
        var h1 = m.groupValues[1].toIntOrNull() ?: 8
        val m1 = m.groupValues[2].toIntOrNull() ?: 0
        val ap1 = m.groupValues[3].lowercase(Locale.US)
        var h2 = m.groupValues[4].toIntOrNull() ?: 16
        val m2 = m.groupValues[5].toIntOrNull() ?: 30
        val ap2 = m.groupValues[6].lowercase(Locale.US)

        if (ap1 == "pm" && h1 < 12) h1 += 12
        if (ap1 == "am" && h1 == 12) h1 = 0
        if (ap2 == "pm" && h2 < 12) h2 += 12
        else if (ap2.isBlank() && h2 in 1..6) h2 += 12 // e.g. "8:00 - 4:30" -> 16:30

        return String.format(Locale.US, "%02d:%02d", h1.coerceIn(0, 23), m1.coerceIn(0, 59)) to
            String.format(Locale.US, "%02d:%02d", h2.coerceIn(0, 23), m2.coerceIn(0, 59))
    }
}

// ============================================================================
// 3. PILLAR 3 — CUB SCOUT ADVENTURES + EAGLE FORM 512-728 CHRONOLOGICAL AUDITOR
// ============================================================================

data class CubScoutRankSpec(
    val rankId: String,
    val rankName: String,
    val gradeLabel: String,
    val emoji: String,
    val coreAdventures: List<String>,
)

data class CubScoutHistoryState(
    val earnedRankDates: Map<String, String> = emptyMap(), // rankId -> dateIso
    val completedAdventures: Set<String> = emptySet(),     // "rankId:Adventure Name"
)

data class Eagle512728CheckItem(
    val code: String,
    val title: String,
    val status: String, // "VERIFIED" | "WARNING" | "IN_PROGRESS"
    val detail: String,
)

data class Eagle512728AuditReport(
    val scoutName: String,
    val readyForEbOrPercent: Int,
    val checks: List<Eagle512728CheckItem>,
    val warningCount: Int,
)

object CubAdventuresAndEagle512728Engine {

    fun cubSettingsKeyFor(scoutKey: String): String = "cubScoutHistory_${scoutKey.lowercase(Locale.US)}_json"

    val CUB_RANKS: List<CubScoutRankSpec> = listOf(
        CubScoutRankSpec(
            rankId = "lion",
            rankName = "Lion",
            gradeLabel = "Kindergarten",
            emoji = "🦁",
            coreAdventures = listOf("Lion's Pride", "Fun on the Run!", "Animal Kingdom", "Mountain Lion", "King of the Jungle", "Lion's Roar"),
        ),
        CubScoutRankSpec(
            rankId = "tiger",
            rankName = "Tiger",
            gradeLabel = "1st Grade",
            emoji = "🐯",
            coreAdventures = listOf("Bobcat (Tiger)", "Tigers in the Wild", "Tiger Bites", "Team Tiger", "Tiger's Roar", "Tiger Circles"),
        ),
        CubScoutRankSpec(
            rankId = "wolf",
            rankName = "Wolf",
            gradeLabel = "2nd Grade",
            emoji = "🐺",
            coreAdventures = listOf("Bobcat (Wolf)", "Paws on the Path", "Running With the Pack", "Council Fire", "Footsteps", "Safety in Numbers"),
        ),
        CubScoutRankSpec(
            rankId = "bear",
            rankName = "Bear",
            gradeLabel = "3rd Grade",
            emoji = "🐻",
            coreAdventures = listOf("Bobcat (Bear)", "Bear Habitat", "Bear Strong", "Fellowship", "Standing Tall", "Bear Claws (Pocketknife)"),
        ),
        CubScoutRankSpec(
            rankId = "webelos",
            rankName = "Webelos",
            gradeLabel = "4th Grade",
            emoji = "🏕️",
            coreAdventures = listOf("Bobcat (Webelos)", "Webelos Walkabout", "Stronger, Faster, Higher", "My Community", "My Family", "My Safety"),
        ),
        CubScoutRankSpec(
            rankId = "aol",
            rankName = "Arrow of Light",
            gradeLabel = "5th Grade -> Troop Crossover",
            emoji = "🏹",
            coreAdventures = listOf("Bobcat (AOL)", "Outdoor Adventurer", "Personal Fitness", "Citizenship", "First Aid", "Duty to God", "Knife Safety"),
        ),
    )

    fun parseCubHistory(rawJson: String?): CubScoutHistoryState {
        if (rawJson.isNullOrBlank()) return CubScoutHistoryState()
        val ranksPipe = Wave10JsonCodec.getString(rawJson, "earnedRanksPipe", "")
        val advPipe = Wave10JsonCodec.getString(rawJson, "adventuresPipe", "")
        val rMap = LinkedHashMap<String, String>()
        if (ranksPipe.isNotBlank()) {
            ranksPipe.split("||").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) rMap[pair.substring(0, idx)] = pair.substring(idx + 1)
            }
        }
        val aSet = if (advPipe.isBlank()) emptySet() else advPipe.split("||").filter { it.isNotBlank() }.toSet()
        return CubScoutHistoryState(earnedRankDates = rMap, completedAdventures = aSet)
    }

    fun encodeCubHistory(state: CubScoutHistoryState): String {
        val ranksPipe = state.earnedRankDates.entries.sortedBy { it.key }.joinToString("||") { "${it.key}=${it.value}" }
        val advPipe = state.completedAdventures.sorted().joinToString("||")
        return "{\"earnedRanksPipe\":\"${Wave10JsonCodec.esc(ranksPipe)}\",\"adventuresPipe\":\"${Wave10JsonCodec.esc(advPipe)}\"}"
    }

    /**
     * Official Scouting America Eagle Scout Rank Application (Form 512-728) Chronological Verifier!
     */
    fun auditEagleApplication512728(
        scoutKey: String,
        settings: Map<String, String>,
        today: LocalDate = LocalDate.now(),
    ): Eagle512728AuditReport {
        val cleanKey = scoutKey.lowercase(Locale.US)
        val profile = ScoutbookPlusYouthEngine.parseProfileJson(
            settings[ScoutbookPlusYouthEngine.settingsKeyFor(cleanKey)],
            cleanKey,
        )
        val liveEagle = ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness(cleanKey, settings, today)
        val audit = ScoutbookPlusYouthEngine.calculateAudit(profile, today)

        val checks = ArrayList<Eagle512728CheckItem>()
        val rankMap = profile.ranks.associateBy { it.rankId }
        val sixPriorIds = listOf("scout", "tenderfoot", "second-class", "first-class", "star", "life")
        val earnedDates = sixPriorIds.mapNotNull { id ->
            rankMap[id]?.earnedDateIso?.takeIf { it.isNotBlank() }?.let { id to it }
        }

        // Check 1: Chronological Order of Ranks Scout -> Life
        var rankOrderViolation: String? = null
        for (i in 1 until earnedDates.size) {
            if (earnedDates[i].second < earnedDates[i - 1].second) {
                rankOrderViolation = "${earnedDates[i].first} (${earnedDates[i].second}) is dated earlier than ${earnedDates[i - 1].first} (${earnedDates[i - 1].second})"
                break
            }
        }
        checks.add(
            when {
                rankOrderViolation != null -> Eagle512728CheckItem(
                    "REQ-1A",
                    "Rank BOR Chronology (Scout -> Life)",
                    "WARNING",
                    "Date mismatch on Form 512-728: $rankOrderViolation.",
                )
                earnedDates.size == 6 -> Eagle512728CheckItem(
                    "REQ-1A",
                    "Rank BOR Chronology (Scout -> Life)",
                    "VERIFIED",
                    "All 6 prerequisite ranks dated in valid chronological order.",
                )
                else -> Eagle512728CheckItem(
                    "REQ-1A",
                    "Rank BOR Chronology (${earnedDates.size}/6 Dated)",
                    "IN_PROGRESS",
                    "${earnedDates.size} of 6 prior rank BOR dates logged in Scoutbook Plus.",
                )
            }
        )

        // Check 2: 6-Month Active Tenure as a Life Scout
        val lifeDateStr = rankMap["life"]?.earnedDateIso.orEmpty()
        if (lifeDateStr.isNotBlank()) {
            val lifeDays = runCatching { ChronoUnit.DAYS.between(LocalDate.parse(lifeDateStr), today) }.getOrDefault(0L)
            val lifeMo = Math.round((lifeDays / 30.4375) * 10.0) / 10.0
            checks.add(
                if (lifeDays >= 182L) {
                    Eagle512728CheckItem("REQ-1B", "6-Month Life Scout Tenure", "VERIFIED", "$lifeMo months completed since Life BOR ($lifeDateStr).")
                } else {
                    Eagle512728CheckItem("REQ-1B", "6-Month Life Scout Tenure", "IN_PROGRESS", "$lifeMo / 6.0 months since Life BOR ($lifeDateStr).")
                }
            )
        } else {
            checks.add(Eagle512728CheckItem("REQ-1B", "6-Month Life Scout Tenure", "IN_PROGRESS", "Awaiting Life Scout BOR date."))
        }

        // Check 3: 21 Merit Badges (14 Eagle-Required + 7 Elective)
        checks.add(
            if (liveEagle.earnedTotal >= 21 && liveEagle.eagleRequiredEarned >= 14) {
                Eagle512728CheckItem("REQ-3", "21 Merit Badges (14 Eagle + 7 Elec)", "VERIFIED", "All 14 Eagle-Required tracks & 7 Electives verified (${liveEagle.earnedTotal}/21).")
            } else {
                Eagle512728CheckItem(
                    "REQ-3",
                    "21 Merit Badges (${liveEagle.earnedTotal}/21)",
                    "IN_PROGRESS",
                    "${liveEagle.eagleRequiredEarned}/14 Eagle-Required · ${liveEagle.electiveEarned}/7 Electives synced.",
                )
            }
        )

        // Check 4: Qualifying Eagle Position of Responsibility (excludes Bugler / APL per BSA Form 512-728!)
        val hasDisallowedEaglePor = profile.positions.any {
            it.appliesToRank.equals("Eagle", ignoreCase = true) &&
                (it.positionTitle.contains("Bugler", ignoreCase = true) || it.positionTitle.contains("Assistant Patrol Leader", ignoreCase = true))
        }
        val porBeforeLifeWarn = lifeDateStr.isNotBlank() && profile.positions.any {
            it.appliesToRank.equals("Eagle", ignoreCase = true) && it.endDateIso.isNotBlank() && it.endDateIso < lifeDateStr
        }
        checks.add(
            when {
                hasDisallowedEaglePor -> Eagle512728CheckItem(
                    "REQ-4",
                    "Eagle Position of Responsibility",
                    "WARNING",
                    "Bugler and Assistant Patrol Leader do NOT qualify for Eagle Rank on Form 512-728 (Star/Life only).",
                )
                porBeforeLifeWarn -> Eagle512728CheckItem(
                    "REQ-4",
                    "Eagle Position of Responsibility",
                    "WARNING",
                    "A position tagged for Eagle ended before Life BOR ($lifeDateStr) — Eagle POR tenure must occur while a Life Scout.",
                )
                liveEagle.porMonthsCompleted >= 6 -> Eagle512728CheckItem(
                    "REQ-4",
                    "6-Month Leadership Position",
                    "VERIFIED",
                    "${liveEagle.porMonthsCompleted}/6 months qualifying leadership verified.",
                )
                else -> Eagle512728CheckItem(
                    "REQ-4",
                    "6-Month Leadership Position (${liveEagle.porMonthsCompleted}/6m)",
                    "IN_PROGRESS",
                    "${liveEagle.porMonthsCompleted} of 6 qualifying POR months logged.",
                )
            }
        )

        // Check 5: Camping MB 20 Qualifying Nights Audit
        val campingEarned = liveEagle.slots.any { it.slotId == "camping" && it.isEarned }
        checks.add(
            when {
                campingEarned && profile.campingTrips.isNotEmpty() && audit.campingMbQualifyingNights < 20 -> Eagle512728CheckItem(
                    "CAMP-9A",
                    "Camping MB 20-Night Log Cross-Check",
                    "WARNING",
                    "Camping MB is marked earned, but only ${audit.campingMbQualifyingNights}/20 qualifying nights are logged (long-term camp caps at 6 nights).",
                )
                audit.campingMbQualifyingNights >= 20 -> Eagle512728CheckItem(
                    "CAMP-9A",
                    "Camping MB 20-Night Requirement",
                    "VERIFIED",
                    "${audit.campingMbQualifyingNights}/20 qualifying nights logged under canvas.",
                )
                else -> Eagle512728CheckItem(
                    "CAMP-9A",
                    "Camping MB 20-Night Log (${audit.campingMbQualifyingNights}/20)",
                    "IN_PROGRESS",
                    "${audit.campingMbQualifyingNights} of 20 qualifying tent nights logged.",
                )
            }
        )

        // Check 6: Eagle Scout Service Project
        checks.add(
            if (liveEagle.projectTitle.isNotBlank() && liveEagle.projectHoursLogged > 0.0) {
                Eagle512728CheckItem(
                    "REQ-5",
                    "Eagle Scout Service Project",
                    "VERIFIED",
                    "\"${liveEagle.projectTitle}\" — ${String.format(Locale.US, "%.1f", liveEagle.projectHoursLogged)} project hours logged.",
                )
            } else {
                Eagle512728CheckItem(
                    "REQ-5",
                    "Eagle Scout Service Project",
                    "IN_PROGRESS",
                    "Add project title & hours in Scoutbook Plus or Path to Eagle Readiness.",
                )
            }
        )

        val verifiedCount = checks.count { it.status == "VERIFIED" }
        val pct = ((verifiedCount * 100.0) / checks.size.coerceAtLeast(1)).toInt()
        return Eagle512728AuditReport(
            scoutName = profile.displayName,
            readyForEbOrPercent = pct,
            checks = checks,
            warningCount = checks.count { it.status == "WARNING" },
        )
    }
}

// ============================================================================
// 4. PILLAR 4 — NET TAKE-HOME PAYCHECK FORECASTER & TOLLS/PARKING EXPENSE PACKET
// ============================================================================

data class TollOrParkingExpense(
    val id: String,
    val dateIso: String,
    val category: String, // "PA Turnpike / E-ZPass" | "Parking Garage" | "Clinic Supply"
    val clinicId: String,
    val amountUsd: Double,
    val notes: String = "",
)

data class NetPayForecastSummary(
    val periodLabel: String,
    val startIso: String,
    val endIso: String,
    val expectedGrossWagesUsd: Double,
    val preTaxDeductionUsd: Double,
    val effectiveTaxWithholdingPct: Double,
    val estimatedTaxesWithheldUsd: Double,
    val estimatedNetTakeHomeWagesUsd: Double,
    val mileageReimbursementUsd: Double,
    val tollsAndParkingUsd: Double,
    val totalExpenseCheckUsd: Double,
    val estimatedTotalCashInPocketUsd: Double,
)

object NetPayAndExpensePacketEngine {

    const val SETTINGS_KEY_TOLLS_JSON = "tollsAndParkingJson"
    const val SETTINGS_KEY_WITHHOLDING_PCT = "netTaxWithholdingPct"
    const val SETTINGS_KEY_PRETAX_DEDUCT_USD = "preTaxDeductionPerPayUsd"

    fun parseTolls(rawJson: String?): List<TollOrParkingExpense> {
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapIndexedNotNull { idx, obj ->
            val amt = Wave10JsonCodec.getDouble(obj, "amountUsd", 0.0)
            if (amt <= 0.0) null
            else TollOrParkingExpense(
                id = Wave10JsonCodec.getString(obj, "id", "tp-$idx"),
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", LocalDate.now().toString()),
                category = Wave10JsonCodec.getString(obj, "category", "PA Turnpike / E-ZPass"),
                clinicId = Wave10JsonCodec.getString(obj, "clinicId", ""),
                amountUsd = round2(amt),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }.sortedByDescending { it.dateIso }
    }

    fun encodeTolls(items: List<TollOrParkingExpense>): String {
        if (items.isEmpty()) return "[]"
        return items.sortedByDescending { it.dateIso }.joinToString(",", "[", "]") { t ->
            "{\"id\":\"${Wave10JsonCodec.esc(t.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(t.dateIso)}\"," +
                "\"category\":\"${Wave10JsonCodec.esc(t.category)}\"," +
                "\"clinicId\":\"${Wave10JsonCodec.esc(t.clinicId)}\"," +
                "\"amountUsd\":${String.format(Locale.US, "%.2f", t.amountUsd)}," +
                "\"notes\":\"${Wave10JsonCodec.esc(t.notes)}\"}"
        }
    }

    fun forecastPeriod(
        biweekly: BiweeklyPayAuditSummary,
        settings: Map<String, String>,
    ): NetPayForecastSummary {
        val taxPct = (settings[SETTINGS_KEY_WITHHOLDING_PCT]?.toDoubleOrNull() ?: 21.5).coerceIn(0.0, 60.0)
        val preTax = (settings[SETTINGS_KEY_PRETAX_DEDUCT_USD]?.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)

        val taxableGross = (biweekly.expectedGrossWagesUsd - preTax).coerceAtLeast(0.0)
        val taxesUsd = round2(taxableGross * (taxPct / 100.0))
        val netWagesUsd = round2((taxableGross - taxesUsd).coerceAtLeast(0.0))

        val tollsInPeriod = parseTolls(settings[SETTINGS_KEY_TOLLS_JSON])
            .filter { it.dateIso in biweekly.startIso..biweekly.endIso }
            .sumOf { it.amountUsd }
        val cleanTolls = round2(tollsInPeriod)
        val totalExpense = round2(biweekly.expectedMileagePayoutUsd + cleanTolls)

        return NetPayForecastSummary(
            periodLabel = biweekly.periodLabel,
            startIso = biweekly.startIso,
            endIso = biweekly.endIso,
            expectedGrossWagesUsd = biweekly.expectedGrossWagesUsd,
            preTaxDeductionUsd = round2(preTax),
            effectiveTaxWithholdingPct = taxPct,
            estimatedTaxesWithheldUsd = taxesUsd,
            estimatedNetTakeHomeWagesUsd = netWagesUsd,
            mileageReimbursementUsd = biweekly.expectedMileagePayoutUsd,
            tollsAndParkingUsd = cleanTolls,
            totalExpenseCheckUsd = totalExpense,
            estimatedTotalCashInPocketUsd = round2(netWagesUsd + totalExpense),
        )
    }

    fun buildExpensePortalPacketText(
        forecast: NetPayForecastSummary,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        settings: Map<String, String>,
    ): String {
        val clinicMap = clinics.associateBy { it.id }
        val tolls = parseTolls(settings[SETTINGS_KEY_TOLLS_JSON])
            .filter { it.dateIso in forecast.startIso..forecast.endIso }
            .sortedBy { it.dateIso }
        val periodShifts = shifts
            .filter { it.dateIso in forecast.startIso..forecast.endIso }
            .sortedBy { it.dateIso }

        return buildString {
            appendLine("Dermatology Partners — Travel CCMA Expense Claim Packet")
            appendLine("Employee: Chad Geist · Home Base: Birdsboro, PA 19508")
            appendLine("Pay Period: ${forecast.startIso} to ${forecast.endIso}")
            appendLine("------------------------------------------------------------")
            periodShifts.forEach { s ->
                val dec = ReimbursementLedgerEngine.evaluateShift(s, settings)
                if (dec.included && dec.payoutUsd > 0.0) {
                    val cname = clinicMap[s.clinicId]?.name ?: s.clinicId
                    appendLine("${s.dateIso} | $cname | Car RT: ${s.roundTripMiles} mi | Reimb (-6.9): ${dec.reimbursableMiles} mi @ $0.76 = ${CommuteMath.formatUsd(dec.payoutUsd)}")
                }
            }
            if (tolls.isNotEmpty()) {
                appendLine("--- Tolls & Parking Receipts ---")
                tolls.forEach { t ->
                    appendLine("${t.dateIso} | ${t.category} | ${CommuteMath.formatUsd(t.amountUsd)} | ${t.notes}")
                }
            }
            appendLine("------------------------------------------------------------")
            appendLine("Mileage Subtotal ($0.76/mi): ${CommuteMath.formatUsd(forecast.mileageReimbursementUsd)}")
            appendLine("Tolls & Parking Subtotal:    ${CommuteMath.formatUsd(forecast.tollsAndParkingUsd)}")
            append("TOTAL EXPENSE CLAIM DUE:     ${CommuteMath.formatUsd(forecast.totalExpenseCheckUsd)}")
        }
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 5. PILLAR 5 — DUAL-KIA SOUL DIGITAL GLOVEBOX & FUEL/MPG TRUE-PROFIT LOGBOOK
// ============================================================================

data class KiaFuelFillUpEntry(
    val id: String,
    val vehicleId: String, // "kia-2023" | "kia-2016"
    val dateIso: String,
    val odometer: Int,
    val gallons: Double,
    val totalCostUsd: Double,
    val stationNote: String = "",
) {
    val pricePerGallonUsd: Double
        get() = if (gallons > 0.0) Math.round((totalCostUsd / gallons) * 1000.0) / 1000.0 else 0.0
}

data class KiaGloveboxSpec(
    val vehicleId: String,
    val vin: String = "",
    val licensePlate: String = "",
    val oilViscosity: String = "0W-20 Full Synthetic",
    val tirePressurePsi: String = "33 PSI Front / 33 PSI Rear",
    val wiperSizes: String = "24\" Driver / 18\" Passenger / 11\" Rear",
    val registrationDueIso: String = "",
    val insuranceNote: String = "",
)

data class KiaMpgAnalytics(
    val fillUpCount: Int,
    val totalGallons: Double,
    val totalFuelSpendUsd: Double,
    val averagePricePerGallonUsd: Double,
    val measuredMpg: Double,       // 0.0 if < 2 odometer readings, else exact deltaOdo / gallons!
    val realFuelCostPerMileUsd: Double,
    val netProfitPerReimbMileUsd: Double, // $0.76 - realFuelCostPerMileUsd
)

object KiaGloveboxAndFuelEngine {

    const val SETTINGS_KEY_FUEL_JSON = "kiaFuelLogsJson"
    const val SETTINGS_KEY_GLOVEBOX_Prefix = "kiaGlovebox_"

    fun gloveboxKeyFor(vehicleId: String): String = "${SETTINGS_KEY_GLOVEBOX_Prefix}${vehicleId}_json"

    fun parseFuelLogs(rawJson: String?): List<KiaFuelFillUpEntry> {
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapIndexedNotNull { idx, obj ->
            val gal = Wave10JsonCodec.getDouble(obj, "gallons", 0.0)
            val cost = Wave10JsonCodec.getDouble(obj, "totalCostUsd", 0.0)
            if (gal <= 0.0 && cost <= 0.0) null
            else KiaFuelFillUpEntry(
                id = Wave10JsonCodec.getString(obj, "id", "fuel-$idx"),
                vehicleId = Wave10JsonCodec.getString(obj, "vehicleId", "kia-2023"),
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", LocalDate.now().toString()),
                odometer = Wave10JsonCodec.getInt(obj, "odometer", 0).coerceAtLeast(0),
                gallons = Math.round(gal * 1000.0) / 1000.0,
                totalCostUsd = Math.round(cost * 100.0) / 100.0,
                stationNote = Wave10JsonCodec.getString(obj, "stationNote", ""),
            )
        }.sortedWith(compareByDescending<KiaFuelFillUpEntry> { it.dateIso }.thenByDescending { it.odometer })
    }

    fun encodeFuelLogs(entries: List<KiaFuelFillUpEntry>): String {
        if (entries.isEmpty()) return "[]"
        return entries.joinToString(",", "[", "]") { e ->
            "{\"id\":\"${Wave10JsonCodec.esc(e.id)}\"," +
                "\"vehicleId\":\"${Wave10JsonCodec.esc(e.vehicleId)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(e.dateIso)}\"," +
                "\"odometer\":${e.odometer}," +
                "\"gallons\":${String.format(Locale.US, "%.3f", e.gallons)}," +
                "\"totalCostUsd\":${String.format(Locale.US, "%.2f", e.totalCostUsd)}," +
                "\"stationNote\":\"${Wave10JsonCodec.esc(e.stationNote)}\"}"
        }
    }

    fun computeMpgAnalytics(
        entries: List<KiaFuelFillUpEntry>,
        vehicleId: String,
        reimbRatePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): KiaMpgAnalytics {
        val scoped = entries.filter { it.vehicleId == vehicleId && it.gallons > 0.0 }
        if (scoped.isEmpty()) {
            return KiaMpgAnalytics(0, 0.0, 0.0, 0.0, 0.0, 0.0, reimbRatePerMile)
        }
        val totalGal = Math.round(scoped.sumOf { it.gallons } * 100.0) / 100.0
        val totalUsd = Math.round(scoped.sumOf { it.totalCostUsd } * 100.0) / 100.0
        val avgPpg = if (totalGal > 0.0) Math.round((totalUsd / totalGal) * 100.0) / 100.0 else 0.0

        val withOdo = scoped.filter { it.odometer > 0 }.sortedBy { it.odometer }
        val measuredMpg = if (withOdo.size >= 2) {
            val milesSpan = (withOdo.last().odometer - withOdo.first().odometer).toDouble()
            val galAfterFirst = withOdo.drop(1).sumOf { it.gallons }
            if (milesSpan > 0.0 && galAfterFirst > 0.0) {
                Math.round((milesSpan / galAfterFirst) * 10.0) / 10.0
            } else 0.0
        } else 0.0

        val effectiveMpg = if (measuredMpg > 0.0) measuredMpg else 31.0 // 2.0L Kia Soul EPA combined fallback
        val fuelCostPerMi = if (avgPpg > 0.0) Math.round((avgPpg / effectiveMpg) * 1000.0) / 1000.0 else 0.0
        val netPerReimbMi = Math.round((reimbRatePerMile - fuelCostPerMi) * 100.0) / 100.0

        return KiaMpgAnalytics(
            fillUpCount = scoped.size,
            totalGallons = totalGal,
            totalFuelSpendUsd = totalUsd,
            averagePricePerGallonUsd = avgPpg,
            measuredMpg = measuredMpg,
            realFuelCostPerMileUsd = fuelCostPerMi,
            netProfitPerReimbMileUsd = netPerReimbMi,
        )
    }

    fun parseGlovebox(rawJson: String?, vehicleId: String): KiaGloveboxSpec {
        val defaultOil = if (vehicleId.contains("2016")) "5W-20 / 5W-30" else "0W-20 Full Synthetic"
        if (rawJson.isNullOrBlank()) return KiaGloveboxSpec(vehicleId = vehicleId, oilViscosity = defaultOil)
        return KiaGloveboxSpec(
            vehicleId = vehicleId,
            vin = Wave10JsonCodec.getString(rawJson, "vin", ""),
            licensePlate = Wave10JsonCodec.getString(rawJson, "licensePlate", ""),
            oilViscosity = Wave10JsonCodec.getString(rawJson, "oilViscosity", defaultOil).ifBlank { defaultOil },
            tirePressurePsi = Wave10JsonCodec.getString(rawJson, "tirePressurePsi", "33 PSI Front / 33 PSI Rear"),
            wiperSizes = Wave10JsonCodec.getString(rawJson, "wiperSizes", "24\" Driver / 18\" Passenger / 11\" Rear"),
            registrationDueIso = Wave10JsonCodec.getString(rawJson, "registrationDueIso", ""),
            insuranceNote = Wave10JsonCodec.getString(rawJson, "insuranceNote", ""),
        )
    }

    fun encodeGlovebox(spec: KiaGloveboxSpec): String =
        "{\"vehicleId\":\"${Wave10JsonCodec.esc(spec.vehicleId)}\"," +
            "\"vin\":\"${Wave10JsonCodec.esc(spec.vin.trim())}\"," +
            "\"licensePlate\":\"${Wave10JsonCodec.esc(spec.licensePlate.trim())}\"," +
            "\"oilViscosity\":\"${Wave10JsonCodec.esc(spec.oilViscosity.trim())}\"," +
            "\"tirePressurePsi\":\"${Wave10JsonCodec.esc(spec.tirePressurePsi.trim())}\"," +
            "\"wiperSizes\":\"${Wave10JsonCodec.esc(spec.wiperSizes.trim())}\"," +
            "\"registrationDueIso\":\"${Wave10JsonCodec.esc(spec.registrationDueIso.trim())}\"," +
            "\"insuranceNote\":\"${Wave10JsonCodec.esc(spec.insuranceNote.trim())}\"}"
}

// ============================================================================
// 6. PILLAR 6 — TIME-MACHINE .GEISTBACKUP SNAPSHOTS & SELECTIVE FAMILY SHARE
// ============================================================================

object SnapshotAndSelectiveShareEngine {

    private val PRIVATE_VAULT_SETTING_KEYS = setOf(
        "vaultPin",
        "vaultBiometricEnabled",
        "ccmaHourlyRateUsd",
        "hourlyPayRate",
        "paystubDepositsJson",
        "paidLeaveEntriesJson",
        "ptoStartingBankHours",
        "netTaxWithholdingPct",
        "preTaxDeductionPerPayUsd",
    )

    /**
     * Builds a sanitized Selective Family Share JSON packet containing ONLY Aubree's & Chase's
     * Scoutbook Plus + Path to Eagle Readiness + Outdoor Logs (zero private Anchor Journal,
     * zero pay rates, zero clinic door codes!).
     */
    fun buildKidsScoutingSharePacketJson(settings: Map<String, String>): String {
        val keysToInclude = listOf(
            ScoutbookPlusYouthEngine.settingsKeyFor("aubree"),
            ScoutbookPlusYouthEngine.settingsKeyFor("chase"),
            "aubreeEagleBinderJson",
            "chaseEagleBinderJson",
            ChaseRankBoardEngine.SETTINGS_KEY_JSON,
            "scoutOutdoorLogsJson",
            CubAdventuresAndEagle512728Engine.cubSettingsKeyFor("aubree"),
            CubAdventuresAndEagle512728Engine.cubSettingsKeyFor("chase"),
            SidelineGameVaultEngine.SETTINGS_KEY_GAMES_JSON,
        )
        val entriesJson = keysToInclude.mapNotNull { k ->
            val v = settings[k]
            if (v.isNullOrBlank()) null else "\"${Wave10JsonCodec.esc(k)}\":\"${Wave10JsonCodec.esc(v)}\""
        }.joinToString(",")
        return "{\"packetType\":\"GEIST_FAMILY_SCOUTING_V4\",\"exportedDate\":\"${LocalDate.now()}\",\"settings\":{$entriesJson}}"
    }

    fun isPrivateSettingKey(key: String): Boolean =
        key in PRIVATE_VAULT_SETTING_KEYS || key.startsWith("kiaGlovebox_")
}

// ============================================================================
// 7. PILLAR 7 — "ASK COMMAND CENTER" INSTANT QUERY BAR & 51-CLINIC ANALYTICS
// ============================================================================

data class InstantCommandAnswer(
    val headline: String,
    val detail: String,
    val targetTab: String, // "RHYTHM" | "CLOCK" | "COMMUTE" | "FAMILY" | "JOURNAL"
    val targetBadge: String,
)

data class ClinicCoverageAnalytics(
    val totalClinicsCount: Int,
    val coveredClinicsCount: Int,
    val coveragePercent: Int,
    val visitedClinicsWithCounts: List<Pair<ClinicEntity, Int>>,
    val unvisitedClinics: List<ClinicEntity>,
)

object AskCommandCenterAndAnalyticsEngine {

    fun compute51ClinicCoverage(
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
    ): ClinicCoverageAnalytics {
        val counts = HashMap<String, Int>()
        shifts.forEach { s ->
            if (s.clinicId.isNotBlank() && s.clinicId != "admin") {
                counts[s.clinicId] = (counts[s.clinicId] ?: 0) + 1
            }
        }
        // Also count any clinic punched in Time Clock that had no separate shift row on that date
        val shiftKeys = shifts.map { "${it.dateIso}|${it.clinicId}" }.toSet()
        timeEntries.forEach { t ->
            if (t.clinicId.isNotBlank() && t.clinicId != "admin" && "${t.dateIso}|${t.clinicId}" !in shiftKeys) {
                counts[t.clinicId] = (counts[t.clinicId] ?: 0) + 1
            }
        }

        val visited = clinics.mapNotNull { c ->
            val cnt = counts[c.id] ?: 0
            if (cnt > 0) c to cnt else null
        }.sortedByDescending { it.second }

        val unvisited = clinics.filter { (counts[it.id] ?: 0) == 0 }.sortedBy { it.name }
        val pct = if (clinics.isNotEmpty()) ((visited.size * 100.0) / clinics.size).toInt() else 0

        return ClinicCoverageAnalytics(
            totalClinicsCount = clinics.size,
            coveredClinicsCount = visited.size,
            coveragePercent = pct,
            visitedClinicsWithCounts = visited,
            unvisitedClinics = unvisited,
        )
    }

    fun answerQuery(
        rawQuery: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        playbooks: List<ClinicPlaybookEntity>,
        settings: Map<String, String>,
        today: LocalDate = LocalDate.now(),
    ): List<InstantCommandAnswer> {
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.length < 2) return emptyList()
        val out = ArrayList<InstantCommandAnswer>()

        // 1. Pay / Mileage / Holiday / Net check query
        if (listOf("pay", "wage", "hour", "check", "net", "pto", "holiday", "reimb", "mile").any { q.contains(it) }) {
            val biweekly = BiweeklyPayAuditEngine.evaluateCurrentAndPreviousPeriod(timeEntries, shifts, settings, today).first()
            val net = NetPayAndExpensePacketEngine.forecastPeriod(biweekly, settings)
            out.add(
                InstantCommandAnswer(
                    headline = "${biweekly.periodLabel}: ${CommuteMath.formatUsd(net.estimatedTotalCashInPocketUsd)} Est. Net + Expense",
                    detail = "Gross ${CommuteMath.formatUsd(biweekly.expectedGrossWagesUsd)} (${biweekly.regularHours}h + ${biweekly.overtimeHours}h OT + ${biweekly.paidLeaveHours}h Leave) -> Est. Net ${CommuteMath.formatUsd(net.estimatedNetTakeHomeWagesUsd)} + Expense Check ${CommuteMath.formatUsd(net.totalExpenseCheckUsd)}",
                    targetTab = "CLOCK",
                    targetBadge = "Time Clock & Pay",
                )
            )
        }

        // 2. Aubree / Chase / Eagle / Scoutbook query
        if (listOf("aubree", "chase", "eagle", "scoutbook", "rank", "badge", "camp", "por", "512").any { q.contains(it) }) {
            val aubreeLive = ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("aubree", settings, today)
            val chaseLive = ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("chase", settings, today)
            out.add(
                InstantCommandAnswer(
                    headline = "Aubree (${aubreeLive.currentRankName}: ${aubreeLive.earnedTotal}/21) · Chase (${chaseLive.currentRankName}: ${chaseLive.earnedTotal}/21)",
                    detail = "Aubree: ${aubreeLive.eagleRequiredEarned}/14 Eagle + ${aubreeLive.electiveEarned}/7 Elec, ${aubreeLive.porMonthsCompleted}/6m POR · Chase: ${chaseLive.eagleRequiredEarned}/14 Eagle + ${chaseLive.electiveEarned}/7 Elec",
                    targetTab = "FAMILY",
                    targetBadge = "Scoutbook & Eagle",
                )
            )
        }

        // 3. Kia / Oil / MPG / Glovebox query
        if (listOf("kia", "soul", "oil", "tire", "mpg", "gas", "fuel", "odo", "vin").any { q.contains(it) }) {
            vehicles.forEach { v ->
                val oilRem = (v.lastOilOdometer + v.oilIntervalMiles) - v.odometer
                val mpg = KiaGloveboxAndFuelEngine.computeMpgAnalytics(
                    KiaGloveboxAndFuelEngine.parseFuelLogs(settings[KiaGloveboxAndFuelEngine.SETTINGS_KEY_FUEL_JSON]),
                    v.id,
                )
                out.add(
                    InstantCommandAnswer(
                        headline = "${v.name}: ${String.format(Locale.US, "%,d", v.odometer)} mi · Oil in ${String.format(Locale.US, "%,d", oilRem)} mi",
                        detail = if (mpg.measuredMpg > 0.0) "Measured ${mpg.measuredMpg} MPG · Net ${CommuteMath.formatUsd(mpg.netProfitPerReimbMileUsd)}/reimb mi after gas" else "Inspection: ${v.inspectionDue.ifBlank { "—" }}",
                        targetTab = "COMMUTE",
                        targetBadge = "Kia Garage",
                    )
                )
            }
        }

        // 4. Tax / IRS $0.14 Scouting / Annual Dossier query
        if (listOf("tax", "irs", "0.14", "dossier", "wrapped", "annual").any { q.contains(it) }) {
            val irsRate = settings["scoutingIrsRatePerMile"]?.toDoubleOrNull() ?: 0.14
            val trips = Wave10JsonCodec.splitTopLevelObjects(settings["scoutingTaxTripsJson"])
            val mi = trips.sumOf { Wave10JsonCodec.getDouble(it, "roundTripMiles", 0.0) }
            out.add(
                InstantCommandAnswer(
                    headline = "IRS Scouting Volunteer Tax Log: ${String.format(Locale.US, "%.1f", mi)} mi (${CommuteMath.formatUsd(mi * irsRate)})",
                    detail = "${trips.size} volunteer trips @ $${String.format(Locale.US, "%.2f", irsRate)}/mi + 1-Tap Year-End PDF Dossier ready",
                    targetTab = "RHYTHM",
                    targetBadge = "Tax Dossier",
                )
            )
        }

        // 5. Clinic match across all 51 Dermatology Partners locations + Site Playbook
        val pbMap = playbooks.associateBy { it.clinicId }
        clinics.filter { c ->
            c.name.lowercase(Locale.US).contains(q) ||
                c.address.lowercase(Locale.US).contains(q) ||
                pbMap[c.id]?.providerPrefs?.lowercase(Locale.US)?.contains(q) == true
        }.take(4).forEach { c ->
            val rt = CommuteMath.roundTripMiles(c.oneWayMiles)
            val reimbUsd = CommuteMath.reimbursementDollars(rt, CommuteMath.DEFAULT_DEDUCTION_MILES, CommuteMath.DEFAULT_RATE_PER_MILE, c.id)
            val pb = pbMap[c.id]
            out.add(
                InstantCommandAnswer(
                    headline = "${c.name} (${c.state}) · ${rt} mi RT · ${if (reimbUsd > 0) CommuteMath.formatUsd(reimbUsd) else "$0 Local"}",
                    detail = listOfNotNull(
                        "~${c.estDriveMinutes}m 1-way",
                        pb?.providerPrefs?.takeIf { it.isNotBlank() }?.let { "Prefs: ${it.take(55)}" },
                        pb?.doorCodes?.takeIf { it.isNotBlank() }?.let { "Door code saved ✓" },
                    ).joinToString(" · "),
                    targetTab = "COMMUTE",
                    targetBadge = "Clinic & Playbook",
                )
            )
        }

        return out.take(6)
    }
}
