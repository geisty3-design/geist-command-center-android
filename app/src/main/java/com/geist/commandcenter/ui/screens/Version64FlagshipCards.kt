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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.commute.HopInCommuteManager
import com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.DermProcedureTrayRecipe
import com.geist.commandcenter.data.DermSuturePunchExcisionTrayBuilderEngine
import com.geist.commandcenter.data.FrontierCharterRadarUnit
import com.geist.commandcenter.data.FrontierSixtyDayCharterRadarEngine
import com.geist.commandcenter.data.KidsMbcContactDirectoryEngine
import com.geist.commandcenter.data.KidsMbcContactEntry
import com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine
import com.geist.commandcenter.data.NinetyDayForecastConfig
import com.geist.commandcenter.data.NinetyDayPaycheckAndOtForecasterEngine
import com.geist.commandcenter.data.SchoolHalfDayAndClosureEngine
import com.geist.commandcenter.data.SchoolScheduleAlertEntry
import com.geist.commandcenter.data.TurnpikeVsTollFreeComparatorEngine
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold500
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private fun copyV64Clip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// 1. 90-DAY PAYCHECK & OVERTIME FORECASTER CARD
// ============================================================================

@Composable
fun NinetyDayPaycheckAndOtForecasterCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val cfg = remember(state.settings[NinetyDayPaycheckAndOtForecasterEngine.SETTINGS_KEY]) {
        NinetyDayPaycheckAndOtForecasterEngine.parseConfig(
            state.settings[NinetyDayPaycheckAndOtForecasterEngine.SETTINGS_KEY]
        )
    }
    val transfers = remember(state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]) {
        MissedPunchAndSplitShiftFixerEngine.parseTransfers(
            state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]
        )
    }
    val hourlyRate = state.settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()
        ?: state.settings["hourlyPayRate"]?.toDoubleOrNull()
        ?: NinetyDayPaycheckAndOtForecasterEngine.DEFAULT_HOURLY_RATE
    val mileageRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deductMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val anchorIso = state.settings["v55PaydayAnchorIso"].orEmpty()
    val anchorDate = remember(anchorIso) {
        runCatching { LocalDate.parse(anchorIso) }.getOrDefault(LocalDate.now())
    }

    val report = remember(anchorDate, state.shifts, transfers, cfg, hourlyRate, mileageRate, deductMiles) {
        NinetyDayPaycheckAndOtForecasterEngine.build90DayForecast(
            anchorDate = anchorDate,
            shifts = state.shifts,
            interOfficeTransfers = transfers,
            config = cfg,
            hourlyRateUsd = hourlyRate,
            mileageRateUsd = mileageRate,
            deductionMiles = deductMiles,
        )
    }

    fun saveCfg(next: NinetyDayForecastConfig) {
        viewModel.saveSetting(
            NinetyDayPaycheckAndOtForecasterEngine.SETTINGS_KEY,
            NinetyDayPaycheckAndOtForecasterEngine.encodeConfig(next),
        )
    }

    CollapsibleBentoCard(
        title = "90-Day Paycheck & Overtime Forecaster",
        subtitle = "Next 6 biweekly checks at ${CommuteMath.formatUsd(hourlyRate)}/hr (${CommuteMath.formatUsd(report.overtimeRateUsd)}/hr OT) + tax-free ${CommuteMath.formatUsd(mileageRate)}/mi",
        badgeText = "90d: ${CommuteMath.formatUsd(report.total90DayCombinedInflowUsd)}",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "90-Day Combined Inflow: ${CommuteMath.formatUsd(report.total90DayCombinedInflowUsd)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Est. Net W-2: ${CommuteMath.formatUsd(report.total90DayEstNetWageUsd)} (Gross ${CommuteMath.formatUsd(report.total90DayGrossWageUsd)}) · Tax-Free Miles: ${CommuteMath.formatUsd(report.total90DayTaxFreeMileageUsd)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Interactive What-If Steppers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("What-If Extra OT / Week (${CommuteMath.formatUsd(report.overtimeRateUsd)}/hr)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { saveCfg(cfg.copy(whatIfExtraOtHoursPerWeek = (cfg.whatIfExtraOtHoursPerWeek - 1.0).coerceAtLeast(0.0))) }) {
                    Icon(Icons.Default.Remove, contentDescription = "Less OT")
                }
                Text("${String.format(Locale.US, "%.1f", cfg.whatIfExtraOtHoursPerWeek)}h/wk", fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = { saveCfg(cfg.copy(whatIfExtraOtHoursPerWeek = (cfg.whatIfExtraOtHoursPerWeek + 1.0).coerceAtMost(20.0))) }) {
                    Icon(Icons.Default.Add, contentDescription = "More OT")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("What-If Extra Travel Floats / Check", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { saveCfg(cfg.copy(whatIfExtraFloatShiftsPerPeriod = (cfg.whatIfExtraFloatShiftsPerPeriod - 1).coerceAtLeast(0))) }) {
                    Icon(Icons.Default.Remove, contentDescription = "Fewer floats")
                }
                Text("+${cfg.whatIfExtraFloatShiftsPerPeriod} shifts", fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = { saveCfg(cfg.copy(whatIfExtraFloatShiftsPerPeriod = (cfg.whatIfExtraFloatShiftsPerPeriod + 1).coerceAtMost(10))) }) {
                    Icon(Icons.Default.Add, contentDescription = "More floats")
                }
            }
        }

        HorizontalDivider()

        report.periods.forEach { p ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Check #${p.periodIndex} · Payday ${p.payDateIso}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "${p.periodStartIso} → ${p.periodEndIso} · ${p.regularHours}h reg${if (p.overtimeHours > 0) " + ${p.overtimeHours}h OT" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            CommuteMath.formatUsd(p.totalTakeHomeInflowUsd),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Forest800,
                        )
                        Text(
                            "Miles: +${CommuteMath.formatUsd(p.taxFreeMileageUsd)}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 2. DERM SUTURE, PUNCH & EXCISION TRAY BUILDER CARD (100% ZERO PHI)
// ============================================================================

@Composable
fun DermSuturePunchExcisionTrayBuilderCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val recipes = remember(state.settings[DermSuturePunchExcisionTrayBuilderEngine.SETTINGS_KEY]) {
        DermSuturePunchExcisionTrayBuilderEngine.parseRecipes(
            state.settings[DermSuturePunchExcisionTrayBuilderEngine.SETTINGS_KEY]
        )
    }
    var selectedId by remember(recipes) { mutableStateOf(recipes.firstOrNull()?.id ?: "tray-shave-bx") }
    val activeTray = recipes.firstOrNull { it.id == selectedId } ?: recipes.first()

    var newTitle by remember { mutableStateOf("") }
    var newBlade by remember { mutableStateOf("") }
    var newSuture by remember { mutableStateOf("") }
    var newLido by remember { mutableStateOf("") }

    fun saveList(next: List<DermProcedureTrayRecipe>) {
        viewModel.saveSetting(
            DermSuturePunchExcisionTrayBuilderEngine.SETTINGS_KEY,
            DermSuturePunchExcisionTrayBuilderEngine.encodeRecipes(next),
        )
    }

    val doneCount = activeTray.checkedSet().size
    val totalStages = DermSuturePunchExcisionTrayBuilderEngine.STAGE_KEYS.size

    CollapsibleBentoCard(
        title = "Derm Suture, Punch & Excision Tray Builder",
        subtitle = "100% Zero-PHI sterile tray recipes & 5-point rooming check",
        badgeText = "$doneCount/$totalStages Staged",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            recipes.forEach { r ->
                FilterChip(
                    selected = r.id == activeTray.id,
                    onClick = { selectedId = r.id },
                    label = { Text(r.procedureTitle) },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(activeTray.procedureTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text("Blade / Punch: ${activeTray.bladeOrPunchSpec}", style = MaterialTheme.typography.bodySmall)
                Text("Sutures: ${activeTray.sutureSpec}", style = MaterialTheme.typography.bodySmall)
                Text("Anesthesia / Hemostasis: ${activeTray.anesthesiaAndHemostasis}", style = MaterialTheme.typography.bodySmall)
                if (activeTray.instrumentsAndPathJar.isNotBlank()) {
                    Text("Pack & Path Jar: ${activeTray.instrumentsAndPathJar}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        val checked = activeTray.checkedSet()
        DermSuturePunchExcisionTrayBuilderEngine.STAGE_KEYS.forEach { (key, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        saveList(DermSuturePunchExcisionTrayBuilderEngine.toggleStageCheck(recipes, activeTray.id, key))
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = key in checked,
                    onCheckedChange = {
                        saveList(DermSuturePunchExcisionTrayBuilderEngine.toggleStageCheck(recipes, activeTray.id, key))
                    },
                )
                Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }

        OutlinedButton(
            onClick = { saveList(DermSuturePunchExcisionTrayBuilderEngine.resetTrayChecks(recipes, activeTray.id)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("Reset Tray Check for Next Room", modifier = Modifier.padding(start = 6.dp))
        }

        HorizontalDivider()
        ModernTextField(value = newTitle, onValueChange = { newTitle = it }, label = "Custom Zero-PHI Procedure Tray Name", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = newBlade, onValueChange = { newBlade = it }, label = "Blade / Punch / Curette Size", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = newSuture, onValueChange = { newSuture = it }, label = "Deep & Top Suture Spec", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = newLido, onValueChange = { newLido = it }, label = "Lido / Epi & Hemostasis Note", modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                if (newTitle.isNotBlank()) {
                    val created = DermProcedureTrayRecipe(
                        id = "tray-${UUID.randomUUID()}",
                        procedureTitle = newTitle.trim(),
                        bladeOrPunchSpec = newBlade.trim().ifBlank { "#15 blade" },
                        sutureSpec = newSuture.trim().ifBlank { "4-0 Nylon" },
                        anesthesiaAndHemostasis = newLido.trim().ifBlank { "1% Lido w/ Epi" },
                        instrumentsAndPathJar = "Sterile pack + Formalin pathology jar",
                    )
                    saveList(listOf(created) + recipes)
                    selectedId = created.id
                    newTitle = ""
                    newBlade = ""
                    newSuture = ""
                    newLido = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Save Custom Zero-PHI Tray Recipe")
        }
    }
}

// ============================================================================
// 3. KIDS' MERIT BADGE COUNSELOR (MBC) DIRECTORY CARD (SYNCED WITH ALYSSA)
// ============================================================================

@Composable
fun KidsMbcContactDirectoryCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
    defaultYouthKey: String = "aubree",
) {
    val context = LocalContext.current
    val entries = remember(state.settings[KidsMbcContactDirectoryEngine.SETTINGS_KEY]) {
        KidsMbcContactDirectoryEngine.parseEntries(
            state.settings[KidsMbcContactDirectoryEngine.SETTINGS_KEY]
        )
    }

    var youthTarget by remember(defaultYouthKey) {
        mutableStateOf(if (defaultYouthKey.equals("chase", ignoreCase = true)) "Chase" else "Aubree")
    }
    var badgeName by remember { mutableStateOf("") }
    var counselorName by remember { mutableStateOf("") }
    var contactInfo by remember { mutableStateOf("") }

    fun saveList(next: List<KidsMbcContactEntry>) {
        viewModel.saveSetting(
            KidsMbcContactDirectoryEngine.SETTINGS_KEY,
            KidsMbcContactDirectoryEngine.encodeEntries(next),
        )
    }

    CollapsibleBentoCard(
        title = "Kids' Merit Badge Counselor (MBC) Directory",
        subtitle = "Aubree & Chase external badge mentors + Two-Deep YPT Parent-CC intro drafts",
        badgeText = "${entries.size} Mentors",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        entries.forEach { e ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusCapsule(text = e.youthTarget, containerColor = Forest800, contentColor = Color.White)
                            Text(e.badgeName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                        }
                        IconButton(onClick = { saveList(entries.filterNot { it.id == e.id }) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove counselor", modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        "${e.counselorName.ifBlank { "Frontier MBC" }} · ${e.blueCardStatus}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (e.email.isNotBlank() || e.phone.isNotBlank()) {
                        Text("${e.email} ${e.phone}".trim(), style = MaterialTheme.typography.labelSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val nextStatus = when (e.blueCardStatus) {
                                    "Need to Contact" -> "In Progress"
                                    "In Progress" -> "Blue Card Signed"
                                    else -> "Need to Contact"
                                }
                                saveList(entries.map { if (it.id == e.id) it.copy(blueCardStatus = nextStatus) else it })
                            },
                        ) {
                            Text("Status: ${e.blueCardStatus}")
                        }
                        OutlinedButton(
                            onClick = {
                                copyV64Clip(
                                    context,
                                    "YPT Parent-CC Intro",
                                    KidsMbcContactDirectoryEngine.buildYptParentCcIntroDraft(e),
                                )
                            },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("YPT Intro", modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Aubree", "Chase", "Both").forEach { y ->
                FilterChip(
                    selected = youthTarget == y,
                    onClick = { youthTarget = y },
                    label = { Text(y) },
                )
            }
        }
        ModernTextField(value = badgeName, onValueChange = { badgeName = it }, label = "Merit Badge Name (e.g. Citizenship in the Nation)", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = counselorName, onValueChange = { counselorName = it }, label = "Counselor Name (Troop 595 / Frontier)", modifier = Modifier.fillMaxWidth())
        ModernTextField(value = contactInfo, onValueChange = { contactInfo = it }, label = "Counselor Email or Phone", modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                if (badgeName.isNotBlank()) {
                    val created = KidsMbcContactEntry(
                        id = "mbc-${UUID.randomUUID()}",
                        youthTarget = youthTarget,
                        badgeName = badgeName.trim(),
                        isEagleRequired = true,
                        counselorName = counselorName.trim().ifBlank { "Frontier District MBC" },
                        troopOrDistrict = "Troop 595 · Frontier District",
                        email = if (contactInfo.contains("@")) contactInfo.trim() else "",
                        phone = if (!contactInfo.contains("@")) contactInfo.trim() else "",
                        blueCardStatus = "Need to Contact",
                    )
                    saveList(listOf(created) + entries)
                    badgeName = ""
                    counselorName = ""
                    contactInfo = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Add Counselor to Kids' MBC Directory")
        }
    }
}

// ============================================================================
// 4. FRONTIER DISTRICT 60-DAY CHARTER & KEY-3 EARLY-WARNING RADAR CARD
// ============================================================================

@Composable
fun FrontierSixtyDayCharterRadarCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val units = remember(state.settings[FrontierSixtyDayCharterRadarEngine.SETTINGS_KEY]) {
        FrontierSixtyDayCharterRadarEngine.parseUnits(
            state.settings[FrontierSixtyDayCharterRadarEngine.SETTINGS_KEY]
        )
    }
    val evaluated = remember(units) {
        FrontierSixtyDayCharterRadarEngine.evaluateUnits(units, LocalDate.now())
    }
    val activeRadarCount = evaluated.count { it.urgencyTier != "CLEAR" }

    var newUnitName by remember { mutableStateOf("") }
    var newExpireIso by remember { mutableStateOf("2027-02-28") }

    fun saveUnits(next: List<FrontierCharterRadarUnit>) {
        viewModel.saveSetting(
            FrontierSixtyDayCharterRadarEngine.SETTINGS_KEY,
            FrontierSixtyDayCharterRadarEngine.encodeUnits(next),
        )
    }

    CollapsibleBentoCard(
        title = "Frontier 60-Day Charter & Key-3 Early-Warning Radar",
        subtitle = "Strict Frontier District · Hawk Mountain #528 recharter & YPT countdown",
        badgeText = if (activeRadarCount > 0) "$activeRadarCount Within 60d" else "All Clear",
        badgeContainerColor = if (activeRadarCount > 0) Color(0xFFB45309) else Gold500,
        badgeContentColor = if (activeRadarCount > 0) Color.White else Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        evaluated.forEach { ev ->
            val u = ev.unit
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(u.unitName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                        StatusCapsule(
                            text = ev.urgencyBadge,
                            containerColor = if (ev.urgencyTier == "URGENT_14D") Color(0xFFB91C1C) else Forest800,
                            contentColor = Color.White,
                        )
                    }
                    Text(
                        "Charter Expires: ${u.charterExpireIso} · YPT: ${if (u.key3YptCurrent) "Current ✓" else "Needs Check"} · Renewal: ${if (u.renewalSubmitted) "Submitted ✓" else "Open"}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                saveUnits(units.map { if (it.id == u.id) it.copy(renewalSubmitted = !it.renewalSubmitted) else it })
                            },
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(if (u.renewalSubmitted) "Submitted ✓" else "Mark Submitted", modifier = Modifier.padding(start = 4.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                copyV64Clip(
                                    context,
                                    "Key-3 Charter Check-In",
                                    FrontierSixtyDayCharterRadarEngine.buildKey3CheckInDraft(ev),
                                )
                            },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Key-3 Draft", modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        ModernTextField(value = newUnitName, onValueChange = { newUnitName = it }, label = "Add Frontier District Unit (e.g. Pack 511)", modifier = Modifier.fillMaxWidth())
        DatePickerPill(label = "Charter Expiration Date", dateIso = newExpireIso, onDateSelected = { newExpireIso = it })
        Button(
            onClick = {
                if (newUnitName.isNotBlank()) {
                    val created = FrontierCharterRadarUnit(
                        id = "fc-${UUID.randomUUID()}",
                        unitName = newUnitName.trim(),
                        charterExpireIso = newExpireIso,
                    )
                    saveUnits(units + created)
                    newUnitName = ""
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Track Frontier Unit Charter Window")
        }
    }
}

// ============================================================================
// 5. PA TURNPIKE VS. TOLL-FREE BACKROUTE COMPARATOR CARD
// ============================================================================

@Composable
fun TurnpikeVsTollFreeComparatorCard(
    state: GeistUiState,
) {
    val travelClinics = remember(state.clinics) {
        state.clinics.filter { CommuteMath.isClinicReimbursable(it.id) }.sortedBy { it.oneWayMiles }
    }
    var selectedClinicId by remember(travelClinics) {
        mutableStateOf(travelClinics.firstOrNull { it.id == "king-of-prussia" }?.id ?: travelClinics.firstOrNull()?.id ?: "king-of-prussia")
    }
    var gasPriceStr by remember { mutableStateOf("3.35") }
    val selectedClinic = travelClinics.firstOrNull { it.id == selectedClinicId } ?: state.clinics.firstOrNull()
    val hourlyRate = state.settings["ccmaHourlyRateUsd"]?.toDoubleOrNull() ?: NinetyDayPaycheckAndOtForecasterEngine.DEFAULT_HOURLY_RATE
    val mileageRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deductMiles = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES

    val cmp = remember(selectedClinic, gasPriceStr, hourlyRate, mileageRate, deductMiles) {
        selectedClinic?.let {
            TurnpikeVsTollFreeComparatorEngine.compareClinic(
                clinic = it,
                gasPricePerGalUsd = gasPriceStr.toDoubleOrNull() ?: 3.35,
                kiaMpg = 31.0,
                hourlyWageUsd = hourlyRate,
                mileageRateUsd = mileageRate,
                deductionMiles = deductMiles,
            )
        }
    }

    CollapsibleBentoCard(
        title = "PA Turnpike vs. Toll-Free Backroute Comparator",
        subtitle = "E-ZPass time saved vs. $0.76/mi net commute profit out of 19508",
        badgeText = if (cmp?.recommendsTurnpike == true) "Turnpike Wins" else "Toll-Free Wins",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            travelClinics.take(14).forEach { c ->
                FilterChip(
                    selected = c.id == selectedClinicId,
                    onClick = { selectedClinicId = c.id },
                    label = { Text(c.name.substringBefore(" (")) },
                )
            }
        }

        ModernTextField(
            value = gasPriceStr,
            onValueChange = { gasPriceStr = it },
            label = "Regular Gas $/gal (2023 Kia Soul @ 31 MPG)",
            modifier = Modifier.fillMaxWidth(),
        )

        if (cmp != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(cmp.verdictHeadline, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                    HorizontalDivider()
                    Text(
                        "• PA Turnpike E-ZPass: ${cmp.turnpikeRouteSummary}\n  RT Toll: ${CommuteMath.formatUsd(cmp.ezPassRoundTripTollUsd)} · Saves ~${cmp.roundTripMinutesSavedOnTurnpike}m RT · Net Profit: ${CommuteMath.formatUsd(cmp.turnpikeNetProfitUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "• Toll-Free Backroute: ${cmp.tollFreeRouteSummary}\n  RT Toll: $0.00 · Fuel: ${CommuteMath.formatUsd(cmp.fuelCostUsd)} · Net Profit: ${CommuteMath.formatUsd(cmp.tollFreeNetProfitUsd)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

// ============================================================================
// 6. SCHOOL HALF-DAY, EARLY-DISMISSAL & SNOW/CLOSURE STRIP CARD (SYNCED)
// ============================================================================

@Composable
fun SchoolHalfDayAndClosureStripCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val todayIso = remember { LocalDate.now().toString() }
    val alerts = remember(state.settings[SchoolHalfDayAndClosureEngine.SETTINGS_KEY]) {
        SchoolHalfDayAndClosureEngine.parseAlerts(
            state.settings[SchoolHalfDayAndClosureEngine.SETTINGS_KEY]
        )
    }
    val upcoming = remember(alerts, todayIso) {
        SchoolHalfDayAndClosureEngine.upcomingWithinDays(alerts, todayIso, 21L)
    }

    var dateDraft by remember { mutableStateOf(todayIso) }
    var typeDraft by remember { mutableStateOf("Half-Day / Early Dismissal") }
    var noteDraft by remember { mutableStateOf("11:30 AM Early Dismissal") }
    var ownerDraft by remember { mutableStateOf("Alyssa") }

    fun saveAlerts(next: List<SchoolScheduleAlertEntry>) {
        viewModel.saveSetting(
            SchoolHalfDayAndClosureEngine.SETTINGS_KEY,
            SchoolHalfDayAndClosureEngine.encodeAlerts(next),
        )
    }

    CollapsibleBentoCard(
        title = "School Half-Day, Early-Dismissal & Snow Strip",
        subtitle = "19508 school schedule exceptions & pickup owner (synced with Alyssa & Kia Deck)",
        badgeText = if (upcoming.isNotEmpty()) "${upcoming.size} Upcoming" else "Normal Bell",
        badgeContainerColor = if (upcoming.isNotEmpty()) Color(0xFFB45309) else Gold500,
        badgeContentColor = if (upcoming.isNotEmpty()) Color.White else Color(0xFF14221B),
        initiallyExpanded = upcoming.isNotEmpty(),
    ) {
        alerts.take(8).forEach { a ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${a.dateIso} · ${a.alertType}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold)
                        Text("${a.dismissalOrStartNote} · Pickup: ${a.pickupOwner}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { saveAlerts(alerts.filterNot { it.id == a.id }) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete alert", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        HorizontalDivider()
        DatePickerPill(label = "School Alert Date", dateIso = dateDraft, onDateSelected = { dateDraft = it })
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Half-Day / Early Dismissal", "No School / Holiday", "2-Hour Delay / Snow").forEach { t ->
                FilterChip(
                    selected = typeDraft == t,
                    onClick = { typeDraft = t },
                    label = { Text(t) },
                )
            }
        }
        ModernTextField(value = noteDraft, onValueChange = { noteDraft = it }, label = "Bell / Dismissal Time Note", modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Alyssa", "Chad", "Mom (Donna)").forEach { o ->
                FilterChip(
                    selected = ownerDraft == o,
                    onClick = { ownerDraft = o },
                    label = { Text(o) },
                )
            }
        }
        Button(
            onClick = {
                val created = SchoolScheduleAlertEntry(
                    id = "sch-${UUID.randomUUID()}",
                    dateIso = dateDraft,
                    alertType = typeDraft,
                    dismissalOrStartNote = noteDraft.trim().ifBlank { typeDraft },
                    pickupOwner = ownerDraft,
                )
                saveAlerts(alerts + created)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Pin School Alert to Family Hub & Alyssa iPhone")
        }
    }
}

// ============================================================================
// 7. ANDROID AUTO MIRROR (PHASE 2) — ALL 51 CLINICS & INTER-OFFICE HOP BROWSER
// ============================================================================

@Composable
fun AndroidAutoClinic51AndHopMirrorCard(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val rate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
    val deduct = state.settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
    val anchorId = state.timeEntries.firstOrNull { it.isActive }?.clinicId
        ?: state.shifts.firstOrNull { it.dateIso == todayIso }?.clinicId

    val catalog = remember(state.clinics, anchorId, rate) {
        AndroidAutoClinic51AndHopBrowserEngine.buildCatalog(
            clinics = state.clinics,
            activeOrTodayClinicId = anchorId,
            ratePerMile = rate,
        )
    }

    var activeFolder by remember { mutableStateOf("hops") } // "hops" | "home" | "pa_travel" | "de_md"

    CollapsibleBentoCard(
        title = "Android Auto Mirror (Phase 2) · 51-Clinic & Hop Deck",
        subtitle = "Mirrors Tab 2 ('51 Clinics & Hops') on your 2023 Kia Soul 10.25\" screen",
        badgeText = "${state.clinics.size} Clinics Live",
        badgeContainerColor = Gold500,
        badgeContentColor = Color(0xFF14221B),
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF0A1612),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = Gold500, modifier = Modifier.size(18.dp))
                        Text(
                            "2023 Kia Soul · 51 Clinics & Hops",
                            style = MaterialTheme.typography.labelLarge,
                            color = Gold500,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    StatusCapsule(
                        text = "Phase 2 Ready",
                        containerColor = Color(0xFF183829),
                        contentColor = Color(0xFFF3CE7A),
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "hops" to "🔁 Split Hops (${catalog.interOfficeHopPresets.size})",
                        "home" to "🏠 Berks (${catalog.berksHomeRuleClinics.size})",
                        "pa_travel" to "🛣️ PA Travel (${catalog.paReimbursableClinics.size})",
                        "de_md" to "🌎 DE & MD (${catalog.deMdFloatClinics.size})",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = activeFolder == key,
                            onClick = { activeFolder = key },
                            label = { Text(label) },
                        )
                    }
                }

                when (activeFolder) {
                    "hops" -> {
                        catalog.interOfficeHopPresets.forEach { hop ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF132820),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${hop.fromClinicName.substringBefore(" (")} → ${hop.toClinicName.substringBefore(" (")}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            "${hop.transferMiles} mi · +${CommuteMath.formatUsd(hop.reimbursementUsd)} (100% @ ${CommuteMath.formatUsd(rate)}/mi)",
                                            color = Color(0xFF6EE7B7),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val existing = MissedPunchAndSplitShiftFixerEngine.parseTransfers(
                                                state.settings[MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY]
                                            )
                                            val next = MissedPunchAndSplitShiftFixerEngine.addTransfer(
                                                existing = existing,
                                                dateIso = todayIso,
                                                fromClinicId = hop.fromClinicId,
                                                toClinicId = hop.toClinicId,
                                                transferMiles = hop.transferMiles,
                                                notes = "Stamped via Kia Soul 51-Clinic Mirror",
                                            )
                                            viewModel.saveSetting(
                                                MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY,
                                                MissedPunchAndSplitShiftFixerEngine.encodeTransfers(next),
                                            )
                                            HopInCommuteManager.launchTurnByTurnMaps(
                                                context,
                                                "google.navigation:q=${Uri.encode(hop.toAddress)}",
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Text("Hop & Route", modifier = Modifier.padding(start = 4.dp))
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val list = when (activeFolder) {
                            "home" -> catalog.berksHomeRuleClinics
                            "pa_travel" -> catalog.paReimbursableClinics
                            else -> catalog.deMdFloatClinics
                        }
                        list.take(12).forEach { c ->
                            val rt = c.oneWayMiles * 2.0
                            val reimb = CommuteMath.reimbursementDollars(rt, deduct, rate, c.id)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF132820),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "[${c.state}] ${c.name}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            "${c.oneWayMiles} mi (~${c.estDriveMinutes}m) · Reimb ${CommuteMath.formatUsd(reimb)}",
                                            color = Color(0xFFD5E6DC),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val dest = c.address.ifBlank { "Dermatology Partners ${c.name}" }
                                            HopInCommuteManager.launchTurnByTurnMaps(
                                                context,
                                                "google.navigation:q=${Uri.encode(dest)}",
                                            )
                                            HopInCommuteManager.speakBriefing(
                                                context,
                                                "Routing to Dermatology Partners ${c.name}, ${c.estDriveMinutes} minutes.",
                                            )
                                        },
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Route & Speak", tint = Gold500)
                                    }
                                }
                            }
                        }
                        if (list.size > 12) {
                            Text(
                                "+ ${list.size - 12} more offices available directly in your Kia Soul '51 Clinics & Hops' car tab!",
                                color = Color(0xFFFDE68A),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
