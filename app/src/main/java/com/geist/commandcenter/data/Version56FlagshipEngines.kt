package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

// ============================================================================
// GEIST COMMAND CENTER — WAVE 4 (v5.6.0): DEEP SCOUTING AMERICA MASTERY
// Pure-Kotlin Offline Engines (Zero org.json dependency for 100% JVM JUnit +
// 1:1 Web PWA & Alyssa iPhone 15 Plus JSON compatibility):
//   1. [Scouting -> Kids]     EaglePalmSimulatorEngine
//   2. [Scouting -> Kids]     OaAndNationalOutdoorEligibilityEngine
//   3. [Scouting -> 18 Badges] MultiScoutWorkshopEngine
//   4. [Scouting -> 18 Badges] BadgeCounselorTeachingNotesEngine
//   5. [Scouting -> Frontier]  FrontierKey3AndRecharterEngine
//   6. [Scouting -> Kids]     CourtOfHonorRecognitionEngine
// ============================================================================

// ============================================================================
// 1. AUTOMATIC EAGLE PALM SIMULATOR (SCOUTING -> KIDS)
// ============================================================================

data class EaglePalmLadderStep(
    val totalBadgesTarget: Int,
    val palmNumber: Int,
    val wearingComboLabel: String,
    val reachedActual: Boolean,
    val reachedSimulated: Boolean,
)

data class EaglePalmSimulationReport(
    val scoutKey: String,
    val scoutName: String,
    val currentRankName: String,
    val isEagleAlreadyEarned: Boolean,
    val actualCompletedBadges: Int,
    val inProgressBadges: Int,
    val whatIfExtraBadges: Int,
    val simulatedTotalBadges: Int,
    val extraBadgesBeyond21: Int,
    val palmsEarnedCount: Int,
    val instantEagleBorPalmsCount: Int,
    val silverPins: Int,
    val goldPins: Int,
    val bronzePins: Int,
    val pinWearingLabel: String,
    val nextPalmTargetBadges: Int,
    val badgesNeededForNextPalm: Int,
    val ladderSteps: List<EaglePalmLadderStep>,
)

object EaglePalmSimulatorEngine {
    fun settingKeyExtra(scoutKey: String): String = "v56EaglePalmExtra_${scoutKey.lowercase(Locale.US)}"

    /**
     * Scouting America Eagle Palm pin-combination rule:
     * Wear the fewest devices representing total extra badges beyond 21:
     *   Silver Palm = 15 badges (3 Palms)
     *   Gold Palm   = 10 badges (2 Palms)
     *   Bronze Palm =  5 badges (1 Palm)
     */
    fun computePinCombination(palmsCount: Int): Triple<Int, Int, Int> {
        val clamped = palmsCount.coerceAtLeast(0)
        val silver = clamped / 3
        val rem = clamped % 3
        val gold = if (rem == 2) 1 else 0
        val bronze = if (rem == 1) 1 else 0
        return Triple(silver, gold, bronze)
    }

    fun formatPinCombination(silver: Int, gold: Int, bronze: Int): String {
        val parts = ArrayList<String>()
        if (silver > 0) parts += if (silver == 1) "1 Silver Palm" else "$silver Silver Palms"
        if (gold > 0) parts += if (gold == 1) "1 Gold Palm" else "$gold Gold Palms"
        if (bronze > 0) parts += if (bronze == 1) "1 Bronze Palm" else "$bronze Bronze Palms"
        return if (parts.isEmpty()) "No Eagle Palms yet (first Bronze Palm at 26 badges)" else parts.joinToString(" + ")
    }

    fun simulate(
        profile: ScoutbookYouthProfile,
        whatIfExtraBadges: Int = 0,
        today: LocalDate = LocalDate.now(),
    ): EaglePalmSimulationReport {
        val audit = ScoutbookPlusYouthEngine.calculateAudit(profile, today)
        val completed = profile.meritBadges.count {
            it.status == "COMPLETED" || it.status == "AWARDED"
        }
        val inProgress = profile.meritBadges.count { it.status == "IN_PROGRESS" }
        val extraClamped = whatIfExtraBadges.coerceIn(0, 30)
        val simulatedTotal = completed + extraClamped
        val extraBeyond21 = (simulatedTotal - 21).coerceAtLeast(0)
        val palmsCount = extraBeyond21 / 5

        val eagleRank = profile.ranks.firstOrNull { it.rankId == "eagle" }
        val isEagleEarned = eagleRank != null &&
            (eagleRank.status == "EARNED" || eagleRank.status == "AWARDED" || eagleRank.earnedDateIso.isNotBlank())

        // Scouting America Instant Palm policy: all 5-badge blocks beyond 21 completed before Eagle BOR
        // are awarded immediately at the Eagle Board of Review without a 3-month wait.
        val eagleBorDate = eagleRank?.earnedDateIso.orEmpty()
        val badgesPriorToEagleBor = if (!isEagleEarned || eagleBorDate.isBlank()) {
            simulatedTotal
        } else {
            profile.meritBadges.count { mb ->
                (mb.status == "COMPLETED" || mb.status == "AWARDED") &&
                    (mb.completedDateIso.isBlank() || mb.completedDateIso <= eagleBorDate)
            }
        }
        val instantPalms = ((badgesPriorToEagleBor - 21).coerceAtLeast(0)) / 5

        val (silver, gold, bronze) = computePinCombination(palmsCount)
        val pinLabel = formatPinCombination(silver, gold, bronze)

        val nextPalmTarget = 21 + ((palmsCount + 1) * 5)
        val neededForNext = (nextPalmTarget - simulatedTotal).coerceAtLeast(0)

        val maxPalmStep = (palmsCount + 2).coerceIn(5, 10)
        val ladder = (1..maxPalmStep).map { pNum ->
            val target = 21 + pNum * 5
            val (s, g, b) = computePinCombination(pNum)
            EaglePalmLadderStep(
                totalBadgesTarget = target,
                palmNumber = pNum,
                wearingComboLabel = formatPinCombination(s, g, b),
                reachedActual = completed >= target,
                reachedSimulated = simulatedTotal >= target,
            )
        }

        return EaglePalmSimulationReport(
            scoutKey = profile.scoutKey,
            scoutName = profile.displayName,
            currentRankName = audit.currentRankName,
            isEagleAlreadyEarned = isEagleEarned,
            actualCompletedBadges = completed,
            inProgressBadges = inProgress,
            whatIfExtraBadges = extraClamped,
            simulatedTotalBadges = simulatedTotal,
            extraBadgesBeyond21 = extraBeyond21,
            palmsEarnedCount = palmsCount,
            instantEagleBorPalmsCount = instantPalms,
            silverPins = silver,
            goldPins = gold,
            bronzePins = bronze,
            pinWearingLabel = pinLabel,
            nextPalmTargetBadges = nextPalmTarget,
            badgesNeededForNextPalm = neededForNext,
            ladderSteps = ladder,
        )
    }
}

