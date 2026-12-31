package com.geist.commandcenter.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.R
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.SwipeActionTile
import com.geist.commandcenter.ui.components.TimePickerPill
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.VisualMeritBadgeMedallion
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import com.geist.commandcenter.ui.theme.Gold700
import java.time.DayOfWeek
import java.time.Instant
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyRhythmScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onNavigateTab: (GeistTab) -> Unit = {},
    onOpenGoogleHub: () -> Unit = {},
    initialSubView: String = "rhythm",
    displayMode: String = "today_only", // today_only | scouting_badges | scouting_frontier
) {
    var subView by remember(initialSubView) { mutableStateOf(initialSubView) }
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()

    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    var weekMonday by remember { mutableStateOf(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) }
    var selectedDate by remember { mutableStateOf(today) }

    var hasCalPerm by remember(hubState.pixelCalendars.size) {
        mutableStateOf(GoogleDeviceBridge.hasCalendarReadPermission(context))
    }
    val calendarConnectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCalPerm = grants[Manifest.permission.READ_CALENDAR] == true || GoogleDeviceBridge.hasCalendarReadPermission(context)
        viewModel.refreshAllGoogleServices(context, silent = false)
    }

    val autoSyncOn = state.settings["autoSyncToGoogleCalendar"] == "true"

    val syncedGeistKeys = remember(hubState.unifiedEvents) {
        hubState.unifiedEvents.mapNotNull { it.geistSyncKey.takeIf(String::isNotBlank) }.toSet()
    }
    val activeLocalKeys = remember(state.shifts, state.mbSessions, state.councilEvents, state.familyItems) {
        buildSet {
            state.shifts.forEach { add("shift:${it.id}") }
            state.mbSessions.forEach { add("mb:${it.id}") }
            state.councilEvents.forEach { add("council:${it.id}") }
            state.familyItems.forEach { add("family:${it.id}") }
        }
    }
    val badgeMap = remember(state.meritBadges) { state.meritBadges.associateBy { it.id } }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    val externalGoogleByDate = remember(
        hubState.unifiedEvents,
        activeLocalKeys,
        state.shifts,
        state.mbSessions,
        state.councilEvents,
        state.familyItems,
        clinicMap,
        badgeMap,
    ) {
        hubState.unifiedEvents
            .filter { ev ->
                if (ev.geistSyncKey.isNotBlank() && ev.geistSyncKey in activeLocalKeys) return@filter false
                val evList = listOf(ev)
                val matchesLocalShift = state.shifts.any { sh ->
                    sh.dateIso == ev.dateIso &&
                        com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = evList,
                            dateIso = sh.dateIso,
                            candidateTitle = "Derm Partners Shift — ${clinicMap[sh.clinicId]?.name ?: sh.clinicId}",
                            clinicName = clinicMap[sh.clinicId]?.name,
                            clinicAddress = clinicMap[sh.clinicId]?.address,
                        )
                }
                if (matchesLocalShift) return@filter false
                val matchesLocalMb = state.mbSessions.any { sess ->
                    sess.dateIso == ev.dateIso &&
                        com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = evList,
                            dateIso = sess.dateIso,
                            candidateTitle = "${badgeMap[sess.badgeId]?.name ?: sess.badgeId} — ${sess.scoutName}",
                            badgeName = badgeMap[sess.badgeId]?.name,
                        )
                }
                if (matchesLocalMb) return@filter false
                val matchesLocalCouncil = state.councilEvents.any { c ->
                    c.dateIso == ev.dateIso &&
                        com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = evList,
                            dateIso = c.dateIso,
                            candidateTitle = c.title,
                        )
                }
                if (matchesLocalCouncil) return@filter false
                val matchesLocalFamily = state.familyItems.any { fi ->
                    !fi.completed && fi.dueDateIso == ev.dateIso &&
                        com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                            existingEvents = evList,
                            dateIso = fi.dueDateIso,
                            candidateTitle = fi.title,
                        )
                }
                !matchesLocalFamily
            }
            .groupBy { it.dateIso }
    }

    // Spring-collapsible Merit Badge Composer (clean Android 18 progressive disclosure)
    var showBookingComposer by remember { mutableStateOf(false) }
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
    var newScoutCompletedDate by remember { mutableStateOf("") }
    var editingCounseledScout by remember { mutableStateOf<com.geist.commandcenter.data.ScoutProgressEntity?>(null) }
    var showCounselorCompletedLedger by remember { mutableStateOf(false) }
    val counselorCompletedDates = remember(state.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]) {
        com.geist.commandcenter.data.CounselorScoutCompletionTracker.parseCompletedDates(
            state.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]
        )
    }

    val weekDays = remember(weekMonday) { (0..6).map { weekMonday.plusDays(it.toLong()) } }
    val selectedRule = WeeklyGuardrails.ruleFor(selectedDate.dayOfWeek)
    val todayRule = WeeklyGuardrails.ruleFor(today.dayOfWeek)

    fun buildUnifiedAgendaForDate(dateIso: String): List<DayAgendaRow> {
        val rows = mutableListOf<DayAgendaRow>()

        externalGoogleByDate[dateIso].orEmpty().forEach { ev ->
            val sortTime = if (ev.allDay) "00:00" else runCatching {
                Instant.ofEpochMilli(ev.startMillis)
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

        val deduct = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        state.shifts.filter { it.dateIso == dateIso }.forEach { sh ->
            val clinic = clinicMap[sh.clinicId]
            val cName = clinic?.name ?: sh.clinicId
            val synced = "shift:${sh.id}" in syncedGeistKeys ||
                com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                    existingEvents = hubState.unifiedEvents,
                    dateIso = sh.dateIso,
                    candidateTitle = "Derm Partners Shift — $cName",
                    syncKey = "shift:${sh.id}",
                    candidateNotes = sh.notes,
                    clinicName = cName,
                    clinicAddress = clinic?.address,
                )
            val isEligible = CommuteMath.isClinicReimbursable(sh.clinicId)
            val reimbMi = CommuteMath.reimbursableMiles(sh.roundTripMiles, deduct, sh.clinicId)
            val payout = CommuteMath.formatUsd(CommuteMath.reimbursementDollars(sh.roundTripMiles, deduct, rate, sh.clinicId))
            val reimbText = if (isEligible) "Reimb $reimbMi mi ($payout)" else "No Reimb ($0.00)"
            rows += DayAgendaRow(
                sortKey = "${sh.startTime}|1|$cName",
                timeText = "${CommuteMath.formatTime12h(sh.startTime)}–${CommuteMath.formatTime12h(sh.endTime)}",
                kindLabel = "Clinic Shift",
                title = "Derm Partners — $cName",
                subtitle = "Leave 19508 by ${CommuteMath.formatTime12h(sh.leaveBy)} · Car ${sh.roundTripMiles}mi · $reimbText",
                sourcePill = if (synced) "On GCal" else "+ GCal",
                accentColor = Color(0xFF059669),
                isSyncedToGCal = synced,
                onSyncToGCal = if (synced) null else ({ viewModel.syncShiftToGoogleCalendar(context, sh, openFallback = true) }),
            )
        }

        state.mbSessions.filter { it.dateIso == dateIso }.forEach { sess ->
            val bName = badgeMap[sess.badgeId]?.name ?: sess.badgeId
            val synced = "mb:${sess.id}" in syncedGeistKeys ||
                com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                    existingEvents = hubState.unifiedEvents,
                    dateIso = sess.dateIso,
                    candidateTitle = "MB Counseling: $bName — ${sess.scoutName} (${sess.format})",
                    syncKey = "mb:${sess.id}",
                    candidateNotes = sess.notes,
                    badgeName = bName,
                )
            rows += DayAgendaRow(
                sortKey = "${sess.startTime}|2|$bName",
                timeText = "${CommuteMath.formatTime12h(sess.startTime)}–${CommuteMath.formatTime12h(sess.endTime)}",
                kindLabel = "Merit Badge",
                title = "$bName — ${sess.scoutName} (${sess.format})",
                subtitle = listOf(sess.locationOrLink, sess.notes).filter { it.isNotBlank() }.joinToString(" · "),
                sourcePill = if (synced) "On GCal" else "+ GCal",
                accentColor = Gold500,
                isSyncedToGCal = synced,
                onSyncToGCal = if (synced) null else ({ viewModel.syncMbSessionToGoogleCalendar(context, sess, openFallback = true) }),
            )
        }

        state.councilEvents.filter { it.dateIso == dateIso }.forEach { ev ->
            val synced = "council:${ev.id}" in syncedGeistKeys ||
                com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                    existingEvents = hubState.unifiedEvents,
                    dateIso = ev.dateIso,
                    candidateTitle = "[${ev.district}] ${ev.title}",
                    syncKey = "council:${ev.id}",
                    candidateNotes = ev.notes,
                )
            rows += DayAgendaRow(
                sortKey = "${ev.time.ifBlank { "19:00" }}|3|${ev.title}",
                timeText = CommuteMath.formatTime12h(ev.time.ifBlank { "19:00" }),
                kindLabel = "${ev.district} District",
                title = ev.title,
                subtitle = listOf(ev.roleTag, ev.location).filter { it.isNotBlank() }.joinToString(" · "),
                sourcePill = if (synced) "On GCal" else "+ GCal",
                accentColor = Gold700,
                isSyncedToGCal = synced,
                onSyncToGCal = if (synced) null else ({ viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) }),
            )
        }

        state.familyItems.filter { !it.completed && it.dueDateIso == dateIso }.forEach { fi ->
            val synced = "family:${fi.id}" in syncedGeistKeys ||
                com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                    existingEvents = hubState.unifiedEvents,
                    dateIso = fi.dueDateIso,
                    candidateTitle = "[${fi.lane.replaceFirstChar { it.uppercase() }}] ${fi.title}",
                    syncKey = "family:${fi.id}",
                    candidateNotes = fi.notes,
                )
            rows += DayAgendaRow(
                sortKey = "09:00|4|${fi.title}",
                timeText = "Due",
                kindLabel = "Family (${fi.lane.replaceFirstChar { it.uppercase() }})",
                title = fi.title,
                subtitle = fi.subtag,
                sourcePill = if (synced) "On GCal" else "+ GCal",
                accentColor = Color(0xFF0D9488),
                isSyncedToGCal = synced,
                onSyncToGCal = if (synced) null else ({ viewModel.syncFamilyItemToGoogleCalendar(context, fi, openFallback = true) }),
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

    val overlappingGoogleEvents = remember(selectedDate, startTime, endTime, externalGoogleByDate) {
        val reqStart = runCatching { LocalTime.parse(startTime) }.getOrNull()
        val reqEnd = runCatching { LocalTime.parse(endTime) }.getOrNull()
        if (reqStart == null || reqEnd == null) {
            emptyList()
        } else {
            externalGoogleByDate[selectedDate.toString()].orEmpty().filter { ev ->
                if (ev.allDay) return@filter false
                val evS = runCatching {
                    Instant.ofEpochMilli(ev.startMillis).atZone(ZoneId.systemDefault()).toLocalTime()
                }.getOrNull() ?: return@filter false
                val evE = runCatching {
                    Instant.ofEpochMilli(ev.endMillis).atZone(ZoneId.systemDefault()).toLocalTime()
                }.getOrNull() ?: evS.plusHours(1)
                evS < reqEnd && evE > reqStart
            }
        }
    }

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

    val isTodayOnly = displayMode == "today_only"
    val isScoutingBadges = displayMode == "scouting_badges"
    val isScoutingFrontier = displayMode == "scouting_frontier"
    val isWorkDayToday = remember(state.shifts, state.timeEntries, todayIso) {
        com.geist.commandcenter.data.OrganizationSectionEngine.isScheduledToWorkOnDate(
            dateIso = todayIso,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isTodayOnly) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            ) {
                SegmentedPillRow(
                    options = listOf(
                        "rhythm" to "Today & Rhythm",
                        "calendar" to "All Calendars",
                    ),
                    selected = subView,
                    onSelect = { subView = it },
                )
            }

            if (subView == "calendar") {
                UnifiedCalendarScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenGoogleHub = onOpenGoogleHub,
                )
                return@Column
            }
        }

        var showWeekAheadRitualSheet by remember { mutableStateOf(false) }
        var showTodayExtraTools by remember { mutableStateOf(false) }
        var badgesSubView by remember { mutableStateOf("badges") }     // badges | workshops | bluecards
        var frontierSubView by remember { mutableStateOf("units") }    // units | tax_meds
        if (showWeekAheadRitualSheet) {
            WeekAheadReadinessModalSheet(
                state = state,
                viewModel = viewModel,
                onDismiss = { showWeekAheadRitualSheet = false },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
        if (isScoutingBadges) {
            item {
                SegmentedPillRow(
                    options = listOf(
                        "badges" to "Badges & Booking",
                        "workshops" to "Workshops & Guides",
                        "bluecards" to "Blue Cards & YPT",
                    ),
                    selected = badgesSubView,
                    onSelect = { badgesSubView = it },
                )
            }
        }

        if (isScoutingFrontier) {
            item {
                SegmentedPillRow(
                    options = listOf(
                        "units" to "Events & Units",
                        "tax_meds" to "Tax, Meds & Pass",
                    ),
                    selected = frontierSubView,
                    onSelect = { frontierSubView = it },
                )
            }
        }

        // =====================================================================
        // 1. PHOTOGRAPHIC HAWK MOUNTAIN COMMAND CENTER HQ HERO (TODAY ONLY)
        // =====================================================================
        if (isTodayOnly) {
        item {
            PhotographicHeroCard(
                photoRes = R.drawable.photo_hawk_mountain,
                minHeight = 250.dp,
                scrimTopAlpha = 0.28f,
                scrimMidAlpha = 0.62f,
                scrimBottomAlpha = 0.93f,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FrostedGlassPill(
                            text = "BIRDSBORO · ${today.format(displayDateFmt).uppercase()}",
                        )
                        Text(
                            text = todayRule.label,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.44f),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !hubState.syncing) {
                                    viewModel.refreshAllGoogleServices(context, silent = false)
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "Refresh Google Calendars",
                                    tint = Gold400,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Gold500,
                            modifier = Modifier
                                .height(38.dp)
                                .clip(CircleShape)
                                .clickable { onOpenGoogleHub() },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF14221B),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (state.googleAccounts.isEmpty()) "Google" else "${state.googleAccounts.size} Accts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF14221B),
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }

                // 1-Tap Connect Pixel Google Calendars Capsule or Connected Sync Pills
                if (!hasCalPerm && hubState.unifiedEvents.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Gold500,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                calendarConnectLauncher.launch(
                                    arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                )
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Connect Pixel Google Calendars",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF14221B),
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(shape = CircleShape, color = Color(0xFF14221B)) {
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = Gold400,
                                    modifier = Modifier.padding(9.dp).size(17.dp),
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (autoSyncOn) Gold500 else Color.Black.copy(alpha = 0.44f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.saveSetting("autoSyncToGoogleCalendar", if (autoSyncOn) "false" else "true")
                                },
                        ) {
                            Text(
                                text = if (autoSyncOn) "✓ Auto-Push GCal" else "Manual GCal Only",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (autoSyncOn) Color(0xFF14221B) else Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        FrostedGlassPill(
                            text = "Refresh GCal",
                            onClick = {
                                if (GoogleDeviceBridge.hasCalendarReadPermission(context)) {
                                    viewModel.refreshAllGoogleServices(context, silent = false)
                                } else {
                                    calendarConnectLauncher.launch(
                                        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                    )
                                }
                            },
                        )
                        FrostedGlassPill(
                            text = "Clean App Events",
                            accentColor = Gold400,
                            onClick = {
                                if (GoogleDeviceBridge.hasCalendarWritePermission(context)) {
                                    viewModel.purgeAllGeistEventsFromGoogleCalendars(context)
                                } else {
                                    calendarConnectLauncher.launch(
                                        arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                                    )
                                }
                            },
                        )
                        FrostedGlassPill(
                            text = "${hubState.unifiedEvents.size} GCal",
                            accentColor = Color(0xFFD5E6DC),
                        )
                    }
                }

                // Today's Unified Schedule Glass Stream
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TODAY · ${todayAgenda.size} EVENTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold400,
                        fontWeight = FontWeight.Bold,
                    )
                    if (todayAgenda.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Black.copy(alpha = 0.38f),
                        ) {
                            Text(
                                text = "Clear schedule today",
                                modifier = Modifier.fillMaxWidth().padding(13.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5E6DC),
                            )
                        }
                    } else {
                        todayAgenda.take(4).forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.Black.copy(alpha = 0.44f),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(34.dp)
                                                .clip(CircleShape)
                                                .background(item.accentColor),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.timeText} · ${item.kindLabel}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = Gold400,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (item.subtitle.isNotBlank()) {
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFFD5E6DC),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (item.isSyncedToGCal) Color.White.copy(alpha = 0.16f) else Gold500,
                                        modifier = if (item.onSyncToGCal != null) {
                                            Modifier.clip(CircleShape).clickable { item.onSyncToGCal.invoke() }
                                        } else {
                                            Modifier
                                        },
                                    ) {
                                        Text(
                                            text = item.sourcePill,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.isSyncedToGCal) Color.White else Color(0xFF14221B),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2x2 Spatial Bento Quick-Jump Grid (Day-Aware Work vs Off-Day Driving + Dedicated Scouting + Family + Journal)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isWorkDayToday) {
                            val todayShift = state.shifts.firstOrNull { it.dateIso == todayIso }
                            HeroBentoTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Default.Schedule,
                                eyebrow = "WORK",
                                headline = todayShift?.let { clinicMap[it.clinicId]?.name ?: it.clinicId } ?: "On Shift Today",
                                detail = todayShift?.let { "Leave ${CommuteMath.formatTime12h(it.leaveBy)} · Clock & Pay" } ?: "Clock · Shifts · Pay",
                                onClick = { onNavigateTab(GeistTab.WORK) },
                            )
                        } else {
                            HeroBentoTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Default.DirectionsCar,
                                eyebrow = "DRIVING",
                                headline = activeVehicle?.name?.let { if (it.contains("2023")) "2023 Kia Soul" else it } ?: "Kia Cockpit",
                                detail = "Off-Day · Oil $oilMilesLeft mi",
                                onClick = { onNavigateTab(GeistTab.DRIVING) },
                            )
                        }
                        HeroBentoTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.Explore,
                            eyebrow = "SCOUTING",
                            headline = "18 Badges & Kids",
                            detail = "${state.mbSessions.size} Counseling · Aubree & Chase",
                            onClick = { onNavigateTab(GeistTab.SCOUTING) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        HeroBentoTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.Groups,
                            eyebrow = "FAMILY",
                            headline = "$openFamilyCount Open",
                            detail = if (daysSinceDanny >= dannyCadence) "Danny · Call due (${daysSinceDanny}d)" else "Home · Sports · Support",
                            highlightDetail = daysSinceDanny >= dannyCadence,
                            onClick = { onNavigateTab(GeistTab.FAMILY) },
                        )
                        HeroBentoTile(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.Book,
                            eyebrow = "JOURNAL",
                            headline = "${streaks.currentStreak}d Streak",
                            detail = "AM ${if (morningDone) "✓" else "○"} · PM ${if (eveningDone) "✓" else "○"}",
                            onClick = { onNavigateTab(GeistTab.JOURNAL) },
                        )
                    }
                }
            }
        }
        }

        // =====================================================================
        // 2. ANDROID 18 VERTICAL DATE PILL CALENDAR + MERGED DAY AGENDA
        // =====================================================================
        if (isTodayOnly || (isScoutingBadges && badgesSubView == "badges")) {
        item {
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isScoutingBadges) "Merit Badge Guardrail Scheduler" else "Weekly Rhythm",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            "Google Calendar + Merit Badges + Clinic Shifts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { weekMonday = weekMonday.minusWeeks(1) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous week", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "Today",
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        weekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                        selectedDate = today
                                        bookingResult = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(
                                onClick = { weekMonday = weekMonday.plusWeeks(1) },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next week", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Android 18 Vertical Date Capsule Strip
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
                        val isToday = day == today
                        val gCalExt = externalGoogleByDate[dayIso].orEmpty()
                        val daySessions = state.mbSessions.filter { it.dateIso == dayIso }
                        val dayShifts = state.shifts.filter { it.dateIso == dayIso }
                        val dayEvents = state.councilEvents.filter { it.dateIso == dayIso }
                        val totalCount = gCalExt.size + daySessions.size + dayShifts.size + dayEvents.size

                        val pillBg by animateColorAsState(
                            targetValue = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                rule.allowed -> MaterialTheme.colorScheme.surfaceContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f)
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "dayPillBg",
                        )
                        val textFg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

                        Surface(
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .clickable {
                                    selectedDate = day
                                    bookingResult = null
                                },
                            shape = RoundedCornerShape(26.dp),
                            color = pillBg,
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Text(
                                    text = day.dayOfWeek.name.take(3),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) textFg.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )

                                // Circular Date Number Bubble
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                                        isToday -> Gold500
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = day.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = when {
                                                isSelected -> textFg
                                                isToday -> Color(0xFF14221B)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }

                                // Guardrail Icon + Micro Label
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = if (rule.allowed) Icons.Default.CheckCircle else Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp),
                                        tint = when {
                                            isSelected -> textFg
                                            rule.allowed -> MaterialTheme.colorScheme.primary
                                            else -> Gold600Tone()
                                        },
                                    )
                                    Text(
                                        text = if (rule.allowed) "Open" else "Lock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) textFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                // Live Colored Activity Dots
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.height(10.dp),
                                ) {
                                    if (gCalExt.isNotEmpty()) EventDot(if (isSelected) Gold400 else Color(0xFF0284C7))
                                    if (dayShifts.isNotEmpty()) EventDot(if (isSelected) Color.White else Color(0xFF059669))
                                    if (daySessions.isNotEmpty()) EventDot(Gold500)
                                    if (dayEvents.isNotEmpty()) EventDot(Gold700)
                                    if (totalCount == 0) {
                                        Text(
                                            "—",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) textFg.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Selected Day Tonal Guardrail Pill Banner
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (selectedRule.allowed) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (selectedRule.allowed) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            } else {
                                Gold500.copy(alpha = 0.25f)
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (selectedRule.allowed) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (selectedRule.allowed) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedDate.format(displayDateFmt)} · ${selectedRule.label}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selectedRule.allowed) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                            )
                            Text(
                                text = selectedRule.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selectedRule.allowed) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                },
                            )
                        }
                    }
                }

                // Selected Day Live Merged Agenda
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "On Your Calendar · ${selectedDate.format(displayDateFmt)} (${selectedDayAgenda.size})",
                            style = MaterialTheme.typography.titleSmall,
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
                        TonalListTile {
                            Text(
                                text = if (hasCalPerm || hubState.unifiedEvents.isNotEmpty())
                                    "Nothing on your Google Calendar, Clinic schedule, or Merit Badge list for ${selectedDate.format(displayDateFmt)}."
                                else
                                    "No local sessions on ${selectedDate.format(displayDateFmt)}. Tap 'Connect GCal' to pull your Google Calendar events.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        selectedDayAgenda.forEach { row ->
                            TonalListTile {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(36.dp)
                                                .clip(CircleShape)
                                                .background(row.accentColor),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${row.timeText} · ${row.kindLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = row.accentColor,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(row.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                            if (row.subtitle.isNotBlank()) {
                                                Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (row.isSyncedToGCal) row.accentColor.copy(alpha = 0.14f) else Gold500,
                                        modifier = if (row.onSyncToGCal != null) {
                                            Modifier.clip(CircleShape).clickable { row.onSyncToGCal.invoke() }
                                        } else {
                                            Modifier
                                        },
                                    ) {
                                        Text(
                                            text = row.sourcePill,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (row.isSyncedToGCal) row.accentColor else Color(0xFF14221B),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isScoutingBadges) {
                    // Clean Bottom-Sheet Booking Trigger Button
                    ExpressivePrimaryButton(
                        text = if (selectedRule.allowed) "+ New Merit Badge Session" else "Locked · ${selectedRule.shortLabel}",
                        icon = if (selectedRule.allowed) Icons.Default.Add else Icons.Default.Lock,
                        containerColor = if (selectedRule.allowed) MaterialTheme.colorScheme.primary else Color(0xFFB45309),
                        contentColor = if (selectedRule.allowed) MaterialTheme.colorScheme.onPrimary else Color.White,
                        onClick = { showBookingComposer = true },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    bookingResult?.let { res ->
                        val (bg, fg, title, msg) = when (res) {
                            is BookingResult.Blocked -> Quad(
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                res.title,
                                res.reason,
                            )
                            is BookingResult.Success -> Quad(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                "Session Scheduled",
                                res.message,
                            )
                            is BookingResult.Error -> Quad(
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                "Check Details",
                                res.message,
                            )
                        }
                        Surface(shape = RoundedCornerShape(18.dp), color = bg) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(title, style = MaterialTheme.typography.titleSmall, color = fg, fontWeight = FontWeight.Bold)
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = fg)
                            }
                        }
                    }

                    // Scheduled Merit Badge Sessions (Swipe Left to Remove + Undo)
                    if (state.mbSessions.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            "Upcoming Counseling (${state.mbSessions.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        state.mbSessions.forEach { sess ->
                            val isOnGCal = "mb:${sess.id}" in syncedGeistKeys
                            SwipeActionTile(
                                itemKey = sess.id,
                                onDelete = { viewModel.deleteMbSessionWithUndo(sess) },
                            ) {
                                TonalListTile {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = "${badgeMap[sess.badgeId]?.name ?: sess.badgeId} · ${sess.format}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                if (isOnGCal) {
                                                    StatusCapsule(
                                                        text = "On GCal",
                                                        containerColor = Forest800,
                                                        contentColor = Color.White,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${sess.scoutName} · ${formatFriendlyDateLabel(sess.dateIso)} at ${CommuteMath.formatTime12h(sess.startTime)}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (sess.notes.isNotBlank()) {
                                                Text(sess.notes, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        IconButton(onClick = { viewModel.syncMbSessionToGoogleCalendar(context, sess, openFallback = true) }) {
                                            Icon(
                                                Icons.Default.CalendarMonth,
                                                contentDescription = "Add to Google Calendar",
                                                tint = if (isOnGCal) MaterialTheme.colorScheme.primary else Gold500,
                                            )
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
        // 3. HAWK MOUNTAIN COUNCIL EVENTS (PROMOTING FRONTIER DISTRICT)
        // =====================================================================
        if (isScoutingFrontier && frontierSubView == "units") {
        item {
            CollapsibleBentoCard(
                title = "Hawk Mountain Council",
                subtitle = "Promotes Frontier District (Unit Commissioner & Roundtable)",
                badgeText = "${frontierEvents.size} Frontier",
                badgeContainerColor = Gold500,
                badgeContentColor = Color(0xFF14221B),
                initiallyExpanded = true,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Frontier District events highlighted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showAddEventDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Add Event", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                SegmentedPillRow(
                    options = listOf(
                        "dim" to "Dim Others",
                        "collapse" to "Collapse",
                        "all" to "Show All",
                    ),
                    selected = frontierMode,
                    onSelect = { viewModel.saveSetting("frontierFilterMode", it) },
                )

                Text(
                    "FRONTIER DISTRICT FOCUS (${frontierEvents.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )

                frontierEvents.forEach { ev ->
                    val isOnGCal = "council:${ev.id}" in syncedGeistKeys
                    TonalListTile(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusCapsule(text = "Frontier")
                                    if (ev.roleTag.isNotBlank()) {
                                        StatusCapsule(
                                            text = ev.roleTag,
                                            containerColor = Forest800,
                                            contentColor = Color.White,
                                        )
                                    }
                                    if (isOnGCal) {
                                        StatusCapsule(
                                            text = "On GCal",
                                            containerColor = Color(0xFF065F46),
                                            contentColor = Color.White,
                                        )
                                    }
                                }
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${ev.dateIso} · ${CommuteMath.formatTime12h(ev.time)} · ${ev.location}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                                if (ev.notes.isNotBlank()) Text(ev.notes, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) }) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = "Add to Google Calendar", modifier = Modifier.size(19.dp))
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
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("${otherEvents.size} outside-Frontier events collapsed (${if (expandCollapsed) "Hide" else "Show"})")
                        }
                        if (expandCollapsed) {
                            otherEvents.forEach { ev ->
                                TonalListTile(modifier = Modifier.alpha(0.68f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ev.district} · ${ev.dateIso}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        }
                                        IconButton(onClick = { viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) }) {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = "Add to Google Calendar", modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            "OTHER DISTRICTS (${otherEvents.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                        otherEvents.forEach { ev ->
                            TonalListTile(modifier = Modifier.alpha(if (frontierMode == "dim") 0.52f else 1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ev.district} · ${ev.dateIso}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { viewModel.syncCouncilEventToGoogleCalendar(context, ev, openFallback = true) }) {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = "Add to Google Calendar", modifier = Modifier.size(17.dp))
                                        }
                                        IconButton(onClick = { viewModel.deleteCouncilEvent(ev.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete event", modifier = Modifier.size(17.dp))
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

        if (isTodayOnly) {
            item {
                FirstUnlockMorningBriefingCard(
                    state = state,
                    viewModel = viewModel,
                    onNavigateTab = onNavigateTab,
                )
            }
            item {
                OutlinedButton(
                    onClick = { showTodayExtraTools = !showTodayExtraTools },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (showTodayExtraTools) {
                            "Hide Extra Planning, Payday & Voice Tools"
                        } else {
                            "Show Planning, Payday & Voice Tools (9)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (showTodayExtraTools) {
                item {
                    V4AdaptiveCommandDeckAndAskCard(
                        state = state,
                        viewModel = viewModel,
                        onNavigateTab = onNavigateTab,
                    )
                }
                item {
                    DailyGamePlanSmsAndNightstandCard(
                        state = state,
                        dateIso = selectedDate.toString(),
                    )
                }
                item {
                    WeekAheadRitualBanner(
                        state = state,
                        onOpenRitual = { showWeekAheadRitualSheet = true },
                    )
                }
                item {
                    SundayWeekLockInWizardCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    BiweeklyPaydayAndRenewalRadarCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    HouseholdBillsAndAutopayCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    MorningBriefingWeatherAndVoiceCard(
                        state = state,
                        viewModel = viewModel,
                        unifiedEvents = hubState.unifiedEvents,
                    )
                }
                item {
                    DriveHomeBrainDumpRouterCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
                item {
                    DreambeansAndPixelJournalQuickBar(
                        onJumpToJournalTab = { onNavigateTab(com.geist.commandcenter.ui.GeistTab.JOURNAL) },
                    )
                }
                item {
                    PixelQuickSettingsTileBannerCard(
                        isWorkDayToday = isWorkDayToday,
                    )
                }
            }
        }

        if (isScoutingBadges && badgesSubView == "badges") {
        // =====================================================================
        // 4. MY 18 MERIT BADGES & SCOUT PROGRESS (EMBROIDERED PATCH MEDALLIONS)
        // =====================================================================
        item {
            CollapsibleBentoCard(
                title = "18 Merit Badges",
                badgeText = "${state.scoutProgress.size} Scouts",
                initiallyExpanded = true,
            ) {
                ScoutbookPlusExportBar(state = state)

                if (state.scoutProgress.isNotEmpty()) {
                    val completedCount = state.scoutProgress.count {
                        it.status == "Completed" || !counselorCompletedDates[it.id].isNullOrBlank()
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showCounselorCompletedLedger = !showCounselorCompletedLedger },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Scouts I've Counseled · Completion Dates ($completedCount completed / ${state.scoutProgress.size} total)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        "Tap to view & edit when you completed any Merit Badge with a Scout across all 18 badges",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusCapsule(
                                    text = if (showCounselorCompletedLedger) "Hide" else "Edit Dates",
                                    containerColor = Forest800,
                                    contentColor = Gold400,
                                )
                            }

                            if (showCounselorCompletedLedger) {
                                state.scoutProgress
                                    .sortedWith(
                                        compareByDescending<com.geist.commandcenter.data.ScoutProgressEntity> {
                                            counselorCompletedDates[it.id].orEmpty()
                                        }.thenBy { it.scoutName }
                                    )
                                    .forEach { sp ->
                                        val bObj = badgeMap[sp.badgeId]
                                        val cDate = counselorCompletedDates[sp.id].orEmpty()
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "${sp.scoutName} (${sp.troop.ifBlank { "Troop" }})",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        "${bObj?.name ?: sp.badgeId} · ${sp.status}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    DatePickerPill(
                                                        label = "Completed",
                                                        dateIso = cDate,
                                                        onDateSelected = { picked ->
                                                            viewModel.setScoutBadgeCompletedDate(sp, picked)
                                                        },
                                                        allowClear = true,
                                                    )
                                                    IconButton(onClick = { editingCounseledScout = sp }) {
                                                        Icon(
                                                            Icons.Default.Edit,
                                                            contentDescription = "Edit Scout & Date",
                                                            modifier = Modifier.size(17.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                            }
                        }
                    }
                }

                ModernTextField(
                    value = badgeQuery,
                    onValueChange = { badgeQuery = it },
                    label = "Search 18 Merit Badges",
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )

                SegmentedPillRow(
                    options = listOf(
                        "all" to "All (${state.meritBadges.size})",
                        "eagle" to "Eagle (6)",
                        "elective" to "Elective",
                        "active" to "Active",
                    ),
                    selected = badgeFilter,
                    onSelect = { badgeFilter = it },
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    filteredBadges.forEach { badge ->
                        val isSelected = badge.id == activeBadge?.id
                        val scoutCount = state.scoutProgress.count { it.badgeId == badge.id }
                        VisualMeritBadgeMedallion(
                            badgeId = badge.id,
                            badgeName = badge.name,
                            isEagle = badge.isEagle,
                            selected = isSelected,
                            scoutCount = scoutCount,
                            onClick = { activeBadgeId = badge.id },
                        )
                    }
                }

                activeBadge?.let { badge ->
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    badge.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { viewModel.requestOpenWave2Sheet("lesson-deck:${badge.id}") },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Forest800,
                                        contentColor = Color.White,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Book,
                                        contentDescription = null,
                                        tint = Gold400,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        "Lesson Deck",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(badge.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Prerequisites", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            badge.prerequisitesList().forEach { pr ->
                                Text("• $pr", style = MaterialTheme.typography.bodySmall)
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                "Tracked Scouts (${activeBadgeScouts.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )

                            activeBadgeScouts.forEach { sp ->
                                val spCompletedDate = counselorCompletedDates[sp.id].orEmpty()
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                "${sp.scoutName} (${sp.troop})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            val statuses = listOf("Counseling", "Prereqs In Progress", "Blue Card Ready", "Completed")
                                                            val next = statuses[(statuses.indexOf(sp.status) + 1) % statuses.size]
                                                            viewModel.updateScoutStatus(sp, next)
                                                        },
                                                ) {
                                                    Text(
                                                        sp.status,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                                IconButton(onClick = { editingCounseledScout = sp }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit Scout & Completed Date", modifier = Modifier.size(17.dp))
                                                }
                                                IconButton(onClick = { viewModel.deleteScoutProgress(sp.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Scout", modifier = Modifier.size(17.dp))
                                                }
                                            }
                                        }

                                        // Direct Completed Date Picker right on every Scout card!
                                        DatePickerPill(
                                            label = "Date Completed with ${sp.scoutName}",
                                            dateIso = spCompletedDate,
                                            onDateSelected = { picked ->
                                                viewModel.setScoutBadgeCompletedDate(sp, picked)
                                            },
                                            allowClear = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )

                                        if (sp.notes.isNotBlank()) {
                                            Text(
                                                sp.notes,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        badge.prerequisitesList().forEach { pr ->
                                            val done = sp.doneList().contains(pr)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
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

                                        ScoutProRequirementMatrixAndYptStrip(
                                            badge = badge,
                                            progress = sp,
                                            state = state,
                                            viewModel = viewModel,
                                        )

                                        val blueCardScope = androidx.compose.runtime.rememberCoroutineScope()
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            CopyYptBlueCardButton(
                                                progress = sp,
                                                badge = badge,
                                            )
                                            OutlinedButton(
                                                onClick = {
                                                    val datedMap = com.geist.commandcenter.data.MeritBadgeRequirementCatalog
                                                        .parseAllSignoffs(state.settings["mbReqSignoffsJson"])[sp.id]
                                                        .orEmpty()
                                                    val effCompleted = com.geist.commandcenter.data.CounselorScoutCompletionTracker
                                                        .resolveCompletedDate(sp, counselorCompletedDates, datedMap)
                                                    blueCardScope.launch {
                                                        val pdf = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                            com.geist.commandcenter.pdf.GeistPdfExporter.exportScoutBlueCardSummaryPdf(
                                                                context = context,
                                                                badge = badge,
                                                                progress = sp,
                                                                sessions = state.mbSessions,
                                                                datedReqMap = datedMap,
                                                                completedDateIso = effCompleted,
                                                            )
                                                        }
                                                        com.geist.commandcenter.pdf.GeistPdfExporter.sharePdfFile(
                                                            context,
                                                            pdf,
                                                            "Share ${badge.name} Blue-Card Worksheet PDF",
                                                        )
                                                    }
                                                },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            ) {
                                                Text(
                                                    "📄 QR Blue-Card PDF",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ModernTextField(
                                    value = newScoutName,
                                    onValueChange = { newScoutName = it },
                                    label = "Add Scout",
                                    modifier = Modifier.weight(1.2f),
                                )
                                ModernTextField(
                                    value = newScoutTroop,
                                    onValueChange = { newScoutTroop = it },
                                    label = "Troop",
                                    modifier = Modifier.weight(0.8f),
                                )
                            }
                            DatePickerPill(
                                label = "Completed Date (Optional — leave blank if still counseling)",
                                dateIso = newScoutCompletedDate,
                                onDateSelected = { newScoutCompletedDate = it },
                                allowClear = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ModernTextField(
                                    value = newScoutNotes,
                                    onValueChange = { newScoutNotes = it },
                                    label = "Notes",
                                    modifier = Modifier.weight(1f),
                                )
                                ExpressivePrimaryButton(
                                    text = "Track",
                                    onClick = {
                                        viewModel.addScoutProgress(
                                            badgeId = badge.id,
                                            scoutName = newScoutName,
                                            troop = newScoutTroop,
                                            notes = newScoutNotes,
                                            completedDateIso = newScoutCompletedDate,
                                        )
                                        newScoutName = ""
                                        newScoutNotes = ""
                                        newScoutCompletedDate = ""
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        if (isScoutingBadges && badgesSubView == "workshops") {
            item {
                MultiScoutWorkshopModeCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                BadgeCounselorTeachingNotesCard(
                    state = state,
                    viewModel = viewModel,
                    initialBadgeId = activeBadge?.id ?: "first-aid",
                )
            }
            item {
                MeritBadgeCounselingSessionRunnerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                TabletopCounselingVisualAidsCard()
            }
            item {
                ClinicTrailStepAndFitnessTimerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AdultScouterTrainingAndKnotVaultCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                BadgeCounselorGrabAndGoKitCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        if (isScoutingBadges && badgesSubView == "bluecards") {
            item {
                PartialBlueCardFollowUpQueueCard(
                    state = state,
                    viewModel = viewModel,
                    onJumpToBadge = { bid ->
                        activeBadgeId = bid
                        badgesSubView = "badges"
                    },
                )
            }
            item {
                EagleProjectWorkbookAndThreePartBlueCard(
                    state = state,
                    viewModel = viewModel,
                    showBlueCardStudio = true,
                )
            }
            item {
                PostSessionBlueCardSenderCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                YptSafePrerequisiteMessageCard(
                    state = state,
                )
            }
        }

        if (isScoutingFrontier && frontierSubView == "units") {
            item {
                FrontierKey3AndCharterRenewalCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FrontierUnitVisitAndRoundtablePadCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FrontierCommissionerBentoCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FrontierUnitHealthRadarCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                CampoutDutyAndGrubPlannerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                AdultScouterTrainingAndKnotVaultCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                KittatinnyOaAndServiceHoursCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                HmsrSummerCampWeekPlannerCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                FrontierRoundtableProgramAndAgendaCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }

        if (isScoutingFrontier && frontierSubView == "tax_meds") {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Roundtable & Camporee Pass",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    FrontierScouterQrPassPill(state = state)
                }
            }
            item {
                ScoutMedComplianceAndCampoutCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ScoutingVolunteerTaxMileageCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                ScoutingVolunteerReceiptVaultCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
            item {
                YearEndTaxAndW2ReadinessCard(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }
    }

    // Spacious Modal Bottom Sheet for Merit Badge Counseling Booking (with Guardrail Date Picker!)
    if (showBookingComposer) {
        val bookingSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBookingComposer = false },
            sheetState = bookingSheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Book Merit Badge Session",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (selectedRule.allowed) {
                            if (autoSyncOn) "Open day · auto-adds to your Google Calendar" else "Open day · saved locally"
                        } else {
                            "${selectedRule.label}: ${selectedRule.reason}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedRule.allowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }

                DatePickerPill(
                    label = "Session Date (Mon, Tue & Sat Open)",
                    dateIso = selectedDate.toString(),
                    onDateSelected = { iso ->
                        runCatching { LocalDate.parse(iso) }.getOrNull()?.let { picked ->
                            selectedDate = picked
                            weekMonday = picked.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                            bookingResult = null
                        }
                    },
                    enforceMeritBadgeGuardrails = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (selectedRule.allowed && overlappingGoogleEvents.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "Overlaps '${overlappingGoogleEvents.first().title}' (${overlappingGoogleEvents.first().timeLabel}).",
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                ModernTextField(
                    value = scoutName,
                    onValueChange = { scoutName = it },
                    label = "Scout Name",
                    placeholder = "e.g. Ethan M.",
                    modifier = Modifier.fillMaxWidth(),
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { badgeMenuOpen = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Merit Badge", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = badgeMap[selectedBadgeId]?.name ?: selectedBadgeId,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            StatusCapsule(
                                text = if (badgeMap[selectedBadgeId]?.isEagle == true) "Eagle" else "Change",
                            )
                        }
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

                SegmentedPillRow(
                    options = listOf("Virtual" to "Virtual", "In-Person" to "In-Person"),
                    selected = format,
                    onSelect = { format = it },
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TimePickerPill(
                        label = "Start Time",
                        time24 = startTime,
                        onTimeSelected = { startTime = it },
                        modifier = Modifier.weight(1f),
                    )
                    TimePickerPill(
                        label = "End Time",
                        time24 = endTime,
                        onTimeSelected = { endTime = it },
                        modifier = Modifier.weight(1f),
                    )
                }

                ModernTextField(
                    value = locationOrLink,
                    onValueChange = { locationOrLink = it },
                    label = "Location or Video Link (optional)",
                    modifier = Modifier.fillMaxWidth(),
                )

                ModernTextField(
                    value = sessionNotes,
                    onValueChange = { sessionNotes = it },
                    label = "Prerequisite Focus / Notes (optional)",
                    modifier = Modifier.fillMaxWidth(),
                )

                ExpressivePrimaryButton(
                    text = if (selectedRule.allowed) {
                        if (autoSyncOn && hasCalPerm) "Confirm & Sync Calendar" else "Confirm Session"
                    } else {
                        "Verify Guardrail Lock (${selectedRule.shortLabel})"
                    },
                    icon = if (selectedRule.allowed) Icons.Default.Add else Icons.Default.Lock,
                    containerColor = if (!selectedRule.allowed) Color(0xFFB45309) else MaterialTheme.colorScheme.primary,
                    contentColor = if (!selectedRule.allowed) Color.White else MaterialTheme.colorScheme.onPrimary,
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
                            showBookingComposer = false
                        } else if (result is BookingResult.Blocked) {
                            showBookingComposer = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showAddEventDialog) {
        val eventSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var evTitle by remember { mutableStateOf("") }
        var evDate by remember { mutableStateOf(today.toString()) }
        var evTime by remember { mutableStateOf("19:00") }
        var evLoc by remember { mutableStateOf("") }
        var evDistrict by remember { mutableStateOf("Frontier") }
        var evRole by remember { mutableStateOf("Unit Commissioner") }

        ModalBottomSheet(
            onDismissRequest = { showAddEventDialog = false },
            sheetState = eventSheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Add Council / District Event",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                ModernTextField(value = evTitle, onValueChange = { evTitle = it }, label = "Event Title", modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DatePickerPill(
                        label = "Event Date",
                        dateIso = evDate,
                        onDateSelected = { evDate = it },
                        modifier = Modifier.weight(1.15f),
                    )
                    TimePickerPill(
                        label = "Time",
                        time24 = evTime,
                        onTimeSelected = { evTime = it },
                        modifier = Modifier.weight(0.85f),
                    )
                }
                ModernTextField(value = evLoc, onValueChange = { evLoc = it }, label = "Location", modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Frontier", "Cacoosing", "Appalachian", "Blue Mountain", "Council-Wide").forEach { d ->
                        FilterChip(selected = evDistrict == d, onClick = { evDistrict = d }, label = { Text(d) })
                    }
                }
                ModernTextField(value = evRole, onValueChange = { evRole = it }, label = "Role Tag", modifier = Modifier.fillMaxWidth())
                ExpressivePrimaryButton(
                    text = "Save Event",
                    icon = Icons.Default.Add,
                    onClick = {
                        viewModel.addCouncilEvent(evTitle, evDate, evTime, evLoc, evDistrict, evRole, "")
                        showAddEventDialog = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    editingCounseledScout?.let { sp ->
        val badgeObj = badgeMap[sp.badgeId]
        val existingDate = counselorCompletedDates[sp.id].orEmpty()
        var nameDraft by remember(sp) { mutableStateOf(sp.scoutName) }
        var troopDraft by remember(sp) { mutableStateOf(sp.troop) }
        var statusDraft by remember(sp) { mutableStateOf(sp.status) }
        var dateDraft by remember(sp, existingDate) { mutableStateOf(existingDate) }
        var notesDraft by remember(sp) { mutableStateOf(sp.notes) }
        var stampAllReqs by remember(sp) { mutableStateOf(false) }

        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editingCounseledScout = null },
            title = {
                Text(
                    "Edit Scout & Completion Date · ${badgeObj?.name ?: sp.badgeId}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = "Scout Name",
                            modifier = Modifier.weight(1.2f),
                        )
                        ModernTextField(
                            value = troopDraft,
                            onValueChange = { troopDraft = it },
                            label = "Troop / Unit",
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("Counseling", "Prereqs In Progress", "Blue Card Ready", "Completed").forEach { st ->
                            FilterChip(
                                selected = statusDraft == st,
                                onClick = {
                                    statusDraft = st
                                    if (st == "Completed" && dateDraft.isBlank()) {
                                        dateDraft = todayIso
                                    }
                                },
                                label = { Text(st) },
                            )
                        }
                    }
                    DatePickerPill(
                        label = "Calendar: Date Completed Badge with Scout",
                        dateIso = dateDraft,
                        onDateSelected = {
                            dateDraft = it
                            if (it.isNotBlank()) statusDraft = "Completed"
                        },
                        allowClear = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = dateDraft,
                        onValueChange = {
                            dateDraft = it
                            if (it.trim().length == 10) statusDraft = "Completed"
                        },
                        label = "Or Type Exact Completed Date (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (dateDraft.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { stampAllReqs = !stampAllReqs },
                        ) {
                            Checkbox(checked = stampAllReqs, onCheckedChange = { stampAllReqs = it })
                            Text(
                                "Also stamp all ${badgeObj?.name ?: "badge"} requirements with ${dateDraft.trim()}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    ModernTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it },
                        label = "Counselor / Blue Card Notes",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateScoutProgressDetails(
                            progress = sp,
                            scoutName = nameDraft,
                            troop = troopDraft,
                            status = statusDraft,
                            notes = notesDraft,
                            completedDateIso = dateDraft,
                        )
                        if (stampAllReqs && dateDraft.isNotBlank()) {
                            val stampedJson = com.geist.commandcenter.data.MeritBadgeRequirementCatalog.stampAllReqsWithDate(
                                rawJson = state.settings["mbReqSignoffsJson"],
                                scoutProgressId = sp.id,
                                badgeId = sp.badgeId,
                                dateIso = dateDraft.trim(),
                            )
                            viewModel.saveSetting("mbReqSignoffsJson", stampedJson)
                        }
                        editingCounseledScout = null
                    }
                ) {
                    Text("Save Scout & Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCounseledScout = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun HeroBentoTile(
    icon: ImageVector,
    eyebrow: String,
    headline: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightDetail: Boolean = false,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.11f),
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Gold400.copy(alpha = 0.2f),
                    modifier = Modifier.size(24.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = Gold400, modifier = Modifier.size(13.dp))
                    }
                }
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Text(
                text = headline,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlightDetail) Gold400 else Color(0xFFD5E6DC),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EventDot(color: Color) {
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun Gold600Tone(): Color = Gold500

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
