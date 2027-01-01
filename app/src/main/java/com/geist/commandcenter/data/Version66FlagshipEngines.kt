package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 WAVE 4 (v6.6.0 · Build 60600):
//   0. [PlayStation Hub]          PlayStationHubLibraryEngine + PlayStationH2hAndClockLabEngine
//      (Dedicated PlayStation Section pre-loaded with all 16 of Chad's real
//       PS5 games: CFB 27, Madden 27, MLB The Show 26, Spider-Man 1 / Miles
//       Morales / 2, Jedi Fallen Order / Survivor, Hogwarts Legacy, Watch Dogs
//       2 & 3, Jurassic World Evolution 1–3, NBA 2K & NHL + H2H Rivalry Series
//       vs. Chase & Danny + 2-Minute Kneel-Down & Timeout Burn Calculator)
//   1. [Work -> Pay Ledgers]      MonthlyMileageAuditSheetEngine
//      (Itemized YYYY-MM payroll mileage audit sheet w/ -6.9 mi deduction, $0
//       5-office Berks home rule, 100% $0.76/mi inter-office hops & CSV export)
//   2. [Work -> Zero-PHI Derm]    TopicalSteroidPotencyPocketEngine
//      (Class I Super-Potent -> Class VII Mild steroid potency & vehicle guide)
//   3. [Scouting -> Outdoor/OA]   KittatinnyLodge5DuesAndBrotherhoodEngine
//      (Kittatinny Lodge #5 · Hawk Mountain #528 dues, 6-month Brotherhood
//       eligibility countdown & Ordeal/Fellowship service tracker, 2-way synced)
//   4. [Scouting -> Path Eagle]   EagleBorMockDeckEngine
//      (Interactive Eagle & Life Board of Review mock-question deck w/ 1–5★
//       confidence ratings for Aubree & Chase, 2-way synced w/ Alyssa)
//   5. [Driving & Family]         KiaFactoryMilestonePredictorEngine +
//                                 FamilyGiftAndCelebrationVaultEngine
//      (Dual-Kia 30k/60k/90k/100k factory maintenance predictor + Family Gift,
//       Birthday & Anniversary Vault synced 2-way w/ Alyssa's iPhone 15 Plus)
//   6. [Driving / Android Auto]   AndroidAutoParkedArrivalHandoffEngine
//      (Phase 4 2023 Kia Soul 10.25" Parked Clinic Arrival & 1-Tap Time-Clock
//       / Drive-Home Handoff on MediaBrowserServiceCompat)
// ============================================================================

private fun roundTenthV66(v: Double): Double = (v * 10.0).roundToInt() / 10.0
private fun roundCentsV66(v: Double): Double = (v * 100.0).roundToInt() / 100.0

private fun getBoolV66(raw: String, field: String, default: Boolean): Boolean {
    val m = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(raw) ?: return default
    return m.groupValues[1] == "true"
}

