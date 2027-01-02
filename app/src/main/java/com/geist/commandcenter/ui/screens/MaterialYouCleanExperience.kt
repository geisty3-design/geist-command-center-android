package com.geist.commandcenter.ui.screens

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geist.commandcenter.BuildConfig
import com.geist.commandcenter.R
import com.geist.commandcenter.data.CalendarPurviewFilter
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.CounselorScoutCompletionTracker
import com.geist.commandcenter.data.DreambeansPixelJournalBridge
import com.geist.commandcenter.data.FamilyProfile
import com.geist.commandcenter.data.HomePhotoBannerEngine
import com.geist.commandcenter.data.HomeScenicSlot
import com.geist.commandcenter.data.KeyedPhotoMapCodec
import com.geist.commandcenter.data.KiaComplianceConfig
import com.geist.commandcenter.data.MultiPhotoGalleryCodec
import com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine
import com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine
import com.geist.commandcenter.data.PlayStationGameEntry
import com.geist.commandcenter.data.PlayStationHubLibraryEngine
import com.geist.commandcenter.data.Ps5PosterCoverEngine
import com.geist.commandcenter.data.ScoutProgressEntity
import com.geist.commandcenter.data.SeedData
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.Wave10JsonCodec
import com.geist.commandcenter.data.Wave17PhotoKeys
import com.geist.commandcenter.ui.BookingResult
import com.geist.commandcenter.ui.GeistUiState
import com.geist.commandcenter.ui.GeistViewModel
import com.geist.commandcenter.ui.components.ModernTextField
import com.geist.commandcenter.ui.components.SegmentedPillRow
import com.geist.commandcenter.ui.components.createCameraCaptureTempUri
import com.geist.commandcenter.ui.components.encodeGalleryUriToDataUri
import com.geist.commandcenter.ui.components.rememberDecodedPhotoBitmap
import com.geist.commandcenter.ui.components.shareTextAndPhotosToPixelJournalOrDreambeans
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// ============================================================================
// v9.0.0 — CLEAN PIXEL MATERIAL YOU EVERYDAY APP EXPERIENCE
// Designed directly around Chad's feedback:
// - 100% Native Pixel Material You dynamic wallpaper colors (zero forest/gold)
// - Calm, minimal 1-screen Home with quick Time Clock, Today's real schedule,
//   Next-Day Bedtime, and clean 2x3 quick-launch tiles
// - Focused, single-purpose tabs (Home, Work, Scouting, Family, More) with
//   ZERO stacked card clutter, ZERO developer wave badges, and ZERO fake data.
// ============================================================================

data class CleanNavDestination(
    val tab: String,          // HOME | WORK | SCOUTING | FAMILY | MORE
    val subSection: String = "",
)

// ============================================================================
// 1. HOME SCREEN — ONE CALM, GLANCEABLE EVERYDAY SCREEN
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanMaterialHomeScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onNavigate: (CleanNavDestination) -> Unit,
    onOpenGoogleHub: () -> Unit,
) {
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { today.toString() }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }

    val activeEntry = remember(state.timeEntries) { state.timeEntries.firstOrNull { it.isActive } }
    val todayShift = remember(state.shifts, todayIso) {
        state.shifts.firstOrNull { it.dateIso == todayIso }
    }
    var selectedClinicId by remember(todayShift?.clinicId, state.settings["lastClockClinicId"]) {
        mutableStateOf(
            todayShift?.clinicId
                ?: state.settings["lastClockClinicId"]?.takeIf { it.isNotBlank() }
                ?: "exeter"
        )
    }
    var showClinicPicker by remember { mutableStateOf(false) }
    var showBedtimeSheet by remember { mutableStateOf(false) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeEntry?.id, activeEntry?.breakStartEpochMs) {
        while (activeEntry != null) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    // Real this-week hours & pay (0.0h / $0.00 if none — zero artificial numbers)
    val hourlyRate = state.settings["hourlyPayRate"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val weekMondayIso = remember(today) { TimeClockMath.mondayOfWeek(today).toString() }
    val weekHours = remember(state.timeEntries, weekMondayIso, nowMs) {
        val sec = state.timeEntries
            .filter { it.dateIso >= weekMondayIso }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
        TimeClockMath.decimalHours(sec)
    }
    val (regHrs, otHrs) = remember(weekHours) { TimeClockMath.splitRegularAndOvertimeHours(weekHours) }
    val weekGrossUsd = remember(regHrs, otHrs, hourlyRate) {
        (regHrs * hourlyRate) + (otHrs * hourlyRate * 1.5)
    }

    // Today's real schedule items (strictly Hawk Mountain, Frontier, and Chad-owned events)
    val todayGoogleEvents = remember(hubState.unifiedEvents, todayIso) {
        hubState.unifiedEvents.filter { ev ->
            ev.dateIso == todayIso &&
                CalendarPurviewFilter.isGoogleCalendarEventInPurview(
                    title = ev.title,
                    location = ev.location,
                    description = ev.calendarName,
                    isAddedByUser = ev.addedByUser,
                    geistSyncKey = ev.geistSyncKey,
                )
        }
    }
    val todayMbSessions = remember(state.mbSessions, todayIso) {
        state.mbSessions.filter { it.dateIso == todayIso && it.scoutName !in SeedData.UNKNOWN_SAMPLE_NAMES }
    }
    val todayCouncil = remember(state.councilEvents, todayIso) {
        state.councilEvents.filter { ev ->
            ev.dateIso == todayIso &&
                (CalendarPurviewFilter.isUserAddedCouncilEvent(ev) ||
                    CalendarPurviewFilter.mentionsHawkMountainOrFrontier(
                        title = ev.title,
                        location = ev.location,
                        description = ev.notes,
                        district = ev.district,
                        roleTag = ev.roleTag,
                    ))
        }
    }
    val todayTasks = remember(state.familyItems, todayIso) {
        state.familyItems.filter { !it.completed && it.dueDateIso == todayIso }
    }

    // Tomorrow's office & best bedtime
    val bedtimePrefs = remember(state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY], todayIso) {
        NextDayOfficeBedtimePlannerEngine.parsePrefs(
            state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY],
            todayIso,
        )
    }
    val bedtimePlan = remember(todayIso, state.clinics, state.shifts, state.mbSessions, state.councilEvents, bedtimePrefs) {
        NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            mbSessions = state.mbSessions,
            councilEvents = state.councilEvents,
            prefs = bedtimePrefs,
        )
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showHomePhotoOptions by remember { mutableStateOf(false) }

    val homeBannerMode = remember(state.settings[HomePhotoBannerEngine.SETTINGS_KEY_MODE]) {
        HomePhotoBannerEngine.normalizeMode(state.settings[HomePhotoBannerEngine.SETTINGS_KEY_MODE])
    }
    val customHomePhotoUri = state.settings[HomePhotoBannerEngine.SETTINGS_KEY_CUSTOM_PHOTO]
    val customHomeBitmap = rememberDecodedPhotoBitmap(customHomePhotoUri)
    val scenicSlot = remember(todayShift != null, activeEntry != null) {
        HomePhotoBannerEngine.resolveDayNightScene(
            hour24 = LocalTime.now().hour,
            isWorkDay = todayShift != null || activeEntry != null,
        )
    }
    val pickHomePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 960)
                if (!encoded.isNullOrBlank()) {
                    viewModel.saveSetting(HomePhotoBannerEngine.SETTINGS_KEY_CUSTOM_PHOTO, encoded)
                    viewModel.saveSetting(HomePhotoBannerEngine.SETTINGS_KEY_MODE, HomePhotoBannerEngine.MODE_CUSTOM)
                }
            }
        }
    }

    val clockContainerColor by animateColorAsState(
        targetValue = if (activeEntry != null) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "homeClockContainerColor",
    )

    PullToRefreshBox(
        isRefreshing = hubState.syncing,
        onRefresh = { viewModel.refreshAllGoogleServices(context, silent = false) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 0. Optional Subtle Scenic Day/Night or Personal Family Photo Banner
            if (homeBannerMode != HomePhotoBannerEngine.MODE_HIDDEN) {
                item {
                    val drawableRes = when (scenicSlot) {
                        HomeScenicSlot.MORNING_SUNRISE -> R.drawable.photo_hawk_mountain
                        HomeScenicSlot.DAYLIGHT_CLINIC -> R.drawable.photo_clinic_pavilion
                        HomeScenicSlot.DAYLIGHT_TRAIL -> R.drawable.photo_trail_compass
                        HomeScenicSlot.TWILIGHT_LAKE -> R.drawable.photo_campfire_lake
                    }
                    val dateBannerText = remember(today) {
                        today.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US))
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (homeBannerMode == HomePhotoBannerEngine.MODE_CUSTOM && customHomeBitmap != null) {
                                Image(
                                    bitmap = customHomeBitmap,
                                    contentDescription = "Family photo header",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = drawableRes),
                                    contentDescription = scenicSlot.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.14f),
                                            0.45f to Color.Black.copy(alpha = 0.36f),
                                            1.0f to Color.Black.copy(alpha = 0.78f),
                                        )
                                    ),
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                                    .clip(CircleShape)
                                    .clickable { showHomePhotoOptions = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Default.PhotoCamera,
                                        contentDescription = "Customize photo header",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp),
                            ) {
                                Text(
                                    text = dateBannerText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (homeBannerMode == HomePhotoBannerEngine.MODE_CUSTOM && customHomeBitmap != null) {
                                        "Birdsboro, PA · Family Home"
                                    } else {
                                        "${scenicSlot.caption} · Birdsboro, PA"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            // 1. Clean Time Clock Card with Smooth Animated State Transitions
            item {
                val clockMotionState = when {
                    activeEntry == null -> "OFF"
                    activeEntry.isOnBreak -> "BREAK"
                    else -> "ACTIVE"
                }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = clockContainerColor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AnimatedContent(
                        targetState = clockMotionState,
                        transitionSpec = {
                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                        },
                        label = "homeClockStateMotion",
                    ) { stateKey ->
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (stateKey != "OFF" && activeEntry != null) {
                                val locName = if (activeEntry.clinicId == "admin") {
                                    "Admin / Training"
                                } else {
                                    clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                                }
                                val netSec = TimeClockMath.netWorkedSeconds(activeEntry, nowMs)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = if (stateKey == "BREAK") "On Break · $locName" else "Clocked In · $locName",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = TimeClockMath.formatHhMmSs(netSec),
                                            style = MaterialTheme.typography.displaySmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    TextButton(onClick = { onNavigate(CleanNavDestination("WORK", "clock")) }) {
                                        Text("History")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = { viewModel.toggleBreak(activeEntry.id) },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(
                                            if (stateKey == "BREAK") Icons.Default.PlayArrow else Icons.Default.Pause,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (stateKey == "BREAK") "End Break" else "Break")
                                    }
                                    Button(
                                        onClick = {
                                            val eligible = CommuteMath.isClinicReimbursable(activeEntry.clinicId)
                                            viewModel.clockOut(activeEntry.id, alsoApplyClinicMileage = eligible)
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Clock Out")
                                    }
                                }
                            } else {
                                val pickedName = if (selectedClinicId == "admin") {
                                    "Admin / Training"
                                } else {
                                    clinicMap[selectedClinicId]?.name ?: "Select Office"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "Time Clock",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "This week: %.2fh · %s",
                                                weekHours,
                                                CommuteMath.formatUsd(weekGrossUsd),
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { showClinicPicker = true },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = pickedName,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Icon(
                                                Icons.Default.ChevronRight,
                                                contentDescription = "Choose office",
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        viewModel.saveSetting("lastClockClinicId", selectedClinicId)
                                        viewModel.clockIn(selectedClinicId)
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    shape = CircleShape,
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Clock In at $pickedName")
                                }
                            }
                        }
                    }
                }
            }

        // 2. Today's Schedule + Tonight's Bedtime (1 Calm Card)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(
                            onClick = { onNavigate(CleanNavDestination("FAMILY", "calendar")) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text("Calendar")
                        }
                    }

                    val hasAnyToday = todayShift != null ||
                        todayGoogleEvents.isNotEmpty() ||
                        todayMbSessions.isNotEmpty() ||
                        todayCouncil.isNotEmpty() ||
                        todayTasks.isNotEmpty()

                    if (!hasAnyToday) {
                        Text(
                            text = "Nothing scheduled for today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        if (todayShift != null) {
                            val cName = clinicMap[todayShift.clinicId]?.name ?: todayShift.clinicId
                            CleanScheduleRow(
                                time = "${CommuteMath.formatTime12h(todayShift.startTime)} – ${CommuteMath.formatTime12h(todayShift.endTime)}",
                                title = "Work · $cName",
                                subtitle = if (todayShift.leaveBy.isNotBlank()) "Leave by ${CommuteMath.formatTime12h(todayShift.leaveBy)}" else "",
                            )
                        }
                        todayMbSessions.forEach { mb ->
                            CleanScheduleRow(
                                time = CommuteMath.formatTime12h(mb.startTime),
                                title = "Merit Badge · ${mb.scoutName}",
                                subtitle = mb.format,
                            )
                        }
                        todayCouncil.forEach { ce ->
                            CleanScheduleRow(
                                time = ce.time.ifBlank { "Today" },
                                title = ce.title,
                                subtitle = ce.location,
                            )
                        }
                        todayGoogleEvents.take(5).forEach { ev ->
                            CleanScheduleRow(
                                time = if (ev.allDay) "All day" else ev.timeLabel,
                                title = ev.title,
                                subtitle = ev.location,
                            )
                        }
                        todayTasks.take(3).forEach { task ->
                            CleanScheduleRow(
                                time = "To-Do",
                                title = task.title,
                                subtitle = task.lane.replaceFirstChar { it.uppercase() },
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Best bedtime row based on tomorrow's office
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showBedtimeSheet = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.NightlightRound,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Best Bedtime Tonight: ${bedtimePlan.bedtime12h}",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = if (bedtimePlan.modeTag == "SCHEDULED_SHIFT") {
                                        "Tomorrow: ${bedtimePlan.officeName} (${bedtimePlan.shiftStart12h}) · Leave ${bedtimePlan.leaveBy12h}"
                                    } else {
                                        "Tomorrow: No clinic shift scheduled · Wake ${bedtimePlan.wakeAlarm12h}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = "Adjust bedtime",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 3. Clean 2x3 Quick Launch Grid (No clutter — tap to open any tool cleanly)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CleanQuickTile(
                        icon = Icons.Default.Schedule,
                        title = "Shifts & Pay",
                        subtitle = "\$21.96/hr · \$0.76/mi",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(CleanNavDestination("WORK", "pay")) },
                    )
                    CleanQuickTile(
                        icon = Icons.Default.Explore,
                        title = "Kids' Scoutbook",
                        subtitle = "Aubree & Chase",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(CleanNavDestination("SCOUTING", "kids")) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CleanQuickTile(
                        icon = Icons.Default.DirectionsCar,
                        title = "2023 Kia Soul",
                        subtitle = "Service & Auto GPS",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(CleanNavDestination("MORE", "kia")) },
                    )
                    CleanQuickTile(
                        icon = Icons.Default.Groups,
                        title = "Family List",
                        subtitle = "Alyssa & Home",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(CleanNavDestination("FAMILY", "list")) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CleanQuickTile(
                        icon = Icons.Default.Book,
                        title = "Journal",
                        subtitle = "Pixel & Dreambeans",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(CleanNavDestination("FAMILY", "journal")) },
                    )
                    CleanQuickTile(
                        icon = Icons.Default.SportsEsports,
                        title = "PlayStation",
                        subtitle = "CFB 27, Madden & PS5",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(CleanNavDestination("MORE", "ps5")) },
                    )
                }
            }
        }

        // Subtle prompt ONLY if no Google account is connected yet
        if (state.googleAccounts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onOpenGoogleHub() },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text("Connect Geisty3@gmail.com", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Sync Google Calendar, Drive & Gmail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null)
                    }
                }
            }
        }
    }
    }

    if (showHomePhotoOptions) {
        AlertDialog(
            onDismissRequest = { showHomePhotoOptions = false },
            title = { Text("Home Photo Header") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            showHomePhotoOptions = false
                            pickHomePhotoLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choose Photo from Gallery")
                    }
                    FilledTonalButton(
                        onClick = {
                            viewModel.saveSetting(HomePhotoBannerEngine.SETTINGS_KEY_MODE, HomePhotoBannerEngine.MODE_AUTO)
                            showHomePhotoOptions = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Automatic Day / Night Scenic Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.saveSetting(HomePhotoBannerEngine.SETTINGS_KEY_MODE, HomePhotoBannerEngine.MODE_HIDDEN)
                            showHomePhotoOptions = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Hide Photo Header")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showHomePhotoOptions = false }) { Text("Close") }
            },
        )
    }

    if (showClinicPicker) {
        CleanClinicPickerSheet(
            clinics = state.clinics,
            selectedClinicId = selectedClinicId,
            includeAdmin = true,
            onSelect = { cid ->
                selectedClinicId = cid
                viewModel.saveSetting("lastClockClinicId", cid)
                showClinicPicker = false
            },
            onDismiss = { showClinicPicker = false },
        )
    }

    if (showBedtimeSheet) {
        CleanBedtimePreviewSheet(
            state = state,
            viewModel = viewModel,
            todayIso = todayIso,
            onDismiss = { showBedtimeSheet = false },
        )
    }
}

