package com.geist.commandcenter.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.R
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CorridorAndCatchUpEngine
import com.geist.commandcenter.data.JournalPrompts
import com.geist.commandcenter.data.WeekAheadReadinessEngine
import com.geist.commandcenter.data.YouthScoutAdvancement
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.PhotographicBannerCard
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.RadialArcGauge
import com.geist.commandcenter.ui.components.ScoutRankMedallion
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale

private val GearPackLabels = listOf(
    "Scrubs",
    "DP Badge",
    "Stethoscope",
    "Charger",
    "Lunch",
)

// ============================================================================
// 1. SUNDAY NIGHT "WEEK-AHEAD READINESS RITUAL" PHOTOGRAPHIC STORY SHEET
// ============================================================================

@Composable
fun WeekAheadRitualBanner(
    state: GeistUiState,
    onOpenRitual: () -> Unit,
) {
    val snap = remember(state.shifts, state.clinics, state.vehicles, state.mbSessions, state.commissionerLogs, state.settings) {
        WeekAheadReadinessEngine.build(
            shifts = state.shifts,
            clinics = state.clinics,
            vehicles = state.vehicles,
            mbSessions = state.mbSessions,
            commissionerLogs = state.commissionerLogs,
            settings = state.settings,
        )
    }

    PhotographicBannerCard(
        photoRes = R.drawable.photo_trail_compass,
        eyebrow = "90-Second Ritual · ${snap.weekRangeLabel}",
        title = "${snap.shiftCount} Shifts · ${snap.totalRoundTripMiles.toInt()} mi · Pack ${snap.gearPackedCount}/5",
        badgeLabel = if (snap.kiaReadyForWeek) "Kia Ready" else "Check Oil",
        onClick = onOpenRitual,
        trailingAction = {
            Surface(
                shape = CircleShape,
                color = Gold500,
            ) {
                Text(
                    text = "Launch →",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF0F241A),
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekAheadReadinessModalSheet(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onDismiss: () -> Unit,
) {
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var slideIdx by remember { mutableIntStateOf(0) }

    val snap = remember(state.shifts, state.clinics, state.vehicles, state.mbSessions, state.commissionerLogs, state.settings) {
        WeekAheadReadinessEngine.build(
            shifts = state.shifts,
            clinics = state.clinics,
            vehicles = state.vehicles,
            mbSessions = state.mbSessions,
            commissionerLogs = state.commissionerLogs,
            settings = state.settings,
        )
    }

    val checkedGear = remember(state.settings["shiftPackReadyPipe"]) {
        state.settings["shiftPackReadyPipe"].orEmpty().split("||").filter { it.isNotBlank() }.toSet()
    }

    fun toggleGearItem(label: String) {
        val fullName = when (label) {
            "Scrubs" -> "Scrubs & Jacket"
            "DP Badge" -> "DP ID Badge"
            "Stethoscope" -> "Stethoscope / Penlight"
            "Charger" -> "Pixel Charger"
            else -> "Packed Lunch & Water"
        }
        val next = if (fullName in checkedGear) checkedGear - fullName else checkedGear + fullName
        viewModel.saveSetting("shiftPackReadyPipe", next.joinToString("||"))
    }

    val slidePhotos = listOf(
        R.drawable.photo_hawk_mountain,
        R.drawable.photo_kia_soul,
        R.drawable.photo_trail_compass,
        R.drawable.photo_clinic_pavilion,
    )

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
            // 4-Bar Story Progress Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx <= slideIdx) Gold500
                                else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                            .clickable { slideIdx = idx },
                    )
                }
            }

            PhotographicHeroCard(
                photoRes = slidePhotos[slideIdx],
                minHeight = 260.dp,
            ) {
                when (slideIdx) {
                    0 -> {
                        FrostedGlassPill(text = "1 / 4 · WEEK RHYTHM · ${snap.weekRangeLabel.uppercase()}")
                        Text(
                            text = "${snap.shiftCount} Clinic Shifts Scheduled",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            snap.days.forEach { day ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (day.hasShift) Gold500 else Color.Black.copy(alpha = 0.46f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(74.dp)
                                            .padding(vertical = 10.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = "${day.dayShort} ${day.dayNum}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                            color = if (day.hasShift) Color(0xFF0F241A) else Gold400,
                                        )
                                        Text(
                                            text = day.primaryTag,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (day.hasShift) Color(0xFF0F241A) else Color.White,
                                        )
                                        Text(
                                            text = day.secondaryTag,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = if (day.hasShift) Color(0xFF0F241A).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.72f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        FrostedGlassPill(text = "2 / 4 · 2023 KIA SOUL FLEET CHECK")
                        Text(
                            text = "${snap.totalRoundTripMiles} Round-Trip Miles",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FrostedStatTile(
                                label = "EST. PAYOUT",
                                value = CommuteMath.formatUsd(snap.estReimbursementUsd),
                                modifier = Modifier.weight(1f),
                            )
                            FrostedStatTile(
                                label = "OIL REMAINING",
                                value = "${String.format(Locale.US, "%,d", snap.kiaOilRemainingMiles)} mi",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    2 -> {
                        FrostedGlassPill(text = "3 / 4 · FRONTIER & MERIT BADGES")
                        Text(
                            text = "Scouting Readiness",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FrostedStatTile(
                                label = "BOOKED MB",
                                value = "${snap.mbSessionsBooked}",
                                modifier = Modifier.weight(1f),
                            )
                            FrostedStatTile(
                                label = "OPEN DAYS",
                                value = "${snap.openCounselingSlots}",
                                modifier = Modifier.weight(1f),
                            )
                            FrostedStatTile(
                                label = "UNITS DUE",
                                value = "${snap.frontierUnitsDueCount}",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    else -> {
                        FrostedGlassPill(text = "4 / 4 · MONDAY MORNING PACK")
                        Text(
                            text = "Tap Gear as You Stage It",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GearPackLabels.forEach { shortLbl ->
                                val isReady = checkedGear.any { it.startsWith(shortLbl) || (shortLbl == "DP Badge" && it.contains("Badge")) || (shortLbl == "Lunch" && it.contains("Lunch")) || (shortLbl == "Charger" && it.contains("Charger")) }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isReady) Gold500 else Color.Black.copy(alpha = 0.50f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            toggleGearItem(shortLbl)
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (isReady) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF0F241A), modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = shortLbl,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isReady) Color(0xFF0F241A) else Color.White,
                                        )
                                    }
                                }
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
                    onClick = { if (slideIdx > 0) slideIdx-- else onDismiss() },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(if (slideIdx == 0) "Close" else "Back", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        if (slideIdx < 3) {
                            slideIdx++
                        } else {
                            viewModel.saveSetting("lastWeekRitualIso", LocalDate.now().toString())
                            onDismiss()
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Text(if (slideIdx < 3) "Next" else "Lock In Week ✓", fontWeight = FontWeight.ExtraBold)
                    if (slideIdx < 3) {
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Gold400, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FrostedStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.Black.copy(alpha = 0.44f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Gold400,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

// ============================================================================
// 2. MOM (DONNA) ROUTE-CORRIDOR PAIRING & DANNY (SC) RADIAL RING VISUAL DECK
// ============================================================================

@Composable
fun CorridorAndDannyVisualDeck(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val view = LocalView.current

    val pairing = remember(state.shifts, state.clinics, state.familyItems) {
        CorridorAndCatchUpEngine.pairDonnaErrandsWithUpcomingShifts(
            shifts = state.shifts,
            clinics = state.clinics,
            familyItems = state.familyItems,
        )
    }

    val rawDannyDate = state.settings["dannyLastContact"] ?: state.settings["dannyLastCatchUp"]
    val dannyRing = remember(rawDannyDate) {
        CorridorAndCatchUpEngine.evaluateDannyCatchUp(rawDannyDate)
    }
    val dannyPhone = state.settings["dannyPhone"].orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Danny (South Carolina) Visual Radial Ring Card (Minimal Words, High Visual Clarity)
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val hasDannyDate = !rawDannyDate.isNullOrBlank()
                RadialArcGauge(
                    progress = if (hasDannyDate) 1f - (dannyRing.ringFraction * 0.85f) else 0f,
                    centerPrimary = if (hasDannyDate) "${dannyRing.daysSinceLastCatchUp}d" else "Set",
                    centerSecondary = "DANNY SC",
                    accentColor = if (dannyRing.isDue) Gold500 else Color(0xFF10B981),
                    diameter = 76.dp,
                    strokeWidth = 8.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (!hasDannyDate) "Danny · South Carolina" else if (dannyRing.isDue) "Danny Catch-Up Due" else "Danny · South Carolina",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Forest800,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val uri = if (dannyPhone.isNotBlank()) Uri.parse("tel:${Uri.encode(dannyPhone)}") else Uri.parse("tel:")
                                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, uri)) }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Call Danny", tint = Gold400, modifier = Modifier.size(14.dp))
                                Text("Call", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val uri = if (dannyPhone.isNotBlank()) Uri.parse("smsto:${Uri.encode(dannyPhone)}") else Uri.parse("smsto:")
                                    val sms = Intent(Intent.ACTION_SENDTO, uri).apply {
                                        putExtra("sms_body", "Hey Danny! Thinking of you — free to catch up soon?")
                                    }
                                    runCatching { context.startActivity(sms) }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Sms, contentDescription = "Text Danny", modifier = Modifier.size(14.dp))
                                Text("Text", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Gold500.copy(alpha = 0.22f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    viewModel.logDannyCatchUp("Caught up with Danny")
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text("Spoke", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Mom (Donna) Route-Corridor Errand Pairing Strip
        if (pairing != null) {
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
                        Icon(Icons.Default.Route, contentDescription = null, tint = Gold500)
                        Text(
                            text = "${pairing.corridorLabel} · ${pairing.clinicName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Mom's Route",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pairing.openErrands.forEach { errand ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    viewModel.toggleFamilyItem(errand)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = errand.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. COURT-OF-HONOR & EAGLE TRAIL PHOTOGRAPHIC TROPHY WALL
// ============================================================================

@Composable
fun CourtOfHonorPhotographicWall(
    state: GeistUiState,
) {
    val aubreeDone = remember(state.settings["aubreeAdvancementDonePipe"]) {
        YouthScoutAdvancement.parseDoneIds(state.settings["aubreeAdvancementDonePipe"].orEmpty()).size
    }
    val aubreeTotal = YouthScoutAdvancement.aubreeStarToEagleMilestones.size.coerceAtLeast(1)

    val chaseDone = remember(state.settings["chaseAdvancementDonePipe"]) {
        YouthScoutAdvancement.parseDoneIds(state.settings["chaseAdvancementDonePipe"].orEmpty()).size
    }
    val chaseTotal = YouthScoutAdvancement.chaseTrailToFirstClassMilestones.size.coerceAtLeast(1)

    val eagleBadgesCount = remember(state.meritBadges) { state.meritBadges.count { it.isEagle } }
    val completedBlueCards = remember(state.scoutProgress) {
        state.scoutProgress.count { it.status.equals("Completed", ignoreCase = true) || it.status.contains("Ready", ignoreCase = true) }
    }

    PhotographicHeroCard(
        photoRes = R.drawable.photo_trail_compass,
        minHeight = 224.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FrostedGlassPill(text = "COURT OF HONOR · EAGLE TRAIL")
            FrostedGlassPill(text = "${state.meritBadges.size} Badges · $eagleBadgesCount Eagle")
        }

        // Aubree Star -> Life -> Eagle Visual Trail
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.46f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Aubree · Star Scout", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text("$aubreeDone / $aubreeTotal Life Reqs", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = Gold400, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ScoutRankMedallion("1st Class", achieved = true)
                    ScoutRankMedallion("Star", achieved = true)
                    ScoutRankMedallion("Life", achieved = aubreeDone >= aubreeTotal, activeTarget = aubreeDone < aubreeTotal)
                    ScoutRankMedallion("Eagle", achieved = false, activeTarget = aubreeDone >= aubreeTotal)
                }
                LinearProgressIndicator(
                    progress = { (aubreeDone.toFloat() / aubreeTotal.toFloat()).coerceIn(0.08f, 1f) },
                    color = Gold400,
                    trackColor = Color.White.copy(alpha = 0.18f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                )
            }
        }

        // Chase Rank Trail + Chad's Counselor Blue Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrostedStatTile(
                label = "CHASE TRAIL",
                value = "$chaseDone / $chaseTotal",
                modifier = Modifier.weight(1f),
            )
            FrostedStatTile(
                label = "SCOUTS TRACKED",
                value = "${state.scoutProgress.size} ($completedBlueCards Ready)",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

// ============================================================================
// 4. HANDS-FREE VOICE-TO-JOURNAL ("DRIVE-HOME AUDIO ANCHOR") SHEET
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceToJournalModalSheet(
    initialMode: String, // morning | evening
    existingAnswers: List<String>,
    onFinishSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val prompts = if (initialMode == "morning") JournalPrompts.morning else JournalPrompts.evening
    var stepIdx by remember { mutableIntStateOf(0) }
    val draftAnswers = remember {
        mutableStateListOf(
            existingAnswers.getOrElse(0) { "" },
            existingAnswers.getOrElse(1) { "" },
            existingAnswers.getOrElse(2) { "" },
            existingAnswers.getOrElse(3) { "" },
            existingAnswers.getOrElse(4) { "" },
        )
    }

    var ttsRef by remember { mutableStateOf<TextToSpeech?>(null) }

    fun speakPrompt(idx: Int) {
        val text = "Prompt ${idx + 1}. ${prompts[idx]}"
        runCatching {
            ttsRef?.stop()
            ttsRef?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "anchor_prompt_$idx")
        }
    }

    DisposableEffect(context) {
        var localTts: TextToSpeech? = null
        localTts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                localTts?.language = Locale.US
                localTts?.setSpeechRate(0.98f)
                localTts?.speak("Prompt 1. ${prompts[0]}", TextToSpeech.QUEUE_FLUSH, null, "anchor_prompt_0")
            }
        }
        ttsRef = localTts
        onDispose {
            runCatching {
                localTts?.stop()
                localTts?.shutdown()
            }
        }
    }

    LaunchedEffect(stepIdx) {
        if (stepIdx in prompts.indices && ttsRef != null) {
            speakPrompt(stepIdx)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty().trim()
            if (spoken.isNotBlank()) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                val formatted = spoken.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                draftAnswers[stepIdx] = if (draftAnswers[stepIdx].isBlank()) formatted else "${draftAnswers[stepIdx]} $formatted"
                if (stepIdx < 4) {
                    stepIdx++
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PhotographicHeroCard(
                photoRes = R.drawable.photo_campfire_lake,
                minHeight = 310.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FrostedGlassPill(
                        text = "${if (initialMode == "morning") "MORNING ANCHOR" else "EVENING REFLECTION"} · ${stepIdx + 1} / 5"
                    )
                    IconButton(onClick = { speakPrompt(stepIdx) }) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Repeat Prompt", tint = Gold400)
                    }
                }

                Text(
                    text = prompts[stepIdx],
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )

                if (draftAnswers[stepIdx].isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Black.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, Gold400.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "“${draftAnswers[stepIdx]}”",
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Glowing Hands-Free Voice Capture Orb
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Gold500,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                runCatching {
                                    ttsRef?.stop()
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, prompts[stepIdx])
                                    }
                                    speechLauncher.launch(intent)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = Color(0xFF0F241A), modifier = Modifier.size(22.dp))
                            Text(
                                text = "Tap & Speak Answer",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF0F241A),
                                fontWeight = FontWeight.ExtraBold,
                            )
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
                    onClick = { if (stepIdx > 0) stepIdx-- else onDismiss() },
                    shape = CircleShape,
                ) {
                    Text(if (stepIdx == 0) "Cancel" else "← Prev", fontWeight = FontWeight.Bold)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stepIdx < 4) {
                        OutlinedButton(
                            onClick = { stepIdx++ },
                            shape = CircleShape,
                        ) {
                            Text("Next →", fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            onFinishSave(draftAnswers.toList())
                            onDismiss()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Gold400, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Save Journal", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