// ============================================================================
// 2. ORDER OF THE ARROW (OA) & NATIONAL OUTDOOR AWARDS (NOA) TRACKER
//    Kittatinny Lodge #5 · Hawk Mountain Council #528
// ============================================================================

data class NoaSegmentProgress(
    val segmentId: String, // "camping" | "hiking" | "conservation"
    val title: String,
    val requiredBadgeLabel: String,
    val hasRequiredBadge: Boolean,
    val currentMetric: Double,
    val targetMetric: Double,
    val unitLabel: String,
    val goldDevicesEarned: Int,
    val isSegmentEarned: Boolean,
)

data class OaAndNoaEligibilityReport(
    val scoutKey: String,
    val scoutName: String,
    val lodgeLabel: String,
    val currentOaStatus: String,
    val isFirstClassOrHigher: Boolean,
    val hasLongTerm5NightCamp2Yr: Boolean,
    val longTermCountedNights2Yr: Int,
    val shortTermTentNights2Yr: Int,
    val totalQualifyingOaNights2Yr: Int,
    val oaNightsRemaining: Int,
    val isOaElectionEligible: Boolean,
    val oaStatusSummary: String,
    val noaSegments: List<NoaSegmentProgress>,
)

object OaAndNationalOutdoorEligibilityEngine {
    const val DEFAULT_LODGE_LABEL = "Kittatinny Lodge #5 · Hawk Mountain Council #528"
    private val FIRST_CLASS_PLUS_IDS = setOf("first-class", "star", "life", "eagle")

    fun normalizeLodgeName(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isBlank() || trimmed.contains("Witauchsoman", ignoreCase = true)) {
            DEFAULT_LODGE_LABEL
        } else {
            trimmed
        }
    }

    fun evaluate(
        profile: ScoutbookYouthProfile,
        todayIso: String = LocalDate.now().toString(),
    ): OaAndNoaEligibilityReport {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val cutoff2YrIso = today.minusDays(730).toString()

        val isFirstClassPlus = profile.ranks.any { r ->
            r.rankId in FIRST_CLASS_PLUS_IDS &&
                (r.status == "EARNED" || r.status == "AWARDED" || r.earnedDateIso.isNotBlank())
        }

        // OA Youth Election Camping Rule:
        // 15 nights of Scout camping within the rolling 2 years (730 days) prior to election,
        // including ONE, and no more than one, long-term camp consisting of at least 5 consecutive nights
        // (up to 5 nights credited from that long-term camp, remainder must be short-term camping nights).
        val tripsIn2Yr = profile.campingTrips.filter { trip ->
            trip.startDateIso.isBlank() || (trip.startDateIso >= cutoff2YrIso && trip.startDateIso <= todayIso)
        }
        val qualifyingLongTermTrips = tripsIn2Yr.filter { trip ->
            trip.isLongTermSummerCamp && trip.totalNights >= 5
        }
        val hasLongTerm5Night = qualifyingLongTermTrips.isNotEmpty()
        val longTermCounted = if (hasLongTerm5Night) 5 else 0

        val shortTermTent2Yr = tripsIn2Yr
            .filterNot { it.isLongTermSummerCamp }
            .sumOf { it.tentNights.coerceAtLeast(0) }

        val qualifyingOaNights = longTermCounted + shortTermTent2Yr
        val oaRemaining = (15 - qualifyingOaNights).coerceAtLeast(0)
        val oaEligible = isFirstClassPlus && hasLongTerm5Night && qualifyingOaNights >= 15

        val lodge = normalizeLodgeName(profile.oaLodgeName)
        val oaStatus = profile.oaStatus.ifBlank { "Not Yet Elected" }
        val oaSummary = when {
            profile.oaStatus in setOf("Ordeal", "Brotherhood", "Vigil", "Candidate") ->
                "Active Arrowman (${profile.oaStatus}) · $lodge"
            oaEligible ->
                "Election-Ready for Unit OA Election ($qualifyingOaNights/15 qualifying 2-yr nights + First Class+)"
            else -> buildList {
                if (!isFirstClassPlus) add("Needs First Class rank")
                if (!hasLongTerm5Night) add("Needs 1 long-term camp (5+ nights)")
                if (oaRemaining > 0) add("Needs $oaRemaining more 2-yr camping night(s)")
            }.joinToString(" · ")
        }

        // Completed Merit Badges normalized lookup for National Outdoor Awards
        val completedBadgeIds = profile.meritBadges
            .filter { it.status == "COMPLETED" || it.status == "AWARDED" }
            .flatMap { listOf(it.badgeId.lowercase(Locale.US), it.badgeName.lowercase(Locale.US)) }
            .toSet()

        fun hasAnyBadge(vararg keys: String): Boolean =
            keys.any { k -> completedBadgeIds.any { it == k || it.contains(k) } }

        // 1. NOA Camping Segment: First Class+ + Camping MB + 25 total camping nights (+ Gold device per 25 extra)
        val totalCampingNights = profile.campingTrips.sumOf { it.totalNights }.toDouble()
        val hasCampingMb = hasAnyBadge("camping")
        val campingEarned = isFirstClassPlus && hasCampingMb && totalCampingNights >= 25.0
        val campingGold = if (campingEarned && totalCampingNights >= 50.0) {
            ((totalCampingNights - 25.0) / 25.0).toInt()
        } else 0

        // 2. NOA Hiking Segment: First Class+ + Hiking OR Backpacking MB + 100 hiking miles (+ Gold device per 100 extra)
        val totalHikeMiles = Math.round(profile.hikes.sumOf { it.miles.coerceAtLeast(0.0) } * 10.0) / 10.0
        val hasHikingOrBackpackingMb = hasAnyBadge("hiking", "backpacking")
        val hikingEarned = isFirstClassPlus && hasHikingOrBackpackingMb && totalHikeMiles >= 100.0
        val hikingGold = if (hikingEarned && totalHikeMiles >= 200.0) {
            ((totalHikeMiles - 100.0) / 100.0).toInt()
        } else 0

        // 3. NOA Conservation Segment: First Class+ + Env Science / Sustainability / Soil & Water + 25 conservation hrs
        val conservationHours = Math.round(
            profile.serviceProjects.filter { it.isConservation }.sumOf { it.hours.coerceAtLeast(0.0) } * 10.0
        ) / 10.0
        val hasConservationMb = hasAnyBadge(
            "environmental-science",
            "environmental science",
            "sustainability",
            "soil-and-water-conservation",
            "soil and water",
        )
        val conservationEarned = isFirstClassPlus && hasConservationMb && conservationHours >= 25.0
        val conservationGold = if (conservationEarned && conservationHours >= 50.0) {
            ((conservationHours - 25.0) / 25.0).toInt()
        } else 0

        val segments = listOf(
            NoaSegmentProgress(
                segmentId = "camping",
                title = "NOA Camping Segment",
                requiredBadgeLabel = "Camping MB",
                hasRequiredBadge = hasCampingMb,
                currentMetric = totalCampingNights,
                targetMetric = 25.0,
                unitLabel = "nights",
                goldDevicesEarned = campingGold,
                isSegmentEarned = campingEarned,
            ),
            NoaSegmentProgress(
                segmentId = "hiking",
                title = "NOA Hiking Segment",
                requiredBadgeLabel = "Hiking or Backpacking MB",
                hasRequiredBadge = hasHikingOrBackpackingMb,
                currentMetric = totalHikeMiles,
                targetMetric = 100.0,
                unitLabel = "miles",
                goldDevicesEarned = hikingGold,
                isSegmentEarned = hikingEarned,
            ),
            NoaSegmentProgress(
                segmentId = "conservation",
                title = "NOA Conservation Segment",
                requiredBadgeLabel = "Env. Science / Sustainability / Soil & Water MB",
                hasRequiredBadge = hasConservationMb,
                currentMetric = conservationHours,
                targetMetric = 25.0,
                unitLabel = "hrs",
                goldDevicesEarned = conservationGold,
                isSegmentEarned = conservationEarned,
            ),
        )

        return OaAndNoaEligibilityReport(
            scoutKey = profile.scoutKey,
            scoutName = profile.displayName,
            lodgeLabel = lodge,
            currentOaStatus = oaStatus,
            isFirstClassOrHigher = isFirstClassPlus,
            hasLongTerm5NightCamp2Yr = hasLongTerm5Night,
            longTermCountedNights2Yr = longTermCounted,
            shortTermTentNights2Yr = shortTermTent2Yr,
            totalQualifyingOaNights2Yr = qualifyingOaNights,
            oaNightsRemaining = oaRemaining,
            isOaElectionEligible = oaEligible,
            oaStatusSummary = oaSummary,
            noaSegments = segments,
        )
    }
}

