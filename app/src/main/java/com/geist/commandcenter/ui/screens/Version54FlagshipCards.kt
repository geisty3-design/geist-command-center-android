package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.AwayGameFieldDirectoryEngine
import com.geist.commandcenter.data.AwayGameFieldVenue
import com.geist.commandcenter.data.ClockOutWrapUpAndTomorrowPrepEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.FirstUnlockMorningBriefingEngine
import com.geist.commandcenter.data.MomAppointmentRide
import com.geist.commandcenter.data.MomRideAndTellDannyEngine
import com.geist.commandcenter.data.OffDayKiaDestination
import com.geist.commandcenter.data.OffDayKiaDestinationsEngine
import com.geist.commandcenter.data.PostSessionBlueCardLog
import com.geist.commandcenter.data.PostSessionBlueCardSummaryEngine
import com.geist.commandcenter.data.TellDannyTopic
import com.geist.commandcenter.ui.GeistTab
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.UUID

private fun copyV54Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

private fun launchMapsFrom19508(context: Context, destination: String) {
    val cleanDest = destination.trim().ifBlank { "Birdsboro, PA 19508" }
    val url = "https://www.google.com/maps/dir/?api=1&origin=" +
        Uri.encode("Birdsboro, PA 19508") +
        "&destination=" + Uri.encode(cleanDest)
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

// ============================================================================
// 1. TODAY SECTION: FIRST-UNLOCK MORNING BRIEFING CARD (AFTER 5:00 AM)
// ============================================================================

@Composable
fun FirstUnlockMorningBriefingCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onNavigateTab: (GeistTab) -> Unit,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val currentHour = remember { LocalTime.now().hour }
    val dismissedDate = state.settings[FirstUnlockMorningBriefingEngine.SETTINGS_KEY_DISMISSED_DATE]
    val shouldAutoExpand = FirstUnlockMorningBriefingEngine.shouldSurfaceMorningCard(
        todayIso = todayIso,
        currentHour24 = currentHour,
        dismissedDateIso = dismissedDate,
    )

    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val digest = remember(
        todayIso,
        state.clinics,
        state.shifts,
        state.vehicles,
        activeVehicleId,
        state.mbSessions,
        state.meritBadges,
        state.familyItems,
        state.journalEntries,
        state.settings,
    ) {
        FirstUnlockMorningBriefingEngine.buildDigest(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            vehicles = state.vehicles,
            activeVehicleId = activeVehicleId,
            mbSessions = state.mbSessions,
            meritBadges = state.meritBadges,
            familyItems = state.familyItems,
            journalEntries = state.journalEntries,
            settings = state.settings,
        )
    }

    CollapsibleBentoCard(
        title = "First-Unlock Morning Briefing",
        subtitle = digest.headline,
        badgeText = if (shouldAutoExpand) "Good Morning" else "Reviewed ✓",
        initiallyExpanded = shouldAutoExpand,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (digest.isWorkDayToday) "CLINIC & LEAVE-BY (19508)" else "OFF-DAY KIA & GARAGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = digest.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = digest.commuteOrKiaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RHYTHM · DINNER · TODAY'S DOCKET",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold500,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "• ${digest.guardrailLine}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "• ${digest.dinnerPlanLine}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "• ${digest.agendaLine}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        HopInCommuteManager.speakBriefing(context, digest.spokenScript)
                        Toast.makeText(context, "Reading morning briefing aloud…", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Speak Briefing", fontWeight = FontWeight.Bold)
                }

                if (!digest.morningAnchorDone) {
                    OutlinedButton(
                        onClick = { onNavigateTab(GeistTab.JOURNAL) },
                        shape = CircleShape,
                    ) {
                        Text("5-Prompt Morning Anchor", fontWeight = FontWeight.Bold)
                    }
                }

                if (shouldAutoExpand) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveSetting(
                                FirstUnlockMorningBriefingEngine.SETTINGS_KEY_DISMISSED_DATE,
                                todayIso,
                            )
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Got It Today")
                    }
                }
            }
        }
    }
}

// ============================================================================
// 2. WORK SECTION: CLOCK-OUT WRAP-UP & TOMORROW PREP PROMPT CARD
// ============================================================================

