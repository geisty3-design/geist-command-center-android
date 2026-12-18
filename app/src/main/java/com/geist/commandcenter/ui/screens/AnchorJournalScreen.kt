package com.geist.commandcenter.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.JournalMath
import com.geist.commandcenter.data.JournalPrompts
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ExpressiveScreenHeader(
                    eyebrow = "Daily Grounding",
                    title = "Anchor Journal",
                    subtitle = "Five morning prompts to set intention; five evening prompts to close the day clean.",
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatBentoPill(
                        modifier = Modifier.weight(1f),
                        label = "STREAK",
                        value = "${streaks.currentStreak}d",
                        highlight = true,
                    )
                    StatBentoPill(
                        modifier = Modifier.weight(1f),
                        label = "BEST",
                        value = "${streaks.bestStreak}d",
                    )
                    StatBentoPill(
                        modifier = Modifier.weight(1f),
                        label = "ENTRIES",
                        value = "${state.journalEntries.size}",
                    )
                }
            }
        }

        // Zen Reflection Bento Card
        item {
            BentoCard {
                SegmentedPillRow(
                    options = listOf(
                        "morning" to "☀ Morning Anchor",
                        "evening" to "☾ Evening Reflection",
                    ),
                    selected = mode,
                    onSelect = { mode = it },
                )

                // Capsule Date Stepper
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { selectedDate = selectedDate.minusDays(1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                        }
                        Text(
                            selectedDate.format(journalDateFmt),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Today",
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { selectedDate = LocalDate.now() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(onClick = { selectedDate = selectedDate.plusDays(1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                            }
                        }
                    }
                }

                // Exact 5 Prompts with Circular Number Badges
                val values = listOf(p1, p2, p3, p4, p5)
                val setters: List<(String) -> Unit> = listOf(
                    { p1 = it; savedConfirm = false },
                    { p2 = it; savedConfirm = false },
                    { p3 = it; savedConfirm = false },
                    { p4 = it; savedConfirm = false },
                    { p5 = it; savedConfirm = false },
                )
                prompts.forEachIndexed { idx, promptText ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(24.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            Text(
                                text = promptText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        ModernTextField(
                            value = values[idx],
                            onValueChange = setters[idx],
                            label = "Reflection",
                            placeholder = "Write freely...",
                            singleLine = false,
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (savedConfirm) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            Text(
                                "Saved offline to Room SQLite",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                ExpressivePrimaryButton(
                    text = if (mode == "morning") "Save Morning Anchor" else "Save Evening Reflection",
                    icon = Icons.Default.Save,
                    onClick = {
                        viewModel.saveJournalEntry(dateIso, mode, p1, p2, p3, p4, p5)
                        savedConfirm = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Past Reflections Bento Archive
        item {
            BentoCard {
                Text("Past Reflections", style = MaterialTheme.typography.titleLarge)

                ModernTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search journal entries",
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )

                SegmentedPillRow(
                    options = listOf("all" to "All", "morning" to "Morning", "evening" to "Evening"),
                    selected = archiveFilter,
                    onSelect = { archiveFilter = it },
                )

                if (filteredArchive.isEmpty()) {
                    Text(
                        "No matching reflections yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    filteredArchive.forEach { entry ->
                        val preview = listOf(entry.prompt1, entry.prompt2, entry.prompt3).firstOrNull { it.isNotBlank() } ?: "(Empty)"
                        val isCurrent = entry.entryDateIso == dateIso && entry.mode == mode
                        TonalListTile(
                            containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            onClick = {
                                runCatching { LocalDate.parse(entry.entryDateIso) }.getOrNull()?.let { selectedDate = it }
                                mode = entry.mode
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            entry.entryDateIso,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        StatusCapsule(
                                            text = entry.mode.replaceFirstChar { it.uppercase() },
                                        )
                                    }
                                    Text(
                                        preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteJournalEntry(entry.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete entry", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBentoPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (highlight) {
                Icon(
                    Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = Gold500,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    value,
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