// ============================================================================
// 3. MULTI-SCOUT MIDWAY / TROOP WORKSHOP MODE (SCOUTING -> 18 BADGES)
// ============================================================================

data class WorkshopScoutEntry(
    val id: String,
    val scoutName: String,
    val troopNumber: String,
    val completedReqPipe: String = "", // e.g. "Req 1||Req 2||Req 5a"
    val notes: String = "",
) {
    fun completedReqSet(): Set<String> =
        completedReqPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

data class MultiScoutWorkshopRoster(
    val id: String,
    val workshopTitle: String,
    val badgeId: String,
    val badgeName: String,
    val dateIso: String,
    val location: String,
    val twoDeepAdultPartner: String,
    val reqColumnsPipe: String, // e.g. "Req 1||Req 2||Req 3||Req 4||Req 5"
    val scouts: List<WorkshopScoutEntry> = emptyList(),
) {
    fun reqColumns(): List<String> =
        reqColumnsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Req 1", "Req 2", "Req 3", "Req 4", "Req 5") }
}

object MultiScoutWorkshopEngine {
    const val SETTINGS_KEY = "v56WorkshopRosters"

    fun defaultColumnsForBadge(badge: MeritBadgeEntity?): List<String> {
        val prereqTokens = badge?.prerequisitesPipe
            ?.split("||")
            ?.mapNotNull { line ->
                val prefix = line.substringBefore(":").trim()
                prefix.takeIf { it.isNotBlank() && it.length <= 18 }
            }
            .orEmpty()
        val base = listOf("Req 1", "Req 2", "Req 3", "Req 4", "Req 5")
        return (prereqTokens + base).distinct().take(6)
    }

    fun toggleScoutRequirement(
        roster: MultiScoutWorkshopRoster,
        scoutId: String,
        reqLabel: String,
    ): MultiScoutWorkshopRoster {
        val cleanReq = reqLabel.trim()
        val updatedScouts = roster.scouts.map { s ->
            if (s.id != scoutId) s else {
                val cur = s.completedReqSet().toMutableSet()
                if (!cur.add(cleanReq)) cur.remove(cleanReq)
                s.copy(completedReqPipe = cur.joinToString("||"))
            }
        }
        return roster.copy(scouts = updatedScouts)
    }

    fun markRequirementForAllScouts(
        roster: MultiScoutWorkshopRoster,
        reqLabel: String,
    ): MultiScoutWorkshopRoster {
        val cleanReq = reqLabel.trim()
        val allHaveIt = roster.scouts.isNotEmpty() && roster.scouts.all { cleanReq in it.completedReqSet() }
        val updatedScouts = roster.scouts.map { s ->
            val cur = s.completedReqSet().toMutableSet()
            if (allHaveIt) cur.remove(cleanReq) else cur.add(cleanReq)
            s.copy(completedReqPipe = cur.joinToString("||"))
        }
        return roster.copy(scouts = updatedScouts)
    }

    fun buildAdvancementChairSummary(
        roster: MultiScoutWorkshopRoster,
        counselorName: String = "Chad Geist",
        councilLabel: String = "Frontier District · Hawk Mountain Council #528",
    ): String {
        val cols = roster.reqColumns()
        val completeScouts = roster.scouts.filter { s -> cols.all { it in s.completedReqSet() } }
        val partialScouts = roster.scouts.filterNot { s -> cols.all { it in s.completedReqSet() } }

        return buildString {
            appendLine("=== MERIT BADGE WORKSHOP SIGN-OFF SUMMARY (YPT TWO-DEEP) ===")
            appendLine("Event: ${roster.workshopTitle}")
            appendLine("Merit Badge: ${roster.badgeName} | Date: ${roster.dateIso}")
            appendLine("Location: ${roster.location.ifBlank { "Group Workshop" }}")
            appendLine("Counselor: $counselorName ($councilLabel)")
            appendLine("YPT Two-Deep Adult / Unit Leader Present: ${roster.twoDeepAdultPartner.ifBlank { "2nd Registered Adult On-Site" }}")
            appendLine("Requirements Covered: ${cols.joinToString(", ")}")
            appendLine()
            appendLine("COMPLETED BLUE CARDS (${completeScouts.size}):")
            if (completeScouts.isEmpty()) {
                appendLine("  • None yet (partials listed below)")
            } else {
                completeScouts.forEach { s ->
                    appendLine("  • ${s.scoutName} (${s.troopNumber.ifBlank { "Troop" }}) — COMPLETE (${cols.joinToString(", ")})")
                }
            }
            appendLine()
            appendLine("PARTIAL BLUE CARDS (${partialScouts.size}):")
            if (partialScouts.isEmpty()) {
                appendLine("  • None — all participating Scouts completed workshop requirements!")
            } else {
                partialScouts.forEach { s ->
                    val done = cols.filter { it in s.completedReqSet() }
                    val open = cols.filterNot { it in s.completedReqSet() }
                    appendLine(
                        "  • ${s.scoutName} (${s.troopNumber.ifBlank { "Troop" }}) — Signed off: ${done.joinToString(", ").ifBlank { "Attendance" }} | Remaining: ${open.joinToString(", ")}"
                    )
                }
            }
            appendLine()
            append("Please CC parent/guardian and unit leader on all replies per Scouting America YPT.")
        }
    }

    fun buildScoutbookBatchCsv(roster: MultiScoutWorkshopRoster): String {
        val cols = roster.reqColumns()
        return buildString {
            appendLine("Scout Name,Troop,Merit Badge,Date,Status,Signed Requirements,Remaining Requirements")
            roster.scouts.forEach { s ->
                val done = cols.filter { it in s.completedReqSet() }
                val open = cols.filterNot { it in s.completedReqSet() }
                val status = if (open.isEmpty() && cols.isNotEmpty()) "Completed" else "Partial"
                fun csvSafe(v: String) = "\"${v.replace("\"", "\"\"")}\""
                appendLine(
                    listOf(
                        csvSafe(s.scoutName),
                        csvSafe(s.troopNumber),
                        csvSafe(roster.badgeName),
                        csvSafe(roster.dateIso),
                        csvSafe(status),
                        csvSafe(done.joinToString("; ")),
                        csvSafe(open.joinToString("; ")),
                    ).joinToString(",")
                )
            }
        }.trimEnd()
    }

    fun parseRosters(rawJson: String?): List<MultiScoutWorkshopRoster> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val header = obj.substringBefore("\"scouts\":").ifBlank { obj }
            val title = Wave10JsonCodec.getString(header, "workshopTitle", "")
            val badgeId = Wave10JsonCodec.getString(header, "badgeId", "")
            if (title.isBlank() && badgeId.isBlank()) return@mapNotNull null
            val scoutsArrRaw = extractNestedArrayRaw(obj, "scouts")
            val scouts = Wave10JsonCodec.splitTopLevelObjects(scoutsArrRaw).mapNotNull { sObj ->
                val name = Wave10JsonCodec.getString(sObj, "scoutName", "")
                if (name.isBlank()) null else WorkshopScoutEntry(
                    id = Wave10JsonCodec.getString(sObj, "id", "").ifBlank { UUID.randomUUID().toString() },
                    scoutName = name,
                    troopNumber = Wave10JsonCodec.getString(sObj, "troopNumber", ""),
                    completedReqPipe = Wave10JsonCodec.getString(sObj, "completedReqPipe", ""),
                    notes = Wave10JsonCodec.getString(sObj, "notes", ""),
                )
            }
            MultiScoutWorkshopRoster(
                id = Wave10JsonCodec.getString(header, "id", "").ifBlank { UUID.randomUUID().toString() },
                workshopTitle = title.ifBlank { "Merit Badge Workshop" },
                badgeId = badgeId.ifBlank { "first-aid" },
                badgeName = Wave10JsonCodec.getString(header, "badgeName", "").ifBlank { "First Aid" },
                dateIso = Wave10JsonCodec.getString(header, "dateIso", ""),
                location = Wave10JsonCodec.getString(header, "location", ""),
                twoDeepAdultPartner = Wave10JsonCodec.getString(header, "twoDeepAdultPartner", ""),
                reqColumnsPipe = Wave10JsonCodec.getString(header, "reqColumnsPipe", ""),
                scouts = scouts,
            )
        }
    }

    fun encodeRosters(list: List<MultiScoutWorkshopRoster>): String =
        list.joinToString(",", "[", "]") { r ->
            val scoutsJson = r.scouts.joinToString(",", "[", "]") { s ->
                "{\"id\":\"${Wave10JsonCodec.esc(s.id)}\"," +
                    "\"scoutName\":\"${Wave10JsonCodec.esc(s.scoutName)}\"," +
                    "\"troopNumber\":\"${Wave10JsonCodec.esc(s.troopNumber)}\"," +
                    "\"completedReqPipe\":\"${Wave10JsonCodec.esc(s.completedReqPipe)}\"," +
                    "\"notes\":\"${Wave10JsonCodec.esc(s.notes)}\"}"
            }
            "{\"id\":\"${Wave10JsonCodec.esc(r.id)}\"," +
                "\"workshopTitle\":\"${Wave10JsonCodec.esc(r.workshopTitle)}\"," +
                "\"badgeId\":\"${Wave10JsonCodec.esc(r.badgeId)}\"," +
                "\"badgeName\":\"${Wave10JsonCodec.esc(r.badgeName)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(r.dateIso)}\"," +
                "\"location\":\"${Wave10JsonCodec.esc(r.location)}\"," +
                "\"twoDeepAdultPartner\":\"${Wave10JsonCodec.esc(r.twoDeepAdultPartner)}\"," +
                "\"reqColumnsPipe\":\"${Wave10JsonCodec.esc(r.reqColumnsPipe)}\"," +
                "\"scouts\":$scoutsJson}"
        }
}

