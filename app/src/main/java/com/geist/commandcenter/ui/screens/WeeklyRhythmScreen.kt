package com.geist.commandcenter.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.JournalMath
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.network.GoogleDeviceBridge
import com.geist.commandcenter.ui.BookingResult
import com.geist.commandcenter.ui.GeistTab
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold100
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import com.geist.commandcenter.ui.theme.Gold700
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

private val displayDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d")

private data class DayAgendaRow(
    val sortKey: String,
    val timeText: String,
    val kindLabel: String,
    val title: String,
    val subtitle: String,
    val sourcePill: String,
    val accentColor: Color,
    val isSyncedToGCal: Boolean = false,
    val onSyncToGCal: (() -> Unit)? = null,
)

@Composable
fun WeeklyRhythmScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onNavigateTab: (GeistTab) -> Unit = {},
    onOpenGoogleHub: () -> Unit = {},
) {
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()

    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    var weekMonday by remember { mutableStateOf(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) }
    var selectedDate by remember { mutableStateOf(today) }

    // 1-tap runtime Calendar permission launcher right on the Command Center home screen
    var hasCalPerm by remember(hubState.pixelCalendars.size) {
        mutableStateOf(GoogleDeviceBridge.hasCalendarReadPermission(context))
    }
    val calendarConnectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCalPerm = grants[Manifest.permission.READ_CALENDAR] == true || GoogleDeviceBridge.hasCalendarReadPermission(context)
        viewModel.refreshAllGoogleServices(context, silent = false)
        if (GoogleDeviceBridge.hasCalendarWritePermission(context) && state.settings["autoSyncToGoogleCalendar"] != "false") {
            viewModel.pushAllSchedulesToPixelCalendar(context, null)
        }
    }

    val autoSyncOn = state.settings["autoSyncToGoogleCalendar"] != "false"

    // Deduplication & live Google Calendar maps
    val syncedGeistKeys = remember(hubState.unifiedEvents) {
        hubState.unifiedEvents.mapNotNull { it.geistSyncKey.takeIf(String::isNotBlank) }.toSet()
    }
    val externalGoogleByDate = remember(hubState.unifiedEvents) {
        hubState.unifiedEvents.filter { it.geistSyncKey.isBlank() }.groupBy { it.dateIso }
    }

    // Booking form state
    var scoutName by remember { mutableStateOf("") }
    var selectedBadgeId by remember { mutableStateOf("first-aid") }
    var badgeMenuOpen by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf("Virtual") }
    var startTime by remember { mutableStateOf("18:30") }
    var endTime by remember { mutableStateOf("19:30") }
    var locationOrLink by remember { mutableStateOf("") }
    var sessionNotes by remember { mutableStateOf("") }
    var bookingResult by remember { mutableStateOf<BookingResult?>(null) }

    // Council event state
    val frontierMode = state.settings["frontierFilterMode"] ?: "dim"
    var expandCollapsed by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    // Merit Badge tracker state
    var badgeQuery by remember { mutableStateOf("") }
    var badgeFilter by remember { mutableStateOf("all") }
    var activeBadgeId by remember { mutableStateOf("first-aid") }
    var newScoutName by remember { mutableStateOf("") }
    var newScoutTroop by remember { mutableStateOf("Troop 595") }
    var newScoutNotes by remember { mutableStateOf("") }

    val weekDays = remember(weekMonday) { (0..6).map { weekMonday.plusDays(it.toLong()) } }
    val selectedRule = WeeklyGuardrails.ruleFor(selectedDate.dayOfWeek)
    val todayRule = WeeklyGuardrails.ruleFor(today.dayOfWeek)
    val badgeMap = remember(state.meritBadges) { state.meritBadges.associateBy { it.id } }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    // Unified Agenda builder for any date (Today Briefing + Selected Day Live Schedule)
    fun buildUnifiedAgendaForDate(dateIso: String): List<DayAgendaRow> {
        val rows = mutableListOf<DayAgendaRow>()

        // 1. Real external Google Calendar events from all linked accounts
        externalGoogleByDate[dateIso].orEmpty().forEach { ev ->
            val sortTime = if (ev.allDay) "00:00" else runCatching {
                java.time.Instant.ofEpochMilli(ev.startMillis)
                    .atZone(ZoneId.systemDefault())
                    .toLocalTime()
                    .format(DateTimeFormatter.ofPattern("HH:mm"))
            }.getOrDefault("08:00")
            val timeRange = when {
                ev.allDay -> "All day"
                ev.endTimeLabel.isNotBlank() -> "${ev.timeLabel}–${ev.endTimeLabel}"
                else -> ev.timeLabel
            }
            val acctShort = ev.accountEmail.substringBefore("@")
            rows += DayAgendaRow(
                sortKey = "$sortTime|0|${ev.title}",
                timeText = timeRange,
                kindLabel = "Google Calendar",
                title = ev.title,
                subtitle = ev.location,
                sourcePill = "${ev.calendarName} · $acctShort",
                accentColor = Color(0xFF0284C7),
                isSyncedToGCal = true,
            )
        }

        // 2. Dermatology Partners Clinic Shifts
        state.shifts.filter { it.dateIso == dateIso }.forEach { sh ->
            val cName = clinicMap[sh.clinicId]?.name ?: sh.clinicId
            val synced = "shift:${sh.id}" in syncedGeistKeys
            rows += DayAgendaRow(
                sortKey = "${sh.startTime}|1|$cName",
                timeText = "${CommuteMath.formatTime12h(sh.startTime)}–${CommuteMath.formatTime12h(sh.endTime)}",
                kindLabel = "Clinic Shift",
                title = "Derm Partners — $cName",
                subtitle = "Leave 19508 by ${CommuteMath.formatTime12h(sh.leaveBy)} (${sh.roundTripMiles} mi RT)",
                sourcePill = if (synced) "On GCal" else "Tap +GCal",
                accentColor = Forest800,
                isSyncedToGCal = synced,
                onSyncToGCal = { viewModel.syncShiftToGoogleCalendar(context, sh, openFallback = true) },
            )
        }

        // 3. Merit Badge Counseling Sessions
        state.mbSessions.filter { it.dateIso == dateIso }.forEach { sess ->
            val bName = badgeMap[sess.badgeId]?.name ?: sess.badgeId
            val synced = "mb:${sess.id}" in syncedGeistKeys
            rows += DayAgendaRow(
                sortKey = "${sess.startTime}|2|$bName",
                timeText = "${CommuteMath.formatTime12h(sess.startTime)}–${CommuteMath.formatTime12h(sess.endTime)}",
                kindLabel = "Merit Badge",
                title = "$bName — ${sess.scoutName} (${sess.format})",
                subtitle = listOf(sess.locationOrLink, sess.notes).filter { it.isNotBlank() }.joinToString(" · "),
                sourcePill = if (synced) "On GCal" else "Tap +GCal",
                accentColor = Gold500,
                isSyncedToGCal = synced,
                onSyncToGCal = { viewModel.syncMbSessionToGoogleCalendar(context, sess, openFallback = true) },
            )
        }

        // 4. Hawk Mountain / Frontier District Council Events
        state.councilEvents.filter { it.dateIso == dateIso }.forEach { ev ->
            val synced = "council:${ev.id}" in syncedGeistKeys
            rows += DayAgendaRow(
                sortKey = "${ev.time.ifBlank { "19:00" }}|3|${ev.title}",
                timeText = CommuteMath.formatTime12h(ev.time.ifBlank { "19:00" }),
                kindLabel = "${ev.district} District",
                title = ev.title,
                subtitle = listOf(ev.roleTag, ev.location).filter { it.isNotBlank() }.joinToString(" · "),
                sourcePill = if (synced) "On GCal" else "Tap +GCal",
                accentColor = Gold700,
                isSyncedToGCal = synced,
                onSyncToGCal = { viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) },
            )
        }

        // 5. Dated Family & Support Hub items
        state.familyItems.filter { !it.completed && it.dueDateIso == dateIso }.forEach { fi ->
            val synced = "family:${fi.id}" in syncedGeistKeys
            rows += DayAgendaRow(
                sortKey = "09:00|4|${fi.title}",
                timeText = "Due",
                kindLabel = "Family (${fi.lane.replaceFirstChar { it.uppercase() }})",
                title = fi.title,
                subtitle = fi.subtag,
                sourcePill = if (synced) "On GCal" else "Tap +GCal",
                accentColor = Color(0xFF0F766E),
                isSyncedToGCal = synced,
                onSyncToGCal = { viewModel.syncFamilyItemToGoogleCalendar(context, fi, openFallback = true) },
            )
        }

        return rows.sortedBy { it.sortKey }
    }

    val todayAgenda = remember(
        todayIso,
        hubState.unifiedEvents,
        state.shifts,
        state.mbSessions,
        state.councilEvents,
        state.familyItems,
    ) { buildUnifiedAgendaForDate(todayIso) }

    val selectedDayAgenda = remember(
        selectedDate,
        hubState.unifiedEvents,
        state.shifts,
        state.mbSessions,
        state.councilEvents,
        state.familyItems,
    ) { buildUnifiedAgendaForDate(selectedDate.toString()) }

    // Detect real Google Calendar overlap with proposed Merit Badge booking time on selectedDate
    val overlappingGoogleEvents = remember(selectedDate, startTime, endTime, externalGoogleByDate) {
        val reqStart = runCatching { LocalTime.parse(startTime) }.getOrNull()
        val reqEnd = runCatching { LocalTime.parse(endTime) }.getOrNull()
        if (reqStart == null || reqEnd == null) {
            emptyList()
        } else {
            externalGoogleByDate[selectedDate.toString()].orEmpty().filter { ev ->
                if (ev.allDay) return@filter false
                val evS = runCatching {
                    java.time.Instant.ofEpochMilli(ev.startMillis).atZone(ZoneId.systemDefault()).toLocalTime()
                }.getOrNull() ?: return@filter false
                val evE = runCatching {
                    java.time.Instant.ofEpochMilli(ev.endMillis).atZone(ZoneId.systemDefault()).toLocalTime()
                }.getOrNull() ?: evS.plusHours(1)
                evS < reqEnd && evE > reqStart
            }
        }
    }

    // Cross-module Command Center HQ metrics
    val nextShift = remember(state.shifts, todayIso) {
        state.shifts.filter { it.dateIso >= todayIso }.minByOrNull { "${it.dateIso}|${it.startTime}" }
    }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val activeVehicle = state.vehicles.find { it.id == activeVehicleId } ?: state.vehicles.firstOrNull()
    val oilMilesLeft = activeVehicle?.let { it.oilIntervalMiles - (it.odometer - it.lastOilOdometer).coerceAtLeast(0) } ?: 0

    val openFamilyCount = state.familyItems.count { !it.completed }
    val dannyLast = state.settings["dannyLastContact"] ?: todayIso
    val dannyCadence = state.settings["dannyCadenceDays"]?.toIntOrNull() ?: 7
    val daysSinceDanny = runCatching { ChronoUnit.DAYS.between(LocalDate.parse(dannyLast), today).toInt() }.getOrDefault(0)

    val streaks = remember(state.journalEntries) {
        JournalMath.computeStreaks(state.journalEntries.map { it.entryDateIso })
    }
    val morningDone = state.journalEntries.any { it.entryDateIso == todayIso && it.mode == "morning" }
    val eveningDone = state.journalEntries.any { it.entryDateIso == todayIso && it.mode == "evening" }

    val frontierEvents = state.councilEvents.filter { it.district.contains("Frontier", ignoreCase = true) }
    val otherEvents = state.councilEvents.filterNot { it.district.contains("Frontier", ignoreCase = true) }

    val filteredBadges = state.meritBadges.filter { b ->
        val matchesQ = badgeQuery.isBlank() ||
            b.name.contains(badgeQuery, ignoreCase = true) ||
            b.category.contains(badgeQuery, ignoreCase = true)
        if (!matchesQ) return@filter false
        when (badgeFilter) {
            "eagle" -> b.isEagle
            "elective" -> !b.isEagle
            "active" -> state.scoutProgress.any { it.badgeId == b.id }
            else -> true
        }
    }
    val activeBadge = badgeMap[activeBadgeId] ?: state.meritBadges.firstOrNull()
    val activeBadgeScouts = state.scoutProgress.filter { it.badgeId == activeBadge?.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // =====================================================================
        // 1. UNIFIED COMMAND CENTER HQ — TODAY'S LIVE BRIEFING & GOOGLE SYNC
        // =====================================================================
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Forest800),
                border = BorderStroke(1.dp, Gold500),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "COMMAND CENTER HQ · ${today.format(displayDateFmt).uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Gold400,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = todayRule.label,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.refreshAllGoogleServices(context, silent = false) },
                                enabled = !hubState.syncing,
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Google Calendars", tint = Gold400)
                            }
                            OutlinedButton(
                                onClick = onOpenGoogleHub,
                                border = BorderStroke(1.dp, Gold400),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (state.googleAccounts.isEmpty()) "Link Google" else "${state.googleAccounts.size} Google",
                                    color = Gold400,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }

                    // 1-Tap Connect Banner if Calendar Permission not yet granted
                    if (!hasCalPerm && hubState.unifiedEvents.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Gold500,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    calendarConnectLauncher.launch(
                                        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                    )
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Connect Your Pixel Google Calendars (1 Tap)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF14221B),
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Shows what's actually on all your Google Calendars & auto-adds Merit Badges and Clinic Shifts.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF14221B),
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Color(0xFF14221B))
                            }
                        }
                    } else {
                        // Connected Google Sync Controls Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = if (autoSyncOn) Gold500 else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.clickable {
                                    viewModel.saveSetting("autoSyncToGoogleCalendar", if (autoSyncOn) "false" else "true")
                                },
                            ) {
                                Text(
                                    text = if (autoSyncOn) "✓ Auto-Add to GCal: ON" else "Auto-Add to GCal: OFF",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (autoSyncOn) Color(0xFF14221B) else Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.clickable {
                                    if (GoogleDeviceBridge.hasCalendarWritePermission(context)) {
                                        viewModel.pushAllSchedulesToPixelCalendar(context, null)
                                    } else {
                                        calendarConnectLauncher.launch(
                                            arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                        )
                                    }
                                },
                            ) {
                                Text(
                                    text = "Sync All to GCal",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold400,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = "${hubState.unifiedEvents.size} GCal events loaded",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E6DC),
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

                    // Today's Unified Schedule (Real Google Calendar + Shifts + Merit Badges + Frontier)
                    Text(
                        text = "TODAY'S LIVE SCHEDULE (${todayAgenda.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.Bold,
                    )
                    if (todayAgenda.isEmpty()) {
                        Text(
                            text = "Clear schedule today — ${todayRule.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5E6DC),
                        )
                    } else {
                        todayAgenda.take(5).forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.10f),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = item.timeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = Gold400,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "· ${item.kindLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFD5E6DC),
                                            )
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (item.subtitle.isNotBlank()) {
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFD5E6DC),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (item.isSyncedToGCal) Color(0xFF065F46) else Gold500,
                                        modifier = if (item.onSyncToGCal != null) Modifier.clickable { item.onSyncToGCal.invoke() } else Modifier,
                                    ) {
                                        Text(
                                            text = item.sourcePill,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.isSyncedToGCal) Color.White else Color(0xFF14221B),
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        if (todayAgenda.size > 5) {
                            Text(
                                text = "+${todayAgenda.size - 5} more items on today's calendar below",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold400,
                            )
                        }
                    }

                    // 4 Cross-Module Command Center Jump Cards
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        // Tile 1: Next Derm Partners Shift & Kia Soul
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateTab(GeistTab.CLINIC) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.11f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                                    Text("CLINIC & KIA", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.Bold)
                                }
                                val nextClinicName = nextShift?.let { clinicMap[it.clinicId]?.name ?: it.clinicId }
                                Text(
                                    text = if (nextShift != null) "$nextClinicName (${nextShift.dateIso.takeLast(5)})" else "${state.clinics.size} Clinics Ready",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (nextShift != null) "Leave ${CommuteMath.formatTime12h(nextShift.leaveBy)} · Oil ${oilMilesLeft}mi" else "Oil: $oilMilesLeft mi left",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD5E6DC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        // Tile 2: Family Hub, Google Tasks & Danny (SC)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateTab(GeistTab.FAMILY) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.11f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                                    Text("FAMILY & TASKS", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.Bold)
                                }
                                val gTaskNote = if (hubState.googleTasks.isNotEmpty()) " + ${hubState.googleTasks.size} GTasks" else ""
                                Text(
                                    text = "$openFamilyCount Open$gTaskNote",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (daysSinceDanny >= dannyCadence) "Danny (SC): Due (${daysSinceDanny}d)" else "Danny: ${daysSinceDanny}d ago",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (daysSinceDanny >= dannyCadence) Gold400 else Color(0xFFD5E6DC),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        // Tile 3: Morning & Evening Anchor Journal
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onNavigateTab(GeistTab.JOURNAL) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.11f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Book, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                                    Text("ANCHOR JOURNAL", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "${streaks.currentStreak}d Streak",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "AM ${if (morningDone) "✓" else "○"} · PM ${if (eveningDone) "✓" else "○"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD5E6DC),
                                )
                            }
                        }

                        // Tile 4: Gmail Priority Digest / Google Workspace Hub
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenGoogleHub() },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.11f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                                    Text("GOOGLE HUB", style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = if (hubState.gmailMessages.isNotEmpty()) "${hubState.gmailMessages.size} Priority Emails" else "${hubState.pixelCalendars.size} Pixel Calendars",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = hubState.gmailMessages.firstOrNull()?.subject ?: "Calendar · Drive · Tasks · Gmail",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD5E6DC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 2. PROTECTED WEEKLY RHYTHM + REAL GOOGLE CALENDAR MERGED VIEW
        // =====================================================================
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Protected Weekly Rhythm & Calendar", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Merges real Google Calendar events + Merit Badges + Clinic Shifts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { weekMonday = weekMonday.minusWeeks(1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous week")
                            }
                            TextButton(onClick = {
                                weekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                selectedDate = today
                                bookingResult = null
                            }) { Text("Today") }
                            IconButton(onClick = { weekMonday = weekMonday.plusWeeks(1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next week")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        weekDays.forEach { day ->
                            val dayIso = day.toString()
                            val rule = WeeklyGuardrails.ruleFor(day.dayOfWeek)
                            val isSelected = day == selectedDate
                            val gCalExt = externalGoogleByDate[dayIso].orEmpty()
                            val daySessions = state.mbSessions.filter { it.dateIso == dayIso }
                            val dayShifts = state.shifts.filter { it.dateIso == dayIso }
                            val dayEvents = state.councilEvents.filter { it.dateIso == dayIso }

                            val firstPreview = when {
                                dayShifts.isNotEmpty() -> "Shift: ${clinicMap[dayShifts.first().clinicId]?.name ?: dayShifts.first().clinicId}"
                                daySessions.isNotEmpty() -> "MB: ${daySessions.first().scoutName}"
                                gCalExt.isNotEmpty() -> gCalExt.first().title
                                dayEvents.isNotEmpty() -> dayEvents.first().title
                                else -> ""
                            }

                            Surface(
                                modifier = Modifier
                                    .width(108.dp)
                                    .clickable {
                                        selectedDate = day
                                        bookingResult = null
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (rule.allowed) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Gold500 else MaterialTheme.colorScheme.outline,
                                ),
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
                                        Text(
                                            text = day.dayOfWeek.name.take(3),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = day.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (day == today) Gold500 else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(
                                            imageVector = if (rule.allowed) Icons.Default.CheckCircle else Icons.Default.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                            tint = if (rule.allowed) Forest800 else Gold700,
                                        )
                                        Text(
                                            text = rule.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (rule.allowed) MaterialTheme.colorScheme.primary else Gold600OrPrimary(),
                                        )
                                    }

                                    val pills = buildList {
                                        if (gCalExt.isNotEmpty()) add("${gCalExt.size} GCal")
                                        if (dayShifts.isNotEmpty()) add("${dayShifts.size} Shift")
                                        if (daySessions.isNotEmpty()) add("${daySessions.size} MB")
                                        if (dayEvents.isNotEmpty()) add("${dayEvents.size} Ev")
                                    }
                                    if (pills.isNotEmpty()) {
                                        Text(
                                            text = pills.joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Gold500,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (firstPreview.isNotBlank()) {
                                            Text(
                                                text = firstPreview,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = if (rule.allowed) "Open" else "Protected",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected Day Guardrail Banner
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedRule.allowed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = if (selectedRule.allowed) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (selectedRule.allowed) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Column {
                                Text(
                                    text = "${selectedDate.format(displayDateFmt)} — ${selectedRule.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = selectedRule.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }

                    // WHAT'S ACTUALLY IN YOUR CALENDAR ON SELECTED DAY
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "On Your Calendar — ${selectedDate.format(displayDateFmt)} (${selectedDayAgenda.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!hasCalPerm) {
                                    TextButton(onClick = {
                                        calendarConnectLauncher.launch(
                                            arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                        )
                                    }) {
                                        Text("Connect GCal")
                                    }
                                }
                            }
                            if (selectedDayAgenda.isEmpty()) {
                                Text(
                                    text = if (hasCalPerm || hubState.unifiedEvents.isNotEmpty())
                                        "No Google Calendar events, Clinic shifts, or Merit Badges on ${selectedDate.format(displayDateFmt)}."
                                    else
                                        "No local sessions on ${selectedDate.format(displayDateFmt)}. Tap 'Connect GCal' to pull your Google Calendar events.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                selectedDayAgenda.forEach { row ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, row.accentColor.copy(alpha = 0.45f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = row.timeText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = row.accentColor,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = "· ${row.kindLabel}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(row.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                if (row.subtitle.isNotBlank()) {
                                                    Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = if (row.isSyncedToGCal) row.accentColor.copy(alpha = 0.14f) else Gold500,
                                                modifier = if (row.onSyncToGCal != null) Modifier.clickable { row.onSyncToGCal.invoke() } else Modifier,
                                            ) {
                                                Text(
                                                    text = row.sourcePill,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (row.isSyncedToGCal) row.accentColor else Color(0xFF14221B),
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Booking Form
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Book Merit Badge Session", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (autoSyncOn) "Auto-adds to Google Calendar" else "Local only",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (autoSyncOn) Forest800 else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (selectedRule.allowed && overlappingGoogleEvents.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, Gold500),
                        ) {
                            Text(
                                text = "Heads-up: Overlaps Google Calendar event '${overlappingGoogleEvents.first().title}' (${overlappingGoogleEvents.first().timeLabel}).",
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = scoutName,
                        onValueChange = { scoutName = it },
                        label = { Text("Scout Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Merit Badge Picker Dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { badgeMenuOpen = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "Badge: ${badgeMap[selectedBadgeId]?.name ?: selectedBadgeId}",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        DropdownMenu(
                            expanded = badgeMenuOpen,
                            onDismissRequest = { badgeMenuOpen = false },
                        ) {
                            state.meritBadges.forEach { badge ->
                                DropdownMenuItem(
                                    text = { Text("${badge.name}${if (badge.isEagle) " (Eagle)" else ""}") },
                                    onClick = {
                                        selectedBadgeId = badge.id
                                        badgeMenuOpen = false
                                    },
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Virtual", "In-Person").forEach { opt ->
                            FilterChip(
                                selected = format == opt,
                                onClick = { format = opt },
                                label = { Text(opt) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            label = { Text("Start (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            label = { Text("End (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = locationOrLink,
                        onValueChange = { locationOrLink = it },
                        label = { Text("Location or Zoom Link") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = sessionNotes,
                        onValueChange = { sessionNotes = it },
                        label = { Text("Prerequisite Focus / Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    bookingResult?.let { res ->
                        val (bg, fg, title, msg) = when (res) {
                            is BookingResult.Blocked -> Quad(
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                res.title,
                                res.reason
                            )
                            is BookingResult.Success -> Quad(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                "Session Scheduled",
                                res.message
                            )
                            is BookingResult.Error -> Quad(
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                "Check Details",
                                res.message
                            )
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = bg) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(title, style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.Bold)
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = fg)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val result = viewModel.attemptBookMbSession(
                                dateIso = selectedDate.toString(),
                                startTime = startTime,
                                endTime = endTime,
                                scoutName = scoutName,
                                badgeId = selectedBadgeId,
                                format = format,
                                locationOrLink = locationOrLink,
                                notes = sessionNotes,
                            )
                            bookingResult = result
                            if (result is BookingResult.Success) {
                                scoutName = ""
                                locationOrLink = ""
                                sessionNotes = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (!selectedRule.allowed) {
                            ButtonDefaults.buttonColors(containerColor = Color(0xFFB45309), contentColor = Color.White)
                        } else {
                            ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White)
                        },
                    ) {
                        Icon(
                            imageVector = if (selectedRule.allowed) Icons.Default.Add else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (selectedRule.allowed) {
                                if (autoSyncOn && hasCalPerm) "Schedule & Add to Google Calendar" else "Schedule Merit Badge Session"
                            } else {
                                "Attempt Booking (Locked Day)"
                            }
                        )
                    }

                    // Scheduled Sessions List
                    if (state.mbSessions.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Scheduled Merit Badge Sessions (${state.mbSessions.size})", style = MaterialTheme.typography.titleSmall)
                        state.mbSessions.forEach { sess ->
                            val isOnGCal = "mb:${sess.id}" in syncedGeistKeys
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "${badgeMap[sess.badgeId]?.name ?: sess.badgeId} · ${sess.format}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                            )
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
                                        Text(
                                            text = "${sess.scoutName} · ${sess.dateIso} at ${CommuteMath.formatTime12h(sess.startTime)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (sess.notes.isNotBlank()) {
                                            Text(sess.notes, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { viewModel.syncMbSessionToGoogleCalendar(context, sess, openFallback = true) }) {
                                            Icon(
                                                Icons.Default.CalendarMonth,
                                                contentDescription = "Add to Google Calendar",
                                                tint = if (isOnGCal) Forest800 else Gold500,
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteMbSession(sess.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete session")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 3. HAWK MOUNTAIN COUNCIL EVENT FILTER (PROMOTING FRONTIER DISTRICT)
        // =====================================================================
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hawk Mountain Council Events", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Promotes Frontier District (Unit Commissioner & Roundtable)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showAddEventDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Event")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("dim" to "Dim Non-Frontier", "collapse" to "Collapse Others", "all" to "Show All").forEach { (mode, label) ->
                            FilterChip(
                                selected = frontierMode == mode,
                                onClick = { viewModel.saveSetting("frontierFilterMode", mode) },
                                label = { Text(label) },
                            )
                        }
                    }

                    Text("ACTIVE FOCUS — FRONTIER DISTRICT (${frontierEvents.size})", style = MaterialTheme.typography.labelSmall, color = Gold500, fontWeight = FontWeight.Bold)
                    frontierEvents.forEach { ev ->
                        val isOnGCal = "council:${ev.id}" in syncedGeistKeys
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, Gold500),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = Gold500, shape = RoundedCornerShape(99.dp)) {
                                            Text("Frontier", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color(0xFF14221B), fontWeight = FontWeight.Bold)
                                        }
                                        if (ev.roleTag.isNotBlank()) {
                                            Surface(color = Forest800, shape = RoundedCornerShape(99.dp)) {
                                                Text(ev.roleTag, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                        if (isOnGCal) {
                                            Surface(color = Color(0xFF065F46), shape = RoundedCornerShape(99.dp)) {
                                                Text("On GCal", modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("${ev.dateIso} · ${CommuteMath.formatTime12h(ev.time)} · ${ev.location}", style = MaterialTheme.typography.bodySmall)
                                    if (ev.notes.isNotBlank()) Text(ev.notes, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) }) {
                                        Icon(Icons.Default.CalendarMonth, contentDescription = "Add to Google Calendar", tint = Forest800, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { viewModel.deleteCouncilEvent(ev.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete event", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (otherEvents.isNotEmpty()) {
                        if (frontierMode == "collapse") {
                            OutlinedButton(
                                onClick = { expandCollapsed = !expandCollapsed },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("${otherEvents.size} outside-Frontier events collapsed (${if (expandCollapsed) "Hide" else "Show"})")
                            }
                            if (expandCollapsed) {
                                otherEvents.forEach { ev ->
                                    Surface(
                                        modifier = Modifier.alpha(0.65f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${ev.district} · ${ev.dateIso}", style = MaterialTheme.typography.labelSmall)
                                                Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            }
                                            IconButton(onClick = { viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) }) {
                                                Icon(Icons.Default.CalendarMonth, contentDescription = "Add to Google Calendar", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Text("OTHER COUNCIL DISTRICTS (${otherEvents.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            otherEvents.forEach { ev ->
                                Surface(
                                    modifier = Modifier.alpha(if (frontierMode == "dim") 0.5f else 1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ev.district} · ${ev.dateIso}", style = MaterialTheme.typography.labelSmall)
                                            Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) }) {
                                                Icon(Icons.Default.CalendarMonth, contentDescription = "Add to Google Calendar", modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(onClick = { viewModel.deleteCouncilEvent(ev.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete event", modifier = Modifier.size(16.dp))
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

        // =====================================================================
        // 4. MY 18 MERIT BADGES & SCOUT PROGRESS
        // =====================================================================
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("My 18 Merit Badges", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = badgeQuery,
                        onValueChange = { badgeQuery = it },
                        placeholder = { Text("Search 18 Merit Badges...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("all" to "All (${state.meritBadges.size})", "eagle" to "Eagle (6)", "elective" to "Elective (12)", "active" to "Active").forEach { (key, lbl) ->
                            FilterChip(
                                selected = badgeFilter == key,
                                onClick = { badgeFilter = key },
                                label = { Text(lbl) },
                            )
                        }
                    }

                    // Horizontal badge selector chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        filteredBadges.forEach { badge ->
                            val isSelected = badge.id == activeBadge?.id
                            val scoutCount = state.scoutProgress.count { it.badgeId == badge.id }
                            Surface(
                                modifier = Modifier.clickable { activeBadgeId = badge.id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) Forest800 else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (isSelected) Gold500 else MaterialTheme.colorScheme.outline),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            badge.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (badge.isEagle) {
                                            Surface(color = if (isSelected) Gold500 else Gold100, shape = RoundedCornerShape(6.dp)) {
                                                Text("Eagle", modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall, color = Color(0xFF14221B))
                                            }
                                        }
                                    }
                                    Text(
                                        "${badge.category} · $scoutCount Scout${if (scoutCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color(0xFFD5E6DC) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Selected Badge Prerequisites & Scout Checklists
                    activeBadge?.let { badge ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(badge.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(badge.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Prerequisites:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                badge.prerequisitesList().forEach { pr ->
                                    Text("• $pr", style = MaterialTheme.typography.bodySmall)
                                }

                                HorizontalDivider()
                                Text("Tracked Scouts (${activeBadgeScouts.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)

                                activeBadgeScouts.forEach { sp ->
                                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface) {
                                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("${sp.scoutName} (${sp.troop})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    TextButton(onClick = {
                                                        val statuses = listOf("Counseling", "Prereqs In Progress", "Blue Card Ready", "Completed")
                                                        val next = statuses[(statuses.indexOf(sp.status) + 1) % statuses.size]
                                                        viewModel.updateScoutStatus(sp, next)
                                                    }) { Text(sp.status) }
                                                    IconButton(onClick = { viewModel.deleteScoutProgress(sp.id) }) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Delete Scout", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                            badge.prerequisitesList().forEach { pr ->
                                                val done = sp.doneList().contains(pr)
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { viewModel.toggleScoutPrereq(sp, pr) },
                                                ) {
                                                    Checkbox(checked = done, onCheckedChange = { viewModel.toggleScoutPrereq(sp, pr) })
                                                    Text(
                                                        pr,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        textDecoration = if (done) TextDecoration.LineThrough else null,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newScoutName,
                                        onValueChange = { newScoutName = it },
                                        label = { Text("Add Scout") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.2f),
                                    )
                                    OutlinedTextField(
                                        value = newScoutTroop,
                                        onValueChange = { newScoutTroop = it },
                                        label = { Text("Troop") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = newScoutNotes,
                                        onValueChange = { newScoutNotes = it },
                                        label = { Text("Notes") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.addScoutProgress(badge.id, newScoutName, newScoutTroop, newScoutNotes)
                                            newScoutName = ""
                                            newScoutNotes = ""
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                    ) { Text("Track") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEventDialog) {
        var evTitle by remember { mutableStateOf("") }
        var evDate by remember { mutableStateOf(today.toString()) }
        var evTime by remember { mutableStateOf("19:00") }
        var evLoc by remember { mutableStateOf("") }
        var evDistrict by remember { mutableStateOf("Frontier") }
        var evRole by remember { mutableStateOf("Unit Commissioner") }

        AlertDialog(
            onDismissRequest = { showAddEventDialog = false },
            title = { Text("Add Council / District Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = evTitle, onValueChange = { evTitle = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = evDate, onValueChange = { evDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = evTime, onValueChange = { evTime = it }, label = { Text("Time (HH:mm)") }, singleLine = true)
                    OutlinedTextField(value = evLoc, onValueChange = { evLoc = it }, label = { Text("Location") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Frontier", "Cacoosing", "Appalachian", "Blue Mountain", "Council-Wide").forEach { d ->
                            FilterChip(selected = evDistrict == d, onClick = { evDistrict = d }, label = { Text(d) })
                        }
                    }
                    OutlinedTextField(value = evRole, onValueChange = { evRole = it }, label = { Text("Role Tag") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.addCouncilEvent(evTitle, evDate, evTime, evLoc, evDistrict, evRole, "")
                    showAddEventDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddEventDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun Gold600OrPrimary(): Color = Gold500

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
