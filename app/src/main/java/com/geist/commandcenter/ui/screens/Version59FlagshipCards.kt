package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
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
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.BedtimePlannerPrefs
import com.geist.commandcenter.data.DowntimeTrophyAndWatchlistEngine
import com.geist.commandcenter.data.DualKiaRoadsideAndTireKitEngine
import com.geist.commandcenter.data.EagleServiceProjectPlannerEngine
import com.geist.commandcenter.data.FamilyHealthPrepItem
import com.geist.commandcenter.data.FamilyPhysicalsAndHealthPrepEngine
import com.geist.commandcenter.data.KittatinnyOaAndServiceHoursEngine
import com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine
import com.geist.commandcenter.data.PhillyMustWatchItem
import com.geist.commandcenter.data.TravelClinicLunchAndBreakSpotEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TimePickerPill
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyV59Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. TOMORROW'S OFFICE SLEEP & BEDTIME PLANNER CARD
// ============================================================================

@Composable
fun NextDayOfficeBedtimePlannerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initiallyExpanded: Boolean = false,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY]
    val prefs = remember(rawJson, todayIso) {
        NextDayOfficeBedtimePlannerEngine.parsePrefs(rawJson, todayIso)
    }

    var previewClinicId by remember { mutableStateOf("") } // "" = auto tomorrow shift
    var previewStart24 by remember { mutableStateOf("") }

    val plan = remember(
        todayIso,
        state.clinics,
        state.shifts,
        state.mbSessions,
        state.councilEvents,
        prefs,
        previewClinicId,
        previewStart24,
    ) {
        NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            mbSessions = state.mbSessions,
            councilEvents = state.councilEvents,
            prefs = prefs,
            previewClinicIdOverride = previewClinicId.takeIf { it.isNotBlank() },
            previewStart24Override = previewStart24.takeIf { it.isNotBlank() },
        )
    }

    fun persist(next: BedtimePlannerPrefs) {
        viewModel.saveSetting(
            NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY,
            NextDayOfficeBedtimePlannerEngine.encodePrefs(next),
        )
    }

    val quickRotationIds = remember {
        listOf(
            "exeter",
            "wyomissing",
            "pottstown",
            "douglassville",
            "kutztown",
            "macungie",
            "schnecksville",
            "lancaster",
            "lewisburg",
            "hanover",
        )
    }

    CollapsibleBentoCard(
        title = "Tomorrow's Office Bedtime & Wake Planner",
        subtitle = "${plan.headlineLabel} · Bed ${plan.bedtime12h} · Wake ${plan.wakeAlarm12h} · Leave ${plan.leaveBy12h}",
        badgeText = "Bed ${plan.bedtime12h}",
        initiallyExpanded = initiallyExpanded,
    ) {
        // Primary Tonight's Timeline Banner
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Forest800,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = plan.headlineLabel.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", plan.targetSleepHours)}h · ${plan.sleepCyclesLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = "Best Time to Go to Bed",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Text(
                            text = plan.bedtime12h,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Gold400,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Wake-Up Alarm",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Text(
                            text = plan.wakeAlarm12h,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Screens Off: ${plan.windDown12h}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Text(
                        text = if (plan.clinicId.isNotBlank()) {
                            "Leave 19508: ${plan.leaveBy12h} (${plan.driveMinutes}m drive)"
                        } else {
                            "Caffeine Cutoff: ${plan.caffeineCutoff12h}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Gold400,
                    )
                }

                if (plan.clinicId.isNotBlank()) {
                    Text(
                        text = "Shift Start ${plan.shiftStart12h} · ${String.format(Locale.US, "%.1f", plan.roundTripMiles)} mi RT · Caffeine cutoff ${plan.caffeineCutoff12h}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }
        }

        // Sleep Target & Prep Controls
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Sleep Goal & Morning Prep Window",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(7.0 to "7.0h", 7.5 to "7.5h (5 Cycles)", 8.0 to "8.0h", 8.5 to "8.5h").forEach { (hrs, lbl) ->
                    FilterChip(
                        selected = kotlin.math.abs(prefs.targetSleepHours - hrs) < 0.05,
                        onClick = { persist(prefs.copy(targetSleepHours = hrs)) },
                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Morning Prep: ${prefs.morningPrepMinutes}m",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(
                        onClick = { persist(prefs.copy(morningPrepMinutes = (prefs.morningPrepMinutes - 5).coerceAtLeast(15))) },
                        shape = CircleShape,
                    ) { Text("-5m", style = MaterialTheme.typography.labelSmall) }
                    OutlinedButton(
                        onClick = { persist(prefs.copy(morningPrepMinutes = (prefs.morningPrepMinutes + 5).coerceAtMost(120))) },
                        shape = CircleShape,
                    ) { Text("+5m", style = MaterialTheme.typography.labelSmall) }
                }

                FilterChip(
                    selected = prefs.winterFrostBufferMinutes > 0,
                    onClick = {
                        val nextFrost = if (prefs.winterFrostBufferMinutes > 0) 0 else 15
                        persist(prefs.copy(winterFrostBufferMinutes = nextFrost))
                    },
                    label = { Text("❄️ +15m Frost", style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        // What-If Any Office Selector (check bedtime for Lewisburg, Lancaster, Exeter, etc.)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Office Location (Auto Tomorrow or Preview Any Clinic)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (previewClinicId.isNotBlank() || previewStart24.isNotBlank()) {
                    Text(
                        text = "Reset to Tomorrow",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            previewClinicId = ""
                            previewStart24 = ""
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = previewClinicId.isBlank(),
                    onClick = { previewClinicId = "" },
                    label = { Text("Auto (Tomorrow)", style = MaterialTheme.typography.labelSmall) },
                )
                val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
                val orderedClinics = remember(state.clinics) {
                    val core = quickRotationIds.mapNotNull { clinicMap[it] }
                    val rest = state.clinics.filter { it.id !in quickRotationIds }.sortedBy { it.name }
                    core + rest
                }
                orderedClinics.forEach { clinic ->
                    FilterChip(
                        selected = previewClinicId == clinic.id,
                        onClick = { previewClinicId = clinic.id },
                        label = {
                            Text(
                                "${clinic.name} (${clinic.estDriveMinutes}m)",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
            }

            if (plan.clinicId.isNotBlank()) {
                TimePickerPill(
                    label = "Shift Start Time Override",
                    time24 = previewStart24.ifBlank { plan.shiftStart24 },
                    onTimeSelected = { previewStart24 = it },
                )
            }
        }

        // Night-Before Readiness Checklist
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Tonight's Pre-Bedtime Prep (${plan.prepChecklistDoneCount}/4)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                listOf(
                    Triple("Scrubs, Badge & Stethoscope Laid Out", prefs.scrubsReady) { v: Boolean ->
                        persist(prefs.copy(scrubsReady = v))
                    },
                    Triple("30-Min Lunch Cooler, Coffee & Water Packed", prefs.lunchPacked) { v: Boolean ->
                        persist(prefs.copy(lunchPacked = v))
                    },
                    Triple("2023 Kia Soul Keys & Fuel Checked", prefs.kiaKeysFuelReady) { v: Boolean ->
                        persist(prefs.copy(kiaKeysFuelReady = v))
                    },
                    Triple("Pixel Phone & Pixel Watch 4 Charging", prefs.devicesCharging) { v: Boolean ->
                        persist(prefs.copy(devicesCharging = v))
                    },
                ).forEach { (label, checked, onToggle) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(!checked) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { onToggle(it) })
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                        )
                    }
                }
            }
        }

        // 1-Tap Set Pixel Wake-Up Alarm + Copy Plan
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, plan.wakeHour24)
                        putExtra(AlarmClock.EXTRA_MINUTES, plan.wakeMinute)
                        putExtra(
                            AlarmClock.EXTRA_MESSAGE,
                            if (plan.clinicId.isNotBlank()) {
                                "Derm Shift — ${plan.officeName} (Leave ${plan.leaveBy12h})"
                            } else {
                                "Geist Morning Wake (${plan.headlineLabel})"
                            },
                        )
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            Toast.makeText(context, "Clock alarm app unavailable", Toast.LENGTH_SHORT).show()
                        }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Alarm, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Set ${plan.wakeAlarm12h} Alarm", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { copyV59Clip(context, "Bedtime Plan", plan.summaryShareText) },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// ============================================================================