internal fun extractNestedArrayRaw(parentObj: String, key: String): String {
    val needle = "\"$key\""
    val idx = parentObj.indexOf(needle)
    if (idx < 0) return ""
    val colon = parentObj.indexOf(':', idx + needle.length)
    if (colon < 0) return ""
    val openBracket = parentObj.indexOf('[', colon + 1)
    if (openBracket < 0) return ""
    var depth = 0
    var inStr = false
    var esc = false
    for (i in openBracket until parentObj.length) {
        val ch = parentObj[i]
        if (esc) {
            esc = false
            continue
        }
        if (ch == '\\') {
            esc = true
            continue
        }
        if (ch == '"') {
            inStr = !inStr
            continue
        }
        if (!inStr) {
            if (ch == '[') depth++
            else if (ch == ']') {
                depth--
                if (depth == 0) return parentObj.substring(openBracket, i + 1)
            }
        }
    }
    return ""
}

// ============================================================================
// 4. PER-BADGE COUNSELOR TEACHING NOTES & BERKS COUNTY EXAMPLES (18 BADGES)
// ============================================================================

data class BuiltInBerksBadgeGuide(
    val badgeId: String,
    val badgeName: String,
    val berksLocalExample: String,
    val discussionHookQuestion: String,
    val recommendedDemoGear: String,
)