private fun extractArraySliceV66(rawJson: String, field: String): String {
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
// 0A. PLAYSTATION HUB — 16-GAME PS5 SHELF & GENRE PLAY TRACKER ENGINE
// ============================================================================

data class PlayStationGameEntry(
    val id: String,
    val title: String,
    val genreGroup: String,       // "SPORTS" | "ACTION_RPG" | "JURASSIC_SIM"
    val franchiseTag: String,     // e.g. "Spider-Man", "Star Wars Jedi", "Jurassic World", "MLB / Philly Sports"
    val playStatus: String,       // "Now Playing" | "In Rotation" | "Occasional" | "Backlog" | "Completed" | "Platinum 🏆"
    val completionPct: Int = 0,   // 0..100
    val modeOrStatBadge: String,  // e.g. "Phillies Franchise / RTTS" | "5.0★ Isla Nublar" | "5 Stances · Koboh"
    val currentObjectiveNote: String = "",
    val platinumEarned: Boolean = false,
)

object PlayStationHubLibraryEngine {
    const val SETTINGS_KEY = "v66PlayStationLibraryJson"

    val STATUS_CYCLE: List<String> = listOf(
        "Now Playing",
        "In Rotation",
        "Occasional",
        "Backlog",
        "Completed",
        "Platinum 🏆",
    )

    fun nextStatus(current: String): String {
        val idx = STATUS_CYCLE.indexOf(current)
        return STATUS_CYCLE[(idx + 1) % STATUS_CYCLE.size]
    }

    /**
     * Pre-loaded with all 16 PlayStation games Chad plays right out of the box!
     */
    fun defaultChadPs5Library(): List<PlayStationGameEntry> = listOf(
        // Sports Rotation (5)
        PlayStationGameEntry(
            id = "ps-cfb-27",
            title = "College Football 27",
            genreGroup = "SPORTS",
            franchiseTag = "EA College Football",
            playStatus = "Now Playing",
            completionPct = 65,
            modeOrStatBadge = "Penn State Dynasty & Road to Glory",
            currentObjectiveNote = "Big Ten title push, PA 5★ recruiting & CFP 12-team bracket",
        ),
        PlayStationGameEntry(
            id = "ps-madden-27",
            title = "Madden 27",
            genreGroup = "SPORTS",
            franchiseTag = "Madden NFL",
            playStatus = "Now Playing",
            completionPct = 60,
            modeOrStatBadge = "Eagles Franchise & Superstar",
            currentObjectiveNote = "NFC East title defense, draft scouting & cap management",
        ),
        PlayStationGameEntry(
            id = "ps-mlb-show-26",
            title = "MLB The Show 26",
            genreGroup = "SPORTS",
            franchiseTag = "MLB The Show",
            playStatus = "In Rotation",
            completionPct = 55,
            modeOrStatBadge = "Phillies Franchise · RTTS · Diamond Dynasty",
            currentObjectiveNote = "Citizens Bank Park October run & pinpoint pitching/hitting timing",
        ),
        PlayStationGameEntry(
            id = "ps-nba-2k",
            title = "NBA 2K",
            genreGroup = "SPORTS",
            franchiseTag = "NBA 2K",
            playStatus = "Occasional",
            completionPct = 35,
            modeOrStatBadge = "Sixers MyNBA & MyCAREER",
            currentObjectiveNote = "Quick Sixers Eastern Conference matchups & playoff series",
        ),
        PlayStationGameEntry(
            id = "ps-ea-nhl",
            title = "EA Sports NHL",
            genreGroup = "SPORTS",
            franchiseTag = "EA NHL",
            playStatus = "Occasional",
            completionPct = 35,
            modeOrStatBadge = "Flyers Franchise & World of Chel",
            currentObjectiveNote = "Broad Street Flyers franchise & fast 3-period couch games",
        ),
        // Action, Open-World & Story RPGs (8)
        PlayStationGameEntry(
            id = "ps-spiderman-2",
            title = "Marvel's Spider-Man 2",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Spider-Man",
            playStatus = "Now Playing",
            completionPct = 75,
            modeOrStatBadge = "Peter & Miles · 14 NYC Districts",
            currentObjectiveNote = "Symbiote surge abilities, Marko's Memories & 100% district cleanup",
        ),
        PlayStationGameEntry(
            id = "ps-spiderman-miles",
            title = "Marvel's Spider-Man: Miles Morales",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Spider-Man",
            playStatus = "Completed",
            completionPct = 92,
            modeOrStatBadge = "Harlem Winter · Venom & Camo",
            currentObjectiveNote = "Sound samples, Underground caches & NG+ Ultimate suit",
        ),
        PlayStationGameEntry(
            id = "ps-spiderman-1",
            title = "Marvel's Spider-Man Remastered",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Spider-Man",
            playStatus = "Completed",
            completionPct = 95,
            modeOrStatBadge = "Manhattan 100% · City That Never Sleeps",
            currentObjectiveNote = "Backpacks, Black Cat stakeouts & Taskmaster challenges",
        ),
        PlayStationGameEntry(
            id = "ps-jedi-survivor",
            title = "Star Wars Jedi: Survivor",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Star Wars Jedi",
            playStatus = "Now Playing",
            completionPct = 70,
            modeOrStatBadge = "5 Saber Stances · Koboh & Jedha",
            currentObjectiveNote = "Crossguard + Blaster stances, Caij bounties & Jedi Chambers",
        ),
        PlayStationGameEntry(
            id = "ps-jedi-fallen-order",
            title = "Star Wars Jedi: Fallen Order",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Star Wars Jedi",
            playStatus = "Completed",
            completionPct = 94,
            modeOrStatBadge = "BD-1 Holomaps · 10 Stim Canisters",
            currentObjectiveNote = "Zeffo / Kashyyyk / Dathomir chests & lightsaber parts",
        ),
        PlayStationGameEntry(
            id = "ps-hogwarts-legacy",
            title = "Hogwarts Legacy",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Wizarding World",
            playStatus = "In Rotation",
            completionPct = 68,
            modeOrStatBadge = "Field Guide · Room of Requirement",
            currentObjectiveNote = "Merlin Trials, Demiguise Statues, Vivarium beasts & Ancient Magic hotspots",
        ),
        PlayStationGameEntry(
            id = "ps-watch-dogs-2",
            title = "Watch Dogs 2",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Watch Dogs",
            playStatus = "In Rotation",
            completionPct = 80,
            modeOrStatBadge = "DedSec San Francisco · Drone & Jumper",
            currentObjectiveNote = "Key Data research nodes, Bay Area operations & stealth Ghost runs",
        ),
        PlayStationGameEntry(
            id = "ps-watch-dogs-3",
            title = "Watch Dogs: Legion (Watch Dogs 3)",
            genreGroup = "ACTION_RPG",
            franchiseTag = "Watch Dogs",
            playStatus = "In Rotation",
            completionPct = 58,
            modeOrStatBadge = "London Boroughs · Play-As-Anyone Team",
            currentObjectiveNote = "Turn London boroughs Defiant, Spiderbot tech points & Hitman/Hacker operatives",
        ),
        // Jurassic World Park-Builder Strategy Trilogy (3)
        PlayStationGameEntry(
            id = "ps-jwe-3",
            title = "Jurassic World Evolution 3",
            genreGroup = "JURASSIC_SIM",
            franchiseTag = "Jurassic World Evolution",
            playStatus = "Now Playing",
            completionPct = 50,
            modeOrStatBadge = "4.6★ Park Rating · Breeding & Enclosures",
            currentObjectiveNote = "Push flagship park to 5.0★ appeal, storm defense & T-Rex / Mosasaurus paddocks",
        ),
        PlayStationGameEntry(
            id = "ps-jwe-2",
            title = "Jurassic World Evolution 2",
            genreGroup = "JURASSIC_SIM",
            franchiseTag = "Jurassic World Evolution",
            playStatus = "In Rotation",
            completionPct = 82,
            modeOrStatBadge = "5.0★ Chaos Theory · Lagoons & Aviaries",
            currentObjectiveNote = "Jurassic World Chaos Theory 5★ & Jurassic difficulty challenge unlocks",
        ),
        PlayStationGameEntry(
            id = "ps-jwe-1",
            title = "Jurassic World Evolution",
            genreGroup = "JURASSIC_SIM",
            franchiseTag = "Jurassic World Evolution",
            playStatus = "Completed",
            completionPct = 95,
            modeOrStatBadge = "5.0★ Cinco Muertes · 100% Dino Genome",
            currentObjectiveNote = "Isla Nublar sandbox & Return to Jurassic Park 1993 tour layout",
        ),
    )

    fun parseLibrary(rawJson: String?): List<PlayStationGameEntry> {
        if (rawJson.isNullOrBlank()) return defaultChadPs5Library()
        val arr = extractArraySliceV66(rawJson, "games").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultChadPs5Library()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val title = Wave10JsonCodec.getString(o, "title", "").ifBlank { return@mapNotNull null }
            val plat = getBoolV66(o, "platinumEarned", false)
            PlayStationGameEntry(
                id = id,
                title = title,
                genreGroup = Wave10JsonCodec.getString(o, "genreGroup", "ACTION_RPG"),
                franchiseTag = Wave10JsonCodec.getString(o, "franchiseTag", "PS5"),
                playStatus = Wave10JsonCodec.getString(o, "playStatus", if (plat) "Platinum 🏆" else "In Rotation"),
                completionPct = Wave10JsonCodec.getInt(o, "completionPct", 0).coerceIn(0, 100),
                modeOrStatBadge = Wave10JsonCodec.getString(o, "modeOrStatBadge", ""),
                currentObjectiveNote = Wave10JsonCodec.getString(o, "currentObjectiveNote", ""),
                platinumEarned = plat,
            )
        }.ifEmpty { defaultChadPs5Library() }
    }

    fun encodeLibrary(games: List<PlayStationGameEntry>): String = buildString {
        append("{\"games\":[")
        games.forEachIndexed { idx, g ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(g.id)}\",")
            append("\"title\":\"${Wave10JsonCodec.esc(g.title)}\",")
            append("\"genreGroup\":\"${Wave10JsonCodec.esc(g.genreGroup)}\",")
            append("\"franchiseTag\":\"${Wave10JsonCodec.esc(g.franchiseTag)}\",")
            append("\"playStatus\":\"${Wave10JsonCodec.esc(g.playStatus)}\",")
            append("\"completionPct\":${g.completionPct.coerceIn(0, 100)},")
            append("\"modeOrStatBadge\":\"${Wave10JsonCodec.esc(g.modeOrStatBadge)}\",")
            append("\"currentObjectiveNote\":\"${Wave10JsonCodec.esc(g.currentObjectiveNote)}\",")
            append("\"platinumEarned\":${g.platinumEarned}")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// 0B. PLAYSTATION WAVE 4 VERSATILITY — COUCH & ONLINE H2H RIVALRY SERIES +
//     2-MINUTE / END-OF-HALF VICTORY KNEEL-DOWN & TIMEOUT BURN CALCULATOR
// ============================================================================

data class PlayStationH2hRivalrySeries(
    val id: String,
    val rivalName: String,        // "vs. Chase (Couch PS5)" | "vs. Danny (Online SC)" | "Online Ranked / Road to CFP"
    val gameTitle: String,        // "CFB 27" | "Madden 27" | "MLB The Show 26" | "NBA 2K" | "EA NHL"
    val chadWins: Int = 0,
    val rivalWins: Int = 0,
    val lastMatchNote: String = "",
    val houseHandicapRule: String = "",
)

data class ClockKneelBurnEvaluation(
    val totalBurnableSeconds: Int,
    val kneelsRequired: Int,
    val canKneelOutToZero: Boolean,
    val secondsRemainingIfFourDownsUsed: Int,
    val verdictHeadline: String,
    val detailLine: String,
)

object PlayStationH2hAndClockLabEngine {
    const val SETTINGS_KEY = "v66PlayStationH2hAndClockJson"

    fun defaultSeries(): List<PlayStationH2hRivalrySeries> = listOf(
        PlayStationH2hRivalrySeries(
            id = "h2h-chase-cfb27",
            rivalName = "vs. Chase (Couch Co-Op / H2H)",
            gameTitle = "CFB 27",
            chadWins = 0,
            rivalWins = 0,
            lastMatchNote = "Penn State vs Top-25 Couch Showdown",
            houseHandicapRule = "6-min quarters · Even teams or Dad uses Tier-2 school",
        ),
        PlayStationH2hRivalrySeries(
            id = "h2h-danny-madden27",
            rivalName = "vs. Danny (Online H2H · SC)",
            gameTitle = "Madden 27",
            chadWins = 0,
            rivalWins = 0,
            lastMatchNote = "Eagles Online Rivalry Series",
            houseHandicapRule = "All-Pro · 7-min quarters · No custom playbooks",
        ),
        PlayStationH2hRivalrySeries(
            id = "h2h-online-cfb27",
            rivalName = "Road to the CFP / Online Ranked",
            gameTitle = "CFB 27",
            chadWins = 0,
            rivalWins = 0,
            lastMatchNote = "Online H2H Division Climb",
            houseHandicapRule = "Chew clock in 4th Qtr w/ 2-score lead",
        ),
        PlayStationH2hRivalrySeries(
            id = "h2h-chase-mlb26",
            rivalName = "vs. Chase (Home Run Derby / 9-Inning)",
            gameTitle = "MLB The Show 26",
            chadWins = 0,
            rivalWins = 0,
            lastMatchNote = "Phillies Citizens Bank Park Couch Game",
            houseHandicapRule = "Quick Counts ON for 25-minute 9-inning game",
        ),
    )

    fun parseSeries(rawJson: String?): List<PlayStationH2hRivalrySeries> {
        if (rawJson.isNullOrBlank()) return defaultSeries()
        val arr = extractArraySliceV66(rawJson, "series").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultSeries()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val rival = Wave10JsonCodec.getString(o, "rivalName", "").ifBlank { return@mapNotNull null }
            PlayStationH2hRivalrySeries(
                id = id,
                rivalName = rival,
                gameTitle = Wave10JsonCodec.getString(o, "gameTitle", "CFB 27"),
                chadWins = Wave10JsonCodec.getInt(o, "chadWins", 0).coerceAtLeast(0),
                rivalWins = Wave10JsonCodec.getInt(o, "rivalWins", 0).coerceAtLeast(0),
                lastMatchNote = Wave10JsonCodec.getString(o, "lastMatchNote", ""),
                houseHandicapRule = Wave10JsonCodec.getString(o, "houseHandicapRule", ""),
            )
        }.ifEmpty { defaultSeries() }
    }

    fun encodeSeries(series: List<PlayStationH2hRivalrySeries>): String = buildString {
        append("{\"series\":[")
        series.forEachIndexed { idx, s ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(s.id)}\",")
            append("\"rivalName\":\"${Wave10JsonCodec.esc(s.rivalName)}\",")
            append("\"gameTitle\":\"${Wave10JsonCodec.esc(s.gameTitle)}\",")
            append("\"chadWins\":${s.chadWins},")
            append("\"rivalWins\":${s.rivalWins},")
            append("\"lastMatchNote\":\"${Wave10JsonCodec.esc(s.lastMatchNote)}\",")
            append("\"houseHandicapRule\":\"${Wave10JsonCodec.esc(s.houseHandicapRule)}\"")
            append("}")
        }
        append("]}")
    }

    /**
     * Computes exact Victory Formation kneel-down & clock burn math for CFB 27 & Madden 27.
     * In football with a fresh 1st & 10 (3 kneels before 4th down), each kneel takes ~2s of play action,
     * and every play where the defense does NOT spend a timeout burns `playClockSeconds` (default 40s) after it.
     */
    fun evaluateVictoryKneelClock(
        secondsRemaining: Int,
        opponentTimeouts: Int,
        playClockSeconds: Int = 40,
        currentDown: Int = 1,
    ): ClockKneelBurnEvaluation {
        val secLeft = secondsRemaining.coerceIn(1, 600)
        val oppTo = opponentTimeouts.coerceIn(0, 3)
        val pClock = playClockSeconds.coerceIn(25, 40)
        val kneelsAvailable = (4 - currentDown.coerceIn(1, 3)).coerceIn(1, 3) // kneels on 1st, 2nd, 3rd down

        var burned = 0
        var timeoutsRemaining = oppTo
        var kneelsUsed = 0

        for (k in 1..kneelsAvailable) {
            kneelsUsed = k
            burned += 2 // ~2 seconds per snap + kneel
            if (burned >= secLeft) break
            if (timeoutsRemaining > 0) {
                // Opponent calls timeout immediately after kneel -> clock stops!
                timeoutsRemaining -= 1
            } else {
                // Clock runs full 40s play clock before next snap (or until 0:00!)
                burned += pClock
            }
            if (burned >= secLeft) break
        }

        val canKneelOut = burned >= secLeft
        val leftOn4th = (secLeft - burned).coerceAtLeast(0)
        val fmtRem = String.format(Locale.US, "%d:%02d", leftOn4th / 60, leftOn4th % 60)
        val fmtNow = String.format(Locale.US, "%d:%02d", secLeft / 60, secLeft % 60)

        return if (canKneelOut) {
            ClockKneelBurnEvaluation(
                totalBurnableSeconds = burned,
                kneelsRequired = kneelsUsed,
                canKneelOutToZero = true,
                secondsRemainingIfFourDownsUsed = 0,
                verdictHeadline = "🟢 VICTORY FORMATION — Kneel Out $fmtNow ($kneelsUsed Kneel${if (kneelsUsed == 1) "" else "s"})",
                detailLine = "DO NOT RUN OR PASS! Even with $oppTo opponent timeout(s), $kneelsUsed kneel(s) burn up to ${burned}s — game over 0:00.",
            )
        } else {
            ClockKneelBurnEvaluation(
                totalBurnableSeconds = burned,
                kneelsRequired = kneelsAvailable,
                canKneelOutToZero = false,
                secondsRemainingIfFourDownsUsed = leftOn4th,
                verdictHeadline = "🟡 NEED 1 FIRST DOWN — 4th Down Arrives w/ $fmtRem Left",
                detailLine = "With $oppTo opponent timeout(s), 3 kneels only burn ${burned}s. Turn Chew Clock ON and run high-% Inside Zone / RPO for 1 first down (stay inbounds!).",
            )
        }
    }
}

