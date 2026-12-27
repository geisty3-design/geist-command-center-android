package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.geist.commandcenter.R
import com.geist.commandcenter.data.EagleBinderEngine
import com.geist.commandcenter.data.FrontierUnitHealthEngine
import com.geist.commandcenter.data.FrontierUnitPulse
import com.geist.commandcenter.data.IsoQrCodeGenerator
import com.geist.commandcenter.data.MeritBadgeEntity
import com.geist.commandcenter.data.MeritBadgeRequirementCatalog
import com.geist.commandcenter.data.OutdoorActivityLockerEngine
import com.geist.commandcenter.data.ScoutProgressEntity
import com.geist.commandcenter.data.ScoutbookIa2Exporter
import com.geist.commandcenter.data.YptTwoDeepContact
import com.geist.commandcenter.data.YptTwoDeepContactGuard
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.RadialArcGauge
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.io.File
import java.time.LocalDate
import java.util.Locale

private val SilverRingLight = Color(0xFFE2E8F0)
private val SilverRingMid = Color(0xFF94A3B8)
private val EmeraldPulse = Color(0xFF10B981)
private val GoldPulse = Color(0xFFD97706)
private val CoralPulse = Color(0xFFEF4444)

// ============================================================================
// 1. SCANNABLE ISO QR CANVAS + SCOUTBOOK PLUS / IA 2.0 CSV EXPORT HEADER BAR
// ============================================================================