data class CustomBadgeTeachingNote(
    val badgeId: String,
    val customTalkingPoints: String = "",
    val demoGearChecklist: String = "",
    val favoriteLocalSpot: String = "",
)

object BadgeCounselorTeachingNotesEngine {
    const val SETTINGS_KEY = "v56BadgeTeachingNotes"

    val BERKS_GUIDES_18: List<BuiltInBerksBadgeGuide> = listOf(
        BuiltInBerksBadgeGuide(
            badgeId = "first-aid",
            badgeName = "First Aid",
            berksLocalExample = "Trail ankle/bleeding triage at French Creek State Park or Hay Creek where EMS response takes 15–25 minutes; real CCMA wound-care & infection-control habits (Zero-PHI).",
            discussionHookQuestion = "If a patrol mate slips on wet rocks 2 miles down Hopewell Trail, what are your first 60 seconds of scene safety and primary assessment?",
            recommendedDemoGear = "Patrol first-aid kit, SAM splint, triangular cravats, trauma gauze, nitrile gloves, CPR pocket mask",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "emergency-preparedness",
            badgeName = "Emergency Preparedness",
            berksLocalExample = "Schuylkill River flood zones around Birdsboro/Douglassville, PA winter ice-storm power outages, and Berks County DES alert mobilization.",
            discussionHookQuestion = "If an ice storm knocks out power in Birdsboro for 72 hours in January, how does your family heat, hydrate, and check on older neighbors?",
            recommendedDemoGear = "72-hour family go-bag, NOAA weather radio, headlamp, local Berks evacuation & rally-point map",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "lifesaving",
            badgeName = "Lifesaving",
            berksLocalExample = "Reach-Throw-Row-Go rescue ladder at Hawk Mountain Scout Reservation waterfront or local community pool.",
            discussionHookQuestion = "Why do trained rescuers always try Reach and Throw before entering the water — even when they are strong swimmers?",
            recommendedDemoGear = "Throw bag / ring buoy, rescue tube, reaching pole, BSA Safe Swim Defense & Buddy Board visual",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "personal-fitness",
            badgeName = "Personal Fitness",
            berksLocalExample = "Connecting 12-week progressive logs to spring/fall Berks youth sports training or hiking Blue Mountain / Pinnacle trails.",
            discussionHookQuestion = "Which baseline number changed the most between Week 1 and Week 12, and what habit kept you consistent on busy school weeks?",
            recommendedDemoGear = "Stopwatch, sit-and-reach tape measure, 12-week fitness log template, MyPlate nutrition guide",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "communication",
            badgeName = "Communication",
            berksLocalExample = "Attending a Birdsboro Borough Council or Daniel Boone / Twin Valley School Board meeting (Req 5) and scripting a Troop Court of Honor (Req 8).",
            discussionHookQuestion = "At the public meeting you attended, how did the strongest speaker make their point respectfully in under 3 minutes?",
            recommendedDemoGear = "Sample Court of Honor emcee script, 5-minute speech timer cards, public-meeting note sheet",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "family-life",
            badgeName = "Family Life",
            berksLocalExample = "Building a 90-day chore routine that genuinely helps parents during busy sports/clinic weeks and running a Sunday Family Meeting.",
            discussionHookQuestion = "What was one family project where working together went smoother than expected — and one chore that took real discipline to keep up for 90 days?",
            recommendedDemoGear = "90-day duty tracker sheet, sample family council agenda card",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "healthcare-professions",
            badgeName = "Healthcare Professions",
            berksLocalExample = "Outpatient care team walkthrough (CCMA, RN, PA-C, NP, MD/DO, Mohs histotech) across PA specialty clinics — 100% Zero-PHI career overview.",
            discussionHookQuestion = "How many different healthcare professionals touch a single clinic visit before and after the physician walks into the exam room?",
            recommendedDemoGear = "Blood pressure cuff & stethoscope, sterile instrument tray visual (unopened), PA credential/licensing pathway chart",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "disabilities-awareness",
            badgeName = "Disabilities Awareness",
            berksLocalExample = "People-first respectful language and hands-on ADA ramp, doorway, and restroom accessibility audit at a Berks school, church, or troop meeting hall.",
            discussionHookQuestion = "What barrier did you spot in a building you walk into every week that you had never noticed before your accessibility audit?",
            recommendedDemoGear = "Tape measure for ADA 32\"/36\" doorway & ramp-slope checks, accessibility audit worksheet",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "athletics",
            badgeName = "Athletics",
            berksLocalExample = "Tying BICYFL youth football, baseball, softball, or track conditioning into structured 4-month improvement benchmarks.",
            discussionHookQuestion = "How do proper warmup, hydration, and sportsmanship show leadership when a game isn't going your team's way?",
            recommendedDemoGear = "Agility cones, stopwatch, 4-month progressive athletic training log",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "artificial-intelligence",
            badgeName = "Artificial Intelligence",
            berksLocalExample = "How AI models predict tokens, spotting hallucinations with primary sources, school academic honesty, and keeping youth/Scout PII private.",
            discussionHookQuestion = "Where did an AI tool save time in your project — and where did you catch it confidently making something up that you had to fact-check?",
            recommendedDemoGear = "Offline prompt-verification comparison cards, privacy/PII redaction checklist",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "astronomy",
            badgeName = "Astronomy",
            berksLocalExample = "Dark-sky stargazing at French Creek State Park / Hopewell Furnace or Blue Mountain ridge away from Reading/422 glare.",
            discussionHookQuestion = "How do you use the Big Dipper's pointer stars to find Polaris and orient yourself without a compass at camp?",
            recommendedDemoGear = "Red-lens night flashlight, planisphere star wheel, binoculars, 4-night Moon phase sketch cards",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "space-exploration",
            badgeName = "Space Exploration",
            berksLocalExample = "NAR Model Rocket Safety Code check & wind-drift recovery setup on an open Berks field, plus Artemis & GPS satellite applications.",
            discussionHookQuestion = "Why does a model rocket need its center of pressure behind its center of gravity before you ever press the launch button?",
            recommendedDemoGear = "Demo model rocket (fins/parachute/engine mount cutaway), NAR Safety Code checklist",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "competitive-gaming",
            badgeName = "Competitive Gaming",
            berksLocalExample = "Shot-calling teamwork, handling 'tilt' with Scout Law sportsmanship, healthy sleep/homework guardrails, and online Personal Safety.",
            discussionHookQuestion = "How is calm callout communication in a close match similar to leading a patrol when dinner is running late in the rain?",
            recommendedDemoGear = "Healthy play & screen-balance planner, team comms & sportsmanship rubric",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "geocaching",
            badgeName = "Geocaching",
            berksLocalExample = "Lat/Lon waypoint navigation and Cache In Trash Out (CITO) stewardship at French Creek State Park, Antietam Lake, or Schuylkill River Trail.",
            discussionHookQuestion = "Why does Leave No Trace matter when 50 geocachers look for the same hidden container off a wooded trail?",
            recommendedDemoGear = "Sample ammo-can / bison-tube cache containers, Rite-in-the-Rain logbook, handheld GPS / compass, CITO trash bags",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "journalism",
            badgeName = "Journalism",
            berksLocalExample = "Covering a Frontier District Camporee, Borough event, or high-school game using 5 W's, primary quotes, and Reading/Berks local newsroom standards.",
            discussionHookQuestion = "What is the difference between a verified eyewitness fact, an attributed quote, and an editorial opinion?",
            recommendedDemoGear = "Reporter steno pad, inverted-pyramid lead worksheet, local print/digital article samples",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "music",
            badgeName = "Music",
            berksLocalExample = "Connecting school concert/marching band rehearsals, bugling at camp colors, or leading acampfire song for Req 3 & Req 4.",
            discussionHookQuestion = "When teaching a rhythm or song to younger Scouts, how do you break it down so everyone joins in confidently?",
            recommendedDemoGear = "Metronome / tuner app, traditional instrument family chart, troop campfire song sheet",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "american-labor",
            badgeName = "American Labor",
            berksLocalExample = "From Hopewell Furnace ironworkers and Reading Railroad shops to modern PA skilled trades, healthcare safety (OSHA), and fair workplace standards.",
            discussionHookQuestion = "How did workplace safety rules we take for granted today — like eye protection, break times, and youth hour limits — come into law?",
            recommendedDemoGear = "Hopewell/Reading industrial timeline card, OSHA PPE examples, interview question guide",
        ),
        BuiltInBerksBadgeGuide(
            badgeId = "truck-transportation",
            badgeName = "Truck Transportation",
            berksLocalExample = "I-78, US-422, US-222, and PA Turnpike distribution hubs across Berks & Lehigh Valley — supply chains, CDL pre-trip checks, and tractor-trailer 'No-Zone' blind spots.",
            discussionHookQuestion = "When you start driving on US-422 or I-78, where are the four 'No-Zone' blind spots around an 80,000-lb tractor-trailer?",
            recommendedDemoGear = "Tractor-trailer No-Zone blind-spot diagram, PA freight corridor map, sample pre-trip inspection checklist",
        ),
    )