// ============================================================================
// 1. WORK — MONTHLY MILEAGE REIMBURSEMENT AUDIT SHEET ENGINE
// ============================================================================

data class MileageAuditLineItem(
    val dateIso: String,
    val kind: String,             // "CLINIC_SHIFT" | "INTER_OFFICE_HOP"
    val description: String,
    val totalCarMiles: Double,
    val deductionMiles: Double,
    val reimbursableMiles: Double,
    val payoutUsd: Double,
    val isZeroHomeRule: Boolean,
)

data class MonthlyMileageAuditReport(
    val yearMonth: String,
    val ratePerMileUsd: Double,
    val baseDeductionMiles: Double,
    val rows: List<MileageAuditLineItem>,
    val totalCarMiles: Double,
    val totalReimbursableMiles: Double,
    val totalTaxFreeReimbursementUsd: Double,
    val homeRuleZeroShiftCount: Int,
    val reimbursableShiftCount: Int,
    val interOfficeHopCount: Int,
)

object MonthlyMileageAuditSheetEngine {

    fun compileMonthAudit(
        yearMonth: String, // e.g. "2026-12" or "2027-01"
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        interOfficeTransfers: List<InterOfficeTransferEntry>,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
    ): MonthlyMileageAuditReport {
        val clinicMap = clinics.associateBy { it.id }
        val lines = ArrayList<MileageAuditLineItem>()
        var homeZeroCnt = 0
        var reimbShiftCnt = 0

        shifts
            .filter { it.dateIso.startsWith(yearMonth) }
            .sortedBy { it.dateIso }
            .forEach { sh ->
                val cName = clinicMap[sh.clinicId]?.name ?: sh.clinicId
                val isReimb = CommuteMath.isClinicReimbursable(sh.clinicId)
                val reimbMi = CommuteMath.reimbursableMiles(sh.roundTripMiles, deductionMiles, sh.clinicId)
                val usd = CommuteMath.reimbursementDollars(sh.roundTripMiles, deductionMiles, ratePerMile, sh.clinicId)
                if (isReimb && reimbMi > 0.0) reimbShiftCnt++ else homeZeroCnt++
                lines += MileageAuditLineItem(
                    dateIso = sh.dateIso,
                    kind = "CLINIC_SHIFT",
                    description = if (isReimb) "Derm Partners $cName" else "Derm Partners $cName (Berks Home-Rule $0)",
                    totalCarMiles = roundTenthV66(sh.roundTripMiles),
                    deductionMiles = if (isReimb) deductionMiles else sh.roundTripMiles,
                    reimbursableMiles = roundTenthV66(reimbMi),
                    payoutUsd = roundCentsV66(usd),
                    isZeroHomeRule = !isReimb,
                )
            }

        val monthHops = interOfficeTransfers
            .filter { it.dateIso.startsWith(yearMonth) }
            .sortedBy { it.dateIso }

        monthHops.forEach { hop ->
            val fromName = clinicMap[hop.fromClinicId]?.name ?: hop.fromClinicId
            val toName = clinicMap[hop.toClinicId]?.name ?: hop.toClinicId
            val usd = MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(hop.transferMiles, ratePerMile)
            lines += MileageAuditLineItem(
                dateIso = hop.dateIso,
                kind = "INTER_OFFICE_HOP",
                description = "Inter-Office Hop: $fromName -> $toName (100% Reimbursable)",
                totalCarMiles = roundTenthV66(hop.transferMiles),
                deductionMiles = 0.0,
                reimbursableMiles = roundTenthV66(hop.transferMiles),
                payoutUsd = roundCentsV66(usd),
                isZeroHomeRule = false,
            )
        }

        val sorted = lines.sortedWith(compareBy<MileageAuditLineItem> { it.dateIso }.thenBy { it.kind })
        return MonthlyMileageAuditReport(
            yearMonth = yearMonth,
            ratePerMileUsd = ratePerMile,
            baseDeductionMiles = deductionMiles,
            rows = sorted,
            totalCarMiles = roundTenthV66(sorted.sumOf { it.totalCarMiles }),
            totalReimbursableMiles = roundTenthV66(sorted.sumOf { it.reimbursableMiles }),
            totalTaxFreeReimbursementUsd = roundCentsV66(sorted.sumOf { it.payoutUsd }),
            homeRuleZeroShiftCount = homeZeroCnt,
            reimbursableShiftCount = reimbShiftCnt,
            interOfficeHopCount = monthHops.size,
        )
    }

