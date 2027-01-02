package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.PhotoCamera
import com.geist.commandcenter.data.KeyedPhotoMapCodec
import com.geist.commandcenter.data.Wave17PhotoKeys
import com.geist.commandcenter.ui.components.createCameraCaptureTempUri
import com.geist.commandcenter.ui.components.encodeGalleryUriToDataUri
import com.geist.commandcenter.ui.components.rememberDecodedPhotoBitmap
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.data.BsaMeritBadgeCatalogEntry
import com.geist.commandcenter.data.ScoutbookPlusYouthEngine
import com.geist.commandcenter.data.ScoutbookYouthProfile
import com.geist.commandcenter.data.YouthCampingTripRecord
import com.geist.commandcenter.data.YouthHikingRecord
import com.geist.commandcenter.data.YouthLeadershipPositionRecord
import com.geist.commandcenter.data.YouthMeritBadgeRecord
import com.geist.commandcenter.data.YouthRankRecord
import com.geist.commandcenter.data.YouthServiceRecord
import com.geist.commandcenter.data.YouthSpecialAwardRecord
import com.geist.commandcenter.pdf.GeistPdfExporter
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.theme.Forest800
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private val SbEmerald = Color(0xFF047857) // High-contrast accessible Emerald-700 (pairs with pure Color.White)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScoutbookPlusYouthBinderCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultScoutKey: String = "aubree",
    initiallyExpanded: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val todayIso = remember { LocalDate.now().toString() }

    var activeScoutKey by remember(defaultScoutKey) { mutableStateOf(defaultScoutKey) }
    val settingKey = remember(activeScoutKey) { ScoutbookPlusYouthEngine.settingsKeyFor(activeScoutKey) }
    val profile = remember(state.settings[settingKey], activeScoutKey) {
        ScoutbookPlusYouthEngine.parseProfileJson(state.settings[settingKey], activeScoutKey)
    }
    val audit = remember(profile) {
        ScoutbookPlusYouthEngine.calculateAudit(profile)
    }

    fun saveProfile(updated: ScoutbookYouthProfile) {
        viewModel.saveSetting(
            ScoutbookPlusYouthEngine.settingsKeyFor(updated.scoutKey),
            ScoutbookPlusYouthEngine.encodeProfileJson(updated),
        )
    }

    var activeTab by remember { mutableStateOf("ranks") } // ranks | badges | positions | camping | hikes_service | awards_profile | import_export

    val rawRankPhotos = state.settings[KeyedPhotoMapCodec.SETTINGS_KEY_RANK_PHOTOS]
    val rankPhotos = remember(rawRankPhotos) { KeyedPhotoMapCodec.parseMap(rawRankPhotos) }
    val rawBlueCardPhotos = state.settings[Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS]
    val blueCardPhotos = remember(rawBlueCardPhotos) { KeyedPhotoMapCodec.parseMap(rawBlueCardPhotos) }

    // Dialog states
    var editingRankSpec by remember { mutableStateOf<ScoutbookPlusYouthEngine.RankCatalogSpec?>(null) }
    var editingBadge by remember { mutableStateOf<YouthMeritBadgeRecord?>(null) }

    // Merit Badge tab state
    var badgeFilterMode by remember { mutableStateOf("mine") } // mine | eagle_catalog | all_catalog
    var badgeSearchQuery by remember { mutableStateOf("") }
    var quickAddBadgeDate by remember { mutableStateOf(todayIso) }

    // POR form state
    var showPorForm by remember { mutableStateOf(false) }
    var porTitle by remember { mutableStateOf(ScoutbookPlusYouthEngine.QUALIFYING_POSITIONS.first().first) }
    var porPatrol by remember { mutableStateOf("") }
    var porStart by remember { mutableStateOf(todayIso) }
    var porEnd by remember { mutableStateOf("") }
    var porRankTarget by remember { mutableStateOf("Star") }
    var porNotes by remember { mutableStateOf("") }

    // Camping Trip form state
    var showCampForm by remember { mutableStateOf(false) }
    var campName by remember { mutableStateOf("") }
    var campLocation by remember { mutableStateOf("") }
    var campStart by remember { mutableStateOf(todayIso) }
    var campEnd by remember { mutableStateOf("") }
    var campTentNights by remember { mutableStateOf("2") }
    var campCabinNights by remember { mutableStateOf("0") }
    var campIsLongTerm by remember { mutableStateOf(false) }
    var campNotes by remember { mutableStateOf("") }

    // Hike & Service form state
    var showHikeForm by remember { mutableStateOf(false) }
    var hikeTrail by remember { mutableStateOf("") }
    var hikeDate by remember { mutableStateOf(todayIso) }
    var hikeMiles by remember { mutableStateOf("") }
    var hikeNotes by remember { mutableStateOf("") }

    var showServiceForm by remember { mutableStateOf(false) }
    var svcTitle by remember { mutableStateOf("") }
    var svcOrg by remember { mutableStateOf("") }
    var svcDate by remember { mutableStateOf(todayIso) }
    var svcHours by remember { mutableStateOf("") }
    var svcIsConservation by remember { mutableStateOf(false) }
    var svcIsEagleProj by remember { mutableStateOf(false) }

    // Awards & Profile form state
    var showProfileEdit by remember(activeScoutKey) { mutableStateOf(false) }
    var bsaIdDraft by remember(profile.bsaMemberId, activeScoutKey) { mutableStateOf(profile.bsaMemberId) }
    var unitDraft by remember(profile.unitLabel, activeScoutKey) { mutableStateOf(profile.unitLabel) }
    var patrolDraft by remember(profile.patrolName, activeScoutKey) { mutableStateOf(profile.patrolName) }
    var joinedDraft by remember(profile.dateJoinedIso, activeScoutKey) { mutableStateOf(profile.dateJoinedIso) }
    var swimDraft by remember(profile.swimClassification, activeScoutKey) { mutableStateOf(profile.swimClassification) }
    var swimDateDraft by remember(profile.swimTestDateIso, activeScoutKey) { mutableStateOf(profile.swimTestDateIso) }
    var oaStatusDraft by remember(profile.oaStatus, activeScoutKey) { mutableStateOf(profile.oaStatus) }
    var oaLodgeDraft by remember(profile.oaLodgeName, activeScoutKey) { mutableStateOf(profile.oaLodgeName) }
    var eagleProjTitleDraft by remember(profile.eagleProjectTitle, activeScoutKey) { mutableStateOf(profile.eagleProjectTitle) }

    var customAwardName by remember { mutableStateOf("") }
    var customAwardDate by remember { mutableStateOf(todayIso) }

    // Import / Export state
    var pasteImportDraft by remember { mutableStateOf("") }
    var exportingPdf by remember { mutableStateOf(false) }

    val fileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!raw.isNullOrBlank()) {
                    val (merged, count) = ScoutbookPlusYouthEngine.importFromScoutbookCsvOrText(profile, raw)
                    saveProfile(merged)
                    Toast.makeText(context, "Imported $count Scoutbook Plus item(s) into ${profile.displayName}'s record!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Could not read selected Scoutbook file.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    CollapsibleBentoCard(
        title = "Scoutbook Plus · Youth Advancement & Activity Record",
        subtitle = "${profile.displayName}: ${audit.currentRankName} -> ${audit.nextRankName} · ${audit.totalBadgesTowardEagle21}/21 Eagle Slots · ${audit.totalTentNights} Tent Nights",
        badgeText = "${audit.completedBadgesCount} MBs",
        initiallyExpanded = initiallyExpanded,
    ) {
        // 1. Aubree / Chase Switcher Pill
        SegmentedPillRow(
            options = listOf(
                "aubree" to "⚜️ Aubree's Scoutbook",
                "chase" to "⚜️ Chase's Scoutbook",
            ),
            selected = activeScoutKey,
            onSelect = { activeScoutKey = it },
        )

        // 2. Top KPI Dashboard Tiles (Rank & Tenure, Eagle 21-Slot Count, Camping MB/OA, Service & POR)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TonalListTile(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text("CURRENT RANK", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = audit.currentRankName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (audit.currentRankEarnedIso.isNotBlank()) {
                        "BOR ${audit.currentRankEarnedIso} (${audit.monthsInCurrentRank} mo)"
                    } else {
                        "Tap Ranks below to add dates"
                    },
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            TonalListTile(modifier = Modifier.weight(1f)) {
                Text("EAGLE 21-BADGE TRACK", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${audit.totalBadgesTowardEagle21} / 21",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${audit.eagleRequiredSlotsFilled}/14 Eagle · ${audit.electiveSlotsFilled} Elec",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        var showOverallTotalsEditor by remember(activeScoutKey) { mutableStateOf(false) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = { showOverallTotalsEditor = !showOverallTotalsEditor },
            ) {
                Text("CAMPING & HIKING (TAP ±)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${audit.totalCampingNights} Total Nts (${audit.campingMbQualifyingNights}/20 MB)",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "${audit.shortTermTentNights} wknd · ${audit.summerCampTentNights} summer · ${audit.totalCabinNights} cabin · ${audit.totalHikingMiles} mi",
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            TonalListTile(
                modifier = Modifier.weight(1f),
                onClick = { showOverallTotalsEditor = !showOverallTotalsEditor },
            ) {
                Text("POR & SERVICE (TAP ±)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${audit.totalLeadershipMonths} mo · ${audit.totalServiceHours}h",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${audit.activePositionLabel.take(18)} · ${audit.totalConservationHours}h conserv.",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        // Prominent 1-Tap Quick +/- & Set-Exact Overall Totals Editor
        OutlinedButton(
            onClick = { showOverallTotalsEditor = !showOverallTotalsEditor },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (showOverallTotalsEditor) {
                    "Hide ± Overall Camping Nights & Totals Editor"
                } else {
                    "± Edit Camping Nights, Hiking, Service & Leadership Totals"
                },
                fontWeight = FontWeight.ExtraBold,
            )
        }

        if (showOverallTotalsEditor) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${profile.displayName} · Quick Add / Subtract or Set Exact Totals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Tap - / + to adjust, or type any exact number and tap Set — updates Scoutbook Plus, Camping MB, Kittatinny #5 OA, and National Outdoor Awards live.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    @Composable
                    fun QuickTotalRow(
                        label: String,
                        currentDisplay: String,
                        metricKey: String,
                        minusStep: Double,
                        minusLabel: String,
                        plusStep1: Double,
                        plusLabel1: String,
                        plusStep2: Double? = null,
                        plusLabel2: String? = null,
                    ) {
                        var exactDraft by remember(activeScoutKey, currentDisplay) { mutableStateOf("") }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = currentDisplay,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            saveProfile(ScoutbookPlusYouthEngine.adjustOverallMetricDelta(profile, metricKey, minusStep))
                                        },
                                    ) { Text(minusLabel, fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = {
                                            saveProfile(ScoutbookPlusYouthEngine.adjustOverallMetricDelta(profile, metricKey, plusStep1))
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                    ) { Text(plusLabel1, fontWeight = FontWeight.Bold) }
                                    if (plusStep2 != null && plusLabel2 != null) {
                                        OutlinedButton(
                                            onClick = {
                                                saveProfile(ScoutbookPlusYouthEngine.adjustOverallMetricDelta(profile, metricKey, plusStep2))
                                            },
                                        ) { Text(plusLabel2, fontWeight = FontWeight.Bold) }
                                    }
                                    ModernTextField(
                                        value = exactDraft,
                                        onValueChange = { exactDraft = it },
                                        label = "Exact",
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (exactDraft.isNotBlank()) {
                                        Button(
                                            onClick = {
                                                exactDraft.trim().toDoubleOrNull()?.let { target ->
                                                    saveProfile(ScoutbookPlusYouthEngine.setExactOverallMetric(profile, metricKey, target))
                                                    exactDraft = ""
                                                }
                                            },
                                        ) { Text("Set", fontWeight = FontWeight.ExtraBold) }
                                    }
                                }
                            }
                        }
                    }

                    QuickTotalRow(
                        label = "Weekend / Short-Term Tent Nights",
                        currentDisplay = "${audit.shortTermTentNights} nights",
                        metricKey = "short_tent",
                        minusStep = -1.0,
                        minusLabel = "-1",
                        plusStep1 = 1.0,
                        plusLabel1 = "+1",
                        plusStep2 = 2.0,
                        plusLabel2 = "+2",
                    )
                    QuickTotalRow(
                        label = "Summer Camp Tent Nights (5+ = OA Long-Term)",
                        currentDisplay = "${audit.summerCampTentNights} nights",
                        metricKey = "summer_camp",
                        minusStep = -1.0,
                        minusLabel = "-1",
                        plusStep1 = 1.0,
                        plusLabel1 = "+1",
                        plusStep2 = 5.0,
                        plusLabel2 = "+5",
                    )
                    QuickTotalRow(
                        label = "Cabin Camping Nights",
                        currentDisplay = "${audit.totalCabinNights} nights",
                        metricKey = "cabin",
                        minusStep = -1.0,
                        minusLabel = "-1",
                        plusStep1 = 1.0,
                        plusLabel1 = "+1",
                    )
                    QuickTotalRow(
                        label = "Overall Hiking Miles",
                        currentDisplay = "${audit.totalHikingMiles} mi",
                        metricKey = "hiking",
                        minusStep = -1.0,
                        minusLabel = "-1",
                        plusStep1 = 1.0,
                        plusLabel1 = "+1",
                        plusStep2 = 5.0,
                        plusLabel2 = "+5",
                    )
                    QuickTotalRow(
                        label = "Overall Service Hours",
                        currentDisplay = "${audit.totalServiceHours} hrs",
                        metricKey = "service",
                        minusStep = -1.0,
                        minusLabel = "-1",
                        plusStep1 = 1.0,
                        plusLabel1 = "+1",
                        plusStep2 = 5.0,
                        plusLabel2 = "+5",
                    )
                    QuickTotalRow(
                        label = "Conservation Service Hours (Life / NOA)",
                        currentDisplay = "${audit.totalConservationHours} hrs",
                        metricKey = "conservation",
                        minusStep = -1.0,
                        minusLabel = "-1",
                        plusStep1 = 1.0,
                        plusLabel1 = "+1",
                        plusStep2 = 3.0,
                        plusLabel2 = "+3",
                    )
                    QuickTotalRow(
                        label = "Leadership Tenure Days (~${audit.totalLeadershipMonths} mo)",
                        currentDisplay = "${audit.totalLeadershipDays} days",
                        metricKey = "leadership_days",
                        minusStep = -15.0,
                        minusLabel = "-15d",
                        plusStep1 = 15.0,
                        plusLabel1 = "+15d",
                        plusStep2 = 30.0,
                        plusLabel2 = "+30d",
                    )
                }
            }
        }

        // Needs Awarding at Next Court of Honor Alert Pill (just like Scoutbook Plus!)
        if (audit.needsAwardingAtNextCoh.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "🏅 Needs Awarding at Next Court of Honor (${audit.needsAwardingAtNextCoh.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = audit.needsAwardingAtNextCoh.take(5).joinToString("  ·  "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        // 3. 7 Scoutbook Plus Sub-Tabs
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "ranks" to "Ranks & Dates",
                "badges" to "Merit Badges (${profile.meritBadges.size})",
                "positions" to "Youth Positions (${profile.positions.size})",
                "camping" to "Camping Trips (${profile.campingTrips.size})",
                "hikes_service" to "Hikes & Service (${profile.hikes.size + profile.serviceProjects.size})",
                "awards_profile" to "Awards & BSA ID",
                "import_export" to "Import / PDF",
            ).forEach { (tabId, label) ->
                FilterChip(
                    selected = activeTab == tabId,
                    onClick = { activeTab = tabId },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                )
            }
        }

        when (activeTab) {
            // ================================================================
            // SUB-TAB 1: RANKS EARNED (BOR) & AWARDED (COURT OF HONOR) DATES
            // ================================================================
            "ranks" -> {
                val rankMap = remember(profile.ranks) { profile.ranks.associateBy { it.rankId } }
                Text(
                    text = "Tap any Rank to enter Scoutmaster Conference, Board of Review (Earned), and Court of Honor (Awarded) dates:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    ScoutbookPlusYouthEngine.RANK_SPECS.forEach { spec ->
                        val rec = rankMap[spec.rankId]
                        val status = rec?.status ?: "NOT_STARTED"
                        val isEarned = status == "EARNED" || status == "AWARDED"
                        val rankPhotoUri = rankPhotos[KeyedPhotoMapCodec.rankPhotoKey(activeScoutKey, spec.rankId)]
                        val rankThumb = rememberDecodedPhotoBitmap(rankPhotoUri)

                        TonalListTile(onClick = { editingRankSpec = spec }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (rankThumb != null) {
                                    Image(
                                        bitmap = rankThumb,
                                        contentDescription = "${spec.rankName} photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "${spec.emoji} ${spec.rankName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        if (spec.tenureMonthsRequired > 0) {
                                            Text(
                                                text = "(${spec.tenureMonthsRequired} mo tenure)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    val dateSummary = buildString {
                                        if (!rec?.earnedDateIso.isNullOrBlank()) append("BOR Earned: ${rec?.earnedDateIso}")
                                        if (!rec?.awardedDateIso.isNullOrBlank()) {
                                            if (isNotEmpty()) append("  ·  ")
                                            append("COH Awarded: ${rec?.awardedDateIso}")
                                        }
                                        if (!rec?.smcDateIso.isNullOrBlank() && isEmpty()) {
                                            append("SMC: ${rec?.smcDateIso}")
                                        }
                                    }
                                    Text(
                                        text = dateSummary.ifBlank { "Tap to log Earned / Awarded dates" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isEarned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isEarned) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }

                                StatusCapsule(
                                    text = when (status) {
                                        "AWARDED" -> "Awarded ✓"
                                        "EARNED" -> "BOR Earned"
                                        "IN_PROGRESS" -> "Working"
                                        else -> "+ Add Date"
                                    },
                                    containerColor = when (status) {
                                        "AWARDED" -> SbEmerald
                                        "EARNED" -> Forest800
                                        "IN_PROGRESS" -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    contentColor = when (status) {
                                        "AWARDED" -> Color.White
                                        "EARNED" -> Color.White
                                        "IN_PROGRESS" -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // ================================================================
            // SUB-TAB 2: FULL 135+ SCOUTING AMERICA MERIT BADGE LIBRARY & LOG
            // ================================================================
            "badges" -> {
                val earnedById = remember(profile.meritBadges) { profile.meritBadges.associateBy { it.badgeId } }

                SegmentedPillRow(
                    options = listOf(
                        "mine" to "${profile.displayName}'s Badges (${profile.meritBadges.size})",
                        "eagle_catalog" to "Eagle-Req (18)",
                        "all_catalog" to "All 135+ Catalog",
                    ),
                    selected = badgeFilterMode,
                    onSelect = { badgeFilterMode = it },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = badgeSearchQuery,
                        onValueChange = {
                            badgeSearchQuery = it
                            if (it.isNotBlank() && badgeFilterMode == "mine" && profile.meritBadges.isEmpty()) {
                                badgeFilterMode = "all_catalog"
                            }
                        },
                        label = "Search 135+ Merit Badges (e.g. Camping, Archery, Welding)",
                        modifier = Modifier.weight(1.30f),
                    )
                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Earned Date",
                        dateIso = quickAddBadgeDate,
                        onDateSelected = { quickAddBadgeDate = it },
                        modifier = Modifier.weight(0.95f),
                    )
                }

                if (badgeFilterMode == "mine") {
                    val myFiltered = remember(profile.meritBadges, badgeSearchQuery) {
                        if (badgeSearchQuery.isBlank()) profile.meritBadges
                        else profile.meritBadges.filter { it.badgeName.contains(badgeSearchQuery.trim(), ignoreCase = true) }
                    }
                    if (myFiltered.isEmpty()) {
                        TonalListTile {
                            Text(
                                text = "No Merit Badges logged for ${profile.displayName} yet. Tap 'Eagle-Req (18)' or 'All 135+ Catalog' above (or type any badge name in Search) to check off completed & partial badges in 1 tap!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            myFiltered.forEach { mb ->
                                val hasBlueCard = blueCardPhotos.containsKey(Wave17PhotoKeys.youthBlueCardKey(activeScoutKey, mb.badgeId))
                                TonalListTile(onClick = { editingBadge = mb }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                StatusCapsule(
                                                    text = if (mb.isEagleRequired) "Eagle" else "Elective",
                                                    containerColor = if (mb.isEagleRequired) Forest800 else MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = if (mb.isEagleRequired) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                                Text(
                                                    text = mb.badgeName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                                if (hasBlueCard) {
                                                    StatusCapsule(
                                                        text = "Blue Card 📷",
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                            val meta = buildString {
                                                append(mb.status)
                                                if (mb.completedDateIso.isNotBlank()) append(" · Earned ${mb.completedDateIso}")
                                                else append(" · Tap to set completed date")
                                                if (mb.awardedDateIso.isNotBlank()) append(" · COH ${mb.awardedDateIso}")
                                                if (mb.counselorName.isNotBlank()) append(" · MBC: ${mb.counselorName}")
                                            }
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (mb.notes.isNotBlank()) {
                                                Text(mb.notes, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                        StatusCapsule(
                                            text = if (mb.completedDateIso.isNotBlank()) "✎ ${mb.completedDateIso}" else "✎ Set Date",
                                            containerColor = Forest800,
                                            contentColor = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val catalogList = remember(badgeFilterMode, badgeSearchQuery) {
                        val pool = if (badgeFilterMode == "eagle_catalog") {
                            ScoutbookPlusYouthEngine.ALL_BSA_MERIT_BADGES.filter { it.isEagleRequired }
                        } else {
                            ScoutbookPlusYouthEngine.ALL_BSA_MERIT_BADGES
                        }
                        if (badgeSearchQuery.isBlank()) pool.take(45)
                        else pool.filter { it.name.contains(badgeSearchQuery.trim(), ignoreCase = true) }
                    }

                    if (badgeSearchQuery.isBlank() && badgeFilterMode == "all_catalog") {
                        Text(
                            text = "Showing first 45 of ${ScoutbookPlusYouthEngine.ALL_BSA_MERIT_BADGES.size} official badges — type in Search above to jump to any badge A–Z!",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        catalogList.forEach { cat: BsaMeritBadgeCatalogEntry ->
                            val existing = earnedById[cat.id]
                            TonalListTile(
                                onClick = {
                                    if (existing != null) {
                                        editingBadge = existing
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (cat.isEagleRequired) "Eagle-Required Track" else "Elective Merit Badge",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cat.isEagleRequired) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    if (existing != null) {
                                        StatusCapsule(
                                            text = if (existing.completedDateIso.isNotBlank()) "✓ ${existing.completedDateIso} · ✎" else "${existing.status} · ✎ Date",
                                            containerColor = SbEmerald,
                                            contentColor = Color.White,
                                        )
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(
                                                onClick = {
                                                    val rec = YouthMeritBadgeRecord(
                                                        id = UUID.randomUUID().toString(),
                                                        badgeId = cat.id,
                                                        badgeName = cat.name,
                                                        isEagleRequired = cat.isEagleRequired,
                                                        status = "COMPLETED",
                                                        completedDateIso = quickAddBadgeDate.trim(),
                                                    )
                                                    saveProfile(profile.copy(meritBadges = profile.meritBadges + rec))
                                                },
                                                shape = CircleShape,
                                                colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                                            ) {
                                                Text("+ Earned", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val rec = YouthMeritBadgeRecord(
                                                        id = UUID.randomUUID().toString(),
                                                        badgeId = cat.id,
                                                        badgeName = cat.name,
                                                        isEagleRequired = cat.isEagleRequired,
                                                        status = "IN_PROGRESS",
                                                    )
                                                    saveProfile(profile.copy(meritBadges = profile.meritBadges + rec))
                                                },
                                                shape = CircleShape,
                                            ) {
                                                Text("Partial", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ================================================================
            // SUB-TAB 3: YOUTH LEADERSHIP POSITIONS OF RESPONSIBILITY (POR)
            // ================================================================
            "positions" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Total Leadership Tenure: ${audit.totalLeadershipDays} days (~${audit.totalLeadershipMonths} months)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { showPorForm = !showPorForm },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showPorForm) "Close" else "Add Position", fontWeight = FontWeight.Bold)
                    }
                }

                if (showPorForm) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ScoutbookPlusYouthEngine.QUALIFYING_POSITIONS.forEach { (title, _) ->
                            FilterChip(
                                selected = porTitle == title,
                                onClick = { porTitle = title },
                                label = { Text(title) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModernTextField(
                            value = porStart,
                            onValueChange = { porStart = it },
                            label = "Start Date (YYYY-MM-DD)",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = porEnd,
                            onValueChange = { porEnd = it },
                            label = "End Date (blank = Current)",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModernTextField(
                            value = porPatrol,
                            onValueChange = { porPatrol = it },
                            label = "Patrol / Unit Note",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = porRankTarget,
                            onValueChange = { porRankTarget = it },
                            label = "Rank Credit (Star/Life/Eagle)",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    ModernTextField(
                        value = porNotes,
                        onValueChange = { porNotes = it },
                        label = "Leadership accomplishments / notes",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    ExpressivePrimaryButton(
                        text = "Save Youth Leadership Position",
                        icon = Icons.Default.Check,
                        onClick = {
                            val rec = YouthLeadershipPositionRecord(
                                id = UUID.randomUUID().toString(),
                                positionTitle = porTitle,
                                unitName = profile.unitLabel,
                                patrolName = porPatrol.trim(),
                                startDateIso = porStart.trim().ifBlank { todayIso },
                                endDateIso = porEnd.trim(),
                                appliesToRank = porRankTarget.trim(),
                                notes = porNotes.trim(),
                            )
                            saveProfile(profile.copy(positions = listOf(rec) + profile.positions))
                            porNotes = ""
                            showPorForm = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (profile.positions.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = "No past or current Youth Positions logged yet — tap 'Add Position' to record Patrol Leader, SPL, Quartermaster, Den Chief, Troop Guide, Scribe, etc.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        profile.positions.forEach { pos ->
                            TonalListTile {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(pos.positionTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                            if (pos.endDateIso.isBlank()) {
                                                StatusCapsule(text = "ACTIVE", containerColor = SbEmerald, contentColor = Color.White)
                                            } else if (pos.appliesToRank.isNotBlank()) {
                                                StatusCapsule(text = pos.appliesToRank)
                                            }
                                        }
                                        Text(
                                            text = "${pos.startDateIso} -> ${pos.endDateIso.ifBlank { "Present" }}  ·  ${pos.tenureDays()} days (~${pos.tenureMonthsApprox()} mo)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (pos.patrolName.isNotBlank() || pos.notes.isNotBlank()) {
                                            Text(
                                                text = listOf(pos.patrolName, pos.notes).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (pos.endDateIso.isBlank()) {
                                            TextButton(
                                                onClick = {
                                                    val next = profile.positions.map {
                                                        if (it.id == pos.id) it.copy(endDateIso = todayIso) else it
                                                    }
                                                    saveProfile(profile.copy(positions = next))
                                                }
                                            ) {
                                                Text("End Term", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                saveProfile(profile.copy(positions = profile.positions.filterNot { it.id == pos.id }))
                                            }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Position", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ================================================================
            // SUB-TAB 4: ITEMIZED CAMPING TRIPS LOG (CAMPING MB 20-NT + OA 15-NT)
            // ================================================================
            "camping" -> {
                val campMbPct = (audit.campingMbQualifyingNights / 20f).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Camping MB Req 9a: ${audit.campingMbQualifyingNights}/20 Qualifying Tent Nights",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = if (audit.oaEligible15Nights) "OA 15-Night ✓" else "${audit.totalTentNights}/15 OA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { campMbPct },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                }

                Button(
                    onClick = { showCampForm = !showCampForm },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (showCampForm) "Close Trip Form" else "Log Camping Trip", fontWeight = FontWeight.Bold)
                }

                if (showCampForm) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = campName,
                            onValueChange = { campName = it },
                            label = "Campout / Summer Camp Name",
                            modifier = Modifier.weight(1.2f),
                        )
                        ModernTextField(
                            value = campLocation,
                            onValueChange = { campLocation = it },
                            label = "Location (e.g. HMSR)",
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(
                            value = campStart,
                            onValueChange = { campStart = it },
                            label = "Start Date",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = campEnd,
                            onValueChange = { campEnd = it },
                            label = "End Date",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModernTextField(
                            value = campTentNights,
                            onValueChange = { campTentNights = it },
                            label = "Tent Nights",
                            modifier = Modifier.weight(1f),
                        )
                        ModernTextField(
                            value = campCabinNights,
                            onValueChange = { campCabinNights = it },
                            label = "Cabin Nights",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = campIsLongTerm, onCheckedChange = { campIsLongTerm = it })
                        Text(
                            text = "Long-Term Resident Summer Camp (counts up to 6 nights for Camping MB & OA)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    ModernTextField(
                        value = campNotes,
                        onValueChange = { campNotes = it },
                        label = "Activities, weather, cooking or rank skills completed",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExpressivePrimaryButton(
                        text = "Save Camping Trip",
                        icon = Icons.Default.Check,
                        onClick = {
                            if (campName.isBlank()) {
                                Toast.makeText(context, "Enter a campout or trip name", Toast.LENGTH_SHORT).show()
                                return@ExpressivePrimaryButton
                            }
                            val rec = YouthCampingTripRecord(
                                id = UUID.randomUUID().toString(),
                                tripName = campName.trim(),
                                location = campLocation.trim(),
                                startDateIso = campStart.trim().ifBlank { todayIso },
                                endDateIso = campEnd.trim(),
                                tentNights = campTentNights.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                cabinNights = campCabinNights.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                isLongTermSummerCamp = campIsLongTerm,
                                notes = campNotes.trim(),
                            )
                            saveProfile(profile.copy(campingTrips = listOf(rec) + profile.campingTrips))
                            campName = ""
                            campLocation = ""
                            campNotes = ""
                            campIsLongTerm = false
                            showCampForm = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (profile.campingTrips.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = "No camping trips logged yet — record weekend patrol campouts, Klondike Derbies, and Hawk Mountain Scout Reservation summer camp!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        profile.campingTrips.forEach { c ->
                            TonalListTile {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(c.tripName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                                if (c.isLongTermSummerCamp) {
                                                    StatusCapsule(
                                                        text = "Summer Camp",
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${c.startDateIso}${if (c.endDateIso.isNotBlank()) "–${c.endDateIso}" else ""} · ${c.tentNights} tent / ${c.cabinNights} cabin nts${if (c.location.isNotBlank()) " · ${c.location}" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (c.notes.isNotBlank()) {
                                                Text(c.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                saveProfile(profile.copy(campingTrips = profile.campingTrips.filterNot { it.id == c.id }))
                                            }
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Campout", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val updated = profile.campingTrips.map {
                                                    if (it.id == c.id) it.copy(tentNights = (it.tentNights - 1).coerceAtLeast(0)) else it
                                                }
                                                saveProfile(profile.copy(campingTrips = updated))
                                            },
                                            label = { Text("-1 Tent") },
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val updated = profile.campingTrips.map {
                                                    if (it.id == c.id) it.copy(tentNights = it.tentNights + 1) else it
                                                }
                                                saveProfile(profile.copy(campingTrips = updated))
                                            },
                                            label = { Text("+1 Tent") },
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val updated = profile.campingTrips.map {
                                                    if (it.id == c.id) it.copy(cabinNights = (it.cabinNights - 1).coerceAtLeast(0)) else it
                                                }
                                                saveProfile(profile.copy(campingTrips = updated))
                                            },
                                            label = { Text("-1 Cabin") },
                                        )
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val updated = profile.campingTrips.map {
                                                    if (it.id == c.id) it.copy(cabinNights = it.cabinNights + 1) else it
                                                }
                                                saveProfile(profile.copy(campingTrips = updated))
                                            },
                                            label = { Text("+1 Cabin") },
                                        )
                                        FilterChip(
                                            selected = c.isLongTermSummerCamp,
                                            onClick = {
                                                val updated = profile.campingTrips.map {
                                                    if (it.id == c.id) it.copy(isLongTermSummerCamp = !it.isLongTermSummerCamp) else it
                                                }
                                                saveProfile(profile.copy(campingTrips = updated))
                                            },
                                            label = { Text("Summer Camp") },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ================================================================
            // SUB-TAB 5: HIKING & SERVICE / CONSERVATION ACTIVITY LOGS
            // ================================================================
            "hikes_service" -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showHikeForm = !showHikeForm },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Forest800, contentColor = Color.White),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (showHikeForm) "Close Hike" else "+ Log Hike (${audit.totalHikingMiles} mi)", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { showServiceForm = !showServiceForm },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (showServiceForm) "Close Service" else "+ Service (${audit.totalServiceHours}h)", fontWeight = FontWeight.ExtraBold)
                    }
                }

                if (showHikeForm) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = hikeTrail, onValueChange = { hikeTrail = it }, label = "Trail / Route Name", modifier = Modifier.weight(1.3f))
                        ModernTextField(value = hikeMiles, onValueChange = { hikeMiles = it }, label = "Miles", modifier = Modifier.weight(0.7f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = hikeDate, onValueChange = { hikeDate = it }, label = "Date (YYYY-MM-DD)", modifier = Modifier.weight(1f))
                        ModernTextField(value = hikeNotes, onValueChange = { hikeNotes = it }, label = "Notes / Compass Req", modifier = Modifier.weight(1f))
                    }
                    ExpressivePrimaryButton(
                        text = "Save Hike Log",
                        icon = Icons.Default.Check,
                        onClick = {
                            val mi = hikeMiles.trim().toDoubleOrNull() ?: 0.0
                            if (hikeTrail.isBlank() || mi <= 0.0) return@ExpressivePrimaryButton
                            val rec = YouthHikingRecord(
                                id = UUID.randomUUID().toString(),
                                trailName = hikeTrail.trim(),
                                dateIso = hikeDate.trim().ifBlank { todayIso },
                                miles = mi,
                                notes = hikeNotes.trim(),
                            )
                            saveProfile(profile.copy(hikes = listOf(rec) + profile.hikes))
                            hikeTrail = ""
                            hikeMiles = ""
                            hikeNotes = ""
                            showHikeForm = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (showServiceForm) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = svcTitle, onValueChange = { svcTitle = it }, label = "Service Project Name", modifier = Modifier.weight(1.3f))
                        ModernTextField(value = svcHours, onValueChange = { svcHours = it }, label = "Hours", modifier = Modifier.weight(0.7f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = svcDate, onValueChange = { svcDate = it }, label = "Date (YYYY-MM-DD)", modifier = Modifier.weight(1f))
                        ModernTextField(value = svcOrg, onValueChange = { svcOrg = it }, label = "Beneficiary / Org", modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = svcIsConservation, onCheckedChange = { svcIsConservation = it })
                            Text("Conservation (Life 3h)", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = svcIsEagleProj, onCheckedChange = { svcIsEagleProj = it })
                            Text("Eagle Project", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    ExpressivePrimaryButton(
                        text = "Save Service Project",
                        icon = Icons.Default.Check,
                        onClick = {
                            val hrs = svcHours.trim().toDoubleOrNull() ?: 0.0
                            if (svcTitle.isBlank() || hrs <= 0.0) return@ExpressivePrimaryButton
                            val rec = YouthServiceRecord(
                                id = UUID.randomUUID().toString(),
                                projectTitle = svcTitle.trim(),
                                organization = svcOrg.trim(),
                                dateIso = svcDate.trim().ifBlank { todayIso },
                                hours = hrs,
                                isConservation = svcIsConservation,
                                isEagleProject = svcIsEagleProj,
                            )
                            saveProfile(profile.copy(serviceProjects = listOf(rec) + profile.serviceProjects))
                            svcTitle = ""
                            svcHours = ""
                            svcOrg = ""
                            svcIsConservation = false
                            svcIsEagleProj = false
                            showServiceForm = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (profile.hikes.isEmpty() && profile.serviceProjects.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = "No hikes or service projects recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        profile.hikes.forEach { h ->
                            TonalListTile {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("🥾 ${h.trailName} — ${h.miles} mi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${h.dateIso}${if (h.notes.isNotBlank()) " · ${h.notes}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = {
                                            val updated = profile.hikes.map {
                                                if (it.id == h.id) it.copy(miles = Math.round(((it.miles - 1.0).coerceAtLeast(0.5)) * 10.0) / 10.0) else it
                                            }
                                            saveProfile(profile.copy(hikes = updated))
                                        }) { Text("-1m") }
                                        TextButton(onClick = {
                                            val updated = profile.hikes.map {
                                                if (it.id == h.id) it.copy(miles = Math.round((it.miles + 1.0) * 10.0) / 10.0) else it
                                            }
                                            saveProfile(profile.copy(hikes = updated))
                                        }) { Text("+1m") }
                                        IconButton(onClick = { saveProfile(profile.copy(hikes = profile.hikes.filterNot { it.id == h.id })) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Hike", modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }
                            }
                        }
                        profile.serviceProjects.forEach { s ->
                            TonalListTile {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("🤝 ${s.projectTitle} — ${s.hours}h", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (s.isConservation) StatusCapsule(text = "Conservation")
                                            if (s.isEagleProject) StatusCapsule(text = "Eagle Project", containerColor = Forest800, contentColor = Color.White)
                                        }
                                        Text("${s.dateIso}${if (s.organization.isNotBlank()) " · ${s.organization}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = {
                                            val updated = profile.serviceProjects.map {
                                                if (it.id == s.id) it.copy(hours = Math.round(((it.hours - 0.5).coerceAtLeast(0.5)) * 10.0) / 10.0) else it
                                            }
                                            saveProfile(profile.copy(serviceProjects = updated))
                                        }) { Text("-0.5h") }
                                        TextButton(onClick = {
                                            val updated = profile.serviceProjects.map {
                                                if (it.id == s.id) it.copy(hours = Math.round((it.hours + 0.5) * 10.0) / 10.0) else it
                                            }
                                            saveProfile(profile.copy(serviceProjects = updated))
                                        }) { Text("+0.5h") }
                                        IconButton(onClick = { saveProfile(profile.copy(serviceProjects = profile.serviceProjects.filterNot { it.id == s.id })) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Service", modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ================================================================
            // SUB-TAB 6: AWARDS, TOTIN'/FIREM'N, OA, SWIM CHECK & BSA MEMBER ID
            // ================================================================
            "awards_profile" -> {
                TonalListTile(onClick = { showProfileEdit = !showProfileEdit }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${profile.displayName}'s BSA Member Profile & OA / Swim Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "BSA ID: ${profile.bsaMemberId.ifBlank { "Tap to set" }} · Unit: ${profile.unitLabel.ifBlank { "—" }} · Patrol: ${profile.patrolName.ifBlank { "—" }}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "Swim: ${profile.swimClassification.ifBlank { "—" }} · OA: ${profile.oaStatus.ifBlank { "—" }} ${profile.oaLodgeName}".trim(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Default.Edit, contentDescription = "Edit BSA Profile", modifier = Modifier.size(18.dp))
                    }
                }

                if (showProfileEdit) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = bsaIdDraft, onValueChange = { bsaIdDraft = it }, label = "BSA Member ID", modifier = Modifier.weight(1f))
                        ModernTextField(value = unitDraft, onValueChange = { unitDraft = it }, label = "Unit (e.g. Troop 595)", modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = patrolDraft, onValueChange = { patrolDraft = it }, label = "Patrol Name", modifier = Modifier.weight(1f))
                        ModernTextField(value = joinedDraft, onValueChange = { joinedDraft = it }, label = "Joined Date", modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = swimDraft, onValueChange = { swimDraft = it }, label = "Swim (Swimmer/Beginner)", modifier = Modifier.weight(1f))
                        ModernTextField(value = swimDateDraft, onValueChange = { swimDateDraft = it }, label = "Swim Test Date", modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModernTextField(value = oaStatusDraft, onValueChange = { oaStatusDraft = it }, label = "OA (Ordeal/Brotherhood)", modifier = Modifier.weight(1f))
                        ModernTextField(value = oaLodgeDraft, onValueChange = { oaLodgeDraft = it }, label = "OA Lodge (Kittatinny #5)", modifier = Modifier.weight(1f))
                    }
                    ModernTextField(value = eagleProjTitleDraft, onValueChange = { eagleProjTitleDraft = it }, label = "Eagle Service Project Title", modifier = Modifier.fillMaxWidth())
                    ExpressivePrimaryButton(
                        text = "Save BSA Member Profile",
                        icon = Icons.Default.Check,
                        onClick = {
                            saveProfile(
                                profile.copy(
                                    bsaMemberId = bsaIdDraft.trim(),
                                    unitLabel = unitDraft.trim(),
                                    patrolName = patrolDraft.trim(),
                                    dateJoinedIso = joinedDraft.trim(),
                                    swimClassification = swimDraft.trim(),
                                    swimTestDateIso = swimDateDraft.trim(),
                                    oaStatus = oaStatusDraft.trim(),
                                    oaLodgeName = oaLodgeDraft.trim(),
                                    eagleProjectTitle = eagleProjTitleDraft.trim(),
                                )
                            )
                            showProfileEdit = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("1-Tap Special Awards, Totin' Chip, Firem'n Chit, NYLT & High Adventure:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)

                val earnedAwardNames = remember(profile.awards) { profile.awards.map { it.awardName.lowercase(Locale.US) }.toSet() }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScoutbookPlusYouthEngine.COMMON_AWARD_PRESETS.forEach { (awName, awCat) ->
                        val hasIt = awName.lowercase(Locale.US) in earnedAwardNames
                        FilterChip(
                            selected = hasIt,
                            onClick = {
                                if (hasIt) {
                                    saveProfile(profile.copy(awards = profile.awards.filterNot { it.awardName.equals(awName, ignoreCase = true) }))
                                } else {
                                    val rec = YouthSpecialAwardRecord(
                                        id = UUID.randomUUID().toString(),
                                        awardName = awName,
                                        category = awCat,
                                        earnedDateIso = customAwardDate.trim().ifBlank { todayIso },
                                    )
                                    saveProfile(profile.copy(awards = listOf(rec) + profile.awards))
                                }
                            },
                            label = { Text(if (hasIt) "✓ $awName" else "+ $awName") },
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ModernTextField(value = customAwardName, onValueChange = { customAwardName = it }, label = "Custom Award / Patch", modifier = Modifier.weight(1.2f))
                    ModernTextField(value = customAwardDate, onValueChange = { customAwardDate = it }, label = "Earned Date", modifier = Modifier.weight(0.8f))
                    Button(
                        onClick = {
                            if (customAwardName.isBlank()) return@Button
                            val rec = YouthSpecialAwardRecord(
                                id = UUID.randomUUID().toString(),
                                awardName = customAwardName.trim(),
                                earnedDateIso = customAwardDate.trim().ifBlank { todayIso },
                            )
                            saveProfile(profile.copy(awards = listOf(rec) + profile.awards))
                            customAwardName = ""
                        },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // ================================================================
            // SUB-TAB 7: SCOUTBOOK PLUS CSV / REPORT IMPORTER & PDF EXPORTER
            // ================================================================
            else -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressivePrimaryButton(
                        text = if (exportingPdf) "Building PDF..." else "Export Individual History PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = {
                            if (exportingPdf) return@ExpressivePrimaryButton
                            exportingPdf = true
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    runCatching {
                                        GeistPdfExporter.exportYouthIndividualHistoryPdf(
                                            context = context,
                                            profile = profile,
                                            audit = audit,
                                        )
                                    }.getOrNull()
                                }
                                exportingPdf = false
                                if (file != null) {
                                    GeistPdfExporter.sharePdfFile(
                                        context = context,
                                        pdfFile = file,
                                        chooserTitle = "${profile.displayName} — Scoutbook Plus Individual History",
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1.3f),
                    )

                    OutlinedButton(
                        onClick = {
                            val csv = ScoutbookPlusYouthEngine.exportYouthScoutbookCsv(profile)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("${profile.displayName} Scoutbook CSV", csv))
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "${profile.displayName} Scoutbook Plus CSV")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(send, "Share Scoutbook Plus CSV").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(0.75f).height(48.dp),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Import from Scoutbook Plus CSV or Pasted Report:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { fileImportLauncher.launch("*/*") },
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick .CSV / .TXT", fontWeight = FontWeight.Bold)
                    }
                }

                ModernTextField(
                    value = pasteImportDraft,
                    onValueChange = { pasteImportDraft = it },
                    label = "Or paste lines: Star - 2025-11-12 | First Aid - 07/18/2025 | Patrol Leader 2025-09-01 to 2026-03-01 | Campout: HMSR - 5 nights - 2025-07-14",
                    singleLine = false,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (pasteImportDraft.isNotBlank()) {
                    ExpressivePrimaryButton(
                        text = "Import Pasted Scoutbook Records into ${profile.displayName}",
                        icon = Icons.Default.EmojiEvents,
                        onClick = {
                            val (merged, count) = ScoutbookPlusYouthEngine.importFromScoutbookCsvOrText(profile, pasteImportDraft)
                            saveProfile(merged)
                            pasteImportDraft = ""
                            Toast.makeText(context, "Imported $count record(s) into ${profile.displayName}'s Scoutbook!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    // ========================================================================
    // DIALOG 1: EDIT RANK EARNED (BOR) & AWARDED (COH) DATES
    // ========================================================================
    editingRankSpec?.let { spec ->
        val existing = profile.ranks.firstOrNull { it.rankId == spec.rankId }
        var statusDraft by remember(spec) { mutableStateOf(existing?.status ?: "EARNED") }
        var smcDraft by remember(spec) { mutableStateOf(existing?.smcDateIso ?: "") }
        var earnedDraft by remember(spec) { mutableStateOf(existing?.earnedDateIso ?: todayIso) }
        var awardedDraft by remember(spec) { mutableStateOf(existing?.awardedDateIso ?: "") }
        var notesDraft by remember(spec) { mutableStateOf(existing?.notes ?: "") }
        val photoKey = remember(activeScoutKey, spec.rankId) {
            KeyedPhotoMapCodec.rankPhotoKey(activeScoutKey, spec.rankId)
        }
        var photoDraft by remember(photoKey, rankPhotos[photoKey]) {
            mutableStateOf(rankPhotos[photoKey].orEmpty())
        }
        val previewBmp = rememberDecodedPhotoBitmap(photoDraft)
        val pickRankPhotoLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val encoded = encodeGalleryUriToDataUri(context, uri)
                    if (!encoded.isNullOrBlank()) {
                        withContext(Dispatchers.Main) { photoDraft = encoded }
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { editingRankSpec = null },
            title = { Text("${profile.displayName} · ${spec.emoji} ${spec.rankName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp,
                            contentDescription = "${spec.rankName} milestone photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickRankPhotoLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (previewBmp != null) "Change Photo" else "Add COH Photo")
                        }
                        if (previewBmp != null) {
                            TextButton(onClick = { photoDraft = "" }) {
                                Text("Remove")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("IN_PROGRESS" to "Working", "EARNED" to "BOR Earned", "AWARDED" to "COH Awarded", "NOT_STARTED" to "Clear").forEach { (k, lbl) ->
                            FilterChip(selected = statusDraft == k, onClick = { statusDraft = k }, label = { Text(lbl) })
                        }
                    }
                    ModernTextField(value = smcDraft, onValueChange = { smcDraft = it }, label = "Scoutmaster Conference Date (YYYY-MM-DD)", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = earnedDraft, onValueChange = { earnedDraft = it }, label = "Board of Review / Earned Date (YYYY-MM-DD)", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = awardedDraft, onValueChange = { awardedDraft = it }, label = "Court of Honor Awarded Date (YYYY-MM-DD)", modifier = Modifier.fillMaxWidth())
                    ModernTextField(value = notesDraft, onValueChange = { notesDraft = it }, label = "Board notes / Troop", modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val others = profile.ranks.filterNot { it.rankId == spec.rankId }
                    val nextRanks = if (statusDraft == "NOT_STARTED") {
                        others
                    } else {
                        others + YouthRankRecord(
                            rankId = spec.rankId,
                            status = statusDraft,
                            smcDateIso = smcDraft.trim(),
                            earnedDateIso = earnedDraft.trim(),
                            awardedDateIso = awardedDraft.trim(),
                            notes = notesDraft.trim(),
                        )
                    }
                    saveProfile(profile.copy(ranks = nextRanks))
                    val nextPhotosJson = KeyedPhotoMapCodec.setPhoto(
                        rawJson = state.settings[KeyedPhotoMapCodec.SETTINGS_KEY_RANK_PHOTOS],
                        key = photoKey,
                        dataUri = if (statusDraft == "NOT_STARTED") "" else photoDraft,
                    )
                    viewModel.saveSetting(KeyedPhotoMapCodec.SETTINGS_KEY_RANK_PHOTOS, nextPhotosJson)
                    editingRankSpec = null
                }) { Text("Save Rank") }
            },
            dismissButton = {
                TextButton(onClick = { editingRankSpec = null }) { Text("Cancel") }
            },
        )
    }

    // ========================================================================
    // DIALOG 2: EDIT MERIT BADGE COMPLETED / AWARDED DATES, COUNSELOR & 3-PART BLUE CARD PHOTO
    // ========================================================================
    editingBadge?.let { mb ->
        var statusDraft by remember(mb) { mutableStateOf(mb.status) }
        var completedDraft by remember(mb) { mutableStateOf(mb.completedDateIso) }
        var awardedDraft by remember(mb) { mutableStateOf(mb.awardedDateIso) }
        var counselorDraft by remember(mb) { mutableStateOf(mb.counselorName) }
        var notesDraft by remember(mb) { mutableStateOf(mb.notes) }
        val bcKey = remember(activeScoutKey, mb.badgeId) {
            Wave17PhotoKeys.youthBlueCardKey(activeScoutKey, mb.badgeId)
        }
        var blueCardDraft by remember(bcKey, blueCardPhotos[bcKey]) {
            mutableStateOf(blueCardPhotos[bcKey].orEmpty())
        }
        val blueCardBitmap = rememberDecodedPhotoBitmap(blueCardDraft)
        var pendingBlueCardCamUri by remember { mutableStateOf<android.net.Uri?>(null) }

        val pickBlueCardGallery = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 900)
                    if (!encoded.isNullOrBlank()) {
                        withContext(Dispatchers.Main) { blueCardDraft = encoded }
                    }
                }
            }
        }
        val snapBlueCardCamera = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicture(),
        ) { ok ->
            val targetUri = pendingBlueCardCamUri
            if (ok && targetUri != null) {
                scope.launch(Dispatchers.IO) {
                    val encoded = encodeGalleryUriToDataUri(context, targetUri, maxDimensionPx = 900)
                    if (!encoded.isNullOrBlank()) {
                        withContext(Dispatchers.Main) { blueCardDraft = encoded }
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { editingBadge = null },
            title = { Text("${mb.badgeName} (${if (mb.isEagleRequired) "Eagle" else "Elective"})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (blueCardBitmap != null) {
                        Image(
                            bitmap = blueCardBitmap,
                            contentDescription = "Signed 3-Part Blue Card",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = {
                                val temp = createCameraCaptureTempUri(context, "bluecard")
                                if (temp != null) {
                                    pendingBlueCardCamUri = temp
                                    snapBlueCardCamera.launch(temp)
                                } else {
                                    pickBlueCardGallery.launch("image/*")
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Snap Blue Card")
                        }
                        OutlinedButton(
                            onClick = { pickBlueCardGallery.launch("image/*") },
                            modifier = Modifier.weight(0.85f),
                        ) {
                            Text(if (blueCardBitmap != null) "Replace" else "Gallery")
                        }
                        if (blueCardBitmap != null) {
                            TextButton(onClick = { blueCardDraft = "" }) {
                                Text("Clear")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("IN_PROGRESS" to "Partial", "COMPLETED" to "Completed", "AWARDED" to "COH Awarded").forEach { (k, lbl) ->
                            FilterChip(selected = statusDraft == k, onClick = { statusDraft = k }, label = { Text(lbl) })
                        }
                    }
                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Calendar: Date Completed",
                        dateIso = completedDraft,
                        onDateSelected = {
                            completedDraft = it
                            if (it.isNotBlank() && statusDraft == "IN_PROGRESS") {
                                statusDraft = "COMPLETED"
                            }
                        },
                        allowClear = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = completedDraft,
                        onValueChange = { completedDraft = it },
                        label = "Or Type Exact Date Completed (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    com.geist.commandcenter.ui.components.DatePickerPill(
                        label = "Calendar: Court of Honor Awarded Date",
                        dateIso = awardedDraft,
                        onDateSelected = {
                            awardedDraft = it
                            if (it.isNotBlank()) statusDraft = "AWARDED"
                        },
                        allowClear = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = counselorDraft,
                        onValueChange = { counselorDraft = it },
                        label = "Merit Badge Counselor",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModernTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it },
                        label = "Notes / Open Partial Requirements",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanCompleted = completedDraft.trim()
                    val cleanAwarded = awardedDraft.trim()
                    val effectiveStatus = when {
                        cleanAwarded.isNotBlank() && statusDraft == "IN_PROGRESS" -> "AWARDED"
                        cleanCompleted.isNotBlank() && statusDraft == "IN_PROGRESS" -> "COMPLETED"
                        else -> statusDraft
                    }
                    val next = profile.meritBadges.map {
                        if (it.id == mb.id) {
                            it.copy(
                                status = effectiveStatus,
                                completedDateIso = cleanCompleted,
                                awardedDateIso = cleanAwarded,
                                counselorName = counselorDraft.trim(),
                                notes = notesDraft.trim(),
                            )
                        } else it
                    }
                    saveProfile(profile.copy(meritBadges = next))
                    val nextBcJson = KeyedPhotoMapCodec.setPhoto(
                        rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS],
                        key = bcKey,
                        dataUri = blueCardDraft,
                    )
                    viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS, nextBcJson)
                    editingBadge = null
                }) { Text("Save Badge & Date") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            saveProfile(profile.copy(meritBadges = profile.meritBadges.filterNot { it.id == mb.id }))
                            val nextBcJson = KeyedPhotoMapCodec.removePhoto(
                                rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS],
                                key = bcKey,
                            )
                            viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS, nextBcJson)
                            editingBadge = null
                        }
                    ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editingBadge = null }) { Text("Cancel") }
                }
            },
        )
    }
}
