package com.geist.commandcenter.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.data.DowntimeGameEntity
import com.geist.commandcenter.data.PhillyTeamEntity
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("OFF-DUTY RECHARGE · GAMING & PHILLY SPORTS", style = MaterialTheme.typography.labelMedium, color = Gold500, fontWeight = FontWeight.SemiBold)
                Text("Downtime Locker", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "College Football 26 dynasty, Madden 26 franchise, and live Phillies / Eagles / Sixers / Flyers scoreboard.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Dynasty & Franchise Cards
        item { Text("Dynasty & Franchise Log", style = MaterialTheme.typography.titleMedium) }
        state.downtimeGames.forEach { game ->
            item(key = game.id) {
                GameLogCard(game = game, onSave = { viewModel.updateDowntimeGame(it) })
            }
        }

        // Philly Sports Scratchpad + Live Auto-Sync Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Philly Sports Scoreboard", style = MaterialTheme.typography.titleMedium)
                    Text(
                        syncState.statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.refreshPhillyScoresLive(silent = false) },
                    enabled = !syncState.syncing,
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (syncState.syncing) "Syncing..." else "Sync Live")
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
    var saved by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(game.modeLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = Gold500, fontWeight = FontWeight.Bold)
                    Text(game.title, style = MaterialTheme.typography.titleMedium)
                }
                Button(
                    onClick = {
                        onSave(game.copy(teamName = teamName, seasonLabel = season, record = record, notes = notes))
                        saved = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(if (saved) Icons.Default.Check else Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (saved) "Saved" else "Save")
                }
            }
            OutlinedTextField(value = teamName, onValueChange = { teamName = it; saved = false }, label = { Text("School / Team") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = season, onValueChange = { season = it; saved = false }, label = { Text("Season / Week") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = record, onValueChange = { record = it; saved = false }, label = { Text("Record") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it; saved = false }, label = { Text("Recruiting, Roster & Playbook Notes") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PhillyTeamCard(team: PhillyTeamEntity, onSave: (PhillyTeamEntity) -> Unit) {
    var record by remember(team.id, team.record) { mutableStateOf(team.record) }
    var lastScore by remember(team.id, team.lastScore) { mutableStateOf(team.lastScore) }
    var nextGame by remember(team.id, team.nextGame) { mutableStateOf(team.nextGame) }
    var notes by remember(team.id, team.notes) { mutableStateOf(team.notes) }
    var saved by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(teamAccentColor(team.id)))
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(team.league, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(team.name, style = MaterialTheme.typography.titleMedium)
                    }
                    Button(
                        onClick = {
                            onSave(team.copy(record = record, lastScore = lastScore, nextGame = nextGame, notes = notes))
                            saved = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(if (saved) Icons.Default.Check else Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (saved) "Saved" else "Save")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = record, onValueChange = { record = it; saved = false }, label = { Text("Record") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lastScore, onValueChange = { lastScore = it; saved = false }, label = { Text("Live / Last Score") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = nextGame, onValueChange = { nextGame = it; saved = false }, label = { Text("Next Game") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it; saved = false }, label = { Text("Personal Scratchpad (Never Overwritten by Live Sync)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("QUICK DRAWER", style = MaterialTheme.typography.labelSmall, color = Gold500, fontWeight = FontWeight.Bold)
                Text("Downtime Locker", style = MaterialTheme.typography.titleLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (mode == "philly") {
                    OutlinedButton(
                        onClick = { viewModel.refreshPhillyScoresLive(silent = false) },
                        enabled = !syncState.syncing,
                    ) {
                        Text(if (syncState.syncing) "..." else "Sync")
                    }
                }
                Button(
                    onClick = onOpenFullLocker,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) { Text("Full View") }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == "games", onClick = { mode = "games" }, label = { Text("CFB 26 / Madden 26") })
            FilterChip(selected = mode == "philly", onClick = { mode = "philly" }, label = { Text("Philly Sports") })
        }

        if (mode == "games" && game != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.downtimeGames.forEach { g ->
                    FilterChip(
                        selected = g.id == game.id,
                        onClick = { selectedGameId = g.id },
                        label = { Text(if (g.id == "cfb26") "CFB 26" else "Madden 26") },
                    )
                }
            }
            GameLogCard(game = game, onSave = { viewModel.updateDowntimeGame(it) })
        } else if (mode == "philly" && team != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.phillyTeams.forEach { t ->
                    FilterChip(
                        selected = t.id == team.id,
                        onClick = { selectedTeamId = t.id },
                        label = { Text(t.name) },
                    )
                }
            }
            PhillyTeamCard(team = team, onSave = { viewModel.updatePhillyTeam(it) })
        }
        Spacer(Modifier.height(16.dp))
    }
}
