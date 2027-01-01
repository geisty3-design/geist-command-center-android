package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — CFB 27 & MADDEN 27 GAMEDAY & PLAYING SUITE (v6.5.1)
//   - Upgrades College Football 26 -> College Football 27 ("CFB 27") and
//     Madden 26 -> Madden 27 across Android, Quick Drawer & Web PWA while
//     preserving 100% of existing Dynasty / Franchise saves, recruits & trophies.
//   - Adds hands-on controller gameplay tools ("more to do with playing"):
//     1. Live Match Scoreboard, Box-Score Log & 1-Tap Record + Week Auto-Advancer
//     2. Situational Playbook Call Sheet & Audibles w/ Live Worked/Stuffed Hit-Rate
//     3. Instant 4th-Down Decision & 2-Point Conversion Chart Assistant
//     4. Custom Heisman / All-Madden Sliders, Quarter Length & House-Rules Locker
//     5. "One-More-Game?" Real-Time Match Duration vs. Tomorrow Clinic Leave-By Check
// ============================================================================

private fun getBoolV651(raw: String, field: String, default: Boolean): Boolean {
    val m = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(raw) ?: return default
    return m.groupValues[1] == "true"
}

private fun extractArraySliceV651(rawJson: String, field: String): String {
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

data class PlayedFootballMatchLog(
    val id: String,
    val gameKey: String,          // "cfb26" (CFB 27 row ID) | "madden26" (Madden 27 row ID)
    val playedDateIso: String,
    val weekOrStageLabel: String, // e.g. "Week 5", "White Out", "CFP Quarterfinal", "NFC Divisional"
    val opponent: String,
    val isHome: Boolean = true,
    val userScore: Int,
    val oppScore: Int,
    val turnoverDiff: Int = 0,
    val standoutPlayerLine: String = "",
) {
    val resultLetter: String
        get() = when {
            userScore > oppScore -> "W"
            userScore < oppScore -> "L"
            else -> "T"
        }
}

data class SituationalMoneyPlay(
    val id: String,
    val gameKey: String,          // "cfb26" | "madden26"
    val situationTag: String,     // "3RD_SHORT" | "3RD_LONG" | "RED_ZONE" | "TWO_MINUTE" | "DEFENSE_LOCK"
    val formation: String,
    val playName: String,
    val preSnapReadOrAudible: String,
    val hitsCount: Int = 0,
    val stuffsCount: Int = 0,
) {
    val hitRatePct: Int
        get() {
            val total = hitsCount + stuffsCount
            return if (total == 0) 0 else ((hitsCount * 100.0) / total.toDouble()).roundToInt()
        }
}

data class GameSliderAndRulesProfile(
    val gameKey: String,          // "cfb26" | "madden26"
    val difficulty: String,       // "Heisman" | "All-American" | "All-Madden" | "All-Pro"
    val quarterMinutes: Int = 8,
    val accelClockSeconds: Int = 20,
    val offensePlaybook: String = "",
    val defensePlaybook: String = "",
    val sliderNotes: String = "",
    val houseRules: String = "",
)

data class Cfb27Madden27PlaySuiteState(
    val activeGameKey: String = "cfb26",
    val matchLogs: List<PlayedFootballMatchLog> = emptyList(),
    val moneyPlays: List<SituationalMoneyPlay> = emptyList(),
    val cfb27Profile: GameSliderAndRulesProfile = Cfb27Madden27GamedayPlayEngine.defaultCfb27Profile(),
    val madden27Profile: GameSliderAndRulesProfile = Cfb27Madden27GamedayPlayEngine.defaultMadden27Profile(),
)

data class PlayedGamesAnalyticsSummary(
    val gamesPlayed: Int,
    val wins: Int,
    val losses: Int,
    val ties: Int,
    val avgPointsFor: Double,
    val avgPointsAgainst: Double,
    val netTurnoverMargin: Int,
    val streakLabel: String,
)

data class FourthDownAndTwoPtRecommendation(
    val fourthDownVerdict: String,
    val fourthDownReason: String,
    val twoPointChartVerdict: String,
)

data class OneMoreGameBedtimeCheck(
    val estimatedRealMinutesToPlay: Int,
    val projectedFinish12h: String,
    val tomorrowClinicName: String,
    val hasTomorrowClinic: Boolean,
    val targetLightsOut12h: String,
    val statusTier: String, // CLEAR_FULL_GAME | TIGHT_QUICK_MODE | PAST_CLINIC_CURFEW
    val headline: String,
)

object Cfb27Madden27GamedayPlayEngine {
    const val SETTINGS_KEY = "v651Cfb27Madden27PlaySuiteJson"

    // Keep DB row IDs "cfb26" / "madden26" backward-compatible while displaying CFB 27 & Madden 27 everywhere
    const val KEY_CFB27 = "cfb26"
    const val KEY_MADDEN27 = "madden26"

    val SITUATION_TAGS: List<Pair<String, String>> = listOf(
        "3RD_SHORT" to "3rd & Short / Goal Line",
        "3RD_LONG" to "3rd & Long / Blitz Beater",
        "RED_ZONE" to "Red Zone (Inside 15)",
        "TWO_MINUTE" to "2-Min Drill / 4th Down",
        "DEFENSE_LOCK" to "3rd-Down Defense Stop",
    )

    fun displayShortTitleForId(idOrTag: String): String {
        val lower = idOrTag.lowercase(Locale.US)
        return if (lower.contains("madden")) "Madden 27" else "CFB 27"
    }

    fun displayFullTitleForId(idOrTitle: String): String {
        val lower = idOrTitle.lowercase(Locale.US)
        return when {
            lower.contains("college football") || lower == "cfb26" || lower == "cfb27" -> "College Football 27"
            lower.contains("madden") -> "Madden 27"
            else -> idOrTitle
        }
    }

    fun normalizeLegacyGameTag(rawTag: String): String = when (rawTag.trim()) {
        "CFB 26", "cfb26", "cfb27" -> "CFB 27"
        "Madden 26", "madden26", "madden27" -> "Madden 27"
        else -> rawTag.ifBlank { "CFB 27" }
    }

    fun defaultCfb27Profile(): GameSliderAndRulesProfile = GameSliderAndRulesProfile(
        gameKey = KEY_CFB27,
        difficulty = "Heisman",
        quarterMinutes = 8,
        accelClockSeconds = 20,
        offensePlaybook = "Penn State Multiple / Spread RPO",
        defensePlaybook = "4-2-5 Multiple Press",
        sliderNotes = "QB Acc 45 · Pass Block 54 · Run Block 50 · INT 35 · Speed Parity 58",
        houseRules = "Max 3x play-call limit per game · Realistic 4th-down chart · PA/Mid-Atlantic recruiting focus",
    )

    fun defaultMadden27Profile(): GameSliderAndRulesProfile = GameSliderAndRulesProfile(
        gameKey = KEY_MADDEN27,
        difficulty = "All-Madden",
        quarterMinutes = 9,
        accelClockSeconds = 20,
        offensePlaybook = "Philadelphia Eagles Spread / RPO",
        defensePlaybook = "Vic Fangio 3-4 / Nickel Match",
        sliderNotes = "User Pass Block 55 · CPU Pass Reaction 52 · INT 32 · Tackling 48 · Speed Threshold 45",
        houseRules = "No cheese trade exploits · Realistic cap rollover · Must play division road games live",
    )

    fun defaultMoneyPlays(): List<SituationalMoneyPlay> = listOf(
        SituationalMoneyPlay(
            id = "play-cfb-mesh",
            gameKey = KEY_CFB27,
            situationTag = "3RD_SHORT",
            formation = "Gun Trips TE",
            playName = "Mesh Spot / RPO Alert Bubble",
            preSnapReadOrAudible = "Read flat defender: soft box = handoff/bubble; blitz = hit shallow mesh crosser",
            hitsCount = 4,
            stuffsCount = 1,
        ),
        SituationalMoneyPlay(
            id = "play-cfb-dagger",
            gameKey = KEY_CFB27,
            situationTag = "3RD_LONG",
            formation = "Gun Bunch Offset",
            playName = "Y-Trail / Dagger Seam",
            preSnapReadOrAudible = "Cover 2 = high-point TE seam; Cover 3/4 = hit backside dig behind cleared-out vertical",
            hitsCount = 3,
            stuffsCount = 1,
        ),
        SituationalMoneyPlay(
            id = "play-cfb-def",
            gameKey = KEY_CFB27,
            situationTag = "DEFENSE_LOCK",
            formation = "Nickel 3-3 Mint / Over",
            playName = "Cover 3 Cloud Match (Shade Underneath)",
            preSnapReadOrAudible = "User weak-side hook LB to jump RPO glance/slant; QB spy vs scramblers",
            hitsCount = 5,
            stuffsCount = 2,
        ),
        SituationalMoneyPlay(
            id = "play-mad-push",
            gameKey = KEY_MADDEN27,
            situationTag = "3RD_SHORT",
            formation = "Gun Wing Slot Offset / Goal Line",
            playName = "QB Sneak / Inside Zone RPO Peek",
            preSnapReadOrAudible = "Count box hats: 6 in box = Inside Zone; nickel blitz = RPO slant",
            hitsCount = 5,
            stuffsCount = 1,
        ),
        SituationalMoneyPlay(
            id = "play-mad-redzone",
            gameKey = KEY_MADDEN27,
            situationTag = "RED_ZONE",
            formation = "Gun Tight Y Off",
            playName = "Red Zone Scissors / Texas Angle",
            preSnapReadOrAudible = "RB Texas angle beats man LB; corner route vs Cover 3 flat drop",
            hitsCount = 3,
            stuffsCount = 1,
        ),
        SituationalMoneyPlay(
            id = "play-mad-def",
            gameKey = KEY_MADDEN27,
            situationTag = "DEFENSE_LOCK",
            formation = "Nickel Over / Dollar 3-2",
            playName = "Cover 4 Quarters / Double Mable",
            preSnapReadOrAudible = "Put DE in hard flat vs bunch side & user middle read",
            hitsCount = 4,
            stuffsCount = 1,
        ),
    )

    private fun parseProfileObj(rawObj: String, fallback: GameSliderAndRulesProfile): GameSliderAndRulesProfile {
        if (rawObj.isBlank()) return fallback
        return GameSliderAndRulesProfile(
            gameKey = fallback.gameKey,
            difficulty = Wave10JsonCodec.getString(rawObj, "difficulty", fallback.difficulty),
            quarterMinutes = Wave10JsonCodec.getInt(rawObj, "quarterMinutes", fallback.quarterMinutes).coerceIn(3, 15),
            accelClockSeconds = Wave10JsonCodec.getInt(rawObj, "accelClockSeconds", fallback.accelClockSeconds).coerceIn(10, 25),
            offensePlaybook = Wave10JsonCodec.getString(rawObj, "offensePlaybook", fallback.offensePlaybook),
            defensePlaybook = Wave10JsonCodec.getString(rawObj, "defensePlaybook", fallback.defensePlaybook),
            sliderNotes = Wave10JsonCodec.getString(rawObj, "sliderNotes", fallback.sliderNotes),
            houseRules = Wave10JsonCodec.getString(rawObj, "houseRules", fallback.houseRules),
        )
    }

    private fun extractObjSlice(rawJson: String, field: String): String {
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
        return ""
    }

    fun parseState(rawJson: String?): Cfb27Madden27PlaySuiteState {
        if (rawJson.isNullOrBlank()) {
            return Cfb27Madden27PlaySuiteState(moneyPlays = defaultMoneyPlays())
        }
        val active = Wave10JsonCodec.getString(rawJson, "activeGameKey", KEY_CFB27)
        val logsArr = extractArraySliceV651(rawJson, "matchLogs")
        val playsArr = extractArraySliceV651(rawJson, "moneyPlays")

        val parsedLogs = Wave10JsonCodec.splitTopLevelObjects(logsArr).mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val opp = Wave10JsonCodec.getString(o, "opponent", "").ifBlank { return@mapNotNull null }
            PlayedFootballMatchLog(
                id = id,
                gameKey = if (Wave10JsonCodec.getString(o, "gameKey", KEY_CFB27).contains("madden")) KEY_MADDEN27 else KEY_CFB27,
                playedDateIso = Wave10JsonCodec.getString(o, "playedDateIso", ""),
                weekOrStageLabel = Wave10JsonCodec.getString(o, "weekOrStageLabel", "Week 1"),
                opponent = opp,
                isHome = getBoolV651(o, "isHome", true),
                userScore = Wave10JsonCodec.getInt(o, "userScore", 0).coerceAtLeast(0),
                oppScore = Wave10JsonCodec.getInt(o, "oppScore", 0).coerceAtLeast(0),
                turnoverDiff = Wave10JsonCodec.getInt(o, "turnoverDiff", 0).coerceIn(-10, 10),
                standoutPlayerLine = Wave10JsonCodec.getString(o, "standoutPlayerLine", ""),
            )
        }

        val parsedPlays = Wave10JsonCodec.splitTopLevelObjects(playsArr).mapNotNull { o ->
            val id = Wave10JsonCodec.getString(o, "id", "").ifBlank { return@mapNotNull null }
            val name = Wave10JsonCodec.getString(o, "playName", "").ifBlank { return@mapNotNull null }
            SituationalMoneyPlay(
                id = id,
                gameKey = if (Wave10JsonCodec.getString(o, "gameKey", KEY_CFB27).contains("madden")) KEY_MADDEN27 else KEY_CFB27,
                situationTag = Wave10JsonCodec.getString(o, "situationTag", "3RD_SHORT"),
                formation = Wave10JsonCodec.getString(o, "formation", "Shotgun"),
                playName = name,
                preSnapReadOrAudible = Wave10JsonCodec.getString(o, "preSnapReadOrAudible", ""),
                hitsCount = Wave10JsonCodec.getInt(o, "hitsCount", 0).coerceAtLeast(0),
                stuffsCount = Wave10JsonCodec.getInt(o, "stuffsCount", 0).coerceAtLeast(0),
            )
        }.ifEmpty { defaultMoneyPlays() }

        val cfbProf = parseProfileObj(extractObjSlice(rawJson, "cfb27Profile"), defaultCfb27Profile())
        val madProf = parseProfileObj(extractObjSlice(rawJson, "madden27Profile"), defaultMadden27Profile())

        return Cfb27Madden27PlaySuiteState(
            activeGameKey = if (active.contains("madden")) KEY_MADDEN27 else KEY_CFB27,
            matchLogs = parsedLogs,
            moneyPlays = parsedPlays,
            cfb27Profile = cfbProf,
            madden27Profile = madProf,
        )
    }

    private fun encodeProfile(p: GameSliderAndRulesProfile): String = buildString {
        append("{")
        append("\"gameKey\":\"${Wave10JsonCodec.esc(p.gameKey)}\",")
        append("\"difficulty\":\"${Wave10JsonCodec.esc(p.difficulty)}\",")
        append("\"quarterMinutes\":${p.quarterMinutes},")
        append("\"accelClockSeconds\":${p.accelClockSeconds},")
        append("\"offensePlaybook\":\"${Wave10JsonCodec.esc(p.offensePlaybook)}\",")
        append("\"defensePlaybook\":\"${Wave10JsonCodec.esc(p.defensePlaybook)}\",")
        append("\"sliderNotes\":\"${Wave10JsonCodec.esc(p.sliderNotes)}\",")
        append("\"houseRules\":\"${Wave10JsonCodec.esc(p.houseRules)}\"")
        append("}")
    }

    fun encodeState(state: Cfb27Madden27PlaySuiteState): String = buildString {
        append("{")
        append("\"activeGameKey\":\"${Wave10JsonCodec.esc(state.activeGameKey)}\",")
        append("\"cfb27Profile\":${encodeProfile(state.cfb27Profile)},")
        append("\"madden27Profile\":${encodeProfile(state.madden27Profile)},")
        append("\"matchLogs\":[")
        state.matchLogs.take(80).forEachIndexed { idx, m ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(m.id)}\",")
            append("\"gameKey\":\"${Wave10JsonCodec.esc(m.gameKey)}\",")
            append("\"playedDateIso\":\"${Wave10JsonCodec.esc(m.playedDateIso)}\",")
            append("\"weekOrStageLabel\":\"${Wave10JsonCodec.esc(m.weekOrStageLabel)}\",")
            append("\"opponent\":\"${Wave10JsonCodec.esc(m.opponent)}\",")
            append("\"isHome\":${m.isHome},")
            append("\"userScore\":${m.userScore},")
            append("\"oppScore\":${m.oppScore},")
            append("\"turnoverDiff\":${m.turnoverDiff},")
            append("\"standoutPlayerLine\":\"${Wave10JsonCodec.esc(m.standoutPlayerLine)}\"")
            append("}")
        }
        append("],\"moneyPlays\":[")
        state.moneyPlays.forEachIndexed { idx, p ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${Wave10JsonCodec.esc(p.id)}\",")
            append("\"gameKey\":\"${Wave10JsonCodec.esc(p.gameKey)}\",")
            append("\"situationTag\":\"${Wave10JsonCodec.esc(p.situationTag)}\",")
            append("\"formation\":\"${Wave10JsonCodec.esc(p.formation)}\",")
            append("\"playName\":\"${Wave10JsonCodec.esc(p.playName)}\",")
            append("\"preSnapReadOrAudible\":\"${Wave10JsonCodec.esc(p.preSnapReadOrAudible)}\",")
            append("\"hitsCount\":${p.hitsCount},")
            append("\"stuffsCount\":${p.stuffsCount}")
            append("}")
        }
        append("]}")
    }

    /**
     * Parses a W-L or W-L-T record string (e.g. "9-1" or "10-3-1") and applies the newly played match outcome!
     */
    fun applyMatchResultToRecord(currentRecord: String, userScore: Int, oppScore: Int, allowTies: Boolean): String {
        val nums = Regex("""\d+""").findAll(currentRecord).mapNotNull { it.value.toIntOrNull() }.toList()
        var w = nums.getOrElse(0) { 0 }
        var l = nums.getOrElse(1) { 0 }
        var t = nums.getOrElse(2) { 0 }
        when {
            userScore > oppScore -> w += 1
            userScore < oppScore -> l += 1
            allowTies -> t += 1
            else -> w += 1
        }
        return if (t > 0) "$w-$l-$t" else "$w-$l"
    }

    /**
     * Increments "Week N" inside a season label (e.g. "Year 2 — Week 4" -> "Year 2 — Week 5").
     */
    fun advanceWeekInSeasonLabel(currentSeasonLabel: String): String {
        val m = Regex("""(?i)(week\s*)(\d+)""").find(currentSeasonLabel) ?: return currentSeasonLabel
        val nextWk = (m.groupValues[2].toIntOrNull() ?: 1) + 1
        return currentSeasonLabel.replaceRange(m.range, "${m.groupValues[1]}$nextWk")
    }

    fun summarizePlayedGames(logs: List<PlayedFootballMatchLog>, gameKey: String): PlayedGamesAnalyticsSummary {
        val scoped = logs.filter { it.gameKey == gameKey }
        if (scoped.isEmpty()) {
            return PlayedGamesAnalyticsSummary(0, 0, 0, 0, 0.0, 0.0, 0, "No games logged yet")
        }
        val w = scoped.count { it.userScore > it.oppScore }
        val l = scoped.count { it.userScore < it.oppScore }
        val t = scoped.count { it.userScore == it.oppScore }
        val avgFor = ((scoped.sumOf { it.userScore }.toDouble() / scoped.size) * 10.0).roundToInt() / 10.0
        val avgAgainst = ((scoped.sumOf { it.oppScore }.toDouble() / scoped.size) * 10.0).roundToInt() / 10.0
        val toMargin = scoped.sumOf { it.turnoverDiff }

        val firstRes = scoped.first().resultLetter
        var run = 0
        for (g in scoped) {
            if (g.resultLetter == firstRes) run++ else break
        }
        return PlayedGamesAnalyticsSummary(
            gamesPlayed = scoped.size,
            wins = w,
            losses = l,
            ties = t,
            avgPointsFor = avgFor,
            avgPointsAgainst = avgAgainst,
            netTurnoverMargin = toMargin,
            streakLabel = "${firstRes}$run",
        )
    }

    /**
     * Analytical 4th-Down & 2-Point Conversion Chart Assistant while holding the controller.
     * @param fieldZone "OWN_TERRITORY" | "MIDFIELD" | "FG_FRINGE" | "RED_ZONE" | "GOAL_LINE"
     * @param yardsToGo 1..20
     * @param scoreDiff userScore - oppScore (positive = leading, negative = trailing)
     * @param isFourthQuarter true when in 4th quarter / late 2nd half
     */
    fun evaluateFourthDownAndTwoPoint(
        fieldZone: String,
        yardsToGo: Int,
        scoreDiff: Int,
        isFourthQuarter: Boolean,
    ): FourthDownAndTwoPtRecommendation {
        val ytg = yardsToGo.coerceIn(1, 30)
        val (verdict, reason) = when {
            isFourthQuarter && scoreDiff < 0 && (abs(scoreDiff) > 3 || fieldZone !in setOf("FG_FRINGE", "RED_ZONE", "GOAL_LINE")) && ytg <= 10 ->
                "🟢 GO FOR IT" to "Trailing late (${scoreDiff}) — giving back possession costs more win probability than going on 4th & $ytg."
            fieldZone == "GOAL_LINE" && ytg <= 3 ->
                "🟢 GO FOR IT (Goal Line)" to "4th & $ytg inside the 3: TD equity (~58%+) beats 3 pts, and misses pin opponent at their own 1-yd line!"
            fieldZone == "MIDFIELD" && ytg <= 4 ->
                "🟢 GO FOR IT (No-Man's Land)" to "4th & $ytg near midfield: punting nets <25 hidden yards; dial up your 3rd & Short Mesh/RPO money play."
            fieldZone == "RED_ZONE" && ytg <= 2 ->
                "🟢 GO FOR IT" to "4th & $ytg in Red Zone: high conversion % to cash in 7 pts instead of settling for 3."
            fieldZone in setOf("RED_ZONE", "FG_FRINGE") && isFourthQuarter && scoreDiff in 6..8 ->
                "🟡 KICK FG (Make 2-Possession Lead)" to "Pushing a +$scoreDiff lead to +${scoreDiff + 3} forces opponent into 2 full scoring drives."
            fieldZone in setOf("RED_ZONE", "FG_FRINGE") ->
                "🟡 KICK FIELD GOAL" to "4th & $ytg in kicker range: bank the 3 points rather than low-percentage medium/long conversion."
            fieldZone == "OWN_TERRITORY" && ytg == 1 && !isFourthQuarter && scoreDiff <= 0 ->
                "🟡 AGGRESSIVE GO (4th & 1)" to "4th & 1: QB Sneak / Inside Zone converts ~72%, or punt safe if defense is rolling."
            else ->
                "🔵 PUNT & PIN DEEP" to "4th & $ytg in $fieldZone: flip field position and trust your 3rd-Down Defense lock."
        }

        // Note: scoreDiff here represents score differential AFTER scoring a TD (before XP/2PT), OR live margin reference:
        val twoPtLine = when (scoreDiff) {
            -2 -> "2-PT CHART (After TD @ -2): GO FOR 2 to tie the game!"
            -5 -> "2-PT CHART (After TD @ -5): GO FOR 2 to cut deficit to a 3-pt FG!"
            -8 -> "2-PT CHART (Down 8 after first of two TDs): Analytics say GO FOR 2 now so you know whether you need TD+XP or 4-down mode later!"
            -9, -10 -> "2-PT CHART (After TD @ $scoreDiff): GO FOR 2 to make it a 1-score game (-7 or -8)."
            1 -> "2-PT CHART (Up 1 after TD): GO FOR 2 to push lead to +3 (blocks opponent FG win)!"
            4 -> "2-PT CHART (Up 4 after TD): KICK XP (+5); going for 2 risks staying at +4."
            5 -> "2-PT CHART (Up 5 after TD): GO FOR 2 to reach +7 (full TD+XP cushion)!"
            12 -> "2-PT CHART (Up 12 after TD): GO FOR 2 to reach +14 (two full TDs)!"
            else -> "2-PT CHART (At ${if (scoreDiff >= 0) "+$scoreDiff" else "$scoreDiff"}): Standard KICK XP (+1) unless chasing late clock math."
        }

        return FourthDownAndTwoPtRecommendation(
            fourthDownVerdict = verdict,
            fourthDownReason = reason,
            twoPointChartVerdict = twoPtLine,
        )
    }

    /**
     * Computes whether Chad has enough real-world evening minutes for "One More Full Game"
     * before tonight's target clinic sleep guard lights-out!
     */
    fun evaluateOneMoreGameWindow(
        todayIso: String,
        nowLocalTime: LocalTime,
        quarterMinutes: Int,
        accelClockSeconds: Int,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        sleepPrefsJson: String? = null,
        bufferProfileJson: String? = null,
    ): OneMoreGameBedtimeCheck {
        // Real-world controller duration: ~5.2x total quarter minutes with 20s accel clock (e.g. 8m qtrs ≈ 42m real time)
        val paceFactor = if (accelClockSeconds <= 15) 4.6 else 5.25
        val estRealMin = (quarterMinutes.coerceIn(3, 15) * paceFactor).roundToInt().coerceIn(18, 85)
        val hhMmFmt = DateTimeFormatter.ofPattern("HH:mm")
        val finishTime = nowLocalTime.plusMinutes(estRealMin.toLong())
        val finish12h = CommuteMath.formatTime12h(finishTime.format(hhMmFmt))

        val todayLd = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val tomorrowIso = todayLd.plusDays(1).toString()
        val tomorrowShift = shifts.firstOrNull { it.dateIso == tomorrowIso }
        val clinicMap = clinics.associateBy { it.id }
        val tomorrowClinic = tomorrowShift?.let { clinicMap[it.clinicId] }

        if (tomorrowShift == null) {
            return OneMoreGameBedtimeCheck(
                estimatedRealMinutesToPlay = estRealMin,
                projectedFinish12h = finish12h,
                tomorrowClinicName = "Off-Clinic Tomorrow",
                hasTomorrowClinic = false,
                targetLightsOut12h = "Flexible (Off-Day)",
                statusTier = "CLEAR_FULL_GAME",
                headline = "🟢 Off-Clinic Tomorrow — Fire Up Another Full Game (~${estRealMin}m · Wraps ~$finish12h)",
            )
        }

        val sleepPrefs = LatePhillyGameSleepGuardEngine.parsePrefs(sleepPrefsJson)
        val bufferProfile = WeekdayCorridorBufferTunerEngine.parseProfile(bufferProfileJson)
        val tuned = WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
            dateIso = tomorrowIso,
            startTime24 = tomorrowShift.startTime,
            estDriveMinutes = tomorrowClinic?.estDriveMinutes ?: 25,
            baseBufferMinutes = tomorrowShift.bufferMinutes,
            profile = bufferProfile,
        )
        val lbParts = tuned.tunedLeaveBy24.split(":")
        val leaveByMin = (lbParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (lbParts.getOrNull(1)?.toIntOrNull() ?: 0)
        val wakeUpMin = (leaveByMin - sleepPrefs.morningPrepMinutes).coerceAtLeast(240)
        val lightsOutMin = (1440 + wakeUpMin) - (sleepPrefs.targetSleepHours * 60.0).roundToInt()
        val lightsOutMod = ((lightsOutMin % 1440) + 1440) % 1440
        val lightsOut12h = CommuteMath.formatTime12h(LocalTime.of(lightsOutMod / 60, lightsOutMod % 60).format(hhMmFmt))

        val nowEveningMin = if (nowLocalTime.hour < 4) 1440 + nowLocalTime.hour * 60 + nowLocalTime.minute else nowLocalTime.hour * 60 + nowLocalTime.minute
        val finishEveningMin = nowEveningMin + estRealMin
        val cName = tomorrowClinic?.name ?: tomorrowShift.clinicId

        return when {
            finishEveningMin <= lightsOutMin -> OneMoreGameBedtimeCheck(
                estimatedRealMinutesToPlay = estRealMin,
                projectedFinish12h = finish12h,
                tomorrowClinicName = cName,
                hasTomorrowClinic = true,
                targetLightsOut12h = lightsOut12h,
                statusTier = "CLEAR_FULL_GAME",
                headline = "🟢 Clear for 1 Full Game (~${estRealMin}m · Wraps ~$finish12h before $lightsOut12h Lights-Out for $cName)",
            )
            nowEveningMin < lightsOutMin -> OneMoreGameBedtimeCheck(
                estimatedRealMinutesToPlay = estRealMin,
                projectedFinish12h = finish12h,
                tomorrowClinicName = cName,
                hasTomorrowClinic = true,
                targetLightsOut12h = lightsOut12h,
                statusTier = "TIGHT_QUICK_MODE",
                headline = "🟡 Tight Window (~${lightsOutMin - nowEveningMin}m until $lightsOut12h Lights-Out for $cName) — Play Offense-Only / Recruiting Week",
            )
            else -> OneMoreGameBedtimeCheck(
                estimatedRealMinutesToPlay = estRealMin,
                projectedFinish12h = finish12h,
                tomorrowClinicName = cName,
                hasTomorrowClinic = true,
                targetLightsOut12h = lightsOut12h,
                statusTier = "PAST_CLINIC_CURFEW",
                headline = "🔴 Past $lightsOut12h Clinic Sleep Guard ($cName tomorrow) — Save Match for Tomorrow Evening!",
            )
        }
    }
}
