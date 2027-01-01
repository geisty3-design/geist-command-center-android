package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine
import com.geist.commandcenter.data.Cfb27Madden27PlaySuiteState
import com.geist.commandcenter.data.GameSliderAndRulesProfile
import com.geist.commandcenter.data.LatePhillyGameSleepGuardEngine
import com.geist.commandcenter.data.PlayedFootballMatchLog
import com.geist.commandcenter.data.SituationalMoneyPlay
import com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.UUID

@Composable
fun Cfb27AndMadden27GamedayPlayCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[Cfb27Madden27GamedayPlayEngine.SETTINGS_KEY]
    val suite = remember(rawJson) { Cfb27Madden27GamedayPlayEngine.parseState(rawJson) }

    val activeKey = suite.activeGameKey
    val isMadden = activeKey == Cfb27Madden27GamedayPlayEngine.KEY_MADDEN27
    val activeProfile = if (isMadden) suite.madden27Profile else suite.cfb27Profile
    val activeEntity = state.downtimeGames.firstOrNull { it.id == activeKey }
    val userTeamLabel = activeEntity?.teamName?.ifBlank {
        if (isMadden) "Philadelphia Eagles" else "Penn State"
    } ?: if (isMadden) "Philadelphia Eagles" else "Penn State"

    var subMode by remember { mutableStateOf("live") } // live | calls | chart | sliders

    // Live Scoreboard & Match Logger state
    var weekStageDraft by remember(activeEntity?.seasonLabel) {
        mutableStateOf(activeEntity?.seasonLabel?.substringAfter("—")?.trim()?.ifBlank { "Week 1" } ?: "Week 1")
    }
    var opponentDraft by remember { mutableStateOf("") }
    var isHomeDraft by remember { mutableStateOf(true) }
    var userScoreDraft by remember { mutableIntStateOf(0) }
    var oppScoreDraft by remember { mutableIntStateOf(0) }
    var turnoverDiffDraft by remember { mutableIntStateOf(0) }
    var standoutDraft by remember { mutableStateOf("") }

    // Money Plays state
    var selectedSituation by remember { mutableStateOf("3RD_SHORT") }
    var newFormation by remember { mutableStateOf("") }
    var newPlayName by remember { mutableStateOf("") }
    var newReadNote by remember { mutableStateOf("") }

    // 4th-Down & 2-PT Chart state
    var chartZone by remember { mutableStateOf("MIDFIELD") }
    var chartYtg by remember { mutableIntStateOf(3) }
    var chartScoreDiff by remember { mutableIntStateOf(-2) }
    var chartFourthQtr by remember { mutableStateOf(false) }

    // Slider Editor drafts
    var diffDraft by remember(activeKey, activeProfile.difficulty) { mutableStateOf(activeProfile.difficulty) }
    var qtrDraft by remember(activeKey, activeProfile.quarterMinutes) { mutableIntStateOf(activeProfile.quarterMinutes) }
    var accelDraft by remember(activeKey, activeProfile.accelClockSeconds) { mutableIntStateOf(activeProfile.accelClockSeconds) }
    var offPbDraft by remember(activeKey, activeProfile.offensePlaybook) { mutableStateOf(activeProfile.offensePlaybook) }
    var defPbDraft by remember(activeKey, activeProfile.defensePlaybook) { mutableStateOf(activeProfile.defensePlaybook) }
    var sliderNotesDraft by remember(activeKey, activeProfile.sliderNotes) { mutableStateOf(activeProfile.sliderNotes) }
    var houseRulesDraft by remember(activeKey, activeProfile.houseRules) { mutableStateOf(activeProfile.houseRules) }

    fun saveSuite(next: Cfb27Madden27PlaySuiteState) {
        viewModel.saveSetting(
            Cfb27Madden27GamedayPlayEngine.SETTINGS_KEY,
            Cfb27Madden27GamedayPlayEngine.encodeState(next),
        )
    }

    val summary = remember(suite.matchLogs, activeKey) {
        Cfb27Madden27GamedayPlayEngine.summarizePlayedGames(suite.matchLogs, activeKey)
    }

    val bedtimeCheck = remember(
        todayIso,
        activeProfile.quarterMinutes,
        activeProfile.accelClockSeconds,
        state.shifts,
        state.clinics,
        state.settings[LatePhillyGameSleepGuardEngine.SETTINGS_KEY],
        state.settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY],
    ) {
        Cfb27Madden27GamedayPlayEngine.evaluateOneMoreGameWindow(
            todayIso = todayIso,
            nowLocalTime = LocalTime.now(),
            quarterMinutes = activeProfile.quarterMinutes,
            accelClockSeconds = activeProfile.accelClockSeconds,
            shifts = state.shifts,
            clinics = state.clinics,
            sleepPrefsJson = state.settings[LatePhillyGameSleepGuardEngine.SETTINGS_KEY],
            bufferProfileJson = state.settings[WeekdayCorridorBufferTunerEngine.SETTINGS_KEY],
        )
    }

    CollapsibleBentoCard(
        title = "CFB 27 & Madden 27 Gameday Play Hub",
        subtitle = "Live match scoreboard, record/week auto-advancer, money-play call sheet, 4th-down/2-PT chart & Heisman/All-Madden sliders",
        badgeText = if (summary.gamesPlayed > 0) "${summary.wins}-${summary.losses} (${summary.streakLabel})" else "${activeProfile.difficulty} · ${activeProfile.quarterMinutes}m",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = true,
    ) {
        // Game Switcher: College Football 27 vs Madden 27
        SegmentedPillRow(
            options = listOf(
                Cfb27Madden27GamedayPlayEngine.KEY_CFB27 to "🏈 College Football 27",
                Cfb27Madden27GamedayPlayEngine.KEY_MADDEN27 to "🦅 Madden 27",
            ),
            selected = activeKey,
            onSelect = { saveSuite(suite.copy(activeGameKey = it)) },
        )

        // One-More-Game Clinic Sleep Guard Banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = when (bedtimeCheck.statusTier) {
                "PAST_CLINIC_CURFEW" -> MaterialTheme.colorScheme.errorContainer
                "TIGHT_QUICK_MODE" -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = bedtimeCheck.headline,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(10.dp),
            )
        }

        // 4 Playing Tools Sub-Pills
        SegmentedPillRow(
            options = listOf(
                "live" to "🎮 Play & Box",
                "calls" to "📋 Money Plays",
                "chart" to "📊 4th & 2-PT",
                "sliders" to "🎚️ Sliders",
            ),
            selected = subMode,
            onSelect = { subMode = it },
        )

        when (subMode) {
            "live" -> {
                if (summary.gamesPlayed > 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Logged: ${summary.wins}-${summary.losses}${if (summary.ties > 0) "-${summary.ties}" else ""} · Streak ${summary.streakLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${summary.avgPointsFor} PPG vs ${summary.avgPointsAgainst} PA · TO ${if (summary.netTurnoverMargin >= 0) "+${summary.netTurnoverMargin}" else "${summary.netTurnoverMargin}"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Live Couch Scoreboard Counter
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$userTeamLabel ${if (isHomeDraft) "vs" else "@"} ${opponentDraft.ifBlank { "Opponent" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            FilterChip(
                                selected = isHomeDraft,
                                onClick = { isHomeDraft = !isHomeDraft },
                                label = { Text(if (isHomeDraft) "🏟️ Home" else "✈️ Road") },
                            )
                        }

                        // User Score Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "YOU: $userScoreDraft",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(onClick = { userScoreDraft += 7 }) { Text("+7") }
                                OutlinedButton(onClick = { userScoreDraft += 3 }) { Text("+3") }
                                OutlinedButton(onClick = { userScoreDraft += 2 }) { Text("+2") }
                                OutlinedButton(onClick = { userScoreDraft = (userScoreDraft - 1).coerceAtLeast(0) }) { Text("-1") }
                            }
                        }

                        // Opponent Score Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "OPP: $oppScoreDraft",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(onClick = { oppScoreDraft += 7 }) { Text("+7") }
                                OutlinedButton(onClick = { oppScoreDraft += 3 }) { Text("+3") }
                                OutlinedButton(onClick = { oppScoreDraft += 2 }) { Text("+2") }
                                OutlinedButton(onClick = { oppScoreDraft = (oppScoreDraft - 1).coerceAtLeast(0) }) { Text("-1") }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ModernTextField(
                                value = weekStageDraft,
                                onValueChange = { weekStageDraft = it },
                                label = "Week / Bowl / Playoff",
                                modifier = Modifier.weight(0.95f),
                            )
                            ModernTextField(
                                value = opponentDraft,
                                onValueChange = { opponentDraft = it },
                                label = if (isMadden) "NFL Opponent" else "Ranked / School",
                                modifier = Modifier.weight(1.25f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ModernTextField(
                                value = standoutDraft,
                                onValueChange = { standoutDraft = it },
                                label = "MVP / Key Stats (e.g. 315 yds 3 TD, 3 sacks)",
                                modifier = Modifier.weight(1f),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { turnoverDiffDraft -= 1 }) {
                                    Icon(Icons.Default.Remove, contentDescription = "Less TO")
                                }
                                Text(
                                    text = "TO ${if (turnoverDiffDraft >= 0) "+$turnoverDiffDraft" else "$turnoverDiffDraft"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                IconButton(onClick = { turnoverDiffDraft += 1 }) {
                                    Icon(Icons.Default.Add, contentDescription = "More TO")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    val oppClean = opponentDraft.trim().ifBlank { if (isMadden) "Division Rival" else "Conference Opponent" }
                                    val entry = PlayedFootballMatchLog(
                                        id = "match-${UUID.randomUUID().toString().take(8)}",
                                        gameKey = activeKey,
                                        playedDateIso = todayIso,
                                        weekOrStageLabel = weekStageDraft.trim().ifBlank { "Week 1" },
                                        opponent = oppClean,
                                        isHome = isHomeDraft,
                                        userScore = userScoreDraft,
                                        oppScore = oppScoreDraft,
                                        turnoverDiff = turnoverDiffDraft,
                                        standoutPlayerLine = standoutDraft.trim(),
                                    )
                                    saveSuite(suite.copy(matchLogs = listOf(entry) + suite.matchLogs))

                                    // Automatically update Dynasty/Franchise Record & Advance Week in Room!
                                    if (activeEntity != null) {
                                        val nextRecord = Cfb27Madden27GamedayPlayEngine.applyMatchResultToRecord(
                                            currentRecord = activeEntity.record,
                                            userScore = userScoreDraft,
                                            oppScore = oppScoreDraft,
                                            allowTies = isMadden,
                                        )
                                        val nextSeason = Cfb27Madden27GamedayPlayEngine.advanceWeekInSeasonLabel(activeEntity.seasonLabel)
                                        viewModel.updateDowntimeGame(
                                            activeEntity.copy(
                                                record = nextRecord,
                                                seasonLabel = nextSeason,
                                            )
                                        )
                                        weekStageDraft = nextSeason.substringAfter("—").trim().ifBlank { weekStageDraft }
                                    }
                                    Toast.makeText(
                                        context,
                                        "Logged ${entry.resultLetter} $userScoreDraft-$oppScoreDraft vs $oppClean & updated record!",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    opponentDraft = ""
                                    userScoreDraft = 0
                                    oppScoreDraft = 0
                                    turnoverDiffDraft = 0
                                    standoutDraft = ""
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Log Final & Advance Record/Week")
                            }
                            OutlinedButton(
                                onClick = {
                                    userScoreDraft = 0
                                    oppScoreDraft = 0
                                    turnoverDiffDraft = 0
                                },
                            ) {
                                Text("0-0")
                            }
                        }
                    }
                }

                // Recent Match Box-Score Feed
                suite.matchLogs.filter { it.gameKey == activeKey }.take(6).forEach { m ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (m.resultLetter == "W") "🟢 W" else if (m.resultLetter == "L") "🔴 L" else "🟡 T"} ${m.userScore}–${m.oppScore} ${if (m.isHome) "vs" else "@"} ${m.opponent} (${m.weekOrStageLabel})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (m.standoutPlayerLine.isNotBlank()) {
                                    Text(
                                        text = "⭐ ${m.standoutPlayerLine} · TO ${if (m.turnoverDiff >= 0) "+${m.turnoverDiff}" else "${m.turnoverDiff}"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(onClick = { saveSuite(suite.copy(matchLogs = suite.matchLogs.filterNot { it.id == m.id })) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete match log")
                            }
                        }
                    }
                }
            }

            "calls" -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Cfb27Madden27GamedayPlayEngine.SITUATION_TAGS.forEach { (tag, label) ->
                        FilterChip(
                            selected = selectedSituation == tag,
                            onClick = { selectedSituation = tag },
                            label = { Text(label) },
                        )
                    }
                }

                val scopedPlays = suite.moneyPlays.filter { it.gameKey == activeKey && it.situationTag == selectedSituation }
                val displayPlays = if (scopedPlays.isNotEmpty()) scopedPlays else suite.moneyPlays.filter { it.gameKey == activeKey }

                displayPlays.forEach { p ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${p.formation} · ${p.playName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = p.preSnapReadOrAudible,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { saveSuite(suite.copy(moneyPlays = suite.moneyPlays.filterNot { it.id == p.id })) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove play")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Hit Rate: ${p.hitRatePct}% (${p.hitsCount}W / ${p.stuffsCount}L)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            saveSuite(
                                                suite.copy(
                                                    moneyPlays = suite.moneyPlays.map {
                                                        if (it.id == p.id) it.copy(hitsCount = it.hitsCount + 1) else it
                                                    }
                                                )
                                            )
                                        },
                                    ) {
                                        Text("✓ Converted (${p.hitsCount})")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            saveSuite(
                                                suite.copy(
                                                    moneyPlays = suite.moneyPlays.map {
                                                        if (it.id == p.id) it.copy(stuffsCount = it.stuffsCount + 1) else it
                                                    }
                                                )
                                            )
                                        },
                                    ) {
                                        Text("✗ Stuffed (${p.stuffsCount})")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModernTextField(
                        value = newFormation,
                        onValueChange = { newFormation = it },
                        label = "Formation (e.g. Gun Bunch)",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = newPlayName,
                        onValueChange = { newPlayName = it },
                        label = "Play Name",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = newReadNote,
                        onValueChange = { newReadNote = it },
                        label = "Pre-Snap Read / Hot Route Audible",
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (newPlayName.isNotBlank()) {
                                val created = SituationalMoneyPlay(
                                    id = "play-${UUID.randomUUID().toString().take(7)}",
                                    gameKey = activeKey,
                                    situationTag = selectedSituation,
                                    formation = newFormation.trim().ifBlank { "Shotgun" },
                                    playName = newPlayName.trim(),
                                    preSnapReadOrAudible = newReadNote.trim().ifBlank { "Read flat / high-low defender" },
                                )
                                saveSuite(suite.copy(moneyPlays = listOf(created) + suite.moneyPlays))
                                newFormation = ""
                                newPlayName = ""
                                newReadNote = ""
                            }
                        },
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add play")
                    }
                }
            }

            "chart" -> {
                val rec = remember(chartZone, chartYtg, chartScoreDiff, chartFourthQtr) {
                    Cfb27Madden27GamedayPlayEngine.evaluateFourthDownAndTwoPoint(
                        fieldZone = chartZone,
                        yardsToGo = chartYtg,
                        scoreDiff = chartScoreDiff,
                        isFourthQuarter = chartFourthQtr,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "OWN_TERRITORY" to "Own Terr (<45)",
                        "MIDFIELD" to "Midfield (45–Opp 38)",
                        "FG_FRINGE" to "FG Fringe (Opp 37–25)",
                        "RED_ZONE" to "Red Zone (Opp 24–4)",
                        "GOAL_LINE" to "Goal Line (Opp 3–1)",
                    ).forEach { (z, lbl) ->
                        FilterChip(
                            selected = chartZone == z,
                            onClick = { chartZone = z },
                            label = { Text(lbl) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("4th & ", fontWeight = FontWeight.Bold)
                        IconButton(onClick = { chartYtg = (chartYtg - 1).coerceAtLeast(1) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Less yards")
                        }
                        Text("$chartYtg", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
                        IconButton(onClick = { chartYtg = (chartYtg + 1).coerceAtMost(20) }) {
                            Icon(Icons.Default.Add, contentDescription = "More yards")
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Margin ", fontWeight = FontWeight.Bold)
                        IconButton(onClick = { chartScoreDiff = (chartScoreDiff - 1).coerceAtLeast(-21) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Lower margin")
                        }
                        Text(
                            text = if (chartScoreDiff >= 0) "+$chartScoreDiff" else "$chartScoreDiff",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        IconButton(onClick = { chartScoreDiff = (chartScoreDiff + 1).coerceAtMost(21) }) {
                            Icon(Icons.Default.Add, contentDescription = "Higher margin")
                        }
                    }

                    FilterChip(
                        selected = chartFourthQtr,
                        onClick = { chartFourthQtr = !chartFourthQtr },
                        label = { Text("4th Qtr") },
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(rec.fourthDownVerdict, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(rec.fourthDownReason, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                        Text(rec.twoPointChartVerdict, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            "sliders" -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val diffs = if (isMadden) listOf("All-Madden", "All-Pro", "Pro") else listOf("Heisman", "All-American", "Varsity")
                    diffs.forEach { d ->
                        FilterChip(
                            selected = diffDraft == d,
                            onClick = { diffDraft = d },
                            label = { Text(d) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Quarter Min: ", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { qtrDraft = (qtrDraft - 1).coerceAtLeast(3) }) {
                            Icon(Icons.Default.Remove, contentDescription = null)
                        }
                        Text("${qtrDraft}m", fontWeight = FontWeight.ExtraBold)
                        IconButton(onClick = { qtrDraft = (qtrDraft + 1).coerceAtMost(15) }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Accel Clock: ", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { accelDraft = (accelDraft - 5).coerceAtLeast(10) }) {
                            Icon(Icons.Default.Remove, contentDescription = null)
                        }
                        Text("${accelDraft}s", fontWeight = FontWeight.ExtraBold)
                        IconButton(onClick = { accelDraft = (accelDraft + 5).coerceAtMost(25) }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModernTextField(
                        value = offPbDraft,
                        onValueChange = { offPbDraft = it },
                        label = "Offense Playbook",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = defPbDraft,
                        onValueChange = { defPbDraft = it },
                        label = "Defense Playbook",
                        modifier = Modifier.weight(1f),
                    )
                }

                ModernTextField(
                    value = sliderNotesDraft,
                    onValueChange = { sliderNotesDraft = it },
                    label = "Custom Gameplay Sliders (QB Acc, Pass Block, INT, Speed Parity)",
                    modifier = Modifier.fillMaxWidth(),
                )
                ModernTextField(
                    value = houseRulesDraft,
                    onValueChange = { houseRulesDraft = it },
                    label = "Dynasty / Franchise House Rules",
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val updatedProfile = GameSliderAndRulesProfile(
                                gameKey = activeKey,
                                difficulty = diffDraft,
                                quarterMinutes = qtrDraft,
                                accelClockSeconds = accelDraft,
                                offensePlaybook = offPbDraft.trim(),
                                defensePlaybook = defPbDraft.trim(),
                                sliderNotes = sliderNotesDraft.trim(),
                                houseRules = houseRulesDraft.trim(),
                            )
                            val next = if (isMadden) {
                                suite.copy(madden27Profile = updatedProfile)
                            } else {
                                suite.copy(cfb27Profile = updatedProfile)
                            }
                            saveSuite(next)
                            Toast.makeText(context, "Saved ${if (isMadden) "Madden 27" else "CFB 27"} sliders & playbooks", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Save Sliders & Rules")
                    }
                    OutlinedButton(
                        onClick = {
                            val txt = buildString {
                                appendLine("${if (isMadden) "Madden 27" else "College Football 27"} — $diffDraft (${qtrDraft}m qtrs / ${accelDraft}s accel)")
                                appendLine("Playbooks: Off $offPbDraft | Def $defPbDraft")
                                appendLine("Sliders: $sliderNotesDraft")
                                append("House Rules: $houseRulesDraft")
                            }
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("Football 27 Sliders", txt))
                            Toast.makeText(context, "Copied Sliders & Playbooks", Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy sliders", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
