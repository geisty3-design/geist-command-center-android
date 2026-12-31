package com.geist.commandcenter.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.JournalMath
import com.geist.commandcenter.data.JournalPrompts
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import androidx.compose.material.icons.filled.Mic
import androidx.compose.ui.graphics.Color
import com.geist.commandcenter.R
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.SwipeActionTile
import com.geist.commandcenter.ui.components.ThirtyDayAnchorHeatmapCard
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Gold500
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val journalDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnchorJournalScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val view = LocalView.current
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showVoiceJournalSheet by remember { mutableStateOf(false) }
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
            val ctx = LocalContext.current
            val biometricOn = state.settings["vaultBiometricEnabled"] == "true"
            val canBiometric = remember(ctx) { PixelVaultAuthenticator.canUseDeviceBiometricOrLock(ctx) }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PhotographicHeroCard(
                    photoRes = R.drawable.photo_campfire_lake,
                    minHeight = 204.dp,
                    scrimTopAlpha = 0.22f,
                    scrimMidAlpha = 0.54f,
                    scrimBottomAlpha = 0.89f,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FrostedGlassPill(
                            text = "ANCHOR · ${streaks.currentStreak}D STREAK",
                        )
                        if (canBiometric) {
                            Surface(
                                shape = CircleShape,
                                color = if (biometricOn) Gold500 else Color.Black.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                        viewModel.saveSetting("vaultBiometricEnabled", (!biometricOn).toString())
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Fingerprint,
                                        contentDescription = "Pixel Biometric Lock",
                                        tint = if (biometricOn) Color(0xFF0F241A) else Gold400,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = if (biometricOn) "Vault On" else "Lock Vault",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (biometricOn) Color(0xFF0F241A) else Color.White,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Anchor Journal",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )

                    // Wave 4.4: 1-Tap Hands-Free Voice-to-Journal ("Drive-Home Audio Anchor")
                    Surface(
                        shape = CircleShape,
                        color = Gold500,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                showVoiceJournalSheet = true
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = null,
                                tint = Color(0xFF0F241A),
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Hands-Free Audio Anchor (${if (mode == "morning") "Morning" else "Evening"})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF0F241A),
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }

                ThirtyDayAnchorHeatmapCard(
                    entries = state.journalEntries,
                    currentStreak = streaks.currentStreak,
                    bestStreak = streaks.bestStreak,
                )

                WeeklyJournalRollupCard(state = state)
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
                    onSelect = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        mode = it
                    },
                )

                // Tappable Capsule Date Stepper -> Opens Material 3 Calendar Picker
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
                        IconButton(onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            selectedDate = selectedDate.minusDays(1)
                        }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                        }
                        Text(
                            text = selectedDate.format(journalDateFmt),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    showDatePicker = true
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedDate != LocalDate.now()) {
                                Text(
                                    text = "Today",
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            selectedDate = LocalDate.now()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            IconButton(onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                selectedDate = selectedDate.plusDays(1)
                            }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                            }
                        }
                    }
                }

                if (existing != null || savedConfirm) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (savedConfirm) "Saved to local vault & synced" else "Entry logged for this session",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                val values = listOf(p1, p2, p3, p4, p5)
                val setters: List<(String) -> Unit> = listOf(
                    { p1 = it },
                    { p2 = it },
                    { p3 = it },
                    { p4 = it },
                    { p5 = it },
                )

                prompts.forEachIndexed { idx, promptText ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${idx + 1}. $promptText",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ModernTextField(
                            value = values[idx],
                            onValueChange = setters[idx],
                            label = "Reflection ${idx + 1}",
                            singleLine = false,
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                val ctx = LocalContext.current
                ExpressivePrimaryButton(
                    text = if (mode == "morning") "Save Morning Anchor" else "Save Evening Reflection",
                    icon = Icons.Default.Save,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        viewModel.saveJournalEntry(dateIso, mode, p1, p2, p3, p4, p5)
                        savedConfirm = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        viewModel.saveJournalEntry(dateIso, mode, p1, p2, p3, p4, p5)
                        savedConfirm = true
                        crossPostAnchorToPixelJournal(
                            context = ctx,
                            dateIso = dateIso,
                            mode = mode,
                            p1 = p1,
                            p2 = p2,
                            p3 = p3,
                            p4 = p4,
                            p5 = p5,
                        )
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "📓 Save & Send to Pixel Journal",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        // Wave 9 (v3.4.0): Two-Way Dreambeans by Google Labs & Pixel Journal Bridge
        item {
            DreambeansAndPixelJournalBridgeCard(
                state = state,
                viewModel = viewModel,
                activeDateIso = dateIso,
                activeMode = mode,
                p1 = p1,
                p2 = p2,
                p3 = p3,
                p4 = p4,
                p5 = p5,
                onFillPromptSlot = { slot, text ->
                    fun appendSlot(cur: String): String =
                        if (cur.isBlank()) text else if (cur.contains(text)) cur else "$cur\n\n$text"
                    when (slot) {
                        1 -> p1 = appendSlot(p1)
                        2 -> p2 = appendSlot(p2)
                        3 -> p3 = appendSlot(p3)
                        4 -> p4 = appendSlot(p4)
                        else -> p5 = appendSlot(p5)
                    }
                },
            )
        }

        // Wave 10.2: "Drive-Home Brain Dump" Smart Router (1 Voice Memo -> 4 Modules)
        item {
            DriveHomeBrainDumpRouterCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // Wave 10.7: Clinic-Floor & Trail Step Log + 60s Merit Badge Fitness Benchmark Timer
        item {
            NextDayOfficeBedtimePlannerCard(
                state = state,
                viewModel = viewModel,
            )
        }

        item {
            WeeklyWinsAndGratitudeTimeCapsuleCard(
                state = state,
                viewModel = viewModel,
            )
        }

        item {
            MasterCommandSearchAndVaultCapsuleCard(
                state = state,
            )
        }

        item {
            ClinicTrailStepAndFitnessTimerCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // Past Reflections Collapsible Bento Archive with Swipe-to-Delete + Undo
        item {
            CollapsibleBentoCard(
                title = "Past Reflections",
                subtitle = "Search archive · swipe left on any entry to remove",
                icon = Icons.Default.LocalFireDepartment,
                badgeText = "${state.journalEntries.size} saved",
                initiallyExpanded = false,
            ) {
                ModernTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search reflections",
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
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        filteredArchive.forEach { entry ->
                            val preview = listOf(entry.prompt1, entry.prompt2, entry.prompt3).firstOrNull { it.isNotBlank() } ?: "(Empty)"
                            val isCurrent = entry.entryDateIso == dateIso && entry.mode == mode
                            SwipeActionTile(
                                itemKey = entry.id,
                                onDelete = { viewModel.deleteJournalEntryWithUndo(entry) },
                            ) {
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
                                        Text(
                                            formatFriendlyDateLabel(entry.entryDateIso),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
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
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Select", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showVoiceJournalSheet) {
        VoiceToJournalModalSheet(
            initialMode = mode,
            existingAnswers = listOf(p1, p2, p3, p4, p5),
            onFinishSave = { answers ->
                p1 = answers.getOrElse(0) { p1 }
                p2 = answers.getOrElse(1) { p2 }
                p3 = answers.getOrElse(2) { p3 }
                p4 = answers.getOrElse(3) { p4 }
                p5 = answers.getOrElse(4) { p5 }
                viewModel.saveJournalEntry(dateIso, mode, p1, p2, p3, p4, p5)
                savedConfirm = true
            },
            onDismiss = { showVoiceJournalSheet = false },
        )
    }
}
