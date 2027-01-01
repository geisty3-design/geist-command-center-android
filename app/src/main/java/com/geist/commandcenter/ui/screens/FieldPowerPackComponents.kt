package com.geist.commandcenter.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VolumeUp
import com.geist.commandcenter.data.SidelineVoiceAction
import com.geist.commandcenter.data.SidelineVoiceParser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.data.BlueCardMessageBuilder
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.ClinicGeoRadar
import com.geist.commandcenter.data.ClinicPlaybookEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CredentialEntity
import com.geist.commandcenter.data.CredentialMath
import com.geist.commandcenter.data.MeritBadgeEntity
import com.geist.commandcenter.data.PayrollExportFormatter
import com.geist.commandcenter.data.ScoutProgressEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.network.UnifiedGoogleEvent
import com.geist.commandcenter.ui.GeistTab
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

// =============================================================================
// 1. GLOBAL COMMAND SEARCH SPOTLIGHT (Clinics, Playbooks, Badges, Calendar, Family, Journal)
// =============================================================================

private data class SpotlightHit(
    val category: String,
    val title: String,
    val subtitle: String,
    val targetTab: GeistTab,
)

@Composable
fun GlobalCommandSearchDialog(
    state: GeistUiState,
    unifiedEvents: List<UnifiedGoogleEvent>,
    onNavigateTab: (GeistTab) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val playbookByClinic = remember(state.clinicPlaybooks) {
        state.clinicPlaybooks.associateBy { it.clinicId }
    }

    val hits = remember(query, state, unifiedEvents) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return@remember emptyList<SpotlightHit>()
        val out = mutableListOf<SpotlightHit>()

        state.clinics.forEach { c ->
            val pb = playbookByClinic[c.id]
            val blob = "${c.name} ${c.address} ${c.routeNote} ${pb?.doorCodes.orEmpty()} ${pb?.lunchSpot.orEmpty()} ${pb?.providerPrefs.orEmpty()}".lowercase(Locale.US)
            if (blob.contains(q)) {
                val reimbNote = if (CommuteMath.isClinicReimbursable(c.id)) "Eligible Reimb" else "$0.00 Home Office"
                out.add(
                    SpotlightHit(
                        category = "Work · Clinic (${c.state})",
                        title = c.name,
                        subtitle = "${c.oneWayMiles * 2} mi RT · $reimbNote${if (pb?.hasAnyContent == true) " · Has Site Playbook" else ""}",
                        targetTab = GeistTab.WORK,
                    )
                )
            }
        }

        state.meritBadges.forEach { b ->
            if ("${b.name} ${b.category} ${b.notes}".lowercase(Locale.US).contains(q)) {
                out.add(
                    SpotlightHit(
                        category = if (b.isEagle) "Scouting · Eagle Merit Badge" else "Scouting · Merit Badge",
                        title = b.name,
                        subtitle = b.category,
                        targetTab = GeistTab.SCOUTING,
                    )
                )
            }
        }

        unifiedEvents.forEach { ev ->
            if ("${ev.title} ${ev.calendarName} ${ev.location}".lowercase(Locale.US).contains(q)) {
                out.add(
                    SpotlightHit(
                        category = "Google Calendar",
                        title = ev.title,
                        subtitle = "${ev.dateIso} · ${ev.timeLabel} · ${ev.calendarName}",
                        targetTab = GeistTab.CALENDAR,
                    )
                )
            }
        }

        state.familyItems.forEach { f ->
            if ("${f.title} ${f.lane} ${f.subtag} ${f.notes}".lowercase(Locale.US).contains(q)) {
                out.add(
                    SpotlightHit(
                        category = "Family (${f.lane})",
                        title = f.title,
                        subtitle = "${f.dueDateIso.ifBlank { "Anytime" }} · ${f.subtag}",
                        targetTab = GeistTab.FAMILY,
                    )
                )
            }
        }

        state.credentials.forEach { cr ->
            if ("${cr.title} ${cr.category} ${cr.notes}".lowercase(Locale.US).contains(q)) {
                out.add(
                    SpotlightHit(
                        category = "Work · Credential Vault",
                        title = cr.title,
                        subtitle = "Exp: ${cr.expirationDateIso.ifBlank { "Not set" }}",
                        targetTab = GeistTab.WORK,
                    )
                )
            }
        }

        state.journalEntries.forEach { j ->
            val text = "${j.prompt1} ${j.prompt2} ${j.prompt3} ${j.prompt4} ${j.prompt5}".lowercase(Locale.US)
            if (text.contains(q) || j.entryDateIso.contains(q)) {
                out.add(
                    SpotlightHit(
                        category = "Anchor Journal",
                        title = "${j.entryDateIso} (${j.mode.replaceFirstChar { it.uppercase() }})",
                        subtitle = j.prompt1.ifBlank { j.prompt2 }.take(70),
                        targetTab = GeistTab.JOURNAL,
                    )
                )
            }
        }

        com.geist.commandcenter.data.PlayStationHubLibraryEngine.parseLibrary(
            state.settings[com.geist.commandcenter.data.PlayStationHubLibraryEngine.SETTINGS_KEY]
        ).forEach { g ->
            val blob = "${g.title} ${g.franchiseTag} ${g.playStatus} ${g.modeOrStatBadge} ${g.currentObjectiveNote}".lowercase(Locale.US)
            if (blob.contains(q) || "playstation ps5".contains(q)) {
                out.add(
                    SpotlightHit(
                        category = "PlayStation · ${g.playStatus}",
                        title = "🎮 ${g.title}",
                        subtitle = "${g.completionPct}% · ${g.modeOrStatBadge.ifBlank { g.currentObjectiveNote }.take(65)}",
                        targetTab = GeistTab.PLAYSTATION,
                    )
                )
            }
        }

        out.take(30)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        title = { Text("Command Spotlight Search", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ModernTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Search clinics, badges, calendar, family, notes...",
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (query.isBlank()) {
                    Text(
                        text = "Type any clinic city, door code, Merit Badge, calendar event, credential, or journal keyword.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (hits.isEmpty()) {
                    Text(
                        text = "No matching items for \"$query\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(hits.size) { idx ->
                            val h = hits[idx]
                            TonalListTile(
                                onClick = {
                                    onNavigateTab(h.targetTab)
                                    onDismiss()
                                }
                            ) {
                                StatusCapsule(
                                    text = h.category,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(h.title, fontWeight = FontWeight.ExtraBold)
                                if (h.subtitle.isNotBlank()) {
                                    Text(
                                        h.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

// =============================================================================
// 2. LIVE COMMUTE WEATHER (NOAA/Open-Meteo) & HANDS-FREE VOICE BRIEFING (TTS)
// =============================================================================

@Composable
fun MorningBriefingWeatherAndVoiceCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    unifiedEvents: List<UnifiedGoogleEvent>,
) {
    val context = LocalContext.current
    val weather by viewModel.weatherReport.collectAsStateWithLifecycle()
    var speaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsHolder[0]?.language = Locale.US
                ttsReady = true
            }
        }
        ttsHolder[0] = engine
        onDispose {
            runCatching {
                engine.stop()
                engine.shutdown()
            }
        }
    }

    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    val guardrail = remember(today) { WeeklyGuardrails.ruleFor(today.dayOfWeek) }
    val todayShift = remember(state.shifts, todayIso) { state.shifts.firstOrNull { it.dateIso == todayIso } }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val activePunch = remember(state.timeEntries) { state.timeEntries.firstOrNull { it.isActive } }
    val todayGCalCount = remember(unifiedEvents, todayIso) { unifiedEvents.count { it.dateIso == todayIso } }

    fun toggleVoiceBriefing() {
        val engine = ttsHolder[0] ?: return
        if (speaking) {
            engine.stop()
            speaking = false
            return
        }
        val shiftPart = if (todayShift != null) {
            val cName = clinicMap[todayShift.clinicId]?.name ?: todayShift.clinicId
            val extra = weather?.recommendedExtraBufferMinutes ?: 0
            val bufMsg = if (extra > 0) " Weather suggests adding $extra extra commute minutes." else ""
            "You are scheduled at Dermatology Partners $cName from ${CommuteMath.formatTime12h(todayShift.startTime)} to ${CommuteMath.formatTime12h(todayShift.endTime)}. Leave Birdsboro by ${CommuteMath.formatTime12h(todayShift.leaveBy)}.$bufMsg"
        } else {
            "No clinic shift is logged on your schedule today."
        }
        val weatherPart = weather?.let { w ->
            val clinicWx = w.clinicWeather?.let { cw -> " At ${cw.locationLabel}, ${cw.tempFahrenheit} degrees and ${cw.conditionLabel}." } ?: ""
            "Birdsboro weather is ${w.homeWeather.tempFahrenheit} degrees with ${w.homeWeather.conditionLabel}.$clinicWx"
        } ?: ""
        val clockPart = if (activePunch != null) {
            val loc = clinicMap[activePunch.clinicId]?.name ?: activePunch.clinicId
            "You are currently clocked in at $loc."
        } else {
            "You are currently off the clock."
        }

        val script = "Good day. Today is ${today.dayOfWeek.name.lowercase(Locale.US).replaceFirstChar { it.uppercase() }}, $todayIso. " +
            "Weekly Rhythm status: ${guardrail.label}. " +
            "$shiftPart $weatherPart $clockPart " +
            "You have $todayGCalCount Google Calendar event${if (todayGCalCount == 1) "" else "s"} on today's schedule."

        engine.speak(script, TextToSpeech.QUEUE_FLUSH, null, "geist_morning_briefing")
        speaking = true
    }

    CollapsibleBentoCard(
        title = "Commute Weather & Audio Briefing",
        subtitle = weather?.let { "Birdsboro ${it.homeWeather.tempFahrenheit}°F (${it.homeWeather.conditionLabel}) · Hands-free voice briefing" }
            ?: "Live 19508 forecast & hands-free voice briefing",
        icon = Icons.Default.Cloud,
        badgeText = if (speaking) "Speaking" else weather?.let { "${it.homeWeather.tempFahrenheit}°F" } ?: "Audio",
        badgeContainerColor = if (speaking) Color(0xFFEF4444) else MaterialTheme.colorScheme.secondaryContainer,
        badgeContentColor = if (speaking) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = weather?.let { "Updated ${it.fetchedAtLabel} · Zero-key live forecast" }
                    ?: "Tap Refresh to check Birdsboro (19508) & target clinic road conditions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { viewModel.refreshCommuteWeather() },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh Weather", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Refresh", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (weather != null) {
            val w = weather!!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("BIRDSBORO (19508)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${w.homeWeather.tempFahrenheit}°F · ${w.homeWeather.conditionLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        "Wind ${w.homeWeather.windMph} mph",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (w.clinicWeather != null) {
                    val cw = w.clinicWeather
                    TonalListTile(modifier = Modifier.weight(1f)) {
                        Text(cw.locationLabel.uppercase(Locale.US), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${cw.tempFahrenheit}°F · ${cw.conditionLabel}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "Wind ${cw.windMph} mph",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (w.recommendedExtraBufferMinutes > 0) Gold500.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(
                    text = w.advisoryText,
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Button(
            onClick = { toggleVoiceBriefing() },
            enabled = ttsReady,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (speaking) Color(0xFFEF4444) else Forest800,
                contentColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(
                if (speaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                contentDescription = null,
                tint = Gold400,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (speaking) "Stop Audio Briefing" else "Read Today's Audio Briefing Aloud",
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// =============================================================================
// 3. GPS CLINIC ARRIVAL / DEPARTURE RADAR BANNER (For Time Clock Screen)
// =============================================================================

@Composable
fun GpsClinicRadarCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeEntry: TimeEntryEntity?,
    onSelectClinicAndClockIn: (String) -> Unit,
    onPromptClockOut: () -> Unit,
) {
    val context = LocalContext.current
    val nearby by viewModel.nearbyClinic.collectAsStateWithLifecycle()
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            viewModel.checkGpsNearestClinic(context)
        }
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "GPS Clinic Arrival / Departure Radar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "On-device proximity check across all 51 PA/DE/MD clinics (100% private)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    permLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        )
                    )
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Check GPS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (nearby != null) {
            val match = nearby!!
            val arrivedNearClinic = match.distanceMiles <= ClinicGeoRadar.ARRIVAL_RADIUS_MILES
            val departedClockedClinic = activeEntry != null &&
                activeEntry.clinicId != "admin" &&
                (match.clinicId != activeEntry.clinicId || match.distanceMiles >= ClinicGeoRadar.DEPARTURE_RADIUS_MILES)

            TonalListTile(
                containerColor = if (arrivedNearClinic || departedClockedClinic) {
                    Gold500.copy(alpha = 0.24f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
            ) {
                Text(
                    text = "Nearest Office: ${match.clinicName} (${String.format(Locale.US, "%.2f", match.distanceMiles)} mi away)",
                    fontWeight = FontWeight.ExtraBold,
                )
                if (activeEntry == null && arrivedNearClinic) {
                    Spacer(Modifier.height(4.dp))
                    ExpressivePrimaryButton(
                        text = "Arrived at ${match.clinicName} — Clock In Now",
                        onClick = { onSelectClinicAndClockIn(match.clinicId) },
                        containerColor = Gold500,
                        contentColor = Color(0xFF14221B),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (departedClockedClinic) {
                    Spacer(Modifier.height(4.dp))
                    ExpressivePrimaryButton(
                        text = "Departed Clinic — Clock Out & Log Kia Soul Miles",
                        onClick = onPromptClockOut,
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

// =============================================================================
// 4. CLINIC SITE PLAYBOOK & NIGHT-BEFORE SHIFT GEAR CHECKLIST
// =============================================================================

private val DefaultGearItems = listOf(
    "Scrubs & Jacket",
    "DP ID Badge",
    "Stethoscope / Penlight",
    "Pixel Charger",
    "Packed Lunch & Water",
)

@Composable
fun ClinicSitePlaybookAndGearCard(
    selectedClinic: ClinicEntity?,
    playbook: ClinicPlaybookEntity?,
    settings: Map<String, String>,
    viewModel: GeistViewModel,
) {
    if (selectedClinic == null) return
    var showEditDialog by remember { mutableStateOf(false) }

    val checkedGear = remember(settings["shiftPackReadyPipe"]) {
        settings["shiftPackReadyPipe"].orEmpty().split("||").filter { it.isNotBlank() }.toSet()
    }

    fun toggleGear(item: String) {
        val next = if (item in checkedGear) checkedGear - item else checkedGear + item
        viewModel.saveSetting("shiftPackReadyPipe", next.joinToString("||"))
    }

    CollapsibleBentoCard(
        title = "Site Playbook · ${selectedClinic.name}",
        subtitle = "Door codes, staff parking, provider prefs & shift pack (${checkedGear.size}/${DefaultGearItems.size})",
        icon = Icons.Default.Edit,
        badgeText = if (playbook?.hasAnyContent == true) "Notes Saved" else "Pack ${checkedGear.size}/${DefaultGearItems.size}",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Door/restroom codes, staff parking, provider setup & lunch notes",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = { showEditDialog = true },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (playbook?.hasAnyContent == true) "Edit Notes" else "Add Notes", fontWeight = FontWeight.Bold)
            }
        }

        if (playbook?.hasAnyContent == true) {
            TonalListTile {
                if (playbook.doorCodes.isNotBlank()) {
                    Text("Codes / Access: ${playbook.doorCodes}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                if (playbook.parkingNote.isNotBlank()) {
                    Text("Staff Parking: ${playbook.parkingNote}", style = MaterialTheme.typography.bodySmall)
                }
                if (playbook.providerPrefs.isNotBlank()) {
                    Text("Provider / Rooming Prefs: ${playbook.providerPrefs}", style = MaterialTheme.typography.bodySmall)
                }
                if (playbook.wifiInfo.isNotBlank()) {
                    Text("Wi-Fi: ${playbook.wifiInfo}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
                if (playbook.lunchSpot.isNotBlank()) {
                    Text("Nearby Lunch / Coffee: ${playbook.lunchSpot}", style = MaterialTheme.typography.bodySmall)
                }
                if (playbook.notes.isNotBlank()) {
                    Text(playbook.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            TonalListTile {
                Text(
                    text = "No site notes saved for ${selectedClinic.name} yet — tap Add Notes to save door codes, parking, or provider preferences so they pop up automatically next time you work here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Night-Before Shift Pack Readiness
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Shift Pack Check (${checkedGear.size}/${DefaultGearItems.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            if (checkedGear.isNotEmpty()) {
                TextButton(onClick = { viewModel.saveSetting("shiftPackReadyPipe", "") }) {
                    Text("Reset Pack")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DefaultGearItems.forEach { gear ->
                val done = gear in checkedGear
                FilterChip(
                    selected = done,
                    onClick = { toggleGear(gear) },
                    label = { Text(gear) },
                    leadingIcon = if (done) ({ Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }) else null,
                )
            }
        }

        // Wave 5.2: Photo-Backed Door / Keypad, Staff Parking Lot & Kia Service Receipt Attachments
        ClinicPhotoAttachmentStrip(
            clinicId = selectedClinic.id,
            clinicName = selectedClinic.name,
        )
    }

    if (showEditDialog) {
        var codes by remember(playbook) { mutableStateOf(playbook?.doorCodes.orEmpty()) }
        var parking by remember(playbook) { mutableStateOf(playbook?.parkingNote.orEmpty()) }
        var prefs by remember(playbook) { mutableStateOf(playbook?.providerPrefs.orEmpty()) }
        var wifi by remember(playbook) { mutableStateOf(playbook?.wifiInfo.orEmpty()) }
        var lunch by remember(playbook) { mutableStateOf(playbook?.lunchSpot.orEmpty()) }
        var notes by remember(playbook) { mutableStateOf(playbook?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("${selectedClinic.name} Playbook", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(codes, { codes = it }, "Door / Alarm / Restroom Codes", Modifier.fillMaxWidth())
                    ModernTextField(parking, { parking = it }, "Staff Parking / Entrance", Modifier.fillMaxWidth())
                    ModernTextField(prefs, { prefs = it }, "Provider / Mohs Rooming Preferences", Modifier.fillMaxWidth())
                    ModernTextField(wifi, { wifi = it }, "Wi-Fi Network / Password", Modifier.fillMaxWidth())
                    ModernTextField(lunch, { lunch = it }, "Best Nearby Coffee / Lunch Spot", Modifier.fillMaxWidth())
                    ModernTextField(notes, { notes = it }, "Additional Site Notes", Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveClinicPlaybook(
                            clinicId = selectedClinic.id,
                            doorCodes = codes,
                            parkingNote = parking,
                            providerPrefs = prefs,
                            wifiInfo = wifi,
                            lunchSpot = lunch,
                            notes = notes,
                        )
                        showEditDialog = false
                    },
                    shape = CircleShape,
                ) {
                    Text("Save Playbook", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// =============================================================================
// 5. CREDENTIALS, YPT & CEU RENEWAL VAULT
// =============================================================================

@Composable
fun CredentialsAndCeuVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    var editingCred by remember { mutableStateOf<CredentialEntity?>(null) }
    var showCredDialog by remember { mutableStateOf(false) }

    CollapsibleBentoCard(
        title = "CCMA, BLS & Scouting YPT Vault",
        subtitle = "Certification renewals, YPT countdowns & continuing ed (CEU) credits",
        icon = Icons.Default.VerifiedUser,
        badgeText = "${state.credentials.size} tracked",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Tap any credential to update expiration or CEUs",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    editingCred = null
                    showCredDialog = true
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add", fontWeight = FontWeight.Bold)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.credentials.forEach { cred ->
                val (status, daysLeft) = CredentialMath.evaluateExpiration(cred.expirationDateIso)
                val badgeText = when (status) {
                    CredentialMath.Status.VALID -> "Valid · ${daysLeft}d"
                    CredentialMath.Status.DUE_SOON -> "Renew Soon · ${daysLeft}d"
                    CredentialMath.Status.EXPIRED -> "Expired (${Math.abs(daysLeft)}d ago)"
                    CredentialMath.Status.UNSET -> "Tap to Set Date"
                }
                val badgeBg = when (status) {
                    CredentialMath.Status.VALID -> Color(0xFF34D399)
                    CredentialMath.Status.DUE_SOON -> Gold500
                    CredentialMath.Status.EXPIRED -> Color(0xFFEF4444)
                    CredentialMath.Status.UNSET -> MaterialTheme.colorScheme.secondaryContainer
                }
                val badgeFg = when (status) {
                    CredentialMath.Status.EXPIRED -> Color.White
                    CredentialMath.Status.UNSET -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> Color(0xFF0A1F16)
                }

                TonalListTile(
                    onClick = {
                        editingCred = cred
                        showCredDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(cred.title, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        StatusCapsule(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
                    }
                    Text(
                        text = "${cred.category}${if (cred.credentialNumber.isNotBlank()) " · #${cred.credentialNumber}" else ""}${if (cred.expirationDateIso.isNotBlank()) " · Exp ${cred.expirationDateIso}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (cred.ceuTarget > 0.0) {
                        val pct = (cred.ceuEarned / cred.ceuTarget).coerceIn(0.0, 1.0).toFloat()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "CEUs: ${String.format(Locale.US, "%.1f", cred.ceuEarned)} / ${String.format(Locale.US, "%.1f", cred.ceuTarget)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            TextButton(
                                onClick = {
                                    viewModel.saveCredential(
                                        id = cred.id,
                                        title = cred.title,
                                        category = cred.category,
                                        credentialNumber = cred.credentialNumber,
                                        expirationDateIso = cred.expirationDateIso,
                                        ceuEarned = cred.ceuEarned + 1.0,
                                        ceuTarget = cred.ceuTarget,
                                        referenceUrl = cred.referenceUrl,
                                        notes = cred.notes,
                                    )
                                },
                            ) {
                                Text("+1.0 CEU", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            strokeCap = StrokeCap.Round,
                        )
                    }
                    if (cred.referenceUrl.isNotBlank()) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cred.referenceUrl)))
                                }
                            }
                        ) {
                            Text("Open Card / Certificate Link →")
                        }
                    }
                }
            }
        }
    }

    if (showCredDialog) {
        val t = editingCred
        var title by remember(t) { mutableStateOf(t?.title.orEmpty()) }
        var category by remember(t) { mutableStateOf(t?.category ?: "Clinical") }
        var number by remember(t) { mutableStateOf(t?.credentialNumber.orEmpty()) }
        var expDate by remember(t) { mutableStateOf(t?.expirationDateIso.orEmpty()) }
        var ceuEarned by remember(t) { mutableStateOf((t?.ceuEarned ?: 0.0).toString()) }
        var ceuTarget by remember(t) { mutableStateOf((t?.ceuTarget ?: 0.0).toString()) }
        var refUrl by remember(t) { mutableStateOf(t?.referenceUrl.orEmpty()) }
        var notes by remember(t) { mutableStateOf(t?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showCredDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(if (t == null) "Add Credential" else "Update Credential", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(title, { title = it }, "Credential Title", Modifier.fillMaxWidth())
                    SegmentedPillRow(
                        options = listOf("Clinical" to "Clinical / CCMA", "Scouting" to "Scouting America"),
                        selected = category,
                        onSelect = { category = it },
                    )
                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Expiration Date",
                        dateIso = expDate,
                        onDateSelected = { expDate = it },
                        allowClear = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(number, { number = it }, "Certificate / Member ID (optional)", Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(ceuEarned, { ceuEarned = it }, "CEUs Earned", Modifier.weight(1f))
                        ModernTextField(ceuTarget, { ceuTarget = it }, "CEU Target", Modifier.weight(1f))
                    }
                    ModernTextField(refUrl, { refUrl = it }, "Drive / Card URL (optional)", Modifier.fillMaxWidth())
                    ModernTextField(notes, { notes = it }, "Notes", Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCredential(
                            id = t?.id,
                            title = title,
                            category = category,
                            credentialNumber = number,
                            expirationDateIso = expDate,
                            ceuEarned = ceuEarned.toDoubleOrNull() ?: 0.0,
                            ceuTarget = ceuTarget.toDoubleOrNull() ?: 0.0,
                            referenceUrl = refUrl,
                            notes = notes,
                        )
                        showCredDialog = false
                    },
                    shape = CircleShape,
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    if (t != null) {
                        TextButton(
                            onClick = {
                                viewModel.deleteCredential(t.id)
                                showCredDialog = false
                            }
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showCredDialog = false }) { Text("Cancel") }
                }
            },
        )
    }
}

// =============================================================================
// 6. PAYCHECK & EXPENSE AUDIT + 1-TAP CSV EXPORT (Time Clock Screen)
// =============================================================================

@Composable
fun PaycheckAndCsvExportBentoCard(
    scopedEntries: List<TimeEntryEntity>,
    scopedRegularHours: Double,
    scopedOvertimeHours: Double,
    state: GeistUiState,
    viewModel: GeistViewModel,
    scopeStartIso: String?,
    scopeEndIso: String?,
) {
    val context = LocalContext.current
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    fun clinicLabel(cid: String) = if (cid == "admin") "Admin / Training" else clinicMap[cid]?.name ?: cid

    val savedRate = (state.settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
        ?: state.settings["hourlyPayRate"]?.toDoubleOrNull()?.takeIf { it > 0.0 })
        ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val savedOtMult = state.settings["overtimeMultiplier"]?.toDoubleOrNull() ?: 1.5
    var showRateEditor by remember { mutableStateOf(false) }
    var rateDraft by remember(savedRate) { mutableStateOf(String.format(Locale.US, "%.2f", savedRate)) }
    var multDraft by remember(savedOtMult) { mutableStateOf(savedOtMult.toString()) }

    val reimbPayout = remember(state.shifts, state.settings, scopeStartIso, scopeEndIso) {
        com.geist.commandcenter.data.ReimbursementLedgerEngine.summarizeScope(
            shifts = state.shifts,
            settings = state.settings,
            datePredicate = { d ->
                (scopeStartIso == null || d >= scopeStartIso) &&
                    (scopeEndIso == null || d <= scopeEndIso)
            },
        ).totalPayoutUsd
    }

    val (regPay, otPay, grossPay) = PayrollExportFormatter.estimateGrossPay(
        regularHours = scopedRegularHours,
        overtimeHours = scopedOvertimeHours,
        hourlyRate = savedRate,
        overtimeMultiplier = savedOtMult,
    )

    fun shareCsvText(filename: String, csvBody: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, filename)
            putExtra(Intent.EXTRA_TEXT, csvBody)
        }
        runCatching {
            context.startActivity(Intent.createChooser(send, "Export $filename"))
        }
    }

    val deductionMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val mileageRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val matchingShifts = remember(state.shifts, scopeStartIso, scopeEndIso) {
        state.shifts.filter { s ->
            (scopeStartIso == null || s.dateIso >= scopeStartIso) &&
                (scopeEndIso == null || s.dateIso <= scopeEndIso)
        }
    }

    CollapsibleBentoCard(
        title = "Paycheck Audit & CSV Exports",
        subtitle = "Rate: ${CommuteMath.formatUsd(savedRate)}/hr · OT ${savedOtMult}x + ${CommuteMath.formatUsd(mileageRate)}/mi Reimb",
        icon = Icons.Default.Share,
        badgeText = CommuteMath.formatUsd(grossPay + reimbPayout),
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Private on-device paycheck & mileage audit",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { showRateEditor = !showRateEditor }) {
                Text("Edit Rate", fontWeight = FontWeight.Bold)
            }
        }

        AnimatedVisibility(visible = showRateEditor) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(rateDraft, { rateDraft = it }, "Hourly Rate ($)", Modifier.weight(1f))
                ModernTextField(multDraft, { multDraft = it }, "OT Mult (1.5)", Modifier.weight(0.8f))
                Button(
                    onClick = {
                        val nextRate = (rateDraft.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD).toString()
                        viewModel.saveSetting("ccmaHourlyRateUsd", nextRate)
                        viewModel.saveSetting("hourlyPayRate", nextRate)
                        viewModel.saveSetting("overtimeMultiplier", (multDraft.toDoubleOrNull() ?: 1.5).toString())
                        showRateEditor = false
                    },
                    shape = CircleShape,
                ) {
                    Text("Save")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (savedRate > 0.0) {
                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("EST. GROSS WAGES", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        CommuteMath.formatUsd(grossPay),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        "Reg ${CommuteMath.formatUsd(regPay)} + OT ${CommuteMath.formatUsd(otPay)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("MILEAGE PAYOUT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    CommuteMath.formatUsd(reimbPayout),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "${matchingShifts.size} shift(s) · 5 home offices $0",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val csv = PayrollExportFormatter.buildTimesheetCsv(scopedEntries, ::clinicLabel)
                    shareCsvText("geist-timesheet-${LocalDate.now()}.csv", csv)
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Timesheet CSV", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    val csv = PayrollExportFormatter.buildMileageExpenseCsv(
                        matchingShifts,
                        ::clinicLabel,
                        deductionMiles,
                        mileageRate,
                    )
                    shareCsvText("geist-mileage-${LocalDate.now()}.csv", csv)
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("Mileage CSV", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// =============================================================================
// 7. YPT-COMPLIANT SCOUT PROGRESS COPY BUTTON & FRONTIER COMMISSIONER LOG
// =============================================================================

@Composable
fun CopyYptBlueCardButton(
    progress: ScoutProgressEntity,
    badge: MeritBadgeEntity,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    OutlinedButton(
        onClick = {
            val msg = BlueCardMessageBuilder.buildYptCompliantProgressMessage(
                scoutName = progress.scoutName,
                troop = progress.troop,
                badge = badge,
                donePrereqs = progress.doneList(),
                statusLabel = progress.status,
            )
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Scouting America MB Update", msg))
            copied = true
        },
        shape = CircleShape,
    ) {
        Icon(
            if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            if (copied) "Copied YPT Update!" else "Copy YPT Parent/Scout Update",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun FrontierCommissionerBentoCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    var showAdd by remember { mutableStateOf(false) }
    var unitDraft by remember { mutableStateOf("") }
    var typeDraft by remember { mutableStateOf("Unit Visit") }
    var healthDraft by remember { mutableStateOf("Strong") }
    var dateDraft by remember { mutableStateOf(LocalDate.now().toString()) }
    var notesDraft by remember { mutableStateOf("") }

    CollapsibleBentoCard(
        title = "Frontier Unit Commissioner Log",
        subtitle = "Hawk Mountain Council unit check-ins, health & Roundtable follow-ups",
        icon = Icons.Default.Shield,
        badgeText = "${state.commissionerLogs.size} logs",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Frontier District unit visits & Key-3 contacts",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { showAdd = !showAdd }, shape = CircleShape) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Log Contact", fontWeight = FontWeight.Bold)
            }
        }

        AnimatedVisibility(visible = showAdd) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(unitDraft, { unitDraft = it }, "Unit (e.g. Troop / Pack)", Modifier.weight(1f))
                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Touchpoint Date",
                        dateIso = dateDraft,
                        onDateSelected = { dateDraft = it },
                        modifier = Modifier.weight(1f),
                    )
                }
                SegmentedPillRow(
                    options = listOf(
                        "Unit Visit" to "Visit",
                        "Roundtable" to "Roundtable",
                        "Charter / Key-3" to "Key-3",
                    ),
                    selected = typeDraft,
                    onSelect = { typeDraft = it },
                )
                SegmentedPillRow(
                    options = listOf(
                        "Strong" to "Strong",
                        "Needs Follow-Up" to "Follow-Up",
                        "Charter Renewal" to "Charter",
                    ),
                    selected = healthDraft,
                    onSelect = { healthDraft = it },
                )
                ModernTextField(notesDraft, { notesDraft = it }, "Commissioner Notes / Action Items", Modifier.fillMaxWidth())
                ExpressivePrimaryButton(
                    text = "Save Frontier Commissioner Touchpoint",
                    onClick = {
                        if (unitDraft.isNotBlank()) {
                            viewModel.saveCommissionerLog(
                                unitName = unitDraft,
                                contactDateIso = dateDraft,
                                touchpointType = typeDraft,
                                healthStatus = healthDraft,
                                notes = notesDraft,
                            )
                            unitDraft = ""
                            notesDraft = ""
                            showAdd = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (state.commissionerLogs.isEmpty()) {
            TonalListTile {
                Text(
                    text = "No Frontier District unit touchpoints logged yet — tap Log Contact after a unit visit, Key-3 check-in, or Wednesday Roundtable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.commissionerLogs.take(8).forEach { log ->
                    TonalListTile {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${log.unitName} · ${log.touchpointType}", fontWeight = FontWeight.ExtraBold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusCapsule(
                                    text = log.healthStatus,
                                    containerColor = if (log.healthStatus == "Strong") Color(0xFF34D399) else Gold500,
                                    contentColor = Color(0xFF0A1F16),
                                )
                                IconButton(
                                    onClick = { viewModel.deleteCommissionerLog(log.id) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = log.contactDateIso,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (log.notes.isNotBlank()) {
                            Text(log.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 8. BICYFL SIDELINE SCOREKEEPER & AUBREE / CHASE DIAMOND COUNTER (Family Hub)
// =============================================================================

@Composable
fun BicyflAndDiamondSidelineCard(
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("bicyfl") } // bicyfl | diamond

    // BICYFL Football state
    var homeTeam by remember { mutableStateOf("Home") }
    var awayTeam by remember { mutableStateOf("Visitor") }
    var homeScore by remember { mutableIntStateOf(0) }
    var awayScore by remember { mutableIntStateOf(0) }
    var quarterIdx by remember { mutableIntStateOf(0) }
    val quarters = listOf("Q1", "Q2", "Q3", "Q4", "OT")
    var down by remember { mutableIntStateOf(1) }
    var homeTimeouts by remember { mutableIntStateOf(3) }
    var awayTimeouts by remember { mutableIntStateOf(3) }
    var gameNote by remember { mutableStateOf("") }
    var savedMsg by remember { mutableStateOf("") }

    // Baseball / Softball state (Chase & Aubree)
    var playerLane by remember { mutableStateOf("chase") }
    var inning by remember { mutableIntStateOf(1) }
    var pitchCount by remember { mutableIntStateOf(0) }
    var balls by remember { mutableIntStateOf(0) }
    var strikes by remember { mutableIntStateOf(0) }
    var outs by remember { mutableIntStateOf(0) }
    var ourRuns by remember { mutableIntStateOf(0) }
    var oppRuns by remember { mutableIntStateOf(0) }

    val view = androidx.compose.ui.platform.LocalView.current
    val diamondIntent = remember(context) {
        context.packageManager.getLaunchIntentForPackage("com.chadgeist.diamondscorekeeper")
    }

    fun applySidelineVoiceTranscript(spoken: String) {
        val action = SidelineVoiceParser.parse(
            rawTranscript = spoken,
            mode = mode,
            homeTeamName = if (mode == "bicyfl") homeTeam else "Us",
            awayTeamName = if (mode == "bicyfl") awayTeam else "Opponent",
        )
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        when (action) {
            is SidelineVoiceAction.ScoreDelta -> {
                if (mode == "bicyfl") {
                    if (action.isHome) homeScore = (homeScore + action.delta).coerceAtLeast(0)
                    else awayScore = (awayScore + action.delta).coerceAtLeast(0)
                } else {
                    if (action.isHome) ourRuns = (ourRuns + action.delta).coerceAtLeast(0)
                    else oppRuns = (oppRuns + action.delta).coerceAtLeast(0)
                }
                savedMsg = "🎙️ ${action.summary}"
            }
            is SidelineVoiceAction.UseTimeout -> {
                if (action.isHome) homeTimeouts = (homeTimeouts - 1).coerceAtLeast(0)
                else awayTimeouts = (awayTimeouts - 1).coerceAtLeast(0)
                savedMsg = "🎙️ ${action.summary}"
            }
            is SidelineVoiceAction.SetDown -> {
                down = if (action.down == -1) {
                    if (down >= 4) 1 else down + 1
                } else {
                    action.down.coerceIn(1, 4)
                }
                savedMsg = "🎙️ ${action.summary}"
            }
            is SidelineVoiceAction.DiamondCount -> {
                when (action.kind) {
                    "ball" -> {
                        pitchCount++
                        balls = if (balls >= 3) 0 else balls + 1
                    }
                    "strike" -> {
                        pitchCount++
                        if (strikes >= 2) {
                            strikes = 0; balls = 0
                            outs = if (outs >= 2) 0 else outs + 1
                        } else {
                            strikes++
                        }
                    }
                    "out" -> {
                        strikes = 0; balls = 0
                        outs = if (outs >= 2) 0 else outs + 1
                    }
                    "pitch" -> pitchCount++
                }
                savedMsg = "🎙️ ${action.summary}"
            }
            is SidelineVoiceAction.AdvancePeriod -> {
                if (mode == "bicyfl") quarterIdx = (quarterIdx + 1) % quarters.size
                else inning++
                savedMsg = "🎙️ ${action.summary}"
            }
            is SidelineVoiceAction.ResetGame -> {
                homeScore = 0; awayScore = 0; quarterIdx = 0; down = 1; homeTimeouts = 3; awayTimeouts = 3
                inning = 1; pitchCount = 0; balls = 0; strikes = 0; outs = 0; ourRuns = 0; oppRuns = 0
                savedMsg = "🎙️ ${action.summary}"
            }
            is SidelineVoiceAction.CoachingNote -> {
                val targetLane = if (mode == "bicyfl") "football" else playerLane
                val sub = if (mode == "bicyfl") "Coaching / Press Box" else if (playerLane == "aubree") "Softball" else "Baseball"
                gameNote = if (gameNote.isBlank()) action.text else "$gameNote · ${action.text}"
                viewModel.addFamilyItem(
                    lane = targetLane,
                    title = action.text,
                    subtag = sub,
                    dueDateIso = LocalDate.now().toString(),
                    notes = "Dictated via Sideline Voice Command",
                )
                savedMsg = "🎙️ ${action.summary}"
            }
            is SidelineVoiceAction.Unrecognized -> {
                savedMsg = "Heard \"${action.raw}\" — try 'Touchdown Home', 'Next Quarter', 'Strike', or 'Coaching note: ...'"
            }
        }
    }

    val voiceCommandLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val top = matches?.firstOrNull().orEmpty()
            if (top.isNotBlank()) {
                applySidelineVoiceTranscript(top)
            }
        }
    }

    CollapsibleBentoCard(
        title = "Sideline Scoreboard & Voice Commander",
        subtitle = "Hands-free BICYFL press-box voice triggers, coaching dictation & Diamond pitch counter",
        icon = Icons.Default.SportsFootball,
        badgeText = "Voice + Score",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    runCatching {
                        val promptText = if (mode == "bicyfl") {
                            "Say 'Touchdown Home', 'Next Quarter', or 'Coaching note: ...'"
                        } else {
                            "Say 'Strike', 'Ball', 'Run Home', 'Next Inning', or 'Note: ...'"
                        }
                        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
                        }
                        voiceCommandLauncher.launch(speechIntent)
                    }.onFailure {
                        savedMsg = "Pixel Voice Recognizer unavailable on this device."
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = com.geist.commandcenter.ui.theme.Forest800,
                    contentColor = androidx.compose.ui.graphics.Color.White,
                ),
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = com.geist.commandcenter.ui.theme.Gold400, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Voice Command", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            // Wave 5.4: 1-Tap Shareable Game-Day Broadcast Scoreboard PNG Card
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    if (mode == "bicyfl") {
                        com.geist.commandcenter.data.ScoreboardBroadcastExporter.renderAndShareScoreboardPng(
                            context = context,
                            sportTitle = "BICYFL Youth Football",
                            periodLabel = quarters[quarterIdx],
                            leftTeam = homeTeam.ifBlank { "Home" },
                            leftScore = homeScore,
                            rightTeam = awayTeam.ifBlank { "Visitor" },
                            rightScore = awayScore,
                            telemetryLine = "Down $down  ·  Timeouts: $homeTeam $homeTimeouts / $awayTeam $awayTimeouts",
                            highlightNote = gameNote,
                        )
                    } else {
                        val athlete = if (playerLane == "aubree") "Aubree · Fastpitch Softball" else "Chase · Youth Baseball"
                        com.geist.commandcenter.data.ScoreboardBroadcastExporter.renderAndShareScoreboardPng(
                            context = context,
                            sportTitle = athlete,
                            periodLabel = "Inning $inning",
                            leftTeam = "Home",
                            leftScore = ourRuns,
                            rightTeam = "Opponent",
                            rightScore = oppRuns,
                            telemetryLine = "Count $balls-$strikes  ·  $outs Out(s)  ·  Pitches: $pitchCount",
                            highlightNote = gameNote,
                        )
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = com.geist.commandcenter.ui.theme.Gold500,
                    contentColor = androidx.compose.ui.graphics.Color(0xFF0F241A),
                ),
            ) {
                Text("Share Score Card", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
            }

            if (diamondIntent != null) {
                TextButton(onClick = { runCatching { context.startActivity(diamondIntent) } }) {
                    Text("Diamond App →", fontWeight = FontWeight.Bold)
                }
            }
        }

        SegmentedPillRow(
            options = listOf(
                "bicyfl" to "BICYFL Football",
                "diamond" to "Softball / Baseball",
            ),
            selected = mode,
            onSelect = {
                mode = it
                savedMsg = ""
            },
        )

        if (mode == "bicyfl") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernTextField(homeTeam, { homeTeam = it }, "Home Team", Modifier.weight(1f))
                ModernTextField(awayTeam, { awayTeam = it }, "Away Team", Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Home Score Box
                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("$homeTeam (TO: $homeTimeouts)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        homeScore.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(6 to "+6", 1 to "+1", 2 to "+2", 3 to "+3", -1 to "-1").forEach { (pts, lbl) ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { homeScore = (homeScore + pts).coerceAtLeast(0) },
                            ) {
                                Text(
                                    lbl,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                    TextButton(onClick = { homeTimeouts = if (homeTimeouts > 0) homeTimeouts - 1 else 3 }) {
                        Text("Use Timeout ($homeTimeouts)")
                    }
                }

                // Away Score Box
                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("$awayTeam (TO: $awayTimeouts)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        awayScore.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(6 to "+6", 1 to "+1", 2 to "+2", 3 to "+3", -1 to "-1").forEach { (pts, lbl) ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { awayScore = (awayScore + pts).coerceAtLeast(0) },
                            ) {
                                Text(
                                    lbl,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                    TextButton(onClick = { awayTimeouts = if (awayTimeouts > 0) awayTimeouts - 1 else 3 }) {
                        Text("Use Timeout ($awayTimeouts)")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { quarterIdx = (quarterIdx + 1) % quarters.size },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Period: ${quarters[quarterIdx]}", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { down = if (down >= 4) 1 else down + 1 },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Down: ${down}st/nd/rd/th".take(9), fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = {
                        homeScore = 0; awayScore = 0; quarterIdx = 0; down = 1; homeTimeouts = 3; awayTimeouts = 3
                    }
                ) {
                    Text("Reset")
                }
            }

            ModernTextField(gameNote, { gameNote = it }, "Coaching / BICYFL Scorekeeping Notes", Modifier.fillMaxWidth())

            ExpressivePrimaryButton(
                text = "Save BICYFL Recap ($homeTeam $homeScore – $awayTeam $awayScore)",
                onClick = {
                    viewModel.addFamilyItem(
                        lane = "football",
                        title = "BICYFL Final: $homeTeam $homeScore – $awayTeam $awayScore (${quarters[quarterIdx]})",
                        subtag = "BICYFL Scorekeeping",
                        dueDateIso = LocalDate.now().toString(),
                        notes = gameNote,
                    )
                    savedMsg = "Saved BICYFL game recap to Youth Football & BICYFL lane!"
                },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            SegmentedPillRow(
                options = listOf("chase" to "Chase (Baseball)", "aubree" to "Aubree (Softball)"),
                selected = playerLane,
                onSelect = { playerLane = it },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("SCORE (INNING $inning)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Us $ourRuns – $oppRuns Opp",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { ourRuns++ }, shape = CircleShape) { Text("+Us") }
                        OutlinedButton(onClick = { oppRuns++ }, shape = CircleShape) { Text("+Opp") }
                        TextButton(onClick = { inning++ }) { Text("Inn +1") }
                    }
                }

                TonalListTile(modifier = Modifier.weight(1f)) {
                    Text("PITCHES: $pitchCount", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "B $balls · S $strikes · O $outs",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                pitchCount++
                                balls = if (balls >= 3) 0 else balls + 1
                            },
                            shape = CircleShape,
                        ) { Text("Ball") }
                        OutlinedButton(
                            onClick = {
                                pitchCount++
                                if (strikes >= 2) {
                                    strikes = 0; balls = 0
                                    outs = if (outs >= 2) 0 else outs + 1
                                } else {
                                    strikes++
                                }
                            },
                            shape = CircleShape,
                        ) { Text("Strike") }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePrimaryButton(
                    text = "Save Game Log to ${if (playerLane == "aubree") "Aubree" else "Chase"}",
                    onClick = {
                        val sport = if (playerLane == "aubree") "Softball" else "Baseball"
                        viewModel.addFamilyItem(
                            lane = playerLane,
                            title = "$sport Game: Us $ourRuns – $oppRuns (Inn $inning · $pitchCount pitches)",
                            subtag = sport,
                            dueDateIso = LocalDate.now().toString(),
                            notes = gameNote,
                        )
                        savedMsg = "Saved $sport game log!"
                    },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        inning = 1; pitchCount = 0; balls = 0; strikes = 0; outs = 0; ourRuns = 0; oppRuns = 0
                    }
                ) { Text("Reset") }
            }
        }

        if (savedMsg.isNotBlank()) {
            Text(
                text = savedMsg,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