    fun guideForBadge(badgeId: String): BuiltInBerksBadgeGuide =
        BERKS_GUIDES_18.firstOrNull { it.badgeId == badgeId }
            ?: BuiltInBerksBadgeGuide(
                badgeId = badgeId,
                badgeName = badgeId,
                berksLocalExample = "Connect requirements to local Berks County / Hawk Mountain Council #528 hands-on Scout experiences.",
                discussionHookQuestion = "What real-world skill from this badge will help your patrol or household this month?",
                recommendedDemoGear = "Current Merit Badge pamphlet, blue card, and hands-on demonstration items",
            )

    fun parseCustomNotes(rawJson: String?): Map<String, CustomBadgeTeachingNote> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val bid = Wave10JsonCodec.getString(obj, "badgeId", "")
            if (bid.isBlank()) null else bid to CustomBadgeTeachingNote(
                badgeId = bid,
                customTalkingPoints = Wave10JsonCodec.getString(obj, "customTalkingPoints", ""),
                demoGearChecklist = Wave10JsonCodec.getString(obj, "demoGearChecklist", ""),
                favoriteLocalSpot = Wave10JsonCodec.getString(obj, "favoriteLocalSpot", ""),
            )
        }.toMap()
    }

    fun encodeCustomNotes(notesMap: Map<String, CustomBadgeTeachingNote>): String =
        notesMap.values
            .filter {
                it.customTalkingPoints.isNotBlank() ||
                    it.demoGearChecklist.isNotBlank() ||
                    it.favoriteLocalSpot.isNotBlank()
            }
            .joinToString(",", "[", "]") { n ->
                "{\"badgeId\":\"${Wave10JsonCodec.esc(n.badgeId)}\"," +
                    "\"customTalkingPoints\":\"${Wave10JsonCodec.esc(n.customTalkingPoints)}\"," +
                    "\"demoGearChecklist\":\"${Wave10JsonCodec.esc(n.demoGearChecklist)}\"," +
                    "\"favoriteLocalSpot\":\"${Wave10JsonCodec.esc(n.favoriteLocalSpot)}\"}"
            }
}

// ============================================================================
// 5. ASSIGNED UNITS KEY-3 DIRECTORY & CHARTER RENEWAL CHECKLIST (FRONTIER)
// ============================================================================

data class RecharterChecklistStep(
    val stepId: String,
    val label: String,
)

