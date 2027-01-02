package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.AndroidAutoMirrorV2Engine
import com.geist.commandcenter.data.BiweeklyPayrollMileageSignoffPacketEngine
import com.geist.commandcenter.data.CoCaptainSyncV2AndRoleDashboardsEngine
import com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.FormationAudibleTree
import com.geist.commandcenter.data.PlayStationCoachClipboardV2Engine
import com.geist.commandcenter.data.YouthEagleTimelinePosterEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ============================================================================
// GEIST COMMAND CENTER — SEASON 2 · WAVE 10 (v8.0.0 · Build 80000 · MAJOR UPGRADE #2)
// Native Jetpack Compose Material 3 Flagship Cards
// ============================================================================

private fun sharePlainTextV80(context: Context, subject: String, body: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(send, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun copyToClipboardV80(context: Context, label: String, text: String) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

// ============================================================================
// 1. FAMILY CO-CAPTAIN 2.0: INSTANT DIFF MERGE BANNER & ROLE DASHBOARDS
// ============================================================================

@Composable
fun CoCaptainSyncV2AndRoleDashboardsCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultRole: String = "alyssa",
) {
    val context = LocalContext.current
    val savedRoleRaw = state.settings[CoCaptainSyncV2AndRoleDashboardsEngine.SETTINGS_KEY_ROLE_FOCUS]
    var selectedRole by remember(savedRoleRaw, defaultRole) {
        mutableStateOf(CoCaptainSyncV2AndRoleDashboardsEngine.parseSavedRole(savedRoleRaw, defaultRole))
    }
    var syncInput by remember { mutableStateOf("") }
    var mergeBannerMsg by remember { mutableStateOf("") }
    var copiedShareLink by remember { mutableStateOf(false) }
    var donnaRequestDraft by remember { mutableStateOf("") }

    val diffPreview = remember(syncInput, state.vehicles, state.familyItems, state.settings) {
        if (syncInput.isBlank()) null
        else CoCaptainSyncV2AndRoleDashboardsEngine.computeDiffPreview(
            rawShareInput = syncInput,
            localVehicles = state.vehicles,
            localFamilyItems = state.familyItems,
            localSettings = state.settings,
        )
    }

    val roleView = remember(selectedRole, state.vehicles, state.familyItems, state.settings) {
        CoCaptainSyncV2AndRoleDashboardsEngine.buildRoleDashboardSummary(
            roleId = selectedRole,
            vehicles = state.vehicles,
            familyItems = state.familyItems,
            settings = state.settings,
        )
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.People, contentDescription = null, tint = Forest800)
                Column {
                    Text(
                        text = "Family Co-Captain 2.0 · Diff Merge & Roles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "v8.0 Major #2 · 1-Tap QR/Drive Diff Merge + Alyssa, Aubree, Chase & Mom Donna Views",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = selectedRole.uppercase(Locale.US),
                containerColor = Gold500.copy(alpha = 0.25f),
                contentColor = Forest800,
            )
        }

        // 1-Tap QR / Drive Diff Merge Banner
        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🔄 Instant QR / Drive Co-Captain Diff Merge",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    OutlinedButton(
                        onClick = {
                            val pkt = CoCaptainTwoWaySyncEngine.buildPacket(
                                senderDevice = "chad-pixel",
                                exportedAtIso = LocalDate.now().toString(),
                                vehicles = state.vehicles,
                                familyItems = state.familyItems,
                                shifts = state.shifts,
                                settings = state.settings,
                                compactForUrlLink = true,
                            )
                            val link = CoCaptainTwoWaySyncEngine.buildAlyssaSyncDeepLinkUrl(pkt)
                            copyToClipboardV80(context, "Co-Captain 2.0 Link", link)
                            copiedShareLink = true
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(if (copiedShareLink) "✓ Link Copied" else "Copy Alyssa Link")
                    }
                }

                ModernTextField(
                    value = syncInput,
                    onValueChange = { syncInput = it },
                    label = "Paste Co-Captain QR link or .geistsync JSON to preview diff...",
                    modifier = Modifier.fillMaxWidth(),
                )

                if (diffPreview != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF059669).copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Incoming from ${diffPreview.senderDevice} (${diffPreview.exportedAtIso}):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "• ${diffPreview.newOrChangedFamilyTasks} New/Updated Family Tasks · " +
                                    "2023 Kia Δ +${diffPreview.kia2023DeltaMiles} mi · " +
                                    "2016 Kia Δ +${diffPreview.kia2016DeltaMiles} mi · " +
                                    "${diffPreview.changedSharedBoardsCount} Shared Boards",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(
                                onClick = {
                                    viewModel.applyCoCaptainDeltaMerge(syncInput) { _, msg ->
                                        mergeBannerMsg = msg
                                        syncInput = ""
                                    }
                                },
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("1-Tap Merge Changes Now", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                if (mergeBannerMsg.isNotBlank()) {
                    Text(
                        text = mergeBannerMsg,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF059669),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Role-Tailored Home Dashboard Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "alyssa" to "🍎 Alyssa",
                "aubree" to "🎺🥎 Aubree",
                "chase" to "⚾🏈 Chase",
                "donna" to "💐 Mom Donna",
            ).forEach { (roleId, label) ->
                FilterChip(
                    selected = selectedRole == roleId,
                    onClick = {
                        selectedRole = roleId
                        viewModel.saveSetting(
                            CoCaptainSyncV2AndRoleDashboardsEngine.SETTINGS_KEY_ROLE_FOCUS,
                            CoCaptainSyncV2AndRoleDashboardsEngine.encodeSavedRole(roleId),
                        )
                    },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                )
            }
        }

        Text(
            text = roleView.headline,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )

        listOf(
            roleView.primaryTileTitle to roleView.primaryTileLines,
            roleView.secondaryTileTitle to roleView.secondaryTileLines,
            roleView.tertiaryTileTitle to roleView.tertiaryTileLines,
        ).forEach { (tileTitle, tileLines) ->
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(tileTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                    tileLines.forEach { ln ->
                        Text(ln, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (selectedRole == "donna") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModernTextField(
                    value = donnaRequestDraft,
                    onValueChange = { donnaRequestDraft = it },
                    label = "Add quick Mom Donna errand / ride note...",
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val clean = donnaRequestDraft.trim()
                        if (clean.isNotBlank()) {
                            viewModel.addFamilyItem(
                                lane = "donna",
                                title = clean,
                                subtag = "Errands",
                                dueDateIso = LocalDate.now().toString(),
                                notes = "Added from Mom Donna Role Dashboard",
                            )
                            donnaRequestDraft = ""
                        }
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Add")
                }
            }
        }
    }
}

// ============================================================================
// 2. WORK: COMPLETE BI-WEEKLY PAYROLL & MILEAGE SIGN-OFF PACKET
// ============================================================================

@Composable
fun BiweeklyPayrollMileageSignoffPacketCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var periodStartIso by remember { mutableStateOf(today.minusDays(13).toString()) }
    var periodEndIso by remember { mutableStateOf(today.toString()) }
    var copiedCsv by remember { mutableStateOf(false) }

    val packet = remember(
        periodStartIso,
        periodEndIso,
        state.clinics,
        state.shifts,
        state.timeEntries,
        state.settings,
    ) {
        BiweeklyPayrollMileageSignoffPacketEngine.buildPacket(
            periodStartIso = periodStartIso,
            periodEndIso = periodEndIso,
            clinics = state.clinics,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            settings = state.settings,
        )
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Work, contentDescription = null, tint = Forest800)
                Column {
                    Text(
                        text = "Bi-Weekly Payroll & Mileage Sign-Off Packet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "v8.0 Major #2 · Printable Summary + CSV Bundle ($21.96/hr · $32.94 OT · $0.76/mi)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = if (packet.signedOffStamp.isNotBlank()) "✓ Signed Off" else CommuteMath.formatUsd(packet.combinedGrossAndMileageUsd),
                containerColor = Gold500.copy(alpha = 0.25f),
                contentColor = Forest800,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ModernTextField(
                value = periodStartIso,
                onValueChange = { periodStartIso = it.trim() },
                label = "Start (YYYY-MM-DD)",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = periodEndIso,
                onValueChange = { periodEndIso = it.trim() },
                label = "End (YYYY-MM-DD)",
                modifier = Modifier.weight(1f),
            )
        }

        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = String.format(
                        Locale.US,
                        "Hours: %.2fh Reg ($%.2f/hr) + %.2fh OT ($%.2f/hr) → Est Gross Wages: %s",
                        packet.regularHours,
                        packet.hourlyRateUsd,
                        packet.overtimeHours,
                        packet.overtimeRateUsd,
                        CommuteMath.formatUsd(packet.grossWagesUsd),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "Mileage: %.1f Reimb Mi / %.1f Car Mi (incl %.1f Hop Mi) → Tax-Free Mileage: +%s",
                        packet.totalReimbMiles,
                        packet.totalCarMiles,
                        packet.interOfficeHopMiles,
                        CommuteMath.formatUsd(packet.totalMileageReimbUsd),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF059669),
                )
                if (packet.signedOffStamp.isNotBlank()) {
                    Text(
                        text = "Sign-Off Stamp: ${packet.signedOffStamp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Forest800,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val printable = BiweeklyPayrollMileageSignoffPacketEngine.buildPrintablePacketSummary(packet)
                    sharePlainTextV80(
                        context,
                        "Geist Bi-Weekly Payroll & Mileage Packet ($periodStartIso..$periodEndIso)",
                        printable,
                    )
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Share Printable Packet")
            }

            OutlinedButton(
                onClick = {
                    val csv = BiweeklyPayrollMileageSignoffPacketEngine.exportCsvBundle(packet)
                    copyToClipboardV80(context, "Bi-Weekly Payroll CSV", csv)
                    copiedCsv = true
                    sharePlainTextV80(
                        context,
                        "Geist_BiWeekly_Payroll_Mileage_${periodStartIso}_to_${periodEndIso}.csv",
                        csv,
                    )
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(4.dp))
                Text(if (copiedCsv) "✓ CSV Shared & Copied" else "Export CSV Bundle")
            }

            OutlinedButton(
                onClick = {
                    val stamps = BiweeklyPayrollMileageSignoffPacketEngine
                        .parseStamps(state.settings[BiweeklyPayrollMileageSignoffPacketEngine.SETTINGS_KEY_STAMPS])
                        .toMutableMap()
                    val key = "${periodStartIso}_$periodEndIso"
                    if (stamps[key].isNullOrBlank()) {
                        val nowStr = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
                        stamps[key] = "Signed off ${LocalDate.now()} $nowStr"
                    } else {
                        stamps.remove(key)
                    }
                    viewModel.saveSetting(
                        BiweeklyPayrollMileageSignoffPacketEngine.SETTINGS_KEY_STAMPS,
                        BiweeklyPayrollMileageSignoffPacketEngine.encodeStamps(stamps),
                    )
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(4.dp))
                Text(if (packet.signedOffStamp.isNotBlank()) "Clear Sign-Off" else "Stamp Sign-Off")
            }
        }
    }
}

