package com.geist.commandcenter.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.JournalMath
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelWatchCompanionModalSheet(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val watchState by viewModel.watchState.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        viewModel.syncPixelWatchNow()
    }

    val today = LocalDate.now()
    val todayIso = today.toString()
    val activeEntry = state.timeEntries.firstOrNull { it.isActive }
    val clinicMap = state.clinics.associateBy { it.id }
    val activeClinicName = activeEntry?.let {
        if (it.clinicId == "admin") "Admin" else clinicMap[it.clinicId]?.name ?: it.clinicId
    }
    val nextShift = state.shifts
        .filter { it.dateIso >= todayIso }
        .sortedWith(compareBy({ it.dateIso }, { it.startTime }))
        .firstOrNull()
    val nextShiftClinic = nextShift?.let { clinicMap[it.clinicId]?.name ?: it.clinicId }
    val guardrail = WeeklyGuardrails.ruleFor(today.dayOfWeek)
    val streak = JournalMath.computeStreaks(state.journalEntries.map { it.entryDateIso }, today).currentStreak

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ExpressiveHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Default.Watch,
                            contentDescription = null,
                            tint = Gold400,
                            modifier = Modifier.size(26.dp),
                        )
                        Column {
                            Text(
                                text = "Pixel Watch 4 Companion",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = "Wear OS App · Carousel Tile · 2 Watch-Face Complications",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5E6DC),
                            )
                        }
                    }
                    StatusCapsule(
                        text = if (watchState.connectedNodes.isNotEmpty()) {
                            "● ${watchState.connectedNodes.size} Connected"
                        } else {
                            "Ready"
                        },
                        containerColor = if (watchState.connectedNodes.isNotEmpty()) Color(0xFF34D399) else Gold500,
                        contentColor = Color(0xFF0A1A13),
                    )
                }

                val phoneWifiIp = remember {
                    com.geist.commandcenter.wear.PhoneWatchSyncManager.detectLocalWifiIpv4()
                }
                Text(
                    text = buildString {
                        append(watchState.lastSyncMessage)
                        if (phoneWifiIp.isNotBlank()) {
                            append("\nWi-Fi Auto-Bridge ready at $phoneWifiIp:19508 (zero-typing Watch discovery)")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Gold400,
                    fontFamily = FontFamily.Monospace,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExpressivePrimaryButton(
                        text = if (watchState.syncing) "Syncing Watch…" else "Sync to Pixel Watch 4 Now",
                        onClick = { viewModel.syncPixelWatchNow() },
                        icon = Icons.Default.Refresh,
                        containerColor = Gold500,
                        contentColor = Color(0xFF0F241A),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Live Data Currently Streamed to Your Wrist
            BentoCard {
                Text(
                    text = "Live Wrist Snapshot",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                TonalListTile {
                    Text(
                        text = if (activeEntry != null) {
                            "⏱ Time Clock: ${if (activeEntry.isOnBreak) "On Break" else "Clocked In"} · $activeClinicName"
                        } else {
                            "⏱ Time Clock: Ready for 1-Tap Wrist Clock-In"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (nextShift != null) {
                            "🚗 Leave-By: ${CommuteMath.formatTime12h(nextShift.leaveBy)} for $nextShiftClinic (${nextShift.dateIso})"
                        } else {
                            "🚗 Leave-By: No upcoming clinic shift queued"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "🧭 Guardrail: ${guardrail.shortLabel} · 🔥 ${streak}d Anchor Streak",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Built-In Wrist OTA Auto-Updater (v4.3.0+) + First-Time Beam Setup
            BentoCard {
                Text(
                    text = "Built-In Wrist OTA Auto-Updater (v4.3.0+)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Once your Pixel Watch 4 is on v4.3.0+, it has its own built-in Wrist OTA Auto-Updater inside the 'Clinics & Sync' deck! It checks GitHub Releases directly from your watch — OR you can stage the update below to stream it over local Wi-Fi in seconds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (watchState.downloadingWatchApk) {
                    LinearProgressIndicator(
                        progress = { (watchState.downloadProgress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = Gold500,
                    )
                }

                ExpressivePrimaryButton(
                    text = if (watchState.downloadingWatchApk) {
                        "Staging Watch OTA (${watchState.downloadProgress}%)…"
                    } else {
                        "Stage Watch Update on Wi-Fi Relay"
                    },
                    onClick = { viewModel.downloadAndShareWatchApk(context, stageOnlyForWristOta = true) },
                    icon = Icons.Default.Download,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedButton(
                    onClick = { viewModel.downloadAndShareWatchApk(context, stageOnlyForWristOta = false) },
                    enabled = !watchState.downloadingWatchApk,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(
                        if (watchState.downloadingWatchApk) Icons.Default.Download else Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (watchState.downloadingWatchApk) {
                            "Downloading Watch APK (${watchState.downloadProgress}%)…"
                        } else {
                            "First-Time Setup: Download & Beam to Wear Installer 2"
                        },
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                TonalListTile {
                    Text("Quick 2-Minute Wrist Setup:", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "1. On Pixel Watch 4: Settings → System → About → tap Build Number 7 times, then open Developer Options → turn on Wireless Debugging.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "2. Install free 'Wear Installer 2' (or 'Bugjaeger') from Play Store on your Pixel phone, tap 'Download & Beam Pixel Watch 4 APK' above, and share it to Wear Installer 2.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "3. On Pixel Watch 4: Swipe watch face to add the 'Geist Command' Tile, or customize any watch face slot with 'Geist Shift & Weekly Hours' and 'Geist Leave-By & Guardrail'!",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