// 2. KITTATINNY LODGE #5 (OA) & SCOUTING SERVICE HOURS VAULT CARD
// ============================================================================

@Composable
fun KittatinnyOaAndServiceHoursCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[KittatinnyOaAndServiceHoursEngine.SETTINGS_KEY]
    val vault = remember(rawJson) { KittatinnyOaAndServiceHoursEngine.parseState(rawJson) }
    var selectedMemberId by remember { mutableStateOf("aubree") }
    val activeMember = vault.members.firstOrNull { it.memberId == selectedMemberId } ?: vault.members.first()

    var exactGenDraft by remember(activeMember.memberId, activeMember.generalServiceHours) {
        mutableStateOf(String.format(Locale.US, "%.1f", activeMember.generalServiceHours))
    }
    var exactConsDraft by remember(activeMember.memberId, activeMember.conservationHours) {
        mutableStateOf(String.format(Locale.US, "%.1f", activeMember.conservationHours))
    }
    var showExactEditor by remember { mutableStateOf(false) }

    fun persist(next: com.geist.commandcenter.data.KittatinnyOaVaultState) {
        viewModel.saveSetting(
            KittatinnyOaAndServiceHoursEngine.SETTINGS_KEY,
            KittatinnyOaAndServiceHoursEngine.encodeState(next),
        )
    }

    val familyTotalHours = vault.members.sumOf { it.totalServiceHours }

    CollapsibleBentoCard(
        title = "Kittatinny Lodge #5 (OA) & Service Hours",
        subtitle = "Hawk Mountain Council #528 · Editable general & conservation service hours (Chad, Aubree & Chase)",
        badgeText = "${String.format(Locale.US, "%.1f", familyTotalHours)}h total",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = vault.members.map { it.memberId to "${it.name} (${it.totalServiceHours}h)" },
            selected = activeMember.memberId,
            onSelect = { selectedMemberId = it },
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                    Column {
                        Text(activeMember.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(activeMember.roleLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusCapsule(text = activeMember.oaHonor)
                }

                // OA Honor Selector
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KittatinnyOaAndServiceHoursEngine.OA_HONOR_OPTIONS.forEach { honor ->
                        FilterChip(
                            selected = activeMember.oaHonor == honor,
                            onClick = {
                                persist(KittatinnyOaAndServiceHoursEngine.updateMember(vault, activeMember.copy(oaHonor = honor)))
                            },
                            label = { Text(honor, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                // Dues & HMSR Service Weekends
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = activeMember.duesPaid,
                        onClick = {
                            persist(
                                KittatinnyOaAndServiceHoursEngine.updateMember(
                                    vault,
                                    activeMember.copy(duesPaid = !activeMember.duesPaid),
                                ),
                            )
                        },
                        label = {
                            Text(
                                if (activeMember.duesPaid) "Kittatinny #5 Dues Paid ✓" else "Dues Unpaid (${activeMember.duesYear})",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("HMSR Wknds: ${activeMember.hmsrServiceWeekends}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        IconButton(
                            onClick = {
                                persist(
                                    KittatinnyOaAndServiceHoursEngine.updateMember(
                                        vault,
                                        activeMember.copy(hmsrServiceWeekends = (activeMember.hmsrServiceWeekends - 1).coerceAtLeast(0)),
                                    ),
                                )
                            },
                            modifier = Modifier.size(28.dp),
                        ) { Icon(Icons.Default.Remove, contentDescription = "Subtract weekend", modifier = Modifier.size(16.dp)) }
                        IconButton(
                            onClick = {
                                persist(
                                    KittatinnyOaAndServiceHoursEngine.updateMember(
                                        vault,
                                        activeMember.copy(hmsrServiceWeekends = activeMember.hmsrServiceWeekends + 1),
                                    ),
                                )
                            },
                            modifier = Modifier.size(28.dp),
                        ) { Icon(Icons.Default.Add, contentDescription = "Add weekend", modifier = Modifier.size(16.dp)) }
                    }
                }

                HorizontalDivider()

                // Editable General & Conservation Service Hours
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Community Service: ${activeMember.generalServiceHours} hrs",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { persist(KittatinnyOaAndServiceHoursEngine.adjustServiceHours(vault, activeMember.memberId, generalDelta = -1.0)) },
                            shape = CircleShape,
                        ) { Text("-1h", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { persist(KittatinnyOaAndServiceHoursEngine.adjustServiceHours(vault, activeMember.memberId, generalDelta = 1.0)) },
                            shape = CircleShape,
                        ) { Text("+1h", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { persist(KittatinnyOaAndServiceHoursEngine.adjustServiceHours(vault, activeMember.memberId, generalDelta = 3.0)) },
                            shape = CircleShape,
                        ) { Text("+3h", style = MaterialTheme.typography.labelSmall) }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Conservation Hours: ${activeMember.conservationHours} hrs",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { persist(KittatinnyOaAndServiceHoursEngine.adjustServiceHours(vault, activeMember.memberId, conservationDelta = -1.0)) },
                            shape = CircleShape,
                        ) { Text("-1h", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { persist(KittatinnyOaAndServiceHoursEngine.adjustServiceHours(vault, activeMember.memberId, conservationDelta = 1.0)) },
                            shape = CircleShape,
                        ) { Text("+1h", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { showExactEditor = !showExactEditor },
                            shape = CircleShape,
                        ) { Text("Set Exact", style = MaterialTheme.typography.labelSmall) }
                    }
                }

                if (showExactEditor) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModernTextField(
                            value = exactGenDraft,
                            onValueChange = { exactGenDraft = it },
                            label = "General Hrs",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = exactConsDraft,
                            onValueChange = { exactConsDraft = it },
                            label = "Conservation Hrs",
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                persist(
                                    KittatinnyOaAndServiceHoursEngine.adjustServiceHours(
                                        state = vault,
                                        memberId = activeMember.memberId,
                                        exactGeneral = exactGenDraft.toDoubleOrNull(),
                                        exactConservation = exactConsDraft.toDoubleOrNull(),
                                    ),
                                )
                                showExactEditor = false
                            },
                            shape = CircleShape,
                        ) { Text("Save") }
                    }
                }
            }
        }

        // Kittatinny Lodge #5 Calendar Checklist
        Text(
            "Kittatinny Lodge #5 · HMSR Fellowship & Service Calendar",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        vault.lodgeEvents.forEach { evt ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { persist(KittatinnyOaAndServiceHoursEngine.toggleLodgeEvent(vault, evt.id)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = evt.registeredOrAttended,
                    onCheckedChange = { persist(KittatinnyOaAndServiceHoursEngine.toggleLodgeEvent(vault, evt.id)) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(evt.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("${evt.seasonLabel} · ${evt.location}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        OutlinedButton(
            onClick = {
                val summary = buildString {
                    appendLine(vault.lodgeTitle)
                    vault.members.forEach { m ->
                        appendLine("• ${m.name} (${m.oaHonor}): ${m.totalServiceHours}h total (${m.generalServiceHours}h general + ${m.conservationHours}h conservation) · HMSR Wknds: ${m.hmsrServiceWeekends}")
                    }
                }
                copyV59Clip(context, "Kittatinny #5 & Service Ledger", summary.trim())
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Kittatinny #5 & Service Hours Summary", style = MaterialTheme.typography.labelMedium)
        }
    }
}

// ============================================================================
// 3. EAGLE SCOUT SERVICE PROJECT & WORKBOOK PLANNER CARD (AUBREE & CHASE)
// ============================================================================

@Composable
fun EagleServiceProjectPlannerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val rawJson = state.settings[EagleServiceProjectPlannerEngine.SETTINGS_KEY]
    val projects = remember(rawJson) { EagleServiceProjectPlannerEngine.parseProjects(rawJson) }
    var selectedYouthId by remember { mutableStateOf("aubree") }
    val active = projects.firstOrNull { it.youthId == selectedYouthId } ?: projects.first()

    var editingDetails by remember { mutableStateOf(false) }
    var titleDraft by remember(active.youthId, active.projectTitle) { mutableStateOf(active.projectTitle) }
    var benDraft by remember(active.youthId, active.beneficiaryOrg) { mutableStateOf(active.beneficiaryOrg) }
    var budgetDraft by remember(active.youthId, active.materialsBudgetNote) { mutableStateOf(active.materialsBudgetNote) }
    var nextStepDraft by remember(active.youthId, active.nextStepNote) { mutableStateOf(active.nextStepNote) }

    fun persistUpdate(updated: com.geist.commandcenter.data.EagleProjectPlanRecord) {
        val nextList = projects.map { if (it.youthId == updated.youthId) updated else it }
        viewModel.saveSetting(
            EagleServiceProjectPlannerEngine.SETTINGS_KEY,
            EagleServiceProjectPlannerEngine.encodeProjects(nextList),
        )
    }

    CollapsibleBentoCard(
        title = "Eagle Scout Service Project Workbook",
        subtitle = "Aubree & Chase · 5 Frontier District approval milestones & volunteer workday hours",
        badgeText = "${active.youthName}: ${active.completedMilestonesCount}/5",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = projects.map { it.youthId to "${it.youthName} (${it.completedMilestonesCount}/5 · ${it.totalProjectHours}h)" },
            selected = active.youthId,
            onSelect = { selectedYouthId = it },
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(active.projectTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Beneficiary: ${active.beneficiaryOrg}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { editingDetails = !editingDetails }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit project details", modifier = Modifier.size(18.dp))
                    }
                }

                if (editingDetails) {
                    ModernTextField(value = titleDraft, onValueChange = { titleDraft = it }, label = "Project Title / Concept", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = benDraft, onValueChange = { benDraft = it }, label = "Beneficiary Organization", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = budgetDraft, onValueChange = { budgetDraft = it }, label = "Materials & Fundraising Notes", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = nextStepDraft, onValueChange = { nextStepDraft = it }, label = "Next Workbook Step", modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            persistUpdate(
                                active.copy(
                                    projectTitle = titleDraft.trim().ifBlank { active.projectTitle },
                                    beneficiaryOrg = benDraft.trim().ifBlank { active.beneficiaryOrg },
                                    materialsBudgetNote = budgetDraft.trim(),
                                    nextStepNote = nextStepDraft.trim(),
                                ),
                            )
                            editingDetails = false
                        },
                        shape = CircleShape,
                    ) { Text("Save Project Details") }
                }

                // 5 Official Eagle Project Workbook Approval Gates
                listOf(
                    Triple("1. Eagle Project Proposal Drafted (Official Workbook)", active.proposalDrafted) { v: Boolean ->
                        persistUpdate(active.copy(proposalDrafted = v))
                    },
                    Triple("2. Unit Leader & Troop Committee Signatures", active.unitLeaderAndCommitteeSigned) { v: Boolean ->
                        persistUpdate(active.copy(unitLeaderAndCommitteeSigned = v))
                    },
                    Triple("3. Beneficiary Representative Signature", active.beneficiarySigned) { v: Boolean ->
                        persistUpdate(active.copy(beneficiarySigned = v))
                    },
                    Triple("4. Frontier District Advancement Approval (Before Work Starts)", active.frontierDistrictApproved) { v: Boolean ->
                        persistUpdate(active.copy(frontierDistrictApproved = v))
                    },
                    Triple("5. Final Eagle Project Report & Signatures Complete", active.finalReportSigned) { v: Boolean ->
                        persistUpdate(active.copy(finalReportSigned = v))
                    },
                ).forEach { (label, done, onToggle) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onToggle(!done) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = done, onCheckedChange = { onToggle(it) })
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        )
                    }
                }

                HorizontalDivider()

                // Editable Candidate + Volunteer Project Hours
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${active.youthName} Planning/Lead: ${active.candidateHours}h", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { persistUpdate(active.copy(candidateHours = (active.candidateHours - 1.0).coerceAtLeast(0.0))) },
                            shape = CircleShape,
                        ) { Text("-1h", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { persistUpdate(active.copy(candidateHours = active.candidateHours + 1.0)) },
                            shape = CircleShape,
                        ) { Text("+1h", style = MaterialTheme.typography.labelSmall) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Crew / Volunteer Workdays: ${active.volunteerHours}h", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { persistUpdate(active.copy(volunteerHours = (active.volunteerHours - 2.0).coerceAtLeast(0.0))) },
                            shape = CircleShape,
                        ) { Text("-2h", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { persistUpdate(active.copy(volunteerHours = active.volunteerHours + 2.0)) },
                            shape = CircleShape,
                        ) { Text("+2h", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { persistUpdate(active.copy(volunteerHours = active.volunteerHours + 5.0)) },
                            shape = CircleShape,
                        ) { Text("+5h", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. PER-CLINIC 30-MIN LUNCH BREAKROOM & FAST PICKUP DIRECTORY CARD
// ============================================================================

@Composable
fun TravelClinicLunchAndBreakSpotCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val todayShift = remember(state.shifts, todayIso) { state.shifts.firstOrNull { it.dateIso == todayIso } }
    var selectedClinicId by remember(todayShift?.clinicId) { mutableStateOf(todayShift?.clinicId ?: "exeter") }

    val rawJson = state.settings[TravelClinicLunchAndBreakSpotEngine.SETTINGS_KEY]
    val profileMap = remember(rawJson) { TravelClinicLunchAndBreakSpotEngine.parseMap(rawJson) }
    val clinicName = state.clinics.firstOrNull { it.id == selectedClinicId }?.name ?: selectedClinicId
    val profile = remember(profileMap, selectedClinicId, clinicName) {
        TravelClinicLunchAndBreakSpotEngine.profileFor(profileMap, selectedClinicId, clinicName)
    }

    var editing by remember { mutableStateOf(false) }
    var spot1Draft by remember(profile) { mutableStateOf(profile.fastLunchSpot1) }
    var spot2Draft by remember(profile) { mutableStateOf(profile.fastLunchSpot2) }
    var noteDraft by remember(profile) { mutableStateOf(profile.breakNote) }

    fun persist(updated: com.geist.commandcenter.data.ClinicBreakAndLunchProfile) {
        val nextMap = profileMap.toMutableMap().apply { put(updated.clinicId, updated) }
        viewModel.saveSetting(
            TravelClinicLunchAndBreakSpotEngine.SETTINGS_KEY,
            TravelClinicLunchAndBreakSpotEngine.encodeMap(nextMap),
        )
    }

    val coreIds = remember {
        listOf("exeter", "wyomissing", "pottstown", "douglassville", "kutztown", "macungie", "schnecksville", "lancaster", "lewisburg", "hanover")
    }

    CollapsibleBentoCard(
        title = "30-Min Lunch Breakroom & Fast Pickup",
        subtitle = "$clinicName · Fridge/Microwave check & <${profile.pickupMinutesRoundTrip}m mobile-order pickup spots",
        badgeText = "${profile.pickupMinutesRoundTrip}m RT",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
            val ordered = remember(state.clinics) {
                coreIds.mapNotNull { clinicMap[it] } + state.clinics.filter { it.id !in coreIds }.sortedBy { it.name }
            }
            ordered.forEach { c ->
                FilterChip(
                    selected = selectedClinicId == c.id,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        // Breakroom Amenity Chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = profile.hasFridge,
                onClick = { persist(profile.copy(hasFridge = !profile.hasFridge)) },
                label = { Text("🧊 Staff Fridge", style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = profile.hasMicrowave,
                onClick = { persist(profile.copy(hasMicrowave = !profile.hasMicrowave)) },
                label = { Text("♨️ Microwave", style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = profile.hasFilteredWater,
                onClick = { persist(profile.copy(hasFilteredWater = !profile.hasFilteredWater)) },
                label = { Text("💧 Water / Ice", style = MaterialTheme.typography.labelSmall) },
            )
            FilterChip(
                selected = profile.hasCoffeeMaker,
                onClick = { persist(profile.copy(hasCoffeeMaker = !profile.hasCoffeeMaker)) },
                label = { Text("☕ Keurig / Coffee", style = MaterialTheme.typography.labelSmall) },
            )
        }

        listOf(profile.fastLunchSpot1, profile.fastLunchSpot2).filter { it.isNotBlank() }.forEach { spot ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(spot, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text("~${profile.pickupMinutesRoundTrip} min round-trip pickup", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(
                        onClick = {
                            val uri = Uri.parse("geo:0,0?q=${Uri.encode("$spot near $clinicName PA")}")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Go", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (profile.breakNote.isNotBlank()) {
            Text(profile.breakNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (editing) {
            ModernTextField(value = spot1Draft, onValueChange = { spot1Draft = it }, label = "Fast Spot #1", modifier = Modifier.fillMaxWidth())
            ModernTextField(value = spot2Draft, onValueChange = { spot2Draft = it }, label = "Fast Spot #2", modifier = Modifier.fillMaxWidth())
            ModernTextField(value = noteDraft, onValueChange = { noteDraft = it }, label = "Breakroom / Lunch Note", modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    persist(profile.copy(fastLunchSpot1 = spot1Draft.trim(), fastLunchSpot2 = spot2Draft.trim(), breakNote = noteDraft.trim()))
                    editing = false
                },
                shape = CircleShape,
            ) { Text("Save $clinicName Lunch Spots") }
        } else {
            OutlinedButton(onClick = { editing = true }, shape = CircleShape) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Customize $clinicName Breakroom & Spots", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

// ============================================================================
// 5. DUAL-KIA ROADSIDE EMERGENCY KIT, COLD PSI & WIPER SPEC CARD
// ============================================================================

@Composable
fun DualKiaRoadsideAndTireKitCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[DualKiaRoadsideAndTireKitEngine.SETTINGS_KEY]
    val profiles = remember(rawJson) { DualKiaRoadsideAndTireKitEngine.parseProfiles(rawJson) }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    var selectedVid by remember(activeVehicleId) { mutableStateOf(activeVehicleId) }
    val active = profiles.firstOrNull { it.vehicleId == selectedVid } ?: profiles.first()

    fun persist(next: List<com.geist.commandcenter.data.KiaRoadsideKitProfile>) {
        viewModel.saveSetting(
            DualKiaRoadsideAndTireKitEngine.SETTINGS_KEY,
            DualKiaRoadsideAndTireKitEngine.encodeProfiles(next),
        )
    }

    val totalGear = DualKiaRoadsideAndTireKitEngine.STANDARD_KIT_ITEMS.size
    val checkedCount = active.checkedGearIds.size

    CollapsibleBentoCard(
        title = "Dual-Kia Cold PSI, Wipers & Roadside Kit",
        subtitle = "${active.vehicleTitle} · ${active.coldPsiSpec} · PSI checked ${active.lastPsiCheckIso.ifBlank { "—" }}",
        badgeText = "$checkedCount/$totalGear kit",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = profiles.map { it.vehicleId to it.vehicleTitle },
            selected = active.vehicleId,
            onSelect = { selectedVid = it },
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Cold Tire Pressure: ${active.coldPsiSpec}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold)
                Text("Wiper Blades: ${active.wiperSpec}", style = MaterialTheme.typography.bodySmall)
                if (active.gloveboxNote.isNotBlank()) {
                    Text(active.gloveboxNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Last PSI Check: ${active.lastPsiCheckIso}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = { persist(DualKiaRoadsideAndTireKitEngine.stampPsiCheckedToday(profiles, active.vehicleId, todayIso)) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PSI Checked Today", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        DualKiaRoadsideAndTireKitEngine.STANDARD_KIT_ITEMS.forEach { (gid, label) ->
            val checked = gid in active.checkedGearIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { persist(DualKiaRoadsideAndTireKitEngine.toggleGearItem(profiles, active.vehicleId, gid)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { persist(DualKiaRoadsideAndTireKitEngine.toggleGearItem(profiles, active.vehicleId, gid)) },
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                )
            }
        }
    }
}

// ============================================================================
// 6. FAMILY SPORTS/CAMP PHYSICALS & MOM (DONNA) APPOINTMENT PREP CARD
// ============================================================================

@Composable
fun FamilyPhysicalsAndHealthPrepCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[FamilyPhysicalsAndHealthPrepEngine.SETTINGS_KEY]
    val items = remember(rawJson) { FamilyPhysicalsAndHealthPrepEngine.parseItems(rawJson) }
    val audited = remember(items, todayIso) { FamilyPhysicalsAndHealthPrepEngine.auditItems(items, todayIso) }
    var editingId by remember { mutableStateOf<String?>(null) }

    fun persist(next: List<FamilyHealthPrepItem>) {
        viewModel.saveSetting(
            FamilyPhysicalsAndHealthPrepEngine.SETTINGS_KEY,
            FamilyPhysicalsAndHealthPrepEngine.encodeItems(next),
        )
    }

    val dueSoonCount = audited.count { it.statusBadge != "READY" }

    CollapsibleBentoCard(
        title = "PIAA Physicals, BSA Camp Forms & Donna Prep",
        subtitle = "Aubree & Chase PIAA/HMSR Parts A-B-C due dates + Mom (Donna) doctor-ride questions",
        badgeText = if (dueSoonCount > 0) "$dueSoonCount due" else "All current",
        initiallyExpanded = false,
    ) {
        audited.forEach { row ->
            val item = row.item
            var dueDraft by remember(item.id, item.nextDueIso) { mutableStateOf(item.nextDueIso) }
            var noteDraft by remember(item.id, item.questionsOrNotes) { mutableStateOf(item.questionsOrNotes) }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${item.personName} · ${item.categoryLabel}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Gold500)
                        StatusCapsule(text = row.statusBadge)
                    }
                    Text(item.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Last: ${item.lastCompletedIso.ifBlank { "—" }} · Next Due: ${item.nextDueIso.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.questionsOrNotes.isNotBlank()) {
                        Text(item.questionsOrNotes, style = MaterialTheme.typography.labelSmall)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { persist(FamilyPhysicalsAndHealthPrepEngine.markCompletedOnDate(items, item.id, todayIso, 12L)) },
                            shape = CircleShape,
                        ) { Text("Done Today (+1 Yr)", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { editingId = if (editingId == item.id) null else item.id },
                            shape = CircleShape,
                        ) { Text("Edit Date / Notes", style = MaterialTheme.typography.labelSmall) }
                    }

                    if (editingId == item.id) {
                        DatePickerPill(
                            label = "Next Due Date",
                            dateIso = dueDraft,
                            onDateSelected = { dueDraft = it },
                        )
                        ModernTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            label = "Questions / Notes",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                persist(items.map { if (it.id == item.id) item.copy(nextDueIso = dueDraft, questionsOrNotes = noteDraft.trim()) else it })
                                editingId = null
                            },
                            shape = CircleShape,
                        ) { Text("Save") }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 7. DOWNTIME LOCKER: DYNASTY TROPHY CASE & PHILLY WATCHLIST (+ BEDTIME ALERT)
// ============================================================================

@Composable
fun DowntimeTrophyAndWatchlistCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[DowntimeTrophyAndWatchlistEngine.SETTINGS_KEY]
    val trophyState = remember(rawJson) { DowntimeTrophyAndWatchlistEngine.parseState(rawJson) }

    val bedtimePrefs = remember(state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY], todayIso) {
        NextDayOfficeBedtimePlannerEngine.parsePrefs(state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY], todayIso)
    }
    val tomorrowBedPlan = remember(todayIso, state.clinics, state.shifts, bedtimePrefs) {
        NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            prefs = bedtimePrefs,
        )
    }

    var gameTagDraft by remember { mutableStateOf("CFB 26") }
    var seasonDraft by remember { mutableStateOf("") }
    var trophyDraft by remember { mutableStateOf("") }
    var recordDraft by remember { mutableStateOf("") }

    var teamDraft by remember { mutableStateOf("eagles") }
    var matchupDraft by remember { mutableStateOf("") }
    var kickoffDraft by remember { mutableStateOf("8:00 PM") }
    var lateGameDraft by remember { mutableStateOf(true) }

    fun persist(next: com.geist.commandcenter.data.DowntimeTrophyAndWatchState) {
        viewModel.saveSetting(
            DowntimeTrophyAndWatchlistEngine.SETTINGS_KEY,
            DowntimeTrophyAndWatchlistEngine.encodeState(next),
        )
    }

    CollapsibleBentoCard(
        title = "Dynasty Trophy Case & Philly Watchlist",
        subtitle = "CFB 26 / Madden 26 championships & Philly prime-time games with tomorrow bedtime check",
        badgeText = "${trophyState.trophies.size} trophies",
        initiallyExpanded = false,
    ) {
        if (tomorrowBedPlan.clinicId.isNotBlank() && tomorrowBedPlan.isEarlyMorningCommute) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Forest800,
            ) {
                Text(
                    text = "🌙 Early Clinic Alert (${tomorrowBedPlan.officeName}): Best bedtime tonight is ${tomorrowBedPlan.bedtime12h} (Leave ${tomorrowBedPlan.leaveBy12h}) — DVR 2nd half on 8:00 PM+ games!",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Text("CFB 26 & Madden 26 Trophy Vault", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        trophyState.trophies.forEach { t ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🏆 ${t.gameTag} · ${t.seasonYear}: ${t.trophyOrBowlTitle}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        if (t.finalRecordOrScore.isNotBlank() || t.mvpOrNote.isNotBlank()) {
                            Text(listOf(t.finalRecordOrScore, t.mvpOrNote).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { persist(trophyState.copy(trophies = trophyState.trophies.filterNot { it.id == t.id })) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove trophy", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("CFB 26", "Madden 26").forEach { g ->
                FilterChip(selected = gameTagDraft == g, onClick = { gameTagDraft = g }, label = { Text(g, style = MaterialTheme.typography.labelSmall) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ModernTextField(value = seasonDraft, onValueChange = { seasonDraft = it }, label = "Season/Yr", modifier = Modifier.weight(0.9f))
            ModernTextField(value = trophyDraft, onValueChange = { trophyDraft = it }, label = "Bowl / Trophy Won", modifier = Modifier.weight(1.4f))
            ModernTextField(value = recordDraft, onValueChange = { recordDraft = it }, label = "Record", modifier = Modifier.weight(0.8f))
        }
        OutlinedButton(
            onClick = {
                if (trophyDraft.isNotBlank()) {
                    persist(DowntimeTrophyAndWatchlistEngine.addTrophy(trophyState, gameTagDraft, seasonDraft.ifBlank { "Season" }, trophyDraft, recordDraft, ""))
                    seasonDraft = ""
                    trophyDraft = ""
                    recordDraft = ""
                }
            },
            shape = CircleShape,
        ) { Text("+ Add Trophy to Vault", style = MaterialTheme.typography.labelSmall) }

        HorizontalDivider()

        Text("Philly Big-4 Must-Watch Pinboard", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        trophyState.watchlist.forEach { w ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${w.teamId.uppercase(Locale.US)} · ${w.matchupTitle}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        val dvrWarn = if (w.isLateNightGame && tomorrowBedPlan.isEarlyMorningCommute) " · 📺 DVR 2nd Half (Bed ${tomorrowBedPlan.bedtime12h})" else ""
                        Text("${w.tipoffOrKickoffLabel}$dvrWarn", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { persist(trophyState.copy(watchlist = trophyState.watchlist.filterNot { it.id == w.id })) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove game", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("eagles" to "Eagles", "phillies" to "Phillies", "sixers" to "Sixers", "flyers" to "Flyers").forEach { (id, lbl) ->
                FilterChip(selected = teamDraft == id, onClick = { teamDraft = id }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
            }
            FilterChip(selected = lateGameDraft, onClick = { lateGameDraft = !lateGameDraft }, label = { Text("8PM+ Late", style = MaterialTheme.typography.labelSmall) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ModernTextField(value = matchupDraft, onValueChange = { matchupDraft = it }, label = "Matchup", modifier = Modifier.weight(1.4f))
            ModernTextField(value = kickoffDraft, onValueChange = { kickoffDraft = it }, label = "Day & Time", modifier = Modifier.weight(1f))
        }
        OutlinedButton(
            onClick = {
                if (matchupDraft.isNotBlank()) {
                    val item = PhillyMustWatchItem(
                        id = "watch-${UUID.randomUUID().toString().take(8)}",
                        teamId = teamDraft,
                        matchupTitle = matchupDraft.trim(),
                        tipoffOrKickoffLabel = kickoffDraft.trim().ifBlank { "Upcoming" },
                        isLateNightGame = lateGameDraft,
                        dvrSecondHalf = lateGameDraft && tomorrowBedPlan.isEarlyMorningCommute,
                    )
                    persist(trophyState.copy(watchlist = listOf(item) + trophyState.watchlist))
                    matchupDraft = ""
                }
            },
            shape = CircleShape,
        ) { Text("+ Pin Must-Watch Game", style = MaterialTheme.typography.labelSmall) }
    }
}
