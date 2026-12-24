package com.geist.commandcenter.ui.screens

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.commute.KiaGpsTripTrackerService
import com.geist.commandcenter.data.BluetoothGpsTripEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GpsDriveTripRecord
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

// ============================================================================
// VERSION 4.1.0 — HANDS-FREE KIA BLUETOOTH-TO-GPS AUTO-MILEAGE & ROUTE INTAKE CARD
// + ALYSSA'S iPHONE 15 PLUS CO-CAPTAIN 1-TAP SHARE LINK
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BluetoothGpsAutoMileageCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val activeDrive by KiaGpsTripTrackerService.activeTripFlow.collectAsStateWithLifecycle()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeDrive?.tripId) {
        while (activeDrive != null) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    var permRefreshTick by remember { mutableStateOf(0) }
    val hasLocPerm = remember(permRefreshTick) { KiaGpsTripTrackerService.hasLocationPermission(context) }
    val hasBgLocPerm = remember(permRefreshTick) { KiaGpsTripTrackerService.hasBackgroundLocationPermission(context) }
    val hasBtPerm = remember(permRefreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    val fgPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permRefreshTick++
    }

    val pairedCarNames = remember(hasBtPerm, permRefreshTick) {
        if (!hasBtPerm) emptyList()
        else runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            @Suppress("MissingPermission")
            bm?.adapter?.bondedDevices
                ?.mapNotNull { it.name?.trim()?.takeIf(String::isNotBlank) }
                ?.distinct()
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    val autoBtGpsOn = state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_AUTO_BT_GPS_ENABLED] != "false"
    val autoStopOnDisconnect = state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_AUTO_STOP_ON_BT_DISCONNECT] != "false"
    val activeVehicleId = state.settings["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }

    var kia2023BtDraft by remember(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_KIA_2023_BT_NAME]) {
        mutableStateOf(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_KIA_2023_BT_NAME] ?: "Kia")
    }
    var kia2016BtDraft by remember(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_KIA_2016_BT_NAME]) {
        mutableStateOf(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_KIA_2016_BT_NAME].orEmpty())
    }
    var showBtConfig by remember { mutableStateOf(false) }
    var selectedTripForMap by remember { mutableStateOf<String?>(null) }

    val trips = remember(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON]) {
        BluetoothGpsTripEngine.parseTripsJson(state.settings[BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON])
    }

    val totalGpsMilesAll = remember(trips) { trips.sumOf { it.gpsMiles } }
    val totalGpsReimbAll = remember(trips) { trips.sumOf { it.reimbursementUsd } }

    BentoCard {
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (activeDrive != null) Color(0xFF059669) else Forest800,
                ) {
                    Icon(
                        imageVector = if (activeDrive != null) Icons.Default.MyLocation else Icons.Default.BluetoothConnected,
                        contentDescription = null,
                        tint = if (activeDrive != null) Color.White else Gold400,
                        modifier = Modifier.padding(10.dp).size(20.dp),
                    )
                }
                Column {
                    Text(
                        text = "Kia Bluetooth + Live GPS Route Intake",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Auto-starts when your Pixel connects to your Kia & saves route miles when you stop",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = if (activeDrive != null) "● LIVE GPS" else if (autoBtGpsOn) "Auto Ready" else "Manual",
                containerColor = if (activeDrive != null) Color(0xFF059669) else Gold500,
                contentColor = if (activeDrive != null) Color.White else Color(0xFF14221B),
            )
        }

        // Permission Guardrail Bar (Bluetooth + Fine Location + Background "Allow All the Time")
        if (!hasLocPerm || !hasBtPerm || !hasBgLocPerm) {
            TonalListTile(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = "1-Time Hands-Free Car Setup",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (!hasLocPerm || !hasBtPerm) {
                        "Grant Bluetooth & Precise Location so your Pixel detects your 2023 Kia Soul ignition and records GPS road miles."
                    } else {
                        "Tip: Tap 'Allow All the Time' in Location settings so GPS starts automatically even while your Pixel stays in your pocket."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!hasLocPerm || !hasBtPerm) {
                        Button(
                            onClick = {
                                val perms = buildList {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        add(Manifest.permission.BLUETOOTH_CONNECT)
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                fgPermLauncher.launch(perms)
                            },
                            shape = CircleShape,
                        ) {
                            Text("Enable Bluetooth & GPS", fontWeight = FontWeight.Bold)
                        }
                    } else if (!hasBgLocPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Button(
                            onClick = {
                                runCatching {
                                    val i = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    )
                                    context.startActivity(i)
                                }
                            },
                            shape = CircleShape,
                        ) {
                            Text("Set 'Allow All the Time'", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // LIVE RECORDING COCKPIT OR START DRIVE CONTROLS
        val snap = activeDrive
        if (snap != null) {
            val elapsedSec = ((nowMs - snap.startedAtEpochMs).coerceAtLeast(0L)) / 1000L
            val mm = elapsedSec / 60L
            val ss = elapsedSec % 60L
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0F261C),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = if (snap.triggerSource == "BLUETOOTH_AUTO") {
                                    "BLUETOOTH AUTO-DRIVE · ${snap.bluetoothDeviceName.ifBlank { "KIA SOUL" }.uppercase(Locale.US)}"
                                } else {
                                    "LIVE GPS ROUTE RECORDING"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Gold400,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.2f", snap.totalMiles)} GPS mi",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", mm, ss),
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.0f", snap.currentSpeedMph)} mph · ${snap.breadcrumbCount} pts",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD5E6DC),
                            )
                        }
                    }

                    Text(
                        text = "${snap.startPlaceLabel}  →  ${snap.currentNearestLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD5E6DC),
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (snap.recentPoints.size >= 2) {
                        GpsRoutePolylineCanvas(
                            points = snap.recentPoints,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp),
                        )
                    }

                    Button(
                        onClick = {
                            KiaGpsTripTrackerService.stopTrip(context)
                            Toast.makeText(context, "Stopping & saving Kia GPS route…", Toast.LENGTH_SHORT).show()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop Car & Save GPS Route Now", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        if (!KiaGpsTripTrackerService.hasLocationPermission(context)) {
                            fgPermLauncher.launch(
                                buildList {
                                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
                                }.toTypedArray()
                            )
                        } else {
                            KiaGpsTripTrackerService.startTrip(
                                context = context,
                                vehicleId = activeVehicleId,
                                triggerSource = "MANUAL_GPS",
                            )
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    modifier = Modifier.weight(1.3f),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start GPS Drive", fontWeight = FontWeight.ExtraBold)
                }

                OutlinedButton(
                    onClick = { showBtConfig = !showBtConfig },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (showBtConfig) "Hide Setup" else "Car Bluetooth", fontWeight = FontWeight.Bold)
                }
            }
        }

        // BLUETOOTH CAR TRIGGER & ALYSSA'S iPHONE 15 PLUS LINK DRAWER
        if (showBtConfig) {
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Start GPS When Kia Connects", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("Triggers automatically on Bluetooth ACL_CONNECTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = autoBtGpsOn,
                        onCheckedChange = {
                            viewModel.saveSetting(BluetoothGpsTripEngine.SETTINGS_KEY_AUTO_BT_GPS_ENABLED, if (it) "true" else "false")
                        },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Stop & Save When Car Turns Off", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("Finalizes route & Kia odometer on ACL_DISCONNECTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = autoStopOnDisconnect,
                        onCheckedChange = {
                            viewModel.saveSetting(BluetoothGpsTripEngine.SETTINGS_KEY_AUTO_STOP_ON_BT_DISCONNECT, if (it) "true" else "false")
                        },
                    )
                }

                if (pairedCarNames.isNotEmpty()) {
                    Text(
                        text = "Tap a Paired Bluetooth Device on Your Pixel for 2023 Kia Soul:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        pairedCarNames.forEach { devName ->
                            FilterChip(
                                selected = kia2023BtDraft.equals(devName, ignoreCase = true),
                                onClick = {
                                    kia2023BtDraft = devName
                                    viewModel.saveSetting(BluetoothGpsTripEngine.SETTINGS_KEY_KIA_2023_BT_NAME, devName)
                                    Toast.makeText(context, "Linked 2023 Kia Soul to '$devName'", Toast.LENGTH_SHORT).show()
                                },
                                label = { Text(devName) },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModernTextField(
                        value = kia2023BtDraft,
                        onValueChange = { kia2023BtDraft = it },
                        label = "2023 Kia Bluetooth Name",
                        modifier = Modifier.weight(1f),
                    )
                    ModernTextField(
                        value = kia2016BtDraft,
                        onValueChange = { kia2016BtDraft = it },
                        label = "2016 Kia BT (optional)",
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.saveSetting(BluetoothGpsTripEngine.SETTINGS_KEY_KIA_2023_BT_NAME, kia2023BtDraft.trim().ifBlank { "Kia" })
                            viewModel.saveSetting(BluetoothGpsTripEngine.SETTINGS_KEY_KIA_2016_BT_NAME, kia2016BtDraft.trim())
                            Toast.makeText(context, "Saved Kia Bluetooth names!", Toast.LENGTH_SHORT).show()
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Car Names", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val alyssaUrl = "https://geisty3-design.github.io/geist-command-center/?profile=alyssa"
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Alyssa — open this in Safari on your iPhone 15 Plus, then tap Share -> Add to Home Screen for our Geist Command Center (2016 Kia Soul, Family Hub & Kids' Scoutbook):\n$alyssaUrl",
                                )
                            }
                            context.startActivity(Intent.createChooser(share, "Send to Alyssa's iPhone 15 Plus"))
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Alyssa iPhone Link", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // RECORDED GPS TRIP & ROUTE LEDGER
        if (trips.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Logged GPS Drives (${trips.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${String.format(Locale.US, "%.1f", totalGpsMilesAll)} mi · ${CommuteMath.formatUsd(totalGpsReimbAll)} reimb",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }

            trips.take(8).forEach { trip ->
                val polyPts = remember(trip.encodedPolyline) { BluetoothGpsTripEngine.decodePolyline(trip.encodedPolyline) }
                val showMap = selectedTripForMap == trip.id || trips.first().id == trip.id

                TonalListTile(
                    onClick = {
                        selectedTripForMap = if (selectedTripForMap == trip.id) null else trip.id
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${trip.dateIso} · ${if (trip.vehicleId == "kia-2016") "2016 Soul" else "2023 Soul"} · ${if (trip.triggerSource == "BLUETOOTH_AUTO") "BT Auto" else "GPS"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${trip.startPlaceLabel} → ${trip.endPlaceLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            val badgeLine = when (trip.tripCategory) {
                                "WORK_CLINIC" -> "${trip.gpsMiles} GPS mi (${trip.durationMinutes}m) · Reimb ${trip.reimbursableMiles} mi = ${CommuteMath.formatUsd(trip.reimbursementUsd)}"
                                "SCOUTING" -> "${trip.gpsMiles} GPS mi (${trip.durationMinutes}m) · IRS Scout ${CommuteMath.formatUsd(trip.scoutingDeductibleUsd)}"
                                else -> "${trip.gpsMiles} GPS mi (${trip.durationMinutes}m) · Personal (Odo +${trip.odometerAppliedMiles} mi)"
                            }
                            Text(
                                text = badgeLine,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    runCatching {
                                        val gpxDir = File(context.cacheDir, "exports").apply { mkdirs() }
                                        val gpxFile = File(gpxDir, "Kia_GPS_Route_${trip.dateIso}_${trip.id.take(6)}.gpx")
                                        gpxFile.writeText(BluetoothGpsTripEngine.exportTripGpx(trip))
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", gpxFile)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/gpx+xml"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export GPX Route"))
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Route, contentDescription = "Export GPX", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    val remaining = trips.filterNot { it.id == trip.id }
                                    viewModel.saveSetting(
                                        BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON,
                                        BluetoothGpsTripEngine.encodeTripsJson(remaining),
                                    )
                                    if (trip.odometerAppliedMiles > 0) {
                                        state.vehicles.firstOrNull { it.id == trip.vehicleId }?.let { veh ->
                                            viewModel.updateVehicleOdometer(veh, (veh.odometer - trip.odometerAppliedMiles).coerceAtLeast(0))
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete GPS Trip", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (showMap && polyPts.size >= 2) {
                        GpsRoutePolylineCanvas(
                            points = polyPts,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "WORK_CLINIC" to "Clinic ($0.76)",
                            "SCOUTING" to "Scouting ($0.14)",
                            "PERSONAL" to "Personal",
                        ).forEach { (cat, lbl) ->
                            FilterChip(
                                selected = trip.tripCategory == cat,
                                onClick = {
                                    val updatedTrip = BluetoothGpsTripEngine.reclassifyTrip(
                                        trip = trip,
                                        newCategory = cat,
                                        allTrips = trips,
                                        settings = state.settings,
                                    )
                                    val nextAll = trips.map { if (it.id == trip.id) updatedTrip else it }
                                    viewModel.saveSetting(
                                        BluetoothGpsTripEngine.SETTINGS_KEY_TRIPS_JSON,
                                        BluetoothGpsTripEngine.encodeTripsJson(nextAll),
                                    )
                                },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsRoutePolylineCanvas(
    points: List<Pair<Double, Double>>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0A1A13))
            .padding(12.dp),
    ) {
        if (points.isEmpty()) return@Canvas
        val minLat = points.minOf { it.first }
        val maxLat = points.maxOf { it.first }
        val minLon = points.minOf { it.second }
        val maxLon = points.maxOf { it.second }
        val latSpan = (maxLat - minLat).coerceAtLeast(0.002)
        val lonSpan = (maxLon - minLon).coerceAtLeast(0.002)

        fun mapPt(lat: Double, lon: Double): Offset {
            val nx = ((lon - minLon) / lonSpan).toFloat().coerceIn(0f, 1f)
            val ny = (1.0 - ((lat - minLat) / latSpan)).toFloat().coerceIn(0f, 1f)
            return Offset(
                x = 12f + nx * (size.width - 24f).coerceAtLeast(1f),
                y = 12f + ny * (size.height - 24f).coerceAtLeast(1f),
            )
        }

        // Subtle grid lines
        val gridCol = Color.White.copy(alpha = 0.07f)
        for (i in 1..3) {
            val y = size.height * (i / 4f)
            drawLine(gridCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            val x = size.width * (i / 4f)
            drawLine(gridCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        }

        val mapped = points.map { (lat, lon) -> mapPt(lat, lon) }
        if (mapped.size >= 2) {
            val path = Path().apply {
                moveTo(mapped.first().x, mapped.first().y)
                for (i in 1 until mapped.size) {
                    lineTo(mapped[i].x, mapped[i].y)
                }
            }
            drawPath(
                path = path,
                color = Gold400.copy(alpha = 0.28f),
                style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = Color(0xFF34D399),
                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        // Start pin (Emerald) & End pin (Gold)
        drawCircle(color = Color(0xFF34D399), radius = 7f, center = mapped.first())
        drawCircle(color = Gold400, radius = 8f, center = mapped.last())
    }
}
