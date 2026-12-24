package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.AlyssaIphoneShortcutsBridge
import com.geist.commandcenter.data.BluetoothGpsTripEngine
import com.geist.commandcenter.data.ClinicArrivalClockLinkerEngine
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CorridorErrandItem
import com.geist.commandcenter.data.CorridorErrandRadarEngine
import com.geist.commandcenter.data.DailyGamePlanSmsEngine
import com.geist.commandcenter.data.GamePlanRecipient
import com.geist.commandcenter.data.LearnedCommuteAndWeatherEngine
import com.geist.commandcenter.data.MbCounselingSessionRunRecord
import com.geist.commandcenter.data.MeritBadgeSessionRunnerEngine
import com.geist.commandcenter.data.PaHighwayCorridor
import com.geist.commandcenter.data.PaRoadConditionMode
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.delay
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import androidx.core.content.FileProvider

private fun copyPlainText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

private fun sharePlainText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

// ============================================================================
// 1 & 2. PIXEL <--> ALYSSA iPHONE 15 PLUS TWO-WAY CO-CAPTAIN SYNC +
//        APPLE SHORTCUTS 2016 KIA SOUL AUTO-GPS BRIDGE
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoCaptainIphoneSyncAndShortcutsCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initiallyExpanded: Boolean = false,
) {
    val context = LocalContext.current
    var pasteSyncDraft by remember { mutableStateOf("") }
    var syncResultBanner by remember { mutableStateOf("") }
    var showShortcutsRecipe by remember { mutableStateOf(false) }

    val lastSyncStamp = state.settings[CoCaptainTwoWaySyncEngine.SETTINGS_KEY_LAST_SYNC_STAMP].orEmpty()

    val importSyncFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            if (raw.isNotBlank()) {
                viewModel.applyCoCaptainDeltaMerge(raw) { ok, msg ->
                    syncResultBanner = msg
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun sendLiveSyncLinkToAlyssa() {
        val compactPacket = CoCaptainTwoWaySyncEngine.buildPacket(
            senderDevice = "chad-pixel",
            exportedAtIso = Instant.now().toString(),
            vehicles = state.vehicles,
            familyItems = state.familyItems,
            shifts = state.shifts,
            settings = state.settings,
            compactForUrlLink = true,
        )
        val deepLinkUrl = CoCaptainTwoWaySyncEngine.buildAlyssaSyncDeepLinkUrl(compactPacket)
        val message = "Alyssa — tap this Co-Captain Sync link on your iPhone 15 Plus to merge our latest Family Hub, 2016/2023 Kia Soul miles & clinic schedule:\n\n$deepLinkUrl"
        sharePlainText(context, "Geist Co-Captain Sync for Alyssa's iPhone 15 Plus", message)
    }

    fun shareFullGeistSyncFile() {
        runCatching {
            val fullPacket = CoCaptainTwoWaySyncEngine.buildPacket(
                senderDevice = "chad-pixel",
                exportedAtIso = Instant.now().toString(),
                vehicles = state.vehicles,
                familyItems = state.familyItems,
                shifts = state.shifts,
                settings = state.settings,
                compactForUrlLink = false,
            )
            val json = CoCaptainTwoWaySyncEngine.encodePacketJson(fullPacket)
            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(outDir, "Geist_CoCaptain_Sync_${LocalDate.now()}.geistsync.json")
            file.writeText(json, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Geist Co-Captain Full Sync Packet")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Send Co-Captain Sync File to Alyssa"))
        }
    }

    CollapsibleBentoCard(
        title = "Pixel ⇄ Alyssa iPhone 15 Plus Sync",
        badgeText = "2-Way Co-Captain",
        initiallyExpanded = initiallyExpanded,
    ) {
        Text(
            "Merges Family Hub checkoffs, Mom (Donna) errands, 2016 & 2023 Kia Soul odometers/GPS trips, Kids' Scoutbook Plus, and your clinic town schedule across your Pixel and Alyssa's iPhone 15 Plus. Your Anchor Journal & DreamBeans stay 100% private on your Pixel.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (lastSyncStamp.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Forest800.copy(alpha = 0.10f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "✓ Last Sync: $lastSyncStamp",
                    style = MaterialTheme.typography.labelSmall,
                    color = Forest800,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        if (syncResultBanner.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF065F46).copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    syncResultBanner,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF065F46),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { sendLiveSyncLinkToAlyssa() },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Share, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send Sync Link to Alyssa", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { shareFullGeistSyncFile() },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Full .geistsync File")
            }

            OutlinedButton(
                onClick = { importSyncFileLauncher.launch("*/*") },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Sync File")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = pasteSyncDraft,
                onValueChange = { pasteSyncDraft = it },
                label = "Paste Sync Link or Code from Alyssa's iPhone",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val candidate = pasteSyncDraft.trim().ifBlank {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    }
                    if (candidate.isBlank()) {
                        Toast.makeText(context, "Paste or copy Alyssa's sync link first", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.applyCoCaptainDeltaMerge(candidate) { ok, msg ->
                            syncResultBanner = msg
                            if (ok) pasteSyncDraft = ""
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                shape = CircleShape,
            ) {
                Text("Merge", fontWeight = FontWeight.Bold)
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Item 2: Alyssa's iPhone 15 Plus 2016 Kia Soul Bluetooth Apple Shortcuts Bridge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Alyssa's 2016 Kia Soul Auto-GPS (iPhone Shortcuts)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Auto-starts & stops GPS route mileage on Alyssa's iPhone 15 Plus whenever her iPhone connects to 2016 Kia Soul Bluetooth.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { showShortcutsRecipe = !showShortcutsRecipe }) {
                Text(if (showShortcutsRecipe) "Hide Steps" else "Setup URLs", fontWeight = FontWeight.Bold)
            }
        }

        if (showShortcutsRecipe) {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        AlyssaIphoneShortcutsBridge.buildSetupGuideText(),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyPlainText(context, "iPhone Kia Start URL", AlyssaIphoneShortcutsBridge.AUTO_START_KIA_2016_URL)
                            },
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Start URL")
                        }
                        OutlinedButton(
                            onClick = {
                                copyPlainText(context, "iPhone Kia Stop URL", AlyssaIphoneShortcutsBridge.AUTO_STOP_KIA_2016_URL)
                            },
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy Stop URL")
                        }
                        Button(
                            onClick = {
                                sharePlainText(
                                    context,
                                    "Alyssa 2016 Kia Soul Auto-GPS Shortcut Setup",
                                    AlyssaIphoneShortcutsBridge.buildSetupGuideText(),
                                )
                            },
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Text Steps to Alyssa")
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. GPS CLINIC ARRIVAL "AUTO-CLOCK-IN / CLOCK-OUT" + SHIFT-MILEAGE LINKER
// ============================================================================

@Composable
fun GpsAutoClockInAndShiftMileageLinkerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    nowEpochMs: Long = System.currentTimeMillis(),
) {
    val autoPromptEnabled = state.settings["v42GpsAutoClockPromptEnabled"] != "false"
    val hourlyRate = state.settings["hourlyPayRateUsd"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val gpsTrips = remember(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]) {
        BluetoothGpsTripEngine.parseTripsJson(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON])
    }
    val unifiedRows = remember(state.timeEntries, gpsTrips, state.clinics, hourlyRate, nowEpochMs) {
        ClinicArrivalClockLinkerEngine.buildUnifiedShiftMileageSummaries(
            timeEntries = state.timeEntries,
            gpsTrips = gpsTrips,
            clinics = state.clinics,
            hourlyRateUsd = hourlyRate,
            nowEpochMs = nowEpochMs,
        )
    }

    CollapsibleBentoCard(
        title = "GPS Clinic Auto-Clock & Shift-Mileage Linker",
        badgeText = if (autoPromptEnabled) "0.45 mi Geofence ON" else "Manual",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Kia Park → Clock In (${CommuteMath.formatUsd(hourlyRate)}/hr) & Depart → Clock Out",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "When you turn off your Kia within 0.45 mi of any of the 51 Dermatology Partners offices, your Pixel & Watch prompt 1-tap Clock In — and prompt Clock Out when you reconnect to drive home.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = autoPromptEnabled,
                onCheckedChange = { enabled ->
                    viewModel.saveSetting("v42GpsAutoClockPromptEnabled", if (enabled) "true" else "false")
                },
            )
        }

        if (unifiedRows.isEmpty()) {
            TonalListTile {
                Text(
                    "No combined shift + GPS route days recorded yet. Clocked hours (${CommuteMath.formatUsd(hourlyRate)}/hr) and Bluetooth GPS clinic drives (\$0.76/mi after -6.9 mi daily deduction) pair here automatically by workday.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Text(
                "UNIFIED WORKDAY VALUE (HOURS + LINKED GPS ROUTE MILES)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
            )
            unifiedRows.take(6).forEach { row ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${row.dateIso} · ${row.clinicName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${String.format(Locale.US, "%.2f", row.workedHours)} hrs (${CommuteMath.formatUsd(row.straightAndOtPayUsd)}) · " +
                                    "${row.linkedGpsTripsCount} GPS leg(s) (${row.totalGpsMiles} car mi / ${row.reimbursableMiles} reimb mi = ${CommuteMath.formatUsd(row.mileageReimbursementUsd)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusCapsule(
                            text = CommuteMath.formatUsd(row.combinedDayValueUsd),
                            containerColor = Forest800,
                            contentColor = Gold400,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. PA ROAD WEATHER BUFFER + LEARNED REAL-WORLD "LEAVE BIRDSBORO BY" & NAV
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaWeatherLearnedLeaveByAndNavCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    selectedClinic: ClinicEntity?,
    shiftStartHhMm: String = "08:00",
    shiftBufferMinutes: Int = 15,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val todayShift = remember(state.shifts, todayIso) {
        state.shifts.firstOrNull { it.dateIso == todayIso }
    }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val targetClinic = todayShift?.let { clinicMap[it.clinicId] }
        ?: selectedClinic
        ?: state.clinics.firstOrNull()
        ?: return

    val targetStart = todayShift?.startTime ?: shiftStartHhMm
    val targetPrepBuffer = todayShift?.bufferMinutes ?: shiftBufferMinutes

    val weatherMode = PaRoadConditionMode.fromId(
        state.settings[LearnedCommuteAndWeatherEngine.SETTINGS_KEY_ROAD_WEATHER_MODE]
    )
    val gpsTrips = remember(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]) {
        BluetoothGpsTripEngine.parseTripsJson(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON])
    }

    val profile = remember(targetClinic, targetStart, targetPrepBuffer, weatherMode, gpsTrips) {
        LearnedCommuteAndWeatherEngine.computeSmartCommute(
            clinic = targetClinic,
            shiftStartHhMm = targetStart,
            shiftPrepBufferMinutes = targetPrepBuffer,
            weatherMode = weatherMode,
            gpsTrips = gpsTrips,
        )
    }

    CollapsibleBentoCard(
        title = "Smart PA Weather Buffer & Learned Leave-By",
        badgeText = "Leave ${CommuteMath.formatTime12h(profile.recommendedLeaveByHhMm)}",
        initiallyExpanded = true,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Forest800,
            contentColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "LEAVE BIRDSBORO (19508) BY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        CommuteMath.formatTime12h(profile.recommendedLeaveByHhMm),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                    Text(
                        "Target: ${targetClinic.name} @ ${CommuteMath.formatTime12h(targetStart)} · Total lead ${profile.totalEffectiveLeadMinutes}m",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f),
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusCapsule(
                        text = if (profile.learnedAvgMinutes != null) {
                            "GPS Learned: ${profile.learnedAvgMinutes}m (${profile.sampleTripCount}x)"
                        } else {
                            "Baseline: ${profile.baselineMinutes}m"
                        },
                        containerColor = Gold500,
                        contentColor = Color(0xFF14221B),
                    )
                    if (weatherMode.extraMinutes > 0) {
                        Text(
                            "+${weatherMode.extraMinutes}m PA road buffer",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Text(
            "PA ROAD & CORRIDOR CONDITION",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PaRoadConditionMode.entries.forEach { mode ->
                FilterChip(
                    selected = weatherMode == mode,
                    onClick = {
                        viewModel.saveSetting(
                            LearnedCommuteAndWeatherEngine.SETTINGS_KEY_ROAD_WEATHER_MODE,
                            mode.id,
                        )
                    },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }

        Text(
            if (profile.learnedAvgMinutes != null) {
                val diff = profile.deltaVsBaselineMinutes
                val diffLabel = when {
                    diff > 0 -> "+${diff}m slower than static estimate"
                    diff < 0 -> "${-diff}m faster than static estimate"
                    else -> "matches static estimate"
                }
                "Learned from ${profile.sampleTripCount} real GPS drive(s) to ${targetClinic.name} ($diffLabel)."
            } else {
                "Using ${targetClinic.estDriveMinutes}m baseline via ${targetClinic.routeNote}. Automatically calibrates to your real PA route speed after your first recorded GPS drive to ${targetClinic.name}."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    HopInCommuteManager.launchTurnByTurnMaps(
                        context,
                        LearnedCommuteAndWeatherEngine.buildGoogleMapsTurnByTurnUri(targetClinic),
                    )
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Google Maps", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    val wazeUrl = LearnedCommuteAndWeatherEngine.buildWazeNavigationUrl(targetClinic)
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(wazeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Waze Route", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 5. CORRIDOR-SMART "ON THE WAY HOME" ERRAND RADAR (MOM / DONNA & FAMILY)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CorridorOnTheWayHomeErrandRadarCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    overrideClinicId: String? = null,
    initiallyExpanded: Boolean = false,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val activePunch = state.timeEntries.firstOrNull { it.isActive && it.clinicId != "admin" }
    val todayShift = state.shifts.firstOrNull { it.dateIso == todayIso }
    val gpsTrips = remember(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]) {
        BluetoothGpsTripEngine.parseTripsJson(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON])
    }
    val detectedClinicId = overrideClinicId
        ?: activePunch?.clinicId
        ?: todayShift?.clinicId
        ?: gpsTrips.firstOrNull { it.dateIso == todayIso && it.matchedClinicId.isNotBlank() }?.matchedClinicId

    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val activeClinicName = detectedClinicId?.let { clinicMap[it]?.name } ?: "Birdsboro Home Base"
    val activeCorridor = CorridorErrandRadarEngine.corridorForClinic(detectedClinicId)

    val savedErrands = remember(state.settings[CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON]) {
        CorridorErrandRadarEngine.parseErrandsJson(
            state.settings[CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON]
        )
    }

    val onRouteToday = remember(detectedClinicId, savedErrands, state.familyItems) {
        CorridorErrandRadarEngine.matchOnRouteErrandsForClinic(
            activeClinicId = detectedClinicId,
            corridorErrands = savedErrands,
            familyItems = state.familyItems,
        )
    }

    var newForWho by remember { mutableStateOf("Mom (Donna)") }
    var newTitle by remember { mutableStateOf("") }
    var newStop by remember { mutableStateOf("") }
    var newCorridorId by remember(activeCorridor.id) { mutableStateOf(activeCorridor.id) }
    var showAddErrand by remember { mutableStateOf(false) }

    fun persistErrands(next: List<CorridorErrandItem>) {
        viewModel.saveSetting(
            CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON,
            CorridorErrandRadarEngine.encodeErrandsJson(next),
        )
    }

    CollapsibleBentoCard(
        title = "On-the-Way-Home Corridor Errand Radar",
        badgeText = "${onRouteToday.size} On Route",
        initiallyExpanded = initiallyExpanded || onRouteToday.isNotEmpty(),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.60f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "TODAY'S RETURN CORRIDOR: ${activeCorridor.shortLabel.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Driving home from $activeClinicName (${activeCorridor.routeSummary}) — showing pickups directly on your route + Local Birdsboro 19508.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (onRouteToday.isEmpty()) {
            Text(
                "Zero errands waiting along ${activeCorridor.shortLabel} today — straight shot home to Birdsboro!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            onRouteToday.forEach { err ->
                val isFromFamilyHub = err.id.startsWith("fam-")
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = err.completed,
                                onCheckedChange = {
                                    if (isFromFamilyHub) {
                                        val famId = err.id.removePrefix("fam-")
                                        state.familyItems.firstOrNull { it.id == famId }?.let {
                                            viewModel.toggleFamilyItem(it)
                                        }
                                    } else {
                                        persistErrands(
                                            savedErrands.map { e ->
                                                if (e.id == err.id) e.copy(completed = !e.completed) else e
                                            }
                                        )
                                    }
                                },
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusCapsule(text = err.forWho)
                                    StatusCapsule(
                                        text = PaHighwayCorridor.fromId(err.corridorId).shortLabel,
                                        containerColor = Forest800,
                                        contentColor = Color.White,
                                    )
                                }
                                Text(err.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (err.storeOrStop.isNotBlank()) {
                                    Text(
                                        err.storeOrStop,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (!isFromFamilyHub) {
                            IconButton(
                                onClick = { persistErrands(savedErrands.filterNot { it.id == err.id }) }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete errand", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        val offCorridorOpen = savedErrands.filter { !it.completed && it.id !in onRouteToday.map { r -> r.id }.toSet() }
        if (offCorridorOpen.isNotEmpty()) {
            Text(
                "SAVED FOR OTHER CLINIC DAYS (${offCorridorOpen.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            offCorridorOpen.forEach { err ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${err.forWho} · ${PaHighwayCorridor.fromId(err.corridorId).shortLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                err.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (err.completed) TextDecoration.LineThrough else TextDecoration.None,
                            )
                        }
                        IconButton(onClick = { persistErrands(savedErrands.filterNot { it.id == err.id }) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { showAddErrand = !showAddErrand },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (showAddErrand) "Cancel" else "Tag Corridor Errand")
            }
        }

        if (showAddErrand) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SegmentedPillRow(
                    options = listOf(
                        "Mom (Donna)" to "Mom",
                        "Alyssa" to "Alyssa",
                        "Kids" to "Kids",
                        "Home" to "Home",
                    ),
                    selected = newForWho,
                    onSelect = { newForWho = it },
                )
                ModernTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = "Pickup / Errand (e.g., Mom Rx pickup, Redner's milk)",
                    modifier = Modifier.fillMaxWidth(),
                )
                ModernTextField(
                    value = newStop,
                    onValueChange = { newStop = it },
                    label = "Store / Town Stop (optional)",
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PaHighwayCorridor.entries.forEach { corr ->
                        FilterChip(
                            selected = newCorridorId == corr.id,
                            onClick = { newCorridorId = corr.id },
                            label = { Text(corr.shortLabel, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            val item = CorridorErrandItem(
                                id = UUID.randomUUID().toString(),
                                forWho = newForWho,
                                title = newTitle.trim(),
                                storeOrStop = newStop.trim(),
                                corridorId = newCorridorId,
                                completed = false,
                            )
                            persistErrands(listOf(item) + savedErrands)
                            newTitle = ""
                            newStop = ""
                            showAddErrand = false
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Corridor Errand", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ============================================================================
// 6. LIVE MERIT BADGE COUNSELING SESSION RUNNER (FOR ALL 18 COUNSELED BADGES)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeritBadgeCounselingSessionRunnerCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val todayGuardrail = remember(today) { WeeklyGuardrails.ruleFor(today.dayOfWeek) }
    val badges = state.meritBadges
    if (badges.isEmpty()) return

    var selectedBadgeId by remember(badges.first().id) { mutableStateOf(badges.first().id) }
    val selectedBadge = badges.firstOrNull { it.id == selectedBadgeId } ?: badges.first()
    val checkpoints = remember(selectedBadge) {
        MeritBadgeSessionRunnerEngine.checkpointsForBadge(selectedBadge)
    }

    var sessionFormat by remember { mutableStateOf("In-Person") }
    var scoutInput by remember { mutableStateOf("") }
    var scoutsRoster by remember { mutableStateOf(listOf<String>()) }
    var checkedSet by remember(selectedBadgeId) { mutableStateOf(setOf<String>()) }
    var outcomeStatus by remember { mutableStateOf("PARTIAL") }
    var counselorNotes by remember { mutableStateOf("") }

    val savedSessions = remember(state.settings[MeritBadgeSessionRunnerEngine.SETTINGS_KEY_RUNNER_SESSIONS_JSON]) {
        MeritBadgeSessionRunnerEngine.parseSessionsJson(
            state.settings[MeritBadgeSessionRunnerEngine.SETTINGS_KEY_RUNNER_SESSIONS_JSON]
        )
    }

    CollapsibleBentoCard(
        title = "Live Merit Badge Counseling Session Runner",
        badgeText = if (todayGuardrail.allowed) "MB Day Open" else todayGuardrail.shortLabel,
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (todayGuardrail.allowed) Color(0xFF065F46).copy(alpha = 0.14f) else Gold500.copy(alpha = 0.16f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (todayGuardrail.allowed) {
                    "✓ ${today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }} is open for Merit Badge counseling (Mon / Tue / Sat rhythm)."
                } else {
                    "Heads-up: Today is ${todayGuardrail.label}. You can still prep checklists or review Blue Card notes below."
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(12.dp),
            )
        }

        Text(
            "CHOOSE ONE OF YOUR 18 MERIT BADGES",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            badges.forEach { b ->
                FilterChip(
                    selected = b.id == selectedBadge.id,
                    onClick = { selectedBadgeId = b.id },
                    label = {
                        Text(
                            if (b.isEagle) "★ ${b.name}" else b.name,
                            fontWeight = if (b.id == selectedBadge.id) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }
        }

        SegmentedPillRow(
            options = listOf("In-Person" to "In-Person", "Virtual" to "Virtual"),
            selected = sessionFormat,
            onSelect = { sessionFormat = it },
        )

        // Multi-Scout Roster Builder
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = scoutInput,
                onValueChange = { scoutInput = it },
                label = "Add Scout (e.g., Ethan M. (Troop 537))",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val clean = scoutInput.trim()
                    if (clean.isNotBlank() && clean !in scoutsRoster) {
                        scoutsRoster = scoutsRoster + clean
                        scoutInput = ""
                    }
                },
                shape = CircleShape,
            ) {
                Text("+ Scout")
            }
        }

        if (scoutsRoster.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                scoutsRoster.forEach { s ->
                    FilterChip(
                        selected = true,
                        onClick = { scoutsRoster = scoutsRoster - s },
                        label = { Text("$s ✕") },
                    )
                }
            }
        }

        Text(
            "SESSION DISCUSSION & REQUIREMENT CHECKPOINTS (${checkedSet.size}/${checkpoints.size})",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
        )

        checkpoints.forEach { cp ->
            val isDone = cp in checkedSet
            TonalListTile(
                modifier = Modifier.clickable {
                    checkedSet = if (isDone) checkedSet - cp else checkedSet + cp
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = isDone,
                        onCheckedChange = {
                            checkedSet = if (isDone) checkedSet - cp else checkedSet + cp
                        },
                    )
                    Text(
                        cp,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isDone) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }

        SegmentedPillRow(
            options = listOf(
                "PARTIAL" to "Partial Sign-Off",
                "BLUE_CARD_COMPLETE" to "Blue Card Complete",
            ),
            selected = outcomeStatus,
            onSelect = { outcomeStatus = it },
        )

        ModernTextField(
            value = counselorNotes,
            onValueChange = { counselorNotes = it },
            label = "Counselor Notes / Follow-Up Requirements",
            modifier = Modifier.fillMaxWidth(),
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val finalRoster = if (scoutsRoster.isEmpty() && scoutInput.isNotBlank()) {
                        listOf(scoutInput.trim())
                    } else {
                        scoutsRoster
                    }
                    val rec = MbCounselingSessionRunRecord(
                        id = UUID.randomUUID().toString(),
                        dateIso = LocalDate.now().toString(),
                        badgeId = selectedBadge.id,
                        badgeName = selectedBadge.name,
                        format = sessionFormat,
                        scoutsRosterPipe = finalRoster.joinToString("||"),
                        checkedCheckpointsPipe = checkedSet.joinToString("||"),
                        outcomeStatus = outcomeStatus,
                        counselorNotes = counselorNotes.trim(),
                    )
                    val nextList = listOf(rec) + savedSessions
                    viewModel.saveSetting(
                        MeritBadgeSessionRunnerEngine.SETTINGS_KEY_RUNNER_SESSIONS_JSON,
                        MeritBadgeSessionRunnerEngine.encodeSessionsJson(nextList),
                    )
                    viewModel.recordRunnerSessionToScoutProgress(rec)
                    scoutInput = ""
                    scoutsRoster = emptyList()
                    counselorNotes = ""
                    Toast.makeText(context, "Saved ${selectedBadge.name} session & synced Scout Progress!", Toast.LENGTH_SHORT).show()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save & Sync Scout Progress", fontWeight = FontWeight.Bold)
            }
        }

        if (savedSessions.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                "RECENT COUNSELING SESSIONS (${savedSessions.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            savedSessions.take(4).forEach { rec ->
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusCapsule(
                                    text = if (rec.outcomeStatus == "BLUE_CARD_COMPLETE") "Blue Card Complete" else "Partial",
                                    containerColor = if (rec.outcomeStatus == "BLUE_CARD_COMPLETE") Color(0xFF065F46) else Gold500,
                                    contentColor = if (rec.outcomeStatus == "BLUE_CARD_COMPLETE") Color.White else Color(0xFF14221B),
                                )
                                StatusCapsule(text = rec.format)
                            }
                            Text(
                                "${rec.badgeName} · ${rec.dateIso}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${rec.scoutsList().joinToString(", ").ifBlank { "1-on-1" }} · ${rec.checkedList().size} checkpoint(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val report = MeritBadgeSessionRunnerEngine.buildAdvancementChairExportSummary(rec)
                                sharePlainText(context, "Blue Card Report — ${rec.badgeName}", report)
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share Blue Card Report", modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 7. 1-TAP "TEXT TODAY'S GAME PLAN" FORMATTER + NIGHTSTAND STANDBY VIEW
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyGamePlanSmsAndNightstandCard(
    state: GeistUiState,
    dateIso: String = LocalDate.now().toString(),
) {
    val context = LocalContext.current
    var recipient by remember { mutableStateOf(GamePlanRecipient.ALYSSA) }
    var targetDayMode by remember { mutableStateOf("today") } // "today" | "tomorrow"
    var showNightstandStandBy by remember { mutableStateOf(false) }

    val effectiveDateIso = remember(dateIso, targetDayMode) {
        if (targetDayMode == "tomorrow") {
            runCatching { LocalDate.parse(dateIso).plusDays(1).toString() }
                .getOrElse { LocalDate.now().plusDays(1).toString() }
        } else {
            dateIso
        }
    }

    val digestText = remember(
        recipient,
        effectiveDateIso,
        state.clinics,
        state.shifts,
        state.familyItems,
        state.mbSessions,
        state.phillyTeams,
        state.settings,
    ) {
        DailyGamePlanSmsEngine.buildDigestText(
            recipient = recipient,
            dateIso = effectiveDateIso,
            clinics = state.clinics,
            shifts = state.shifts,
            familyItems = state.familyItems,
            mbSessions = state.mbSessions,
            phillyTeams = state.phillyTeams,
            settings = state.settings,
        )
    }

    if (showNightstandStandBy) {
        NightstandStandByFullScreenDialog(
            state = state,
            onDismiss = { showNightstandStandBy = false },
        )
    }

    CollapsibleBentoCard(
        title = "1-Tap Text Game Plan & Dock StandBy",
        badgeText = recipient.label.substringBefore(" "),
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedPillRow(
                options = listOf("today" to "Today", "tomorrow" to "Tomorrow"),
                selected = targetDayMode,
                onSelect = { targetDayMode = it },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = { showNightstandStandBy = true },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("StandBy", fontWeight = FontWeight.Bold)
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GamePlanRecipient.entries.forEach { rec ->
                FilterChip(
                    selected = recipient == rec,
                    onClick = { recipient = rec },
                    label = { Text(rec.label) },
                )
            }
        }

        TonalListTile {
            Text(
                digestText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val phone = if (recipient == GamePlanRecipient.ALYSSA) {
                        state.settings["alyssaPhone"].orEmpty()
                    } else ""
                    HopInCommuteManager.launchAlyssaEtaSms(context, phone, digestText)
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Send, contentDescription = null, tint = Gold400, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Text ${recipient.label.substringBefore(" ")}", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { copyPlainText(context, "Game Plan", digestText) },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy")
            }

            OutlinedButton(
                onClick = { sharePlainText(context, "Geist Family Game Plan", digestText) },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Share")
            }
        }
    }
}

@Composable
private fun NightstandStandByFullScreenDialog(
    state: GeistUiState,
    onDismiss: () -> Unit,
) {
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now()
            delay(10_000L)
        }
    }

    val today = LocalDate.now()
    val tomorrow = today.plusDays(1)
    val targetDate = if (nowTime.hour >= 18) tomorrow else today
    val targetIso = targetDate.toString()
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val nextShift = state.shifts.firstOrNull { it.dateIso == targetIso }
    val shiftClinic = nextShift?.let { clinicMap[it.clinicId] }
    val guardrail = WeeklyGuardrails.ruleFor(targetDate.dayOfWeek)
    val openKids = state.familyItems
        .filter { !it.completed && it.lane in setOf("alyssa", "aubree", "chase", "football") }
        .take(3)
    val kia23 = state.vehicles.firstOrNull { it.id == "kia-2023" }
    val kia16 = state.vehicles.firstOrNull { it.id == "kia-2016" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050B08))
                .padding(28.dp),
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close StandBy", tint = Color.White.copy(alpha = 0.7f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    today.format(DateTimeFormatter.ofPattern("EEEE · MMMM d", Locale.US)).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Gold400,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    nowTime.format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)),
                    style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                    color = Color(0xFFF3EAD3),
                    fontWeight = FontWeight.ExtraBold,
                )

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0E1F17),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            if (targetDate == tomorrow) "TOMORROW'S COMMAND BRIEF" else "TODAY'S COMMAND BRIEF",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            if (nextShift != null && shiftClinic != null) {
                                "Derm Partners ${shiftClinic.name} · Leave 19508 by ${CommuteMath.formatTime12h(nextShift.leaveBy)}"
                            } else {
                                "No Clinic Shift Scheduled · ${guardrail.label}"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Scouting Rhythm: ${guardrail.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF9CC5B0),
                        )
                        openKids.forEach { item ->
                            Text(
                                "• ${item.lane.replaceFirstChar { it.uppercase() }}: ${item.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                        if (kia23 != null || kia16 != null) {
                            Text(
                                "Garage: 2023 Soul ${kia23?.odometer ?: 0} mi · Alyssa 2016 Soul ${kia16?.odometer ?: 0} mi",
                                style = MaterialTheme.typography.labelMedium,
                                color = Gold400.copy(alpha = 0.9f),
                            )
                        }
                    }
                }
            }
        }
    }
}