// ============================================================================
// 3. SCOUTING: INTERACTIVE YOUTH TRAIL-TO-EAGLE READINESS TIMELINE POSTER
// ============================================================================

@Composable
fun YouthEagleTimelinePosterCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    selectedKid: String = "aubree",
) {
    val context = LocalContext.current
    val poster = remember(selectedKid, state.settings) {
        YouthEagleTimelinePosterEngine.buildPoster(selectedKid, state.settings)
    }
    var goalDraft by remember(selectedKid, poster.conferenceGoalNote) {
        mutableStateOf(poster.conferenceGoalNote)
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Explore, contentDescription = null, tint = Forest800)
                Column {
                    Text(
                        text = "${poster.youthFullName} · Trail-to-Eagle Poster",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "v8.0 Major #2 · Hawk Mountain #528 · Printable for Troop Committee & Conferences",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = "${poster.earnedMeritBadges}/21 MB",
                containerColor = Gold500.copy(alpha = 0.25f),
                contentColor = Forest800,
            )
        }

        TonalListTile {
            Text(
                text = "Badges: ${poster.earnedMeritBadges}/21 (${poster.eagleRequiredEarned}/14 Eagle-Req) · " +
                    "Camping: ${poster.campingNightsTotal} Nights · Service: ${poster.serviceHoursTotal} Hrs",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        poster.rankStops.forEach { stop ->
            val icon = when (stop.status) {
                "EARNED" -> "✅"
                "IN_PROGRESS" -> "🧭"
                else -> "○"
            }
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "$icon ${stop.rankName} (${stop.status.replace('_', ' ')})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = stop.requirementFocus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        ModernTextField(
            value = goalDraft,
            onValueChange = { goalDraft = it },
            label = "Next Scoutmaster Conference / Troop Committee Goal",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val notes = YouthEagleTimelinePosterEngine
                        .parseNotes(state.settings[YouthEagleTimelinePosterEngine.SETTINGS_KEY_NOTES])
                        .toMutableMap()
                    notes["${poster.youthKey}_conferenceGoal"] = goalDraft.trim()
                    viewModel.saveSetting(
                        YouthEagleTimelinePosterEngine.SETTINGS_KEY_NOTES,
                        YouthEagleTimelinePosterEngine.encodeNotes(notes),
                    )
                },
                shape = CircleShape,
            ) {
                Text("Save Goal")
            }

            Button(
                onClick = {
                    val shareText = YouthEagleTimelinePosterEngine.buildShareablePosterText(
                        poster.copy(conferenceGoalNote = goalDraft.trim())
                    )
                    sharePlainTextV80(
                        context,
                        "${poster.youthFullName} — Trail-to-Eagle Readiness Timeline Poster",
                        shareText,
                    )
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Print / Share Conference Poster")
            }
        }
    }
}

