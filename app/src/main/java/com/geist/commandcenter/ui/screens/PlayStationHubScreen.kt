package com.geist.commandcenter.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine
import com.geist.commandcenter.data.DowntimeGameEntity
import com.geist.commandcenter.data.DowntimeTrophyAndWatchlistEngine
import com.geist.commandcenter.data.PlayStationGameEntry
import com.geist.commandcenter.data.PlayStationH2hAndClockLabEngine
import com.geist.commandcenter.data.PlayStationH2hRivalrySeries
import com.geist.commandcenter.data.PlayStationHubLibraryEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.util.UUID

// ============================================================================
// DEDICATED PLAYSTATION TOP-LEVEL HUB (SEASON 2 WAVE 4 · v6.6.0)
// Isolates 100% of PlayStation & gaming into its own calm, purpose-built section:
//   - Sub-Pill 1: 🏈 CFB 27 & Madden 27 (Dynasty/Franchise + Gameday Play Hub + Recruiting/Draft)
//   - Sub-Pill 2: 🎮 PS5 Shelf (All 16 of Chad's PlayStation games + add/edit/Platinum)
//   - Sub-Pill 3: ⚔️ H2H & Clock Lab (Couch vs. Chase, Online vs. Danny & 2-Min Kneel Calculator)
//   - Sub-Pill 4: 🏆 Trophy Vault (Championships & PS5 Platinums)
// ============================================================================

