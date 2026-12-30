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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.AdultScouterTrainingAndKnotVaultEngine
import com.geist.commandcenter.data.BerksCorridorFuelAndPitStopEngine
import com.geist.commandcenter.data.CcmaCredentialAndCeuVaultEngine
import com.geist.commandcenter.data.ClinicArrivalAndScrubsVaultEngine
import com.geist.commandcenter.data.DermRoomConsumablesAndSpecimenParEngine
import com.geist.commandcenter.data.HomeAndDonnaMaintenanceVaultEngine
import com.geist.commandcenter.data.PropertyMaintTask
import com.geist.commandcenter.data.YouthSeasonHighlightAndStatsEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyV58Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. WORK -> PAY & PLANNERS: CCMA CREDENTIAL, BLS/CPR, CLEARANCES & CEU VAULT
// ============================================================================

@Composable
fun CcmaCredentialAndCeuVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[CcmaCredentialAndCeuVaultEngine.SETTINGS_KEY]
    val vault = remember(rawJson) { CcmaCredentialAndCeuVaultEngine.parseState(rawJson) }
    val audited = remember(vault, todayIso) { CcmaCredentialAndCeuVaultEngine.auditCredentials(vault, todayIso) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var exactCeuDraft by remember(vault.ceuEarned) { mutableStateOf(String.format(Locale.US, "%.1f", vault.ceuEarned)) }

    fun persist(next: com.geist.commandcenter.data.CcmaCredentialVaultState) {
        viewModel.saveSetting(
            CcmaCredentialAndCeuVaultEngine.SETTINGS_KEY,
            CcmaCredentialAndCeuVaultEngine.encodeState(next),
        )
    }

    val alertCount = audited.count { it.statusBadge != "ACTIVE" && it.statusBadge != "NO_EXPIRY" }

    CollapsibleBentoCard(
        title = "CCMA, BLS/CPR & PA Clearances Vault",
        subtitle = "NHA CCMA CEU tracker (${vault.ceuEarned}/${vault.ceuGoal} CEUs) · BLS · OSHA/HIPAA · PA Youth Clearances",
        badgeText = if (alertCount > 0) "$alertCount due" else "${vault.ceuEarned}/${vault.ceuGoal} CEU",
        initiallyExpanded = false,
    ) {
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
                        Text(
                            "NHA CCMA Recertification CEUs",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "${vault.ceuEarned} / ${vault.ceuGoal} credits earned",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { persist(CcmaCredentialAndCeuVaultEngine.adjustCeuCredits(vault, -0.5)) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text("-0.5", style = MaterialTheme.typography.labelSmall) }
                        Button(
                            onClick = { persist(CcmaCredentialAndCeuVaultEngine.adjustCeuCredits(vault, 0.5)) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text("+0.5", style = MaterialTheme.typography.labelSmall) }
                        Button(
                            onClick = { persist(CcmaCredentialAndCeuVaultEngine.adjustCeuCredits(vault, 1.0)) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Gold500, contentColor = Color(0xFF0F241A)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text("+1.0", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = exactCeuDraft,
                        onValueChange = { exactCeuDraft = it },
                        label = "Exact CEUs",
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            exactCeuDraft.toDoubleOrNull()?.let { exact ->
                                persist(CcmaCredentialAndCeuVaultEngine.adjustCeuCredits(vault, 0.0, exact))
                            }
                        },
                        shape = CircleShape,
                    ) { Text("Set Exact", style = MaterialTheme.typography.labelSmall) }
                }
            }
        }

        audited.forEach { row ->
            val item = row.item
            val isEditing = editingId == item.id
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                buildString {
                                    append(item.issuingBody)
                                    if (item.expiresDateIso.isNotBlank()) append(" · Exp ${item.expiresDateIso}")
                                    row.daysUntilExpiry?.let { append(" (${it}d)") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusCapsule(
                                text = row.statusBadge,
                                containerColor = when (row.statusBadge) {
                                    "EXPIRED" -> Color(0xFFEF4444)
                                    "RENEW_90D" -> Gold500
                                    else -> Forest800
                                },
                                contentColor = if (row.statusBadge == "RENEW_90D") Color(0xFF0F241A) else Color.White,
                            )
                            IconButton(onClick = { editingId = if (isEditing) null else item.id }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Credential", modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                    if (item.notes.isNotBlank()) {
                        Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isEditing) {
                        var numDraft by remember(item) { mutableStateOf(item.credentialNumber) }
                        var effDraft by remember(item) { mutableStateOf(item.effectiveDateIso) }
                        var expDraft by remember(item) { mutableStateOf(item.expiresDateIso) }
                        var notesDraft by remember(item) { mutableStateOf(item.notes) }
                        DatePickerPill(
                            label = "Effective / Renewed Date",
                            dateIso = effDraft,
                            onDateSelected = { effDraft = it },
                            allowClear = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DatePickerPill(
                            label = "Expiration Date",
                            dateIso = expDraft,
                            onDateSelected = { expDraft = it },
                            allowClear = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ModernTextField(
                            value = numDraft,
                            onValueChange = { numDraft = it },
                            label = "Credential / Certificate ID",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ModernTextField(
                            value = notesDraft,
                            onValueChange = { notesDraft = it },
                            label = "Notes",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                persist(
                                    CcmaCredentialAndCeuVaultEngine.upsertCredential(
                                        vault,
                                        item.copy(
                                            credentialNumber = numDraft.trim(),
                                            effectiveDateIso = effDraft.trim(),
                                            expiresDateIso = expDraft.trim(),
                                            notes = notesDraft.trim(),
                                        ),
                                    )
                                )
                                editingId = null
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                        ) { Text("Save Renewal Dates") }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                copyV58Clip(
                    context,
                    "CCMA Credential Packet",
                    CcmaCredentialAndCeuVaultEngine.buildVerificationPacket(vault, todayIso),
                )
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy Credential & CEU Verification Summary", style = MaterialTheme.typography.labelMedium)
        }
    }
}

// ============================================================================
// 2. WORK -> CLOCK & SHIFTS: ZERO-PHI EXAM ROOM PAR & PATH COURIER HANDOFF
// ============================================================================

@Composable
fun DermRoomConsumablesAndSpecimenParCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultClinicId: String = "exeter",
) {
    val todayIso = remember { LocalDate.now().toString() }
    val smartClinicId = remember(state.shifts, todayIso, defaultClinicId) {
        ClinicArrivalAndScrubsVaultEngine.resolveNextOrTodayShiftClinicId(state.shifts, todayIso, defaultClinicId)
    }
    var selectedClinicId by remember(smartClinicId) { mutableStateOf(smartClinicId) }
    val rawJson = state.settings[DermRoomConsumablesAndSpecimenParEngine.SETTINGS_KEY]
    val allMap = remember(rawJson) { DermRoomConsumablesAndSpecimenParEngine.parseAll(rawJson) }
    val current = remember(allMap, selectedClinicId) {
        DermRoomConsumablesAndSpecimenParEngine.forClinic(allMap, selectedClinicId)
    }
    val checkedSet = remember(current.checkedParIdsPipe) { current.checkedSet() }
    val clinicName = state.clinics.firstOrNull { it.id == selectedClinicId }?.name ?: selectedClinicId

    fun persistClinic(next: com.geist.commandcenter.data.ClinicRoomParState) {
        val nextMap = allMap.toMutableMap().apply { put(selectedClinicId, next) }
        viewModel.saveSetting(
            DermRoomConsumablesAndSpecimenParEngine.SETTINGS_KEY,
            DermRoomConsumablesAndSpecimenParEngine.encodeAll(nextMap),
        )
    }

    val parTotal = DermRoomConsumablesAndSpecimenParEngine.MORNING_PAR_ITEMS.size
    val courierDone = DermRoomConsumablesAndSpecimenParEngine.isCourierCloseoutComplete(current)

    CollapsibleBentoCard(
        title = "Exam Room Par & Path Courier Closeout",
        subtitle = "$clinicName · Zero-PHI morning supply check (${checkedSet.size}/$parTotal) & specimen lockbox sign-off",
        badgeText = if (courierDone) "Closed ✓" else "${checkedSet.size}/$parTotal Par",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.clinics.take(14).forEach { c ->
                FilterChip(
                    selected = selectedClinicId == c.id,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    persistClinic(DermRoomConsumablesAndSpecimenParEngine.markAllMorningParOrReset(current, checkAll = true))
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Stocked All ✓", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = {
                    persistClinic(DermRoomConsumablesAndSpecimenParEngine.markAllMorningParOrReset(current, checkAll = false))
                },
                shape = CircleShape,
            ) {
                Text("Reset for Next Shift", style = MaterialTheme.typography.labelSmall)
            }
        }

        DermRoomConsumablesAndSpecimenParEngine.MORNING_PAR_ITEMS.forEach { (id, label) ->
            val checked = id in checkedSet
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { persistClinic(DermRoomConsumablesAndSpecimenParEngine.toggleMorningParItem(current, id)) },
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { persistClinic(DermRoomConsumablesAndSpecimenParEngine.toggleMorningParItem(current, id)) },
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = if (checked) TextDecoration.LineThrough else null,
                )
            }
        }

        HorizontalDivider()
        Text(
            "End-of-Day Pathology Courier & Instrument Closeout (Zero-PHI)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Sealed Specimen Courier Bags: ${current.specimenBagCount}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { persistClinic(DermRoomConsumablesAndSpecimenParEngine.adjustSpecimenBags(current, -1)) },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text("-1") }
                Button(
                    onClick = { persistClinic(DermRoomConsumablesAndSpecimenParEngine.adjustSpecimenBags(current, 1)) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) { Text("+1 Bag") }
            }
        }

        listOf(
            Triple("Jar Count Matches Requisition Count ✓", current.jarsMatchRequisitions) { v: Boolean ->
                persistClinic(current.copy(jarsMatchRequisitions = v))
            },
            Triple("Pathology Courier Lockbox Staged & Latched ✓", current.courierLockboxLatched) { v: Boolean ->
                persistClinic(current.copy(courierLockboxLatched = v))
            },
            Triple("Autoclave / Ultrasonic Instrument Soak Dispatched ✓", current.instrumentsDispatched) { v: Boolean ->
                persistClinic(current.copy(instrumentsDispatched = v))
            },
        ).forEach { (lbl, flag, onToggle) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggle(!flag) },
            ) {
                Checkbox(checked = flag, onCheckedChange = { onToggle(it) })
                Text(lbl, style = MaterialTheme.typography.bodySmall, fontWeight = if (flag) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

// ============================================================================
// 3. SCOUTING -> FRONTIER & 18 BADGES: ADULT SCOUTER TRAINING & WOOD BADGE KNOTS
// ============================================================================

@Composable
fun AdultScouterTrainingAndKnotVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val rawJson = state.settings[AdultScouterTrainingAndKnotVaultEngine.SETTINGS_KEY]
    val scouter = remember(rawJson) { AdultScouterTrainingAndKnotVaultEngine.parseState(rawJson) }
    val audit = remember(scouter, todayIso) { AdultScouterTrainingAndKnotVaultEngine.evaluateAudit(scouter, todayIso) }

    fun persist(next: com.geist.commandcenter.data.ScouterTrainingVaultState) {
        viewModel.saveSetting(
            AdultScouterTrainingAndKnotVaultEngine.SETTINGS_KEY,
            AdultScouterTrainingAndKnotVaultEngine.encodeState(next),
        )
    }

    val coursesDone = scouter.completedCourses()
    val ticketsDone = scouter.ticketDoneSet()
    val knotsDone = scouter.earnedKnots()

    CollapsibleBentoCard(
        title = "Scouter Training, YPT & Wood Badge Vault",
        subtitle = "Hawk Mountain Council #528 · Frontier Commissioner · ${scouter.woodBadgePatrol} (${audit.ticketDoneCount}/5 Ticket)",
        badgeText = "YPT ${audit.yptStatusBadge}",
        initiallyExpanded = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DatePickerPill(
                label = "YPT Completed",
                dateIso = scouter.yptCompletedIso,
                onDateSelected = { picked ->
                    val autoExp = runCatching { LocalDate.parse(picked).plusYears(2).toString() }.getOrDefault(scouter.yptExpiresIso)
                    persist(scouter.copy(yptCompletedIso = picked, yptExpiresIso = autoExp))
                },
                modifier = Modifier.weight(1f),
            )
            DatePickerPill(
                label = "YPT Expires (${audit.yptDaysRemaining}d)",
                dateIso = scouter.yptExpiresIso,
                onDateSelected = { persist(scouter.copy(yptExpiresIso = it)) },
                modifier = Modifier.weight(1f),
            )
        }

        // Commissioner Tenure & Roundtable Counters (-1 / +1)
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
                        Text(
                            "Commissioner Tenure: ${scouter.commissionerTenureMonths} / 36 mo (${audit.commissionerKeyProgressPct}%)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            if (audit.arrowheadReady) "Arrowhead Honor Eligible ✓" else "12 mo + D20 for Arrowhead Honor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { persist(scouter.copy(commissionerTenureMonths = (scouter.commissionerTenureMonths - 1).coerceAtLeast(0))) }) {
                            Icon(Icons.Default.Remove, contentDescription = "-1 month")
                        }
                        IconButton(onClick = { persist(scouter.copy(commissionerTenureMonths = scouter.commissionerTenureMonths + 1)) }) {
                            Icon(Icons.Default.Add, contentDescription = "+1 month")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Frontier Roundtables Attended: ${scouter.roundtablesAttended}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { persist(scouter.copy(roundtablesAttended = (scouter.roundtablesAttended - 1).coerceAtLeast(0))) }) {
                            Icon(Icons.Default.Remove, contentDescription = "-1 Roundtable")
                        }
                        IconButton(onClick = { persist(scouter.copy(roundtablesAttended = scouter.roundtablesAttended + 1)) }) {
                            Icon(Icons.Default.Add, contentDescription = "+1 Roundtable")
                        }
                    }
                }
            }
        }

        Text("Adult Leader Training Modules", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        AdultScouterTrainingAndKnotVaultEngine.TRAINING_MODULES.forEach { (code, label) ->
            val done = code in coursesDone
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        persist(scouter.copy(completedCourseCodesPipe = AdultScouterTrainingAndKnotVaultEngine.togglePipeItem(scouter.completedCourseCodesPipe, code)))
                    },
            ) {
                Checkbox(
                    checked = done,
                    onCheckedChange = {
                        persist(scouter.copy(completedCourseCodesPipe = AdultScouterTrainingAndKnotVaultEngine.togglePipeItem(scouter.completedCourseCodesPipe, code)))
                    },
                )
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
        }

        HorizontalDivider()
        Text(
            "Wood Badge · ${scouter.woodBadgePatrol} 5-Goal Ticket (${audit.ticketDoneCount}/5)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
        )
        listOf(
            "ticket-1" to scouter.woodBadgeGoal1,
            "ticket-2" to scouter.woodBadgeGoal2,
            "ticket-3" to scouter.woodBadgeGoal3,
            "ticket-4" to scouter.woodBadgeGoal4,
            "ticket-5" to scouter.woodBadgeGoal5,
        ).forEach { (tid, goalText) ->
            val done = tid in ticketsDone
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        persist(scouter.copy(woodBadgeTicketDonePipe = AdultScouterTrainingAndKnotVaultEngine.togglePipeItem(scouter.woodBadgeTicketDonePipe, tid)))
                    },
            ) {
                Checkbox(
                    checked = done,
                    onCheckedChange = {
                        persist(scouter.copy(woodBadgeTicketDonePipe = AdultScouterTrainingAndKnotVaultEngine.togglePipeItem(scouter.woodBadgeTicketDonePipe, tid)))
                    },
                )
                Text(
                    goalText,
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
            }
        }

        HorizontalDivider()
        Text("Adult Square-Knot & Key Awards", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        AdultScouterTrainingAndKnotVaultEngine.SQUARE_KNOTS.forEach { (kid, kLabel) ->
            val earned = kid in knotsDone
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        persist(scouter.copy(earnedKnotsPipe = AdultScouterTrainingAndKnotVaultEngine.togglePipeItem(scouter.earnedKnotsPipe, kid)))
                    },
            ) {
                Checkbox(
                    checked = earned,
                    onCheckedChange = {
                        persist(scouter.copy(earnedKnotsPipe = AdultScouterTrainingAndKnotVaultEngine.togglePipeItem(scouter.earnedKnotsPipe, kid)))
                    },
                )
                Text(kLabel, style = MaterialTheme.typography.bodySmall, fontWeight = if (earned) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

// ============================================================================
// 4. FAMILY -> HOME & MOM: BIRDSBORO (19508) & DONNA'S HOME MAINTENANCE VAULT
// ============================================================================

@Composable
fun HomeAndDonnaMaintenanceVaultCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultPropertyKey: String = "home-19508",
) {
    val todayIso = remember { LocalDate.now().toString() }
    var activeProperty by remember(defaultPropertyKey) { mutableStateOf(defaultPropertyKey) }
    val rawJson = state.settings[HomeAndDonnaMaintenanceVaultEngine.SETTINGS_KEY]
    val tasks = remember(rawJson) { HomeAndDonnaMaintenanceVaultEngine.parseTasks(rawJson) }
    val audited = remember(tasks, activeProperty, todayIso) {
        HomeAndDonnaMaintenanceVaultEngine.auditProperty(tasks, activeProperty, todayIso)
    }

    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskNote by remember { mutableStateOf("") }

    fun persist(next: List<PropertyMaintTask>) {
        viewModel.saveSetting(
            HomeAndDonnaMaintenanceVaultEngine.SETTINGS_KEY,
            HomeAndDonnaMaintenanceVaultEngine.encodeTasks(next),
        )
    }

    val dueCount = audited.count { it.statusBadge != "GOOD" }

    CollapsibleBentoCard(
        title = "Home & Mom's (Donna) Seasonal Maintenance",
        subtitle = "HVAC filters, smoke/CO batteries, gutters, hose bibs & Donna's house upkeep",
        badgeText = if (dueCount > 0) "$dueCount due" else "All Good ✓",
        initiallyExpanded = false,
    ) {
        SegmentedPillRow(
            options = listOf(
                "home-19508" to "🏠 Our House (19508)",
                "donna-mom" to "💛 Mom's House (Donna)",
            ),
            selected = activeProperty,
            onSelect = { activeProperty = it },
        )

        audited.forEach { row ->
            val t = row.task
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (t.specNote.isNotBlank()) {
                                Text(t.specNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "Last: ${t.lastDoneIso} · Every ${t.intervalDays}d · Next Due: ${row.nextDueIso} (${row.daysRemaining}d)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusCapsule(
                            text = row.statusBadge,
                            containerColor = when (row.statusBadge) {
                                "OVERDUE" -> Color(0xFFEF4444)
                                "DUE_14D" -> Gold500
                                else -> Forest800
                            },
                            contentColor = if (row.statusBadge == "DUE_14D") Color(0xFF0F241A) else Color.White,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DatePickerPill(
                            label = "Last Done",
                            dateIso = t.lastDoneIso,
                            onDateSelected = { picked -> persist(HomeAndDonnaMaintenanceVaultEngine.markDone(tasks, t.id, picked)) },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { persist(HomeAndDonnaMaintenanceVaultEngine.adjustIntervalDays(tasks, t.id, -30)) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) { Text("-30d", style = MaterialTheme.typography.labelSmall) }
                            OutlinedButton(
                                onClick = { persist(HomeAndDonnaMaintenanceVaultEngine.adjustIntervalDays(tasks, t.id, 30)) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) { Text("+30d", style = MaterialTheme.typography.labelSmall) }
                            Button(
                                onClick = { persist(HomeAndDonnaMaintenanceVaultEngine.markDone(tasks, t.id, todayIso)) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text("Done ✓", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = newTaskTitle,
                onValueChange = { newTaskTitle = it },
                label = "Add Maintenance Item",
                modifier = Modifier.weight(1.1f),
            )
            ModernTextField(
                value = newTaskNote,
                onValueChange = { newTaskNote = it },
                label = "Size / Note",
                modifier = Modifier.weight(0.9f),
            )
            Button(
                onClick = {
                    if (newTaskTitle.isNotBlank()) {
                        persist(
                            tasks + PropertyMaintTask(
                                id = "pm-${UUID.randomUUID().toString().take(8)}",
                                propertyKey = activeProperty,
                                title = newTaskTitle.trim(),
                                specNote = newTaskNote.trim(),
                                intervalDays = 90,
                                lastDoneIso = todayIso,
                            )
                        )
                        newTaskTitle = ""
                        newTaskNote = ""
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) { Text("Add") }
        }
    }
}

// ============================================================================
// 5. FAMILY -> SPORTS: AUBREE & CHASE SEASON STATS & BAND/GAME HIGHLIGHTS
// ============================================================================

@Composable
fun YouthSeasonHighlightAndStatsCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[YouthSeasonHighlightAndStatsEngine.SETTINGS_KEY]
    val tracks = remember(rawJson) { YouthSeasonHighlightAndStatsEngine.parseTracks(rawJson) }
    var activeTrackId by remember { mutableStateOf("aubree-softball") }
    val current = tracks.firstOrNull { it.id == activeTrackId } ?: tracks.first()

    fun persist(next: List<com.geist.commandcenter.data.YouthSeasonTrack>) {
        viewModel.saveSetting(
            YouthSeasonHighlightAndStatsEngine.SETTINGS_KEY,
            YouthSeasonHighlightAndStatsEngine.encodeTracks(next),
        )
    }

    CollapsibleBentoCard(
        title = "Aubree & Chase Season Stats & Highlights",
        subtitle = "Softball, Marching Band, Baseball & Youth Football/BICYFL counters + 1-tap Tell Danny text",
        badgeText = "${current.youthName} · ${current.metric1Value}g",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tracks.forEach { tr ->
                FilterChip(
                    selected = activeTrackId == tr.id,
                    onClick = { activeTrackId = tr.id },
                    label = { Text("${tr.youthName} · ${tr.activityTitle}") },
                )
            }
        }

        listOf(
            Triple(1, current.metric1Label, current.metric1Value),
            Triple(2, current.metric2Label, current.metric2Value),
            Triple(3, current.metric3Label, current.metric3Value),
            Triple(4, current.metric4Label, current.metric4Value),
        ).forEach { (idx, label, value) ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("$label: $value", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { persist(YouthSeasonHighlightAndStatsEngine.adjustTrackMetric(tracks, current.id, idx, -1)) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text("-1") }
                        Button(
                            onClick = { persist(YouthSeasonHighlightAndStatsEngine.adjustTrackMetric(tracks, current.id, idx, 1)) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text("+1") }
                    }
                }
            }
        }

        var noteDraft by remember(current.id, current.highlightNote) { mutableStateOf(current.highlightNote) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = "${current.youthName} Season Highlight / Show Note",
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    persist(tracks.map { if (it.id == current.id) it.copy(highlightNote = noteDraft.trim()) else it })
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) { Text("Save") }
        }

        OutlinedButton(
            onClick = {
                copyV58Clip(
                    context,
                    "Danny Season Update",
                    YouthSeasonHighlightAndStatsEngine.buildDannyUpdateMessage(current),
                )
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy \"Tell Danny in SC\" Highlight Update", style = MaterialTheme.typography.labelMedium)
        }
    }
}

// ============================================================================
// 6. DRIVING -> GPS & STOPS: 51-CLINIC CORRIDOR PIT-STOP & EARLY-AM FUEL DIRECTORY
// ============================================================================

@Composable
fun BerksCorridorFuelAndPitStopCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val rawJson = state.settings[BerksCorridorFuelAndPitStopEngine.SETTINGS_KEY]
    val stops = remember(rawJson) { BerksCorridorFuelAndPitStopEngine.parseStops(rawJson) }
    var corridorFilter by remember { mutableStateOf("ALL") }
    var newName by remember { mutableStateOf("") }
    var newTown by remember { mutableStateOf("") }
    var newCorridor by remember { mutableStateOf("US-422") }

    fun persist(next: List<com.geist.commandcenter.data.CorridorPitStop>) {
        viewModel.saveSetting(
            BerksCorridorFuelAndPitStopEngine.SETTINGS_KEY,
            BerksCorridorFuelAndPitStopEngine.encodeStops(next),
        )
    }

    val corridors = listOf("ALL", "US-422", "US-222 North", "US-222 South", "US-15 / I-80", "PA-61 / HMSR")
    val visible = remember(stops, corridorFilter) {
        if (corridorFilter == "ALL") stops else stops.filter { it.corridorTag == corridorFilter }
    }

    CollapsibleBentoCard(
        title = "Early-AM Corridor Pit-Stops & 24/7 Fuel",
        subtitle = "Trusted 5:30 AM Wawa & Sheetz stops along US-422, US-222 N/S, US-15 & PA-61 to HMSR",
        badgeText = "${stops.size} stops",
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            corridors.forEach { cor ->
                FilterChip(
                    selected = corridorFilter == cor,
                    onClick = { corridorFilter = cor },
                    label = { Text(cor) },
                )
            }
        }

        visible.forEach { stop ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stop.corridorTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold500,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(stop.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stop.townAndExit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (stop.perksNote.isNotBlank()) {
                            Text(stop.perksNote, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row {
                        IconButton(
                            onClick = {
                                val uri = Uri.parse("geo:0,0?q=${Uri.encode(stop.mapsQuery)}")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            }
                        ) {
                            Icon(Icons.Default.Map, contentDescription = "Navigate", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (stop.id.startsWith("pit-") && stop.id.length > 10 && !stop.id.startsWith("pit-422") && !stop.id.startsWith("pit-222") && !stop.id.startsWith("pit-15n") && !stop.id.startsWith("pit-61n")) {
                            IconButton(onClick = { persist(stops.filterNot { it.id == stop.id }) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Stop")
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            corridors.drop(1).forEach { cor ->
                FilterChip(
                    selected = newCorridor == cor,
                    onClick = { newCorridor = cor },
                    label = { Text(cor) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = newName,
                onValueChange = { newName = it },
                label = "Add Pit Stop (e.g. Wawa Exton)",
                modifier = Modifier.weight(1.1f),
            )
            ModernTextField(
                value = newTown,
                onValueChange = { newTown = it },
                label = "Exit / Town",
                modifier = Modifier.weight(0.9f),
            )
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        persist(BerksCorridorFuelAndPitStopEngine.addStop(stops, newCorridor, newName, newTown, "Custom 24/7 pit stop"))
                        newName = ""
                        newTown = ""
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
            ) { Text("Pin") }
        }
    }
}
