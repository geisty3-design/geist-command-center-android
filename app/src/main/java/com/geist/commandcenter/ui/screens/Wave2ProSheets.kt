package com.geist.commandcenter.ui.screens

import android.Manifest
import android.app.Activity
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.ocr.DeviceOcrEngine
import com.geist.commandcenter.ocr.OcrScheduleParser
import com.geist.commandcenter.pdf.GeistPdfExporter
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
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
import java.io.File

// ============================================================================
// 1. ON-DEVICE ML KIT CAMERA SCHEDULE, SERVICE STICKER & CREDENTIAL SCANNER
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CameraOcrScannerModalSheet(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialMode: String = "schedule", // schedule | service | credential
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var scanMode by remember { mutableStateOf(initialMode) }
    var ocrText by remember { mutableStateOf("") }
    var recognizing by remember { mutableStateOf(false) }
    var statusBanner by remember {
        mutableStateOf("Snap a photo or choose a screenshot — 100% offline on-device ML Kit OCR.")
    }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val selectedShiftChecks = remember { mutableStateMapOf<String, Boolean>() }

    // Full-res Camera Photo capture via FileProvider
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        if (saved && uri != null) {
            recognizing = true
            statusBanner = "Reading text offline with on-device ML Kit..."
            scope.launch {
                val res = DeviceOcrEngine.recognizeUri(context, uri)
                recognizing = false
                res.onSuccess { recognized ->
                    ocrText = recognized
                    statusBanner = if (recognized.isBlank()) {
                        "No text detected in photo — try brighter light or paste text below."
                    } else {
                        "Scanned ${recognized.lines().count { it.isNotBlank() }} lines offline."
                    }
                }.onFailure { err ->
                    statusBanner = err.localizedMessage ?: "Unable to read photo; paste text below."
                }
            }
        }
    }

    // Gallery / Screenshot picker
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            recognizing = true
            statusBanner = "Reading screenshot offline with on-device ML Kit..."
            scope.launch {
                val res = DeviceOcrEngine.recognizeUri(context, uri)
                recognizing = false
                res.onSuccess { recognized ->
                    ocrText = recognized
                    statusBanner = if (recognized.isBlank()) {
                        "No text found in image — paste schedule or card text below."
                    } else {
                        "Scanned ${recognized.lines().count { it.isNotBlank() }} lines offline."
                    }
                }.onFailure { err ->
                    statusBanner = err.localizedMessage ?: "Unable to read image; paste text below."
                }
            }
        }
    }

    val deduct = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val rate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val activeVehicleId = state.settings["activeVehicleId"] ?: "kia-2023"
    val activeVehicle = state.vehicles.firstOrNull { it.id == activeVehicleId } ?: state.vehicles.firstOrNull()

    val parsedShifts = remember(ocrText, state.clinics) {
        OcrScheduleParser.parseClinicShifts(ocrText, state.clinics)
    }
    val parsedService = remember(ocrText) {
        if (ocrText.isBlank()) null else OcrScheduleParser.parseServiceStickerOrReceipt(ocrText)
    }
    val parsedCredential = remember(ocrText) {
        if (ocrText.isBlank()) null else OcrScheduleParser.parseCredentialCard(ocrText)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Pixel Camera & Screenshot Scanner",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = statusBanner,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SegmentedPillRow(
                options = listOf(
                    "schedule" to "Clinic Shifts",
                    "service" to "Kia Sticker",
                    "credential" to "CCMA / YPT",
                ),
                selected = scanMode,
                onSelect = { scanMode = it },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        runCatching {
                            val camDir = File(context.cacheDir, "camera").apply { mkdirs() }
                            val photoFile = File(camDir, "ocr_capture_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                photoFile,
                            )
                            pendingCameraUri = uri
                            takePictureLauncher.launch(uri)
                        }.onFailure {
                            statusBanner = "Camera unavailable — pick a photo from Gallery or paste text below."
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Snap Photo", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { pickImageLauncher.launch("image/*") },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Screenshot", fontWeight = FontWeight.Bold)
                }
            }

            if (recognizing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                    Text("Recognizing text on device...", style = MaterialTheme.typography.labelMedium)
                }
            }

            ModernTextField(
                value = ocrText,
                onValueChange = { ocrText = it },
                label = when (scanMode) {
                    "service" -> "Scanned Sticker / Receipt Text (or type/paste)"
                    "credential" -> "Scanned Certificate / Card Text (or type/paste)"
                    else -> "Scanned Schedule Text (e.g. '12/21 Lancaster 7:30a-4:00p')"
                },
                singleLine = false,
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            // -----------------------------------------------------------------
            // MODE A: CLINIC SHIFT SCHEDULE PREVIEW & 1-TAP BULK IMPORT
            // -----------------------------------------------------------------
            if (scanMode == "schedule") {
                if (parsedShifts.isEmpty()) {
                    Text(
                        text = "Tip: Snap a photo of a printed schedule or email screenshot containing dates and any of your 51 Dermatology Partners clinic names (Exeter, Lancaster, Lewisburg, Wyomissing, Hanover, etc.).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Detected ${parsedShifts.size} Clinic Shift(s)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    parsedShifts.forEach { cand ->
                        val key = "${cand.dateIso}_${cand.clinicId}"
                        val checked = selectedShiftChecks[key] ?: true
                        val clinicObj = state.clinics.firstOrNull { it.id == cand.clinicId }
                        val payout = CommuteMath.formatUsd(
                            CommuteMath.reimbursementDollars(cand.roundTripMiles, deduct, rate, cand.clinicId)
                        )
                        TonalListTile {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { selectedShiftChecks[key] = it },
                                    )
                                    Column {
                                        Text(
                                            text = "${cand.dateIso} · ${cand.clinicName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${CommuteMath.formatTime12h(cand.startTime)}–${CommuteMath.formatTime12h(cand.endTime)} · ${cand.roundTripMiles} mi RT · ${if (cand.isReimbursable) "Reimb $payout" else "$0.00 Local"}${if (clinicObj != null) "" else ""}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val toImport = parsedShifts.filter { selectedShiftChecks["${it.dateIso}_${it.clinicId}"] ?: true }
                    ExpressivePrimaryButton(
                        text = "Import ${toImport.size} Checked Shift(s)",
                        icon = Icons.Default.Check,
                        enabled = toImport.isNotEmpty(),
                        containerColor = Forest800,
                        contentColor = Color.White,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            toImport.forEach { cand ->
                                val clinic = state.clinics.firstOrNull { it.id == cand.clinicId } ?: return@forEach
                                viewModel.logClinicShift(
                                    dateIso = cand.dateIso,
                                    clinic = clinic,
                                    startTime = cand.startTime,
                                    endTime = cand.endTime,
                                    bufferMinutes = 15,
                                    vehicleId = activeVehicleId,
                                    applyImmediately = false,
                                    notes = "Imported via Pixel Camera OCR",
                                )
                            }
                            onDismiss()
                        },
                    )
                }
            }

            // -----------------------------------------------------------------
            // MODE B: KIA SOUL OIL / TIRE SERVICE STICKER OR RECEIPT
            // -----------------------------------------------------------------
            if (scanMode == "service" && parsedService != null && activeVehicle != null) {
                var editServiceType by remember(parsedService) { mutableStateOf(parsedService.serviceType) }
                var editServiceDate by remember(parsedService) { mutableStateOf(parsedService.dateIso) }
                var editOdo by remember(parsedService) {
                    mutableStateOf(
                        if (parsedService.odometer > 0) parsedService.odometer.toString() else activeVehicle.odometer.toString()
                    )
                }

                BentoCard {
                    Text(
                        text = "Ready for ${activeVehicle.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    ModernTextField(
                        value = editServiceType,
                        onValueChange = { editServiceType = it },
                        label = "Detected Service Type",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DatePickerPill(
                            label = "Service Date",
                            dateIso = editServiceDate,
                            onDateSelected = { editServiceDate = it },
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = editOdo,
                            onValueChange = { editOdo = it.filter(Char::isDigit) },
                            label = "Odometer (mi)",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ExpressivePrimaryButton(
                        text = "Save Service to ${activeVehicle.name}",
                        icon = Icons.Default.Check,
                        containerColor = Forest800,
                        contentColor = Color.White,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            val odoInt = editOdo.toIntOrNull() ?: activeVehicle.odometer
                            viewModel.logVehicleService(
                                vehicle = activeVehicle,
                                serviceType = editServiceType,
                                dateIso = editServiceDate,
                                odometer = odoInt,
                                notes = "Scanned via Pixel Camera OCR",
                            )
                            onDismiss()
                        },
                    )
                }
            }

            // -----------------------------------------------------------------
            // MODE C: CCMA / CPR / SCOUTING AMERICA YPT CREDENTIAL CARD
            // -----------------------------------------------------------------
            if (scanMode == "credential" && parsedCredential != null) {
                var editTitle by remember(parsedCredential) { mutableStateOf(parsedCredential.title) }
                var editCat by remember(parsedCredential) { mutableStateOf(parsedCredential.category) }
                var editNum by remember(parsedCredential) { mutableStateOf(parsedCredential.credentialNumber) }
                var editExp by remember(parsedCredential) { mutableStateOf(parsedCredential.expirationDateIso) }

                BentoCard {
                    Text(
                        text = "Detected Credential Card",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    ModernTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = "Credential Title",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Clinical", "Scouting").forEach { cat ->
                            FilterChip(
                                selected = editCat == cat,
                                onClick = { editCat = cat },
                                label = { Text(cat) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModernTextField(
                            value = editNum,
                            onValueChange = { editNum = it },
                            label = "Cert / Member ID",
                            modifier = Modifier.weight(1f),
                        )
                        DatePickerPill(
                            label = "Expires",
                            dateIso = editExp,
                            onDateSelected = { editExp = it },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ExpressivePrimaryButton(
                        text = "Save to Credentials Vault",
                        icon = Icons.Default.Check,
                        containerColor = Forest800,
                        contentColor = Color.White,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            viewModel.saveCredential(
                                id = null,
                                title = editTitle,
                                category = editCat,
                                credentialNumber = editNum,
                                expirationDateIso = editExp,
                                ceuEarned = 0.0,
                                ceuTarget = if (editCat == "Clinical") 10.0 else 0.0,
                                referenceUrl = "",
                                notes = "Scanned via Pixel Camera OCR",
                            )
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. KIA SOUL HOP-IN COMMUTE MODE SHEET (NFC STICKER + BLUETOOTH + ANDROID AUTO)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HopInCommuteModalSheet(
    state: GeistUiState,
    viewModel: GeistViewModel,
    forceHeadingHomeInitial: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var forceHome by remember { mutableStateOf(forceHeadingHomeInitial) }
    var nfcArming by remember { mutableStateOf(false) }
    var nfcStatus by remember {
        mutableStateOf("Tap 'Program NFC Sticker' and hold a blank dashboard sticker to the back of your Pixel.")
    }

    val btEnabled = state.settings["kiaBluetoothTriggerEnabled"] != "false"
    var btKeyword by remember(state.settings["kiaBluetoothKeyword"]) {
        mutableStateOf(state.settings["kiaBluetoothKeyword"] ?: "Kia")
    }
    val btAutoSpeak = state.settings["kiaBluetoothAutoSpeak"] == "true"
    val alyssaPhone = state.settings["alyssaPhone"].orEmpty()

    val btPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.saveSetting("kiaBluetoothTriggerEnabled", granted.toString())
    }

    DisposableEffect(Unit) {
        onDispose {
            HopInCommuteManager.stopSpeaking()
            if (activity != null && nfcArming) {
                HopInCommuteManager.cancelNfcStickerWriter(activity)
            }
        }
    }

    val snapshot = remember(state.clinics, state.shifts, state.timeEntries, state.settings, forceHome) {
        HopInCommuteManager.buildSnapshot(
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            settings = state.settings,
            forceHeadingHome = forceHome,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold500)
                    Text(
                        text = "Kia Soul Hop-In Commute",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                StatusCapsule(
                    text = if (snapshot.isHeadingHome) "Heading Home" else "To Clinic",
                    containerColor = Forest800,
                    contentColor = Gold400,
                )
            }

            SegmentedPillRow(
                options = listOf(
                    "clinic" to "Morning Clinic Route",
                    "home" to "Heading Home (19508)",
                ),
                selected = if (snapshot.isHeadingHome) "home" else "clinic",
                onSelect = { forceHome = (it == "home") },
            )

            ExpressiveHeroCard {
                Text(
                    text = snapshot.headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
                Text(
                    text = snapshot.spokenScript,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            HopInCommuteManager.launchTurnByTurnMaps(context, snapshot.mapsNavigationUri)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF0F241A)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (snapshot.isHeadingHome) "Route Home" else "Start Route", fontWeight = FontWeight.ExtraBold)
                    }

                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            HopInCommuteManager.speakBriefing(context, snapshot.spokenScript)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f), contentColor = Color.White),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Speak Briefing", fontWeight = FontWeight.Bold)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (snapshot.activeEntry == null && snapshot.clinic != null) {
                        OutlinedButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                viewModel.clockIn(snapshot.clinic.id, "Clocked in via Kia Hop-In Mode")
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold400),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clock In · ${snapshot.clinic.name}", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            HopInCommuteManager.launchAlyssaEtaSms(context, alyssaPhone, snapshot.alyssaEtaSmsBody)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Text Alyssa ETA", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // NFC Dashboard Tag Programmer Card
            BentoCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Nfc, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Kia Dashboard NFC Sticker",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = nfcStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        if (activity == null) return@Button
                        if (nfcArming) {
                            HopInCommuteManager.cancelNfcStickerWriter(activity)
                            nfcArming = false
                            nfcStatus = "NFC writer cancelled."
                        } else {
                            nfcStatus = "Hold your Pixel steady against a blank NFC sticker right now..."
                            nfcArming = HopInCommuteManager.armNfcStickerWriter(activity) { ok, msg ->
                                nfcArming = false
                                nfcStatus = msg
                                if (ok) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (nfcArming) Gold500 else Forest800,
                        contentColor = if (nfcArming) Color(0xFF0F241A) else Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Nfc, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (nfcArming) "Waiting for NFC Sticker... (Tap to Cancel)" else "Program Kia Dashboard NFC Sticker",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Kia Bluetooth Auto-Trigger + Android Auto Status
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
                        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Kia Soul Bluetooth Auto-Trigger", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Surfaces 1-tap route & briefing whenever your Pixel connects to Kia Bluetooth",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = btEnabled,
                        onCheckedChange = { next ->
                            if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                viewModel.saveSetting("kiaBluetoothTriggerEnabled", next.toString())
                            }
                        },
                    )
                }

                ModernTextField(
                    value = btKeyword,
                    onValueChange = {
                        btKeyword = it
                        viewModel.saveSetting("kiaBluetoothKeyword", it)
                    },
                    label = "Car Bluetooth Name Match (e.g. Kia)",
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Auto-read morning briefing aloud on Bluetooth connect",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = btAutoSpeak,
                        onCheckedChange = { viewModel.saveSetting("kiaBluetoothAutoSpeak", it.toString()) },
                    )
                }

                HorizontalDivider()

                Text(
                    text = "Android Auto Ready: Plug in or connect wirelessly in your 2023 Kia Soul to open Geist Command Center directly on your car display.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Quick Annual / Period PDF Packet Export Shortcut right inside Commute Sheet too
            OutlinedButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    scope.launch {
                        val pdfFile = withContext(Dispatchers.IO) {
                            GeistPdfExporter.exportTravelCcmaAnnualPacketPdf(
                                context = context,
                                periodTitle = "${java.time.LocalDate.now().year} Travel CCMA Digest",
                                shifts = state.shifts,
                                clinics = state.clinics,
                                timeEntries = state.timeEntries,
                                vehicles = state.vehicles,
                                serviceLogs = state.serviceLogs,
                                deductionMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull()
                                    ?: CommuteMath.DEFAULT_DEDUCTION_MILES,
                                ratePerMile = state.settings["reimbRatePerMile"]?.toDoubleOrNull()
                                    ?: CommuteMath.DEFAULT_RATE_PER_MILE,
                                settings = state.settings,
                            )
                        }
                        GeistPdfExporter.sharePdfFile(context, pdfFile, "Share Travel CCMA Mileage & Payroll PDF")
                    }
                },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export Travel CCMA Mileage & Hours PDF Packet", fontWeight = FontWeight.Bold)
            }
        }
    }
}
