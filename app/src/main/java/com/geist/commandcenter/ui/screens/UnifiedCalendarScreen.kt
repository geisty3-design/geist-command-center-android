package com.geist.commandcenter.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.FamilyItemEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.ui.BookingResult
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest700
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class MasterCalItem(
    val id: String,
    val sortTime: String,
    val timeDisplay: String,
    val category: String, // gcal | clinic | scouting | family | journal
    val badgeText: String,
    val dotColor: Color,
    val title: String,
    val subtitle: String,
    val familyRef: FamilyItemEntity? = null,
    val externalUrl: String? = null,
)

@Composable
fun UnifiedCalendarScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onOpenGoogleHub: () -> Unit,
) {
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()

    val today = remember { LocalDate.now() }
    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var categoryFilter by remember { mutableStateOf("all") } // all | gcal | clinic | scouting | family
    var showAutopilotDrawer by remember { mutableStateOf(false) }

    // Quick-Add Modal State directly on Selected Date
    var quickAddMode by remember { mutableStateOf<String?>(null) } // shift | mb | family | frontier
    var quickStatusBanner by remember { mutableStateOf("") }

    var hasNotifPerm by remember {
        mutableStateOf(GeistNotificationScheduler.hasNotificationPermission(context))
    }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            viewModel.saveSetting("autopilotNotificationsEnabled", "true")
            viewModel.runAutopilotNow(context)
        }
    }

    val badgeMap = remember(state.meritBadges) { state.meritBadges.associateBy { it.id } }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val deductionMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val ratePerMile = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

    val colorGCal = Color(0xFF0D9488)
    val colorClinic = Color(0xFF0284C7)
    val colorScouting = Forest700
    val colorFrontier = Color(0xFFD97706)
    val colorFamily = Color(0xFF7C3AED)
    val colorJournal = Color(0xFF16A34A)

    // Build unified items indexed by YYYY-MM-DD across every module + Google Calendar
    val itemsByDate = remember(
        hubState.unifiedEvents,
        state.shifts,
        state.mbSessions,
        state.councilEvents,
        state.familyItems,
        state.journalEntries,
        categoryFilter,
        deductionMiles,
        ratePerMile,
    ) {
        val map = mutableMapOf<String, MutableList<MasterCalItem>>()
        fun put(dateIso: String, item: MasterCalItem) {
            if (categoryFilter != "all" && item.category != categoryFilter) return
            map.getOrPut(dateIso) { mutableListOf() }.add(item)
        }

        // 1. All Google Calendar Events Across Every Calendar
        // In 'all' mode, only skip twin duplicates when the exact local shift/mb/council/family item exists;
        // in 'gcal' filter mode, show 100% of Google Calendar events directly.
        val activeLocalKeys = buildSet {
            state.shifts.forEach { add("shift:${it.id}") }
            state.mbSessions.forEach { add("mb:${it.id}") }
            state.councilEvents.forEach { add("council:${it.id}") }
            state.familyItems.forEach { add("family:${it.id}") }
        }
        val zone = ZoneId.systemDefault()
        val hhmmFmt = DateTimeFormatter.ofPattern("HH:mm")
        hubState.unifiedEvents
            .filter { ev ->
                ev.dateIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) &&
                    (categoryFilter == "gcal" || ev.geistSyncKey.isBlank() || ev.geistSyncKey !in activeLocalKeys)
            }
            .forEach { ev ->
                val sortT = if (ev.allDay || ev.startMillis <= 0L) {
                    "00:00"
                } else {
                    Instant.ofEpochMilli(ev.startMillis).atZone(zone).toLocalTime().format(hhmmFmt)
                }
                val timeText = if (ev.allDay) {
                    "All day"
                } else if (ev.endTimeLabel.isNotBlank()) {
                    "${ev.timeLabel}–${ev.endTimeLabel}"
                } else {
                    ev.timeLabel
                }
                put(
                    ev.dateIso,
                    MasterCalItem(
                        id = "gcal-${ev.id}",
                        sortTime = sortT,
                        timeDisplay = timeText,
                        category = "gcal",
                        badgeText = "Google Cal · ${ev.calendarName}",
                        dotColor = colorGCal,
                        title = ev.title,
                        subtitle = listOfNotNull(
                            ev.accountEmail.takeIf { it.isNotBlank() },
                            ev.location.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        externalUrl = ev.accountEmail.takeIf { it.isNotBlank() }?.let {
                            "https://calendar.google.com/calendar/u/?authuser=${Uri.encode(it)}"
                        },
                    ),
                )
            }

        // 2. Dermatology Partners Clinic Shifts
        state.shifts.forEach { sh ->
            val clinic = clinicMap[sh.clinicId]
            val cName = clinic?.name ?: sh.clinicId
            val isEligible = CommuteMath.isClinicReimbursable(sh.clinicId)
            val payout = if (isEligible) {
                "Net Reimb ${CommuteMath.formatUsd(CommuteMath.reimbursementDollars(sh.roundTripMiles, deductionMiles, ratePerMile, sh.clinicId))}"
            } else {
                "$0.00 Reimb (Home Office Rule)"
            }
            put(
                sh.dateIso,
                MasterCalItem(
                    id = "shift-${sh.id}",
                    sortTime = sh.startTime,
                    timeDisplay = "${CommuteMath.formatTime12h(sh.startTime)}–${CommuteMath.formatTime12h(sh.endTime)}",
                    category = "clinic",
                    badgeText = "Clinic · Leave ${CommuteMath.formatTime12h(sh.leaveBy)}",
                    dotColor = colorClinic,
                    title = "Derm Partners — $cName",
                    subtitle = "Car: ${sh.roundTripMiles} mi RT · $payout${if (sh.mileageApplied) " · Mileage Applied" else " · Auto-Applies After Shift"}",
                ),
            )
        }

        // 3. Merit Badge Counseling Sessions
        state.mbSessions.forEach { s ->
            val bName = badgeMap[s.badgeId]?.name ?: s.badgeId
            put(
                s.dateIso,
                MasterCalItem(
                    id = "mb-${s.id}",
                    sortTime = s.startTime,
                    timeDisplay = "${CommuteMath.formatTime12h(s.startTime)}–${CommuteMath.formatTime12h(s.endTime)}",
                    category = "scouting",
                    badgeText = "Merit Badge · ${s.format}",
                    dotColor = colorScouting,
                    title = "$bName — ${s.scoutName}",
                    subtitle = listOfNotNull(
                        s.locationOrLink.takeIf { it.isNotBlank() },
                        s.notes.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                ),
            )
        }

        // 4. Frontier District, Hawk Mountain Council & User-Added Events (Strict Purview)
        state.councilEvents
            .filter { com.geist.commandcenter.data.CalendarPurviewFilter.isCouncilEventInPurview(it) }
            .forEach { ev ->
                val sTime = ev.time.ifBlank { "19:00" }
                val scopeLabel = when {
                    ev.district.equals("Hawk Mountain", ignoreCase = true) -> "Hawk Mountain Council"
                    ev.district.equals("Frontier", ignoreCase = true) -> "Frontier District"
                    else -> ev.district
                }
                put(
                    ev.dateIso,
                    MasterCalItem(
                        id = "council-${ev.id}",
                        sortTime = sTime,
                        timeDisplay = CommuteMath.formatTime12h(sTime),
                        category = "scouting",
                        badgeText = "$scopeLabel · ${ev.roleTag.ifBlank { "Council" }}",
                        dotColor = colorFrontier,
                        title = ev.title,
                        subtitle = listOfNotNull(
                            ev.location.takeIf { it.isNotBlank() },
                            ev.notes.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                    ),
                )
            }

        // 5. Family, Sports & Support Hub Dated Items
        state.familyItems
            .filter { it.dueDateIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) }
            .forEach { fi ->
                put(
                    fi.dueDateIso,
                    MasterCalItem(
                        id = "fam-${fi.id}",
                        sortTime = "09:00",
                        timeDisplay = if (fi.completed) "Done" else "Due / Scheduled",
                        category = "family",
                        badgeText = "${fi.lane.replaceFirstChar { it.uppercase() }} · ${fi.subtag.ifBlank { "Family Hub" }}",
                        dotColor = colorFamily,
                        title = fi.title,
                        subtitle = fi.notes,
                        familyRef = fi,
                    ),
                )
            }

        // 6. Anchor Journal Check-Ins (shown when viewing 'all')
        if (categoryFilter == "all") {
            state.journalEntries
                .groupBy { it.entryDateIso }
                .forEach { (dateIso, entries) ->
                    val modes = entries.map { it.mode }.toSet()
                    val label = when {
                        "morning" in modes && "evening" in modes -> "Morning Anchor & Evening Reflection Logged"
                        "morning" in modes -> "Morning Anchor Logged"
                        else -> "Evening Reflection Logged"
                    }
                    put(
                        dateIso,
                        MasterCalItem(
                            id = "journal-$dateIso",
                            sortTime = "23:00",
                            timeDisplay = "Anchor",
                            category = "journal",
                            badgeText = "Anchor Journal",
                            dotColor = colorJournal,
                            title = label,
                            subtitle = "${entries.size} reflection${if (entries.size == 1) "" else "s"} saved",
                        ),
                    )
                }
        }

        map.mapValues { (_, list) -> list.sortedBy { it.sortTime } }
    }

    val selectedIso = selectedDate.toString()
    val selectedDayItems = itemsByDate[selectedIso].orEmpty()
    val selectedGuardrail = remember(selectedIso) {
        runCatching { WeeklyGuardrails.ruleForDate(selectedIso) }.getOrNull()
    }

    val autopilotSyncOn = state.settings["autopilotSyncEnabled"] != "false"
    val autopilotImportOn = state.settings["autopilotImportEnabled"] != "false"
    val autopilotMileageOn = state.settings["autopilotMileageEnabled"] != "false"
    val autopilotNotifsOn = state.settings["autopilotNotificationsEnabled"] != "false"
    val autopilotRoutinesOn = state.settings["autopilotRoutinesEnabled"] != "false"
    val lastAutopilotRun = state.settings["lastAutopilotRunLabel"] ?: "Autopilot standing by"
    val lastAutopilotLog = state.settings["lastAutopilotLog"].orEmpty()

    // Build 6-row or 5-row month grid cells
    val calendarCells = remember(currentMonth) {
        val firstOfMonth = currentMonth.atDay(1)
        val leadingBlanks = firstOfMonth.dayOfWeek.value % 7 // Sunday = 0 .. Saturday = 6
        val daysInMonth = currentMonth.lengthOfMonth()
        val list = mutableListOf<LocalDate?>()
        repeat(leadingBlanks) { list.add(null) }
        for (d in 1..daysInMonth) {
            list.add(currentMonth.atDay(d))
        }
        while (list.size % 7 != 0) {
            list.add(null)
        }
        list.chunked(7)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            ExpressiveScreenHeader(
                eyebrow = "Unified Command Calendar & Hands-Free Autopilot",
                title = "All-In-One Calendar",
                subtitle = "Google Calendar, Derm Partners shifts, Merit Badges, Frontier Scouting & Family in one view.",
            )
        }

        // Hands-Free Autopilot Hero & Controls
        item {
            ExpressiveHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Gold400,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                "Hands-Free Autopilot",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                lastAutopilotRun,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E6DC),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Gold500,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { viewModel.runAutopilotNow(context) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF14221B), modifier = Modifier.size(15.dp))
                                Text("Run", style = MaterialTheme.typography.labelMedium, color = Color(0xFF14221B), fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showAutopilotDrawer = !showAutopilotDrawer },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text("Tune", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Icon(
                                    if (showAutopilotDrawer) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Active Autopilot Pill Strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    listOf(
                        "Auto-Sync & Drive" to autopilotSyncOn,
                        "Auto-Import Cal/Gmail" to autopilotImportOn,
                        "Auto-Kia Mileage" to autopilotMileageOn,
                        "Leave-By Alerts" to (autopilotNotifsOn && hasNotifPerm),
                        "Weekly Routines" to autopilotRoutinesOn,
                    ).forEach { (label, on) ->
                        Surface(
                            shape = CircleShape,
                            color = if (on) Gold500.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                        ) {
                            Text(
                                text = "${if (on) "●" else "○"} $label",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (on) Gold400 else Color(0xFFB7CCC0),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Gold500,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color(0xFF14221B), modifier = Modifier.size(18.dp))
                            Text(
                                "Tap to Enable Pixel Leave-By Commute & Anchor Notifications",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF14221B),
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }

                if (lastAutopilotLog.isNotBlank()) {
                    Text(
                        "Recent automatic actions: $lastAutopilotLog",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                    )
                }

                AnimatedVisibility(visible = showAutopilotDrawer) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AutopilotSwitchRow(
                                title = "Background Sync & Auto-Drive Cloud Backup",
                                subtitle = "Syncs Calendar & Gmail every 15 min + auto-saves changes to Drive",
                                checked = autopilotSyncOn,
                                onCheckedChange = {
                                    viewModel.saveSetting("autopilotSyncEnabled", if (it) "true" else "false")
                                },
                            )
                            AutopilotSwitchRow(
                                title = "Auto-Detect Shifts, Merit Badges & Family Events",
                                subtitle = "Reads your Google Calendar & Gmail to create shifts & calculate Leave-By automatically",
                                checked = autopilotImportOn,
                                onCheckedChange = {
                                    viewModel.saveSetting("autopilotImportEnabled", if (it) "true" else "false")
                                },
                            )
                            AutopilotSwitchRow(
                                title = "Auto-Apply Completed Shift Mileage to Kia Soul",
                                subtitle = "Adds 100% driven miles to odometer & logs -6.9 mi reimbursement once a shift finishes",
                                checked = autopilotMileageOn,
                                onCheckedChange = {
                                    viewModel.saveSetting("autopilotMileageEnabled", if (it) "true" else "false")
                                },
                            )
                            AutopilotSwitchRow(
                                title = "Smart Pixel Leave-By & Anchor Notifications",
                                subtitle = "15 min before Leave-By from Birdsboro + 7:00 AM / 8:30 PM Anchor prompts",
                                checked = autopilotNotifsOn,
                                onCheckedChange = {
                                    viewModel.saveSetting("autopilotNotificationsEnabled", if (it) "true" else "false")
                                    if (it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                            )
                            AutopilotSwitchRow(
                                title = "Recurring Frontier Roundtable & Danny Catch-Up",
                                subtitle = "Auto-schedules Wednesday Roundtable & Danny (SC) reminders when due",
                                checked = autopilotRoutinesOn,
                                onCheckedChange = {
                                    viewModel.saveSetting("autopilotRoutinesEnabled", if (it) "true" else "false")
                                },
                            )
                        }
                    }
                }
            }
        }

        // Category Filter Capsules
        item {
            SegmentedPillRow(
                options = listOf(
                    "all" to "All",
                    "gcal" to "Google Cal",
                    "clinic" to "Clinics",
                    "scouting" to "Scouting",
                    "family" to "Family",
                ),
                selected = categoryFilter,
                onSelect = { categoryFilter = it },
            )
        }

        // Interactive Monthly Calendar Grid Bento Card
        item {
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (currentMonth != YearMonth.from(today) || selectedDate != today) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        currentMonth = YearMonth.from(today)
                                        selectedDate = today
                                    },
                            ) {
                                Text(
                                    "Today",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                    IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
                    }
                }

                // Weekday Header Row (Sun .. Sat)
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEachIndexed { idx, dow ->
                        val isMbOpen = idx == 1 || idx == 2 || idx == 6
                        Text(
                            text = dow,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isMbOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Calendar Weeks
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    calendarCells.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            week.forEach { date ->
                                if (date == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(0.92f))
                                } else {
                                    val iso = date.toString()
                                    val dayItems = itemsByDate[iso].orEmpty()
                                    val isSelected = date == selectedDate
                                    val isToday = date == today
                                    val dowZeroSun = date.dayOfWeek.value % 7
                                    val mbAllowed = dowZeroSun == 1 || dowZeroSun == 2 || dowZeroSun == 6

                                    val cellBg = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isToday -> Gold500.copy(alpha = 0.22f)
                                        dayItems.isNotEmpty() -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                    val textColor = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.92f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(cellBg)
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(1.5.dp, Gold500, RoundedCornerShape(14.dp))
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { selectedDate = date }
                                            .padding(4.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${date.dayOfMonth}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isToday || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = textColor,
                                                )
                                                if (mbAllowed) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) Gold400 else Forest700.copy(alpha = 0.65f)),
                                                    )
                                                }
                                            }

                                            // Event Category Dots
                                            if (dayItems.isNotEmpty()) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    dayItems.map { it.dotColor }.distinct().take(3).forEach { dotCol ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) Gold400 else dotCol),
                                                        )
                                                    }
                                                    if (dayItems.size > 3) {
                                                        Text(
                                                            "+${dayItems.size - 3}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = textColor,
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(Modifier.height(4.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Legend Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    LegendDot("Google Cal", colorGCal)
                    LegendDot("Clinic Shift", colorClinic)
                    LegendDot("Merit Badge", colorScouting)
                    LegendDot("Frontier", colorFrontier)
                    LegendDot("Family/Sports", colorFamily)
                }
            }
        }

        // Selected Day Unified Timeline + Direct Quick-Add Actions
        item {
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.US)),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (selectedGuardrail != null) {
                            StatusCapsule(
                                text = if (selectedGuardrail.allowed) {
                                    "MB Guardrail: ${selectedGuardrail.label}"
                                } else {
                                    "Locked: ${selectedGuardrail.label}"
                                },
                                containerColor = if (selectedGuardrail.allowed) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (selectedGuardrail.allowed) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                    Text(
                        "${selectedDayItems.size} item${if (selectedDayItems.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // 1-Tap Quick-Add Directly Onto Selected Date
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    QuickAddChip("+ Clinic Shift", Icons.Default.DirectionsCar) { quickAddMode = "shift" }
                    QuickAddChip(
                        label = if (selectedGuardrail?.allowed == true) "+ Merit Badge" else "MB Locked",
                        icon = Icons.Default.Shield,
                    ) {
                        quickAddMode = "mb"
                    }
                    QuickAddChip("+ Family / Sports", Icons.Default.Groups) { quickAddMode = "family" }
                    QuickAddChip("+ Frontier Event", Icons.Default.Event) { quickAddMode = "frontier" }
                }

                if (quickStatusBanner.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            quickStatusBanner,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                if (selectedDayItems.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "Clear schedule on this date.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.googleAccounts.isEmpty()) {
                            OutlinedButton(onClick = onOpenGoogleHub, shape = CircleShape) {
                                Text("Link Google Calendar Account")
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        selectedDayItems.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (!item.externalUrl.isNullOrBlank()) {
                                            Modifier.clickable {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.externalUrl)))
                                                }
                                            }
                                        } else {
                                            Modifier
                                        }
                                    ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(5.dp)
                                            .height(44.dp)
                                            .clip(CircleShape)
                                            .background(item.dotColor),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                item.timeDisplay,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                item.badgeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (item.subtitle.isNotBlank()) {
                                            Text(
                                                item.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (item.familyRef != null) {
                                        Checkbox(
                                            checked = item.familyRef.completed,
                                            onCheckedChange = { viewModel.toggleFamilyItem(item.familyRef) },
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

    // Direct Calendar Quick-Add Dialogs Pre-Filled to selectedIso
    if (quickAddMode != null) {
        CalendarQuickAddDialog(
            mode = quickAddMode!!,
            dateIso = selectedIso,
            state = state,
            viewModel = viewModel,
            onResultMessage = { quickStatusBanner = it },
            onDismiss = { quickAddMode = null },
        )
    }
}

@Composable
private fun AutopilotSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFFD0E3D8))
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuickAddChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CalendarQuickAddDialog(
    mode: String,
    dateIso: String,
    state: GeistUiState,
    viewModel: GeistViewModel,
    onResultMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    var clinicSearch by remember { mutableStateOf("") }
    var pickedClinicId by remember { mutableStateOf(state.clinics.firstOrNull()?.id ?: "exeter") }
    var startTime by remember { mutableStateOf(if (mode == "shift") "08:00" else "18:30") }
    var endTime by remember { mutableStateOf(if (mode == "shift") "16:30" else "19:30") }
    var scoutName by remember { mutableStateOf("") }
    var pickedBadgeId by remember { mutableStateOf(state.meritBadges.firstOrNull()?.id ?: "first-aid") }
    var mbFormat by remember { mutableStateOf("Virtual") }
    var familyLane by remember { mutableStateOf("alyssa") }
    var titleText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    val guardrail = remember(dateIso) { runCatching { WeeklyGuardrails.ruleForDate(dateIso) }.getOrNull() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                when (mode) {
                    "shift" -> "Add Clinic Shift ($dateIso)"
                    "mb" -> "Book Merit Badge ($dateIso)"
                    "frontier" -> "Add Frontier Event ($dateIso)"
                    else -> "Add Family / Sports ($dateIso)"
                },
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (mode) {
                    "shift" -> {
                        ModernTextField(
                            value = clinicSearch,
                            onValueChange = { clinicSearch = it },
                            label = "Filter 51 Derm Partners Offices",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            state.clinics
                                .filter { clinicSearch.isBlank() || it.name.contains(clinicSearch, ignoreCase = true) }
                                .take(12)
                                .forEach { c ->
                                    FilterChip(
                                        selected = pickedClinicId == c.id,
                                        onClick = { pickedClinicId = c.id },
                                        label = { Text(c.name) },
                                    )
                                }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.geist.commandcenter.ui.components.TimePickerPill(
                                label = "Shift Start",
                                time24 = startTime,
                                onTimeSelected = { startTime = it },
                                modifier = Modifier.weight(1f),
                            )
                            com.geist.commandcenter.ui.components.TimePickerPill(
                                label = "Shift End",
                                time24 = endTime,
                                onTimeSelected = { endTime = it },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        ModernTextField(notesText, { notesText = it }, "Notes", Modifier.fillMaxWidth())
                    }
                    "mb" -> {
                        if (guardrail != null && !guardrail.allowed) {
                            Text(
                                "${guardrail.label}: ${guardrail.reason}",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            ModernTextField(scoutName, { scoutName = it }, "Scout Name", Modifier.fillMaxWidth())
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                state.meritBadges.forEach { b ->
                                    FilterChip(
                                        selected = pickedBadgeId == b.id,
                                        onClick = { pickedBadgeId = b.id },
                                        label = { Text(b.name) },
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = mbFormat == "Virtual", onClick = { mbFormat = "Virtual" }, label = { Text("Virtual") })
                                FilterChip(selected = mbFormat == "In-Person", onClick = { mbFormat = "In-Person" }, label = { Text("In-Person") })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                com.geist.commandcenter.ui.components.TimePickerPill(
                                    label = "Start Time",
                                    time24 = startTime,
                                    onTimeSelected = { startTime = it },
                                    modifier = Modifier.weight(1f),
                                )
                                com.geist.commandcenter.ui.components.TimePickerPill(
                                    label = "End Time",
                                    time24 = endTime,
                                    onTimeSelected = { endTime = it },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    "frontier" -> {
                        ModernTextField(titleText, { titleText = it }, "Event Title", Modifier.fillMaxWidth())
                        com.geist.commandcenter.ui.components.TimePickerPill(
                            label = "Event Time",
                            time24 = startTime,
                            onTimeSelected = { startTime = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ModernTextField(notesText, { notesText = it }, "Location / Notes", Modifier.fillMaxWidth())
                    }
                    else -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            listOf("alyssa" to "Alyssa", "aubree" to "Aubree", "chase" to "Chase", "donna" to "Mom", "danny" to "Danny", "football" to "Football")
                                .forEach { (id, lbl) ->
                                    FilterChip(selected = familyLane == id, onClick = { familyLane = id }, label = { Text(lbl) })
                                }
                        }
                        ModernTextField(titleText, { titleText = it }, "Schedule / Checklist Item", Modifier.fillMaxWidth())
                        ModernTextField(notesText, { notesText = it }, "Notes", Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            if (mode != "mb" || guardrail?.allowed == true) {
                Button(
                    shape = CircleShape,
                    onClick = {
                        when (mode) {
                            "shift" -> {
                                val clinic = state.clinics.find { it.id == pickedClinicId } ?: state.clinics.firstOrNull()
                                if (clinic != null) {
                                    viewModel.logClinicShift(
                                        dateIso = dateIso,
                                        clinic = clinic,
                                        startTime = startTime,
                                        endTime = endTime,
                                        bufferMinutes = 15,
                                        vehicleId = activeVehicleId,
                                        applyImmediately = false,
                                        notes = notesText,
                                    )
                                    onResultMessage("Scheduled ${clinic.name} shift on $dateIso & synced automatically!")
                                    onDismiss()
                                }
                            }
                            "mb" -> {
                                when (val res = viewModel.attemptBookMbSession(dateIso, startTime, endTime, scoutName, pickedBadgeId, mbFormat, "", notesText)) {
                                    is BookingResult.Success -> {
                                        onResultMessage(res.message)
                                        onDismiss()
                                    }
                                    is BookingResult.Blocked -> onResultMessage("${res.title}: ${res.reason}")
                                    is BookingResult.Error -> onResultMessage(res.message)
                                }
                            }
                            "frontier" -> {
                                if (titleText.isNotBlank()) {
                                    viewModel.addCouncilEvent(titleText, dateIso, startTime, notesText, "Frontier", "Frontier District", "")
                                    onResultMessage("Added Frontier event on $dateIso & synced automatically!")
                                    onDismiss()
                                }
                            }
                            else -> {
                                if (titleText.isNotBlank()) {
                                    viewModel.addFamilyItem(familyLane, titleText, "Calendar", dateIso, notesText)
                                    onResultMessage("Added '${titleText.trim()}' on $dateIso & synced automatically!")
                                    onDismiss()
                                }
                            }
                        }
                    },
                ) {
                    Text("Save & Auto-Sync")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
