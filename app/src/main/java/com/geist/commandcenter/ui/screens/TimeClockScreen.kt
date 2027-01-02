package com.geist.commandcenter.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.BentoCard
import com.geist.commandcenter.ui.components.CollapsibleBentoCard
import com.geist.commandcenter.R
import com.geist.commandcenter.ui.components.DatePickerPill
import com.geist.commandcenter.ui.components.ExpressiveHeroCard
import com.geist.commandcenter.ui.components.ExpressivePrimaryButton
import com.geist.commandcenter.ui.components.ExpressiveScreenHeader
import com.geist.commandcenter.ui.components.FourteenDayHoursVisualCard
import com.geist.commandcenter.ui.components.FrostedGlassPill
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.PhotographicHeroCard
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.StatusCapsule
import com.geist.commandcenter.ui.components.SwipeActionTile
import com.geist.commandcenter.ui.components.TimePickerPill
import com.geist.commandcenter.ui.components.TonalListTile
import com.geist.commandcenter.ui.components.formatFriendlyDateLabel
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeClockScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val todayIso = remember { LocalDate.now().toString() }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    fun clinicLabel(clinicId: String): String =
        if (clinicId == "admin") "Admin / Training / Other"
        else clinicMap[clinicId]?.name ?: clinicId

    val activeEntry = remember(state.timeEntries) {
        state.timeEntries.firstOrNull { it.isActive }
    }

    // Live 1-second ticker whenever clocked in
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeEntry?.id, activeEntry?.breakStartEpochMs) {
        while (activeEntry != null) {
            nowEpochMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    // Smart default clinic: Today's scheduled clinic shift -> most recent punch -> Exeter
    val todayScheduledShift = remember(state.shifts, todayIso) {
        state.shifts.firstOrNull { it.dateIso == todayIso }
    }
    val smartDefaultClinicId = remember(todayScheduledShift, state.timeEntries) {
        todayScheduledShift?.clinicId
            ?: state.timeEntries.firstOrNull()?.clinicId
            ?: "exeter"
    }

    var selectedClinicId by remember(smartDefaultClinicId) { mutableStateOf(smartDefaultClinicId) }
    var showClinicPicker by remember { mutableStateOf(false) }
    var clinicSearch by remember { mutableStateOf("") }
    var punchNotes by remember(activeEntry?.id) { mutableStateOf(activeEntry?.notes.orEmpty()) }
    var autoApplyMileageOnOut by remember { mutableStateOf(true) }

    var summaryScope by remember { mutableStateOf("week") } // week | pay14 | month | all
    var copiedReport by remember { mutableStateOf(false) }

    // Manual / Edit entry dialog state
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<TimeEntryEntity?>(null) }

    val todayDate = remember { LocalDate.now() }
    val mondayThisWeek = remember(todayDate) { TimeClockMath.mondayOfWeek(todayDate) }
    val sundayThisWeek = remember(mondayThisWeek) { mondayThisWeek.plusDays(6) }
    val pay14Start = remember(todayDate) { todayDate.minusDays(13) }
    val currentMonthPrefix = remember(todayDate) { todayDate.toString().take(7) }

    val thisWeekEntries = remember(state.timeEntries, mondayThisWeek, sundayThisWeek) {
        state.timeEntries.filter { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
            !d.isBefore(mondayThisWeek) && !d.isAfter(sundayThisWeek)
        }
    }
    val thisWeekSeconds = remember(thisWeekEntries, nowEpochMs) {
        thisWeekEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
    }
    val thisWeekHours = TimeClockMath.decimalHours(thisWeekSeconds)
    val (thisWeekReg, thisWeekOt) = TimeClockMath.splitRegularAndOvertimeHours(thisWeekHours, 40.0)

    val scopedEntries = remember(state.timeEntries, summaryScope, mondayThisWeek, sundayThisWeek, pay14Start, currentMonthPrefix) {
        when (summaryScope) {
            "week" -> thisWeekEntries
            "pay14" -> state.timeEntries.filter { e ->
                val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                !d.isBefore(pay14Start) && !d.isAfter(todayDate)
            }
            "month" -> state.timeEntries.filter { it.dateIso.startsWith(currentMonthPrefix) }
            else -> state.timeEntries
        }
    }

    val scopedSeconds = remember(scopedEntries, nowEpochMs) {
        scopedEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
    }
    val scopedTotalHours = TimeClockMath.decimalHours(scopedSeconds)

    // Group by Mon-Sun week to compute accurate Regular (<=40h/wk) vs Overtime (>40h/wk) across multi-week scopes
    val (scopedRegularHours, scopedOvertimeHours) = remember(scopedEntries, nowEpochMs) {
        val byWeek = scopedEntries.groupBy { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrDefault(todayDate)
            TimeClockMath.mondayOfWeek(d)
        }
        var regSum = 0.0
        var otSum = 0.0
        byWeek.values.forEach { weekList ->
            val wkSec = weekList.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
            val wkHrs = TimeClockMath.decimalHours(wkSec)
            val (r, o) = TimeClockMath.splitRegularAndOvertimeHours(wkHrs, 40.0)
            regSum += r
            otSum += o
        }
        (Math.round(regSum * 100.0) / 100.0) to (Math.round(otSum * 100.0) / 100.0)
    }

    val hoursByClinic = remember(scopedEntries, nowEpochMs) {
        scopedEntries
            .groupBy { it.clinicId }
            .map { (cid, list) ->
                cid to TimeClockMath.decimalHours(list.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) })
            }
            .filter { it.second > 0.0 }
            .sortedByDescending { it.second }
    }

    fun copyTimesheetToClipboard() {
        val scopeLabel = when (summaryScope) {
            "week" -> "Week of $mondayThisWeek to $sundayThisWeek"
            "pay14" -> "14-Day Pay Period ($pay14Start to $todayDate)"
            "month" -> "Month $currentMonthPrefix"
            else -> "All Logged Shifts"
        }
        val lines = mutableListOf(
            "Geist Command Center — CCMA Timesheet ($scopeLabel)",
            "------------------------------------------------------------",
        )
        scopedEntries
            .sortedWith(compareBy<TimeEntryEntity> { it.dateIso }.thenBy { it.clockInTime })
            .forEach { e ->
                val sec = TimeClockMath.netWorkedSeconds(e, nowEpochMs)
                val hrs = String.format(Locale.US, "%.2f", TimeClockMath.decimalHours(sec))
                val brk = TimeClockMath.totalBreakMinutes(e, nowEpochMs)
                val outStr = if (e.isActive) "ACTIVE" else CommuteMath.formatTime12h(e.clockOutTime)
                lines.add(
                    "${e.dateIso} | ${clinicLabel(e.clinicId)} | ${CommuteMath.formatTime12h(e.clockInTime)} - $outStr | Break: ${brk}m | Net: $hrs hrs"
                )
            }
        lines.add("------------------------------------------------------------")
        lines.add(
            String.format(
                Locale.US,
                "TOTAL (%d shifts): %.2f Net hrs | Regular: %.2f hrs | Overtime (>40h/wk): %.2f hrs",
                scopedEntries.size,
                scopedTotalHours,
                scopedRegularHours,
                scopedOvertimeHours,
            )
        )
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Geist CCMA Timesheet", lines.joinToString("\n")))
        copiedReport = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        item {
            ExpressiveScreenHeader(
                eyebrow = "Travel CCMA · Time & Payroll",
                title = "Time Clock",
            )
        }

        // Wave 8.2: "Forgot to Clock Out" 9.5-Hour Smart Guardrail & 1-Tap Backdate Fix
        item {
            ForgotClockOutGuardrailBanner(
                state = state,
                viewModel = viewModel,
                nowEpochMs = nowEpochMs,
            )
        }

        // =====================================================================
        // 1. LIVE CLOCK IN / BREAK / CLOCK OUT PHOTOGRAPHIC HERO CARD
        // =====================================================================
        item {
            PhotographicHeroCard(
                photoRes = R.drawable.photo_clinic_pavilion,
                scrimTopAlpha = 0.30f,
                scrimMidAlpha = 0.62f,
                scrimBottomAlpha = 0.91f,
            ) {
                if (activeEntry == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FrostedGlassPill(
                            text = "OFF THE CLOCK",
                            accentColor = Color.White,
                        )
                        if (todayScheduledShift != null) {
                            StatusCapsule(
                                text = "Today · ${clinicLabel(todayScheduledShift.clinicId)}",
                                containerColor = Gold500,
                                contentColor = Color(0xFF14221B),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = clinicLabel(selectedClinicId),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", thisWeekHours)} / 40.00 hrs this week",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = Gold400,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    // Selected Clinic Selector Surface
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.Black.copy(alpha = 0.42f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showClinicPicker = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "OFFICE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Gold400,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = clinicLabel(selectedClinicId),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            FrostedGlassPill(text = "Switch")
                        }
                    }

                    ModernTextField(
                        value = punchNotes,
                        onValueChange = { punchNotes = it },
                        label = "Shift Note (Mohs, Float, Training)",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = {
                            viewModel.clockIn(clinicId = selectedClinicId, notes = punchNotes)
                            punchNotes = ""
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Gold500,
                            contentColor = Color(0xFF14221B),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Clock In · ${clinicLabel(selectedClinicId)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                } else {
                    val liveNetSeconds = TimeClockMath.netWorkedSeconds(activeEntry, nowEpochMs)
                    val liveDecimal = TimeClockMath.decimalHours(liveNetSeconds)
                    val totalBreakMin = TimeClockMath.totalBreakMinutes(activeEntry, nowEpochMs)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusCapsule(
                            text = if (activeEntry.isOnBreak) "⏸ ON BREAK" else "● ON SHIFT",
                            containerColor = if (activeEntry.isOnBreak) Gold500 else Color(0xFF34D399),
                            contentColor = Color(0xFF0A1F16),
                        )
                        FrostedGlassPill(
                            text = "In ${CommuteMath.formatTime12h(activeEntry.clockInTime)}",
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = TimeClockMath.formatHhMmSs(liveNetSeconds),
                            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", liveDecimal)} hrs · ${clinicLabel(activeEntry.clinicId)} · Break ${totalBreakMin}m",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = Gold400,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    // Lunch / Break Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { viewModel.toggleBreak(activeEntry.id) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeEntry.isOnBreak) Gold500 else Color.White.copy(alpha = 0.18f),
                                contentColor = if (activeEntry.isOnBreak) Color(0xFF14221B) else Color.White,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                        ) {
                            Icon(
                                if (activeEntry.isOnBreak) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (activeEntry.isOnBreak) "End Break" else "Start Break",
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Button(
                            onClick = { viewModel.addQuickBreakMinutes(activeEntry.id, 30) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.15f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.height(46.dp),
                        ) {
                            Icon(Icons.Default.FreeBreakfast, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("+30m Lunch", fontWeight = FontWeight.SemiBold)
                        }

                        if (activeEntry.breakMinutes >= 15) {
                            Button(
                                onClick = { viewModel.addQuickBreakMinutes(activeEntry.id, -15) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    contentColor = Gold400,
                                ),
                                modifier = Modifier.height(46.dp),
                            ) {
                                Text("-15m", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    ModernTextField(
                        value = punchNotes,
                        onValueChange = { punchNotes = it },
                        label = "Shift Notes",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (activeEntry.clinicId != "admin") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { autoApplyMileageOnOut = !autoApplyMileageOnOut }
                                .padding(vertical = 2.dp),
                        ) {
                            Checkbox(
                                checked = autoApplyMileageOnOut,
                                onCheckedChange = { autoApplyMileageOnOut = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Gold500,
                                    checkmarkColor = Color(0xFF14221B),
                                    uncheckedColor = Color.White.copy(alpha = 0.7f),
                                ),
                            )
                            Text(
                                text = "Also log & apply Kia Soul round-trip mileage on Clock Out",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.clockOut(
                                entryId = activeEntry.id,
                                notesOverride = punchNotes,
                                alsoApplyClinicMileage = autoApplyMileageOnOut,
                            )
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Clock Out & Save Shift",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    if (activeEntry.clinicId != "admin") {
                        HeadingHomeEtaRow(
                            clinic = state.clinics.firstOrNull { it.id == activeEntry.clinicId },
                            savedAlyssaPhone = state.settings["alyssaPhone"].orEmpty(),
                            onSaveAlyssaPhone = { viewModel.saveSetting("alyssaPhone", it) },
                        )
                    }
                }
            }
        }

        // v5.4.0: Clock-Out Wrap-Up & Tomorrow Prep Prompt
        // v6.5.0 (Season 2 Wave 3): 60-Second Out-the-Door Morning Checklist
        item {
            OutTheDoorMorningChecklistCard(
                state = state,
                viewModel = viewModel,
            )
        }

        item {
            ClockOutWrapUpAndTomorrowPrepCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // v4.2.0: GPS Clinic Arrival Auto-Clock-In / Clock-Out Prompt + Unified Shift-Mileage Linker
        item {
            QuickLunchBreakCountdownCard(
                state = state,
                viewModel = viewModel,
            )
        }

        item {
            ShiftHydrationAndStandingRecoveryCard(
                state = state,
                viewModel = viewModel,
            )
        }

        item {
            GpsAutoClockInAndShiftMileageLinkerCard(
                state = state,
                viewModel = viewModel,
                nowEpochMs = nowEpochMs,
            )
        }

        // v5.0.0: 2026 -> 2027 Year-End Tax, Payroll & Scouting Deduction Closeout Wizard
        item {
            YearEndTaxPayrollScoutingCloseoutCard(
                state = state,
                viewModel = viewModel,
            )
        }

        // =====================================================================
        // 2. WEEKLY / PAY-PERIOD HOURS & 40-HOUR OVERTIME TRACKER (PRIMARY)
        // =====================================================================
        item {
            BentoCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hours & Overtime Summary",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "40.00 hrs/wk regular threshold (Mon–Sun)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (scopedEntries.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = Gold500,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { copyTimesheetToClipboard() },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    if (copiedReport) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = "Copy Timesheet",
                                    tint = Color(0xFF14221B),
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (copiedReport) "Copied!" else "Copy Sheet",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF14221B),
                                )
                            }
                        }
                    }
                }

                SegmentedPillRow(
                    options = listOf(
                        "week" to "This Week",
                        "pay14" to "14-Day",
                        "month" to "Month",
                        "all" to "All",
                    ),
                    selected = summaryScope,
                    onSelect = {
                        summaryScope = it
                        copiedReport = false
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TonalListTile(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "NET HOURS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", scopedTotalHours),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = TimeClockMath.formatHoursMinutes(scopedSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }

                    TonalListTile(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "REGULAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", scopedRegularHours),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "${scopedEntries.size} shift${if (scopedEntries.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    TonalListTile(
                        modifier = Modifier.weight(1f),
                        containerColor = if (scopedOvertimeHours > 0.0) {
                            Gold500.copy(alpha = 0.25f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ) {
                        Text(
                            text = "OVERTIME",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", scopedOvertimeHours),
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = ">40h/wk",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Weekly 40-hour progress bar
                val weekPct = (thisWeekHours / 40.0).coerceIn(0.0, 1.0).toFloat()
                val remainingTo40 = (40.0 - thisWeekHours).coerceAtLeast(0.0)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "This Week ($mondayThisWeek – $sundayThisWeek)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (thisWeekOt > 0.0) {
                                "${String.format(Locale.US, "%.2f", thisWeekReg)}h Reg + ${String.format(Locale.US, "%.2f", thisWeekOt)}h OT"
                            } else {
                                "${String.format(Locale.US, "%.2f", remainingTo40)}h left to 40.0h"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { weekPct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                        color = if (thisWeekOt > 0.0) Gold500 else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                    )
                }

                if (hoursByClinic.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        hoursByClinic.forEach { (cid, hrs) ->
                            StatusCapsule(
                                text = "${clinicLabel(cid)}: ${String.format(Locale.US, "%.2f", hrs)}h",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 2B. OPTIONAL CLINIC PREP, GPS & PAYCHECK TOOLS DRAWER (ZERO CLUTTER)
        // =====================================================================
        item {
            var showClockExtraTools by remember { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = { showClockExtraTools = !showClockExtraTools },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (showClockExtraTools) {
                            "Hide Clinic Prep, GPS Auto-Clock & Paycheck Tools"
                        } else {
                            "Show Clinic Prep, GPS Auto-Clock & Paycheck Tools"
                        },
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (showClockExtraTools) {
                    val pay14Sec = remember(state.timeEntries, nowEpochMs / 15_000L) {
                        state.timeEntries
                            .filter { it.dateIso >= pay14Start.toString() && it.dateIso <= todayIso }
                            .sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
                    }
                    FourteenDayHoursVisualCard(
                        entries = state.timeEntries,
                        nowEpochMs = nowEpochMs,
                        weekTotalHours = thisWeekHours,
                        biWeeklyTotalHours = TimeClockMath.decimalHours(pay14Sec),
                    )

                    GpsClinicRadarCard(
                        state = state,
                        viewModel = viewModel,
                        activeEntry = activeEntry,
                        onSelectClinicAndClockIn = { cid ->
                            selectedClinicId = cid
                            viewModel.clockIn(clinicId = cid, notes = "GPS Arrival Clock-In")
                        },
                        onPromptClockOut = {
                            if (activeEntry != null) {
                                viewModel.clockOut(
                                    entryId = activeEntry.id,
                                    notesOverride = punchNotes,
                                    alsoApplyClinicMileage = autoApplyMileageOnOut,
                                )
                            }
                        },
                    )

                    val focusClinicId = activeEntry?.clinicId ?: selectedClinicId
                    val focusClinic = clinicMap[focusClinicId]
                    val focusPlaybook = state.clinicPlaybooks.firstOrNull { it.clinicId == focusClinicId }
                    ClinicSitePlaybookAndGearCard(
                        selectedClinic = focusClinic,
                        playbook = focusPlaybook,
                        settings = state.settings,
                        viewModel = viewModel,
                    )

                    DermClinicalPocketReferenceCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    ClinicArrivalAndScrubsVaultCard(
                        state = state,
                        viewModel = viewModel,
                        defaultClinicId = focusClinicId,
                    )

                    ClinicProcedureTallyCard(
                        state = state,
                        viewModel = viewModel,
                        defaultClinicId = focusClinicId,
                    )

                    DermRoomConsumablesAndSpecimenParCard(
                        state = state,
                        viewModel = viewModel,
                        defaultClinicId = focusClinicId,
                    )

                    NextDayOfficeBedtimePlannerCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    TravelClinicLunchAndBreakSpotCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    ZeroPhiMohsAndSurgicalStageCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    DermAutoclaveSporeAndColdChainCard(
                        state = state,
                        viewModel = viewModel,
                        defaultClinicId = focusClinicId,
                    )

                    ClinicOpeningAndClosingRoomTurnCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    MissedPunchAndSplitShiftFixerCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    val (sStart, sEnd) = when (summaryScope) {
                        "week" -> mondayThisWeek.toString() to sundayThisWeek.toString()
                        "pay14" -> pay14Start.toString() to todayIso
                        "month" -> "$currentMonthPrefix-01" to "$currentMonthPrefix-31"
                        else -> null to null
                    }
                    PaycheckAndCsvExportBentoCard(
                        scopedEntries = scopedEntries,
                        scopedRegularHours = scopedRegularHours,
                        scopedOvertimeHours = scopedOvertimeHours,
                        state = state,
                        viewModel = viewModel,
                        scopeStartIso = sStart,
                        scopeEndIso = sEnd,
                    )

                    PaidLeaveAndPtoBankCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    BiweeklyPayAndMileageAuditCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    NetPayForecasterAndExpensePacketCard(
                        state = state,
                        viewModel = viewModel,
                    )

                    PaystubExpectedVsDepositedCard(
                        state = state,
                        viewModel = viewModel,
                    )
                }
            }
        }

        // =====================================================================
        // 4. TIMESHEET LOG & PAST SHIFT HOURS EDITOR (SEARCH + MILEAGE CROSS-CHECK)
        // =====================================================================
        item {
            var punchSearch by remember { mutableStateOf("") }
            val filteredPunches = remember(scopedEntries, punchSearch, clinicMap) {
                val q = punchSearch.trim().lowercase(Locale.US)
                if (q.isEmpty()) scopedEntries
                else scopedEntries.filter { e ->
                    clinicLabel(e.clinicId).lowercase(Locale.US).contains(q) ||
                        e.dateIso.lowercase(Locale.US).contains(q) ||
                        e.notes.lowercase(Locale.US).contains(q)
                }
            }

            CollapsibleBentoCard(
                title = "Check & Edit Shift Hours Log",
                subtitle = "Tap any row to edit times/break/clinic · swipe left to remove",
                icon = Icons.Default.Schedule,
                badgeText = "${filteredPunches.size} punches",
                initiallyExpanded = true,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModernTextField(
                        value = punchSearch,
                        onValueChange = { punchSearch = it },
                        label = "Search past shifts (clinic, YYYY-MM, note)",
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.weight(1f),
                    )
                    ExpressivePrimaryButton(
                        text = "+ Manual",
                        icon = Icons.Default.Add,
                        onClick = {
                            editingEntry = null
                            showEditorDialog = true
                        },
                    )
                }

                if (filteredPunches.isEmpty()) {
                    TonalListTile {
                        Text(
                            text = if (punchSearch.isBlank()) {
                                "No punches in this window yet — switch to All above to view older shifts, or tap + Manual"
                            } else {
                                "No punches matching \"$punchSearch\""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        filteredPunches.forEach { entry ->
                            val netSec = TimeClockMath.netWorkedSeconds(entry, nowEpochMs)
                            val netHrs = TimeClockMath.decimalHours(netSec)
                            val brkMin = TimeClockMath.totalBreakMinutes(entry, nowEpochMs)
                            val timeSpan = if (entry.isActive) {
                                "${CommuteMath.formatTime12h(entry.clockInTime)} – Active Now"
                            } else {
                                "${CommuteMath.formatTime12h(entry.clockInTime)} – ${CommuteMath.formatTime12h(entry.clockOutTime)}"
                            }
                            val cLabel = clinicLabel(entry.clinicId)
                            val linkedMileageShift = if (entry.clinicId != "admin") {
                                state.shifts.firstOrNull { it.dateIso == entry.dateIso && it.clinicId == entry.clinicId }
                            } else null

                            SwipeActionTile(
                                itemKey = entry.id,
                                onDelete = { viewModel.deleteTimeEntryWithUndo(entry, cLabel) },
                            ) {
                                TonalListTile(
                                    containerColor = if (entry.isActive) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    onClick = {
                                        editingEntry = entry
                                        showEditorDialog = true
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = cLabel,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                                if (entry.isActive) {
                                                    StatusCapsule(
                                                        text = if (entry.isOnBreak) "On Break" else "Active",
                                                        containerColor = Gold500,
                                                        contentColor = Color(0xFF14221B),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${formatFriendlyDateLabel(entry.dateIso)} · $timeSpan${if (brkMin > 0) " · ${brkMin}m break" else ""}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (entry.clinicId != "admin" && !entry.isActive) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    if (linkedMileageShift != null) {
                                                        StatusCapsule(
                                                            text = "Mileage Shift Linked (${linkedMileageShift.roundTripMiles} mi)",
                                                            containerColor = Color(0x2210B981),
                                                            contentColor = Color(0xFF10B981),
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .clickable { viewModel.syncTimePunchToClinicShift(entry) },
                                                        ) {
                                                            StatusCapsule(
                                                                text = "+ Sync Commute Mileage",
                                                                containerColor = Gold500.copy(alpha = 0.22f),
                                                                contentColor = MaterialTheme.colorScheme.primary,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (entry.notes.isNotBlank()) {
                                                Text(
                                                    text = entry.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            StatusCapsule(
                                                text = "${String.format(Locale.US, "%.2f", netHrs)} hrs",
                                                containerColor = Gold500,
                                                contentColor = Color(0xFF14221B),
                                            )
                                            Text(
                                                text = TimeClockMath.formatHoursMinutes(netSec),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Clinic Location Picker Dialog
    if (showClinicPicker) {
        val filtered = remember(state.clinics, clinicSearch) {
            val q = clinicSearch.trim().lowercase(Locale.US)
            state.clinics.filter { c ->
                q.isEmpty() ||
                    c.name.lowercase(Locale.US).contains(q) ||
                    c.address.lowercase(Locale.US).contains(q) ||
                    c.state.lowercase(Locale.US).contains(q)
            }
        }

        AlertDialog(
            onDismissRequest = { showClinicPicker = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Select Shift Location", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ModernTextField(
                        value = clinicSearch,
                        onValueChange = { clinicSearch = it },
                        label = "Search 51 Clinics (PA / DE / MD)",
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            TonalListTile(
                                containerColor = if (selectedClinicId == "admin") {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                onClick = {
                                    selectedClinicId = "admin"
                                    showClinicPicker = false
                                },
                            ) {
                                Text("Admin / Training / Other", fontWeight = FontWeight.Bold)
                                Text(
                                    "Remote training, meetings, or non-clinic hours",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(filtered.size) { idx ->
                            val c = filtered[idx]
                            TonalListTile(
                                containerColor = if (selectedClinicId == c.id) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                onClick = {
                                    selectedClinicId = c.id
                                    showClinicPicker = false
                                },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(c.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text(
                                        c.state,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                                if (c.address.isNotBlank()) {
                                    Text(
                                        c.address,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showClinicPicker = false }) { Text("Close") }
            },
        )
    }

    // Thumb-Friendly Modal Bottom Sheet for Manual / Edit Time Entry (Native Date & Dial Time Pickers)
    if (showEditorDialog) {
        val target = editingEntry
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var dateDraft by remember(target) { mutableStateOf(target?.dateIso ?: todayIso) }
        var clinicDraft by remember(target) { mutableStateOf(target?.clinicId ?: selectedClinicId) }
        var inDraft by remember(target) { mutableStateOf(target?.clockInTime ?: "08:00") }
        var outDraft by remember(target) { mutableStateOf(target?.clockOutTime?.ifBlank { "16:30" } ?: "16:30") }
        var breakDraft by remember(target) { mutableStateOf((target?.breakMinutes ?: 30).toString()) }
        var notesDraft by remember(target) { mutableStateOf(target?.notes.orEmpty()) }
        var showDialogClinicList by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { showEditorDialog = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (target == null) "Log Manual Hours" else "Edit Time Entry",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )

                DatePickerPill(
                    label = "Shift Date",
                    dateIso = dateDraft,
                    onDateSelected = { dateDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedButton(
                    onClick = { showDialogClinicList = !showDialogClinicList },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Location: ${clinicLabel(clinicDraft)}", fontWeight = FontWeight.Bold)
                }

                AnimatedVisibility(visible = showDialogClinicList) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = clinicDraft == "admin",
                            onClick = {
                                clinicDraft = "admin"
                                showDialogClinicList = false
                            },
                            label = { Text("Admin") },
                        )
                        state.clinics.forEach { c ->
                            FilterChip(
                                selected = clinicDraft == c.id,
                                onClick = {
                                    clinicDraft = c.id
                                    showDialogClinicList = false
                                },
                                label = { Text(c.name) },
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    TimePickerPill(
                        label = "Clock In",
                        time24 = inDraft,
                        onTimeSelected = { inDraft = it },
                        modifier = Modifier.weight(1f),
                    )
                    TimePickerPill(
                        label = "Clock Out",
                        time24 = outDraft,
                        onTimeSelected = { outDraft = it },
                        allowEmpty = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                ModernTextField(
                    value = breakDraft,
                    onValueChange = { breakDraft = it },
                    label = "Unpaid Lunch / Break (minutes)",
                    modifier = Modifier.fillMaxWidth(),
                )

                ModernTextField(
                    value = notesDraft,
                    onValueChange = { notesDraft = it },
                    label = "Notes (optional)",
                    modifier = Modifier.fillMaxWidth(),
                )

                ExpressivePrimaryButton(
                    text = "Save Hours",
                    icon = Icons.Default.Check,
                    onClick = {
                        viewModel.saveManualTimeEntry(
                            existingId = target?.id,
                            dateIso = dateDraft.trim().ifBlank { todayIso },
                            clinicId = clinicDraft,
                            clockInTime = inDraft,
                            clockOutTime = outDraft,
                            breakMinutes = breakDraft.toIntOrNull() ?: 0,
                            notes = notesDraft,
                        )
                        showEditorDialog = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
