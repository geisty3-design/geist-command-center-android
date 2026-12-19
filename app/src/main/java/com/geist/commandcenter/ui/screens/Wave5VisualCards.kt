package com.geist.commandcenter.ui.screens

import android.graphics.BitmapFactory
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.ClinicGeoCatalog
import com.geist.commandcenter.data.ClinicPhotoAttachment
import com.geist.commandcenter.data.ClinicPhotoAttachmentStore
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.io.File
import kotlin.math.hypot

// ============================================================================
// 1. WAVE 5.1: INTERACTIVE 51-CLINIC PA–DE–MD HIGHWAY PIN MAP CARD
// ============================================================================

@Composable
fun InteractiveClinicPinMapCard(
    clinics: List<ClinicEntity>,
    selectedClinic: ClinicEntity?,
    startTime24: String,
    bufferMin: Int,
    deductionMiles: Double,
    ratePerMile: Double,
    onSelectClinic: (ClinicEntity) -> Unit,
    onNavigateClinic: (ClinicEntity) -> Unit,
    onOpenWhatIf: (ClinicEntity) -> Unit,
) {
    val view = LocalView.current
    var region by remember { mutableStateOf("ALL") } // ALL | CORE | PA | DE | MD
    val bounds = remember(region) { ClinicGeoCatalog.boundsForRegion(region) }
    val pins = remember(clinics, region) { ClinicGeoCatalog.projectClinics(clinics, region) }
    val homeNorm = remember(bounds) {
        ClinicGeoCatalog.projectPoint(ClinicGeoCatalog.BIRDSBORO_LAT, ClinicGeoCatalog.BIRDSBORO_LON, bounds)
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
            ) {
                Icon(Icons.Default.Map, contentDescription = null, tint = Gold500)
                Text(
                    text = "51-Clinic Highway Pin Map",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Text(
                text = "${pins.size} Pins",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }

        SegmentedPillRow(
            options = listOf(
                "ALL" to "Tri-State (51)",
                "CORE" to "422/222 Core",
                "DE" to "DE (7)",
                "MD" to "MD (4)",
            ),
            selected = region,
            onSelect = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                region = it
            },
        )

        // Interactive Topographic Dark Emerald Highway Map Canvas
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF081711),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(pins) {
                            detectTapGestures { tapOffset ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val nearest = pins.minByOrNull { pin ->
                                    hypot(pin.normX * w - tapOffset.x, pin.normY * h - tapOffset.y)
                                }
                                if (nearest != null) {
                                    val dist = hypot(nearest.normX * w - tapOffset.x, nearest.normY * h - tapOffset.y)
                                    if (dist <= 76f) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                        onSelectClinic(nearest.clinic)
                                    }
                                }
                            }
                        }
                ) {
                    val w = size.width
                    val h = size.height

                    // Subtle radar distance rings radiating from Birdsboro 19508
                    val homeOffset = Offset(homeNorm.first * w, homeNorm.second * h)
                    listOf(0.18f, 0.36f, 0.56f).forEach { rFrac ->
                        drawCircle(
                            color = Color.White.copy(alpha = 0.05f),
                            radius = w * rFrac,
                            center = homeOffset,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }

                    // Highway Corridors (US-422, US-222, I-76, I-83, US-202/DE-1)
                    ClinicGeoCatalog.highwayCorridors.forEach { poly ->
                        if (poly.size >= 2) {
                            val path = Path()
                            poly.forEachIndexed { idx, (lat, lon) ->
                                val (nx, ny) = ClinicGeoCatalog.projectPoint(lat, lon, bounds)
                                val px = nx * w
                                val py = ny * h
                                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF34D399).copy(alpha = 0.22f),
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }

                    // Active route beam from Birdsboro 19508 to Selected Clinic
                    val selPin = pins.firstOrNull { it.clinic.id == selectedClinic?.id }
                    if (selPin != null) {
                        val destOffset = Offset(selPin.normX * w, selPin.normY * h)
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Gold400, Color(0xFF34D399)),
                                start = homeOffset,
                                end = destOffset,
                            ),
                            start = homeOffset,
                            end = destOffset,
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // All Clinic Pins
                    pins.forEach { pin ->
                        val center = Offset(pin.normX * w, pin.normY * h)
                        val isSelected = pin.clinic.id == selectedClinic?.id
                        val fill = if (pin.isReimbursable) Color(0xFF34D399) else Color(0xFF94A3B8)

                        if (isSelected) {
                            drawCircle(
                                color = Gold400.copy(alpha = 0.34f),
                                radius = 15.dp.toPx(),
                                center = center,
                            )
                            drawCircle(
                                color = Gold400,
                                radius = 8.dp.toPx(),
                                center = center,
                            )
                            drawCircle(
                                color = Color(0xFF07150F),
                                radius = 3.2.dp.toPx(),
                                center = center,
                            )
                        } else {
                            drawCircle(
                                color = Color(0xFF07150F),
                                radius = 6.2.dp.toPx(),
                                center = center,
                            )
                            drawCircle(
                                color = fill,
                                radius = 4.6.dp.toPx(),
                                center = center,
                            )
                        }
                    }

                    // Birdsboro 19508 Home Base Beacon
                    drawCircle(
                        color = Gold500.copy(alpha = 0.28f),
                        radius = 12.dp.toPx(),
                        center = homeOffset,
                    )
                    drawCircle(
                        color = Gold400,
                        radius = 5.5.dp.toPx(),
                        center = homeOffset,
                    )
                }

                // Compact Map Legend Overlay (Top-Left)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FrostedGlassPill(text = "★ 19508")
                    FrostedGlassPill(text = "● Reimb (46)", accentColor = Color(0xFF34D399))
                    FrostedGlassPill(text = "● Local $0 (5)", accentColor = Color(0xFFCBD5E1))
                }
            }
        }

        // Tapped Pin Instant Telemetry & Action Strip
        if (selectedClinic != null) {
            val rt = CommuteMath.roundTripMiles(selectedClinic.oneWayMiles)
            val eligible = CommuteMath.isClinicReimbursable(selectedClinic.id)
            val payout = CommuteMath.reimbursementDollars(rt, deductionMiles, ratePerMile, selectedClinic.id)
            val leaveBy = CommuteMath.computeLeaveBy24(startTime24, selectedClinic.estDriveMinutes, bufferMin)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = selectedClinic.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Leave ${CommuteMath.formatTime12h(leaveBy)} · $rt mi RT · ${if (eligible) CommuteMath.formatUsd(payout) else "$0.00 Local"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onOpenWhatIf(selectedClinic) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text("What-If", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onNavigateClinic(selectedClinic) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Go", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 2. WAVE 5.2: PHOTO-BACKED CLINIC DOOR / PARKING LOT / RECEIPT STRIP
// ============================================================================

@Composable
fun ClinicPhotoAttachmentStrip(
    clinicId: String,
    clinicName: String,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var selectedTag by remember { mutableStateOf("Door / Keypad") }
    var pendingCamFile by remember { mutableStateOf<File?>(null) }
    var previewPhoto by remember { mutableStateOf<ClinicPhotoAttachment?>(null) }

    val photos = remember(clinicId, refreshTick) {
        ClinicPhotoAttachmentStore.listForClinic(context, clinicId)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val file = pendingCamFile
        if (ok && file != null) {
            ClinicPhotoAttachmentStore.saveFromFile(context, file, clinicId, selectedTag)
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            refreshTick++
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            ClinicPhotoAttachmentStore.saveFromUri(context, uri, clinicId, selectedTag)
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            refreshTick++
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Site & Receipt Photos (${photos.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = CircleShape,
                    color = Forest800,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            runCatching {
                                val (file, uri) = ClinicPhotoAttachmentStore.createTempCameraCaptureUri(context)
                                pendingCamFile = file
                                cameraLauncher.launch(uri)
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = "Snap Photo", tint = Gold400, modifier = Modifier.size(14.dp))
                        Text("Snap", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { galleryLauncher.launch("image/*") },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Pick Photo", modifier = Modifier.size(14.dp))
                        Text("Gallery", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Photo Tag Selector
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Door / Keypad", "Staff Lot", "Kia Receipt").forEach { tag ->
                val active = selectedTag == tag
                Surface(
                    shape = CircleShape,
                    color = if (active) Gold500 else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { selectedTag = tag },
                ) {
                    Text(
                        text = tag,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) Color(0xFF0F241A) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (photos.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                photos.forEach { att ->
                    val bmp = remember(att.file.absolutePath) {
                        runCatching { BitmapFactory.decodeFile(att.file.absolutePath)?.asImageBitmap() }.getOrNull()
                    }
                    if (bmp != null) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .size(width = 138.dp, height = 98.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { previewPhoto = att },
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "${clinicName} ${att.label}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0f to Color.Transparent,
                                                1f to Color.Black.copy(alpha = 0.72f),
                                            )
                                        )
                                )
                                Text(
                                    text = att.label,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold400,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewPhoto?.let { active ->
        val fullBmp = remember(active.file.absolutePath) {
            runCatching { BitmapFactory.decodeFile(active.file.absolutePath)?.asImageBitmap() }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { previewPhoto = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("$clinicName · ${active.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = { previewPhoto = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            },
            text = {
                if (fullBmp != null) {
                    Image(
                        bitmap = fullBmp,
                        contentDescription = active.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { previewPhoto = null }) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        ClinicPhotoAttachmentStore.deletePhoto(active.file)
                        previewPhoto = null
                        refreshTick++
                    }
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
            },
        )
    }
}