@Composable
fun IsoQrCodeCanvas(
    payload: String,
    boxSize: Dp = 176.dp,
    darkColor: Color = Color(0xFF11261C),
    lightColor: Color = Color.White,
) {
    val matrix = remember(payload) { IsoQrCodeGenerator.encode(payload) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = lightColor,
        shadowElevation = 2.dp,
    ) {
        Canvas(
            modifier = Modifier
                .size(boxSize)
                .padding(12.dp),
        ) {
            val n = matrix.size
            if (n == 0) return@Canvas
            val cell = size.minDimension / n.toFloat()
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = darkColor,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell + 0.35f, cell + 0.35f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScoutbookPlusExportBar(
    state: GeistUiState,
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Forest800,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Scoutbook Plus · IA 2.0 Bridge",
                    style = MaterialTheme.typography.labelLarge,
                    color = Gold400,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "${state.scoutProgress.size} tracked records · zero double-entry",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f),
                )
            }
            Button(
                onClick = {
                    val csv = ScoutbookIa2Exporter.buildScoutbookPlusCsv(
                        badges = state.meritBadges,
                        progressList = state.scoutProgress,
                        reqSignoffsJson = state.settings["mbReqSignoffsJson"],
                        completedDatesJson = state.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY],
                    )
                    runCatching {
                        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
                        val outFile = File(dir, "ScoutbookPlus_IA2_MeritBadges_${LocalDate.now()}.csv")
                        outFile.writeText(csv, Charsets.UTF_8)
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            outFile,
                        )
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "Scoutbook Plus / IA 2.0 Merit Badge Export")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(share, "Export Scoutbook Plus CSV").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }.onFailure {
                        Toast.makeText(context, "Saved CSV to clipboard", Toast.LENGTH_SHORT).show()
                        copyToClipboard(context, "Scoutbook CSV", csv)
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold400,
                    contentColor = Color(0xFF10251A),
                ),
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
            ) {
                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("IA 2.0 CSV", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

// ============================================================================
// 2. NUMBERED REQUIREMENT MATRIX + 12-WK / 90-DAY HABIT GRID + YPT 2-DEEP + QR
// ============================================================================

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScoutProRequirementMatrixAndYptStrip(
    badge: MeritBadgeEntity,
    progress: ScoutProgressEntity,
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val reqCatalog = remember(badge.id) { MeritBadgeRequirementCatalog.requirementsFor(badge.id) }
    val allSignoffs = remember(state.settings["mbReqSignoffsJson"]) {
        MeritBadgeRequirementCatalog.parseAllSignoffs(state.settings["mbReqSignoffsJson"])
    }
    val datedMap = allSignoffs[progress.id].orEmpty()
    val completedDateMap = remember(state.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]) {
        com.geist.commandcenter.data.CounselorScoutCompletionTracker.parseCompletedDates(
            state.settings[com.geist.commandcenter.data.CounselorScoutCompletionTracker.SETTINGS_KEY]
        )
    }
    val resolvedCompletedDate = com.geist.commandcenter.data.CounselorScoutCompletionTracker.resolveCompletedDate(
        progress = progress,
        completedDatesMap = completedDateMap,
        datedReqMap = datedMap,
    )

    val habitWeeksCount = remember(badge.id) { MeritBadgeRequirementCatalog.habitWeeksCount(badge.id) }
    val checkedWeeks = remember(state.settings["mbHabitWeeksJson"], progress.id) {
        MeritBadgeRequirementCatalog.parseHabitWeeks(state.settings["mbHabitWeeksJson"], progress.id)
    }

    val yptContacts = remember(state.settings["yptTwoDeepJson"]) {
        YptTwoDeepContactGuard.parseContacts(state.settings["yptTwoDeepJson"])
    }
    val contact = yptContacts[progress.id] ?: YptTwoDeepContact()

    var showYptEditor by remember { mutableStateOf(false) }
    var showQrSheet by remember { mutableStateOf(false) }
    var editingReqCode by remember { mutableStateOf<String?>(null) }

    val doneCount = datedMap.size
    val totalCount = reqCatalog.size
    val isCompleteCard = progress.status == "Completed" || resolvedCompletedDate.isNotBlank() || (totalCount > 0 && doneCount >= totalCount)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header strip: Partial vs Complete Blue Card pill + Dated Req progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Requirement Sign-Offs ($doneCount/$totalCount)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (datedMap.isNotEmpty()) {
                    Text(
                        text = "· Tap signed req date to edit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = if (isCompleteCard) "COMPLETE BLUE CARD" else "PARTIAL BLUE CARD",
                containerColor = if (isCompleteCard) EmeraldPulse.copy(alpha = 0.18f) else Gold500.copy(alpha = 0.2f),
                contentColor = if (isCompleteCard) EmeraldPulse else GoldPulse,
            )
        }

        // Visual tap-to-date numbered requirement pills (tap unsigned to sign today; tap signed to edit date or uncheck!)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            reqCatalog.forEach { req ->
                val signedDate = datedMap[req.code]
                val signed = !signedDate.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (signed) Forest800 else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (signed) {
                                editingReqCode = req.code
                            } else {
                                val stamp = resolvedCompletedDate.ifBlank { LocalDate.now().toString() }
                                val nextJson = MeritBadgeRequirementCatalog.toggleReqSignoff(
                                    rawJson = state.settings["mbReqSignoffsJson"],
                                    scoutProgressId = progress.id,
                                    reqCode = req.code,
                                    dateIso = stamp,
                                )
                                viewModel.saveSetting("mbReqSignoffsJson", nextJson)
                                val nextCount = doneCount + 1
                                if (nextCount >= totalCount && progress.status != "Completed") {
                                    viewModel.updateScoutStatus(progress, "Blue Card Ready")
                                }
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (signed) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = Gold400,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Text(
                            text = if (signed) "${req.code} · ${signedDate!!.takeLast(5)} ✎" else "${req.code} ${req.shortLabel.take(12)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (signed) Color.White else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Time-gated visual habit tap-grid for Personal Fitness (12-wk), Athletics (12-wk), Family Life (90-day / 13-wk)
        if (habitWeeksCount > 0) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            MeritBadgeRequirementCatalog.habitGridTitle(badge.id),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "${checkedWeeks.size}/$habitWeeksCount wks",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPulse,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        for (wk in 1..habitWeeksCount) {
                            val checked = wk in checkedWeeks
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (checked) EmeraldPulse
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                    )
                                    .clickable {
                                        val next = MeritBadgeRequirementCatalog.toggleHabitWeek(
                                            state.settings["mbHabitWeeksJson"],
                                            progress.id,
                                            wk,
                                        )
                                        viewModel.saveSetting("mbHabitWeeksJson", next)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "W$wk",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (checked) Color(0xFF06281E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // YPT Two-Deep Digital Guardrail + Scannable Blue-Card QR Strip
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. YPT Two-Deep Email
            OutlinedButton(
                onClick = {
                    val ccList = YptTwoDeepContactGuard.buildTwoDeepCcEmails(contact)
                    if (ccList.isEmpty()) {
                        Toast.makeText(
                            context,
                            "YPT Guardrail: Add a Parent/Guardian or Troop Leader email first for Two-Deep contact.",
                            Toast.LENGTH_LONG,
                        ).show()
                        showYptEditor = true
                    } else {
                        val subject = YptTwoDeepContactGuard.buildYptEmailSubject(badge.name, progress.scoutName)
                        val body = YptTwoDeepContactGuard.buildYptMessageBody(badge, progress, contact, datedMap)
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:")
                            putExtra(Intent.EXTRA_CC, ccList.toTypedArray())
                            putExtra(Intent.EXTRA_SUBJECT, subject)
                            putExtra(Intent.EXTRA_TEXT, body)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(14.dp), tint = Forest800)
                Spacer(Modifier.width(4.dp))
                Text(
                    if (contact.isYptReady) "YPT Email (2-Deep ✓)" else "Set YPT 2-Deep CC",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 2. YPT Two-Deep SMS
            if (contact.parentPhone.isNotBlank()) {
                OutlinedButton(
                    onClick = {
                        val body = YptTwoDeepContactGuard.buildYptMessageBody(badge, progress, contact, datedMap)
                        val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${contact.parentPhone}")).apply {
                            putExtra("sms_body", body)
                        }
                        runCatching { context.startActivity(sms) }
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("YPT Parent SMS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            // 3. Edit YPT Adult Contacts
            OutlinedButton(
                onClick = { showYptEditor = true },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("2-Deep Guard", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }

            // 4. Scannable Blue-Card QR Modal
            Button(
                onClick = { showQrSheet = true },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Forest800,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Blue-Card QR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }

    editingReqCode?.let { reqCode ->
        val reqSpec = reqCatalog.firstOrNull { it.code == reqCode }
        var reqDateDraft by remember(reqCode) {
            mutableStateOf(datedMap[reqCode] ?: LocalDate.now().toString())
        }
        AlertDialog(
            onDismissRequest = { editingReqCode = null },
            title = { Text("Req $reqCode · ${reqSpec?.shortLabel ?: badge.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Edit when ${progress.scoutName} completed Requirement $reqCode with you:",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Calendar: Req $reqCode Sign-Off Date",
                        dateIso = reqDateDraft,
                        onDateSelected = { reqDateDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = reqDateDraft,
                        onValueChange = { reqDateDraft = it },
                        label = "Or Type Exact Date (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nextJson = MeritBadgeRequirementCatalog.setReqSignoffDate(
                            rawJson = state.settings["mbReqSignoffsJson"],
                            scoutProgressId = progress.id,
                            reqCode = reqCode,
                            dateIso = reqDateDraft,
                        )
                        viewModel.saveSetting("mbReqSignoffsJson", nextJson)
                        editingReqCode = null
                    }
                ) { Text("Save Req Date") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            val nextJson = MeritBadgeRequirementCatalog.setReqSignoffDate(
                                rawJson = state.settings["mbReqSignoffsJson"],
                                scoutProgressId = progress.id,
                                reqCode = reqCode,
                                dateIso = "",
                            )
                            viewModel.saveSetting("mbReqSignoffsJson", nextJson)
                            editingReqCode = null
                        }
                    ) { Text("Uncheck Req", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editingReqCode = null }) { Text("Cancel") }
                }
            },
        )
    }

    if (showYptEditor) {
        var parentName by remember { mutableStateOf(contact.parentName) }
        var parentEmail by remember { mutableStateOf(contact.parentEmail) }
        var parentPhone by remember { mutableStateOf(contact.parentPhone) }
        var leaderEmail by remember { mutableStateOf(contact.leaderEmail) }

        AlertDialog(
            onDismissRequest = { showYptEditor = false },
            title = { Text("YPT Two-Deep Adult Contacts · ${progress.scoutName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Scouting America Youth Protection requires copying a parent/guardian or second registered adult on all digital communication with youth.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModernTextField(parentName, { parentName = it }, "Parent / Guardian Name", Modifier.fillMaxWidth())
                    ModernTextField(parentEmail, { parentEmail = it }, "Parent Email (Auto-CC)", Modifier.fillMaxWidth())
                    ModernTextField(parentPhone, { parentPhone = it }, "Parent Mobile (YPT SMS)", Modifier.fillMaxWidth())
                    ModernTextField(leaderEmail, { leaderEmail = it }, "Troop Leader / Adv. Chair Email (Auto-CC)", Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = YptTwoDeepContactGuard.saveContact(
                            state.settings["yptTwoDeepJson"],
                            progress.id,
                            YptTwoDeepContact(parentName, parentEmail, parentPhone, leaderEmail),
                        )
                        viewModel.saveSetting("yptTwoDeepJson", updated)
                        showYptEditor = false
                    }
                ) {
                    Text("Save Two-Deep Guardrail")
                }
            },
            dismissButton = {
                TextButton(onClick = { showYptEditor = false }) { Text("Cancel") }
            },
        )
    }

    if (showQrSheet) {
        val qrPayload = remember(badge, progress, datedMap, resolvedCompletedDate) {
            ScoutbookIa2Exporter.buildBlueCardQrPayload(badge, progress, datedMap, resolvedCompletedDate)
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQrSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusCapsule(
                    text = if (isCompleteCard) "VERIFIED COMPLETE BLUE CARD" else "VERIFIED PARTIAL BLUE CARD",
                    containerColor = Forest800,
                    contentColor = Gold400,
                )
                Text(
                    "${badge.name} · ${progress.scoutName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "${progress.troop.ifBlank { "Frontier District" }} · $doneCount/$totalCount Requirements Dated",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IsoQrCodeCanvas(payload = qrPayload, boxSize = 204.dp)
                Text(
                    qrPayload,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

// ============================================================================
// 3. AUBREE'S VISUAL "PATH-TO-EAGLE" 21-BADGE & SERVICE PROJECT BINDER
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AubreeEagleBinderVisualCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultScoutKey: String = "aubree",
) {
    var selectedScout by remember(defaultScoutKey) { mutableStateOf(defaultScoutKey) }
    val binderKey = remember(selectedScout) { com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.binderSettingKeyFor(selectedScout) }
    val sbKey = remember(selectedScout) { com.geist.commandcenter.data.ScoutbookPlusYouthEngine.settingsKeyFor(selectedScout) }

    val live = remember(state.settings[binderKey], state.settings[sbKey], selectedScout) {
        com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness(
            scoutKey = selectedScout,
            settings = state.settings,
        )
    }
    val rawBinder = remember(state.settings[binderKey]) {
        com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.parseBinderPure(state.settings[binderKey])
    }
    val audit512 = remember(state.settings[binderKey], state.settings[sbKey], selectedScout) {
        com.geist.commandcenter.data.CubAdventuresAndEagle512728Engine.auditEagleApplication512728(
            scoutKey = selectedScout,
            settings = state.settings,
        )
    }

    var showProjectEdit by remember { mutableStateOf(false) }
    var editingMedallionSlot by remember { mutableStateOf<com.geist.commandcenter.data.LiveEagleMedallionSlot?>(null) }

    val earnedTotal = live.earnedTotal
    val eagleReqEarned = live.eagleRequiredEarned
    val electiveEarned = live.electiveEarned

    BentoCard {
        PhotographicHeroCard(
            photoRes = R.drawable.photo_hawk_mountain,
            minHeight = 154.dp,
            scrimTopAlpha = 0.25f,
            scrimMidAlpha = 0.58f,
            scrimBottomAlpha = 0.90f,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FrostedGlassPill(text = "${live.scoutName.uppercase(Locale.US)} · EAGLE READINESS")
                FrostedGlassPill(text = "$earnedTotal / 21 · 512-728 ${audit512.readyForEbOrPercent}%", accentColor = Gold400)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Path to Eagle Readiness",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                "$eagleReqEarned/14 Silver Eagle-Required · $electiveEarned/7 Gold Electives · Tap any badge to edit completion date",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.90f),
            )
        }

        SegmentedPillRow(
            options = listOf(
                "aubree" to "⚜️ Aubree (${com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("aubree", state.settings).earnedTotal}/21)",
                "chase" to "⚜️ Chase (${com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("chase", state.settings).earnedTotal}/21)",
            ),
            selected = selectedScout,
            onSelect = { selectedScout = it },
        )

        // Triple Radial Gauges: 21-Badge Ring + 6-Month Leadership Tenure Ring + Eagle Project Hours
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RadialArcGauge(
                    progress = earnedTotal / 21f,
                    centerPrimary = "$earnedTotal/21",
                    centerSecondary = "BADGES",
                    accentColor = Gold500,
                    diameter = 96.dp,
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        val nextMo = (live.porMonthsCompleted + 1) % 7
                        viewModel.saveSetting(
                            binderKey,
                            com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.encodeBinderPure(
                                rawBinder.copy(porMonthsCompleted = nextMo)
                            ),
                        )
                    }
                    .padding(4.dp),
            ) {
                RadialArcGauge(
                    progress = live.porMonthsCompleted / 6f,
                    centerPrimary = "${live.porMonthsCompleted}/6m",
                    centerSecondary = "LEADERSHIP",
                    accentColor = EmeraldPulse,
                    diameter = 96.dp,
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        viewModel.saveSetting(
                            binderKey,
                            com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.encodeBinderPure(
                                rawBinder.copy(projectHoursLogged = live.projectHoursLogged + 1.5)
                            ),
                        )
                    }
                    .padding(4.dp),
            ) {
                RadialArcGauge(
                    progress = (live.projectHoursLogged / 40.0).toFloat().coerceIn(0f, 1f),
                    centerPrimary = String.format(Locale.US, "%.1fh", live.projectHoursLogged),
                    centerSecondary = "+1.5H PROJ",
                    accentColor = Color(0xFF38BDF8),
                    diameter = 96.dp,
                )
            }
        }

        // 21-Slot Visual Medallion Board (Tap any medallion to log or edit Completed Date!)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            live.slots.forEach { slot ->
                val earned = slot.isEarned
                val ringBrush = if (slot.isEagleRequired) {
                    Brush.linearGradient(listOf(SilverRingLight, SilverRingMid))
                } else {
                    Brush.linearGradient(listOf(Gold400, Gold500))
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (earned) Forest800 else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .border(
                            width = if (earned) 2.dp else 1.dp,
                            brush = ringBrush,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { editingMedallionSlot = slot },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (earned) {
                                        if (slot.isEagleRequired) SilverRingLight else Gold400
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${slot.slotNumber}",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (earned) Color(0xFF0E2319) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column {
                            Text(
                                slot.displayTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (earned) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (earned) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (earned) {
                                Text(
                                    text = if (slot.earnedDateIso.isNotBlank()) "✓ ${slot.earnedDateIso}" else "✎ Set date",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Gold400,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Eagle Service Project 5-Phase Visual Stepper (Synced Two-Way w/ Scoutbook Plus!)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Eagle Service Project",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold500,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            live.projectTitle.ifBlank { "Not set yet — tap Edit or add in Scoutbook Plus" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { showProjectEdit = true }) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EagleBinderEngine.PROJECT_PHASES.forEachIndexed { idx, phase ->
                        val activeOrDone = idx <= live.projectPhaseIndex
                        Surface(
                            shape = CircleShape,
                            color = if (activeOrDone) Forest800 else MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.saveSetting(
                                        binderKey,
                                        com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.encodeBinderPure(
                                            rawBinder.copy(projectPhaseIndex = idx)
                                        ),
                                    )
                                },
                        ) {
                            Text(
                                "${idx + 1}. $phase",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (activeOrDone) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    editingMedallionSlot?.let { slot ->
        val candidateIds = remember(slot.slotId) {
            com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.candidateBadgeIdsForSlot(slot.slotId)
        }
        var selectedBadgeId by remember(slot) {
            mutableStateOf(slot.badgeId.ifBlank { candidateIds.firstOrNull().orEmpty() })
        }
        var completedDateDraft by remember(slot) {
            mutableStateOf(
                slot.earnedDateIso.ifBlank {
                    if (slot.isEarned) "" else LocalDate.now().toString()
                }
            )
        }
        var awardedDateDraft by remember(slot) { mutableStateOf(slot.awardedDateIso) }
        var counselorDraft by remember(slot) { mutableStateOf(slot.counselorName) }
        var notesDraft by remember(slot) { mutableStateOf(slot.notes) }
        var statusDraft by remember(slot) {
            mutableStateOf(slot.status.ifBlank { "COMPLETED" })
        }
        var electiveSearch by remember(slot) { mutableStateOf("") }

        val selectedCatalogBadge = remember(selectedBadgeId) {
            com.geist.commandcenter.data.ScoutbookPlusYouthEngine.findCatalogBadgeByNameOrId(selectedBadgeId)
        }

        AlertDialog(
            onDismissRequest = { editingMedallionSlot = null },
            title = {
                Text(
                    "${live.scoutName} · Slot #${slot.slotNumber}: ${selectedCatalogBadge?.name ?: slot.displayTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (candidateIds.size > 1) {
                        Text(
                            "Eagle Option Completed:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            candidateIds.forEach { cid ->
                                val cEntry = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.findCatalogBadgeByNameOrId(cid)
                                androidx.compose.material3.FilterChip(
                                    selected = selectedBadgeId == cid,
                                    onClick = { selectedBadgeId = cid },
                                    label = { Text(cEntry?.name ?: cid) },
                                )
                            }
                        }
                    } else if (!slot.isEagleRequired) {
                        ModernTextField(
                            value = electiveSearch,
                            onValueChange = { electiveSearch = it },
                            label = "Switch Elective Badge (Search 135+ Catalog)",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (electiveSearch.isNotBlank()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                com.geist.commandcenter.data.ScoutbookPlusYouthEngine.ALL_BSA_MERIT_BADGES
                                    .filter { it.name.contains(electiveSearch.trim(), ignoreCase = true) }
                                    .take(8)
                                    .forEach { cat ->
                                        androidx.compose.material3.FilterChip(
                                            selected = selectedBadgeId == cat.id,
                                            onClick = {
                                                selectedBadgeId = cat.id
                                                electiveSearch = ""
                                            },
                                            label = { Text(cat.name) },
                                        )
                                    }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("COMPLETED" to "Completed", "AWARDED" to "COH Awarded", "IN_PROGRESS" to "Partial").forEach { (k, lbl) ->
                            androidx.compose.material3.FilterChip(
                                selected = statusDraft == k,
                                onClick = { statusDraft = k },
                                label = { Text(lbl) },
                            )
                        }
                    }

                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Calendar: Date Completed",
                        dateIso = completedDateDraft,
                        onDateSelected = { completedDateDraft = it },
                        allowClear = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = completedDateDraft,
                        onValueChange = { completedDateDraft = it },
                        label = "Or Type Exact Date Completed (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Calendar: Court of Honor Awarded Date",
                        dateIso = awardedDateDraft,
                        onDateSelected = {
                            awardedDateDraft = it
                            if (it.isNotBlank()) statusDraft = "AWARDED"
                        },
                        allowClear = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = counselorDraft,
                        onValueChange = { counselorDraft = it },
                        label = "Merit Badge Counselor (Optional)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it },
                        label = "Notes",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val patch = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.saveMedallionBadgeCompletionTwoWay(
                            scoutKey = selectedScout,
                            slotId = slot.slotId,
                            badgeId = selectedBadgeId,
                            completedDateIso = completedDateDraft,
                            settings = state.settings,
                            awardedDateIso = awardedDateDraft,
                            counselorName = counselorDraft,
                            notes = notesDraft,
                            status = statusDraft,
                        )
                        patch.forEach { (k, v) -> viewModel.saveSetting(k, v) }
                        editingMedallionSlot = null
                    }
                ) {
                    Text(if (slot.isEarned) "Save Completion Date" else "Mark Earned & Save Date")
                }
            },
            dismissButton = {
                Row {
                    if (slot.isEarned) {
                        TextButton(
                            onClick = {
                                val patch = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.removeMedallionBadgeTwoWay(
                                    scoutKey = selectedScout,
                                    slotId = slot.slotId,
                                    badgeId = selectedBadgeId,
                                    settings = state.settings,
                                )
                                patch.forEach { (k, v) -> viewModel.saveSetting(k, v) }
                                editingMedallionSlot = null
                            }
                        ) {
                            Text("Unmark", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { editingMedallionSlot = null }) { Text("Cancel") }
                }
            },
        )
    }

    if (showProjectEdit) {
        var titleDraft by remember(live.projectTitle) { mutableStateOf(live.projectTitle) }
        var hoursDraft by remember(live.projectHoursLogged) { mutableStateOf(live.projectHoursLogged.toString()) }
        AlertDialog(
            onDismissRequest = { showProjectEdit = false },
            title = { Text("${live.scoutName}'s Eagle Service Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(titleDraft, { titleDraft = it }, "Project Title / Beneficiary", Modifier.fillMaxWidth())
                    ModernTextField(hoursDraft, { hoursDraft = it }, "Total Leadership & Volunteer Hours", Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val hrs = hoursDraft.toDoubleOrNull() ?: live.projectHoursLogged
                    viewModel.saveSetting(
                        binderKey,
                        com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.encodeBinderPure(
                            rawBinder.copy(projectTitle = titleDraft, projectHoursLogged = hrs)
                        ),
                    )
                    // Also mirror Eagle Project title into Scoutbook Plus profile!
                    val sbProfile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.parseProfileJson(
                        state.settings[sbKey],
                        selectedScout,
                    )
                    viewModel.saveSetting(
                        sbKey,
                        com.geist.commandcenter.data.ScoutbookPlusYouthEngine.encodeProfileJson(
                            sbProfile.copy(eagleProjectTitle = titleDraft.trim())
                        ),
                    )
                    showProjectEdit = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProjectEdit = false }) { Text("Cancel") }
            },
        )
    }
}

// ============================================================================
// 4. OFFLINE OUTDOOR LOGS (CAMPING NIGHTS, HIKING MILES, SERVICE HOURS)
// ============================================================================

@Composable
fun OutdoorActivityVisualCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultScoutKey: String = "aubree",
) {
    var selectedScout by remember(defaultScoutKey) { mutableStateOf(defaultScoutKey) }
    val rawJson = state.settings["scoutOutdoorLogsJson"]
    val sbKey = remember(selectedScout) { com.geist.commandcenter.data.ScoutbookPlusYouthEngine.settingsKeyFor(selectedScout) }
    val log = remember(rawJson, state.settings[sbKey], selectedScout) {
        com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveOutdoorLog(selectedScout, state.settings)
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Outdoor & Service Locker",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "⇄ Auto-synced with Scoutbook Plus Camping, Hiking & Service logs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = if (log.oaCampingEligible) "OA 15-NT ELIGIBLE ✓" else "${log.tentNights}/15 OA TENT",
                containerColor = if (log.oaCampingEligible) EmeraldPulse.copy(alpha = 0.18f) else Gold500.copy(alpha = 0.2f),
                contentColor = if (log.oaCampingEligible) EmeraldPulse else GoldPulse,
            )
        }

        SegmentedPillRow(
            options = listOf(
                "aubree" to "Aubree",
                "chase" to "Chase",
            ),
            selected = selectedScout,
            onSelect = { selectedScout = it },
        )

        // 3 Visual Radial Gauges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RadialArcGauge(
                    progress = log.campingMbNightsProgress,
                    centerPrimary = "${log.tentNights}/20",
                    centerSecondary = "TENT NTS",
                    accentColor = EmeraldPulse,
                    diameter = 92.dp,
                )
                Text(
                    "+${log.cabinNights} cabin (${log.totalNights} tot)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RadialArcGauge(
                    progress = (log.hikingMiles / 50.0).toFloat().coerceIn(0f, 1f),
                    centerPrimary = String.format(Locale.US, "%.1f", log.hikingMiles),
                    centerSecondary = "TRAIL MI",
                    accentColor = Gold500,
                    diameter = 92.dp,
                )
                Text(
                    "50-mi trail ring",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RadialArcGauge(
                    progress = (log.serviceHours / 20.0).toFloat().coerceIn(0f, 1f),
                    centerPrimary = String.format(Locale.US, "%.1fh", log.serviceHours),
                    centerSecondary = "SERVICE",
                    accentColor = Color(0xFF38BDF8),
                    diameter = 92.dp,
                )
                Text(
                    "${String.format(Locale.US, "%.1fh", log.conservationHours)} conserv.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1-Tap Zero-Signal Field Log Chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val next = OutdoorActivityLockerEngine.update(rawJson, selectedScout) { cur ->
                        cur.copy(
                            tentNights = cur.tentNights + 1,
                            recentEntries = listOf("${LocalDate.now()}: +1 Tent Night under stars") + cur.recentEntries,
                        )
                    }
                    viewModel.saveSetting("scoutOutdoorLogsJson", next)
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.Forest, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("+1 Tent Night", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    val next = OutdoorActivityLockerEngine.update(rawJson, selectedScout) { cur ->
                        cur.copy(
                            cabinNights = cur.cabinNights + 1,
                            recentEntries = listOf("${LocalDate.now()}: +1 Cabin Campout Night") + cur.recentEntries,
                        )
                    }
                    viewModel.saveSetting("scoutOutdoorLogsJson", next)
                },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
            ) {
                Text("+1 Cabin", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    val next = OutdoorActivityLockerEngine.update(rawJson, selectedScout) { cur ->
                        cur.copy(
                            hikingMiles = cur.hikingMiles + 3.0,
                            recentEntries = listOf("${LocalDate.now()}: +3.0 Trail Miles hiked") + cur.recentEntries,
                        )
                    }
                    viewModel.saveSetting("scoutOutdoorLogsJson", next)
                },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.Hiking, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("+3 Trail Mi", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    val next = OutdoorActivityLockerEngine.update(rawJson, selectedScout) { cur ->
                        cur.copy(
                            serviceHours = cur.serviceHours + 2.0,
                            conservationHours = cur.conservationHours + 1.0,
                            recentEntries = listOf("${LocalDate.now()}: +2.0 Service Hrs (+1h Conservation)") + cur.recentEntries,
                        )
                    }
                    viewModel.saveSetting("scoutOutdoorLogsJson", next)
                },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Default.VolunteerActivism, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("+2h Service", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        if (log.recentEntries.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    log.recentEntries.take(3).forEach { entry ->
                        Text(
                            "• $entry",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5. FRONTIER DISTRICT "UNIT HEALTH PULSE RADAR" (COMMISSIONER TOOLS UPGRADE)
// ============================================================================

@Composable
fun FrontierUnitHealthRadarCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val units = remember(state.settings["frontierUnitsHealthJson"]) {
        FrontierUnitHealthEngine.parseUnits(state.settings["frontierUnitsHealthJson"])
    }
    var editingUnit by remember { mutableStateOf<FrontierUnitPulse?>(null) }
    var showAddUnit by remember { mutableStateOf(false) }

    val thrivingCount = units.count { it.healthStatus == "GREEN" }

    BentoCard {
        PhotographicHeroCard(
            photoRes = R.drawable.photo_trail_compass,
            minHeight = 140.dp,
            scrimTopAlpha = 0.28f,
            scrimMidAlpha = 0.58f,
            scrimBottomAlpha = 0.90f,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FrostedGlassPill(text = "FRONTIER DISTRICT · UNIT COMMISSIONER")
                FrostedGlassPill(text = "$thrivingCount/${units.size} THRIVING", accentColor = EmeraldPulse)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Unit Health Pulse Radar",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        "Tap health ring to cycle · 1-tap my.Scouting assessment copy",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Gold400,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showAddUnit = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF10251A), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Unit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFF10251A))
                    }
                }
            }
        }

        if (units.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    "No units added yet — tap + Unit above to add your assigned Frontier District units.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        units.forEach { unit ->
            val pulseColor = when (unit.healthStatus) {
                "GREEN" -> EmeraldPulse
                "GOLD" -> GoldPulse
                else -> CoralPulse
            }
            val charterDays = unit.daysToCharter()
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Tap radial health ring to cycle GREEN -> GOLD -> RED
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val nextList = units.map {
                                        if (it.unitId == unit.unitId) {
                                            it.copy(
                                                healthStatus = FrontierUnitHealthEngine.cycleHealth(it.healthStatus),
                                                lastVisitIso = LocalDate.now().toString(),
                                            )
                                        } else {
                                            it
                                        }
                                    }
                                    viewModel.saveSetting("frontierUnitsHealthJson", FrontierUnitHealthEngine.encodeUnits(nextList))
                                },
                        ) {
                            RadialArcGauge(
                                progress = unit.pulseScoreFraction(),
                                centerPrimary = unit.healthStatus,
                                centerSecondary = "${unit.daysSinceVisit()}d ago",
                                accentColor = pulseColor,
                                diameter = 72.dp,
                                strokeWidth = 7.dp,
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    unit.unitName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                StatusCapsule(
                                    text = "Charter ${charterDays}d",
                                    containerColor = if (charterDays <= 45) Gold500.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = if (charterDays <= 45) GoldPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                "Key-3: ${unit.unitLeaderName} · ${unit.committeeChairName} · ${unit.corName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (unit.focusNote.isNotBlank()) {
                                Text(
                                    unit.focusNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                val text = FrontierUnitHealthEngine.buildMyScoutingAssessmentSummary(unit)
                                copyToClipboard(context, "my.Scouting Unit Assessment", text)
                                Toast.makeText(context, "Copied Simple Unit Assessment for my.Scouting!", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Gold400, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Copy for my.Scouting", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                val nextList = units.map {
                                    if (it.unitId == unit.unitId) it.copy(lastVisitIso = LocalDate.now().toString()) else it
                                }
                                viewModel.saveSetting("frontierUnitsHealthJson", FrontierUnitHealthEngine.encodeUnits(nextList))
                                Toast.makeText(context, "Stamped visit today for ${unit.unitName}", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Visited Today", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }

                        if (unit.unitLeaderPhone.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${unit.unitLeaderPhone}")))
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Call Key-3", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = { editingUnit = unit },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Key-3 & Plan", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (editingUnit != null || showAddUnit) {
        val seed = editingUnit ?: FrontierUnitPulse(
            unitId = "unit-${System.currentTimeMillis()}",
            unitName = "",
            healthStatus = "GREEN",
            charterRenewalIso = "2027-02-28",
            lastVisitIso = LocalDate.now().toString(),
            unitLeaderName = "Scoutmaster / Cubmaster",
            unitLeaderPhone = "",
            committeeChairName = "Committee Chair",
            corName = "COR",
            focusNote = "",
        )
        var nameDraft by remember(seed) { mutableStateOf(seed.unitName) }
        var charterDraft by remember(seed) { mutableStateOf(seed.charterRenewalIso) }
        var leaderDraft by remember(seed) { mutableStateOf(seed.unitLeaderName) }
        var phoneDraft by remember(seed) { mutableStateOf(seed.unitLeaderPhone) }
        var ccDraft by remember(seed) { mutableStateOf(seed.committeeChairName) }
        var corDraft by remember(seed) { mutableStateOf(seed.corName) }
        var noteDraft by remember(seed) { mutableStateOf(seed.focusNote) }

        AlertDialog(
            onDismissRequest = {
                editingUnit = null
                showAddUnit = false
            },
            title = { Text(if (editingUnit != null) "Edit ${seed.unitName}" else "Add Frontier District Unit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(nameDraft, { nameDraft = it }, "Unit Name (e.g. Troop 595 · Birdsboro)", Modifier.fillMaxWidth())
                    ModernTextField(charterDraft, { charterDraft = it }, "Charter Renewal Date (YYYY-MM-DD)", Modifier.fillMaxWidth())
                    ModernTextField(leaderDraft, { leaderDraft = it }, "Unit Leader (SM / CM)", Modifier.fillMaxWidth())
                    ModernTextField(phoneDraft, { phoneDraft = it }, "Unit Leader Phone", Modifier.fillMaxWidth())
                    ModernTextField(ccDraft, { ccDraft = it }, "Committee Chair", Modifier.fillMaxWidth())
                    ModernTextField(corDraft, { corDraft = it }, "Chartered Org Rep (COR)", Modifier.fillMaxWidth())
                    ModernTextField(noteDraft, { noteDraft = it }, "Commissioner Action Plan / Focus", Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (nameDraft.isNotBlank()) {
                        val updatedItem = seed.copy(
                            unitName = nameDraft.trim(),
                            charterRenewalIso = charterDraft.trim().ifBlank { "2027-02-28" },
                            unitLeaderName = leaderDraft.trim(),
                            unitLeaderPhone = phoneDraft.trim(),
                            committeeChairName = ccDraft.trim(),
                            corName = corDraft.trim(),
                            focusNote = noteDraft.trim(),
                        )
                        val nextList = if (editingUnit != null) {
                            units.map { if (it.unitId == seed.unitId) updatedItem else it }
                        } else {
                            units + updatedItem
                        }
                        viewModel.saveSetting("frontierUnitsHealthJson", FrontierUnitHealthEngine.encodeUnits(nextList))
                    }
                    editingUnit = null
                    showAddUnit = false
                }) { Text("Save Unit") }
            },
            dismissButton = {
                TextButton(onClick = {
                    editingUnit = null
                    showAddUnit = false
                }) { Text("Cancel") }
            },
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
