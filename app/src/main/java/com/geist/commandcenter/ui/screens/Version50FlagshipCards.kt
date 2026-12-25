package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.geist.commandcenter.commute.KiaGpsTripTrackerService
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CoCaptainCloudRoomEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.EagleMaterialCostItem
import com.geist.commandcenter.data.EagleProjectWorkbookEngine
import com.geist.commandcenter.data.EagleWorkdayLogEntry
import com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine
import com.geist.commandcenter.data.MonthlyRotationPainterEngine
import com.geist.commandcenter.data.SeasonScheduleAndCarpoolConflictEngine
import com.geist.commandcenter.data.BrainDumpSmartRouterEngine
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.data.YearEndCloseoutEngine
import com.geist.commandcenter.pdf.GeistPdfExporter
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

// ============================================================================
// 1. ZERO-TAP AUTOMATIC CLOUD ROOM SYNC (PIXEL <--> ALYSSA'S iPHONE 15 PLUS)
// ============================================================================

@Composable
fun ZeroTapCoCaptainCloudRoomCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initiallyExpanded: Boolean = false,
) {
    val context = LocalContext.current
    val autoEnabled = state.settings[CoCaptainCloudRoomEngine.SETTINGS_KEY_CLOUD_AUTO_ENABLED] != "false"
    val lastStatus = state.settings[CoCaptainCloudRoomEngine.SETTINGS_KEY_LAST_CLOUD_ROOM_STATUS]
        .orEmpty()
        .ifBlank { "Ready — syncs automatically whenever Google Drive is connected" }
    val hasDriveOAuth = remember(state.googleAccounts) {
        state.googleAccounts.any { it.syncDrive && it.source == "oauth" && it.accessToken.isNotBlank() }
    }
    var syncingNow by remember { mutableStateOf(false) }

    CollapsibleBentoCard(
        title = "Zero-Tap Co-Captain Cloud Room",
        badgeText = if (hasDriveOAuth && autoEnabled) "Auto-Sync Live" else "Drive Room",
        initiallyExpanded = initiallyExpanded,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Hands-free Google Drive room (${CoCaptainCloudRoomEngine.DRIVE_ROOM_FILENAME}) automatically merges Family Hub checkoffs, Mom (Donna) corridor errands, carpool assignments, Eagle Workbooks, Dual-Kia odometers, and clinic towns between your Pixel and Alyssa's iPhone 15 Plus — while keeping Anchor Journal, DreamBeans & Vault PIN 100% private.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Automatic Pull-Merge-Push on Changes & Startup",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = lastStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoEnabled,
                        onCheckedChange = {
                            viewModel.saveSetting(
                                CoCaptainCloudRoomEngine.SETTINGS_KEY_CLOUD_AUTO_ENABLED,
                                if (it) "true" else "false",
                            )
                        },
                    )
                }
            }

            Button(
                onClick = {
                    syncingNow = true
                    viewModel.syncCoCaptainCloudRoomNow { ok, msg ->
                        syncingNow = false
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                enabled = !syncingNow,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (hasDriveOAuth) Icons.Default.CloudDone else Icons.Default.Sync,
                    contentDescription = null,
                    tint = Gold400,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (syncingNow) "Syncing Co-Captain Cloud Room…" else "Sync Pixel ↔ Alyssa's iPhone Now",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

// ============================================================================
// 2. FULL-SCREEN "KIA DASH COCKPIT" DRIVING MODE + PARKED KIA PIN & COMPASS
// ============================================================================

@Composable
fun KiaDashCockpitAndParkedPinCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    selectedClinic: ClinicEntity?,
) {
    val context = LocalContext.current
    val activeDrive by KiaGpsTripTrackerService.activeTripFlow.collectAsState()
    val todayIso = remember { LocalDate.now().toString() }
    val todayShift = remember(state.shifts, todayIso) {
        state.shifts.firstOrNull { it.dateIso == todayIso }
    }
    val activePunch = remember(state.timeEntries) {
        state.timeEntries.firstOrNull { it.isActive }
    }
    val parkedPin = remember(state.settings[KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON]) {
        KiaCockpitAndParkedPinEngine.parseParkedPinJson(
            state.settings[KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON]
        )
    }

    val metrics = remember(activeDrive, todayIso, state.shifts, state.clinics, state.familyItems, state.settings) {
        KiaCockpitAndParkedPinEngine.computeLiveCockpitMetrics(
            todayIso = todayIso,
            activeSnap = activeDrive,
            clinics = state.clinics,
            shifts = state.shifts,
            familyItems = state.familyItems,
            settings = state.settings,
        )
    }

    var showFullScreenCockpit by remember { mutableStateOf(false) }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.US
                ttsEngine = instance
            }
        }
        onDispose {
            runCatching { instance?.stop(); instance?.shutdown() }
        }
    }

    val voiceDumpLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (spoken.isNotBlank()) {
            val actions = BrainDumpSmartRouterEngine.parseTranscript(
                rawTranscript = spoken,
                clinics = state.clinics,
                defaultClinicId = todayShift?.clinicId ?: selectedClinic?.id ?: "exeter",
            )
            if (actions.isNotEmpty()) {
                viewModel.applyRoutedBrainDumpActions(actions, todayIso) { count ->
                    Toast.makeText(context, "Routed $count hands-free voice item(s): \"$spoken\"", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun openDrivingMaps(useWaze: Boolean) {
        val clinic = todayShift?.let { s -> state.clinics.firstOrNull { it.id == s.clinicId } } ?: selectedClinic
        val dest = clinic?.address?.ifBlank { "Dermatology Partners ${clinic.name}" } ?: "Birdsboro, PA 19508"
        val url = if (useWaze) {
            "https://waze.com/ul?q=${Uri.encode(dest)}&navigate=yes"
        } else {
            "google.navigation:q=${Uri.encode(dest)}&mode=d"
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            val webUrl = "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(dest)}"
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun openWalkToParkedCar(lat: Double, lon: Double) {
        val walkUri = Uri.parse("google.navigation:q=$lat,$lon&mode=w")
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, walkUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            val fallback = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon&travelmode=walking")
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun speakCockpitBriefing() {
        val speech = buildString {
            append("Good day Chad. ")
            append("Target clinic: ${metrics.targetClinicName}, ${metrics.targetShiftWindow}. ")
            if (metrics.smartLeaveBy12h != "—") {
                append("Smart leave Birdsboro by ${metrics.smartLeaveBy12h}. ")
            }
            if (metrics.isRecordingGps) {
                append("Live GPS drive active at ${String.format(Locale.US, "%.1f", metrics.runningGpsMiles)} miles. ")
            }
            if (metrics.onRouteErrandsCount > 0) {
                append("You have ${metrics.onRouteErrandsCount} on-route errand: ${metrics.onRouteErrandsSummary}.")
            } else {
                append("No corridor errands queued on your route today.")
            }
        }
        ttsEngine?.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "kia_cockpit_briefing")
    }

    CollapsibleBentoCard(
        title = "Kia Dash Cockpit & Parked Pin",
        badgeText = if (metrics.isRecordingGps) "${String.format(Locale.US, "%.1f", metrics.runningGpsMiles)} mi Live" else "Car Mode",
        initiallyExpanded = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { showFullScreenCockpit = true },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold400)
                    Spacer(Modifier.width(8.dp))
                    Text("Launch Full-Screen Kia Cockpit", fontWeight = FontWeight.ExtraBold)
                }
            }

            if (parkedPin != null) {
                val compassInfo = remember(activeDrive?.lastLat, activeDrive?.lastLon, parkedPin) {
                    val curLat = activeDrive?.lastLat ?: 0.0
                    val curLon = activeDrive?.lastLon ?: 0.0
                    if (curLat != 0.0 || curLon != 0.0) {
                        KiaCockpitAndParkedPinEngine.computeWalkingDistanceAndCompass(
                            curLat,
                            curLon,
                            parkedPin.lat,
                            parkedPin.lon,
                        )
                    } else null
                }
                TonalListTile {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🅿️ Last Parked: ${parkedPin.vehicleLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = buildString {
                                    append("${parkedPin.placeLabel} · ${parkedPin.parkedTime12h}")
                                    if (compassInfo != null) {
                                        append(" · ${compassInfo.first} ${compassInfo.second}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = { openWalkToParkedCar(parkedPin.lat, parkedPin.lon) },
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Default.DirectionsWalk, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Walk", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showFullScreenCockpit) {
        Dialog(
            onDismissRequest = { showFullScreenCockpit = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF0B1712),
                contentColor = Color.White,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "KIA DASH COCKPIT · ${metrics.vehicleLabel.uppercase(Locale.US)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Gold400,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = metrics.targetClinicName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                        }
                        IconButton(
                            onClick = { showFullScreenCockpit = false },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.12f), CircleShape),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Exit Cockpit", tint = Color.White)
                        }
                    }

                    // Giant Speedometer + Live GPS Miles + Live $0.76/mi Payout Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF132920),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("LIVE MPH", style = MaterialTheme.typography.labelMedium, color = Gold400)
                                Text(
                                    text = String.format(Locale.US, "%.0f", metrics.speedMph),
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                )
                                Text(
                                    text = if (metrics.isRecordingGps) "GPS Active" else "GPS Standby",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF88B49E),
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF132920),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("TRIP MILES", style = MaterialTheme.typography.labelMedium, color = Gold400)
                                Text(
                                    text = String.format(Locale.US, "%.2f", metrics.runningGpsMiles),
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Est ${CommuteMath.formatUsd(metrics.estimatedLiveReimbUsd)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Gold400,
                                )
                            }
                        }
                    }

                    // Shift & Corridor Errand Banner
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xFF163126),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Shift Window: ${metrics.targetShiftWindow}  ·  Leave 19508 By: ${metrics.smartLeaveBy12h}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = if (metrics.onRouteErrandsCount > 0) {
                                    "🛒 On-Route Corridor Stop (${metrics.onRouteErrandsCount}): ${metrics.onRouteErrandsSummary}"
                                } else {
                                    "✓ Clear corridor — no Mom/family stops queued along today's route"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Gold400,
                            )
                        }
                    }

                    // Big Glove-Friendly Action Tiles (2x3)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { openDrivingMaps(useWaze = false) },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F6FEB), contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp),
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Google Maps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }

                        Button(
                            onClick = { openDrivingMaps(useWaze = true) },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E7490), contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp),
                        ) {
                            Icon(Icons.Default.DirectionsCar, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Waze Nav", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = {
                                val vehId = state.settings["activeVehicleId"] ?: "kia-2023"
                                if (metrics.isRecordingGps) {
                                    KiaGpsTripTrackerService.stopTrip(context)
                                } else {
                                    KiaGpsTripTrackerService.startTrip(context, vehicleId = vehId, triggerSource = "COCKPIT_DASH")
                                }
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (metrics.isRecordingGps) Color(0xFFDC2626) else Color(0xFF15803D),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp),
                        ) {
                            Icon(if (metrics.isRecordingGps) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (metrics.isRecordingGps) "Stop & Park GPS" else "Start GPS Trip",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }

                        Button(
                            onClick = {
                                if (activePunch != null) {
                                    viewModel.clockOut(activePunch.id, alsoApplyClinicMileage = true)
                                    Toast.makeText(context, "Clocked out & saved shift!", Toast.LENGTH_SHORT).show()
                                } else {
                                    val cid = todayShift?.clinicId ?: selectedClinic?.id ?: "exeter"
                                    viewModel.clockIn(cid, "Kia Dash Cockpit Clock-In")
                                    Toast.makeText(context, "Clocked in!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activePunch != null) Color(0xFFB91C1C) else Gold500,
                                contentColor = if (activePunch != null) Color.White else Color(0xFF102019),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp),
                        ) {
                            Text(
                                text = if (activePunch != null) "Clock Out Now" else "1-Tap Clock In",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { speakCockpitBriefing() },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A2F), contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp),
                        ) {
                            Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Gold400)
                            Spacer(Modifier.width(8.dp))
                            Text("Read Briefing", fontWeight = FontWeight.ExtraBold)
                        }

                        Button(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak task, Mom errand, shift, or journal note…")
                                }
                                runCatching { voiceDumpLauncher.launch(intent) }
                                    .onFailure { Toast.makeText(context, "Voice recognizer unavailable on this device.", Toast.LENGTH_SHORT).show() }
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A2F), contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp),
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = Gold400)
                            Spacer(Modifier.width(8.dp))
                            Text("Voice Brain-Dump", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. BATCH MONTHLY CLINIC ROTATION PAINTER + PAY & MILEAGE FORECASTER
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyClinicRotationPainterCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    var targetYm by remember { mutableStateOf(YearMonth.now()) }
    val ymStr = remember(targetYm) { targetYm.toString() }

    // Seed draft map from any shifts already logged in targetYm
    val existingMonthMap = remember(state.shifts, ymStr) {
        state.shifts
            .filter { it.dateIso.startsWith(ymStr) }
            .associate { it.dateIso to it.clinicId }
    }
    var paintedMap by remember(existingMonthMap, ymStr) { mutableStateOf(existingMonthMap) }
    var activeBrushClinicId by remember { mutableStateOf("exeter") } // "" = Eraser
    var brushSearch by remember { mutableStateOf("") }

    val priorityIds = remember {
        listOf(
            "exeter", "wyomissing", "pottstown", "douglassville", "west-lawn",
            "kutztown", "macungie", "schnecksville", "lancaster", "lewisburg", "hanover",
        )
    }
    val brushClinics = remember(state.clinics, brushSearch) {
        val q = brushSearch.trim().lowercase(Locale.US)
        if (q.isNotEmpty()) {
            state.clinics.filter {
                it.name.lowercase(Locale.US).contains(q) || it.state.lowercase(Locale.US).contains(q)
            }.take(16)
        } else {
            val pri = priorityIds.mapNotNull { id -> state.clinics.firstOrNull { it.id == id } }
            (pri + state.clinics.filter { c -> pri.none { it.id == c.id } }).take(14)
        }
    }

    val cells = remember(ymStr) { MonthlyRotationPainterEngine.buildMonthCalendarCells(ymStr) }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    val hourlyRate = state.settings["hourlyPayRateUsd"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val ratePerMile = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deductionMi = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    val forecast = remember(ymStr, paintedMap, state.clinics, hourlyRate, ratePerMile, deductionMi) {
        MonthlyRotationPainterEngine.forecastPaintedMonth(
            yearMonthStr = ymStr,
            dateToClinicId = paintedMap,
            clinics = state.clinics,
            netHoursPerShift = 8.0,
            hourlyRateUsd = hourlyRate,
            ratePerMileUsd = ratePerMile,
            deductionMiles = deductionMi,
        )
    }

    CollapsibleBentoCard(
        title = "Monthly Clinic Rotation Painter",
        badgeText = "${forecast.scheduledShiftDays}d · ${CommuteMath.formatUsd(forecast.projectedCombinedGrossUsd)}",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Pick a clinic brush chip below, then tap calendar dates to paint your 2- or 4-week Dermatology Partners rotation in seconds — with live weekly FLSA overtime & \$0.76/mi travel payout forecasting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Month header switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = { targetYm = targetYm.minusMonths(1) }, shape = CircleShape) {
                    Text("◀ Prev")
                }
                Text(
                    text = targetYm.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                OutlinedButton(onClick = { targetYm = targetYm.plusMonths(1) }, shape = CircleShape) {
                    Text("Next ▶")
                }
            }

            ModernTextField(
                value = brushSearch,
                onValueChange = { brushSearch = it },
                label = "Filter 51 PA / DE / MD clinic brushes…",
                modifier = Modifier.fillMaxWidth(),
            )

            // Brush chips + Eraser
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = activeBrushClinicId == "",
                    onClick = { activeBrushClinicId = "" },
                    label = { Text("🧹 Clear Day", fontWeight = FontWeight.Bold) },
                )
                brushClinics.forEach { clinic ->
                    val isReimb = CommuteMath.isClinicReimbursable(clinic.id)
                    FilterChip(
                        selected = activeBrushClinicId == clinic.id,
                        onClick = { activeBrushClinicId = clinic.id },
                        label = {
                            Text(
                                text = "${clinic.name}${if (isReimb) " (\$)" else ""}",
                                fontWeight = if (activeBrushClinicId == clinic.id) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                        },
                    )
                }
            }

            // 7-column Mon..Sun Calendar Grid
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { wd ->
                    Text(
                        text = wd,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val rows = remember(cells) { cells.chunked(7) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { weekRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekRow.forEach { date ->
                            if (date == null) {
                                Box(modifier = Modifier.weight(1f).height(52.dp))
                            } else {
                                val iso = date.toString()
                                val cid = paintedMap[iso].orEmpty()
                                val cObj = clinicMap[cid]
                                val hasClinic = cObj != null
                                val isReimb = hasClinic && CommuteMath.isClinicReimbursable(cid)
                                val bg = when {
                                    hasClinic && isReimb -> Forest800
                                    hasClinic -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                                val fg = when {
                                    hasClinic && isReimb -> Color.White
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bg)
                                        .border(
                                            width = 1.dp,
                                            color = if (hasClinic && isReimb) Gold400 else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable {
                                            val next = paintedMap.toMutableMap()
                                            if (activeBrushClinicId.isBlank() || next[iso] == activeBrushClinicId) {
                                                next.remove(iso)
                                            } else {
                                                next[iso] = activeBrushClinicId
                                            }
                                            paintedMap = next
                                        }
                                        .padding(3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = fg,
                                    )
                                    if (cObj != null) {
                                        Text(
                                            text = cObj.name.take(5),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip,
                                            color = if (isReimb) Gold400 else fg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Forecast Tile
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Projected Month Forecast (${forecast.scheduledShiftDays} Shifts @ 8.0h net)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Wages: ${CommuteMath.formatUsd(forecast.projectedGrossWagesUsd)} (${forecast.regularHours}h reg · ${forecast.overtimeHours}h FLSA OT)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Mileage: ${CommuteMath.formatUsd(forecast.projectedMileageReimbUsd)} (${forecast.reimbursableMiles} reimb mi / ${forecast.totalKiaMiles} total Kia mi)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Combined Gross + Tax-Free Mileage: ${CommuteMath.formatUsd(forecast.projectedCombinedGrossUsd)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Button(
                onClick = {
                    val vehId = state.settings["activeVehicleId"] ?: "kia-2023"
                    viewModel.commitPaintedMonthRotation(
                        yearMonthStr = ymStr,
                        dateToClinicId = paintedMap,
                        vehicleId = vehId,
                        clearUnpaintedInMonth = true,
                    ) { count ->
                        Toast.makeText(
                            context,
                            "Saved $count shift(s) for ${targetYm.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${targetYm.year}!",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Painted Month Rotation (${forecast.scheduledShiftDays} Days)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// 4. 2026 -> 2027 YEAR-END TAX, PAYROLL & SCOUTING DEDUCTION CLOSEOUT WIZARD
// ============================================================================

@Composable
fun YearEndTaxPayrollScoutingCloseoutCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val curYear = remember { LocalDate.now().year }
    var selectedYear by remember { mutableIntStateOf(curYear) }

    val janKey = "v50Kia2023Jan1Odo_$selectedYear"
    val decKey = "v50Kia2023Dec31Odo_$selectedYear"
    var janOdoDraft by remember(selectedYear, state.settings[janKey]) {
        mutableStateOf(state.settings[janKey].orEmpty())
    }
    var decOdoDraft by remember(selectedYear, state.settings[decKey]) {
        mutableStateOf(state.settings[decKey].orEmpty())
    }

    var oopDescDraft by remember { mutableStateOf("") }
    var oopAmtDraft by remember { mutableStateOf("") }

    val oopList = remember(state.settings[YearEndCloseoutEngine.SETTINGS_KEY_SCOUT_OOP_EXPENSES_JSON]) {
        YearEndCloseoutEngine.parseScoutingExpenses(
            state.settings[YearEndCloseoutEngine.SETTINGS_KEY_SCOUT_OOP_EXPENSES_JSON]
        )
    }

    val report = remember(selectedYear, state.timeEntries, state.shifts, state.settings) {
        YearEndCloseoutEngine.compileYearReport(
            taxYear = selectedYear,
            timeEntries = state.timeEntries,
            shifts = state.shifts,
            settings = state.settings,
        )
    }

    CollapsibleBentoCard(
        title = "Year-End Tax, Payroll & Scouting Closeout",
        badgeText = "$selectedYear CPA Packet",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentedPillRow(
                options = listOf("2026" to "2026 Closeout", "2027" to "2027 Ledger"),
                selected = selectedYear.toString(),
                onSelect = { selectedYear = it.toIntOrNull() ?: curYear },
            )

            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "1. W-2 Gross Wages & FLSA Overtime ($selectedYear)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Est. W-2 Gross: ${CommuteMath.formatUsd(report.estimatedW2GrossWagesUsd)} (${report.regularWorkedHours}h reg · ${report.overtimeWorkedHours}h OT · ${report.paidLeaveHours}h PTO)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "2. Travel CCMA Clinic Mileage (${report.distinctClinicsWorked} Clinics · ${report.totalShiftCount} Days)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Total Kia Work Miles: ${report.totalWorkKiaMiles} mi · Reimbursed: ${report.reimbursedWorkMiles} mi (${CommuteMath.formatUsd(report.totalEmployerMileageReimbUsd)}) · Unreimbursed: ${report.unreimbursedWorkMiles} mi · Tolls: ${CommuteMath.formatUsd(report.tollsAndParkingUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (report.kia2023BusinessUsePercent != null) {
                        Text(
                            text = "2023 Kia Soul Annual Business-Use Share: ${report.kia2023BusinessUsePercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "3. IRS Schedule A Scouting America Volunteer Deduction (\$0.14/mi)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Volunteer Miles: ${report.scoutingVolunteerMiles} mi (${CommuteMath.formatUsd(report.scoutingIrsMileageDeductionUsd)}) + Out-of-Pocket Supplies: ${CommuteMath.formatUsd(report.scoutingOutOfPocketExpensesUsd)} = ${CommuteMath.formatUsd(report.totalScoutingCharitableDeductionUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            // Optional Jan 1 / Dec 31 Kia 2023 Odometer Business-Use %
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = janOdoDraft,
                    onValueChange = {
                        janOdoDraft = it
                        viewModel.saveSetting(janKey, it.filter(Char::isDigit))
                    },
                    label = "Jan 1 Odo (2023 Kia)",
                    modifier = Modifier.weight(1f),
                )
                ModernTextField(
                    value = decOdoDraft,
                    onValueChange = {
                        decOdoDraft = it
                        viewModel.saveSetting(decKey, it.filter(Char::isDigit))
                    },
                    label = "Dec 31 Odo (2023 Kia)",
                    modifier = Modifier.weight(1f),
                )
            }

            // Out-of-Pocket Scouting Volunteer Expense Logger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = oopDescDraft,
                    onValueChange = { oopDescDraft = it },
                    label = "Scouting volunteer supply / patch",
                    modifier = Modifier.weight(1.4f),
                )
                ModernTextField(
                    value = oopAmtDraft,
                    onValueChange = { oopAmtDraft = it },
                    label = "USD",
                    modifier = Modifier.weight(0.7f),
                )
                IconButton(
                    onClick = {
                        val amt = oopAmtDraft.toDoubleOrNull() ?: 0.0
                        if (oopDescDraft.isNotBlank() && amt > 0.0) {
                            val item = YearEndCloseoutEngine.ScoutingOutOfPocketItem(
                                id = UUID.randomUUID().toString(),
                                dateIso = "$selectedYear-${LocalDate.now().toString().substring(5)}",
                                description = oopDescDraft.trim(),
                                category = "Scouting Volunteer",
                                amountUsd = amt,
                            )
                            viewModel.saveSetting(
                                YearEndCloseoutEngine.SETTINGS_KEY_SCOUT_OOP_EXPENSES_JSON,
                                YearEndCloseoutEngine.encodeScoutingExpenses(listOf(item) + oopList),
                            )
                            oopDescDraft = ""
                            oopAmtDraft = ""
                        }
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Scouting Expense")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            val pdf = withContext(Dispatchers.IO) {
                                GeistPdfExporter.exportYearEndMasterTaxPacketPdf(context, report)
                            }
                            GeistPdfExporter.sharePdfFile(
                                context,
                                pdf,
                                "Share $selectedYear Annual Tax, Payroll & Scouting PDF",
                            )
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Gold400, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CPA PDF", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val csv = YearEndCloseoutEngine.exportCsvSummary(report)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Geist_${selectedYear}_Tax_Summary.csv", csv))
                        Toast.makeText(context, "Copied $selectedYear CSV summary to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy CSV", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ============================================================================
// 5. EAGLE SCOUT SERVICE PROJECT WORKBOOK & 3-PART BLUE CARD PDF STUDIO
// ============================================================================

@Composable
fun EagleProjectWorkbookAndThreePartBlueCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultScoutKey: String = "aubree",
    showBlueCardStudio: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scoutKey by remember(defaultScoutKey) { mutableStateOf(defaultScoutKey) }
    val wbSettingKey = EagleProjectWorkbookEngine.settingsKeyFor(scoutKey)
    val workbook = remember(scoutKey, state.settings[wbSettingKey]) {
        EagleProjectWorkbookEngine.parseWorkbookJson(state.settings[wbSettingKey], scoutKey)
    }

    var titleDraft by remember(workbook.scoutKey, workbook.projectTitle) { mutableStateOf(workbook.projectTitle) }
    var benefDraft by remember(workbook.scoutKey, workbook.beneficiaryName) { mutableStateOf(workbook.beneficiaryName) }

    var logNoteDraft by remember { mutableStateOf("") }
    var candHrsDraft by remember { mutableStateOf("") }
    var youthHrsDraft by remember { mutableStateOf("") }
    var adultHrsDraft by remember { mutableStateOf("") }

    var matNameDraft by remember { mutableStateOf("") }
    var matCostDraft by remember { mutableStateOf("") }

    // 3-Part Blue Card Studio state
    var selectedBadgeId by remember(state.meritBadges) {
        mutableStateOf(state.meritBadges.firstOrNull()?.id ?: "first-aid")
    }
    var blueScoutName by remember { mutableStateOf("") }
    var blueTroop by remember { mutableStateOf("Frontier District") }
    var blueIsComplete by remember { mutableStateOf(true) }

    CollapsibleBentoCard(
        title = "Eagle Project Workbook & 3-Part Blue Cards",
        badgeText = "${workbook.grandTotalHours}h · ${workbook.approvalsCompletedCount}/5 Sig",
        initiallyExpanded = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SegmentedPillRow(
                options = listOf("aubree" to "Aubree (Star → Eagle)", "chase" to "Chase (Eagle Workbook)"),
                selected = scoutKey,
                onSelect = { scoutKey = it },
            )

            ModernTextField(
                value = titleDraft,
                onValueChange = {
                    titleDraft = it
                    viewModel.saveEagleProjectWorkbook(workbook.copy(projectTitle = it))
                },
                label = "Eagle Scout Service Project Title",
                modifier = Modifier.fillMaxWidth(),
            )
            ModernTextField(
                value = benefDraft,
                onValueChange = {
                    benefDraft = it
                    viewModel.saveEagleProjectWorkbook(workbook.copy(beneficiaryName = it))
                },
                label = "Beneficiary Organization (Church / Park / School / Community)",
                modifier = Modifier.fillMaxWidth(),
            )

            // 5 Official BSA Proposal & Final Plan Approvals (1-Tap Stamp Today)
            Text(
                text = "Official BSA Eagle Workbook Sign-Offs (${workbook.approvalsCompletedCount}/5)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            val approvalItems = listOf(
                Triple("Unit Leader Proposal", workbook.unitLeaderApprovalDate) { d: String -> workbook.copy(unitLeaderApprovalDate = d) },
                Triple("Unit Committee", workbook.committeeApprovalDate) { d: String -> workbook.copy(committeeApprovalDate = d) },
                Triple("Beneficiary Rep", workbook.beneficiaryApprovalDate) { d: String -> workbook.copy(beneficiaryApprovalDate = d) },
                Triple("Frontier District / Council", workbook.councilDistrictApprovalDate) { d: String -> workbook.copy(councilDistrictApprovalDate = d) },
                Triple("Final Completion Sign-Off", workbook.finalCompletionSignOffDate) { d: String -> workbook.copy(finalCompletionSignOffDate = d) },
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                approvalItems.forEach { (label, dateVal, updater) ->
                    val signed = dateVal.isNotBlank()
                    FilterChip(
                        selected = signed,
                        onClick = {
                            val nextDate = if (signed) "" else LocalDate.now().toString()
                            viewModel.saveEagleProjectWorkbook(updater(nextDate))
                        },
                        label = {
                            Text(if (signed) "✓ $label ($dateVal)" else label)
                        },
                    )
                }
            }

            // Volunteer Workday Hours (Candidate / Youth / Adult)
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Volunteer Workday Hours — Total ${workbook.grandTotalHours} hrs (Candidate ${workbook.totalCandidateHours}h · Youth ${workbook.totalYouthHours}h · Adult ${workbook.totalAdultHours}h)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    ModernTextField(
                        value = logNoteDraft,
                        onValueChange = { logNoteDraft = it },
                        label = "Workday / Planning session note",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ModernTextField(
                            value = candHrsDraft,
                            onValueChange = { candHrsDraft = it },
                            label = "Scout h",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = youthHrsDraft,
                            onValueChange = { youthHrsDraft = it },
                            label = "Youth h",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = adultHrsDraft,
                            onValueChange = { adultHrsDraft = it },
                            label = "Adult h",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val ch = candHrsDraft.toDoubleOrNull() ?: 0.0
                            val yh = youthHrsDraft.toDoubleOrNull() ?: 0.0
                            val ah = adultHrsDraft.toDoubleOrNull() ?: 0.0
                            if ((ch + yh + ah) > 0.0) {
                                val entry = EagleWorkdayLogEntry(
                                    id = UUID.randomUUID().toString(),
                                    dateIso = LocalDate.now().toString(),
                                    activityNote = logNoteDraft.trim().ifBlank { "Project Workday" },
                                    candidateHours = ch,
                                    youthHours = yh,
                                    adultHours = ah,
                                )
                                viewModel.saveEagleProjectWorkbook(
                                    workbook.copy(workdayLogs = listOf(entry) + workbook.workdayLogs)
                                )
                                logNoteDraft = ""
                                candHrsDraft = ""
                                youthHrsDraft = ""
                                adultHrsDraft = ""
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("+ Log Eagle Workday Hours (Auto-Syncs Path to Eagle)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Materials & Donations Budget
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = matNameDraft,
                    onValueChange = { matNameDraft = it },
                    label = "Material / Lumber / Hardware (${CommuteMath.formatUsd(workbook.totalMaterialsUsd)})",
                    modifier = Modifier.weight(1.4f),
                )
                ModernTextField(
                    value = matCostDraft,
                    onValueChange = { matCostDraft = it },
                    label = "USD",
                    modifier = Modifier.weight(0.7f),
                )
                IconButton(
                    onClick = {
                        val cost = matCostDraft.toDoubleOrNull() ?: 0.0
                        if (matNameDraft.isNotBlank()) {
                            val item = EagleMaterialCostItem(
                                id = UUID.randomUUID().toString(),
                                itemName = matNameDraft.trim(),
                                sourceOrDonor = "Project Budget",
                                costUsd = cost,
                            )
                            viewModel.saveEagleProjectWorkbook(
                                workbook.copy(materials = listOf(item) + workbook.materials)
                            )
                            matNameDraft = ""
                            matCostDraft = ""
                        }
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Material")
                }
            }

            if (showBlueCardStudio && state.meritBadges.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Printable 3-Part Perforated BSA Blue Card PDF Studio (All 18 Badges)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.meritBadges.forEach { b ->
                        FilterChip(
                            selected = selectedBadgeId == b.id,
                            onClick = { selectedBadgeId = b.id },
                            label = { Text(b.name) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(
                        value = blueScoutName,
                        onValueChange = { blueScoutName = it },
                        label = "Applicant (Scout Name)",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = blueTroop,
                        onValueChange = { blueTroop = it },
                        label = "Troop #",
                        modifier = Modifier.weight(0.8f),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = blueIsComplete,
                        onClick = { blueIsComplete = true },
                        label = { Text("Completed Blue Card") },
                    )
                    FilterChip(
                        selected = !blueIsComplete,
                        onClick = { blueIsComplete = false },
                        label = { Text("Partial Blue Card") },
                    )
                }
                Button(
                    onClick = {
                        val badge = state.meritBadges.firstOrNull { it.id == selectedBadgeId } ?: return@Button
                        val matchedProg = state.scoutProgress.firstOrNull {
                            it.badgeId == badge.id &&
                                (blueScoutName.isBlank() || it.scoutName.equals(blueScoutName.trim(), ignoreCase = true))
                        }
                        val completedReqs = matchedProg?.doneList()?.takeIf { it.isNotEmpty() }
                            ?: if (blueIsComplete) badge.prerequisitesList() else emptyList()
                        scope.launch {
                            val pdf = withContext(Dispatchers.IO) {
                                GeistPdfExporter.exportThreePartBlueCardPdf(
                                    context = context,
                                    badge = badge,
                                    scoutName = blueScoutName.ifBlank { matchedProg?.scoutName.orEmpty().ifBlank { "Scout Applicant" } },
                                    troop = blueTroop,
                                    completedReqs = completedReqs,
                                    isComplete = blueIsComplete,
                                )
                            }
                            GeistPdfExporter.sharePdfFile(context, pdf, "Print / Share 3-Part BSA Blue Card PDF")
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF164A84), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate 3-Part Perforated Blue Card PDF", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ============================================================================
// 6. FAMILY SEASON SCHEDULE IMPORTER & "WHO'S DRIVING WHICH KID?" SOLVER
// ============================================================================

@Composable
fun SeasonScheduleImporterAndCarpoolSolverCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    var rawScheduleText by remember { mutableStateOf("") }
    var defaultLane by remember { mutableStateOf("aubree") }
    var defaultSubtag by remember { mutableStateOf("Softball") }

    val parsedDrafts = remember(rawScheduleText, defaultLane, defaultSubtag) {
        SeasonScheduleAndCarpoolConflictEngine.parseRawSeasonScheduleText(
            rawText = rawScheduleText,
            defaultLane = defaultLane,
            defaultSubtag = defaultSubtag,
        )
    }

    val assignmentsMap = remember(state.settings[SeasonScheduleAndCarpoolConflictEngine.SETTINGS_KEY_CARPOOL_MAP_JSON]) {
        SeasonScheduleAndCarpoolConflictEngine.parseAssignmentsMap(
            state.settings[SeasonScheduleAndCarpoolConflictEngine.SETTINGS_KEY_CARPOOL_MAP_JSON]
        )
    }

    val conflictDays = remember(state.familyItems, state.shifts, state.clinics) {
        SeasonScheduleAndCarpoolConflictEngine.detectCarpoolConflicts(
            familyItems = state.familyItems,
            shifts = state.shifts,
            clinics = state.clinics,
        )
    }

    CollapsibleBentoCard(
        title = "Season Schedule Importer & Carpool Solver",
        badgeText = if (conflictDays.isNotEmpty()) "${conflictDays.size} Double-Booked" else "Clear Sidelines",
        initiallyExpanded = conflictDays.isNotEmpty(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Paste an entire Softball, Marching Band, Baseball, or BICYFL Football season email/text below to batch-import every date — and assign who drives which Kia Soul on double-booked evenings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Triple("aubree", "Softball", "🥎 Aubree Softball"),
                    Triple("aubree", "Marching Band", "🎺 Marching Band"),
                    Triple("chase", "Baseball", "⚾ Chase Baseball"),
                    Triple("football", "BICYFL Football", "🏈 BICYFL Football"),
                ).forEach { (lane, tag, label) ->
                    FilterChip(
                        selected = defaultLane == lane && defaultSubtag == tag,
                        onClick = {
                            defaultLane = lane
                            defaultSubtag = tag
                        },
                        label = { Text(label) },
                    )
                }
            }

            ModernTextField(
                value = rawScheduleText,
                onValueChange = { rawScheduleText = it },
                label = "Paste multi-line schedule (e.g. 4/14 vs Exeter 5:30 PM)…",
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                minLines = 3,
            )

            if (parsedDrafts.isNotEmpty()) {
                Button(
                    onClick = {
                        viewModel.batchImportSeasonEvents(parsedDrafts) { added ->
                            Toast.makeText(
                                context,
                                "Imported $added new $defaultSubtag event(s) into Family Hub (auto-synced to Co-Captain Room)!",
                                Toast.LENGTH_LONG,
                            ).show()
                            rawScheduleText = ""
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import ${parsedDrafts.size} Parsed Season Event(s)", fontWeight = FontWeight.Bold)
                }
            }

            if (conflictDays.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "⚠️ Evening Driver & Carpool Conflict Solver (${conflictDays.size} Date(s))",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )

                conflictDays.take(8).forEach { day ->
                    TonalListTile {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = day.weekdayLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                if (day.guardrailNotice.isNotBlank()) {
                                    StatusCapsule(
                                        text = day.guardrailNotice,
                                        containerColor = Gold500,
                                        contentColor = Color(0xFF14221B),
                                    )
                                }
                            }
                            if (day.chadClinicLabel.isNotBlank()) {
                                Text(
                                    text = "🚗 ${day.chadClinicLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            day.events.forEach { ev ->
                                val assignedKey = assignmentsMap[ev.id].orEmpty()
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "• [${ev.subtag.ifBlank { ev.lane.uppercase() }}] ${ev.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        SeasonScheduleAndCarpoolConflictEngine.DRIVER_OPTIONS.forEach { (dKey, dLabel) ->
                                            FilterChip(
                                                selected = assignedKey == dKey,
                                                onClick = {
                                                    val next = assignmentsMap.toMutableMap()
                                                    if (next[ev.id] == dKey) next.remove(ev.id) else next[ev.id] = dKey
                                                    viewModel.saveSetting(
                                                        SeasonScheduleAndCarpoolConflictEngine.SETTINGS_KEY_CARPOOL_MAP_JSON,
                                                        SeasonScheduleAndCarpoolConflictEngine.encodeAssignmentsMap(next),
                                                    )
                                                },
                                                label = { Text(dLabel, style = MaterialTheme.typography.labelSmall) },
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
}