    fun exportCsvAuditSheet(report: MonthlyMileageAuditReport): String = buildString {
        appendLine("Date,Type,Location / Hop,Total Car Miles,Base Deduction Miles,Reimbursable Miles,Rate ($/mi),Payout ($)")
        report.rows.forEach { r ->
            val cleanDesc = r.description.replace(",", " -")
            appendLine(
                "${r.dateIso},${r.kind},$cleanDesc,${r.totalCarMiles},${r.deductionMiles},${r.reimbursableMiles},${report.ratePerMileUsd},${String.format(Locale.US, "%.2f", r.payoutUsd)}"
            )
        }
        append(
            "TOTAL,${report.yearMonth},${report.reimbursableShiftCount} Travel + ${report.interOfficeHopCount} Hops (${report.homeRuleZeroShiftCount} Home-Rule $0),${report.totalCarMiles},-,${report.totalReimbursableMiles},${report.ratePerMileUsd},${String.format(Locale.US, "%.2f", report.totalTaxFreeReimbursementUsd)}"
        )
    }
}

// ============================================================================
// 2. WORK (ZERO-PHI) — TOPICAL STEROID POTENCY CLASS I–VII & VEHICLE POCKET CARD
// ============================================================================

data class TopicalSteroidClassSpec(
    val potencyClass: String,     // "Class I · Super-Potent" .. "Class VII · Least Potent"
    val potencyTierShort: String, // "I" .. "VII"
    val representativeMedications: String,
    val typicalAnatomicZones: String,
    val clinicalCautionNote: String,
)

object TopicalSteroidPotencyPocketEngine {

