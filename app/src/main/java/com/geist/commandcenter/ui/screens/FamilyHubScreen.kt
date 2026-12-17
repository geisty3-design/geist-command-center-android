package com.geist.commandcenter.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private data class LaneSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val defaultTag: String,
)

private val FamilyLanes = listOf(
    LaneSpec("alyssa", "Alyssa & Shared Family", "Shared plans, date nights & home rhythm", Color(0xFF1B3B2B), "Shared Plan"),
    LaneSpec("aubree", "Aubree", "Star Scout advancement, softball & marching band", Color(0xFFC89432), "Star Scout"),
    LaneSpec("chase", "Chase", "Scout rank advancement, baseball & football", Color(0xFF0F766E), "Scout Rank"),
    LaneSpec("donna", "Mom (Donna)", "Household support tasks & errands", Color(0xFFC2410C), "Errands"),
    LaneSpec("danny", "Danny (South Carolina)", "Brother catch-up reminders & call notes", Color(0xFF0369A1), "Catch-Up"),
    LaneSpec("football", "Youth Football & BICYFL", "Coaching notes & BICYFL scorekeeping schedule", Color(0xFF475569), "BICYFL Scorekeeping"),
)

@Composable
fun FamilyHubScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()
    val syncedGeistKeys = remember(hubState.unifiedEvents) {
        hubState.unifiedEvents.mapNotNull { it.geistSyncKey.takeIf(String::isNotBlank) }.toSet()
    }
    var laneFilter by remember { mutableStateOf("all") }
    var showAddDialog by remember { mutableStateOf(false) }

    val dannyLast = state.settings["dannyLastContact"] ?: LocalDate.now().toString()
    val dannyCadence = state.settings["dannyCadenceDays"]?.toIntOrNull() ?: 7
    var dannyNotes by remember(state.settings["dannyNotes"]) {
        mutableStateOf(state.settings["dannyNotes"] ?: "")
    }
    val daysSinceDanny = runCatching {
        ChronoUnit.DAYS.between(LocalDate.parse(dannyLast), LocalDate.now()).toInt()
    }.getOrDefault(0)

    val visibleLanes = if (laneFilter == "all") FamilyLanes else FamilyLanes.filter { it.id == laneFilter }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("HOME BASE · SCOUTING · YOUTH SPORTS", style = MaterialTheme.typography.labelMedium, color = Gold500, fontWeight = FontWeight.SemiBold)
                    Text("Family & Support Hub", style = MaterialTheme.typography.headlineMedium)
                }
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        // Danny Catch-Up Reminder Card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (daysSinceDanny >= dannyCadence) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, if (daysSinceDanny >= dannyCadence) Gold500 else MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = Color(0xFF0369A1))
                        Column {
                            Text(
                                "Brother Danny (SC): ${if (daysSinceDanny == 0) "Caught up today" else "${daysSinceDanny}d since last call"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                if (daysSinceDanny >= dannyCadence) "Good time to give him a ring or text." else "Next check-in target in ${(dannyCadence - daysSinceDanny).coerceAtLeast(0)}d.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.logDannyCatchUp(dannyNotes) },
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) { Text("Log Call") }
                }
            }
        }

        // Lane Filter Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(
                    selected = laneFilter == "all",
                    onClick = { laneFilter = "all" },
                    label = { Text("All (${state.familyItems.count { !it.completed }})") },
                )
                FamilyLanes.forEach { lane ->
                    val openCount = state.familyItems.count { it.lane == lane.id && !it.completed }
                    FilterChip(
                        selected = laneFilter == lane.id,
                        onClick = { laneFilter = lane.id },
                        label = { Text("${lane.title.substringBefore(" ")} ($openCount)") },
                    )
                }
            }
        }

        // Color-Coded Lane Cards
        visibleLanes.forEach { lane ->
            item(key = lane.id) {
                val laneItems = state.familyItems.filter { it.lane == lane.id }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .background(lane.accent)
                        )
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lane.title, style = MaterialTheme.typography.titleMedium)
                                    Text(lane.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(99.dp)) {
                                    Text(
                                        "${laneItems.count { !it.completed }} active",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }

                            if (lane.id == "danny") {
                                OutlinedTextField(
                                    value = dannyNotes,
                                    onValueChange = {
                                        dannyNotes = it
                                        viewModel.saveSetting("dannyNotes", it)
                                    },
                                    label = { Text("Catch-up talking points") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            laneItems.forEach { item ->
                                val isOnGCal = "family:${item.id}" in syncedGeistKeys
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleFamilyItem(item) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Checkbox(checked = item.completed, onCheckedChange = { viewModel.toggleFamilyItem(item) })
                                        Column(modifier = Modifier.weight(1f).padding(top = 4.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (item.subtag.isNotBlank()) {
                                                    Surface(color = lane.accent.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                                        Text(
                                                            item.subtag,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }
                                                }
                                                if (item.dueDateIso.isNotBlank()) {
                                                    Text(
                                                        item.dueDateIso,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                if (isOnGCal) {
                                                    Surface(color = Forest800, shape = RoundedCornerShape(99.dp)) {
                                                        Text(
                                                            "On GCal",
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White,
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                textDecoration = if (item.completed) TextDecoration.LineThrough else null,
                                            )
                                            if (item.notes.isNotBlank()) {
                                                Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (item.dueDateIso.isNotBlank()) {
                                            IconButton(onClick = { viewModel.syncFamilyItemToGoogleCalendar(context, item, openFallback = true) }) {
                                                Icon(
                                                    Icons.Default.CalendarMonth,
                                                    contentDescription = "Add to Google Calendar",
                                                    tint = if (isOnGCal) Forest800 else Gold500,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteFamilyItem(item.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete item", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var addLane by remember { mutableStateOf(if (laneFilter == "all") "alyssa" else laneFilter) }
        var addTitle by remember { mutableStateOf("") }
        var addTag by remember { mutableStateOf(FamilyLanes.first { it.id == addLane }.defaultTag) }
        var addDate by remember { mutableStateOf("") }
        var addNotes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add to Family & Sports Hub") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        FamilyLanes.forEach { l ->
                            FilterChip(
                                selected = addLane == l.id,
                                onClick = {
                                    addLane = l.id
                                    addTag = l.defaultTag
                                },
                                label = { Text(l.title.substringBefore(" ")) },
                            )
                        }
                    }
                    OutlinedTextField(value = addTitle, onValueChange = { addTitle = it }, label = { Text("Task / Schedule / Note") }, singleLine = true)
                    OutlinedTextField(value = addTag, onValueChange = { addTag = it }, label = { Text("Category Tag") }, singleLine = true)
                    OutlinedTextField(value = addDate, onValueChange = { addDate = it }, label = { Text("Date (YYYY-MM-DD, optional)") }, singleLine = true)
                    OutlinedTextField(value = addNotes, onValueChange = { addNotes = it }, label = { Text("Notes (optional)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addFamilyItem(addLane, addTitle, addTag, addDate, addNotes)
                    showAddDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
        )
    }
}