data class FrontierUnitKey3Record(
    val id: String,
    val unitName: String,               // e.g. "Troop 595" / "Pack 595"
    val charteredOrg: String = "",
    val charterRenewalYm: String = "",  // "YYYY-MM"
    val unitLeaderName: String = "",    // SM / CM / Advisor
    val unitLeaderPhone: String = "",
    val unitLeaderEmail: String = "",
    val committeeChairName: String = "", // CC
    val committeeChairPhone: String = "",
    val committeeChairEmail: String = "",
    val corName: String = "",            // COR
    val corPhone: String = "",
    val corEmail: String = "",
    val completedStepsPipe: String = "",
    val notes: String = "",
) {
    fun completedStepsSet(): Set<String> =
        completedStepsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

data class FrontierUnitRenewalAudit(
    val record: FrontierUnitKey3Record,
    val completedCount: Int,
    val totalSteps: Int,
    val daysUntilExpiration: Long?,
    val statusBadge: String, // "RENEWED" | "DUE_SOON" | "OVERDUE" | "ON_TRACK"
    val key3GroupEmailsCsv: String,
)

object FrontierKey3AndRecharterEngine {
    const val SETTINGS_KEY = "v56FrontierKey3Units"

    val RENEWAL_STEPS: List<RecharterChecklistStep> = listOf(
        RecharterChecklistStep("ypt_current", "100% Registered Adults YPT Current Through Renewal"),
        RecharterChecklistStep("key3_myscouting", "Key-3 Active & Verified in my.Scouting"),
        RecharterChecklistStep("roster_audit", "Youth & Adult Roster / Fee Inventory Audited"),
        RecharterChecklistStep("unit_health_plan", "Commissioner Unit Health Check Logged"),
        RecharterChecklistStep("submitted_ontime", "Annual Charter Renewal Submitted & Approved"),
    )

    fun toggleChecklistStep(record: FrontierUnitKey3Record, stepId: String): FrontierUnitKey3Record {
        val set = record.completedStepsSet().toMutableSet()
        if (!set.add(stepId)) set.remove(stepId)
        return record.copy(completedStepsPipe = set.joinToString("||"))
    }

    fun auditUnit(
        record: FrontierUnitKey3Record,
        todayIso: String = LocalDate.now().toString(),
    ): FrontierUnitRenewalAudit {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
        val doneCount = RENEWAL_STEPS.count { it.stepId in record.completedStepsSet() }
        val daysUntil = runCatching {
            if (record.charterRenewalYm.length >= 7) {
                val ym = YearMonth.parse(record.charterRenewalYm.take(7))
                ChronoUnit.DAYS.between(today, ym.atEndOfMonth())
            } else null
        }.getOrNull()

        val status = when {
            doneCount >= RENEWAL_STEPS.size -> "RENEWED"
            daysUntil != null && daysUntil < 0 -> "OVERDUE"
            daysUntil != null && daysUntil <= 60 -> "DUE_SOON"
            else -> "ON_TRACK"
        }

        val emails = listOf(
            record.unitLeaderEmail.trim(),
            record.committeeChairEmail.trim(),
            record.corEmail.trim(),
        ).filter { it.contains("@") }.distinct().joinToString(",")

        return FrontierUnitRenewalAudit(
            record = record,
            completedCount = doneCount,
            totalSteps = RENEWAL_STEPS.size,
            daysUntilExpiration = daysUntil,
            statusBadge = status,
            key3GroupEmailsCsv = emails,
        )
    }

    fun parseUnits(rawJson: String?): List<FrontierUnitKey3Record> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val name = Wave10JsonCodec.getString(obj, "unitName", "")
            if (name.isBlank()) null else FrontierUnitKey3Record(
                id = Wave10JsonCodec.getString(obj, "id", "").ifBlank { UUID.randomUUID().toString() },
                unitName = name,
                charteredOrg = Wave10JsonCodec.getString(obj, "charteredOrg", ""),
                charterRenewalYm = Wave10JsonCodec.getString(obj, "charterRenewalYm", ""),
                unitLeaderName = Wave10JsonCodec.getString(obj, "unitLeaderName", ""),
                unitLeaderPhone = Wave10JsonCodec.getString(obj, "unitLeaderPhone", ""),
                unitLeaderEmail = Wave10JsonCodec.getString(obj, "unitLeaderEmail", ""),
                committeeChairName = Wave10JsonCodec.getString(obj, "committeeChairName", ""),
                committeeChairPhone = Wave10JsonCodec.getString(obj, "committeeChairPhone", ""),
                committeeChairEmail = Wave10JsonCodec.getString(obj, "committeeChairEmail", ""),
                corName = Wave10JsonCodec.getString(obj, "corName", ""),
                corPhone = Wave10JsonCodec.getString(obj, "corPhone", ""),
                corEmail = Wave10JsonCodec.getString(obj, "corEmail", ""),
                completedStepsPipe = Wave10JsonCodec.getString(obj, "completedStepsPipe", ""),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }
    }

    fun encodeUnits(units: List<FrontierUnitKey3Record>): String =
        units.joinToString(",", "[", "]") { u ->
            "{\"id\":\"${Wave10JsonCodec.esc(u.id)}\"," +
                "\"unitName\":\"${Wave10JsonCodec.esc(u.unitName)}\"," +
                "\"charteredOrg\":\"${Wave10JsonCodec.esc(u.charteredOrg)}\"," +
                "\"charterRenewalYm\":\"${Wave10JsonCodec.esc(u.charterRenewalYm)}\"," +
                "\"unitLeaderName\":\"${Wave10JsonCodec.esc(u.unitLeaderName)}\"," +
                "\"unitLeaderPhone\":\"${Wave10JsonCodec.esc(u.unitLeaderPhone)}\"," +
                "\"unitLeaderEmail\":\"${Wave10JsonCodec.esc(u.unitLeaderEmail)}\"," +
                "\"committeeChairName\":\"${Wave10JsonCodec.esc(u.committeeChairName)}\"," +
                "\"committeeChairPhone\":\"${Wave10JsonCodec.esc(u.committeeChairPhone)}\"," +
                "\"committeeChairEmail\":\"${Wave10JsonCodec.esc(u.committeeChairEmail)}\"," +
                "\"corName\":\"${Wave10JsonCodec.esc(u.corName)}\"," +
                "\"corPhone\":\"${Wave10JsonCodec.esc(u.corPhone)}\"," +
                "\"corEmail\":\"${Wave10JsonCodec.esc(u.corEmail)}\"," +
                "\"completedStepsPipe\":\"${Wave10JsonCodec.esc(u.completedStepsPipe)}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(u.notes)}\"}"
        }
}

// ============================================================================
// 6. SEASONAL COURT OF HONOR RECOGNITION SUMMARY (SCOUTING -> KIDS)
// ============================================================================

data class CohRecognitionLineItem(
    val scoutKey: String,
    val scoutName: String,
    val category: String,     // "RANK" | "EAGLE_MB" | "ELECTIVE_MB" | "AWARD"
    val itemId: String,
    val title: String,
    val earnedDateIso: String,
    val awardedDateIso: String,
    val scoutShopSupplyNote: String,
) {
    val isPendingPresentation: Boolean get() = awardedDateIso.isBlank()
}

data class CourtOfHonorSummaryReport(
    val sinceDateIso: String,
    val pendingToPresent: List<CohRecognitionLineItem>,
    val recentlyAwardedSinceCutoff: List<CohRecognitionLineItem>,
    val rankPatchCount: Int,
    val silverBorderEagleMbCount: Int,
    val greenBorderElectiveMbCount: Int,
    val specialAwardCount: Int,
    val formattedShoppingAndScriptText: String,
)