    val CLASSES_I_TO_VII: List<TopicalSteroidClassSpec> = listOf(
        TopicalSteroidClassSpec(
            potencyClass = "Class I · Super-Potent",
            potencyTierShort = "Class I",
            representativeMedications = "Clobetasol propionate 0.05% (oint/cream/soln/foam) · Halobetasol 0.05% · Betamethasone dipropionate augmented 0.05%",
            typicalAnatomicZones = "Thick plaques on palms, soles, scalp, lichen simplex / severe psoriasis flares",
            clinicalCautionNote = "Avoid face, axilla & groin; typically <=2 consecutive weeks (~50g/wk cap) to prevent atrophy/striae",
        ),
        TopicalSteroidClassSpec(
            potencyClass = "Class II · High Potency",
            potencyTierShort = "Class II",
            representativeMedications = "Fluocinonide 0.05% (oint/cream/gel/soln) · Desoximetasone 0.25% · Mometasone furoate 0.1% OINTMENT",
            typicalAnatomicZones = "Trunk & extremities stubborn eczematous / psoriatic plaques, poison ivy Rhus dermatitis",
            clinicalCautionNote = "Ointment vehicle jumps Mometasone 0.1% from Class IV (cream) up to Class II!",
        ),
        TopicalSteroidClassSpec(
            potencyClass = "Class III · Upper-Mid Potency",
            potencyTierShort = "Class III",
            representativeMedications = "Triamcinolone acetonide 0.5% (oint/cream) · Fluticasone propionate 0.005% oint · Betamethasone valerate 0.1% oint",
            typicalAnatomicZones = "Trunk, arms & legs subacute dermatitis flares",
            clinicalCautionNote = "Keep off eyelids, face & skin folds",
        ),
        TopicalSteroidClassSpec(
            potencyClass = "Class IV · Mid-Strength (Clinic Workhorse)",
            potencyTierShort = "Class IV",
            representativeMedications = "Triamcinolone acetonide 0.1% OINTMENT · Mometasone furoate 0.1% cream/lotion · Fluocinolone 0.025% oint",
            typicalAnatomicZones = "Everyday trunk & extremity atopic dermatitis / contact dermatitis",
            clinicalCautionNote = "1 lb (454g) Triamcinolone 0.1% jar workhorse for widespread body flares (not face/folds)",
        ),
        TopicalSteroidClassSpec(
            potencyClass = "Class V · Lower-Mid Strength",
            potencyTierShort = "Class V",
            representativeMedications = "Triamcinolone acetonide 0.1% CREAM/lotion · Fluticasone propionate 0.05% cream · Hydrocortisone butyrate 0.1%",
            typicalAnatomicZones = "Maintenance trunk/extremity flares & pediatric body areas",
            clinicalCautionNote = "Notice vehicle shift: Triamcinolone 0.1% Cream is Class V vs 0.1% Ointment in Class IV",
        ),
        TopicalSteroidClassSpec(
            potencyClass = "Class VI · Mild (Face & Fold Friendly)",
            potencyTierShort = "Class VI",
            representativeMedications = "Desonide 0.05% (oint/cream/lotion/foam) · Fluocinolone 0.01% oil/solution (scalp/ear) · Alclometasone 0.05%",
            typicalAnatomicZones = "Face, eyelids (short pulse), neck, axilla, groin / intertriginous & pediatric skin",
            clinicalCautionNote = "Go-to prescription mild tier for delicate thin-skin sites",
        ),
        TopicalSteroidClassSpec(
            potencyClass = "Class VII · Least Potent (OTC / Gentle)",
            potencyTierShort = "Class VII",
            representativeMedications = "Hydrocortisone 2.5% (Rx) & 1% (OTC) cream/oint/lotion",
            typicalAnatomicZones = "Infants, facial seborrheic dermatitis, mild intertriginous irritation, perianal",
            clinicalCautionNote = "Safest long-horizon mild tier · 1 FTU (fingertip unit ≈ 0.5g) covers 2 adult palm areas",
        ),
    )

    val VEHICLE_RULES: List<Pair<String, String>> = listOf(
        "Ointment (Occlusive)" to "Highest penetration & barrier seal; zero alcohol sting on cracked/fissured skin (greasy feel).",
        "Cream (Emulsion)" to "Balanced cosmetic rub-in for moist/weeping or everyday trunk/extremity lesions.",
        "Solution / Foam / Gel" to "Hair-bearing scalp, beard & chest — dries clean without matting hair (alcohol base may sting open excoriations).",
        "Lotion / Oil" to "Spreads easily across broad body surface areas or pediatric scalp cradle-cap / seb-derm.",
    )

    fun filterClasses(query: String): List<TopicalSteroidClassSpec> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isBlank()) return CLASSES_I_TO_VII
        return CLASSES_I_TO_VII.filter {
            it.potencyClass.lowercase(Locale.US).contains(q) ||
                it.representativeMedications.lowercase(Locale.US).contains(q) ||
                it.typicalAnatomicZones.lowercase(Locale.US).contains(q)
        }
    }
}

// ============================================================================
// 3. SCOUTING — KITTATINNY LODGE #5 OA DUES, ORDEAL/BROTHERHOOD & SERVICE ENGINE
//    (Hawk Mountain Council #528 · 2-Way Co-Captain Synced)
// ============================================================================

data class KittatinnyMemberStatus(
    val memberKey: String,        // "chad" | "aubree" | "chase"
    val memberName: String,
    val currentHonor: String,     // "Ordeal" | "Brotherhood" | "Vigil" | "Candidate / Future"
    val ordealDateIso: String,    // YYYY-MM-DD (used for 6-month / 183-day Brotherhood eligibility!)
    val duesPaidThroughYear: Int,
    val lodgeServiceWeekends: Int,
    val notes: String = "",
)

data class EvaluatedKittatinnyMember(
    val member: KittatinnyMemberStatus,
    val duesCurrentForYear: Boolean,
    val brotherhoodEligible: Boolean,
    val daysUntilBrotherhood: Long,
    val brotherhoodStatusLine: String,
)

object KittatinnyLodge5DuesAndBrotherhoodEngine {
    const val SETTINGS_KEY = "v66KittatinnyLodge5TrackerJson"
    const val LODGE_TITLE = "Kittatinny Lodge #5 · Hawk Mountain Council #528"

    fun defaultMembers(): List<KittatinnyMemberStatus> = listOf(
        KittatinnyMemberStatus(
            memberKey = "chad",
            memberName = "Chad (Frontier Commissioner / MBC)",
            currentHonor = "Brotherhood",
            ordealDateIso = "2024-05-18",
            duesPaidThroughYear = 2027,
            lodgeServiceWeekends = 4,
            notes = "Kittatinny Lodge #5 flap active · HMSR Beaver Weekend service",
        ),
        KittatinnyMemberStatus(
            memberKey = "aubree",
            memberName = "Aubree (Star -> Life/Eagle)",
            currentHonor = "Ordeal",
            ordealDateIso = "2026-09-12",
            duesPaidThroughYear = 2027,
            lodgeServiceWeekends = 2,
            notes = "Eligible for Brotherhood sealing after 6 months active unit & Lodge #5 dues current",
        ),
        KittatinnyMemberStatus(
            memberKey = "chase",
            memberName = "Chase (Trail to First Class)",
            currentHonor = "Candidate / Future",
            ordealDateIso = "",
            duesPaidThroughYear = 2027,
            lodgeServiceWeekends = 0,
            notes = "Targets First Class rank + 15 camping nights (incl. 1 long-term HMSR week) for OA unit election",
        ),
    )

