package com.geist.commandcenter.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.data.DowntimeGameEntity
import com.geist.commandcenter.data.PhillyTeamEntity
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500

private fun teamAccentColor(id: String): Color = when (id) {
    "phillies" -> Color(0xFFB91C1C)
    "eagles" -> Forest800
    "sixers" -> Color(0xFF1D4ED8)
    "flyers" -> Color(0xFFEA580C)
    else -> Gold500
}

@Composable
fun DowntimeLockerScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val syncState by viewModel.phillySyncState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            ExpressiveScreenHeader(
                eyebrow = "Off-Duty Recharge",
                title = "Downtime Locker",
                subtitle = "College Football 27 dynasty, Madden 27 franchise, live Gameday Play Hub & Philly Sports.",
            )
        }

        // Dynasty & Franchise Bento Cards (CFB 27 & Madden 27)
        state.downtimeGames.forEach { game ->
            item(key = game.id) {
                GameLogCard(game = game, onSave = { viewModel.updateDowntimeGame(it) })
            }
        }

        // v6.5.1: CFB 27 & Madden 27 Interactive Gameday Play Hub (Live Match Logger, Money Plays, 4th-Down/2-PT Chart & Sliders)
        item {
            Cfb27AndMadden27GamedayPlayCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // v5.3.0 / v6.5.1: CFB 27 Recruiting Class & Madden 27 Draft / Cap Board
        item {
            DynastyRecruitingAndDraftBoardCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // v5.9.0 (Wave 7): CFB 26 & Madden 26 Trophy Case + Philly Watchlist with Early-Clinic Bedtime Alert
        item {
            DowntimeTrophyAndWatchlistCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // v6.5.0 (Season 2 Wave 3): Late-Night Philly Game vs. Tomorrow Leave-By Sleep Guard
        item {
            LatePhillyGameSleepGuardCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // Philly Sports Scoreboard Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Philly Scoreboard", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        syncState.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !syncState.syncing) {
                            viewModel.refreshPhillyScoresLive(silent = false)
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            if (syncState.syncing) "Syncing..." else "Live Sync",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        state.phillyTeams.forEach { team ->
            item(key = team.id) {
                PhillyTeamCard(team = team, onSave = { viewModel.updatePhillyTeam(it) })
            }
        }
    }
}

@Composable
private fun GameLogCard(game: DowntimeGameEntity, onSave: (DowntimeGameEntity) -> Unit) {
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
                    com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.displayFullTitleForId(game.title),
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

        // Clean Expressive Summary Tile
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
private fun PhillyTeamCard(team: PhillyTeamEntity, onSave: (PhillyTeamEntity) -> Unit) {
    var record by remember(team.id, team.record) { mutableStateOf(team.record) }
    var lastScore by remember(team.id, team.lastScore) { mutableStateOf(team.lastScore) }
    var nextGame by remember(team.id, team.nextGame) { mutableStateOf(team.nextGame) }
    var notes by remember(team.id, team.notes) { mutableStateOf(team.notes) }
    var editing by remember { mutableStateOf(false) }
    val accent = teamAccentColor(team.id)

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Column {
                    Text(team.league, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(team.name, style = MaterialTheme.typography.titleLarge)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusCapsule(
                    text = record.ifBlank { "—" },
                    containerColor = accent.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = CircleShape,
                    color = if (editing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (editing) {
                                onSave(team.copy(record = record, lastScore = lastScore, nextGame = nextGame, notes = notes))
                            }
                            editing = !editing
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (editing) Icons.Default.Check else Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (editing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            if (editing) "Save" else "Notes",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (editing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        TonalListTile {
            Text(
                lastScore.ifBlank { "Awaiting live score" },
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
            )
            if (nextGame.isNotBlank()) {
                Text(
                    "Next: $nextGame",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (notes.isNotBlank() && !editing) {
                Spacer(Modifier.height(4.dp))
                Text(notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AnimatedVisibility(visible = editing) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = record, onValueChange = { record = it }, label = "Record", modifier = Modifier.weight(1f))
                    ModernTextField(value = lastScore, onValueChange = { lastScore = it }, label = "Live / Last Score", modifier = Modifier.weight(1f))
                }
                ModernTextField(value = nextGame, onValueChange = { nextGame = it }, label = "Next Game", modifier = Modifier.fillMaxWidth())
                ModernTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = "Personal Scratchpad (Never Overwritten by Live Sync)",
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun DowntimeQuickSheetContent(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onOpenFullLocker: () -> Unit,
) {
    val syncState by viewModel.phillySyncState.collectAsStateWithLifecycle()
    var mode by remember { mutableStateOf("games") }
    var selectedGameId by remember { mutableStateOf("cfb26") }
    var selectedTeamId by remember { mutableStateOf("phillies") }

    val game = state.downtimeGames.find { it.id == selectedGameId } ?: state.downtimeGames.firstOrNull()
    val team = state.phillyTeams.find { it.id == selectedTeamId } ?: state.phillyTeams.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                StatusCapsule(text = "QUICK DRAWER")
                Spacer(Modifier.height(4.dp))
                Text("Downtime Locker", style = MaterialTheme.typography.titleLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mode == "philly") {
                    Button(
                        onClick = { viewModel.refreshPhillyScoresLive(silent = false) },
                        enabled = !syncState.syncing,
                        shape = CircleShape,
                    ) {
                        Text(if (syncState.syncing) "..." else "Sync")
                    }
                }
                ExpressivePrimaryButton(
                    text = "Full Locker",
                    onClick = onOpenFullLocker,
                )
            }
        }

        SegmentedPillRow(
            options = listOf("games" to "CFB 27 / Madden 27", "philly" to "Philly Sports"),
            selected = mode,
            onSelect = { mode = it },
        )

        if (mode == "games" && game != null) {
            SegmentedPillRow(
                options = state.downtimeGames.map { g -> g.id to (if (g.id == "cfb26") "CFB 27" else "Madden 27") },
                selected = game.id,
                onSelect = { selectedGameId = it },
            )
            GameLogCard(game = game, onSave = { viewModel.updateDowntimeGame(it) })
        } else if (mode == "philly" && team != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                state.phillyTeams.forEach { t ->
                    val picked = t.id == team.id
                    Surface(
                        shape = CircleShape,
                        color = if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { selectedTeamId = t.id },
                    ) {
                        Text(
                            t.name,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (picked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            PhillyTeamCard(team = team, onSave = { viewModel.updatePhillyTeam(it) })
        }
        Spacer(Modifier.height(18.dp))
    }
}