object CourtOfHonorRecognitionEngine {
    const val SETTINGS_KEY_LAST_COH_DATE = "v56CohLastDateIso"

    fun buildReport(
        profiles: List<ScoutbookYouthProfile>,
        sinceDateIso: String = "",
    ): CourtOfHonorSummaryReport {
        val pending = ArrayList<CohRecognitionLineItem>()
        val recent = ArrayList<CohRecognitionLineItem>()

        for (p in profiles) {
            for (r in p.ranks) {
                val isEarned = r.status == "EARNED" || r.status == "AWARDED" || r.earnedDateIso.isNotBlank()
                if (!isEarned) continue
                val rankName = ScoutbookPlusYouthEngine.RANK_SPECS
                    .firstOrNull { it.rankId == r.rankId }?.rankName ?: r.rankId.replaceFirstChar { it.uppercase() }
                val item = CohRecognitionLineItem(
                    scoutKey = p.scoutKey,
                    scoutName = p.displayName,
                    category = "RANK",
                    itemId = r.rankId,
                    title = "$rankName Rank",
                    earnedDateIso = r.earnedDateIso,
                    awardedDateIso = if (r.status == "AWARDED" && r.awardedDateIso.isBlank()) "Awarded" else r.awardedDateIso,
                    scoutShopSupplyNote = "Rank emblem + pocket card + parent pin",
                )
                if (r.status != "AWARDED" && r.awardedDateIso.isBlank()) {
                    pending += item
                } else if (sinceDateIso.isNotBlank() && r.awardedDateIso >= sinceDateIso) {
                    recent += item
                }
            }

            for (mb in p.meritBadges) {
                val isDone = mb.status == "COMPLETED" || mb.status == "AWARDED"
                if (!isDone) continue
                val cat = if (mb.isEagleRequired) "EAGLE_MB" else "ELECTIVE_MB"
                val supply = if (mb.isEagleRequired) {
                    "Silver-border Eagle-required MB patch + pocket certificate"
                } else {
                    "Green-border elective MB patch + pocket certificate"
                }
                val item = CohRecognitionLineItem(
                    scoutKey = p.scoutKey,
                    scoutName = p.displayName,
                    category = cat,
                    itemId = mb.id,
                    title = "${mb.badgeName} MB",
                    earnedDateIso = mb.completedDateIso,
                    awardedDateIso = if (mb.status == "AWARDED" && mb.awardedDateIso.isBlank()) "Awarded" else mb.awardedDateIso,
                    scoutShopSupplyNote = supply,
                )
                if (mb.status != "AWARDED" && mb.awardedDateIso.isBlank()) {
                    pending += item
                } else if (sinceDateIso.isNotBlank() && mb.awardedDateIso >= sinceDateIso) {
                    recent += item
                }
            }

            for (aw in p.awards) {
                if (aw.earnedDateIso.isBlank() && aw.awardedDateIso.isBlank()) continue
                val item = CohRecognitionLineItem(
                    scoutKey = p.scoutKey,
                    scoutName = p.displayName,
                    category = "AWARD",
                    itemId = aw.id,
                    title = aw.awardName,
                    earnedDateIso = aw.earnedDateIso,
                    awardedDateIso = aw.awardedDateIso,
                    scoutShopSupplyNote = "${aw.category} patch / device + card",
                )
                if (aw.awardedDateIso.isBlank()) {
                    pending += item
                } else if (sinceDateIso.isNotBlank() && aw.awardedDateIso >= sinceDateIso) {
                    recent += item
                }
            }
        }

        val rankCount = pending.count { it.category == "RANK" }
        val eagleMbCount = pending.count { it.category == "EAGLE_MB" }
        val electiveMbCount = pending.count { it.category == "ELECTIVE_MB" }
        val awardCount = pending.count { it.category == "AWARD" }

        val text = buildString {
            appendLine("=== SEASONAL COURT OF HONOR & SCOUT SHOP LIST (HAWK MOUNTAIN #528) ===")
            if (sinceDateIso.isNotBlank()) appendLine("Since Last Court of Honor: $sinceDateIso")
            appendLine(
                "Pending Pickup Totals: $rankCount Rank(s) · $eagleMbCount Silver-Border Eagle MB(s) · $electiveMbCount Green-Border Elective MB(s) · $awardCount Special Award(s)"
            )
            appendLine()
            if (pending.isEmpty()) {
                appendLine("All earned Ranks, Merit Badges, and Awards are marked Awarded!")
            } else {
                pending.groupBy { it.scoutName }.forEach { (sName, items) ->
                    appendLine("$sName (${items.size} pending recognition item(s)):")
                    items.forEach { li ->
                        val dt = if (li.earnedDateIso.isNotBlank()) " [Earned ${li.earnedDateIso}]" else ""
                        appendLine("  • ${li.title}$dt — ${li.scoutShopSupplyNote}")
                    }
                    appendLine()
                }
            }
        }.trimEnd()

        return CourtOfHonorSummaryReport(
            sinceDateIso = sinceDateIso,
            pendingToPresent = pending,
            recentlyAwardedSinceCutoff = recent,
            rankPatchCount = rankCount,
            silverBorderEagleMbCount = eagleMbCount,
            greenBorderElectiveMbCount = electiveMbCount,
            specialAwardCount = awardCount,
            formattedShoppingAndScriptText = text,
        )
    }

    /**
     * Marks all pending EARNED ranks, COMPLETED merit badges, and earned special awards
     * on the given ScoutbookYouthProfile as AWARDED on [awardedDateIso].
     */
    fun markAllPendingAsAwarded(
        profile: ScoutbookYouthProfile,
        awardedDateIso: String = LocalDate.now().toString(),
    ): ScoutbookYouthProfile {
        val nextRanks = profile.ranks.map { r ->
            val earned = r.status == "EARNED" || r.earnedDateIso.isNotBlank()
            if (earned && r.status != "AWARDED" && r.awardedDateIso.isBlank()) {
                r.copy(status = "AWARDED", awardedDateIso = awardedDateIso)
            } else r
        }
        val nextMbs = profile.meritBadges.map { mb ->
            if (mb.status == "COMPLETED" && mb.awardedDateIso.isBlank()) {
                mb.copy(status = "AWARDED", awardedDateIso = awardedDateIso)
            } else mb
        }
        val nextAwards = profile.awards.map { aw ->
            if (aw.earnedDateIso.isNotBlank() && aw.awardedDateIso.isBlank()) {
                aw.copy(awardedDateIso = awardedDateIso)
            } else aw
        }
        return profile.copy(
            ranks = nextRanks,
            meritBadges = nextMbs,
            awards = nextAwards,
        )
    }
}