    fun parseMembers(rawJson: String?): List<KittatinnyMemberStatus> {
        if (rawJson.isNullOrBlank()) return defaultMembers()
        val arr = extractArraySliceV66(rawJson, "members").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultMembers()
        return objs.mapNotNull { o ->
            val key = Wave10JsonCodec.getString(o, "memberKey", "").ifBlank { return@mapNotNull null }
            val name = Wave10JsonCodec.getString(o, "memberName", "").ifBlank { return@mapNotNull null }
            KittatinnyMemberStatus(
                memberKey = key,
                memberName = name,
                currentHonor = Wave10JsonCodec.getString(o, "currentHonor", "Ordeal"),
                ordealDateIso = Wave10JsonCodec.getString(o, "ordealDateIso", ""),
                duesPaidThroughYear = Wave10JsonCodec.getInt(o, "duesPaidThroughYear", 2027),
                lodgeServiceWeekends = Wave10JsonCodec.getInt(o, "lodgeServiceWeekends", 0).coerceAtLeast(0),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.ifEmpty { defaultMembers() }
    }

    fun encodeMembers(members: List<KittatinnyMemberStatus>): String = buildString {
        append("{\"members\":[")
        members.forEachIndexed { idx, m ->
            if (idx > 0) append(",")
            append("{")
            append("\"memberKey\":\"${Wave10JsonCodec.esc(m.memberKey)}\",")
            append("\"memberName\":\"${Wave10JsonCodec.esc(m.memberName)}\",")
            append("\"currentHonor\":\"${Wave10JsonCodec.esc(m.currentHonor)}\",")
            append("\"ordealDateIso\":\"${Wave10JsonCodec.esc(m.ordealDateIso)}\",")
            append("\"duesPaidThroughYear\":${m.duesPaidThroughYear},")
            append("\"lodgeServiceWeekends\":${m.lodgeServiceWeekends},")
            append("\"notes\":\"${Wave10JsonCodec.esc(m.notes)}\"")
            append("}")
        }
        append("]}")
    }

    fun evaluateMembers(
        members: List<KittatinnyMemberStatus>,
        today: LocalDate,
    ): List<EvaluatedKittatinnyMember> {
        val activeDuesYear = today.year
        return members.map { m ->
            val duesOk = m.duesPaidThroughYear >= activeDuesYear
            when (m.currentHonor) {
                "Brotherhood", "Vigil" -> EvaluatedKittatinnyMember(
                    member = m,
                    duesCurrentForYear = duesOk,
                    brotherhoodEligible = true,
                    daysUntilBrotherhood = 0L,
                    brotherhoodStatusLine = "✓ ${m.currentHonor} Sealed · ${if (duesOk) "Lodge #5 Dues Paid (${m.duesPaidThroughYear})" else "Renew $activeDuesYear Kittatinny #5 Dues"}",
                )
                "Ordeal" -> {
                    val ordealLd = runCatching { LocalDate.parse(m.ordealDateIso) }.getOrNull()
                    if (ordealLd == null) {
                        EvaluatedKittatinnyMember(
                            member = m,
                            duesCurrentForYear = duesOk,
                            brotherhoodEligible = false,
                            daysUntilBrotherhood = 183L,
                            brotherhoodStatusLine = "Set Ordeal induction date to track 6-month Brotherhood window",
                        )
                    } else {
                        val targetDate = ordealLd.plusMonths(6)
                        val daysLeft = ChronoUnit.DAYS.between(today, targetDate)
                        val eligible = !today.isBefore(targetDate) && duesOk
                        val line = when {
                            !today.isBefore(targetDate) && duesOk ->
                                "🟢 Brotherhood Eligible Now (6+ mos since ${m.ordealDateIso} & Lodge #5 dues current!)"
                            !today.isBefore(targetDate) && !duesOk ->
                                "🟡 6-Month Tenure Met — Pay $activeDuesYear Kittatinny #5 Dues to seal Brotherhood"
                            else ->
                                "⏳ Brotherhood Window Opens $targetDate ($daysLeft days left)"
                        }
                        EvaluatedKittatinnyMember(
                            member = m,
                            duesCurrentForYear = duesOk,
                            brotherhoodEligible = eligible,
                            daysUntilBrotherhood = max(0L, daysLeft),
                            brotherhoodStatusLine = line,
                        )
                    }
                }
                else -> EvaluatedKittatinnyMember(
                    member = m,
                    duesCurrentForYear = true,
                    brotherhoodEligible = false,
                    daysUntilBrotherhood = 0L,
                    brotherhoodStatusLine = "Future Arrowman Path: First Class + 15 camping nights (1 long-term HMSR camp)",
                )
            }
        }
    }
}

// ============================================================================
// 4. SCOUTING — INTERACTIVE EAGLE BOARD OF REVIEW MOCK-QUESTION DECK ENGINE
//    (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

data class BorMockQuestionCard(
    val id: String,
    val category: String,         // "Scout Oath & Law" | "Leadership & POR" | "Service & Eagle Project" | "Outdoor & Badges"
    val questionPrompt: String,
    val coachingTip: String,
    val aubreeStars: Int = 3,     // 1..5 confidence rating
    val chaseStars: Int = 3,      // 1..5 confidence rating
)

object EagleBorMockDeckEngine {
    const val SETTINGS_KEY = "v66EagleBorMockDeckJson"

    fun defaultDeck(): List<BorMockQuestionCard> = listOf(
        BorMockQuestionCard(
            id = "bor-1",
            category = "Scout Oath & Law",
            questionPrompt = "Which point of the Scout Law means the most to you in school or at home right now, and can you share a real example?",
            coachingTip = "Pick 1 specific point (e.g. Helpful, Loyal, Brave) and tell a 30-second real story — concrete beats generic!",
            aubreeStars = 4,
            chaseStars = 4,
        ),
        BorMockQuestionCard(
            id = "bor-2",
            category = "Leadership & POR",
            questionPrompt = "Tell us about a time during your Position of Responsibility when a patrol or troop plan didn't go smoothly. How did you adjust?",
            coachingTip = "Board members love hearing calm problem-solving & EDGE teaching rather than blaming younger Scouts.",
            aubreeStars = 4,
            chaseStars = 3,
        ),
        BorMockQuestionCard(
            id = "bor-3",
            category = "Service & Eagle Project",
            questionPrompt = "How did your service hours (or Eagle Service Project planning) show leadership of others rather than just doing the work yourself?",
            coachingTip = "Highlight delegating crews, safety briefings, communicating with the beneficiary & thanking volunteers.",
            aubreeStars = 3,
            chaseStars = 3,
        ),
        BorMockQuestionCard(
            id = "bor-4",
            category = "Outdoor & Badges",
            questionPrompt = "What was your toughest campout or merit badge in Hawk Mountain Council, and what skill stuck with you afterward?",
            coachingTip = "Mention weather resilience (rain/cold at HMSR), First Aid/Cooking/Camping prep, and helping a younger Scout.",
            aubreeStars = 5,
            chaseStars = 4,
        ),
        BorMockQuestionCard(
            id = "bor-5",
            category = "Scout Oath & Law",
            questionPrompt = "What does 'Do Your Best' and 'Be Prepared' look like for you over the next year on your trail toward Eagle?",
            coachingTip = "Name your next concrete target rank, 2 upcoming Eagle-required badges, and your target Court of Honor season.",
            aubreeStars = 4,
            chaseStars = 3,
        ),
        BorMockQuestionCard(
            id = "bor-6",
            category = "Service & Eagle Project",
            questionPrompt = "If you could add a 13th point to the Scout Law, what word would you add and why?",
            coachingTip = "Classic BOR favorite! (e.g. Resilient, Patient, Inclusive) — explain how it connects to the existing 12 points.",
            aubreeStars = 3,
            chaseStars = 3,
        ),
    )

    fun parseDeck(rawJson: String?): List<BorMockQuestionCard> {
        if (rawJson.isNullOrBlank()) return defaultDeck()
        val arr = extractArraySliceV66(rawJson, "cards").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultDeck()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val q = Wave10JsonCodec.getString(o, "questionPrompt", "").ifBlank { return@mapNotNull null }
            BorMockQuestionCard(
                id = id,
                category = Wave10JsonCodec.getString(o, "category", "Scout Oath & Law"),
                questionPrompt = q,
                coachingTip = Wave10JsonCodec.getString(o, "coachingTip", ""),
                aubreeStars = Wave10JsonCodec.getInt(o, "aubreeStars", 3).coerceIn(1, 5),
                chaseStars = Wave10JsonCodec.getInt(o, "chaseStars", 3).coerceIn(1, 5),
            )
        }.ifEmpty { defaultDeck() }
    }

    fun encodeDeck(cards: List<BorMockQuestionCard>): String = buildString {
        append("{\"cards\":[")
        cards.forEachIndexed { idx, c ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(c.id)}\",")
            append("\"category\":\"${Wave10JsonCodec.esc(c.category)}\",")
            append("\"questionPrompt\":\"${Wave10JsonCodec.esc(c.questionPrompt)}\",")
            append("\"coachingTip\":\"${Wave10JsonCodec.esc(c.coachingTip)}\",")
            append("\"aubreeStars\":${c.aubreeStars.coerceIn(1, 5)},")
            append("\"chaseStars\":${c.chaseStars.coerceIn(1, 5)}")
            append("}")
        }
        append("]}")
    }
}