@Composable
private fun CleanScheduleRow(
    time: String,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = time,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CleanQuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ============================================================================
// 2. WORK SCREEN — CLOCK & SHIFT HISTORY | PAY & MILEAGE | AUTO GPS
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanMaterialWorkScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialSection: String = "clock",
) {
    var section by remember(initialSection) {
        mutableStateOf(if (initialSection in listOf("clock", "pay", "gps")) initialSection else "clock")
    }
    val clinicMap = remember(state.clinics) { state.clinics.associateBy { it.id } }
    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { today.toString() }

    val activeEntry = remember(state.timeEntries) { state.timeEntries.firstOrNull { it.isActive } }
    var selectedClinicId by remember(state.settings["lastClockClinicId"]) {
        mutableStateOf(state.settings["lastClockClinicId"]?.takeIf { it.isNotBlank() } ?: "exeter")
    }
    var showClinicPicker by remember { mutableStateOf(false) }
    var editingTimeEntry by remember { mutableStateOf<TimeEntryEntity?>(null) }
    var showNewTimeEntrySheet by remember { mutableStateOf(false) }
    var showNewShiftSheet by remember { mutableStateOf(false) }
    var editingShift by remember { mutableStateOf<ShiftEntity?>(null) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeEntry?.id, activeEntry?.breakStartEpochMs) {
        while (activeEntry != null) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val hourlyRate = state.settings["hourlyPayRate"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_HOURLY_RATE_USD
    val mileRate = state.settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

    val context = LocalContext.current
    val hubState by viewModel.googleHubState.collectAsStateWithLifecycle()
    val workClockColor by animateColorAsState(
        targetValue = if (activeEntry != null) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "workClockColor",
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "clock" to "Clock & Shifts",
                    "pay" to "Pay & Mileage",
                    "gps" to "Auto GPS",
                ),
                selected = section,
                onSelect = { section = it },
            )
        }

        when (section) {
            "clock" -> {
                PullToRefreshBox(
                    isRefreshing = hubState.syncing,
                    onRefresh = { viewModel.refreshAllGoogleServices(context, silent = false) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            val clockMotionState = when {
                                activeEntry == null -> "OFF"
                                activeEntry.isOnBreak -> "BREAK"
                                else -> "ACTIVE"
                            }
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = workClockColor,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AnimatedContent(
                                    targetState = clockMotionState,
                                    transitionSpec = {
                                        fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                    },
                                    label = "workClockStateMotion",
                                ) { stateKey ->
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        if (stateKey != "OFF" && activeEntry != null) {
                                            val loc = if (activeEntry.clinicId == "admin") "Admin / Training"
                                            else clinicMap[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                                            val netSec = TimeClockMath.netWorkedSeconds(activeEntry, nowMs)
                                            Text(
                                                text = if (stateKey == "BREAK") "On Break · $loc" else "Clocked In · $loc",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                            Text(
                                                text = TimeClockMath.formatHhMmSs(netSec),
                                                style = MaterialTheme.typography.displaySmall,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                FilledTonalButton(
                                                    onClick = { viewModel.toggleBreak(activeEntry.id) },
                                                    modifier = Modifier.weight(1f).height(48.dp),
                                                ) {
                                                    Text(if (stateKey == "BREAK") "End Break" else "Start Break")
                                                }
                                                Button(
                                                    onClick = {
                                                        val eligible = CommuteMath.isClinicReimbursable(activeEntry.clinicId)
                                                        viewModel.clockOut(activeEntry.id, alsoApplyClinicMileage = eligible)
                                                    },
                                                    modifier = Modifier.weight(1f).height(48.dp),
                                                ) {
                                                    Text("Clock Out")
                                                }
                                            }
                                        } else {
                                            val loc = if (selectedClinicId == "admin") "Admin / Training"
                                            else clinicMap[selectedClinicId]?.name ?: selectedClinicId
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("Office", style = MaterialTheme.typography.titleSmall)
                                                TextButton(onClick = { showClinicPicker = true }) {
                                                    Text("$loc (Change)")
                                                }
                                            }
                                            Button(
                                                onClick = {
                                                    viewModel.saveSetting("lastClockClinicId", selectedClinicId)
                                                    viewModel.clockIn(selectedClinicId)
                                                },
                                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                                shape = CircleShape,
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                                Spacer(Modifier.width(8.dp))
                                                Text("Clock In")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Previous Shifts", style = MaterialTheme.typography.titleMedium)
                                FilledTonalButton(onClick = { showNewTimeEntrySheet = true }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Shift")
                                }
                            }
                        }

                        val shiftPhotos = KeyedPhotoMapCodec.parseMap(
                            state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHIFT_PHOTOS]
                        )
                        val pastEntries = state.timeEntries.sortedWith(
                            compareByDescending<TimeEntryEntity> { it.dateIso }.thenByDescending { it.clockInTime }
                        )
                        if (pastEntries.isEmpty()) {
                            item {
                                CleanEmptyCard("No shifts logged yet. Clock in above or tap Add Shift.")
                            }
                        } else {
                            items(pastEntries, key = { it.id }) { entry ->
                                val cName = if (entry.clinicId == "admin") "Admin / Training"
                                else clinicMap[entry.clinicId]?.name ?: entry.clinicId
                                val sec = TimeClockMath.netWorkedSeconds(entry, nowMs)
                                val hrs = TimeClockMath.decimalHours(sec)
                                val pay = hrs * hourlyRate
                                val hasPhoto = shiftPhotos.containsKey(entry.id)
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { editingTimeEntry = entry },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = "${entry.dateIso} · $cName",
                                                    style = MaterialTheme.typography.titleSmall,
                                                )
                                                if (hasPhoto) {
                                                    Icon(
                                                        Icons.Default.PhotoCamera,
                                                        contentDescription = "Photo attached",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            }
                                            val outLabel = if (entry.isActive) "Active" else CommuteMath.formatTime12h(entry.clockOutTime)
                                            Text(
                                                text = "${CommuteMath.formatTime12h(entry.clockInTime)} – $outLabel · ${entry.breakMinutes}m break",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = String.format(Locale.US, "%.2fh", hrs),
                                                    style = MaterialTheme.typography.titleSmall,
                                                )
                                                Text(
                                                    text = CommuteMath.formatUsd(pay),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Edit shift",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "pay" -> {
                val weekMondayIso = remember(today) { TimeClockMath.mondayOfWeek(today).toString() }
                val twoWeeksAgoIso = remember(today) { today.minusDays(13).toString() }

                val weekSec = state.timeEntries
                    .filter { it.dateIso >= weekMondayIso }
                    .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
                val weekHrs = TimeClockMath.decimalHours(weekSec)
                val (wReg, wOt) = TimeClockMath.splitRegularAndOvertimeHours(weekHrs)
                val weekPay = (wReg * hourlyRate) + (wOt * hourlyRate * 1.5)

                val biweekShifts = state.shifts.filter { it.dateIso >= twoWeeksAgoIso }
                val biweekReimbUsd = biweekShifts.sumOf { sh ->
                    CommuteMath.reimbursementDollars(
                        roundTripMiles = sh.roundTripMiles,
                        ratePerMile = mileRate,
                        clinicId = sh.clinicId,
                    )
                }
                val biweekReimbMi = biweekShifts.sumOf { sh ->
                    CommuteMath.reimbursableMiles(
                        roundTripMiles = sh.roundTripMiles,
                        clinicId = sh.clinicId,
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("Pay & Mileage Summary", style = MaterialTheme.typography.titleMedium)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("This Week Pay", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(CommuteMath.formatUsd(weekPay), style = MaterialTheme.typography.titleLarge)
                                            Text(String.format(Locale.US, "%.2fh @ $%.2f/hr", weekHrs, hourlyRate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("14-Day Mileage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(CommuteMath.formatUsd(biweekReimbUsd), style = MaterialTheme.typography.titleLarge)
                                            Text(String.format(Locale.US, "%.1f mi @ $%.2f/mi", biweekReimbMi, mileRate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                Text(
                                    text = "No mileage rule active for Pottstown, Douglassville, Exeter, Wyomissing & West Lawn. All other clinics reimburse at \$0.76/mi (-6.9 mi base deduction).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Scheduled & Mileage Shifts", style = MaterialTheme.typography.titleMedium)
                            FilledTonalButton(onClick = { showNewShiftSheet = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Clinic Day")
                            }
                        }
                    }

                    val sortedShifts = state.shifts.sortedByDescending { it.dateIso }
                    if (sortedShifts.isEmpty()) {
                        item {
                            CleanEmptyCard("No clinic mileage shifts added yet. Tap Add Clinic Day to schedule or log mileage.")
                        }
                    } else {
                        items(sortedShifts, key = { it.id }) { sh ->
                            val cName = clinicMap[sh.clinicId]?.name ?: sh.clinicId
                            val eligible = CommuteMath.isClinicReimbursable(sh.clinicId)
                            val reimbUsd = CommuteMath.reimbursementDollars(sh.roundTripMiles, ratePerMile = mileRate, clinicId = sh.clinicId)
                            val reimbMi = CommuteMath.reimbursableMiles(sh.roundTripMiles, clinicId = sh.clinicId)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { editingShift = sh },
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${sh.dateIso} · $cName", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${CommuteMath.formatTime12h(sh.startTime)} – ${CommuteMath.formatTime12h(sh.endTime)} · ${sh.roundTripMiles} mi RT",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (eligible) CommuteMath.formatUsd(reimbUsd) else "$0.00",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (eligible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = if (eligible) "${reimbMi} mi reimb" else "Home rule",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "gps" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        BluetoothGpsAutoMileageCard(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (showClinicPicker) {
        CleanClinicPickerSheet(
            clinics = state.clinics,
            selectedClinicId = selectedClinicId,
            includeAdmin = true,
            onSelect = { cid ->
                selectedClinicId = cid
                viewModel.saveSetting("lastClockClinicId", cid)
                showClinicPicker = false
            },
            onDismiss = { showClinicPicker = false },
        )
    }

    if (showNewTimeEntrySheet || editingTimeEntry != null) {
        val currentPhotosMap = remember(state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHIFT_PHOTOS]) {
            KeyedPhotoMapCodec.parseMap(state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHIFT_PHOTOS])
        }
        CleanTimeEntryEditorSheet(
            existing = editingTimeEntry,
            existingPhotoUri = editingTimeEntry?.id?.let { currentPhotosMap[it] }.orEmpty(),
            clinics = state.clinics,
            defaultDateIso = todayIso,
            onSave = { id, dateIso, clinicId, inTime, outTime, breakMin, notes, photoDataUri ->
                val resolvedId = id ?: java.util.UUID.randomUUID().toString()
                viewModel.saveManualTimeEntry(
                    existingId = resolvedId,
                    dateIso = dateIso,
                    clinicId = clinicId,
                    clockInTime = inTime,
                    clockOutTime = outTime,
                    breakMinutes = breakMin,
                    notes = notes,
                )
                val nextShiftPhotos = KeyedPhotoMapCodec.setPhoto(
                    rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHIFT_PHOTOS],
                    key = resolvedId,
                    dataUri = photoDataUri,
                )
                viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_SHIFT_PHOTOS, nextShiftPhotos)
                editingTimeEntry = null
                showNewTimeEntrySheet = false
            },
            onDelete = { id ->
                viewModel.deleteTimeEntry(id)
                val nextShiftPhotos = KeyedPhotoMapCodec.removePhoto(
                    rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHIFT_PHOTOS],
                    key = id,
                )
                viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_SHIFT_PHOTOS, nextShiftPhotos)
                editingTimeEntry = null
                showNewTimeEntrySheet = false
            },
            onDismiss = {
                editingTimeEntry = null
                showNewTimeEntrySheet = false
            },
        )
    }

    if (showNewShiftSheet || editingShift != null) {
        CleanShiftEditorSheet(
            existing = editingShift,
            clinics = state.clinics,
            defaultDateIso = todayIso,
            onSaveNew = { dateIso, clinic, start, end, notes ->
                viewModel.logClinicShift(
                    dateIso = dateIso,
                    clinic = clinic,
                    startTime = start,
                    endTime = end,
                    bufferMinutes = 15,
                    vehicleId = "kia-2023",
                    applyImmediately = true,
                    notes = notes,
                )
                showNewShiftSheet = false
            },
            onUpdate = { sh, dateIso, clinicId, start, end, notes ->
                viewModel.updateShift(
                    shiftId = sh.id,
                    dateIso = dateIso,
                    clinicId = clinicId,
                    startTime = start,
                    endTime = end,
                    bufferMinutes = sh.bufferMinutes,
                    vehicleId = sh.vehicleId,
                    mileageApplied = sh.mileageApplied,
                    notes = notes,
                )
                editingShift = null
            },
            onDelete = { sh ->
                viewModel.deleteShift(sh.id)
                editingShift = null
            },
            onDismiss = {
                showNewShiftSheet = false
                editingShift = null
            },
        )
    }
}

// ============================================================================
// 3. SCOUTING SCREEN — AUBREE & CHASE | COUNSELING | OA & EVENTS
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CleanMaterialScoutingScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeProfile: FamilyProfile = FamilyProfile.YOU,
    initialSection: String = "kids",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isYouthOrCoCaptain = activeProfile != FamilyProfile.YOU
    var section by remember(initialSection, isYouthOrCoCaptain) {
        mutableStateOf(
            if (initialSection in listOf("kids", "counseling", "oa")) initialSection
            else "kids"
        )
    }

    val badgeMap = remember(state.meritBadges) { state.meritBadges.associateBy { it.id } }
    val completedDates = remember(state.settings[CounselorScoutCompletionTracker.SETTINGS_KEY]) {
        CounselorScoutCompletionTracker.parseCompletedDates(
            state.settings[CounselorScoutCompletionTracker.SETTINGS_KEY]
        )
    }
    val blueCardPhotos = remember(state.settings[Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS]) {
        KeyedPhotoMapCodec.parseMap(state.settings[Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS])
    }

    var showAddScoutDialog by remember { mutableStateOf(false) }
    var editingScoutDate by remember { mutableStateOf<ScoutProgressEntity?>(null) }
    var showBookSessionDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SegmentedPillRow(
                options = if (isYouthOrCoCaptain) {
                    listOf(
                        "kids" to "Aubree & Chase",
                        "oa" to "OA & Events",
                    )
                } else {
                    listOf(
                        "kids" to "Aubree & Chase",
                        "counseling" to "Counseling",
                        "oa" to "OA & Events",
                    )
                },
                selected = section,
                onSelect = { section = it },
            )
        }

        when (section) {
            "kids" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        ScoutbookPlusYouthBinderCard(
                            state = state,
                            viewModel = viewModel,
                            defaultScoutKey = if (activeProfile == FamilyProfile.CHASE) "chase" else "aubree",
                            initiallyExpanded = true,
                        )
                    }
                }
            }

            "counseling" -> {
                val realScouts = remember(state.scoutProgress) {
                    state.scoutProgress.filter { it.scoutName !in SeedData.UNKNOWN_SAMPLE_NAMES }
                }
                val realSessions = remember(state.mbSessions) {
                    state.mbSessions
                        .filter { it.scoutName !in SeedData.UNKNOWN_SAMPLE_NAMES }
                        .sortedByDescending { it.dateIso }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Merit Badge Scouts", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showBookSessionDialog = true }) {
                                    Text("Book Session")
                                }
                                FilledTonalButton(onClick = { showAddScoutDialog = true }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Scout")
                                }
                            }
                        }
                    }

                    if (realScouts.isEmpty()) {
                        item {
                            CleanEmptyCard("No Scouts currently listed. Tap Add Scout when counseling a Merit Badge.")
                        }
                    } else {
                        items(realScouts, key = { it.id }) { sp ->
                            val badgeName = badgeMap[sp.badgeId]?.name ?: sp.badgeId
                            val compDate = completedDates[sp.id].orEmpty()
                            val hasBlueCard = blueCardPhotos.containsKey(Wave17PhotoKeys.counselorBlueCardKey(sp.id))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { editingScoutDate = sp },
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text("${sp.scoutName} · $badgeName", style = MaterialTheme.typography.titleSmall)
                                            if (hasBlueCard) {
                                                Icon(
                                                    Icons.Default.PhotoCamera,
                                                    contentDescription = "Signed Blue Card attached",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                if (sp.troop.isNotBlank()) append("${sp.troop} · ")
                                                append(sp.status)
                                                if (compDate.isNotBlank()) append(" · Completed $compDate")
                                                if (hasBlueCard) append(" · Blue Card saved")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { editingScoutDate = sp }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit completion date & Blue Card")
                                        }
                                        IconButton(onClick = { viewModel.deleteScoutProgress(sp.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (realSessions.isNotEmpty()) {
                        item {
                            Text(
                                "Counseling Sessions",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        items(realSessions, key = { it.id }) { s ->
                            val bName = badgeMap[s.badgeId]?.name ?: s.badgeId
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${s.dateIso} · ${s.scoutName}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "$bName · ${CommuteMath.formatTime12h(s.startTime)} (${s.format})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteMbSession(s.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete session")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "oa" -> {
                val oaRaw = state.settings["v90CleanKittatinnyOaJson"].orEmpty()
                val chadHonor = remember(oaRaw) { Wave10JsonCodec.getString(oaRaw, "chadHonor", "Brotherhood") }
                val aubreeHonor = remember(oaRaw) { Wave10JsonCodec.getString(oaRaw, "aubreeHonor", "Ordeal") }
                val chaseHonor = remember(oaRaw) { Wave10JsonCodec.getString(oaRaw, "chaseHonor", "Candidate") }

                fun saveOa(c: String, a: String, ch: String) {
                    viewModel.saveSetting(
                        "v90CleanKittatinnyOaJson",
                        "{\"chadHonor\":\"${Wave10JsonCodec.esc(c)}\",\"aubreeHonor\":\"${Wave10JsonCodec.esc(a)}\",\"chaseHonor\":\"${Wave10JsonCodec.esc(ch)}\"}",
                    )
                }

                val purviewEvents = remember(state.councilEvents) {
                    state.councilEvents
                        .filter { ev ->
                            CalendarPurviewFilter.isUserAddedCouncilEvent(ev) ||
                                CalendarPurviewFilter.mentionsHawkMountainOrFrontier(
                                    title = ev.title,
                                    location = ev.location,
                                    description = ev.notes,
                                    district = ev.district,
                                    roleTag = ev.roleTag,
                                )
                        }
                        .sortedBy { it.dateIso }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("Kittatinny Lodge #5 (OA)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Hawk Mountain Council #528 · Frontier District · Tap honor pill to cycle.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val honors = listOf("Candidate", "Ordeal", "Brotherhood", "Vigil")
                                CleanOaMemberRow("Chad", chadHonor) {
                                    val next = honors[(honors.indexOf(chadHonor) + 1) % honors.size]
                                    saveOa(next, aubreeHonor, chaseHonor)
                                }
                                CleanOaMemberRow("Aubree", aubreeHonor) {
                                    val next = honors[(honors.indexOf(aubreeHonor) + 1) % honors.size]
                                    saveOa(chadHonor, next, chaseHonor)
                                }
                                CleanOaMemberRow("Chase", chaseHonor) {
                                    val next = honors[(honors.indexOf(chaseHonor) + 1) % honors.size]
                                    saveOa(chadHonor, aubreeHonor, next)
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Hawk Mountain & Frontier Events", style = MaterialTheme.typography.titleMedium)
                            FilledTonalButton(onClick = { showAddEventDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Event")
                            }
                        }
                    }

                    if (purviewEvents.isEmpty()) {
                        item {
                            CleanEmptyCard("No manual Scouting events added. Synced Hawk Mountain & Frontier events show on your Calendar.")
                        }
                    } else {
                        items(purviewEvents, key = { it.id }) { ev ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${ev.dateIso} · ${ev.title}", style = MaterialTheme.typography.titleSmall)
                                        if (ev.location.isNotBlank() || ev.district.isNotBlank()) {
                                            Text(
                                                listOf(ev.district, ev.location).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteCouncilEvent(ev.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete event")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddScoutDialog) {
        var name by remember { mutableStateOf("") }
        var troop by remember { mutableStateOf("") }
        var badgeId by remember { mutableStateOf(state.meritBadges.firstOrNull()?.id ?: "first-aid") }
        var compDate by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddScoutDialog = false },
            title = { Text("Add Merit Badge Scout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = name, onValueChange = { name = it }, label = "Scout Name")
                    ModernTextField(value = troop, onValueChange = { troop = it }, label = "Troop (e.g. Troop 528)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.meritBadges.take(8).forEach { b ->
                            FilterChip(
                                selected = badgeId == b.id,
                                onClick = { badgeId = b.id },
                                label = { Text(b.name, maxLines = 1) },
                            )
                        }
                    }
                    ModernTextField(
                        value = compDate,
                        onValueChange = { compDate = it },
                        label = "Completed Date (YYYY-MM-DD, optional)",
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.addScoutProgress(
                                badgeId = badgeId,
                                scoutName = name.trim(),
                                troop = troop.trim(),
                                notes = "",
                                completedDateIso = compDate.trim(),
                            )
                            showAddScoutDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddScoutDialog = false }) { Text("Cancel") } },
        )
    }

    if (editingScoutDate != null) {
        val sp = editingScoutDate!!
        var compDate by remember(sp.id) { mutableStateOf(completedDates[sp.id].orEmpty()) }
        var status by remember(sp.id) { mutableStateOf(sp.status) }
        val bcKey = remember(sp.id) { Wave17PhotoKeys.counselorBlueCardKey(sp.id) }
        var bcDraft by remember(bcKey, blueCardPhotos[bcKey]) { mutableStateOf(blueCardPhotos[bcKey].orEmpty()) }
        val bcBmp = rememberDecodedPhotoBitmap(bcDraft)
        var pendingBcCamUri by remember { mutableStateOf<android.net.Uri?>(null) }

        val pickBcGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 900)
                    if (!encoded.isNullOrBlank()) withContext(Dispatchers.Main) { bcDraft = encoded }
                }
            }
        }
        val snapBcCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val target = pendingBcCamUri
            if (ok && target != null) {
                scope.launch(Dispatchers.IO) {
                    val encoded = encodeGalleryUriToDataUri(context, target, maxDimensionPx = 900)
                    if (!encoded.isNullOrBlank()) withContext(Dispatchers.Main) { bcDraft = encoded }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { editingScoutDate = null },
            title = { Text("${sp.scoutName} · ${badgeMap[sp.badgeId]?.name ?: sp.badgeId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (bcBmp != null) {
                        Image(
                            bitmap = bcBmp,
                            contentDescription = "Signed 3-Part Blue Card",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = {
                                val temp = createCameraCaptureTempUri(context, "bluecard")
                                if (temp != null) {
                                    pendingBcCamUri = temp
                                    snapBcCamera.launch(temp)
                                } else {
                                    pickBcGallery.launch("image/*")
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Snap Blue Card")
                        }
                        OutlinedButton(onClick = { pickBcGallery.launch("image/*") }) {
                            Text(if (bcBmp != null) "Replace" else "Gallery")
                        }
                        if (bcBmp != null) {
                            TextButton(onClick = { bcDraft = "" }) { Text("Clear") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("In Progress", "Completed").forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st) },
                            )
                        }
                    }
                    ModernTextField(
                        value = compDate,
                        onValueChange = { compDate = it },
                        label = "Completed Date (YYYY-MM-DD)",
                        placeholder = LocalDate.now().toString(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateScoutStatus(sp, status)
                        viewModel.setScoutBadgeCompletedDate(sp, compDate.trim(), markCompletedIfDated = compDate.isNotBlank())
                        val nextBcJson = KeyedPhotoMapCodec.setPhoto(
                            rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS],
                            key = bcKey,
                            dataUri = bcDraft,
                        )
                        viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS, nextBcJson)
                        editingScoutDate = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingScoutDate = null }) { Text("Cancel") } },
        )
    }

    if (showBookSessionDialog) {
        var scoutName by remember { mutableStateOf("") }
        var dateIso by remember { mutableStateOf(LocalDate.now().toString()) }
        var startTime by remember { mutableStateOf("18:30") }
        var badgeId by remember { mutableStateOf(state.meritBadges.firstOrNull()?.id ?: "first-aid") }
        var format by remember { mutableStateOf("In-Person") }
        AlertDialog(
            onDismissRequest = { showBookSessionDialog = false },
            title = { Text("Book Counseling Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = scoutName, onValueChange = { scoutName = it }, label = "Scout Name")
                    ModernTextField(value = dateIso, onValueChange = { dateIso = it }, label = "Date (YYYY-MM-DD)")
                    ModernTextField(value = startTime, onValueChange = { startTime = it }, label = "Start Time (HH:mm)")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("In-Person", "Virtual").forEach { f ->
                            FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (val res = viewModel.attemptBookMbSession(
                            dateIso = dateIso.trim(),
                            startTime = startTime.trim(),
                            endTime = "19:30",
                            scoutName = scoutName.trim(),
                            badgeId = badgeId,
                            format = format,
                            locationOrLink = "",
                            notes = "",
                        )) {
                            is BookingResult.Success -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                                showBookSessionDialog = false
                            }
                            is BookingResult.Blocked -> {
                                Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                            }
                            is BookingResult.Error -> {
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) { Text("Book") }
            },
            dismissButton = { TextButton(onClick = { showBookSessionDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAddEventDialog) {
        var title by remember { mutableStateOf("") }
        var dateIso by remember { mutableStateOf(LocalDate.now().toString()) }
        var location by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddEventDialog = false },
            title = { Text("Add Scouting Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = title, onValueChange = { title = it }, label = "Event Title")
                    ModernTextField(value = dateIso, onValueChange = { dateIso = it }, label = "Date (YYYY-MM-DD)")
                    ModernTextField(value = location, onValueChange = { location = it }, label = "Location")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.addCouncilEvent(
                                title = title.trim(),
                                dateIso = dateIso.trim(),
                                time = "19:00",
                                location = location.trim(),
                                district = "Frontier District",
                                roleTag = "Hawk Mountain",
                                notes = "",
                            )
                            showAddEventDialog = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddEventDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CleanOaMemberRow(
    name: String,
    honor: String,
    onCycleHonor: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, style = MaterialTheme.typography.titleSmall)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onCycleHonor),
        ) {
            Text(
                text = honor,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

// ============================================================================
// 4. FAMILY SCREEN — SHARED LIST | GOOGLE CALENDAR | PIXEL JOURNAL & DREAMBEANS
// ============================================================================

@Composable
fun CleanMaterialFamilyScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    activeProfile: FamilyProfile = FamilyProfile.YOU,
    initialSection: String = "list",
    onOpenGoogleHub: () -> Unit,
    onOpenFamilySync: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by remember(initialSection) {
        mutableStateOf(if (initialSection in listOf("list", "calendar", "journal")) initialSection else "list")
    }
    var laneFilter by remember(activeProfile.id) {
        mutableStateOf(
            when (activeProfile) {
                FamilyProfile.AUBREE -> "aubree"
                FamilyProfile.CHASE -> "chase"
                FamilyProfile.DONNA -> "donna"
                else -> "all"
            }
        )
    }
    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskLane by remember { mutableStateOf("alyssa") }
    var newTaskPhotoUri by remember { mutableStateOf("") }
    val newTaskPhotoBmp = rememberDecodedPhotoBitmap(newTaskPhotoUri)

    val listPhotosMap = remember(state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHARED_LIST_PHOTOS]) {
        KeyedPhotoMapCodec.parseMap(state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHARED_LIST_PHOTOS])
    }
    var attachTargetItemId by remember { mutableStateOf<String?>(null) }
    var previewListPhotoItem by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingListCamUri by remember { mutableStateOf<android.net.Uri?>(null) }

    fun saveListItemPhoto(targetId: String?, encodedUri: String) {
        if (targetId == null) {
            newTaskPhotoUri = encodedUri
        } else {
            val next = KeyedPhotoMapCodec.setPhoto(
                rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_SHARED_LIST_PHOTOS],
                key = targetId,
                dataUri = encodedUri,
            )
            viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_SHARED_LIST_PHOTOS, next)
        }
    }

    val pickListPhotoGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val targetId = attachTargetItemId
            scope.launch(Dispatchers.IO) {
                val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 800)
                if (!encoded.isNullOrBlank()) {
                    withContext(Dispatchers.Main) { saveListItemPhoto(targetId, encoded) }
                }
            }
        }
    }
    val snapListPhotoCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val camUri = pendingListCamUri
        if (ok && camUri != null) {
            val targetId = attachTargetItemId
            scope.launch(Dispatchers.IO) {
                val encoded = encodeGalleryUriToDataUri(context, camUri, maxDimensionPx = 800)
                if (!encoded.isNullOrBlank()) {
                    withContext(Dispatchers.Main) { saveListItemPhoto(targetId, encoded) }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "list" to "Shared List",
                    "calendar" to "Calendar",
                    "journal" to "Journal",
                ),
                selected = section,
                onSelect = { section = it },
            )
        }

        when (section) {
            "list" -> {
                val lanes = listOf(
                    "all" to "All",
                    "alyssa" to "Alyssa & Shared",
                    "aubree" to "Aubree",
                    "chase" to "Chase",
                    "donna" to "Mom (Donna)",
                    "danny" to "Danny",
                )
                val visibleItems = remember(state.familyItems, laneFilter) {
                    val base = if (laneFilter == "all") state.familyItems else state.familyItems.filter { it.lane == laneFilter }
                    base.sortedWith(compareBy<com.geist.commandcenter.data.FamilyItemEntity> { it.completed }.thenByDescending { it.createdAt })
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            lanes.forEach { (id, label) ->
                                FilterChip(
                                    selected = laneFilter == id,
                                    onClick = {
                                        laneFilter = id
                                        if (id != "all") newTaskLane = id
                                    },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ModernTextField(
                                        value = newTaskTitle,
                                        onValueChange = { newTaskTitle = it },
                                        label = "Add item for ${lanes.firstOrNull { it.first == newTaskLane }?.second ?: "Family"}",
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            attachTargetItemId = null
                                            val temp = createCameraCaptureTempUri(context, "shared_item")
                                            if (temp != null) {
                                                pendingListCamUri = temp
                                                snapListPhotoCamera.launch(temp)
                                            } else {
                                                pickListPhotoGallery.launch("image/*")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.PhotoCamera,
                                            contentDescription = "Snap item photo",
                                            tint = if (newTaskPhotoUri.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (newTaskTitle.isNotBlank()) {
                                                val newId = java.util.UUID.randomUUID().toString()
                                                viewModel.addFamilyItem(
                                                    lane = newTaskLane,
                                                    title = newTaskTitle.trim(),
                                                    subtag = "",
                                                    dueDateIso = "",
                                                    notes = "",
                                                    customId = newId,
                                                )
                                                if (newTaskPhotoUri.isNotBlank()) {
                                                    saveListItemPhoto(newId, newTaskPhotoUri)
                                                    newTaskPhotoUri = ""
                                                }
                                                newTaskTitle = ""
                                            }
                                        },
                                        modifier = Modifier.height(52.dp),
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Add")
                                    }
                                }
                                if (newTaskPhotoBmp != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Image(
                                            bitmap = newTaskPhotoBmp,
                                            contentDescription = "Attached item photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
                                        )
                                        Text(
                                            "Photo ready to attach",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { newTaskPhotoUri = "" }) { Text("Clear") }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Syncs with Alyssa's iPhone 15 Plus",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = onOpenFamilySync) {
                                        Icon(Icons.Default.PhoneIphone, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Family Sync")
                                    }
                                }
                            }
                        }
                    }

                    if (visibleItems.isEmpty()) {
                        item {
                            CleanEmptyCard("No items in this list yet. Add a shared item above.")
                        }
                    } else {
                        items(visibleItems, key = { it.id }) { item ->
                            val itemPhotoUri = listPhotosMap[item.id]
                            val itemPhotoBmp = rememberDecodedPhotoBitmap(itemPhotoUri)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = item.completed,
                                        onCheckedChange = { viewModel.toggleFamilyItem(item) },
                                    )
                                    if (itemPhotoBmp != null && !itemPhotoUri.isNullOrBlank()) {
                                        Image(
                                            bitmap = itemPhotoBmp,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { previewListPhotoItem = item.id to item.title },
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (item.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = buildString {
                                                append(item.lane.replaceFirstChar { it.uppercase() })
                                                if (item.dueDateIso.isNotBlank()) append(" · Due ${item.dueDateIso}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            attachTargetItemId = item.id
                                            pickListPhotoGallery.launch("image/*")
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.PhotoCamera,
                                            contentDescription = "Attach or replace photo",
                                            tint = if (itemPhotoBmp != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.deleteFamilyItem(item.id)
                                            if (itemPhotoUri != null) {
                                                saveListItemPhoto(item.id, "")
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "calendar" -> {
                UnifiedCalendarScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenGoogleHub = onOpenGoogleHub,
                )
            }

            "journal" -> {
                val todayIso = remember { LocalDate.now().toString() }
                var mode by remember { mutableStateOf("evening") } // morning | evening
                val existing = remember(state.journalEntries, todayIso, mode) {
                    state.journalEntries.firstOrNull { it.entryDateIso == todayIso && it.mode == mode }
                }
                var noteText by remember(existing?.id, mode) {
                    mutableStateOf(
                        listOfNotNull(
                            existing?.prompt1?.takeIf { it.isNotBlank() },
                            existing?.prompt2?.takeIf { it.isNotBlank() },
                        ).joinToString("\n\n")
                    )
                }

                val journalPhotosRaw = state.settings[Wave17PhotoKeys.SETTINGS_KEY_JOURNAL_PHOTOS]
                val journalPhotosMap = remember(journalPhotosRaw) {
                    MultiPhotoGalleryCodec.parseGalleryMap(journalPhotosRaw)
                }
                val activeJournalPhotoKey = remember(todayIso, mode) {
                    Wave17PhotoKeys.journalEntryKey(todayIso, mode)
                }
                val attachedJournalPhotos = journalPhotosMap[activeJournalPhotoKey].orEmpty()
                var pendingJournalCamUri by remember { mutableStateOf<android.net.Uri?>(null) }

                fun appendJournalPhoto(encoded: String) {
                    val nextJson = MultiPhotoGalleryCodec.addPhoto(
                        rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_JOURNAL_PHOTOS],
                        key = activeJournalPhotoKey,
                        dataUri = encoded,
                    )
                    viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_JOURNAL_PHOTOS, nextJson)
                }

                val pickJournalGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                    if (uri != null) {
                        scope.launch(Dispatchers.IO) {
                            val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 960)
                            if (!encoded.isNullOrBlank()) withContext(Dispatchers.Main) { appendJournalPhoto(encoded) }
                        }
                    }
                }
                val snapJournalCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
                    val camUri = pendingJournalCamUri
                    if (ok && camUri != null) {
                        scope.launch(Dispatchers.IO) {
                            val encoded = encodeGalleryUriToDataUri(context, camUri, maxDimensionPx = 960)
                            if (!encoded.isNullOrBlank()) withContext(Dispatchers.Main) { appendJournalPhoto(encoded) }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Journal & Dreambeans", style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = mode == "morning",
                                            onClick = { mode = "morning" },
                                            label = { Text("Morning") },
                                        )
                                        FilterChip(
                                            selected = mode == "evening",
                                            onClick = { mode = "evening" },
                                            label = { Text("Evening") },
                                        )
                                    }
                                }

                                ModernTextField(
                                    value = noteText,
                                    onValueChange = { noteText = it },
                                    label = "Write today's entry ($todayIso)",
                                    singleLine = false,
                                    minLines = 4,
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                // Wave 17: 1–3 Photo Memories Strip (Camera Snap + Gallery Pick)
                                if (attachedJournalPhotos.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        attachedJournalPhotos.forEachIndexed { idx, uri ->
                                            val bmp = rememberDecodedPhotoBitmap(uri)
                                            if (bmp != null) {
                                                Box(modifier = Modifier.size(96.dp)) {
                                                    Image(
                                                        bitmap = bmp,
                                                        contentDescription = "Journal memory ${idx + 1}",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(RoundedCornerShape(14.dp)),
                                                    )
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color.Black.copy(alpha = 0.65f),
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(4.dp)
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .clickable {
                                                                val nextJson = MultiPhotoGalleryCodec.removePhotoAt(
                                                                    rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_JOURNAL_PHOTOS],
                                                                    key = activeJournalPhotoKey,
                                                                    index = idx,
                                                                )
                                                                viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_JOURNAL_PHOTOS, nextJson)
                                                            },
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                Icons.Default.Close,
                                                                contentDescription = "Remove photo",
                                                                tint = Color.White,
                                                                modifier = Modifier.size(14.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (attachedJournalPhotos.size < MultiPhotoGalleryCodec.MAX_PHOTOS_PER_ENTRY) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val temp = createCameraCaptureTempUri(context, "journal")
                                                if (temp != null) {
                                                    pendingJournalCamUri = temp
                                                    snapJournalCamera.launch(temp)
                                                } else {
                                                    pickJournalGallery.launch("image/*")
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Snap Photo")
                                        }
                                        OutlinedButton(
                                            onClick = { pickJournalGallery.launch("image/*") },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Gallery (${attachedJournalPhotos.size}/3)")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.saveJournalEntry(
                                                dateIso = todayIso,
                                                mode = mode,
                                                p1 = noteText.trim(),
                                                p2 = "",
                                                p3 = "",
                                                p4 = "",
                                                p5 = "",
                                            )
                                            Toast.makeText(context, "Saved entry", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Save")
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            val (subj, body) = DreambeansPixelJournalBridge.formatAnchorForPixelJournal(
                                                dateIso = todayIso,
                                                mode = mode,
                                                p1 = noteText.trim(),
                                                p2 = "",
                                                p3 = "",
                                                p4 = "",
                                                p5 = "",
                                            )
                                            shareTextAndPhotosToPixelJournalOrDreambeans(
                                                context = context,
                                                subject = subj,
                                                body = body,
                                                photoDataUris = attachedJournalPhotos,
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Pixel / Dreambeans")
                                    }
                                }
                            }
                        }
                    }

                    val recentEntries = state.journalEntries.sortedByDescending { it.entryDateIso }
                    if (recentEntries.isNotEmpty()) {
                        item {
                            Text("Recent Entries", style = MaterialTheme.typography.titleMedium)
                        }
                        items(recentEntries.take(15), key = { it.id }) { je ->
                            val text = listOf(je.prompt1, je.prompt2, je.prompt3, je.prompt4, je.prompt5)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            val entryPhotos = journalPhotosMap[Wave17PhotoKeys.journalEntryKey(je.entryDateIso, je.mode)].orEmpty()
                            val firstThumb = rememberDecodedPhotoBitmap(entryPhotos.firstOrNull())
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (firstThumb != null) {
                                        Image(
                                            bitmap = firstThumb,
                                            contentDescription = "Journal photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            buildString {
                                                append("${je.entryDateIso} · ${je.mode.replaceFirstChar { it.uppercase() }}")
                                                if (entryPhotos.isNotEmpty()) append(" · ${entryPhotos.size} 📷")
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text.ifBlank { "Saved entry" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteJournalEntry(je.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewListPhotoItem?.let { (itemId, itemTitle) ->
        val fullUri = listPhotosMap[itemId]
        val fullBmp = rememberDecodedPhotoBitmap(fullUri)
        AlertDialog(
            onDismissRequest = { previewListPhotoItem = null },
            title = { Text(itemTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (fullBmp != null) {
                        Image(
                            bitmap = fullBmp,
                            contentDescription = itemTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { previewListPhotoItem = null }) { Text("Done") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        saveListItemPhoto(itemId, "")
                        previewListPhotoItem = null
                    }
                ) { Text("Remove Photo", color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}

// ============================================================================
// 5. MORE SCREEN — 2023 KIA SOUL | PLAYSTATION | ACCOUNT & WATCH
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanMaterialMoreScreen(
    state: GeistUiState,
    viewModel: GeistViewModel,
    initialSection: String = "kia",
    onOpenGoogleHub: () -> Unit,
    onOpenWatchSheet: () -> Unit,
    onOpenFamilySync: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
) {
    val context = LocalContext.current
    var section by remember(initialSection) {
        mutableStateOf(if (initialSection in listOf("kia", "ps5", "settings")) initialSection else "kia")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SegmentedPillRow(
                options = listOf(
                    "kia" to "2023 Kia Soul",
                    "ps5" to "PlayStation",
                    "settings" to "Account & Watch",
                ),
                selected = section,
                onSelect = { section = it },
            )
        }

        when (section) {
            "kia" -> CleanKiaGarageSection(state = state, viewModel = viewModel)
            "ps5" -> CleanPlayStationSection(state = state, viewModel = viewModel)
            "settings" -> CleanSettingsAndDevicesSection(
                state = state,
                viewModel = viewModel,
                onOpenGoogleHub = onOpenGoogleHub,
                onOpenWatchSheet = onOpenWatchSheet,
                onOpenFamilySync = onOpenFamilySync,
                onOpenUpdateDialog = onOpenUpdateDialog,
                onPurgeSample = {
                    viewModel.purgeSampleDataAndResync(context)
                    Toast.makeText(context, "Cleared any sample/demo items", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}

@Composable
private fun CleanKiaGarageSection(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedVehicleId by remember(state.settings["activeVehicleId"]) {
        mutableStateOf(state.settings["activeVehicleId"] ?: "kia-2023")
    }
    val vehicle = remember(state.vehicles, selectedVehicleId) {
        state.vehicles.firstOrNull { it.id == selectedVehicleId } ?: state.vehicles.firstOrNull()
    }
    val rawVehiclePhotos = state.settings[KeyedPhotoMapCodec.SETTINGS_KEY_VEHICLE_PHOTOS]
    val vehiclePhotos = remember(rawVehiclePhotos) { KeyedPhotoMapCodec.parseMap(rawVehiclePhotos) }
    val customVehicleBitmap = rememberDecodedPhotoBitmap(vehiclePhotos[selectedVehicleId])

    val pickVehiclePhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val targetId = selectedVehicleId
            scope.launch(Dispatchers.IO) {
                val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 960)
                if (!encoded.isNullOrBlank()) {
                    val nextJson = KeyedPhotoMapCodec.setPhoto(
                        rawJson = state.settings[KeyedPhotoMapCodec.SETTINGS_KEY_VEHICLE_PHOTOS],
                        key = targetId,
                        dataUri = encoded,
                    )
                    viewModel.saveSetting(KeyedPhotoMapCodec.SETTINGS_KEY_VEHICLE_PHOTOS, nextJson)
                }
            }
        }
    }

    val configs = remember(state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY]) {
        PaVehicleComplianceAndPaceEngine.parseConfigs(
            state.settings[PaVehicleComplianceAndPaceEngine.SETTINGS_KEY]
        )
    }
    val activeConfig = remember(configs, selectedVehicleId) {
        configs[selectedVehicleId]
            ?: if (selectedVehicleId == "kia-2023") PaVehicleComplianceAndPaceEngine.defaultConfigForKia2023()
            else KiaComplianceConfig(
                vehicleId = selectedVehicleId,
                inspectionDueYm = "",
                registrationDueYm = "",
                estimatedWeeklyMiles = 140,
            )
    }

    var showEditCompliance by remember { mutableStateOf(false) }
    var showLogService by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.vehicles.forEach { v ->
                    FilterChip(
                        selected = v.id == selectedVehicleId,
                        onClick = {
                            selectedVehicleId = v.id
                            viewModel.saveSetting("activeVehicleId", v.id)
                        },
                        label = { Text(v.name) },
                    )
                }
            }
        }

        if (vehicle != null) {
            val nextOilOdo = vehicle.lastOilOdometer + vehicle.oilIntervalMiles
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        // Clean Rounded Vehicle Photo Header (Custom Car Photo or Bundled Kia Soul)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                        ) {
                            if (customVehicleBitmap != null) {
                                Image(
                                    bitmap = customVehicleBitmap,
                                    contentDescription = vehicle.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.photo_kia_soul),
                                    contentDescription = vehicle.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.14f),
                                            1.0f to Color.Black.copy(alpha = 0.68f),
                                        )
                                    ),
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (customVehicleBitmap != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.62f),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                val cleared = KeyedPhotoMapCodec.removePhoto(
                                                    state.settings[KeyedPhotoMapCodec.SETTINGS_KEY_VEHICLE_PHOTOS],
                                                    selectedVehicleId,
                                                )
                                                viewModel.saveSetting(KeyedPhotoMapCodec.SETTINGS_KEY_VEHICLE_PHOTOS, cleared)
                                            },
                                    ) {
                                        Text(
                                            text = "Reset",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.62f),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { pickVehiclePhotoLauncher.launch("image/*") },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.PhotoCamera,
                                            contentDescription = "Set car photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = if (customVehicleBitmap != null) "Change Photo" else "Your Car Photo",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(vehicle.name, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = if (vehicle.odometer > 0) "${vehicle.odometer} mi odometer" else "Tap Edit to set current odometer",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                FilledTonalButton(onClick = { showEditCompliance = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            CleanKeyValueRow(
                                label = "Next Grease & Oil Change",
                                value = buildString {
                                    append("$nextOilOdo mi (every ${vehicle.oilIntervalMiles} mi)")
                                    if (activeConfig.nextGreaseOilDueDateIso.isNotBlank()) {
                                        append(" · Due ${activeConfig.nextGreaseOilDueDateIso}")
                                    }
                                },
                            )
                            CleanKeyValueRow(
                                label = "PA Inspection & Emissions",
                                value = activeConfig.inspectionDueYm.ifBlank { vehicle.inspectionDue.ifBlank { "Not set" } },
                            )
                            CleanKeyValueRow(
                                label = "PA Registration",
                                value = if (activeConfig.regValidFromIso.isNotBlank() || activeConfig.regExpiresIso.isNotBlank()) {
                                    "${activeConfig.regValidFromIso} to ${activeConfig.regExpiresIso}"
                                } else {
                                    activeConfig.registrationDueYm.ifBlank { "Not set" }
                                },
                            )
                            CleanKeyValueRow(
                                label = "Insurance",
                                value = if (activeConfig.insuranceCarrierCycle.isNotBlank()) {
                                    "${activeConfig.insuranceCarrierCycle} · 6-Mo ${activeConfig.insuranceEffectiveIso} to ${activeConfig.insuranceSixMonthExpiresIso}"
                                } else {
                                    "Not set"
                                },
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("2023 Kia Soul Android Auto Ready", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Appears in your Kia 10.25\" launcher for hands-free Time Clock, Google Maps clinic routing & voice briefings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            val logs = state.serviceLogs.filter { it.vehicleId == vehicle.id }.sortedByDescending { it.dateIso }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Service History", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { showLogService = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log Service")
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    CleanEmptyCard("No service entries logged yet.")
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("${log.dateIso} · ${log.serviceType}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${log.odometer} mi${if (log.notes.isNotBlank()) " · ${log.notes}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditCompliance && vehicle != null) {
        var odoText by remember(vehicle.id) { mutableStateOf(vehicle.odometer.toString()) }
        var nextOilOdoText by remember(vehicle.id) { mutableStateOf((vehicle.lastOilOdometer + vehicle.oilIntervalMiles).toString()) }
        var oilIntervalText by remember(vehicle.id) { mutableStateOf(vehicle.oilIntervalMiles.toString()) }
        var nextOilDateText by remember(vehicle.id) { mutableStateOf(activeConfig.nextGreaseOilDueDateIso) }
        var inspYm by remember(vehicle.id) { mutableStateOf(activeConfig.inspectionDueYm.ifBlank { "2027-10" }) }
        var regFrom by remember(vehicle.id) { mutableStateOf(activeConfig.regValidFromIso) }
        var regTo by remember(vehicle.id) { mutableStateOf(activeConfig.regExpiresIso) }
        var insCycle by remember(vehicle.id) { mutableStateOf(activeConfig.insuranceCarrierCycle) }
        var insFrom by remember(vehicle.id) { mutableStateOf(activeConfig.insuranceEffectiveIso) }
        var insTo by remember(vehicle.id) { mutableStateOf(activeConfig.insuranceSixMonthExpiresIso) }

        AlertDialog(
            onDismissRequest = { showEditCompliance = false },
            title = { Text("Edit ${vehicle.name}") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModernTextField(value = odoText, onValueChange = { odoText = it }, label = "Current Odometer (mi)")
                    ModernTextField(value = nextOilOdoText, onValueChange = { nextOilOdoText = it }, label = "Next Grease & Oil Due Odometer")
                    ModernTextField(value = oilIntervalText, onValueChange = { oilIntervalText = it }, label = "Oil Interval Miles")
                    ModernTextField(value = nextOilDateText, onValueChange = { nextOilDateText = it }, label = "Next Oil Due Date (YYYY-MM-DD, optional)")
                    ModernTextField(value = inspYm, onValueChange = { inspYm = it }, label = "PA Inspection & Emissions (YYYY-MM)")
                    ModernTextField(value = regFrom, onValueChange = { regFrom = it }, label = "Registration Valid From (YYYY-MM-DD)")
                    ModernTextField(value = regTo, onValueChange = { regTo = it }, label = "Registration Expires (YYYY-MM-DD)")
                    ModernTextField(value = insCycle, onValueChange = { insCycle = it }, label = "Insurance (e.g. State Farm (Monthly))")
                    ModernTextField(value = insFrom, onValueChange = { insFrom = it }, label = "6-Mo Policy Effective (YYYY-MM-DD)")
                    ModernTextField(value = insTo, onValueChange = { insTo = it }, label = "6-Mo Policy Expires (YYYY-MM-DD)")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        odoText.toIntOrNull()?.let { viewModel.updateVehicleOdometer(vehicle, it) }
                        viewModel.updateVehicleGreaseAndOilSchedule(
                            vehicle = vehicle,
                            nextGreaseOilDueOdometer = nextOilOdoText.toIntOrNull(),
                            oilIntervalMiles = oilIntervalText.toIntOrNull(),
                            inspectionDueYm = inspYm.trim(),
                        )
                        val updatedMap = configs.toMutableMap()
                        updatedMap[vehicle.id] = activeConfig.copy(
                            inspectionDueYm = inspYm.trim(),
                            registrationDueYm = regTo.trim().take(7).ifBlank { activeConfig.registrationDueYm },
                            regValidFromIso = regFrom.trim(),
                            regExpiresIso = regTo.trim(),
                            insuranceCarrierCycle = insCycle.trim(),
                            insuranceEffectiveIso = insFrom.trim(),
                            insuranceSixMonthExpiresIso = insTo.trim(),
                            nextGreaseOilDueDateIso = nextOilDateText.trim(),
                        )
                        viewModel.saveSetting(
                            PaVehicleComplianceAndPaceEngine.SETTINGS_KEY,
                            PaVehicleComplianceAndPaceEngine.encodeConfigs(updatedMap),
                        )
                        showEditCompliance = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditCompliance = false }) { Text("Cancel") } },
        )
    }

    if (showLogService && vehicle != null) {
        var sType by remember { mutableStateOf("Grease & Oil Change") }
        var sDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var sOdo by remember { mutableStateOf(vehicle.odometer.toString()) }
        var sNotes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLogService = false },
            title = { Text("Log Service") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = sType, onValueChange = { sType = it }, label = "Service Type")
                    ModernTextField(value = sDate, onValueChange = { sDate = it }, label = "Date (YYYY-MM-DD)")
                    ModernTextField(value = sOdo, onValueChange = { sOdo = it }, label = "Odometer")
                    ModernTextField(value = sNotes, onValueChange = { sNotes = it }, label = "Notes")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.logVehicleService(
                            vehicle = vehicle,
                            serviceType = sType.trim().ifBlank { "Service" },
                            dateIso = sDate.trim(),
                            odometer = sOdo.toIntOrNull() ?: vehicle.odometer,
                            notes = sNotes.trim(),
                        )
                        showLogService = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showLogService = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CleanPlayStationSection(
    state: GeistUiState,
    viewModel: GeistViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rawLib = state.settings[PlayStationHubLibraryEngine.SETTINGS_KEY]
    val games = remember(rawLib) { PlayStationHubLibraryEngine.parseLibrary(rawLib) }
    val rawCovers = state.settings[KeyedPhotoMapCodec.SETTINGS_KEY_PS5_COVERS]
    val customCovers = remember(rawCovers) { KeyedPhotoMapCodec.parseMap(rawCovers) }
    val isPosterGrid = Ps5PosterCoverEngine.isGridMode(state.settings[Ps5PosterCoverEngine.SETTINGS_KEY_VIEW_MODE])

    var filter by remember { mutableStateOf("ALL") } // ALL | PLAYING | COMPLETED
    var editingGame by remember { mutableStateOf<PlayStationGameEntry?>(null) }
    var showAddGame by remember { mutableStateOf(false) }
    var editingDynasty by remember { mutableStateOf<com.geist.commandcenter.data.DowntimeGameEntity?>(null) }

    fun saveGames(next: List<PlayStationGameEntry>) {
        viewModel.saveSetting(
            PlayStationHubLibraryEngine.SETTINGS_KEY,
            PlayStationHubLibraryEngine.encodeLibrary(next),
        )
    }

    val filteredGames = remember(games, filter) {
        when (filter) {
            "PLAYING" -> games.filter { it.playStatus == "Now Playing" || it.playStatus == "In Rotation" }
            "COMPLETED" -> games.filter { it.playStatus.contains("Completed") || it.platinumEarned || it.playStatus.contains("Platinum") }
            else -> games
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // CFB 27 & Madden 27 quick Dynasty/Franchise card
        if (state.downtimeGames.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("CFB 27 & Madden 27", style = MaterialTheme.typography.titleMedium)
                        state.downtimeGames.forEach { dg ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { editingDynasty = dg },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${dg.title} · ${dg.teamName}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${dg.seasonLabel} · Record ${dg.record}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(selected = filter == "ALL", onClick = { filter = "ALL" }, label = { Text("All (${games.size})") })
                    FilterChip(selected = filter == "PLAYING", onClick = { filter = "PLAYING" }, label = { Text("Playing") })
                    FilterChip(selected = filter == "COMPLETED", onClick = { filter = "COMPLETED" }, label = { Text("Done") })
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = {
                            viewModel.saveSetting(
                                Ps5PosterCoverEngine.SETTINGS_KEY_VIEW_MODE,
                                if (isPosterGrid) "LIST" else "GRID",
                            )
                        }
                    ) {
                        Icon(
                            imageVector = if (isPosterGrid) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = if (isPosterGrid) "Switch to list view" else "Switch to poster grid",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    FilledTonalButton(onClick = { showAddGame = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        val psPhotoModeMap = MultiPhotoGalleryCodec.parseGalleryMap(
            state.settings[Wave17PhotoKeys.SETTINGS_KEY_PS5_PHOTO_MODE]
        )

        if (isPosterGrid) {
            // Wave 16–17: Clean 2-Column Visual Cover-Art Poster Grid
            val pairs = filteredGames.chunked(2)
            items(pairs, key = { row -> row.joinToString("-") { it.id } }) { rowGames ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowGames.forEach { game ->
                        CleanPs5PosterTile(
                            game = game,
                            customCoverUri = customCovers[game.id] ?: psPhotoModeMap[game.id]?.firstOrNull(),
                            photoModeCount = psPhotoModeMap[game.id]?.size ?: 0,
                            modifier = Modifier.weight(1f),
                            onOpenDetail = { editingGame = game },
                            onCycleStatus = {
                                val nextSt = PlayStationHubLibraryEngine.nextStatus(game.playStatus)
                                saveGames(games.map { if (it.id == game.id) it.copy(playStatus = nextSt) else it })
                            },
                        )
                    }
                    if (rowGames.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(filteredGames, key = { it.id }) { game ->
                val shotsCount = psPhotoModeMap[game.id]?.size ?: 0
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { editingGame = game },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = buildString {
                                    append(game.title)
                                    if (game.platinumEarned) append(" 🏆")
                                    if (shotsCount > 0) append(" · $shotsCount 📷")
                                },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            if (game.currentObjectiveNote.isNotBlank() || game.modeOrStatBadge.isNotBlank()) {
                                Text(
                                    text = game.currentObjectiveNote.ifBlank { game.modeOrStatBadge },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (game.playStatus == "Now Playing") {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val nextSt = PlayStationHubLibraryEngine.nextStatus(game.playStatus)
                                    saveGames(games.map { if (it.id == game.id) it.copy(playStatus = nextSt) else it })
                                },
                        ) {
                            Text(
                                text = game.playStatus,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (game.playStatus == "Now Playing") {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (editingDynasty != null) {
        val dg = editingDynasty!!
        var team by remember(dg.id) { mutableStateOf(dg.teamName) }
        var season by remember(dg.id) { mutableStateOf(dg.seasonLabel) }
        var rec by remember(dg.id) { mutableStateOf(dg.record) }
        var notes by remember(dg.id) { mutableStateOf(dg.notes) }
        AlertDialog(
            onDismissRequest = { editingDynasty = null },
            title = { Text("Edit ${dg.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = team, onValueChange = { team = it }, label = "Team")
                    ModernTextField(value = season, onValueChange = { season = it }, label = "Season / Week")
                    ModernTextField(value = rec, onValueChange = { rec = it }, label = "Record (e.g. 8-1)")
                    ModernTextField(value = notes, onValueChange = { notes = it }, label = "Notes", singleLine = false, minLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateDowntimeGame(
                            dg.copy(
                                teamName = team.trim(),
                                seasonLabel = season.trim(),
                                record = rec.trim(),
                                notes = notes.trim(),
                            )
                        )
                        editingDynasty = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingDynasty = null }) { Text("Cancel") } },
        )
    }

    if (editingGame != null) {
        val g = editingGame!!
        val existingShots = remember(g.id, state.settings[Wave17PhotoKeys.SETTINGS_KEY_PS5_PHOTO_MODE]) {
            MultiPhotoGalleryCodec.photosForKey(state.settings[Wave17PhotoKeys.SETTINGS_KEY_PS5_PHOTO_MODE], g.id)
        }
        var status by remember(g.id) { mutableStateOf(g.playStatus) }
        var note by remember(g.id) { mutableStateOf(g.currentObjectiveNote) }
        var plat by remember(g.id) { mutableStateOf(g.platinumEarned) }
        var coverDraft by remember(g.id, customCovers[g.id]) { mutableStateOf(customCovers[g.id].orEmpty()) }
        var photoModeShotsDraft by remember(g.id, existingShots) { mutableStateOf(existingShots) }
        val coverBmp = rememberDecodedPhotoBitmap(coverDraft)

        val pickCoverLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val encoded = encodeGalleryUriToDataUri(context, uri)
                    if (!encoded.isNullOrBlank()) {
                        withContext(Dispatchers.Main) { coverDraft = encoded }
                    }
                }
            }
        }
        val pickPhotoModeLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent(),
        ) { uri ->
            if (uri != null) {
                scope.launch(Dispatchers.IO) {
                    val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 960)
                    if (!encoded.isNullOrBlank()) {
                        withContext(Dispatchers.Main) {
                            photoModeShotsDraft = (photoModeShotsDraft + encoded).distinct().takeLast(3)
                        }
                    }
                }
            }
        }
        AlertDialog(
            onDismissRequest = { editingGame = null },
            title = { Text(g.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (coverBmp != null) {
                        Image(
                            bitmap = coverBmp,
                            contentDescription = "${g.title} cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(124.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickCoverLauncher.launch("image/*") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (coverBmp != null) "Change Cover" else "Custom Cover")
                        }
                        if (coverBmp != null) {
                            TextButton(onClick = { coverDraft = "" }) { Text("Reset") }
                        }
                    }

                    // Wave 17: Favorite PS5 Photo-Mode Screenshots (1–3 shots)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "PS5 Photo-Mode Shots (${photoModeShotsDraft.size}/3)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (photoModeShotsDraft.size < 3) {
                            TextButton(onClick = { pickPhotoModeLauncher.launch("image/*") }) {
                                Text("+ Add Screenshot")
                            }
                        }
                    }
                    if (photoModeShotsDraft.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            photoModeShotsDraft.forEachIndexed { idx, shotUri ->
                                val shotBmp = rememberDecodedPhotoBitmap(shotUri)
                                if (shotBmp != null) {
                                    Box(modifier = Modifier.width(126.dp).height(76.dp)) {
                                        Image(
                                            bitmap = shotBmp,
                                            contentDescription = "PS5 Photo Mode ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(12.dp)),
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.65f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    photoModeShotsDraft = photoModeShotsDraft.filterIndexed { i, _ -> i != idx }
                                                },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Remove screenshot",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PlayStationHubLibraryEngine.STATUS_CYCLE.forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    ModernTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Notes / Current Goal",
                        singleLine = false,
                        minLines = 2,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Platinum Trophy Earned")
                        Switch(checked = plat, onCheckedChange = { plat = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        saveGames(
                            games.map {
                                if (it.id == g.id) it.copy(playStatus = status, currentObjectiveNote = note.trim(), platinumEarned = plat)
                                else it
                            }
                        )
                        val nextCovers = KeyedPhotoMapCodec.setPhoto(
                            rawJson = state.settings[KeyedPhotoMapCodec.SETTINGS_KEY_PS5_COVERS],
                            key = g.id,
                            dataUri = coverDraft,
                        )
                        viewModel.saveSetting(KeyedPhotoMapCodec.SETTINGS_KEY_PS5_COVERS, nextCovers)
                        val nextShots = MultiPhotoGalleryCodec.setPhotos(
                            rawJson = state.settings[Wave17PhotoKeys.SETTINGS_KEY_PS5_PHOTO_MODE],
                            key = g.id,
                            photos = photoModeShotsDraft,
                        )
                        viewModel.saveSetting(Wave17PhotoKeys.SETTINGS_KEY_PS5_PHOTO_MODE, nextShots)
                        editingGame = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingGame = null }) { Text("Cancel") } },
        )
    }

    if (showAddGame) {
        var title by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddGame = false },
            title = { Text("Add PlayStation Game") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernTextField(value = title, onValueChange = { title = it }, label = "Game Title")
                    ModernTextField(value = note, onValueChange = { note = it }, label = "Mode / Note (optional)")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            val added = PlayStationGameEntry(
                                id = "ps-${System.currentTimeMillis()}",
                                title = title.trim(),
                                genreGroup = "ACTION_RPG",
                                franchiseTag = "PS5",
                                playStatus = "Now Playing",
                                modeOrStatBadge = note.trim(),
                                currentObjectiveNote = note.trim(),
                            )
                            saveGames(listOf(added) + games)
                            showAddGame = false
                        }
                    }
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddGame = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CleanPs5PosterTile(
    game: PlayStationGameEntry,
    customCoverUri: String?,
    photoModeCount: Int = 0,
    modifier: Modifier = Modifier,
    onOpenDetail: () -> Unit,
    onCycleStatus: () -> Unit,
) {
    val palette = remember(game.id, game.title) { Ps5PosterCoverEngine.resolvePosterPalette(game) }
    val customBitmap = rememberDecodedPhotoBitmap(customCoverUri)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDetail),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(138.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(palette.topHex), Color(palette.bottomHex))
                        )
                    ),
            ) {
                if (customBitmap != null) {
                    Image(
                        bitmap = customBitmap,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.18f),
                                    0.5f to Color.Black.copy(alpha = 0.38f),
                                    1.0f to Color.Black.copy(alpha = 0.80f),
                                )
                            ),
                    )
                } else {
                    Text(
                        text = palette.monogram,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(palette.accentHex).copy(alpha = 0.28f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 8.dp),
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = palette.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }

                if (game.platinumEarned || game.playStatus.contains("Platinum") || photoModeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.58f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = buildString {
                                if (game.platinumEarned || game.playStatus.contains("Platinum")) append("🏆")
                                if (photoModeCount > 0) {
                                    if (isNotEmpty()) append(" ")
                                    append("📷$photoModeCount")
                                }
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }

                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (game.playStatus == "Now Playing") {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onCycleStatus),
                ) {
                    Text(
                        text = game.playStatus,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (game.playStatus == "Now Playing") {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Edit game",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun CleanSettingsAndDevicesSection(
    state: GeistUiState,
    viewModel: GeistViewModel,
    onOpenGoogleHub: () -> Unit,
    onOpenWatchSheet: () -> Unit,
    onOpenFamilySync: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onPurgeSample: () -> Unit,
) {
    val dynamicOn = state.settings["dynamicColor"] != "false"
    val themeMode = state.settings["theme"] ?: "system"
    val bannerMode = HomePhotoBannerEngine.normalizeMode(state.settings[HomePhotoBannerEngine.SETTINGS_KEY_MODE])
    val defaultEmail = state.settings["defaultGoogleAccountEmail"]?.ifBlank { "Geisty3@gmail.com" } ?: "Geisty3@gmail.com"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CleanActionRowCard(
                icon = Icons.Default.AccountCircle,
                title = "Google Account ($defaultEmail)",
                subtitle = if (state.googleAccounts.isEmpty()) {
                    "Tap to connect Calendar, Drive & Gmail"
                } else {
                    "${state.googleAccounts.size} connected · Calendar, Drive & Gmail sync"
                },
                onClick = onOpenGoogleHub,
            )
        }
        item {
            CleanActionRowCard(
                icon = Icons.Default.Watch,
                title = "Pixel Watch 4 Companion",
                subtitle = "Wrist Time Clock, Tile & Wrist OTA Updater",
                onClick = onOpenWatchSheet,
            )
        }
        item {
            CleanActionRowCard(
                icon = Icons.Default.PhoneIphone,
                title = "Alyssa's iPhone 15 Plus & Family Profiles",
                subtitle = "Co-Captain sync, backups & profile switcher",
                onClick = onOpenFamilySync,
            )
        }
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Match Pixel Wallpaper (Material You)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Automatically uses your Pixel's wallpaper colors",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = dynamicOn,
                                onCheckedChange = { enabled ->
                                    viewModel.saveSetting("dynamicColor", if (enabled) "true" else "false")
                                },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (k, label) ->
                            FilterChip(
                                selected = themeMode == k,
                                onClick = { viewModel.saveSetting("theme", k) },
                                label = { Text(label) },
                            )
                        }
                    }
                    Text("Home Photo Header", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            HomePhotoBannerEngine.MODE_AUTO to "Day / Night Scenic",
                            HomePhotoBannerEngine.MODE_HIDDEN to "Hidden",
                        ).forEach { (m, label) ->
                            FilterChip(
                                selected = bannerMode == m || (m == HomePhotoBannerEngine.MODE_AUTO && bannerMode == HomePhotoBannerEngine.MODE_CUSTOM),
                                onClick = { viewModel.saveSetting(HomePhotoBannerEngine.SETTINGS_KEY_MODE, m) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }
        item {
            CleanActionRowCard(
                icon = Icons.Default.SystemUpdate,
                title = "App Updates",
                subtitle = "Installed v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                onClick = onOpenUpdateDialog,
            )
        }
        item {
            OutlinedButton(
                onClick = onPurgeSample,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Clear Any Sample / Demo Items")
            }
        }
    }
}

// ============================================================================
// SHARED MINIMAL MATERIAL YOU HELPERS & BOTTOM SHEETS
// ============================================================================

@Composable
private fun CleanEmptyCard(message: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(20.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CleanKeyValueRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CleanActionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CleanClinicPickerSheet(
    clinics: List<ClinicEntity>,
    selectedClinicId: String,
    includeAdmin: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(clinics, search) {
        if (search.isBlank()) clinics
        else clinics.filter { it.name.contains(search.trim(), ignoreCase = true) || it.state.contains(search.trim(), ignoreCase = true) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Choose Office", style = MaterialTheme.typography.titleLarge)
            ModernTextField(
                value = search,
                onValueChange = { search = it },
                label = "Search 51 offices",
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (includeAdmin && search.isBlank()) {
                    item {
                        CleanClinicChoiceRow(
                            title = "Admin / Training",
                            subtitle = "Non-clinic hours",
                            selected = selectedClinicId == "admin",
                            onClick = { onSelect("admin") },
                        )
                    }
                }
                items(filtered, key = { it.id }) { c ->
                    val reimb = CommuteMath.isClinicReimbursable(c.id)
                    CleanClinicChoiceRow(
                        title = c.name,
                        subtitle = "${c.oneWayMiles} mi one-way · ${c.estDriveMinutes} min${if (!reimb) " · Home rule (\$0 mi)" else ""}",
                        selected = selectedClinicId == c.id,
                        onClick = { onSelect(c.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanClinicChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CleanBedtimePreviewSheet(
    state: GeistUiState,
    viewModel: GeistViewModel,
    todayIso: String,
    onDismiss: () -> Unit,
) {
    val prefs = remember(state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY], todayIso) {
        NextDayOfficeBedtimePlannerEngine.parsePrefs(state.settings[NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY], todayIso)
    }
    var previewClinicId by remember { mutableStateOf("") }
    var targetSleep by remember { mutableStateOf(prefs.targetSleepHours) }
    val plan = remember(todayIso, state.clinics, state.shifts, prefs, previewClinicId, targetSleep) {
        NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = todayIso,
            clinics = state.clinics,
            shifts = state.shifts,
            prefs = prefs.copy(targetSleepHours = targetSleep),
            previewClinicIdOverride = previewClinicId.takeIf { it.isNotBlank() },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Next-Day Office Bedtime", style = MaterialTheme.typography.titleLarge)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Bedtime: ${plan.bedtime12h}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "Wake ${plan.wakeAlarm12h} · Leave ${plan.leaveBy12h} · ${plan.officeName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text("Target Sleep", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7.0, 7.5, 8.0, 8.5).forEach { hrs ->
                    FilterChip(
                        selected = targetSleep == hrs,
                        onClick = {
                            targetSleep = hrs
                            viewModel.saveSetting(
                                NextDayOfficeBedtimePlannerEngine.SETTINGS_KEY,
                                NextDayOfficeBedtimePlannerEngine.encodePrefs(prefs.copy(targetSleepHours = hrs)),
                            )
                        },
                        label = { Text("${hrs}h") },
                    )
                }
            }
            Text("Preview Another Office", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = previewClinicId.isBlank(),
                    onClick = { previewClinicId = "" },
                    label = { Text("Scheduled") },
                )
                state.clinics.take(12).forEach { c ->
                    FilterChip(
                        selected = previewClinicId == c.id,
                        onClick = { previewClinicId = c.id },
                        label = { Text(c.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CleanTimeEntryEditorSheet(
    existing: TimeEntryEntity?,
    existingPhotoUri: String = "",
    clinics: List<ClinicEntity>,
    defaultDateIso: String,
    onSave: (String?, String, String, String, String, Int, String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dateIso by remember(existing?.id) { mutableStateOf(existing?.dateIso ?: defaultDateIso) }
    var clinicId by remember(existing?.id) { mutableStateOf(existing?.clinicId ?: "exeter") }
    var inTime by remember(existing?.id) { mutableStateOf(existing?.clockInTime?.ifBlank { "08:00" } ?: "08:00") }
    var outTime by remember(existing?.id) { mutableStateOf(existing?.clockOutTime?.ifBlank { "17:00" } ?: "17:00") }
    var breakText by remember(existing?.id) { mutableStateOf((existing?.breakMinutes ?: 30).toString()) }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var photoDraft by remember(existing?.id, existingPhotoUri) { mutableStateOf(existingPhotoUri) }
    val photoBmp = rememberDecodedPhotoBitmap(photoDraft)
    var pendingShiftCamUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showPicker by remember { mutableStateOf(false) }

    val pickShiftGallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val encoded = encodeGalleryUriToDataUri(context, uri, maxDimensionPx = 880)
                if (!encoded.isNullOrBlank()) withContext(Dispatchers.Main) { photoDraft = encoded }
            }
        }
    }
    val snapShiftCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val target = pendingShiftCamUri
        if (ok && target != null) {
            scope.launch(Dispatchers.IO) {
                val encoded = encodeGalleryUriToDataUri(context, target, maxDimensionPx = 880)
                if (!encoded.isNullOrBlank()) withContext(Dispatchers.Main) { photoDraft = encoded }
            }
        }
    }

    val cName = if (clinicId == "admin") "Admin / Training"
    else clinics.firstOrNull { it.id == clinicId }?.name ?: clinicId

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Edit Shift" else "Add Past Shift") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Office: $cName")
                }
                ModernTextField(value = dateIso, onValueChange = { dateIso = it }, label = "Date (YYYY-MM-DD)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(value = inTime, onValueChange = { inTime = it }, label = "Clock In (HH:mm)", modifier = Modifier.weight(1f))
                    ModernTextField(value = outTime, onValueChange = { outTime = it }, label = "Clock Out (HH:mm)", modifier = Modifier.weight(1f))
                }
                ModernTextField(value = breakText, onValueChange = { breakText = it }, label = "Break Minutes")
                ModernTextField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)")

                if (photoBmp != null) {
                    Image(
                        bitmap = photoBmp,
                        contentDescription = "Shift photo attachment",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val temp = createCameraCaptureTempUri(context, "shift_stub")
                            if (temp != null) {
                                pendingShiftCamUri = temp
                                snapShiftCamera.launch(temp)
                            } else {
                                pickShiftGallery.launch("image/*")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snap Schedule / Stub")
                    }
                    OutlinedButton(onClick = { pickShiftGallery.launch("image/*") }) {
                        Text(if (photoBmp != null) "Replace" else "Gallery")
                    }
                    if (photoBmp != null) {
                        TextButton(onClick = { photoDraft = "" }) { Text("Clear") }
                    }
                }

                if (existing != null) {
                    TextButton(
                        onClick = { onDelete(existing.id) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Delete This Shift")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing?.id,
                        dateIso.trim(),
                        clinicId,
                        inTime.trim(),
                        outTime.trim(),
                        breakText.toIntOrNull() ?: 0,
                        notes.trim(),
                        photoDraft,
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (showPicker) {
        CleanClinicPickerSheet(
            clinics = clinics,
            selectedClinicId = clinicId,
            includeAdmin = true,
            onSelect = {
                clinicId = it
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun CleanShiftEditorSheet(
    existing: ShiftEntity?,
    clinics: List<ClinicEntity>,
    defaultDateIso: String,
    onSaveNew: (String, ClinicEntity, String, String, String) -> Unit,
    onUpdate: (ShiftEntity, String, String, String, String, String) -> Unit,
    onDelete: (ShiftEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    var dateIso by remember(existing?.id) { mutableStateOf(existing?.dateIso ?: defaultDateIso) }
    var clinicId by remember(existing?.id) { mutableStateOf(existing?.clinicId ?: (clinics.firstOrNull()?.id ?: "exeter")) }
    var start by remember(existing?.id) { mutableStateOf(existing?.startTime ?: "07:45") }
    var end by remember(existing?.id) { mutableStateOf(existing?.endTime ?: "17:00") }
    var notes by remember(existing?.id) { mutableStateOf(existing?.notes ?: "") }
    var showPicker by remember { mutableStateOf(false) }

    val pickedClinic = clinics.firstOrNull { it.id == clinicId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Edit Clinic Day" else "Add Clinic Day") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Office: ${pickedClinic?.name ?: clinicId}")
                }
                ModernTextField(value = dateIso, onValueChange = { dateIso = it }, label = "Date (YYYY-MM-DD)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModernTextField(value = start, onValueChange = { start = it }, label = "Start (HH:mm)", modifier = Modifier.weight(1f))
                    ModernTextField(value = end, onValueChange = { end = it }, label = "End (HH:mm)", modifier = Modifier.weight(1f))
                }
                ModernTextField(value = notes, onValueChange = { notes = it }, label = "Notes (optional)")
                if (existing != null) {
                    TextButton(
                        onClick = { onDelete(existing) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Delete Clinic Day")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (existing != null) {
                        onUpdate(existing, dateIso.trim(), clinicId, start.trim(), end.trim(), notes.trim())
                    } else if (pickedClinic != null) {
                        onSaveNew(dateIso.trim(), pickedClinic, start.trim(), end.trim(), notes.trim())
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (showPicker) {
        CleanClinicPickerSheet(
            clinics = clinics,
            selectedClinicId = clinicId,
            includeAdmin = false,
            onSelect = {
                clinicId = it
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}
