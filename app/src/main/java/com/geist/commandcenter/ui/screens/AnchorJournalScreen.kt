package com.geist.commandcenter.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.JournalMath
import com.geist.commandcenter.data.JournalPrompts
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val journalDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

@Composable
fun AnchorJournalScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var mode by remember { mutableStateOf("morning") }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var p3 by remember { mutableStateOf("") }
    var p4 by remember { mutableStateOf("") }
    var p5 by remember { mutableStateOf("") }
    var savedConfirm by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var archiveFilter by remember { mutableStateOf("all") }

    val dateIso = selectedDate.toString()
    val existing = state.journalEntries.find { it.entryDateIso == dateIso && it.mode == mode }

    LaunchedEffect(dateIso, mode, existing?.updatedAt) {
        if (existing != null) {
            p1 = existing.prompt1
            p2 = existing.prompt2
            p3 = existing.prompt3
            p4 = existing.prompt4
            p5 = existing.prompt5
        } else {
            p1 = ""
            p2 = ""
            p3 = ""
            p4 = ""
            p5 = ""
        }
        savedConfirm = false
    }

    val streaks = remember(state.journalEntries) {
        JournalMath.computeStreaks(state.journalEntries.map { it.entryDateIso })
    }
    val prompts = if (mode == "morning") JournalPrompts.morning else JournalPrompts.evening

    val filteredArchive = state.journalEntries.filter { entry ->
        if (archiveFilter != "all" && entry.mode != archiveFilter) return@filter false
        if (searchQuery.isBlank()) return@filter true
        val blob = listOf(entry.entryDateIso, entry.mode, entry.prompt1, entry.prompt2, entry.prompt3, entry.prompt4, entry.prompt5).joinToString(" ")
        blob.contains(searchQuery, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header & Streak Metrics
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DISTRACTION-FREE DAILY REFLECTION", style = MaterialTheme.typography.labelMedium, color = Gold500, fontWeight = FontWeight.SemiBold)
                Text("Morning & Evening Anchor", style = MaterialTheme.typography.headlineMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Gold500, modifier = Modifier.size(18.dp))
                            Column {
                                Text("STREAK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${streaks.currentStreak}d", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("BEST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${streaks.bestStreak}d", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("ENTRIES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${state.journalEntries.size}", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Distraction-Free Reflection Editor
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Morning / Evening Toggle
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = mode == "morning",
                            onClick = { mode = "morning" },
                            leadingIcon = { Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Morning Anchor") },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = mode == "evening",
                            onClick = { mode = "evening" },
                            leadingIcon = { Icon(Icons.Default.NightsStay, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Evening Reflection") },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Date Stepper
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { selectedDate = selectedDate.minusDays(1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                        }
                        Text(selectedDate.format(journalDateFmt), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { selectedDate = LocalDate.now() }) { Text("Today") }
                            IconButton(onClick = { selectedDate = selectedDate.plusDays(1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                            }
                        }
                    }

                    // Exact 5 Prompts
                    val values = listOf(p1, p2, p3, p4, p5)
                    val setters: List<(String) -> Unit> = listOf(
                        { p1 = it; savedConfirm = false },
                        { p2 = it; savedConfirm = false },
                        { p3 = it; savedConfirm = false },
                        { p4 = it; savedConfirm = false },
                        { p5 = it; savedConfirm = false },
                    )
                    prompts.forEachIndexed { idx, promptText ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${idx + 1}. $promptText",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            OutlinedTextField(
                                value = values[idx],
                                onValueChange = setters[idx],
                                placeholder = { Text("Write freely...") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (savedConfirm) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Forest800, modifier = Modifier.size(16.dp))
                            Text("Saved offline to SQLite", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.saveJournalEntry(dateIso, mode, p1, p2, p3, p4, p5)
                            savedConfirm = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (mode == "morning") "Save Morning Anchor" else "Save Evening Reflection")
                    }
                }
            }
        }

        // Searchable Past Reflections
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Past Reflections", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search reflections...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "All", "morning" to "Morning", "evening" to "Evening").forEach { (k, l) ->
                            FilterChip(selected = archiveFilter == k, onClick = { archiveFilter = k }, label = { Text(l) })
                        }
                    }

                    if (filteredArchive.isEmpty()) {
                        Text("No matching reflections yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        filteredArchive.forEach { entry ->
                            val preview = listOf(entry.prompt1, entry.prompt2, entry.prompt3).firstOrNull { it.isNotBlank() } ?: "(Empty)"
                            Surface(
                                modifier = Modifier.clickable {
                                    runCatching { LocalDate.parse(entry.entryDateIso) }.getOrNull()?.let { selectedDate = it }
                                    mode = entry.mode
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = if (entry.entryDateIso == dateIso && entry.mode == mode) BorderStroke(1.5.dp, Gold500) else null,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${entry.entryDateIso} · ${entry.mode.replaceFirstChar { it.uppercase() }}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteJournalEntry(entry.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete entry", modifier = Modifier.size(16.dp))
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
