package com.geist.commandcenter.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

@Composable
fun ClinicCommuteScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()
    val syncedGeistKeys = remember(hubState.unifiedEvents) {
        hubState.unifiedEvents.mapNotNull { it.geistSyncKey.takeIf(String::isNotBlank) }.toSet()
    }
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val activeVehicle = state.vehicles.find { it.id == activeVehicleId } ?: state.vehicles.firstOrNull()
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    var selectedClinicId by remember { mutableStateOf("douglassville") }
    var clinicSearchQuery by remember { mutableStateOf("") }
    var selectedStateFilter by remember { mutableStateOf("ALL") }
    var showFullDirectory by remember { mutableStateOf(false) }

    var shiftDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var startTime by remember { mutableStateOf("08:00") }
    var endTime by remember { mutableStateOf("16:30") }
    var bufferText by remember { mutableStateOf("15") }
    var shiftNotes by remember { mutableStateOf("") }
    var applyImmediately by remember { mutableStateOf(false) }

    var odoInput by remember { mutableStateOf("") }
    var showServiceDialog by remember { mutableStateOf(false) }

    val paCount = remember(state.clinics) { state.clinics.count { it.state == "PA" } }
    val deCount = remember(state.clinics) { state.clinics.count { it.state == "DE" } }
    val mdCount = remember(state.clinics) { state.clinics.count { it.state == "MD" } }

    val filteredClinics = remember(state.clinics, selectedStateFilter, clinicSearchQuery) {
        val q = clinicSearchQuery.trim().lowercase(Locale.US)
        state.clinics.filter { c ->
            val matchesState = selectedStateFilter == "ALL" || c.state.equals(selectedStateFilter, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                c.name.lowercase(Locale.US).contains(q) ||
                c.address.lowercase(Locale.US).contains(q) ||
                c.routeNote.lowercase(Locale.US).contains(q) ||
                c.state.lowercase(Locale.US).contains(q)
            matchesState && matchesQuery
        }
    }

    fun openMapsDirections(clinic: ClinicEntity) {
        val dest = clinic.address.ifBlank { "Dermatology Partners ${clinic.name}" }
        val url = "https://www.google.com/maps/dir/?api=1&origin=" +
            Uri.encode("Birdsboro, PA 19508") +
            "&destination=" + Uri.encode(dest)
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    val selectedClinic = clinicMap[selectedClinicId] ?: state.clinics.firstOrNull()
    val bufferMin = bufferText.toIntOrNull() ?: 15
    val previewRt = selectedClinic?.let { CommuteMath.roundTripMiles(it.oneWayMiles) } ?: 0.0
    val previewLeave = selectedClinic?.let { CommuteMath.computeLeaveBy24(startTime, it.estDriveMinutes, bufferMin) } ?: ""

    val totalMiles = state.shifts.sumOf { it.roundTripMiles }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header + Vehicle Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "DERMATOLOGY PARTNERS (${state.clinics.size} CLINICS) · FROM BIRDSBORO, PA (19508)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Gold500,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("Travel CCMA Clinic & Commute", style = MaterialTheme.typography.headlineMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    state.vehicles.forEach { v ->
                        FilterChip(
                            selected = v.id == activeVehicle?.id,
                            onClick = { viewModel.saveSetting("activeVehicleId", v.id) },
                            leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(v.name) },
                        )
                    }
                }
            }
        }

        // Live Commute Preview Banner + Shift Logger
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Log Rotating Clinic Shift", style = MaterialTheme.typography.titleMedium)

                    if (selectedClinic != null) {
                        Surface(color = Forest800, shape = RoundedCornerShape(14.dp)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text("LEAVE BY (19508)", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD0E3D8))
                                        Text(
                                            CommuteMath.formatTime12h(previewLeave),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = FontFamily.Monospace,
                                            color = Gold400,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("ROUND-TRIP", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD0E3D8))
                                        Text(
                                            "$previewRt mi · ${selectedClinic.estDriveMinutes}m 1-way",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${selectedClinic.name} · ${selectedClinic.state}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (selectedClinic.address.isNotBlank()) {
                                            Text(
                                                selectedClinic.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFD0E3D8),
                                            )
                                        }
                                        Text(
                                            selectedClinic.routeNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Gold400,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { openMapsDirections(selectedClinic) },
                                        border = BorderStroke(1.dp, Gold400),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Maps", color = Gold400, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    // State Filter + Search across all 51 Dermatology Partners locations
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        listOf(
                            "ALL" to "All (${state.clinics.size})",
                            "PA" to "PA ($paCount)",
                            "DE" to "DE ($deCount)",
                            "MD" to "MD ($mdCount)",
                        ).forEach { (code, label) ->
                            FilterChip(
                                selected = selectedStateFilter == code,
                                onClick = { selectedStateFilter = code },
                                label = { Text(label) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = clinicSearchQuery,
                        onValueChange = { clinicSearchQuery = it },
                        placeholder = { Text("Search ${state.clinics.size} clinics (city, street, zip, route)...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (clinicSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { clinicSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        "Select Clinic (${filteredClinics.size} shown, sorted closest to 19508):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        filteredClinics.forEach { c ->
                            val picked = c.id == selectedClinicId
                            Surface(
                                modifier = Modifier.clickable { selectedClinicId = c.id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (picked) Forest800 else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (picked) Gold500 else MaterialTheme.colorScheme.outline),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        c.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (picked) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "${CommuteMath.roundTripMiles(c.oneWayMiles)} mi RT · ~${c.estDriveMinutes}m · ${c.state}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (picked) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = shiftDate,
                            onValueChange = { shiftDate = it },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f),
                        )
                        OutlinedTextField(
                            value = bufferText,
                            onValueChange = { bufferText = it },
                            label = { Text("Buffer min") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        value = shiftNotes,
                        onValueChange = { shiftNotes = it },
                        label = { Text("Shift / Provider Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { applyImmediately = !applyImmediately },
                    ) {
                        Checkbox(checked = applyImmediately, onCheckedChange = { applyImmediately = it })
                        Text(
                            "Add $previewRt mi to ${activeVehicle?.name ?: "vehicle"} immediately",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Button(
                        onClick = {
                            if (selectedClinic != null && activeVehicle != null) {
                                viewModel.logClinicShift(
                                    dateIso = shiftDate,
                                    clinic = selectedClinic,
                                    startTime = startTime,
                                    endTime = endTime,
                                    bufferMinutes = bufferMin,
                                    vehicleId = activeVehicle.id,
                                    applyImmediately = applyImmediately,
                                    notes = shiftNotes,
                                )
                                shiftNotes = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Log Clinic Shift")
                    }
                }
            }
        }

        // Vehicle Maintenance Card
        activeVehicle?.let { veh ->
            item {
                val oilDriven = (veh.odometer - veh.lastOilOdometer).coerceAtLeast(0)
                val oilLeft = veh.oilIntervalMiles - oilDriven
                val oilProgress = (oilDriven.toFloat() / veh.oilIntervalMiles.coerceAtLeast(1)).coerceIn(0f, 1f)

                val tireDriven = (veh.odometer - veh.lastTireOdometer).coerceAtLeast(0)
                val tireLeft = veh.tireIntervalMiles - tireDriven
                val tireProgress = (tireDriven.toFloat() / veh.tireIntervalMiles.coerceAtLeast(1)).coerceIn(0f, 1f)
                val vehLogs = state.serviceLogs.filter { it.vehicleId == veh.id }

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
                                Text(veh.name, style = MaterialTheme.typography.titleMedium)
                                Text(veh.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { showServiceDialog = true }) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Log Service")
                            }
                        }

                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("ODOMETER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        String.format(Locale.US, "%,d mi", veh.odometer),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = odoInput,
                                        onValueChange = { odoInput = it },
                                        placeholder = { Text("New mi") },
                                        singleLine = true,
                                        modifier = Modifier.width(104.dp),
                                    )
                                    Button(
                                        onClick = {
                                            odoInput.toIntOrNull()?.let { viewModel.updateVehicleOdometer(veh, it) }
                                            odoInput = ""
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                    ) { Text("Set") }
                                }
                            }
                        }

                        // Oil progress
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Oil Change (${veh.oilIntervalMiles} mi)", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    if (oilLeft <= 0) "Overdue ${-oilLeft} mi" else "$oilLeft mi left",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (oilLeft <= 500) MaterialTheme.colorScheme.error else Gold500,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { oilProgress },
                                modifier = Modifier.fillMaxWidth().height(8.dp),
                                color = if (oilLeft <= 500) MaterialTheme.colorScheme.error else Forest800,
                            )
                            Text(
                                "Last oil: ${veh.lastOilOdometer} mi · Next due: ${veh.lastOilOdometer + veh.oilIntervalMiles} mi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Tire progress
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Tire Rotation (${veh.tireIntervalMiles} mi)", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    if (tireLeft <= 0) "Due now" else "$tireLeft mi left",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { tireProgress },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = Gold500,
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("PA Inspection Due:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(veh.inspectionDue, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (vehLogs.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Recent Service History", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            vehLogs.forEach { log ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${log.serviceType} (${log.dateIso})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text("${log.odometer} mi", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Logged Shifts List
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rotating Shift Schedule (${state.shifts.size})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            String.format(Locale.US, "%.1f mi", totalMiles),
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Monospace,
                            color = Gold500,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    state.shifts.forEach { shift ->
                        val clinicName = clinicMap[shift.clinicId]?.name ?: shift.clinicId
                        val isOnGCal = "shift:${shift.id}" in syncedGeistKeys
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("$clinicName · ${shift.dateIso}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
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
                                        "Leave ${CommuteMath.formatTime12h(shift.leaveBy)} · ${shift.roundTripMiles} mi RT · ${CommuteMath.formatTime12h(shift.startTime)}–${CommuteMath.formatTime12h(shift.endTime)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (shift.notes.isNotBlank()) Text(shift.notes, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (shift.mileageApplied) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Logged", tint = Forest800, modifier = Modifier.size(18.dp))
                                    } else {
                                        TextButton(onClick = { viewModel.applyShiftMileage(shift) }) { Text("+Odo") }
                                    }
                                    IconButton(onClick = { viewModel.syncShiftToGoogleCalendar(context, shift, openFallback = true) }) {
                                        Icon(
                                            Icons.Default.CalendarMonth,
                                            contentDescription = "Add shift to Google Calendar",
                                            tint = if (isOnGCal) Forest800 else Gold500,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteShift(shift.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete shift", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Complete Dermatology Partners Clinic Directory (PA / DE / MD)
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
                            Text(
                                "Clinic Directory (${filteredClinics.size} of ${state.clinics.size})",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "PA ($paCount) · DE ($deCount) · MD ($mdCount) — tap to select for shift",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showFullDirectory = !showFullDirectory }) {
                            Text(if (showFullDirectory) "Show Less" else "Show All ${filteredClinics.size}")
                        }
                    }

                    val visibleClinics = if (showFullDirectory || clinicSearchQuery.isNotBlank() || selectedStateFilter != "ALL") {
                        filteredClinics
                    } else {
                        filteredClinics.take(10)
                    }

                    visibleClinics.forEach { c ->
                        val picked = c.id == selectedClinicId
                        Surface(
                            modifier = Modifier.clickable { selectedClinicId = c.id },
                            shape = RoundedCornerShape(12.dp),
                            color = if (picked) Forest800.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (picked) Gold500 else Color.Transparent),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${c.name} · ${c.state}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (c.address.isNotBlank()) {
                                        Text(
                                            c.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        "${CommuteMath.roundTripMiles(c.oneWayMiles)} mi RT · ~${c.estDriveMinutes}m 1-way · ${c.routeNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = Gold500,
                                    )
                                }
                                IconButton(onClick = { openMapsDirections(c) }) {
                                    Icon(Icons.Default.Map, contentDescription = "Directions to ${c.name}", tint = Forest800)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showServiceDialog && activeVehicle != null) {
        var sType by remember { mutableStateOf("Oil & Filter Change") }
        var sDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var sOdo by remember { mutableStateOf(activeVehicle.odometer.toString()) }
        var sNotes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showServiceDialog = false },
            title = { Text("Log Maintenance — ${activeVehicle.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Oil & Filter Change", "Tire Rotation", "PA State Inspection", "Brake Service").forEach { opt ->
                            FilterChip(selected = sType == opt, onClick = { sType = opt }, label = { Text(opt) })
                        }
                    }
                    OutlinedTextField(value = sDate, onValueChange = { sDate = it }, label = { Text("Date") }, singleLine = true)
                    OutlinedTextField(value = sOdo, onValueChange = { sOdo = it }, label = { Text("Odometer") }, singleLine = true)
                    OutlinedTextField(value = sNotes, onValueChange = { sNotes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.logVehicleService(activeVehicle, sType, sDate, sOdo.toIntOrNull() ?: activeVehicle.odometer, sNotes)
                    showServiceDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showServiceDialog = false }) { Text("Cancel") } },
        )
    }
}