// ============================================================================
// 5A. DRIVING — DUAL-KIA 30K / 60K / 90K / 100K FACTORY MAINTENANCE PREDICTOR
// ============================================================================

data class KiaFactoryIntervalRow(
    val milestoneMiles: Int,
    val title: String,
    val factoryServiceItems: String,
    val milesRemaining: Int,
    val statusBadge: String,      // "COMPLETED" | "DUE_SOON" | "UPCOMING"
)

object KiaFactoryMilestonePredictorEngine {

    fun predictMilestones(vehicle: VehicleEntity): List<KiaFactoryIntervalRow> {
        val is2023 = vehicle.id == "kia-2023" || vehicle.year >= 2020
        val odo = vehicle.odometer.coerceAtLeast(0)
        val specs = listOf(
            30_000 to (
                "30,000-Mile Factory Service" to
                    "Brake fluid exchange · Engine air (${if (is2023) "28113-F2000" else "28113-B2000"}) & cabin filter · Fuel system additive & brake pad thickness inspect"
                ),
            60_000 to (
                "60,000-Mile Major Drivetrain Service" to
                    "${if (is2023) "IVT fluid inspect/exchange (severe PA hills/commute)" else "6-Speed AT fluid service"} · Drive belt inspect · Brake fluid flush & battery load test"
                ),
            90_000 to (
                "90,000-Mile Suspension & Brake Overhaul Check" to
                    "Brake fluid flush · Struts/ball joints/tie-rods check · Engine & cabin air filters · Coolant strength test"
                ),
            100_000 to (
                "100,000-Mile Spark Plugs & Long-Life Coolant" to
                    "Replace 4x Iridium spark plugs · Engine coolant flush & replace · PCV valve & serpentine drive belt"
                ),
            120_000 to (
                "120,000-Mile High-Mileage Reliability Service" to
                    "${if (is2023) "IVT transmission fluid service" else "AT fluid exchange"} · Brake fluid · Wheel bearings & suspension bushings"
                ),
        )

        return specs.map { (targetMi, pair) ->
            val rem = targetMi - odo
            val badge = when {
                odo >= targetMi + 2_500 -> "PASSED ✓"
                rem <= 3_000 -> "DUE WINDOW (${max(0, rem)} mi)"
                else -> "${String.format(Locale.US, "%,d", rem)} mi away"
            }
            KiaFactoryIntervalRow(
                milestoneMiles = targetMi,
                title = pair.first,
                factoryServiceItems = pair.second,
                milesRemaining = rem,
                statusBadge = badge,
            )
        }
    }
}

// ============================================================================
// 5B. FAMILY — GIFT, BIRTHDAY & ANNIVERSARY VAULT ENGINE
//     (2-Way Co-Captain Synced with Alyssa's iPhone 15 Plus)
// ============================================================================

data class FamilyGiftCelebrationItem(
    val id: String,
    val personName: String,       // "Alyssa" | "Aubree" | "Chase" | "Mom (Donna)" | "Danny"
    val occasionTitle: String,    // "Birthday" | "Anniversary" | "Christmas / Holiday" | "Eagle / Milestone"
    val monthDayMmDd: String,     // e.g. "05-14" or "10-18" (optional)
    val giftIdeaOrSizes: String,
    val budgetUsd: Double = 50.0,
    val purchased: Boolean = false,
)

data class EvaluatedGiftCelebration(
    val item: FamilyGiftCelebrationItem,
    val daysUntilNextOccurrence: Long?,
    val countdownLabel: String,
)

object FamilyGiftAndCelebrationVaultEngine {
    const val SETTINGS_KEY = "v66FamilyGiftVaultJson"

    fun defaultItems(): List<FamilyGiftCelebrationItem> = listOf(
        FamilyGiftCelebrationItem(
            id = "gift-alyssa-1",
            personName = "Alyssa",
            occasionTitle = "Anniversary & Birthday Ideas",
            monthDayMmDd = "",
            giftIdeaOrSizes = "Cozy date-night dinner + favorite coffee/spa/jewelry ideas",
            budgetUsd = 150.0,
            purchased = false,
        ),
        FamilyGiftCelebrationItem(
            id = "gift-aubree-1",
            personName = "Aubree",
            occasionTitle = "Birthday / Softball & Band Gear",
            monthDayMmDd = "",
            giftIdeaOrSizes = "Softball bat grip / marching band & camping gear wishlist",
            budgetUsd = 100.0,
            purchased = false,
        ),
        FamilyGiftCelebrationItem(
            id = "gift-chase-1",
            personName = "Chase",
            occasionTitle = "Birthday / Baseball, Football & PS5",
            monthDayMmDd = "",
            giftIdeaOrSizes = "Baseball glove / BICYFL cleats / extra PS5 DualSense controller",
            budgetUsd = 100.0,
            purchased = false,
        ),
        FamilyGiftCelebrationItem(
            id = "gift-donna-1",
            personName = "Mom (Donna)",
            occasionTitle = "Mother's Day & Birthday",
            monthDayMmDd = "",
            giftIdeaOrSizes = "Favorite flowers, framed kids photo & Birdsboro family dinner",
            budgetUsd = 75.0,
            purchased = false,
        ),
    )

