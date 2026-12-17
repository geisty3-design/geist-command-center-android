package com.geist.commandcenter.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.ui.BookingResult
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold100
import com.geist.commandcenter.ui.theme.Gold500
import com.geist.commandcenter.ui.theme.Gold700
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val displayDateFmt = DateTimeFormatter.ofPattern("EEE, MMM d")

@Composable
fun WeeklyRhythmScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val today = remember { LocalDate.now() }
    var weekMonday by remember { mutableStateOf(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) }
    var selectedDate by remember { mutableStateOf(weekMonday) }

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
    val badgeMap = remember(state.meritBadges) { state.meritBadges.associateBy { it.id } }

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
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "SCOUTING AMERICA · HAWK MOUNTAIN COUNCIL",
                    style = MaterialTheme.typography.labelMedium,
                    color = Gold500,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Weekly Rhythm & Merit Badges",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Mon/Tue/Sat open for Merit Badges · Wed Roundtable, Thu Scouts, Fri Rest & Sun Family locked.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Protected Weekly Rhythm Strip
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
                        Text("Protected Weekly Rhythm", style = MaterialTheme.typography.titleMedium)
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
                            val rule = WeeklyGuardrails.ruleFor(day.dayOfWeek)
                            val isSelected = day == selectedDate
                            val daySessionsCount = state.mbSessions.count { it.dateIso == day.toString() }
                            val dayEventsCount = state.councilEvents.count { it.dateIso == day.toString() }

                            Surface(
                                modifier = Modifier
                                    .width(96.dp)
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
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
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
                                    if (daySessionsCount > 0 || dayEventsCount > 0) {
                                        Text(
                                            text = buildString {
                                                if (daySessionsCount > 0) append("${daySessionsCount} MB")
                                                if (daySessionsCount > 0 && dayEventsCount > 0) append(" · ")
                                                if (dayEventsCount > 0) append("${dayEventsCount} Ev")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Gold500,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    } else {
                                        Text(
                                            text = if (rule.allowed) "Available" else "Protected",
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

                    // Booking Form
                    Text("Book Merit Badge Session", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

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
                        Text(if (selectedRule.allowed) "Schedule Merit Badge Session" else "Attempt Booking (Locked Day)")
                    }

                    // Scheduled Sessions List
                    if (state.mbSessions.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Scheduled Sessions (${state.mbSessions.size})", style = MaterialTheme.typography.titleSmall)
                        state.mbSessions.forEach { sess ->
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
                                        Text(
                                            text = "${badgeMap[sess.badgeId]?.name ?: sess.badgeId} · ${sess.format}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${sess.scoutName} · ${sess.dateIso} at ${CommuteMath.formatTime12h(sess.startTime)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (sess.notes.isNotBlank()) {
                                            Text(sess.notes, style = MaterialTheme.typography.bodySmall)
                                        }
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

        // Hawk Mountain Council Event Filter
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, Gold500),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(color = Gold500, shape = RoundedCornerShape(99.dp)) {
                                            Text("Frontier", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color(0xFF14221B), fontWeight = FontWeight.Bold)
                                        }
                                        if (ev.roleTag.isNotBlank()) {
                                            Surface(color = Forest800, shape = RoundedCornerShape(99.dp)) {
                                                Text(ev.roleTag, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("${ev.dateIso} · ${CommuteMath.formatTime12h(ev.time)} · ${ev.location}", style = MaterialTheme.typography.bodySmall)
                                    if (ev.notes.isNotBlank()) Text(ev.notes, style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(onClick = { viewModel.deleteCouncilEvent(ev.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete event", modifier = Modifier.size(18.dp))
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
                                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                            Text("${ev.district} · ${ev.dateIso}", style = MaterialTheme.typography.labelSmall)
                                            Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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
                                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ev.district} · ${ev.dateIso}", style = MaterialTheme.typography.labelSmall)
                                            Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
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

        // 18 Merit Badges & Scout Progress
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