@Composable
fun PlayStationHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    var psSubTab by remember { mutableStateOf("football27") } // football27 | library | h2h | trophies

    val rawLibrary = state.settings[PlayStationHubLibraryEngine.SETTINGS_KEY]
    val psGames = remember(rawLibrary) { PlayStationHubLibraryEngine.parseLibrary(rawLibrary) }
    val nowPlayingCount = psGames.count { it.playStatus == "Now Playing" }
    val platCount = psGames.count { it.platinumEarned || it.playStatus.contains("Platinum") }

    var genreFilter by remember { mutableStateOf("ALL") } // ALL | SPORTS | ACTION_RPG | JURASSIC_SIM
    var newGameTitle by remember { mutableStateOf("") }
    var newGameBadge by remember { mutableStateOf("") }
    var newGameGenre by remember { mutableStateOf("ACTION_RPG") }

    fun saveLibrary(next: List<PlayStationGameEntry>) {
        viewModel.saveSetting(
            PlayStationHubLibraryEngine.SETTINGS_KEY,
            PlayStationHubLibraryEngine.encodeLibrary(next),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            ExpressiveScreenHeader(
                eyebrow = "PS5 Command Deck · $nowPlayingCount Now Playing · $platCount Platinums",
                title = "PlayStation Hub",
                subtitle = "College Football 27, Madden 27, MLB The Show 26, Spider-Man, Star Wars Jedi, Hogwarts Legacy, Watch Dogs & Jurassic World Evolution.",
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "football27" to "🏈 CFB & Madden",
                    "clipboard" to "📋 Clipboard 2.0",
                    "career" to "⭐ Career & Philly",
                    "worlds" to "🗺️ Worlds & Parks",
                    "library" to "🎮 Shelf (${psGames.size})",
                    "h2h" to "⚔️ H2H & Clock",
                    "trophies" to "🏆 Trophies",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = psSubTab == key,
                        onClick = { psSubTab = key },
                        label = { Text(label, fontWeight = FontWeight.Bold) },
                    )
                }
            }
        }

        when (psSubTab) {
            "clipboard" -> {
                item {
                    PlayStationCoachClipboardV2Card(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }

            "career" -> {
                item {
                    Mlb26BattingRotationBullpenCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    PlayStationCareerStudioCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    WatchDogsDedSecAndPhillyFranchiseCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }

            "worlds" -> {
                item {
                    SpiderMan2SuitGadgetPhotoCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    OpenWorldCollectibleDistrictCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    JurassicParkArchitectCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    WatchDogsDedSecAndPhillyFranchiseCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }

            "football27" -> {
                item {
                    PlayStationCoachClipboardV2Card(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                state.downtimeGames.forEach { game ->
                    item(key = "ps-dynasty-${game.id}") {
                        PlayStationDynastyFranchiseCard(
                            game = game,
                            onSave = { viewModel.updateDowntimeGame(it) },
                        )
                    }
                }
                item {
                    Cfb27AndMadden27GamedayPlayCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    DynastyRecruitingAndDraftBoardCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    Cfb27PortalAndMadden53CutdownCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    Cfb27ConferenceRealignmentCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }

            "library" -> {
                item {
                    Ps5ThirtyMinuteWeeknightPickerCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    val sportsCnt = psGames.count { it.genreGroup == "SPORTS" }
                    val actionCnt = psGames.count { it.genreGroup == "ACTION_RPG" }
                    val jurassicCnt = psGames.count { it.genreGroup == "JURASSIC_SIM" }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = genreFilter == "ALL",
                            onClick = { genreFilter = "ALL" },
                            label = { Text("All (${psGames.size})") },
                        )
                        FilterChip(
                            selected = genreFilter == "SPORTS",
                            onClick = { genreFilter = "SPORTS" },
                            label = { Text("🏈⚾🏀🏒 Sports ($sportsCnt)") },
                        )
                        FilterChip(
                            selected = genreFilter == "ACTION_RPG",
                            onClick = { genreFilter = "ACTION_RPG" },
                            label = { Text("🕸️⚔️🪄 Story & Open-World ($actionCnt)") },
                        )
                        FilterChip(
                            selected = genreFilter == "JURASSIC_SIM",
                            onClick = { genreFilter = "JURASSIC_SIM" },
                            label = { Text("🦖 Jurassic Parks ($jurassicCnt)") },
                        )
                    }
                }

                val filtered = if (genreFilter == "ALL") psGames else psGames.filter { it.genreGroup == genreFilter }
                items(filtered, key = { it.id }) { g ->
                    Ps5ShelfGameCard(
                        game = g,
                        onUpdate = { updated ->
                            saveLibrary(psGames.map { if (it.id == updated.id) updated else it })
                        },
                        onDelete = {
                            saveLibrary(psGames.filterNot { it.id == g.id })
                        },
                    )
                }

                item {
                    BentoCard {
                        Text(
                            text = "Add Another PlayStation Game to Shelf",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "SPORTS" to "Sports",
                                "ACTION_RPG" to "Action / RPG",
                                "JURASSIC_SIM" to "Park / Strategy",
                            ).forEach { (k, lbl) ->
                                FilterChip(
                                    selected = newGameGenre == k,
                                    onClick = { newGameGenre = k },
                                    label = { Text(lbl) },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ModernTextField(
                                value = newGameTitle,
                                onValueChange = { newGameTitle = it },
                                label = "PS5 Game Title",
                                modifier = Modifier.weight(1.1f),
                            )
                            ModernTextField(
                                value = newGameBadge,
                                onValueChange = { newGameBadge = it },
                                label = "Mode / Goal Note",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Button(
                            onClick = {
                                if (newGameTitle.isNotBlank()) {
                                    val added = PlayStationGameEntry(
                                        id = "ps-${UUID.randomUUID().toString().take(7)}",
                                        title = newGameTitle.trim(),
                                        genreGroup = newGameGenre,
                                        franchiseTag = "PS5 Shelf",
                                        playStatus = "Now Playing",
                                        completionPct = 0,
                                        modeOrStatBadge = newGameBadge.trim().ifBlank { "PS5 Campaign" },
                                        currentObjectiveNote = "Fresh save started",
                                    )
                                    saveLibrary(listOf(added) + psGames)
                                    newGameTitle = ""
                                    newGameBadge = ""
                                }
                            },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Add to PS5 Shelf")
                        }
                    }
                }
            }

            "h2h" -> {
                item {
                    PlayStationH2hAndClockLabCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }

            "trophies" -> {
                item {
                    PlayStationTrophyVaultOnlyCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }
}

@Composable
fun PlayStationDynastyFranchiseCard(
    game: DowntimeGameEntity,
    onSave: (DowntimeGameEntity) -> Unit,
) {
    var teamName by remember(game.id, game.teamName) { mutableStateOf(game.teamName) }
    var season by remember(game.id, game.seasonLabel) { mutableStateOf(game.seasonLabel) }
    var record by remember(game.id, game.record) { mutableStateOf(game.record) }
    var notes by remember(game.id, game.notes) { mutableStateOf(game.notes) }
    var editing by remember { mutableStateOf(false) }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                StatusCapsule(text = game.modeLabel.uppercase())
                Text(
                    Cfb27Madden27GamedayPlayEngine.displayFullTitleForId(game.title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Surface(
                shape = CircleShape,
                color = if (editing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        if (editing) {
                            onSave(game.copy(teamName = teamName, seasonLabel = season, record = record, notes = notes))
                        }
                        editing = !editing
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        if (editing) Icons.Default.Check else Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (editing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        if (editing) "Save" else "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (editing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(teamName.ifBlank { "Set Team" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(season.ifBlank { "Season 1" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        record.ifBlank { "0-0" },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            if (notes.isNotBlank() && !editing) {
                Spacer(Modifier.height(4.dp))
                Text(notes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AnimatedVisibility(visible = editing) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModernTextField(value = teamName, onValueChange = { teamName = it }, label = "School / Team", modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = season, onValueChange = { season = it }, label = "Season / Week", modifier = Modifier.weight(1f))
                    ModernTextField(value = record, onValueChange = { record = it }, label = "Record", modifier = Modifier.weight(1f))
                }
                ModernTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Recruiting, Roster & Playbook Notes",
                    singleLine = false,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Ps5ShelfGameCard(
    game: PlayStationGameEntry,
    onUpdate: (PlayStationGameEntry) -> Unit,
    onDelete: () -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var badgeDraft by remember(game.id, game.modeOrStatBadge) { mutableStateOf(game.modeOrStatBadge) }
    var noteDraft by remember(game.id, game.currentObjectiveNote) { mutableStateOf(game.currentObjectiveNote) }

    val emoji = when (game.genreGroup) {
        "SPORTS" -> "🏟️"
        "JURASSIC_SIM" -> "🦖"
        else -> "🎮"
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$emoji ${game.title}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = game.modeOrStatBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Surface(
                shape = CircleShape,
                color = when {
                    game.platinumEarned || game.playStatus.contains("Platinum") -> Gold500
                    game.playStatus == "Now Playing" -> Forest800
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        val nextSt = PlayStationHubLibraryEngine.nextStatus(game.playStatus)
                        onUpdate(game.copy(playStatus = nextSt, platinumEarned = nextSt.contains("Platinum")))
                    },
            ) {
                Text(
                    text = game.playStatus,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = when {
                        game.platinumEarned || game.playStatus.contains("Platinum") -> Color(0xFF14221B)
                        game.playStatus == "Now Playing" -> Color.White
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }

        LinearProgressIndicator(
            progress = { (game.completionPct / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
            color = if (game.platinumEarned || game.completionPct >= 100) Gold500 else Color(0xFF1F7A4C),
        )

        if (game.currentObjectiveNote.isNotBlank() && !editing) {
            Text(
                text = game.currentObjectiveNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onUpdate(game.copy(completionPct = (game.completionPct - 5).coerceAtLeast(0))) },
                ) { Text("-5%") }
                Text(
                    text = " ${game.completionPct}% ",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                OutlinedButton(
                    onClick = { onUpdate(game.copy(completionPct = (game.completionPct + 5).coerceAtMost(100))) },
                ) { Text("+5%") }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = game.platinumEarned,
                    onClick = {
                        val nextPlat = !game.platinumEarned
                        onUpdate(
                            game.copy(
                                platinumEarned = nextPlat,
                                playStatus = if (nextPlat) "Platinum 🏆" else "Completed",
                                completionPct = if (nextPlat) 100 else game.completionPct,
                            )
                        )
                    },
                    label = { Text("🏆 Plat") },
                )
                IconButton(
                    onClick = {
                        if (editing) {
                            onUpdate(game.copy(modeOrStatBadge = badgeDraft.trim(), currentObjectiveNote = noteDraft.trim()))
                        }
                        editing = !editing
                    },
                ) {
                    Icon(if (editing) Icons.Default.Check else Icons.Default.Edit, contentDescription = "Edit game")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove game")
                }
            }
        }

        AnimatedVisibility(visible = editing) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(
                    value = badgeDraft,
                    onValueChange = { badgeDraft = it },
                    label = "Mode / Park Stars / Record Badge",
                    modifier = Modifier.fillMaxWidth(),
                )
                ModernTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = "Current Mission / Park / Franchise Objective",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PlayStationH2hAndClockLabCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawJson = state.settings[PlayStationH2hAndClockLabEngine.SETTINGS_KEY]
    val seriesList = remember(rawJson) { PlayStationH2hAndClockLabEngine.parseSeries(rawJson) }

    var newRival by remember { mutableStateOf("") }
    var newGameTag by remember { mutableStateOf("CFB 27") }
    var newRule by remember { mutableStateOf("") }

    // 2-Minute Kneel-Down & Timeout Burn Calculator
    var secondsLeft by remember { mutableIntStateOf(115) }
    var oppTimeouts by remember { mutableIntStateOf(1) }
    var playClock by remember { mutableIntStateOf(40) }
    var currentDown by remember { mutableIntStateOf(1) }

    fun saveSeries(next: List<PlayStationH2hRivalrySeries>) {
        viewModel.saveSetting(
            PlayStationH2hAndClockLabEngine.SETTINGS_KEY,
            PlayStationH2hAndClockLabEngine.encodeSeries(next),
        )
    }

    val clockEval = remember(secondsLeft, oppTimeouts, playClock, currentDown) {
        PlayStationH2hAndClockLabEngine.evaluateVictoryKneelClock(
            secondsRemaining = secondsLeft,
            opponentTimeouts = oppTimeouts,
            playClockSeconds = playClock,
            currentDown = currentDown,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        BentoCard {
            Text(
                text = "2-Minute Victory Kneel-Down & Timeout Burn Calculator",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Exact CFB 27 & Madden 27 end-of-game clock math so you know the exact second Victory Formation ends the game.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Clock ", fontWeight = FontWeight.Bold)
                    IconButton(onClick = { secondsLeft = (secondsLeft - 10).coerceAtLeast(5) }) {
                        Icon(Icons.Default.Remove, contentDescription = null)
                    }
                    Text(
                        text = String.format("%d:%02d", secondsLeft / 60, secondsLeft % 60),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    IconButton(onClick = { secondsLeft = (secondsLeft + 10).coerceAtMost(300) }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Opp TOs: ", fontWeight = FontWeight.Bold)
                    (0..3).forEach { to ->
                        FilterChip(
                            selected = oppTimeouts == to,
                            onClick = { oppTimeouts = to },
                            label = { Text("$to") },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(1 to "1st Down", 2 to "2nd Down", 3 to "3rd Down").forEach { (d, lbl) ->
                    FilterChip(
                        selected = currentDown == d,
                        onClick = { currentDown = d },
                        label = { Text(lbl) },
                    )
                }
                FilterChip(
                    selected = playClock == 40,
                    onClick = { playClock = if (playClock == 40) 25 else 40 },
                    label = { Text("${playClock}s Play Clock") },
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(clockEval.verdictHeadline, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold)
                    Text(clockEval.detailLine, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        BentoCard {
            Text(
                text = "Couch & Online H2H Rivalry Series (Chase, Danny & Ranked)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )

            seriesList.forEach { s ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${s.gameTitle} · ${s.rivalName}", fontWeight = FontWeight.ExtraBold)
                                if (s.houseHandicapRule.isNotBlank()) {
                                    Text(s.houseHandicapRule, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = "${s.chadWins} – ${s.rivalWins}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    saveSeries(seriesList.map { if (it.id == s.id) it.copy(chadWins = it.chadWins + 1) else it })
                                },
                            ) { Text("+1 Chad W") }
                            OutlinedButton(
                                onClick = {
                                    saveSeries(seriesList.map { if (it.id == s.id) it.copy(rivalWins = it.rivalWins + 1) else it })
                                },
                            ) { Text("+1 Rival W") }
                            IconButton(onClick = { saveSeries(seriesList.filterNot { it.id == s.id }) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete series")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("CFB 27", "Madden 27", "MLB The Show 26", "NBA 2K", "EA NHL").forEach { g ->
                    FilterChip(
                        selected = newGameTag == g,
                        onClick = { newGameTag = g },
                        label = { Text(g) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModernTextField(
                    value = newRival,
                    onValueChange = { newRival = it },
                    label = "Opponent / Series Name",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = newRule,
                    onValueChange = { newRule = it },
                    label = "Quarter / House Rule",
                    modifier = Modifier.weight(1f),
                )
            }
            Button(
                onClick = {
                    if (newRival.isNotBlank()) {
                        val added = PlayStationH2hRivalrySeries(
                            id = "h2h-${UUID.randomUUID().toString().take(6)}",
                            rivalName = newRival.trim(),
                            gameTitle = newGameTag,
                            houseHandicapRule = newRule.trim(),
                        )
                        saveSeries(listOf(added) + seriesList)
                        newRival = ""
                        newRule = ""
                    }
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" Start New Rivalry Series")
            }
        }
    }
}

@Composable
private fun PlayStationTrophyVaultOnlyCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawJson = state.settings[DowntimeTrophyAndWatchlistEngine.SETTINGS_KEY]
    val trophyState = remember(rawJson) { DowntimeTrophyAndWatchlistEngine.parseState(rawJson) }

    var gameTagDraft by remember { mutableStateOf("CFB 27") }
    var seasonDraft by remember { mutableStateOf("") }
    var trophyDraft by remember { mutableStateOf("") }
    var recordDraft by remember { mutableStateOf("") }

    fun persist(next: com.geist.commandcenter.data.DowntimeTrophyAndWatchState) {
        viewModel.saveSetting(
            DowntimeTrophyAndWatchlistEngine.SETTINGS_KEY,
            DowntimeTrophyAndWatchlistEngine.encodeState(next),
        )
    }

    BentoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Gold500)
            Column {
                Text("PlayStation Championship & Platinum Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text("National Titles, Super Bowls, World Series & PS5 Platinum Trophies", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        trophyState.trophies.forEach { t ->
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
                        Text("🏆 ${t.gameTag} · ${t.seasonYear}: ${t.trophyOrBowlTitle}", fontWeight = FontWeight.ExtraBold)
                        if (t.finalRecordOrScore.isNotBlank() || t.mvpOrNote.isNotBlank()) {
                            Text(
                                listOf(t.finalRecordOrScore, t.mvpOrNote).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(onClick = { persist(trophyState.copy(trophies = trophyState.trophies.filterNot { it.id == t.id })) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete trophy")
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("CFB 27", "Madden 27", "MLB The Show 26", "Spider-Man", "Star Wars Jedi", "Hogwarts Legacy", "Jurassic World").forEach { g ->
                FilterChip(
                    selected = gameTagDraft == g,
                    onClick = { gameTagDraft = g },
                    label = { Text(g) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ModernTextField(value = seasonDraft, onValueChange = { seasonDraft = it }, label = "Year / Playthrough", modifier = Modifier.weight(0.9f))
            ModernTextField(value = trophyDraft, onValueChange = { trophyDraft = it }, label = "Championship / Platinum", modifier = Modifier.weight(1.4f))
            ModernTextField(value = recordDraft, onValueChange = { recordDraft = it }, label = "Record / %", modifier = Modifier.weight(0.8f))
        }
        Button(
            onClick = {
                if (trophyDraft.isNotBlank()) {
                    persist(DowntimeTrophyAndWatchlistEngine.addTrophy(trophyState, gameTagDraft, seasonDraft.ifBlank { "PS5" }, trophyDraft, recordDraft, ""))
                    seasonDraft = ""
                    trophyDraft = ""
                    recordDraft = ""
                }
            },
        ) {
            Text("+ Enshrine Trophy / Platinum")
        }
    }
}