@Composable
fun ClockOutWrapUpAndTomorrowPrepCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val digest = remember(
        todayIso,
        state.clinics,
        state.shifts,
        state.timeEntries,
        state.settings,
    ) {
        ClockOutWrapUpAndTomorrowPrepEngine.buildDigest(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            settings = state.settings,
        )
    }

    val todayCompletedPunch = remember(state.timeEntries, todayIso) {
        state.timeEntries.firstOrNull { it.dateIso == todayIso && !it.isActive }
    }
    val todayShiftEntity = remember(state.shifts, todayIso) {
        state.shifts.firstOrNull { it.dateIso == todayIso }
    }
    val prepTargetDate = digest.nextShift?.dateIso ?: digest.tomorrowIso

    CollapsibleBentoCard(
        title = "Clock-Out Wrap-Up & Tomorrow Prep",
        subtitle = if (digest.isNextShiftTomorrow) {
            "Tomorrow: ${digest.nextClinicName} · Leave 19508 by ${digest.nextLeaveBy12h}"
        } else {
            "Today: ${String.format(Locale.US, "%.2f", digest.todayWorkedHours)}h (${CommuteMath.formatUsd(digest.todayTotalValueUsd)})"
        },
        badgeText = "${digest.prepChecklist.count { it.checked }}/${digest.prepChecklist.size} Prepped",
        initiallyExpanded = todayCompletedPunch != null && !digest.todayShiftMileageApplied,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "TODAY'S SHIFT WRAP-UP (${digest.todayClinicName.uppercase(Locale.US)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.2f hrs today (%.2f / 40.0h wk%s) · Pay %s + Mileage %s = %s",
                            digest.todayWorkedHours,
                            digest.weekWorkedHours,
                            if (digest.weekOvertimeHours > 0.0) String.format(Locale.US, ", %.2fh OT", digest.weekOvertimeHours) else "",
                            CommuteMath.formatUsd(digest.todayEstHourlyUsd),
                            CommuteMath.formatUsd(digest.todayEstMileageUsd),
                            CommuteMath.formatUsd(digest.todayTotalValueUsd),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!digest.hasLoggedShiftForToday && todayCompletedPunch != null) {
                            Button(
                                onClick = { viewModel.syncTimePunchToClinicShift(todayCompletedPunch) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            ) {
                                Text("Sync Punch to Shift Ledger", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        } else if (todayShiftEntity != null && !todayShiftEntity.mileageApplied) {
                            Button(
                                onClick = { viewModel.applyShiftMileage(todayShiftEntity) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            ) {
                                Text(
                                    "Apply +${String.format(Locale.US, "%.1f", todayShiftEntity.roundTripMiles)} mi to Kia Odometer",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (digest.isNextShiftTomorrow) {
                            "TOMORROW'S CLINIC PREP (${digest.tomorrowIso})"
                        } else if (digest.nextShift != null) {
                            "TOMORROW OFF · NEXT SHIFT (${digest.nextShift.dateIso})"
                        } else {
                            "TOMORROW'S SCHEDULE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold500,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = if (digest.nextShift != null) {
                            "${digest.nextClinicName} · Leave Birdsboro 19508 by ${digest.nextLeaveBy12h} (${CommuteMath.formatTime12h(digest.nextShift.startTime)}–${CommuteMath.formatTime12h(digest.nextShift.endTime)})"
                        } else {
                            "No upcoming Dermatology Partners shift logged yet"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = digest.nextProviderTraySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Evening Bag & Scrubs Lock-In",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                digest.prepChecklist.forEach { step ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val nextPipe = ClockOutWrapUpAndTomorrowPrepEngine.togglePrepCheck(
                                    state.settings[ClockOutWrapUpAndTomorrowPrepEngine.SETTINGS_KEY_PREP_PIPE],
                                    prepTargetDate,
                                    step.key,
                                )
                                viewModel.saveSetting(ClockOutWrapUpAndTomorrowPrepEngine.SETTINGS_KEY_PREP_PIPE, nextPipe)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = step.checked,
                            onCheckedChange = {
                                val nextPipe = ClockOutWrapUpAndTomorrowPrepEngine.togglePrepCheck(
                                    state.settings[ClockOutWrapUpAndTomorrowPrepEngine.SETTINGS_KEY_PREP_PIPE],
                                    prepTargetDate,
                                    step.key,
                                )
                                viewModel.saveSetting(ClockOutWrapUpAndTomorrowPrepEngine.SETTINGS_KEY_PREP_PIPE, nextPipe)
                            },
                        )
                        Text(
                            text = step.label,
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = if (step.checked) TextDecoration.LineThrough else null,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. DRIVING SECTION: OFF-DAY KIA SOUL FAMILY, CAMP & SIDELINE DESTINATIONS
// ============================================================================

@Composable
fun OffDayKiaDestinationsCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val customRaw = state.settings[OffDayKiaDestinationsEngine.SETTINGS_KEY_CUSTOM_STOPS]
    val fieldsRaw = state.settings[AwayGameFieldDirectoryEngine.SETTINGS_KEY]
    val destinations = remember(customRaw, fieldsRaw) {
        OffDayKiaDestinationsEngine.mergedDestinations(customRaw, fieldsRaw)
    }

    var filterCat by remember { mutableStateOf("ALL") }
    var newName by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var newMiles by remember { mutableStateOf("12.0") }
    var newNotes by remember { mutableStateOf("") }

    val filtered = remember(destinations, filterCat) {
        if (filterCat == "ALL") destinations
        else destinations.filter { it.category == filterCat }
    }

    CollapsibleBentoCard(
        title = "2023 Kia Soul · Off-Day Camp & Family Destinations",
        subtitle = "Synced to your Kia Soul Android Auto screen on non-clinic days",
        badgeText = "${destinations.size} Stops",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("ALL", "Scouting Camp", "Sideline Field", "Family & Park", "Custom").forEach { cat ->
                    FilterChip(
                        selected = filterCat == cat,
                        onClick = { filterCat = cat },
                        label = { Text(cat) },
                    )
                }
            }

            filtered.forEach { stop ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${stop.category.uppercase(Locale.US)} · ~${stop.roundTripMilesFrom19508} mi RT",
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold500,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = stop.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            if (stop.address.isNotBlank()) {
                                Text(
                                    text = stop.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (stop.notes.isNotBlank()) {
                                Text(
                                    text = stop.notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    launchMapsFrom19508(context, stop.address.ifBlank { stop.name })
                                }
                            ) {
                                Icon(Icons.Default.Map, contentDescription = "Navigate", tint = MaterialTheme.colorScheme.primary)
                            }
                            if (!stop.isBuiltIn) {
                                IconButton(
                                    onClick = {
                                        val remaining = OffDayKiaDestinationsEngine.parseCustomStops(customRaw)
                                            .filterNot { it.id == stop.id }
                                        viewModel.saveSetting(
                                            OffDayKiaDestinationsEngine.SETTINGS_KEY_CUSTOM_STOPS,
                                            OffDayKiaDestinationsEngine.encodeCustomStops(remaining),
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove stop")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Text(
                text = "Pin Custom Off-Day Destination to Kia Screen",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = "Place / Camp / Relative",
                    modifier = Modifier.weight(1.2f),
                )
                ModernTextField(
                    value = newMiles,
                    onValueChange = { newMiles = it },
                    label = "1-Way mi",
                    modifier = Modifier.weight(0.7f),
                )
            }
            ModernTextField(
                value = newAddress,
                onValueChange = { newAddress = it },
                label = "Address or Town (for Google Maps / Kia Nav)",
                modifier = Modifier.fillMaxWidth(),
            )
            ModernTextField(
                value = newNotes,
                onValueChange = { newNotes = it },
                label = "Gate / Parking / Notes (optional)",
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (newName.isBlank()) return@Button
                    val current = OffDayKiaDestinationsEngine.parseCustomStops(customRaw)
                    val added = OffDayKiaDestination(
                        id = UUID.randomUUID().toString(),
                        name = newName.trim(),
                        category = "Custom",
                        address = newAddress.trim(),
                        oneWayMilesFrom19508 = newMiles.toDoubleOrNull() ?: 10.0,
                        notes = newNotes.trim(),
                        isBuiltIn = false,
                    )
                    viewModel.saveSetting(
                        OffDayKiaDestinationsEngine.SETTINGS_KEY_CUSTOM_STOPS,
                        OffDayKiaDestinationsEngine.encodeCustomStops(listOf(added) + current),
                    )
                    newName = ""
                    newAddress = ""
                    newNotes = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save to Off-Day Kia & Android Auto", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 4. FAMILY -> SPORTS: AWAY-GAME FIELD & STADIUM DIRECTORY CARD
// ============================================================================

@Composable
fun AwayGameFieldDirectoryCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val raw = state.settings[AwayGameFieldDirectoryEngine.SETTINGS_KEY]
    val venues = remember(raw) { AwayGameFieldDirectoryEngine.parseVenues(raw) }

    var sportFilter by remember { mutableStateOf("ALL") }
    var vName by remember { mutableStateOf("") }
    var vSport by remember { mutableStateOf(AwayGameFieldDirectoryEngine.SPORT_TAGS.first()) }
    var vAddress by remember { mutableStateOf("") }
    var vFieldNo by remember { mutableStateOf("") }
    var vParking by remember { mutableStateOf("") }
    var vChairs by remember { mutableStateOf("") }
    var vMiles by remember { mutableStateOf("10.0") }

    val filtered = remember(venues, sportFilter) {
        if (sportFilter == "ALL") venues else venues.filter { it.sportTag == sportFilter }
    }

    CollapsibleBentoCard(
        title = "Away-Game Field & Stadium Directory",
        subtitle = "GPS, Field #, Parking Tips & Chair/Canopy Rules (Synced with Alyssa)",
        badgeText = "${venues.size} Fields",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (listOf("ALL") + AwayGameFieldDirectoryEngine.SPORT_TAGS).forEach { tag ->
                    FilterChip(
                        selected = sportFilter == tag,
                        onClick = { sportFilter = tag },
                        label = { Text(tag) },
                    )
                }
            }

            filtered.forEach { venue ->
                TonalListTile {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${venue.sportTag.uppercase(Locale.US)}${if (venue.fieldNumber.isNotBlank()) " · ${venue.fieldNumber}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold500,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = venue.venueName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        launchMapsFrom19508(context, venue.addressOrTown.ifBlank { venue.venueName })
                                    }
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = "Route to Field", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = {
                                        val shareText = buildString {
                                            append("${venue.venueName} (${venue.sportTag})")
                                            if (venue.fieldNumber.isNotBlank()) append(" — ${venue.fieldNumber}")
                                            if (venue.addressOrTown.isNotBlank()) append("\nGPS: ${venue.addressOrTown}")
                                            if (venue.parkingTip.isNotBlank()) append("\nParking: ${venue.parkingTip}")
                                            if (venue.chairCanopyRule.isNotBlank()) append("\nSideline: ${venue.chairCanopyRule}")
                                        }
                                        copyV54Clip(context, "Field Pin", shareText)
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Carpool Pin")
                                }
                                IconButton(
                                    onClick = {
                                        val next = venues.filterNot { it.id == venue.id }
                                        viewModel.saveSetting(
                                            AwayGameFieldDirectoryEngine.SETTINGS_KEY,
                                            AwayGameFieldDirectoryEngine.encodeVenues(next),
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Field")
                                }
                            }
                        }
                        if (venue.addressOrTown.isNotBlank()) {
                            Text(
                                text = "📍 ${venue.addressOrTown} (~${venue.estOneWayMiles} mi from 19508)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (venue.parkingTip.isNotBlank()) {
                            Text(
                                text = "🅿️ Parking: ${venue.parkingTip}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (venue.chairCanopyRule.isNotBlank()) {
                            Text(
                                text = "🪑 Chairs / Canopy: ${venue.chairCanopyRule}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            HorizontalDivider()
            Text(
                text = "Add Away Complex / Stadium",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AwayGameFieldDirectoryEngine.SPORT_TAGS.forEach { tag ->
                    FilterChip(
                        selected = vSport == tag,
                        onClick = { vSport = tag },
                        label = { Text(tag) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = vName,
                    onValueChange = { vName = it },
                    label = "Complex / Stadium Name",
                    modifier = Modifier.weight(1.2f),
                )
                ModernTextField(
                    value = vFieldNo,
                    onValueChange = { vFieldNo = it },
                    label = "Field / Diamond #",
                    modifier = Modifier.weight(0.8f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = vAddress,
                    onValueChange = { vAddress = it },
                    label = "Address or Town",
                    modifier = Modifier.weight(1.3f),
                )
                ModernTextField(
                    value = vMiles,
                    onValueChange = { vMiles = it },
                    label = "1-Way mi",
                    modifier = Modifier.weight(0.6f),
                )
            }
            ModernTextField(
                value = vParking,
                onValueChange = { vParking = it },
                label = "Parking Lot Tip (e.g. Upper lot behind 3B)",
                modifier = Modifier.fillMaxWidth(),
            )
            ModernTextField(
                value = vChairs,
                onValueChange = { vChairs = it },
                label = "Chairs / Bleachers / Canopy Note",
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (vName.isBlank()) return@Button
                    val created = AwayGameFieldVenue(
                        id = UUID.randomUUID().toString(),
                        venueName = vName.trim(),
                        sportTag = vSport,
                        addressOrTown = vAddress.trim(),
                        fieldNumber = vFieldNo.trim(),
                        parkingTip = vParking.trim(),
                        chairCanopyRule = vChairs.trim(),
                        estOneWayMiles = vMiles.toDoubleOrNull() ?: 10.0,
                    )
                    viewModel.saveSetting(
                        AwayGameFieldDirectoryEngine.SETTINGS_KEY,
                        AwayGameFieldDirectoryEngine.encodeVenues(listOf(created) + venues),
                    )
                    vName = ""
                    vAddress = ""
                    vFieldNo = ""
                    vParking = ""
                    vChairs = ""
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Field to Sports & Kia Directory", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 5. SCOUTING -> 18 BADGES: POST-SESSION SUMMARY & BLUE CARD SENDER (YPT 2-DEEP)
// ============================================================================

@Composable
fun PostSessionBlueCardSenderCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val badges = state.meritBadges
    val firstBadge = badges.firstOrNull()
    val recentSession = state.mbSessions.sortedByDescending { it.dateIso }.firstOrNull()

    var selectedBadgeId by remember(recentSession?.badgeId, firstBadge?.id) {
        mutableStateOf(recentSession?.badgeId ?: firstBadge?.id ?: "first-aid")
    }
    val selectedBadge = badges.firstOrNull { it.id == selectedBadgeId } ?: firstBadge
    val prereqOptions = remember(selectedBadge?.prerequisitesPipe) {
        selectedBadge?.prerequisitesList().orEmpty()
    }

    var scoutName by remember(recentSession?.scoutName) {
        mutableStateOf(recentSession?.scoutName ?: "")
    }
    var troopLabel by remember { mutableStateOf("Troop ") }
    var sessionDate by remember(recentSession?.dateIso) {
        mutableStateOf(recentSession?.dateIso ?: LocalDate.now().toString())
    }
    var sessionFormat by remember(recentSession?.format) {
        mutableStateOf(recentSession?.format ?: "In-Person")
    }
    var statusLabel by remember { mutableStateOf("Partial") } // Partial | Completed
    var checkedPrereqs by remember(selectedBadgeId) { mutableStateOf(setOf<String>()) }
    var completedText by remember { mutableStateOf("") }
    var remainingText by remember { mutableStateOf("") }
    var nextStepNote by remember { mutableStateOf("") }

    val history = remember(state.settings[PostSessionBlueCardSummaryEngine.SETTINGS_KEY_HISTORY]) {
        PostSessionBlueCardSummaryEngine.parseHistory(
            state.settings[PostSessionBlueCardSummaryEngine.SETTINGS_KEY_HISTORY]
        )
    }

    val autoDoneSummary = remember(checkedPrereqs, completedText) {
        listOf(
            if (checkedPrereqs.isNotEmpty()) checkedPrereqs.joinToString("; ") else "",
            completedText.trim(),
        ).filter { it.isNotBlank() }.joinToString("; ")
    }
    val autoRemSummary = remember(prereqOptions, checkedPrereqs, remainingText, statusLabel) {
        if (statusLabel == "Completed") {
            "All requirements completed"
        } else {
            val unchecked = prereqOptions.filterNot { checkedPrereqs.contains(it) }
            listOf(
                if (unchecked.isNotEmpty() && checkedPrereqs.isNotEmpty()) unchecked.joinToString("; ") else "",
                remainingText.trim(),
            ).filter { it.isNotBlank() }.joinToString("; ")
        }
    }

    val previewMessage = remember(
        scoutName,
        troopLabel,
        selectedBadge?.name,
        selectedBadge?.isEagle,
        sessionDate,
        sessionFormat,
        statusLabel,
        autoDoneSummary,
        autoRemSummary,
        nextStepNote,
    ) {
        PostSessionBlueCardSummaryEngine.buildYptBlueCardSummary(
            scoutFirstName = scoutName,
            troopLabel = troopLabel,
            badgeName = selectedBadge?.name ?: "Merit Badge",
            isEagleRequired = selectedBadge?.isEagle == true,
            sessionDateIso = sessionDate,
            sessionFormat = sessionFormat,
            statusLabel = statusLabel,
            completedReqs = autoDoneSummary,
            remainingReqs = autoRemSummary,
            nextStepNote = nextStepNote,
        )
    }

    CollapsibleBentoCard(
        title = "Post-Session Summary & Blue Card Sender",
        subtitle = "Scouting America YPT 2-Deep progress note (Parent + Unit Leader copy)",
        badgeText = statusLabel,
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.mbSessions.isNotEmpty()) {
                Text(
                    text = "Quick-Fill from Scheduled Session",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.mbSessions.sortedByDescending { it.dateIso }.take(5).forEach { sess ->
                        val bName = badges.firstOrNull { it.id == sess.badgeId }?.name ?: sess.badgeId
                        FilterChip(
                            selected = scoutName == sess.scoutName && selectedBadgeId == sess.badgeId,
                            onClick = {
                                selectedBadgeId = sess.badgeId
                                scoutName = sess.scoutName
                                sessionDate = sess.dateIso
                                sessionFormat = sess.format
                            },
                            label = { Text("${sess.scoutName} · $bName (${sess.dateIso})") },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                badges.forEach { badge ->
                    FilterChip(
                        selected = badge.id == selectedBadgeId,
                        onClick = { selectedBadgeId = badge.id },
                        label = { Text(badge.name) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModernTextField(
                    value = scoutName,
                    onValueChange = { scoutName = it },
                    label = "Scout First Name & Initial",
                    modifier = Modifier.weight(1.1f),
                )
                ModernTextField(
                    value = troopLabel,
                    onValueChange = { troopLabel = it },
                    label = "Troop #",
                    modifier = Modifier.weight(0.9f),
                )
            }

            SegmentedPillRow(
                options = listOf(
                    "Partial" to "Partial Blue Card",
                    "Completed" to "Badge Completed ✓",
                ),
                selected = statusLabel,
                onSelect = { statusLabel = it },
            )

            if (prereqOptions.isNotEmpty()) {
                Text(
                    text = "Tap Key Prerequisites Verified Today",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    prereqOptions.forEach { req ->
                        val isChecked = checkedPrereqs.contains(req)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    checkedPrereqs = if (isChecked) checkedPrereqs - req else checkedPrereqs + req
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = {
                                    checkedPrereqs = if (isChecked) checkedPrereqs - req else checkedPrereqs + req
                                },
                            )
                            Text(req, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            ModernTextField(
                value = completedText,
                onValueChange = { completedText = it },
                label = "Additional Requirements Completed Today (e.g. Req 1, 2a–c, 4)",
                modifier = Modifier.fillMaxWidth(),
            )
            if (statusLabel == "Partial") {
                ModernTextField(
                    value = remainingText,
                    onValueChange = { remainingText = it },
                    label = "Remaining Requirements for Next Session",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ModernTextField(
                value = nextStepNote,
                onValueChange = { nextStepNote = it },
                label = "Next Step / Follow-Up Note (optional)",
                modifier = Modifier.fillMaxWidth(),
            )

            TonalListTile {
                Text(
                    text = previewMessage,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            fun recordToHistory() {
                val entry = PostSessionBlueCardLog(
                    id = UUID.randomUUID().toString(),
                    dateIso = sessionDate,
                    badgeId = selectedBadgeId,
                    badgeName = selectedBadge?.name ?: selectedBadgeId,
                    scoutFirstName = scoutName.ifBlank { "Scout" },
                    troopLabel = troopLabel.ifBlank { "Unit" },
                    statusLabel = statusLabel,
                    completedReqsSummary = autoDoneSummary.ifBlank { "Session logged" },
                    remainingReqsSummary = autoRemSummary,
                )
                viewModel.saveSetting(
                    PostSessionBlueCardSummaryEngine.SETTINGS_KEY_HISTORY,
                    PostSessionBlueCardSummaryEngine.encodeHistory(listOf(entry) + history),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        copyV54Clip(context, "YPT Blue Card Summary", previewMessage)
                        recordToHistory()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy YPT Summary", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        recordToHistory()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "Merit Badge Update (${selectedBadge?.name ?: "Scouting"}) — ${scoutName.ifBlank { "Scout" }} [Parent & Unit Leader Copy]",
                            )
                            putExtra(Intent.EXTRA_TEXT, previewMessage)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(sendIntent, "Send YPT 2-Deep Blue Card Summary"))
                        }
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share / Email", fontWeight = FontWeight.Bold)
                }
            }

            if (history.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "Recent Blue Card Summaries Sent (${history.size})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
                history.take(3).forEach { log ->
                    Text(
                        text = "• ${log.dateIso} · ${log.scoutFirstName} (${log.troopLabel}) — ${log.badgeName} [${log.statusLabel}]",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ============================================================================
// 6. FAMILY -> MOM & DANNY: MOM APPOINTMENT RIDE TRACKER & "TELL DANNY" QUEUE
// ============================================================================

@Composable
fun MomRideAndTellDannyQueueCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val momRaw = state.settings[MomRideAndTellDannyEngine.SETTINGS_KEY_MOM_RIDES]
    val dannyRaw = state.settings[MomRideAndTellDannyEngine.SETTINGS_KEY_DANNY_QUEUE]
    val momRides = remember(momRaw) { MomRideAndTellDannyEngine.parseMomRides(momRaw) }
    val dannyTopics = remember(dannyRaw) { MomRideAndTellDannyEngine.parseDannyQueue(dannyRaw) }

    var activeTab by remember { mutableStateOf("mom") } // mom | danny

    // Mom appointment draft
    var mDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var mTime by remember { mutableStateOf("10:00 AM") }
    var mTitle by remember { mutableStateOf("") }
    var mLoc by remember { mutableStateOf("") }
    var mDriver by remember { mutableStateOf("Chad") }
    var mBuffer by remember { mutableStateOf("20") }

    // Tell Danny draft
    var dCat by remember { mutableStateOf(MomRideAndTellDannyEngine.DANNY_CATEGORIES.first()) }
    var dTopic by remember { mutableStateOf("") }

    val openMomCount = momRides.count { !it.completed }
    val openDannyCount = dannyTopics.count { !it.discussed }

    CollapsibleBentoCard(
        title = "Mom (Donna) Rides & \"Tell Danny\" Queue",
        subtitle = "Shared ride assignments + South Carolina brother catch-up topics",
        badgeText = "$openMomCount Mom · $openDannyCount Danny",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "mom" to "Mom Rides ($openMomCount)",
                    "danny" to "Tell Danny ($openDannyCount)",
                ),
                selected = activeTab,
                onSelect = { activeTab = it },
            )

            if (activeTab == "mom") {
                if (momRides.isEmpty()) {
                    Text(
                        text = "No upcoming rides logged for Mom (Donna). Add medical appointments, pharmacy runs, or household pickups below so you and Alyssa always see who's driving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    momRides.forEach { ride ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = ride.completed,
                                    onCheckedChange = { done ->
                                        val next = momRides.map { if (it.id == ride.id) it.copy(completed = done) else it }
                                        viewModel.saveSetting(
                                            MomRideAndTellDannyEngine.SETTINGS_KEY_MOM_RIDES,
                                            MomRideAndTellDannyEngine.encodeMomRides(next),
                                        )
                                    },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ride.dateIso} · ${ride.timeLabel} · Driver: ${ride.driverAssigned} (${ride.pickupBufferMin}m pickup buffer)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Gold500,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = ride.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = if (ride.completed) TextDecoration.LineThrough else null,
                                    )
                                    if (ride.location.isNotBlank()) {
                                        Text(
                                            text = ride.location,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row {
                                    if (ride.location.isNotBlank()) {
                                        IconButton(onClick = { launchMapsFrom19508(context, ride.location) }) {
                                            Icon(Icons.Default.Map, contentDescription = "Route", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val next = momRides.filterNot { it.id == ride.id }
                                            viewModel.saveSetting(
                                                MomRideAndTellDannyEngine.SETTINGS_KEY_MOM_RIDES,
                                                MomRideAndTellDannyEngine.encodeMomRides(next),
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DatePickerPill(
                        label = "Date",
                        dateIso = mDate,
                        onDateSelected = { mDate = it },
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = mTime,
                        onValueChange = { mTime = it },
                        label = "Time",
                        modifier = Modifier.weight(0.9f),
                    )
                }
                ModernTextField(
                    value = mTitle,
                    onValueChange = { mTitle = it },
                    label = "Appointment / Errand (e.g. Reading Hospital Lab / Rx)",
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = mLoc,
                        onValueChange = { mLoc = it },
                        label = "Office / Address",
                        modifier = Modifier.weight(1.3f),
                    )
                    ModernTextField(
                        value = mBuffer,
                        onValueChange = { mBuffer = it },
                        label = "Buffer m",
                        modifier = Modifier.weight(0.6f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MomRideAndTellDannyEngine.DRIVER_OPTIONS.forEach { drv ->
                        FilterChip(
                            selected = mDriver == drv,
                            onClick = { mDriver = drv },
                            label = { Text("Driver: $drv") },
                        )
                    }
                }
                Button(
                    onClick = {
                        if (mTitle.isBlank()) return@Button
                        val added = MomAppointmentRide(
                            id = UUID.randomUUID().toString(),
                            dateIso = mDate.ifBlank { LocalDate.now().toString() },
                            timeLabel = mTime.ifBlank { "10:00 AM" },
                            title = mTitle.trim(),
                            location = mLoc.trim(),
                            driverAssigned = mDriver,
                            pickupBufferMin = mBuffer.toIntOrNull() ?: 20,
                            completed = false,
                        )
                        viewModel.saveSetting(
                            MomRideAndTellDannyEngine.SETTINGS_KEY_MOM_RIDES,
                            MomRideAndTellDannyEngine.encodeMomRides(listOf(added) + momRides),
                        )
                        mTitle = ""
                        mLoc = ""
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Mom's Ride (Syncs with Alyssa)", fontWeight = FontWeight.Bold)
                }
            } else {
                if (dannyTopics.isEmpty()) {
                    Text(
                        text = "Jot down kids' rank wins, BICYFL/softball highlights, or Philly sports takes during the week so they're right in front of you when you call Danny in South Carolina.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    dannyTopics.forEach { item ->
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = item.discussed,
                                    onCheckedChange = { done ->
                                        val next = dannyTopics.map { if (it.id == item.id) it.copy(discussed = done) else it }
                                        viewModel.saveSetting(
                                            MomRideAndTellDannyEngine.SETTINGS_KEY_DANNY_QUEUE,
                                            MomRideAndTellDannyEngine.encodeDannyQueue(next),
                                        )
                                    },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.category.uppercase(Locale.US)} · Added ${item.addedDateIso}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Gold500,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = item.topicText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (item.discussed) TextDecoration.LineThrough else null,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val next = dannyTopics.filterNot { it.id == item.id }
                                        viewModel.saveSetting(
                                            MomRideAndTellDannyEngine.SETTINGS_KEY_DANNY_QUEUE,
                                            MomRideAndTellDannyEngine.encodeDannyQueue(next),
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove topic")
                                }
                            }
                        }
                    }

                    if (openDannyCount > 0) {
                        OutlinedButton(
                            onClick = {
                                val allDone = dannyTopics.map { it.copy(discussed = true) }
                                viewModel.saveSetting(
                                    MomRideAndTellDannyEngine.SETTINGS_KEY_DANNY_QUEUE,
                                    MomRideAndTellDannyEngine.encodeDannyQueue(allDone),
                                )
                                viewModel.saveSetting("dannyLastContact", LocalDate.now().toString())
                                Toast.makeText(context, "Logged Danny catch-up call today!", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark All Shared & Stamp Danny Call Today", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MomRideAndTellDannyEngine.DANNY_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = dCat == cat,
                            onClick = { dCat = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                ModernTextField(
                    value = dTopic,
                    onValueChange = { dTopic = it },
                    label = "Add \"Tell Danny\" Topic (e.g. Aubree's band show / Eagles game)",
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (dTopic.isBlank()) return@Button
                        val added = TellDannyTopic(
                            id = UUID.randomUUID().toString(),
                            addedDateIso = LocalDate.now().toString(),
                            category = dCat,
                            topicText = dTopic.trim(),
                            discussed = false,
                        )
                        viewModel.saveSetting(
                            MomRideAndTellDannyEngine.SETTINGS_KEY_DANNY_QUEUE,
                            MomRideAndTellDannyEngine.encodeDannyQueue(listOf(added) + dannyTopics),
                        )
                        dTopic = ""
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Queue for Next Call with Danny", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