// ============================================================================
// 4. PLAYSTATION HUB 2.0: 4-AUDIBLE TREE DESIGNER & PLAYOFF BRACKET SIMULATOR
// ============================================================================

@Composable
fun PlayStationCoachClipboardV2Card(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val raw = state.settings[PlayStationCoachClipboardV2Engine.SETTINGS_KEY]
    val clipboard = remember(raw) { PlayStationCoachClipboardV2Engine.parse(raw) }

    var newGameTag by remember { mutableStateOf("CFB 27") }
    var newFormation by remember { mutableStateOf("") }
    var newSquare by remember { mutableStateOf("") }
    var newTriangle by remember { mutableStateOf("") }
    var newL1 by remember { mutableStateOf("") }
    var newR1 by remember { mutableStateOf("") }

    fun saveClipboard(next: com.geist.commandcenter.data.PlayStationClipboardV2State) {
        viewModel.saveSetting(
            PlayStationCoachClipboardV2Engine.SETTINGS_KEY,
            PlayStationCoachClipboardV2Engine.encode(next),
        )
    }

    val pairs = if (clipboard.bracket.mode == "NFL_EAGLES_PLAYOFF") {
        PlayStationCoachClipboardV2Engine.NFL_DIVISIONAL_PAIRS
    } else {
        PlayStationCoachClipboardV2Engine.CFP_QUARTERFINAL_PAIRS
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.SportsEsports, contentDescription = null, tint = Forest800)
                Column {
                    Text(
                        text = "Coach's Clipboard 2.0 · Audibles & Playoff Bracket",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "v8.0 Major #2 · CFB 27 & Madden 27 4-Audible Sets (▢/△/L1/R1) + 12-Team CFP / NFL Bracket",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = "🏆 ${clipboard.bracket.nationalOrSuperBowlChamp}",
                containerColor = Gold500.copy(alpha = 0.25f),
                contentColor = Forest800,
            )
        }

        // 4-Audible Formation Sets
        clipboard.trees.forEach { tree ->
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "[${tree.gameTag}] ${tree.formationName}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text("▢ Quick Pass: ${tree.squareQuickPass}", style = MaterialTheme.typography.bodySmall)
                    Text("△ Run / RPO: ${tree.triangleRunRpo}", style = MaterialTheme.typography.bodySmall)
                    Text("L1 PA / Shot: ${tree.l1PlayActionShot}", style = MaterialTheme.typography.bodySmall)
                    Text("R1 Man / Screen: ${tree.r1ManBeaterScreen}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Hot-Route / Red Zone: ${tree.hotRouteAndRedZoneNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Add Custom 4-Audible Set
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("CFB 27", "Madden 27").forEach { tag ->
                FilterChip(
                    selected = newGameTag == tag,
                    onClick = { newGameTag = tag },
                    label = { Text(tag, fontWeight = FontWeight.Bold) },
                )
            }
        }
        ModernTextField(
            value = newFormation,
            onValueChange = { newFormation = it },
            label = "Formation Name (e.g. Gun Trips TE / Bunch Offset)",
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(
                value = newSquare,
                onValueChange = { newSquare = it },
                label = "▢ Quick Audible",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = newTriangle,
                onValueChange = { newTriangle = it },
                label = "△ Run / RPO",
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModernTextField(
                value = newL1,
                onValueChange = { newL1 = it },
                label = "L1 PA / Shot",
                modifier = Modifier.weight(1f),
            )
            ModernTextField(
                value = newR1,
                onValueChange = { newR1 = it },
                label = "R1 Man / Screen",
                modifier = Modifier.weight(1f),
            )
        }
        Button(
            onClick = {
                if (newFormation.isNotBlank()) {
                    val added = FormationAudibleTree(
                        id = "aud-${System.currentTimeMillis()}",
                        gameTag = newGameTag,
                        formationName = newFormation.trim(),
                        squareQuickPass = newSquare.trim().ifBlank { "Mesh / Stick" },
                        triangleRunRpo = newTriangle.trim().ifBlank { "Inside Zone" },
                        l1PlayActionShot = newL1.trim().ifBlank { "PA Crossers" },
                        r1ManBeaterScreen = newR1.trim().ifBlank { "HB Screen" },
                        hotRouteAndRedZoneNote = "Custom 4-audible tree armed",
                    )
                    saveClipboard(clipboard.copy(trees = listOf(added) + clipboard.trees))
                    newFormation = ""
                    newSquare = ""
                    newTriangle = ""
                    newL1 = ""
                    newR1 = ""
                }
            },
            shape = CircleShape,
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("Add 4-Audible Formation Set")
        }

        HorizontalDivider()

        // 12-Team CFP / NFL Playoff Bracket Simulator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Gold500)
                Text(
                    text = if (clipboard.bracket.mode == "CFP_12_TEAM") {
                        "12-Team CFP Playoff Simulator"
                    } else {
                        "NFL Playoff Bracket Simulator"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = clipboard.bracket.mode == "CFP_12_TEAM",
                    onClick = {
                        saveClipboard(clipboard.copy(bracket = PlayStationCoachClipboardV2Engine.defaultBracket("CFP_12_TEAM")))
                    },
                    label = { Text("🏈 CFP") },
                )
                FilterChip(
                    selected = clipboard.bracket.mode == "NFL_EAGLES_PLAYOFF",
                    onClick = {
                        saveClipboard(clipboard.copy(bracket = PlayStationCoachClipboardV2Engine.defaultBracket("NFL_EAGLES_PLAYOFF")))
                    },
                    label = { Text("🦅 NFL") },
                )
            }
        }

        pairs.forEachIndexed { idx, (teamA, teamB) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(teamA, teamB).forEach { tm ->
                    FilterChip(
                        selected = clipboard.bracket.quarterfinalWinners.getOrNull(idx) == tm,
                        onClick = {
                            saveClipboard(
                                PlayStationCoachClipboardV2Engine.advanceQuarterfinalWinner(clipboard, idx, tm)
                            )
                        },
                        label = { Text(tm, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Text(
            text = "Semifinalists: ${clipboard.bracket.semifinalWinners.joinToString("  vs.  ")}  →  Tap Champion:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            clipboard.bracket.quarterfinalWinners.chunked(2).forEachIndexed { sIdx, pair ->
                pair.forEach { tm ->
                    FilterChip(
                        selected = clipboard.bracket.nationalOrSuperBowlChamp == tm,
                        onClick = {
                            val nextSf = clipboard.bracket.semifinalWinners.toMutableList()
                            if (sIdx in nextSf.indices) nextSf[sIdx] = tm
                            saveClipboard(
                                clipboard.copy(
                                    bracket = clipboard.bracket.copy(
                                        semifinalWinners = nextSf,
                                        nationalOrSuperBowlChamp = tm,
                                    )
                                )
                            )
                        },
                        label = { Text("🏆 $tm", fontWeight = FontWeight.ExtraBold) },
                    )
                }
            }
        }
    }
}

// ============================================================================
// 5. ANDROID AUTO MIRROR 2.0: SMART WORKDAY VS OFF-DAY DECK & WEEK RECAP
// ============================================================================

@Composable
fun AndroidAutoMirrorV2Card(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val overrideVal = state.settings[AndroidAutoMirrorV2Engine.SETTINGS_KEY_DECK_MODE].orEmpty().ifBlank { "AUTO_SMART" }
    val effectiveMode = remember(todayIso, state.shifts, state.timeEntries, state.settings) {
        AndroidAutoMirrorV2Engine.resolveEffectiveDeckMode(
            todayIso = todayIso,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            settings = state.settings,
        )
    }
    val recap = remember(todayIso, state.shifts, state.timeEntries, state.settings) {
        AndroidAutoMirrorV2Engine.computeWeekCommuteRecap(
            todayIso = todayIso,
            shifts = state.shifts,
            timeEntries = state.timeEntries,
            settings = state.settings,
        )
    }

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Forest800)
                Column {
                    Text(
                        text = "Android Auto Mirror 2.0 (2023 Kia Soul 10.25\")",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "v8.0 Major #2 · Smart Workday vs. Off-Day Family Car Deck, Week Recap & Voice Triage",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = if (effectiveMode == "WORKDAY") "🏥 Workday Deck" else "🏕️ Off-Day Deck",
                containerColor = Gold500.copy(alpha = 0.25f),
                contentColor = Forest800,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "AUTO_SMART" to "✨ Auto Smart",
                "WORKDAY" to "🏥 Workday Clinic",
                "OFF_DAY_FAMILY" to "🏕️ Off-Day Family",
            ).forEach { (modeKey, label) ->
                FilterChip(
                    selected = overrideVal == modeKey,
                    onClick = {
                        viewModel.saveSetting(AndroidAutoMirrorV2Engine.SETTINGS_KEY_DECK_MODE, modeKey)
                    },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                )
            }
        }

        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "📊 Hands-Free End-of-Week Commute Recap (Spoken in 2023 Kia Soul)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${recap.shiftsCount} shifts · ${recap.workedHours}h worked · ${recap.carMiles} car mi " +
                        "(${recap.reimbursableMiles} reimb mi) → +${CommuteMath.formatUsd(recap.taxFreeMileageUsd)} tax-free",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "🎙️ Steering-Wheel Voice Family Errand Triage",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Say \"Alyssa pick up Rx\", \"Aubree band reeds\", \"Chase baseball socks\", or \"Mom Donna pharmacy\" on the steering-wheel mic — auto-creates a Family Hub task in that lane!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