    fun parseItems(rawJson: String?): List<FamilyGiftCelebrationItem> {
        if (rawJson.isNullOrBlank()) return defaultItems()
        val arr = extractArraySliceV66(rawJson, "gifts").ifBlank { rawJson }
        val objs = Wave10JsonCodec.splitTopLevelObjects(arr)
        if (objs.isEmpty()) return defaultItems()
        return objs.mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val person = Wave10JsonCodec.getString(o, "personName", "").ifBlank { return@mapNotNull null }
            FamilyGiftCelebrationItem(
                id = id,
                personName = person,
                occasionTitle = Wave10JsonCodec.getString(o, "occasionTitle", "Gift Idea"),
                monthDayMmDd = Wave10JsonCodec.getString(o, "monthDayMmDd", ""),
                giftIdeaOrSizes = Wave10JsonCodec.getString(o, "giftIdeaOrSizes", ""),
                budgetUsd = Wave10JsonCodec.getDouble(o, "budgetUsd", 50.0).coerceAtLeast(0.0),
                purchased = getBoolV66(o, "purchased", false),
            )
        }.ifEmpty { defaultItems() }
    }

    fun encodeItems(items: List<FamilyGiftCelebrationItem>): String = buildString {
        append("{\"gifts\":[")
        items.forEachIndexed { idx, g ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(g.id)}\",")
            append("\"personName\":\"${Wave10JsonCodec.esc(g.personName)}\",")
            append("\"occasionTitle\":\"${Wave10JsonCodec.esc(g.occasionTitle)}\",")
            append("\"monthDayMmDd\":\"${Wave10JsonCodec.esc(g.monthDayMmDd)}\",")
            append("\"giftIdeaOrSizes\":\"${Wave10JsonCodec.esc(g.giftIdeaOrSizes)}\",")
            append("\"budgetUsd\":${roundCentsV66(g.budgetUsd)},")
            append("\"purchased\":${g.purchased}")
            append("}")
        }
        append("]}")
    }

    fun evaluateCountdowns(items: List<FamilyGiftCelebrationItem>, today: LocalDate): List<EvaluatedGiftCelebration> =
        items.map { item ->
            val mmDd = item.monthDayMmDd.trim()
            val parts = mmDd.split("-")
            val m = parts.getOrNull(0)?.toIntOrNull()
            val d = parts.getOrNull(1)?.toIntOrNull()
            if (m != null && d != null && m in 1..12 && d in 1..31) {
                val nextDate = runCatching {
                    val thisYear = LocalDate.of(today.year, m, d.coerceAtMost(LocalDate.of(today.year, m, 1).lengthOfMonth()))
                    if (thisYear.isBefore(today)) thisYear.plusYears(1) else thisYear
                }.getOrNull()
                if (nextDate != null) {
                    val days = ChronoUnit.DAYS.between(today, nextDate)
                    EvaluatedGiftCelebration(
                        item = item,
                        daysUntilNextOccurrence = days,
                        countdownLabel = if (days == 0L) "🎉 TODAY!" else "In $days days ($nextDate)",
                    )
                } else {
                    EvaluatedGiftCelebration(item, null, "Set MM-DD date")
                }
            } else {
                EvaluatedGiftCelebration(item, null, "Anytime Idea")
            }
        }.sortedBy { it.daysUntilNextOccurrence ?: 9999L }
}

// ============================================================================
// 6. ANDROID AUTO MIRROR (PHASE 4) — PARKED CLINIC ARRIVAL & TIME-CLOCK HANDOFF
// ============================================================================

data class ParkedClinicHandoffState(
    val lastDateIso: String = "",
    val clinicId: String = "exeter",
    val clinicName: String = "Exeter",
    val parkedTime12h: String = "",
    val departedTime12h: String = "",
    val lotBayNote: String = "Front Staff Lot",
    val lastActionType: String = "", // "ARRIVED_AND_CLOCKED_IN" | "CLOCKED_OUT_HEADING_HOME"
)

object AndroidAutoParkedArrivalHandoffEngine {
    const val SETTINGS_KEY = "v66ParkedClinicHandoffJson"
    const val CMD_PARKED_ARRIVAL_HANDOFF = "cmd:parked_arrival_handoff"

    fun parseState(rawJson: String?): ParkedClinicHandoffState {
        if (rawJson.isNullOrBlank()) return ParkedClinicHandoffState()
        return ParkedClinicHandoffState(
            lastDateIso = Wave10JsonCodec.getString(rawJson, "lastDateIso", ""),
            clinicId = Wave10JsonCodec.getString(rawJson, "clinicId", "exeter"),
            clinicName = Wave10JsonCodec.getString(rawJson, "clinicName", "Exeter"),
            parkedTime12h = Wave10JsonCodec.getString(rawJson, "parkedTime12h", ""),
            departedTime12h = Wave10JsonCodec.getString(rawJson, "departedTime12h", ""),
            lotBayNote = Wave10JsonCodec.getString(rawJson, "lotBayNote", "Front Staff Lot"),
            lastActionType = Wave10JsonCodec.getString(rawJson, "lastActionType", ""),
        )
    }

    fun encodeState(st: ParkedClinicHandoffState): String = buildString {
        append("{")
        append("\"lastDateIso\":\"${Wave10JsonCodec.esc(st.lastDateIso)}\",")
        append("\"clinicId\":\"${Wave10JsonCodec.esc(st.clinicId)}\",")
        append("\"clinicName\":\"${Wave10JsonCodec.esc(st.clinicName)}\",")
        append("\"parkedTime12h\":\"${Wave10JsonCodec.esc(st.parkedTime12h)}\",")
        append("\"departedTime12h\":\"${Wave10JsonCodec.esc(st.departedTime12h)}\",")
        append("\"lotBayNote\":\"${Wave10JsonCodec.esc(st.lotBayNote)}\",")
        append("\"lastActionType\":\"${Wave10JsonCodec.esc(st.lastActionType)}\"")
        append("}")
    }

    fun buildCarDeckRow(
        todayIso: String,
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        settings: Map<String, String>,
    ): CarMediaDeckItem {
        val activeEntry = timeEntries.firstOrNull { it.isActive }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val clinicMap = clinics.associateBy { it.id }
        val st = parseState(settings[SETTINGS_KEY])

        return if (activeEntry == null) {
            val cid = todayShift?.clinicId ?: "exeter"
            val cname = clinicMap[cid]?.name ?: cid
            val parkedSuffix = if (st.lastDateIso == todayIso && st.parkedTime12h.isNotBlank()) {
                " · Last parked ${st.parkedTime12h} (${st.lotBayNote})"
            } else ""
            CarMediaDeckItem(
                mediaId = CMD_PARKED_ARRIVAL_HANDOFF,
                title = "🅿️ Parked @ $cname → Stamp Lot & Clock In",
                subtitle = "1-tap Kia Soul arrival handoff · Punches clock + syncs Pixel Watch 4$parkedSuffix",
                isBrowsable = false,
            )
        } else {
            val cname = clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
            val donnaMatches = DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
                todayIso = todayIso,
                errands = DonnaErrandAndShiftBundlerEngine.parseErrands(settings[DonnaErrandAndShiftBundlerEngine.SETTINGS_KEY])
                    .filter { !it.completed },
                shifts = shifts,
                clinics = clinics,
            ).filter { it.recommendedShiftDateIso == todayIso }
            val donnaHint = if (donnaMatches.isNotEmpty()) {
                " · +${donnaMatches.size} Mom Donna stop on corridor!"
            } else {
                " · Direct route home to 19508"
            }
            CarMediaDeckItem(
                mediaId = CMD_PARKED_ARRIVAL_HANDOFF,
                title = "🏁 Back in Kia @ $cname → Clock Out & Drive-Home Handoff",
                subtitle = "Punches out, syncs Watch & announces Mom/19508 drive-home stops$donnaHint",
                isBrowsable = false,
            )
        }
    }
}
