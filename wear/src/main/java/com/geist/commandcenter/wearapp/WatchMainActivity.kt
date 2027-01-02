package com.geist.commandcenter.wearapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.geist.commandcenter.wearapp.model.WatchFormatters
import com.geist.commandcenter.wearapp.model.WatchSidelineState
import com.geist.commandcenter.wearapp.model.WatchSnapshot
import com.geist.commandcenter.wearapp.ota.WatchOtaUpdater
import com.geist.commandcenter.wearapp.store.WatchLocalStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WatchBlack = Color(0xFF000000)
private val WatchForestSurface = Color(0xFF161922)
private val WatchForestElevated = Color(0xFF1F2430)
private val WatchSlateSurface = Color(0xFF181C24)
private val WatchGold = Color(0xFFA8C7FA)
private val WatchGoldSoft = Color(0xFFD3E3FD)
private val WatchEmerald = Color(0xFF34D399)
private val WatchInkDark = Color(0xFF062E6F)
private val WatchTextPrimary = Color(0xFFFFFFFF)
private val WatchTextMuted = Color(0xFFCBD5E1)
private val WatchCoral = Color(0xFFF87171)

private val WatchColorScheme = darkColorScheme(
    primary = WatchGold,
    onPrimary = WatchInkDark,
    secondary = WatchEmerald,
    onSecondary = Color(0xFF052E16),
    background = WatchBlack,
    onBackground = WatchTextPrimary,
    surface = WatchForestSurface,
    onSurface = WatchTextPrimary,
    surfaceVariant = WatchSlateSurface,
    onSurfaceVariant = WatchTextMuted,
)

enum class WatchDeck(val key: String, val shortTitle: String) {
    CLOCK("clock", "Time Clock"),
    CAROUSEL("carousel", "4-Card Glance"),
    BRIEFING("briefing", "Briefing"),
    SIDELINE("sideline", "Sideline"),
    PS5("ps5", "PS5 Couch"),
    SCOUT("scout", "Scout Camp"),
    CHECKLIST("checklist", "Checklist"),
    SYNC("sync", "Clinics & Sync"),
}

class WatchMainActivity : ComponentActivity() {
    private val requestedDeckState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WatchLocalStore.ensureLoaded(applicationContext)
        handleLaunchExtras(intent)
        WatchLocalStore.requestFreshSyncFromPhone(applicationContext)
        WatchOtaUpdater.autoCheckOnLaunchIfDue(applicationContext)

        setContent {
            val watchColors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                androidx.compose.material3.dynamicDarkColorScheme(applicationContext).copy(
                    onBackground = WatchTextPrimary,
                    onSurface = WatchTextPrimary,
                    onSurfaceVariant = WatchTextMuted,
                )
            } else {
                WatchColorScheme
            }
            MaterialTheme(colorScheme = watchColors) {
                GeistPixelWatchApp(
                    requestedDeckKey = requestedDeckState.value,
                    onConsumeRequestedDeck = { requestedDeckState.value = null },
                    onKeepScreenOn = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        WatchOtaUpdater.refreshPermissionFlag(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchExtras(intent)
    }

    private fun handleLaunchExtras(intent: Intent?) {
        val deck = intent?.getStringExtra("startDeck")
        if (!deck.isNullOrBlank()) {
            requestedDeckState.value = deck
        }
        val quickAction = intent?.getStringExtra("quickTileAction").orEmpty()
        if (quickAction == "quick_clock_in") {
            WatchLocalStore.clockIn(applicationContext)
            intent?.removeExtra("quickTileAction")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GeistPixelWatchApp(
    requestedDeckKey: String?,
    onConsumeRequestedDeck: () -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val isWatchHardware = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)
    }
    if (!isWatchHardware) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WatchBlack)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            WatchCard(bgColor = WatchForestElevated) {
                Text(
                    text = "Geist Watch Companion (v9.2.0)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchGold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "This package (com.geist.commandcenter.watch) is for your Pixel Watch 4 — your main Geist Command Center phone app is separate and completely safe!",
                    fontSize = 14.sp,
                    color = WatchTextPrimary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Open your main Geist Command Center app on your Pixel phone and use Tune → Pixel Watch 4 Companion → Download & Beam to send this APK to your watch via Wear Installer 2 (you can uninstall 'Geist Watch' from your phone anytime).",
                    fontSize = 13.sp,
                    color = WatchTextMuted,
                )
                val phoneLaunch = remember(context) {
                    context.packageManager.getLaunchIntentForPackage("com.geist.commandcenter")
                }
                if (phoneLaunch != null) {
                    Spacer(Modifier.height(14.dp))
                    WatchPrimaryPillButton(
                        text = "Open Main Phone App",
                        bgColor = WatchGold,
                        textColor = WatchInkDark,
                        icon = Icons.Default.Explore,
                        onClick = { runCatching { context.startActivity(phoneLaunch) } },
                    )
                }
            }
        }
        return
    }

    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val snapshot by WatchLocalStore.snapshot.collectAsState()
    val sideline by WatchLocalStore.sideline.collectAsState()
    val selectedClinicId by WatchLocalStore.selectedClinicId.collectAsState()
    val connectionStatus by WatchLocalStore.connectionStatus.collectAsState()

    val defaultInitialPage = remember {
        val snap = WatchLocalStore.snapshot.value
        if (snap.isClockedIn || snap.isScheduledWorkDayToday) {
            WatchDeck.CLOCK.ordinal
        } else {
            WatchDeck.BRIEFING.ordinal
        }
    }
    val pagerState = rememberPagerState(initialPage = defaultInitialPage, pageCount = { WatchDeck.entries.size })
    var appliedAutoDayMode by remember { mutableStateOf(false) }

    LaunchedEffect(snapshot.updatedAtEpochMs, snapshot.isScheduledWorkDayToday, snapshot.isClockedIn) {
        if (!appliedAutoDayMode && requestedDeckKey == null) {
            appliedAutoDayMode = true
            val targetIdx = if (snapshot.isClockedIn || snapshot.isScheduledWorkDayToday) {
                WatchDeck.CLOCK.ordinal
            } else {
                WatchDeck.BRIEFING.ordinal
            }
            if (pagerState.currentPage != targetIdx) {
                pagerState.scrollToPage(targetIdx)
            }
        }
    }

    // Live 1-second ticker for active shift timer & bezel clock
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var bezelTimeText by remember {
        mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm")))
    }
    LaunchedEffect(Unit) {
        while (true) {
            nowEpochMs = System.currentTimeMillis()
            bezelTimeText = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm"))
            delay(1_000L)
        }
    }

    // Request notification permission on Wear OS 4/5/6 so ongoing shift timer chip appears on watch face
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && snapshot.isClockedIn) {
            WatchLocalStore.syncWatchShiftNotification(context, snapshot)
        }
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPerm) {
                runCatching { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        }
    }

    // Keep Pixel Watch 4 display awake during active sideline or PS5 couch scorekeeping
    LaunchedEffect(pagerState.currentPage) {
        val deck = WatchDeck.entries.getOrElse(pagerState.currentPage) { WatchDeck.CLOCK }
        onKeepScreenOn(deck == WatchDeck.SIDELINE || deck == WatchDeck.PS5)
    }

    LaunchedEffect(requestedDeckKey) {
        val key = requestedDeckKey ?: return@LaunchedEffect
        val idx = WatchDeck.entries.indexOfFirst { it.key.equals(key, ignoreCase = true) }
        if (idx >= 0) {
            pagerState.animateScrollToPage(idx)
        }
        onConsumeRequestedDeck()
    }

    val weekProgress = (snapshot.weekTotalHours(nowEpochMs) / 40f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WatchBlack),
    ) {
        // Swipeable 7-Deck Circular Pager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (WatchDeck.entries[page]) {
                WatchDeck.CLOCK -> WatchTimeClockDeck(
                    snapshot = snapshot,
                    selectedClinicId = selectedClinicId,
                    nowEpochMs = nowEpochMs,
                    isActivePage = pagerState.currentPage == page,
                    onOpenClinics = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scope.launch { pagerState.animateScrollToPage(WatchDeck.SYNC.ordinal) }
                    },
                )
                WatchDeck.CAROUSEL -> WatchMultiPageCarouselDeck(
                    snapshot = snapshot,
                    nowEpochMs = nowEpochMs,
                    isActivePage = pagerState.currentPage == page,
                    onOpenFullClock = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scope.launch { pagerState.animateScrollToPage(WatchDeck.CLOCK.ordinal) }
                    },
                )
                WatchDeck.BRIEFING -> WatchBriefingDeck(
                    snapshot = snapshot,
                    isActivePage = pagerState.currentPage == page,
                    onOpenSideline = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scope.launch { pagerState.animateScrollToPage(WatchDeck.SIDELINE.ordinal) }
                    },
                    onOpenClock = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scope.launch { pagerState.animateScrollToPage(WatchDeck.CLOCK.ordinal) }
                    },
                )
                WatchDeck.SIDELINE -> WatchSidelineDeck(
                    sideline = sideline,
                    isActivePage = pagerState.currentPage == page,
                )
                WatchDeck.PS5 -> WatchPs5CouchScoreDeck(
                    isActivePage = pagerState.currentPage == page,
                )
                WatchDeck.SCOUT -> WatchScoutCampDeck(
                    snapshot = snapshot,
                    isActivePage = pagerState.currentPage == page,
                )
                WatchDeck.CHECKLIST -> WatchChecklistDeck(
                    snapshot = snapshot,
                    isActivePage = pagerState.currentPage == page,
                )
                WatchDeck.SYNC -> WatchSyncAndClinicsDeck(
                    snapshot = snapshot,
                    selectedClinicId = selectedClinicId,
                    connectionStatus = connectionStatus,
                    isActivePage = pagerState.currentPage == page,
                    onPickedClinic = { cid ->
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        WatchLocalStore.selectClinic(context, cid)
                        scope.launch { pagerState.animateScrollToPage(WatchDeck.CLOCK.ordinal) }
                    },
                )
            }
        }

        // Curved Pixel Watch 4 Bezel TimeText + Weekly Hours Ring
        CurvedBezelOverlay(
            timeText = bezelTimeText,
            deckLabel = WatchDeck.entries[pagerState.currentPage].shortTitle,
            isClockedIn = snapshot.isClockedIn,
            isOnBreak = snapshot.isOnBreak,
            weekProgress = weekProgress,
        )

        // Bottom Circular Page Indicator Dots
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
                .clip(CircleShape)
                .background(Color(0xCC0D1812))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WatchDeck.entries.forEachIndexed { idx, _ ->
                val selected = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .size(if (selected) 7.dp else 5.dp)
                        .clip(CircleShape)
                        .background(if (selected) WatchGold else WatchTextMuted.copy(alpha = 0.4f))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                )
            }
        }
    }
}

@Composable
private fun CurvedBezelOverlay(
    timeText: String,
    deckLabel: String,
    isClockedIn: Boolean,
    isOnBreak: Boolean,
    weekProgress: Float,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = 3.dp.toPx()
        val inset = strokePx + 2.dp.toPx()
        val arcSize = size.minDimension - (inset * 2f)

        // Subtle outer bezel progress track (40h week ring)
        drawArc(
            color = Color(0xFF16291F),
            startAngle = -60f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        if (weekProgress > 0f) {
            drawArc(
                color = if (isClockedIn && !isOnBreak) WatchEmerald else WatchGold.copy(alpha = 0.85f),
                startAngle = -60f,
                sweepAngle = 300f * weekProgress,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }

        // Curved 12-o'clock TimeText along circular Pixel Watch 4 bezel
        val textInset = 15.dp.toPx()
        val rect = RectF(
            textInset,
            textInset,
            size.width - textInset,
            size.height - textInset,
        )
        val path = Path().apply {
            addArc(rect, -135f, 90f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#E6F2EC")
            textSize = 11.sp.toPx()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val dot = if (isClockedIn) (if (isOnBreak) "⏸ " else "● ") else ""
        drawContext.canvas.nativeCanvas.drawTextOnPath(
            "$dot$timeText · $deckLabel",
            path,
            0f,
            0f,
            paint,
        )
    }
}

@Composable
private fun RotaryWatchLazyColumn(
    isActivePage: Boolean,
    content: LazyListScope.() -> Unit,
) {
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    LaunchedEffect(isActivePage) {
        if (isActivePage) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .onRotaryScrollEvent { event ->
                scope.launch {
                    listState.scrollBy(event.verticalScrollPixels)
                }
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                true
            }
            .focusRequester(focusRequester)
            .focusable(),
        contentPadding = PaddingValues(
            top = 34.dp,
            bottom = 44.dp,
            start = 14.dp,
            end = 14.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

// =============================================================================
// DECK 1: 1-TAP CLINIC TIME CLOCK + LIVE TIMER & WEEKLY HOURS
// =============================================================================

@Composable
private fun WatchTimeClockDeck(
    snapshot: WatchSnapshot,
    selectedClinicId: String,
    nowEpochMs: Long,
    isActivePage: Boolean,
    onOpenClinics: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current

    val activeClinicName = if (snapshot.isClockedIn) {
        snapshot.activeClinicName
    } else {
        snapshot.clinics.firstOrNull { it.id == selectedClinicId }?.name
            ?: selectedClinicId.replaceFirstChar { it.uppercase() }
    }
    val activeNetSec = snapshot.activeNetSeconds(nowEpochMs)
    val todaySec = snapshot.todayTotalSeconds(nowEpochMs)
    val weekHours = snapshot.weekTotalHours(nowEpochMs)
    val otaState by WatchOtaUpdater.state.collectAsState()

    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        if (otaState.isNewerAvailable) {
            item {
                Surface(
                    shape = CircleShape,
                    color = WatchGold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onOpenClinics() },
                ) {
                    Text(
                        text = "⬆ Update v${otaState.latestVersion} · Tap",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchInkDark,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Clinic Selector / Status Pill
        item {
            Surface(
                shape = CircleShape,
                color = if (snapshot.isClockedIn) WatchForestElevated else WatchSlateSurface,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !snapshot.isClockedIn) { onOpenClinics() },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AccessTime,
                        contentDescription = null,
                        tint = if (snapshot.isClockedIn) WatchEmerald else WatchGold,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (snapshot.isClockedIn) activeClinicName else "$activeClinicName ▾",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Giant Hero Chronometer
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = 2.dp),
            ) {
                Text(
                    text = if (snapshot.isClockedIn) {
                        WatchFormatters.formatHhMmSs(activeNetSec)
                    } else {
                        WatchFormatters.formatShortHm(todaySec)
                    },
                    fontSize = if (snapshot.isClockedIn) 26.sp else 24.sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.ExtraBold,
                    color = when {
                        snapshot.isOnBreak -> WatchGoldSoft
                        snapshot.isClockedIn -> WatchEmerald
                        else -> WatchTextPrimary
                    },
                )
                Text(
                    text = when {
                        snapshot.isOnBreak -> "ON BREAK · ${snapshot.breakCountdownMmSs(nowEpochMs)}"
                        snapshot.isClockedIn -> "CLOCKED IN · ${WatchFormatters.formatTime12h(snapshot.clockInTime24)}"
                        else -> "TODAY LOGGED"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (snapshot.isOnBreak && snapshot.breakRemainingSeconds30Min(nowEpochMs) <= 180L) WatchCoral else WatchTextMuted,
                    textAlign = TextAlign.Center,
                )
                if (snapshot.isOnBreak) {
                    val remSec = snapshot.breakRemainingSeconds30Min(nowEpochMs)
                    var firedThreeMinWarn by remember(snapshot.breakStartEpochMs) { mutableStateOf(false) }
                    var firedZeroAlarm by remember(snapshot.breakStartEpochMs) { mutableStateOf(false) }
                    LaunchedEffect(remSec) {
                        if (remSec in 1L..180L && !firedThreeMinWarn) {
                            firedThreeMinWarn = true
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            runCatching {
                                @Suppress("DEPRECATION")
                                val vib = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                                vib?.vibrate(
                                    android.os.VibrationEffect.createWaveform(
                                        longArrayOf(0L, 260L, 120L, 260L, 120L, 380L),
                                        -1,
                                    )
                                )
                            }
                        }
                        if (remSec <= 0L && !firedZeroAlarm) {
                            firedZeroAlarm = true
                            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                        }
                    }
                    if (remSec in 1L..180L) {
                        Spacer(Modifier.height(3.dp))
                        Surface(shape = CircleShape, color = WatchGold) {
                            Text(
                                text = "🔔 3 MIN LEFT · PUNCH BACK IN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchInkDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { snapshot.breakProgress30Min(nowEpochMs) },
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(4.dp)
                            .clip(CircleShape),
                        color = if (remSec <= 180L) WatchCoral else WatchGold,
                        trackColor = Color(0xFF0C1A13),
                    )
                }
                if (snapshot.isGpsDriving) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = WatchForestElevated,
                    ) {
                        Text(
                            text = "🚗 ${String.format(Locale.US, "%.2f mi · %.0f mph", snapshot.activeGpsDriveMiles, snapshot.activeGpsSpeedMph)}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGold,
                        )
                    }
                }
                if (snapshot.isClockedIn && activeNetSec >= 34_200L) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF78350F),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                WatchLocalStore.clockOut(context)
                            },
                    ) {
                        Text(
                            text = "⚠ 9.5h+ Active · Tap Out?",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGoldSoft,
                        )
                    }
                }
            }
        }

        // Primary Thumb-Friendly Stadium Action Buttons
        item {
            if (!snapshot.isClockedIn) {
                WatchPrimaryPillButton(
                    text = "Clock In",
                    bgColor = WatchGold,
                    textColor = WatchInkDark,
                    icon = Icons.Default.PlayArrow,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        WatchLocalStore.clockIn(context, selectedClinicId)
                    },
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (snapshot.isOnBreak) WatchGold else WatchForestElevated,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                WatchLocalStore.toggleBreak(context)
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (snapshot.isOnBreak) "▶ Resume" else "⏸ Break",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (snapshot.isOnBreak) WatchInkDark else WatchTextPrimary,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = WatchCoral,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                WatchLocalStore.clockOut(context, applyMileage = true)
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.Stop,
                                contentDescription = null,
                                tint = WatchInkDark,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Out",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchInkDark,
                            )
                        }
                    }
                }
            }
        }

        // Weekly Hours Summary Card
        item {
            WatchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Week Hours", fontSize = 11.sp, color = WatchTextMuted, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = String.format(Locale.US, "%.1f / 40h", weekHours),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (weekHours > 40f) WatchGold else WatchEmerald,
                    )
                }
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { (weekHours / 40f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = if (weekHours > 40f) WatchGold else WatchEmerald,
                    trackColor = Color(0xFF0C1A13),
                )
            }
        }

        // v5.4.0: Live Birdsboro 19508 Leave-By Countdown + Wrist Voice Auto-Router
        item {
            var wristVoiceStatus by remember { mutableStateOf("") }
            var voicePrefix by remember { mutableStateOf("") }
            val recentRoutes by WatchLocalStore.recentVoiceRoutes.collectAsState()
            val voiceLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                val spoken = matches?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotBlank()) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    val fullNote = if (voicePrefix.isNotBlank()) "$voicePrefix $spoken" else spoken
                    WatchLocalStore.beamWristBrainDumpToPhone(context, fullNote) { msg ->
                        wristVoiceStatus = msg
                    }
                }
            }

            fun launchWristSpeech(prefix: String, promptLabel: String) {
                voicePrefix = prefix
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                val speechIntent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(
                        android.speech.RecognizerIntent.EXTRA_PROMPT,
                        promptLabel,
                    )
                }
                runCatching { voiceLauncher.launch(speechIntent) }
                    .onFailure { wristVoiceStatus = "Voice input unavailable" }
            }

            val leaveCountdownLabel = remember(snapshot.nextShiftDateIso, snapshot.nextShiftLeaveBy24, nowEpochMs / 30_000L) {
                val todayIso = java.time.LocalDate.now().toString()
                if (snapshot.nextShiftDateIso == todayIso && snapshot.nextShiftLeaveBy24.isNotBlank()) {
                    runCatching {
                        val leaveT = LocalTime.parse(snapshot.nextShiftLeaveBy24)
                        val diffMin = java.time.Duration.between(LocalTime.now(), leaveT).toMinutes()
                        when {
                            diffMin > 60L -> "Leave 19508 in ${diffMin / 60}h ${diffMin % 60}m (${snapshot.nextShiftLeaveBy12h})"
                            diffMin > 0L -> "Leave 19508 in ${diffMin}m (${snapshot.nextShiftLeaveBy12h})"
                            diffMin >= -20L -> "Leave NOW for ${snapshot.nextShiftClinicName}!"
                            else -> ""
                        }
                    }.getOrDefault("")
                } else ""
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (leaveCountdownLabel.isNotBlank() && !snapshot.isClockedIn) {
                    WatchCard(bgColor = WatchForestElevated) {
                        Text(
                            text = leaveCountdownLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGoldSoft,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = WatchForestElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(CircleShape)
                        .clickable {
                            launchWristSpeech("", "Auto-routes Work, Grocery, Danny, Scout or Win…")
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "🎙️ Voice Auto-Router",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGold,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WatchScoreChip(
                        label = "🛒 List",
                        bg = WatchSlateSurface,
                        modifier = Modifier.weight(1f),
                        onClick = { launchWristSpeech("grocery", "Speak grocery item…") },
                    )
                    WatchScoreChip(
                        label = "📞 Danny",
                        bg = WatchSlateSurface,
                        modifier = Modifier.weight(1f),
                        onClick = { launchWristSpeech("tell danny", "Speak Tell Danny topic…") },
                    )
                    WatchScoreChip(
                        label = "🏥 Work",
                        bg = WatchSlateSurface,
                        modifier = Modifier.weight(1f),
                        onClick = { launchWristSpeech("clinic", "Speak clinic note…") },
                    )
                }

                if (wristVoiceStatus.isNotBlank()) {
                    Text(
                        text = wristVoiceStatus,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = WatchEmerald,
                        textAlign = TextAlign.Center,
                    )
                } else if (recentRoutes.isNotEmpty()) {
                    Text(
                        text = "Last: ${recentRoutes.first()}",
                        fontSize = 9.sp,
                        color = WatchTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // v5.7.0 (Wave 5): Zero-PHI Wrist Procedure & Verified Path Jar Counter
        item {
            val prefs = remember(context) {
                context.getSharedPreferences("geist_watch_v57_tally", android.content.Context.MODE_PRIVATE)
            }
            val todayKey = remember { java.time.LocalDate.now().toString() }
            var showWristTally by remember { mutableStateOf(false) }
            var biopsies by remember(todayKey) { mutableStateOf(prefs.getInt("${todayKey}_bx", 0)) }
            var cryo by remember(todayKey) { mutableStateOf(prefs.getInt("${todayKey}_cr", 0)) }
            var jars by remember(todayKey) { mutableStateOf(prefs.getInt("${todayKey}_jr", 0)) }
            var beamStatus by remember { mutableStateOf("") }

            fun persistCounts(nb: Int, nc: Int, nj: Int) {
                biopsies = nb.coerceAtLeast(0)
                cryo = nc.coerceAtLeast(0)
                jars = nj.coerceAtLeast(0)
                prefs.edit()
                    .putInt("${todayKey}_bx", biopsies)
                    .putInt("${todayKey}_cr", cryo)
                    .putInt("${todayKey}_jr", jars)
                    .apply()
            }

            WatchCard(bgColor = WatchSlateSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showWristTally = !showWristTally },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🩺 Tally · Bx $biopsies · Cr $cryo · Jar $jars",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGoldSoft,
                    )
                    Text(
                        text = if (showWristTally) "▴" else "▾",
                        fontSize = 11.sp,
                        color = WatchTextMuted,
                    )
                }

                if (showWristTally) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WatchScoreChip(
                            label = "+Bx ($biopsies)",
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                persistCounts(biopsies + 1, cryo, jars)
                            },
                        )
                        WatchScoreChip(
                            label = "+Cryo ($cryo)",
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                persistCounts(biopsies, cryo + 1, jars)
                            },
                        )
                        WatchScoreChip(
                            label = "+Jar ✓ ($jars)",
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                persistCounts(biopsies, cryo, jars + 1)
                            },
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WatchScoreChip(
                            label = "Reset",
                            bg = WatchBlack,
                            modifier = Modifier.weight(0.8f),
                            onClick = { persistCounts(0, 0, 0) },
                        )
                        WatchScoreChip(
                            label = "Beam Tally",
                            bg = WatchGold,
                            textColor = WatchInkDark,
                            modifier = Modifier.weight(1.2f),
                            onClick = {
                                val note = "clinic $activeClinicName tally ($todayKey): $biopsies biopsies, $cryo LN2 cryo, $jars verified path jars"
                                WatchLocalStore.beamWristBrainDumpToPhone(context, note) { msg ->
                                    beamStatus = msg
                                }
                            },
                        )
                    }
                    if (beamStatus.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = beamStatus,
                            fontSize = 9.sp,
                            color = WatchEmerald,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // v6.5.0 (Season 2 Wave 3): Wrist Out-the-Door Ready Check & Drive-Home Note Beamer
        item {
            val otdPrefs = remember(context) {
                context.getSharedPreferences("geist_watch_v65_otd", android.content.Context.MODE_PRIVATE)
            }
            val todayKey = remember { java.time.LocalDate.now().toString() }
            var showOtd by remember { mutableStateOf(false) }
            var badgeReady by remember(todayKey) { mutableStateOf(otdPrefs.getBoolean("${todayKey}_badge", false)) }
            var scrubsReady by remember(todayKey) { mutableStateOf(otdPrefs.getBoolean("${todayKey}_scrubs", false)) }
            var lunchReady by remember(todayKey) { mutableStateOf(otdPrefs.getBoolean("${todayKey}_lunch", false)) }
            var keysReady by remember(todayKey) { mutableStateOf(otdPrefs.getBoolean("${todayKey}_keys", false)) }
            var otdBeamMsg by remember { mutableStateOf("") }
            val readyCnt = listOf(badgeReady, scrubsReady, lunchReady, keysReady).count { it }

            fun toggleOtd(field: String, nextVal: Boolean) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                otdPrefs.edit().putBoolean("${todayKey}_$field", nextVal).apply()
            }

            WatchCard(bgColor = WatchSlateSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showOtd = !showOtd },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (readyCnt == 4) "✓ Out-the-Door 4/4 Ready" else "🔑 Out-the-Door · $readyCnt/4",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (readyCnt == 4) WatchEmerald else WatchGoldSoft,
                    )
                    Text(
                        text = if (showOtd) "▴" else "▾",
                        fontSize = 11.sp,
                        color = WatchTextMuted,
                    )
                }

                if (showOtd) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WatchScoreChip(
                            label = if (badgeReady) "✓ Badge" else "Badge",
                            bg = if (badgeReady) WatchEmerald else WatchForestElevated,
                            textColor = if (badgeReady) WatchInkDark else WatchTextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                badgeReady = !badgeReady
                                toggleOtd("badge", badgeReady)
                            },
                        )
                        WatchScoreChip(
                            label = if (scrubsReady) "✓ Scrubs" else "Scrubs",
                            bg = if (scrubsReady) WatchEmerald else WatchForestElevated,
                            textColor = if (scrubsReady) WatchInkDark else WatchTextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                scrubsReady = !scrubsReady
                                toggleOtd("scrubs", scrubsReady)
                            },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WatchScoreChip(
                            label = if (lunchReady) "✓ Lunch" else "Lunch",
                            bg = if (lunchReady) WatchEmerald else WatchForestElevated,
                            textColor = if (lunchReady) WatchInkDark else WatchTextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                lunchReady = !lunchReady
                                toggleOtd("lunch", lunchReady)
                            },
                        )
                        WatchScoreChip(
                            label = if (keysReady) "✓ Kia/EZ" else "Kia/EZ",
                            bg = if (keysReady) WatchEmerald else WatchForestElevated,
                            textColor = if (keysReady) WatchInkDark else WatchTextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                keysReady = !keysReady
                                toggleOtd("keys", keysReady)
                            },
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    WatchScoreChip(
                        label = "Beam Mom Rx / Errand Ping",
                        bg = WatchGold,
                        textColor = WatchInkDark,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            WatchLocalStore.beamWristBrainDumpToPhone(
                                context,
                                "Check Mom (Donna) corridor errand on drive home from $activeClinicName ($todayKey)",
                            ) { msg -> otdBeamMsg = msg }
                        },
                    )
                    if (otdBeamMsg.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = otdBeamMsg,
                            fontSize = 9.sp,
                            color = WatchEmerald,
                        )
                    }
                }
            }
        }

        // v5.8.0 (Wave 6): Zero-PHI Wrist LN2 Cryo, Lidocaine/Epi Set & Hemostasis Timer
        item {
            var showClinicTimer by remember { mutableStateOf(false) }
            var remainingSec by remember { mutableStateOf(0) }
            var activePresetLabel by remember { mutableStateOf("Ready") }
            var timerRunning by remember { mutableStateOf(false) }

            LaunchedEffect(timerRunning) {
                while (timerRunning && remainingSec > 0) {
                    delay(1_000L)
                    remainingSec = (remainingSec - 1).coerceAtLeast(0)
                    if (remainingSec == 0) {
                        timerRunning = false
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    }
                }
            }

            fun startPreset(sec: Int, label: String) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                remainingSec = sec
                activePresetLabel = label
                timerRunning = true
            }

            val mm = remainingSec / 60
            val ss = remainingSec % 60
            val clockText = String.format(java.util.Locale.US, "%d:%02d", mm, ss)

            WatchCard(bgColor = WatchSlateSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClinicTimer = !showClinicTimer },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (remainingSec > 0) "⏱️ $activePresetLabel · $clockText" else "⏱️ Cryo · Lido · Hold Timers",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (timerRunning) WatchEmerald else WatchGoldSoft,
                    )
                    Text(
                        text = if (showClinicTimer) "▴" else "▾",
                        fontSize = 11.sp,
                        color = WatchTextMuted,
                    )
                }

                if (showClinicTimer) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WatchScoreChip(
                            label = "15s Cryo",
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = { startPreset(15, "LN2 Freeze") },
                        )
                        WatchScoreChip(
                            label = "30s Thaw",
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = { startPreset(30, "LN2 Thaw") },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WatchScoreChip(
                            label = "3m Lido/Epi",
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = { startPreset(180, "Lido Set") },
                        )
                        WatchScoreChip(
                            label = "5m Hold",
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = { startPreset(300, "Pressure Hold") },
                        )
                    }
                    if (remainingSec > 0) {
                        Spacer(Modifier.height(4.dp))
                        WatchScoreChip(
                            label = if (timerRunning) "Stop ($clockText)" else "Clear",
                            bg = WatchBlack,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                timerRunning = false
                                remainingSec = 0
                                activePresetLabel = "Ready"
                            },
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// DECK 2: TODAY'S BRIEFING (CLINIC LEAVE-BY, GUARDRAIL & NEXT EVENT)
// =============================================================================

@Composable
private fun WatchBriefingDeck(
    snapshot: WatchSnapshot,
    isActivePage: Boolean,
    onOpenSideline: () -> Unit = {},
    onOpenClock: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        // v5.2.0: Day-Aware Wrist Organization Banner (Work Shift Day vs Off-Day Driving & Family)
        item {
            WatchCard(
                bgColor = if (snapshot.isClockedIn || snapshot.isScheduledWorkDayToday) WatchForestElevated else WatchSlateSurface,
            ) {
                Text(
                    text = if (snapshot.isClockedIn || snapshot.isScheduledWorkDayToday) {
                        "🏥 WORK SHIFT MODE"
                    } else {
                        "🚗 OFF-DAY DRIVING & FAMILY"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (snapshot.isClockedIn || snapshot.isScheduledWorkDayToday) WatchEmerald else WatchGold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (snapshot.isClockedIn || snapshot.isScheduledWorkDayToday) {
                        "Work Clock prioritized · ${snapshot.nextShiftClinicName.ifBlank { snapshot.activeClinicName }}"
                    } else {
                        "No clinic shift today · Kia Trip, Errands & Family prioritized"
                    },
                    fontSize = 11.sp,
                    color = WatchTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    WatchScoreChip(
                        label = "🏈 Sideline",
                        bg = WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenSideline,
                    )
                    WatchScoreChip(
                        label = "⏱️ Clock",
                        bg = WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenClock,
                    )
                }
            }
        }

        // v5.0.0: Live Kia GPS Drive Telemetry or Parked Kia GPS Pin + 1-Tap Walk-to-Car Wear OS Maps
        if (snapshot.isGpsDriving) {
            item {
                WatchCard(bgColor = WatchForestElevated) {
                    Text(
                        text = "🚗 LIVE KIA GPS DRIVE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = String.format(Locale.US, "%.2f mi · %.0f mph", snapshot.activeGpsDriveMiles, snapshot.activeGpsSpeedMph),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchEmerald,
                    )
                }
            }
        } else if (snapshot.parkedKiaLat != 0.0 || snapshot.parkedKiaLon != 0.0) {
            item {
                var locTick by remember { mutableStateOf(0) }
                val locPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    locTick++
                }

                val walkVector = remember(snapshot.parkedKiaLat, snapshot.parkedKiaLon, locTick) {
                    runCatching {
                        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (!hasFine && !hasCoarse) return@runCatching null
                        val lm = context.getSystemService(android.location.LocationManager::class.java) ?: return@runCatching null
                        val best = listOf(
                            android.location.LocationManager.GPS_PROVIDER,
                            android.location.LocationManager.NETWORK_PROVIDER,
                            android.location.LocationManager.PASSIVE_PROVIDER,
                        ).mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                            .maxByOrNull { it.time }
                            ?: return@runCatching null

                        val earthR = 6_371_000.0
                        val dLat = Math.toRadians(snapshot.parkedKiaLat - best.latitude)
                        val dLon = Math.toRadians(snapshot.parkedKiaLon - best.longitude)
                        val lat1 = Math.toRadians(best.latitude)
                        val lat2 = Math.toRadians(snapshot.parkedKiaLat)
                        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
                            kotlin.math.cos(lat1) * kotlin.math.cos(lat2) * kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
                        val meters = (earthR * 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1.0 - a))).coerceAtLeast(0.0)
                        val yards = kotlin.math.round(meters * 1.09361).toInt()
                        val y = kotlin.math.sin(dLon) * kotlin.math.cos(lat2)
                        val x = kotlin.math.cos(lat1) * kotlin.math.sin(lat2) - kotlin.math.sin(lat1) * kotlin.math.cos(lat2) * kotlin.math.cos(dLon)
                        val bearing = ((Math.toDegrees(kotlin.math.atan2(y, x)) + 360.0) % 360.0)
                        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
                        val dir = dirs[(((bearing + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)]
                        val ringProg = (1.0 - ((meters - 10.0).coerceAtLeast(0.0) / 490.0)).toFloat().coerceIn(0.14f, 1.0f)
                        Triple(yards, dir, ringProg)
                    }.getOrNull()
                }

                WatchCard(bgColor = WatchForestElevated) {
                    Text(
                        text = "🅿️ PARKED · ${snapshot.parkedKiaLabel.ifBlank { "2023 Kia Soul" }.uppercase(Locale.US)}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOf(snapshot.parkedKiaPlace, snapshot.parkedKiaTime12h)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                            .ifBlank { "GPS Pin Saved" },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WatchTextPrimary,
                    )

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val prog = walkVector?.third ?: 0.55f
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = Color(0xFF0C1A13),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = if (walkVector != null) WatchEmerald else WatchGold,
                                    startAngle = -90f,
                                    sweepAngle = 360f * prog,
                                    useCenter = false,
                                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                            Text(
                                text = walkVector?.second ?: "GPS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchGoldSoft,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (walkVector != null) {
                                    "${walkVector.first} yd ${walkVector.second} to Kia"
                                } else {
                                    "Tap to measure distance"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchEmerald,
                            )
                            Text(
                                text = "📍 Refresh Distance Ring",
                                fontSize = 10.sp,
                                color = WatchGoldSoft,
                                modifier = Modifier.clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (hasLoc) {
                                        locTick++
                                    } else {
                                        locPermLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                            )
                                        )
                                    }
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = CircleShape,
                        color = WatchGold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                val walkUri = android.net.Uri.parse("google.navigation:q=${snapshot.parkedKiaLat},${snapshot.parkedKiaLon}&mode=w")
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, walkUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    val geoUri = android.net.Uri.parse("geo:${snapshot.parkedKiaLat},${snapshot.parkedKiaLon}?q=${snapshot.parkedKiaLat},${snapshot.parkedKiaLon}(Parked+Kia)")
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "🧭 Walk to Parked Kia",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchInkDark,
                            )
                        }
                    }
                }
            }
        }

        // Scouting America Weekly Guardrail Capsule
        item {
            WatchCard(
                bgColor = if (snapshot.guardrailAllowed) WatchForestElevated else WatchSlateSurface,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Default.Explore,
                        contentDescription = null,
                        tint = if (snapshot.guardrailAllowed) WatchEmerald else WatchGold,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = snapshot.guardrailShort.uppercase(Locale.US),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (snapshot.guardrailAllowed) WatchEmerald else WatchGold,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = snapshot.guardrailLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchTextPrimary,
                )
            }
        }

        // Next Clinic Commute & Birdsboro 19508 Leave-By Card
        item {
            WatchCard {
                Text(
                    text = "CLINIC COMMUTE · 19508",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchGold,
                )
                Spacer(Modifier.height(3.dp))
                if (snapshot.nextShiftClinicName.isNotBlank()) {
                    Text(
                        text = snapshot.nextShiftClinicName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchTextPrimary,
                    )
                    if (snapshot.nextShiftLeaveBy12h.isNotBlank()) {
                        Text(
                            text = "Leave by ${snapshot.nextShiftLeaveBy12h}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchEmerald,
                        )
                    }
                    val meta = buildString {
                        if (snapshot.nextShiftDateIso.isNotBlank()) append(snapshot.nextShiftDateIso)
                        if (snapshot.nextShiftRoundTripMiles > 0.0) {
                            if (isNotEmpty()) append(" · ")
                            append("${snapshot.nextShiftRoundTripMiles} mi RT")
                        }
                    }
                    if (meta.isNotBlank()) {
                        Text(meta, fontSize = 11.sp, color = WatchTextMuted)
                    }
                    if (snapshot.nextShiftReimbLabel.isNotBlank()) {
                        Text(
                            text = snapshot.nextShiftReimbLabel,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.SansSerif,
                            color = WatchGoldSoft,
                        )
                    }
                } else {
                    Text(
                        text = "No upcoming clinic shift queued",
                        fontSize = 12.sp,
                        color = WatchTextMuted,
                    )
                }
            }
        }

        // v5.9.0 / v6.0.0 (Wave 7 + Wave 8): Wrist Optimal Bedtime, Live Wind-Down Countdown & 4-Item Night Prep
        item {
            val prefsStore = remember(context) {
                context.getSharedPreferences("geist_watch_v59_sleep", android.content.Context.MODE_PRIVATE)
            }
            val todayKey = remember { java.time.LocalDate.now().toString() }
            var sleepHrs by remember {
                mutableStateOf(prefsStore.getFloat("sleep_hrs", 7.5f).toDouble())
            }
            var expandedSleep by remember { mutableStateOf(false) }

            val savedPrepDay = remember { prefsStore.getString("prep_day", "").orEmpty() }
            var prepMask by remember {
                mutableStateOf(if (savedPrepDay == todayKey) prefsStore.getInt("prep_mask", 0) else 0)
            }

            fun togglePrepBit(bit: Int) {
                val next = prepMask xor (1 shl bit)
                prepMask = next
                prefsStore.edit()
                    .putString("prep_day", todayKey)
                    .putInt("prep_mask", next)
                    .apply()
            }

            val prepCount = Integer.bitCount(prepMask and 0x0F)

            val fmt24 = remember { DateTimeFormatter.ofPattern("HH:mm") }
            val fmt12 = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.US) }
            val leaveLocal = remember(snapshot.nextShiftLeaveBy24) {
                runCatching { LocalTime.parse(snapshot.nextShiftLeaveBy24.trim(), fmt24) }
                    .getOrNull()
            }
            val wakeLocal = remember(leaveLocal) {
                leaveLocal?.minusMinutes(45L) ?: LocalTime.of(7, 0)
            }
            val bedLocal = remember(wakeLocal, sleepHrs) {
                wakeLocal.minusMinutes(((sleepHrs * 60.0).toLong() + 15L))
            }
            val windDownLocal = remember(bedLocal) { bedLocal.minusMinutes(30L) }

            val nowMin = remember { LocalTime.now().let { it.hour * 60 + it.minute } }
            val bedMin = bedLocal.hour * 60 + bedLocal.minute
            val minsUntilBed = ((bedMin - nowMin) + 1440) % 1440
            val countdownLabel = when {
                minsUntilBed == 0 || minsUntilBed > 1200 -> "Lights-out window active"
                minsUntilBed <= 30 -> "Wind-down active · Bed in ${minsUntilBed}m"
                else -> "Lights out in ${minsUntilBed / 60}h ${minsUntilBed % 60}m"
            }

            WatchCard(bgColor = WatchForestElevated) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedSleep = !expandedSleep },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (snapshot.nextShiftClinicName.isNotBlank()) {
                                "🌙 BEDTIME · ${snapshot.nextShiftClinicName.uppercase(Locale.US)}"
                            } else {
                                "🌙 RECOVERY BEDTIME"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Bed ${bedLocal.format(fmt12)} · Wake ${wakeLocal.format(fmt12)}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchTextPrimary,
                        )
                        Text(
                            text = "$countdownLabel · Prep $prepCount/4",
                            fontSize = 10.sp,
                            color = if (prepCount == 4) WatchEmerald else WatchTextMuted,
                        )
                    }
                    Text(
                        text = if (expandedSleep) "▲" else "▼",
                        fontSize = 11.sp,
                        color = WatchGoldSoft,
                    )
                }

                if (expandedSleep) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Screens off ${windDownLocal.format(fmt12)} (${String.format(Locale.US, "%.1fh", sleepHrs)} sleep + 45m morning prep)",
                        fontSize = 10.sp,
                        color = WatchTextMuted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(0 to "Scrubs", 1 to "Lunch").forEach { (bit, lbl) ->
                            val done = (prepMask and (1 shl bit)) != 0
                            WatchScoreChip(
                                label = if (done) "✓ $lbl" else lbl,
                                bg = if (done) WatchEmerald else WatchSlateSurface,
                                textColor = if (done) WatchInkDark else WatchTextPrimary,
                                modifier = Modifier.weight(1f),
                                onClick = { togglePrepBit(bit) },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(2 to "Kia Keys", 3 to "Charge").forEach { (bit, lbl) ->
                            val done = (prepMask and (1 shl bit)) != 0
                            WatchScoreChip(
                                label = if (done) "✓ $lbl" else lbl,
                                bg = if (done) WatchEmerald else WatchSlateSurface,
                                textColor = if (done) WatchInkDark else WatchTextPrimary,
                                modifier = Modifier.weight(1f),
                                onClick = { togglePrepBit(bit) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(7.0 to "7.0h", 7.5 to "7.5h", 8.0 to "8.0h").forEach { (hrs, lbl) ->
                            val selected = kotlin.math.abs(sleepHrs - hrs) < 0.05
                            WatchScoreChip(
                                label = lbl,
                                bg = if (selected) WatchGold else WatchSlateSurface,
                                textColor = if (selected) WatchInkDark else WatchTextPrimary,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    sleepHrs = hrs
                                    prefsStore.edit().putFloat("sleep_hrs", hrs.toFloat()).apply()
                                },
                            )
                        }
                    }
                }
            }
        }

        // v6.1.0 (Wave 9): Wrist 1-Tap Quick-Win Time Capsule & Anchor Streak Strip
        item {
            val winPrefs = remember(context) {
                context.getSharedPreferences("geist_watch_v61_wins", android.content.Context.MODE_PRIVATE)
            }
            var totalWristWins by remember { mutableStateOf(winPrefs.getInt("win_count", 0)) }
            var lastWinLabel by remember { mutableStateOf(winPrefs.getString("last_win", "Tap to pin a highlight").orEmpty()) }
            var expandedWins by remember { mutableStateOf(false) }

            fun recordWristWin(tag: String) {
                val nextCount = totalWristWins + 1
                val stamp = "${LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))} · $tag"
                totalWristWins = nextCount
                lastWinLabel = stamp
                winPrefs.edit()
                    .putInt("win_count", nextCount)
                    .putString("last_win", stamp)
                    .apply()
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }

            WatchCard(bgColor = WatchSlateSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedWins = !expandedWins },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "✨ WINS CAPSULE · ${snapshot.currentStreak}D ANCHOR",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGold,
                        )
                        Text(
                            text = "$totalWristWins pinned · $lastWinLabel",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (expandedWins) "▲" else "▼",
                        fontSize = 11.sp,
                        color = WatchGoldSoft,
                    )
                }

                if (expandedWins) {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Kids Win", "Scout Win").forEach { tag ->
                            WatchScoreChip(
                                label = "+ $tag",
                                bg = WatchForestElevated,
                                modifier = Modifier.weight(1f),
                                onClick = { recordWristWin(tag) },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("Clinic Win", "Grateful").forEach { tag ->
                            WatchScoreChip(
                                label = "+ $tag",
                                bg = WatchForestElevated,
                                modifier = Modifier.weight(1f),
                                onClick = { recordWristWin(tag) },
                            )
                        }
                    }
                }
            }
        }

        // v6.2.0 (Wave 10 Capstone): Wrist Purview & Room-Turn Closeout Glance
        item {
            val v62Prefs = remember(context) {
                context.getSharedPreferences("geist_watch_v62_capstone", android.content.Context.MODE_PRIVATE)
            }
            val todayKey = remember { java.time.LocalDate.now().toString() }
            var openChecked by remember { mutableStateOf(v62Prefs.getString("open_day", "") == todayKey) }
            var closeChecked by remember { mutableStateOf(v62Prefs.getString("close_day", "") == todayKey) }

            WatchCard(bgColor = WatchSlateSurface) {
                Text(
                    text = "🧭 PURVIEW · HMC #528 / FRONTIER",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchGold,
                )
                Text(
                    text = if (snapshot.nextEventTitle.isNotBlank()) {
                        snapshot.nextEventTitle
                    } else {
                        "Calendar clean · Strict purview active"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WatchScoreChip(
                        label = if (openChecked) "✓ Open OK" else "Room Open",
                        bg = if (openChecked) WatchEmerald.copy(alpha = 0.28f) else WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            openChecked = !openChecked
                            v62Prefs.edit().putString("open_day", if (openChecked) todayKey else "").apply()
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        },
                    )
                    WatchScoreChip(
                        label = if (closeChecked) "✓ Close OK" else "Room Close",
                        bg = if (closeChecked) WatchEmerald.copy(alpha = 0.28f) else WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            closeChecked = !closeChecked
                            v62Prefs.edit().putString("close_day", if (closeChecked) todayKey else "").apply()
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        },
                    )
                }
            }
        }

        // v6.3.0 (Season 2 Wave 1): Wrist Clinic-Hop Stamp & 30-Minute Haptic Lunch Break Countdown
        item {
            val v63Prefs = remember(context) {
                context.getSharedPreferences("geist_watch_v63_hop_break", android.content.Context.MODE_PRIVATE)
            }
            var hopCount by remember { mutableStateOf(v63Prefs.getInt("hop_count", 0)) }
            var breakEndMs by remember { mutableStateOf(v63Prefs.getLong("break_end_ms", 0L)) }
            var nowTickMs by remember { mutableStateOf(System.currentTimeMillis()) }

            androidx.compose.runtime.LaunchedEffect(breakEndMs) {
                while (breakEndMs > System.currentTimeMillis()) {
                    kotlinx.coroutines.delay(1000L)
                    nowTickMs = System.currentTimeMillis()
                    if (nowTickMs >= breakEndMs) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                }
            }

            val remSec = if (breakEndMs > nowTickMs) ((breakEndMs - nowTickMs) / 1000L).toInt() else 0
            val mm = remSec / 60
            val ss = remSec % 60
            val breakLabel = if (remSec > 0) {
                String.format(java.util.Locale.US, "⏱ %02d:%02d", mm, ss)
            } else {
                "30m Lunch"
            }

            WatchCard(bgColor = WatchSlateSurface) {
                Text(
                    text = "🚗 CLINIC HOP & 30M BREAK",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchGold,
                )
                Text(
                    text = "$hopCount hop(s) stamped · ${if (remSec > 0) "Lunch running" else "Break ready"}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchTextPrimary,
                )
                Spacer(Modifier.height(5.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WatchScoreChip(
                        label = "+ Clinic Hop",
                        bg = WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            hopCount += 1
                            v63Prefs.edit().putInt("hop_count", hopCount).apply()
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        },
                    )
                    WatchScoreChip(
                        label = breakLabel,
                        bg = if (remSec > 0) WatchEmerald.copy(alpha = 0.28f) else WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (remSec > 0) {
                                breakEndMs = 0L
                            } else {
                                breakEndMs = System.currentTimeMillis() + 30L * 60_000L
                                nowTickMs = System.currentTimeMillis()
                            }
                            v63Prefs.edit().putLong("break_end_ms", breakEndMs).apply()
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        },
                    )
                }
            }
        }

        // v6.4.0 (Season 2 Wave 2): Wrist OT / Float Pay Quick-Glance & School Half-Day Bell Pill
        item {
            val v64Prefs = remember(context) {
                context.getSharedPreferences("geist_watch_v64_ot_school", android.content.Context.MODE_PRIVATE)
            }
            var extraOtHrs by remember { mutableStateOf(v64Prefs.getInt("extra_ot_hrs", 0)) }
            var halfDayBell by remember { mutableStateOf(v64Prefs.getBoolean("half_day_bell", false)) }
            val otGrossBonus = extraOtHrs * 32.94 // $21.96 * 1.5 = $32.94/hr OT

            WatchCard(bgColor = WatchSlateSurface) {
                Text(
                    text = "💵 OT & 19508 SCHOOL BELL",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchGold,
                )
                Text(
                    text = String.format(
                        java.util.Locale.US,
                        "+%dh OT (+$%.2f) · %s",
                        extraOtHrs,
                        otGrossBonus,
                        if (halfDayBell) "11:30 Half-Day" else "Normal Bell",
                    ),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchTextPrimary,
                )
                Spacer(Modifier.height(5.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WatchScoreChip(
                        label = "+1h OT",
                        bg = WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            extraOtHrs = (extraOtHrs + 1) % 13
                            v64Prefs.edit().putInt("extra_ot_hrs", extraOtHrs).apply()
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        },
                    )
                    WatchScoreChip(
                        label = if (halfDayBell) "🎒 Half-Day" else "🎒 Bell OK",
                        bg = if (halfDayBell) WatchGold.copy(alpha = 0.28f) else WatchForestElevated,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            halfDayBell = !halfDayBell
                            v64Prefs.edit().putBoolean("half_day_bell", halfDayBell).apply()
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        },
                    )
                }
            }
        }

        // Next Calendar Event & Weather
        if (snapshot.nextEventTitle.isNotBlank() || snapshot.weatherSummary.isNotBlank()) {
            item {
                WatchCard(bgColor = WatchSlateSurface) {
                    if (snapshot.nextEventTitle.isNotBlank()) {
                        Text(
                            text = "NEXT UP",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchEmerald,
                        )
                        Text(
                            text = snapshot.nextEventTitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (snapshot.nextEventTimeLabel.isNotBlank()) {
                            Text(snapshot.nextEventTimeLabel, fontSize = 11.sp, color = WatchTextMuted)
                        }
                    }
                    if (snapshot.weatherSummary.isNotBlank()) {
                        if (snapshot.nextEventTitle.isNotBlank()) Spacer(Modifier.height(4.dp))
                        Text(
                            text = snapshot.weatherSummary,
                            fontSize = 11.sp,
                            color = WatchGoldSoft,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// DECK 3: WRIST SIDELINE SCOREKEEPER (BICYFL FOOTBALL + CHASE / AUBREE DIAMOND)
// =============================================================================

@Composable
private fun WatchSidelineDeck(
    sideline: WatchSidelineState,
    isActivePage: Boolean,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var feedbackMsg by remember { mutableStateOf("") }

    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        // Mode Toggle Pill: BICYFL Football vs Diamond Pitch Counter
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(WatchSlateSurface)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val isFb = sideline.sportMode == "bicyfl"
                WatchMiniTabPill(
                    label = "Football",
                    selected = isFb,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        feedbackMsg = ""
                        WatchLocalStore.updateSideline(context) { it.copy(sportMode = "bicyfl") }
                    },
                )
                WatchMiniTabPill(
                    label = "Diamond",
                    selected = !isFb,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        feedbackMsg = ""
                        WatchLocalStore.updateSideline(context) { it.copy(sportMode = "diamond") }
                    },
                )
            }
        }

        if (sideline.sportMode == "bicyfl") {
            // Scoreboard Header
            item {
                WatchCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text("HOME", fontSize = 10.sp, color = WatchEmerald, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = sideline.homeScore.toString(),
                                fontSize = 24.sp,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "TO ${"●".repeat(sideline.homeTimeouts)}${"○".repeat((3 - sideline.homeTimeouts).coerceAtLeast(0))}",
                                fontSize = 9.sp,
                                color = WatchTextMuted,
                                modifier = Modifier.clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    WatchLocalStore.updateSideline(context) {
                                        it.copy(homeTimeouts = if (it.homeTimeouts <= 0) 3 else it.homeTimeouts - 1)
                                    }
                                },
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = WatchSlateSurface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        WatchLocalStore.updateSideline(context) {
                                            it.copy(quarterIdx = (it.quarterIdx + 1) % 5)
                                        }
                                    },
                            ) {
                                Text(
                                    text = sideline.quarterLabel(),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WatchGold,
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${sideline.downLabel()} Dn",
                                fontSize = 10.sp,
                                color = WatchTextMuted,
                                modifier = Modifier.clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    WatchLocalStore.updateSideline(context) {
                                        it.copy(down = if (it.down >= 4) 1 else it.down + 1)
                                    }
                                },
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text("AWAY", fontSize = 10.sp, color = WatchGold, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = sideline.awayScore.toString(),
                                fontSize = 24.sp,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "TO ${"●".repeat(sideline.awayTimeouts)}${"○".repeat((3 - sideline.awayTimeouts).coerceAtLeast(0))}",
                                fontSize = 9.sp,
                                color = WatchTextMuted,
                                modifier = Modifier.clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    WatchLocalStore.updateSideline(context) {
                                        it.copy(awayTimeouts = if (it.awayTimeouts <= 0) 3 else it.awayTimeouts - 1)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Home Scoring Row (+6 TD, +1 PAT, +2 2PT/Safety, +3 FG, -1)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(6 to "H+6", 1 to "H+1", 2 to "H+2", 3 to "H+3", -1 to "H-1").forEach { (pts, lbl) ->
                        WatchScoreChip(
                            label = lbl,
                            bg = WatchForestElevated,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                WatchLocalStore.updateSideline(context) {
                                    it.copy(homeScore = (it.homeScore + pts).coerceAtLeast(0))
                                }
                            },
                        )
                    }
                }
            }

            // Away Scoring Row (+6 TD, +1 PAT, +2 2PT/Safety, +3 FG, -1)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(6 to "A+6", 1 to "A+1", 2 to "A+2", 3 to "A+3", -1 to "A-1").forEach { (pts, lbl) ->
                        WatchScoreChip(
                            label = lbl,
                            bg = WatchSlateSurface,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                WatchLocalStore.updateSideline(context) {
                                    it.copy(awayScore = (it.awayScore + pts).coerceAtLeast(0))
                                }
                            },
                        )
                    }
                }
            }
        } else {
            // Chase Baseball / Aubree Softball Wrist Pitch & Run Counter
            item {
                Surface(
                    shape = CircleShape,
                    color = WatchForestElevated,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            WatchLocalStore.updateSideline(context) {
                                it.copy(playerLane = if (it.playerLane == "chase") "aubree" else "chase")
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Default.SportsBaseball,
                            contentDescription = null,
                            tint = WatchGold,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = if (sideline.playerLane == "aubree") "Aubree · Softball ▾" else "Chase · Baseball ▾",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            item {
                WatchCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Us ${sideline.ourRuns} – ${sideline.oppRuns}",
                            fontSize = 14.sp,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchTextPrimary,
                        )
                        Text(
                            text = "Inn ${sideline.inning}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGold,
                            modifier = Modifier.clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                WatchLocalStore.updateSideline(context) { it.copy(inning = it.inning + 1) }
                            },
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Pitches: ${sideline.pitchCount}  |  B${sideline.balls} S${sideline.strikes} O${sideline.outs}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        color = WatchEmerald,
                    )
                }
            }

            // Big Thumb Ball / Strike Counter
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WatchScoreChip(
                        label = "+ BALL",
                        bg = WatchForestElevated,
                        modifier = Modifier.weight(1f).height(38.dp),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            WatchLocalStore.updateSideline(context) {
                                val nextBalls = if (it.balls >= 3) 0 else it.balls + 1
                                val nextStrikes = if (it.balls >= 3) 0 else it.strikes
                                it.copy(
                                    pitchCount = it.pitchCount + 1,
                                    balls = nextBalls,
                                    strikes = nextStrikes,
                                )
                            }
                        },
                    )
                    WatchScoreChip(
                        label = "+ STRIKE",
                        bg = WatchGold,
                        textColor = WatchInkDark,
                        modifier = Modifier.weight(1f).height(38.dp),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            WatchLocalStore.updateSideline(context) {
                                if (it.strikes >= 2) {
                                    it.copy(
                                        pitchCount = it.pitchCount + 1,
                                        balls = 0,
                                        strikes = 0,
                                        outs = if (it.outs >= 2) 0 else it.outs + 1,
                                    )
                                } else {
                                    it.copy(
                                        pitchCount = it.pitchCount + 1,
                                        strikes = it.strikes + 1,
                                    )
                                }
                            }
                        },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    WatchScoreChip(
                        label = "+Us Run",
                        bg = WatchSlateSurface,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            WatchLocalStore.updateSideline(context) { it.copy(ourRuns = it.ourRuns + 1) }
                        },
                    )
                    WatchScoreChip(
                        label = "+Opp",
                        bg = WatchSlateSurface,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            WatchLocalStore.updateSideline(context) { it.copy(oppRuns = it.oppRuns + 1) }
                        },
                    )
                    WatchScoreChip(
                        label = "Inn+1",
                        bg = WatchSlateSurface,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            WatchLocalStore.updateSideline(context) { it.copy(inning = it.inning + 1, outs = 0, balls = 0, strikes = 0) }
                        },
                    )
                }
            }
        }

        // Save Recap to Phone + Archive Final + Reset Row (Wave 10.5)
        item {
            val vaultPrefs = remember(context) {
                context.applicationContext.getSharedPreferences("geist_watch_game_vault", android.content.Context.MODE_PRIVATE)
            }
            var archivedPipe by remember {
                mutableStateOf(vaultPrefs.getString("archived_games_pipe", "").orEmpty())
            }
            val archivedLines = remember(archivedPipe) {
                archivedPipe.split("||").filter { it.isNotBlank() }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WatchGold,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                val stamp = java.time.LocalDate.now().toString().takeLast(5)
                                val line = if (sideline.sportMode == "bicyfl") {
                                    "🏈 $stamp BICYFL ${sideline.homeScore}-${sideline.awayScore}"
                                } else {
                                    "⚾ $stamp ${sideline.playerLane.uppercase(Locale.US)} ${sideline.ourRuns}-${sideline.oppRuns}"
                                }
                                val nextList = (listOf(line) + archivedLines).take(5)
                                val encoded = nextList.joinToString("||")
                                vaultPrefs.edit().putString("archived_games_pipe", encoded).apply()
                                archivedPipe = encoded
                                WatchLocalStore.beamSidelineRecapToPhone(context) { msg ->
                                    feedbackMsg = "Archived & $msg"
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Archive & Beam",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WatchInkDark,
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = WatchSlateSurface,
                        modifier = Modifier
                            .weight(0.75f)
                            .height(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                feedbackMsg = ""
                                WatchLocalStore.updateSideline(context) { cur ->
                                    WatchSidelineState(sportMode = cur.sportMode, playerLane = cur.playerLane)
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Reset", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WatchTextMuted)
                        }
                    }
                }

                if (archivedLines.isNotEmpty()) {
                    WatchCard(bgColor = WatchSlateSurface) {
                        Text(
                            text = "SEASON VAULT (${archivedLines.size})",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchGold,
                        )
                        archivedLines.take(3).forEach { entry ->
                            Text(
                                text = entry,
                                fontSize = 10.sp,
                                color = WatchTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        if (feedbackMsg.isNotBlank()) {
            item {
                Text(
                    text = feedbackMsg,
                    fontSize = 10.sp,
                    color = WatchEmerald,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// =============================================================================
// DECK 4: QUICK CHECKLIST & ANCHOR JOURNAL STREAK GLANCE
// =============================================================================

@Composable
private fun WatchChecklistDeck(
    snapshot: WatchSnapshot,
    isActivePage: Boolean,
) {
    val context = LocalContext.current
    val view = LocalView.current

    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        // Morning & Evening Anchor Streak Badge
        item {
            WatchCard(bgColor = WatchForestElevated) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = WatchGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${snapshot.currentStreak}d Anchor Streak",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WatchTextPrimary,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "AM ${if (snapshot.morningDoneToday) "✓" else "○"}  ·  PM ${if (snapshot.eveningDoneToday) "✓" else "○"}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.SansSerif,
                    color = WatchEmerald,
                )
            }
        }

        if (snapshot.checklist.isEmpty()) {
            item {
                WatchCard(bgColor = WatchSlateSurface) {
                    Text(
                        text = "All clear! Sync with your Pixel phone to pull active Family & Scout checklists.",
                        fontSize = 11.sp,
                        color = WatchTextMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            items(snapshot.checklist, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (item.completed) Color(0xFF0E1813) else WatchSlateSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            WatchLocalStore.toggleChecklistItem(context, item.id)
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (item.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (item.completed) WatchEmerald else WatchGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (item.completed) WatchTextMuted else WatchTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.lane.uppercase(Locale.US),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchGoldSoft,
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// DECK 5: PIXEL PHONE SYNC & CLINIC LOCATION PICKER
// =============================================================================

@Composable
private fun WatchSyncAndClinicsDeck(
    snapshot: WatchSnapshot,
    selectedClinicId: String,
    connectionStatus: String,
    isActivePage: Boolean,
    onPickedClinic: (String) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current

    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        item {
            WatchCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Default.Sync,
                        contentDescription = null,
                        tint = WatchEmerald,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "PIXEL WATCH 4 SYNC",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchEmerald,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = connectionStatus,
                    fontSize = 11.sp,
                    color = WatchTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = snapshot.syncLabel,
                    fontSize = 10.sp,
                    color = WatchTextMuted,
                )
                Spacer(Modifier.height(7.dp))
                WatchPrimaryPillButton(
                    text = "Sync with Pixel",
                    bgColor = WatchGold,
                    textColor = WatchInkDark,
                    icon = Icons.Default.Refresh,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        WatchLocalStore.requestFreshSyncFromPhone(context)
                    },
                )
            }
        }

        // Built-In Wrist OTA Auto-Updater Card (Direct GitHub HTTPS + Phone Wi-Fi Relay)
        item {
            val otaState by WatchOtaUpdater.state.collectAsState()
            WatchCard(bgColor = if (otaState.isNewerAvailable) WatchForestElevated else WatchSlateSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "WRIST OTA UPDATER",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (otaState.isNewerAvailable) WatchGold else WatchEmerald,
                    )
                    Text(
                        text = "v${otaState.currentVersion}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = WatchTextMuted,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = otaState.statusText,
                    fontSize = 11.sp,
                    color = WatchTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (otaState.downloading || otaState.installing) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (otaState.downloadProgress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = WatchGold,
                        trackColor = WatchBlack.copy(alpha = 0.45f),
                    )
                }
                Spacer(Modifier.height(7.dp))
                if (otaState.isNewerAvailable) {
                    WatchPrimaryPillButton(
                        text = when {
                            otaState.downloading -> "Downloading ${otaState.downloadProgress}%…"
                            otaState.installing -> "Installing…"
                            otaState.needsInstallPermission -> "1. Allow Unknown Apps"
                            else -> "Update to v${otaState.latestVersion}"
                        },
                        bgColor = WatchEmerald,
                        textColor = WatchInkDark,
                        icon = Icons.Default.CheckCircle,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            WatchOtaUpdater.downloadAndInstallOnWrist(context)
                        },
                    )
                    Spacer(Modifier.height(5.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    WatchScoreChip(
                        label = if (otaState.checking) "Checking…" else "Check OTA",
                        bg = WatchForestSurface,
                        textColor = WatchGold,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            WatchOtaUpdater.checkForUpdateAsync(context, silent = false)
                        },
                    )
                    if (otaState.needsInstallPermission) {
                        WatchScoreChip(
                            label = "Perm",
                            bg = WatchForestSurface,
                            textColor = WatchTextPrimary,
                            modifier = Modifier.weight(0.75f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                WatchOtaUpdater.openUnknownSourcesPermissionScreen(context)
                            },
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "SELECT SHIFT CLINIC",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WatchGold,
            )
        }

        items(snapshot.clinics, key = { it.id }) { clinic ->
            val isSelected = clinic.id == selectedClinicId
            Surface(
                shape = CircleShape,
                color = if (isSelected) WatchForestElevated else WatchSlateSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .then(
                        if (isSelected) Modifier.border(1.dp, WatchGold, CircleShape) else Modifier
                    )
                    .clickable { onPickedClinic(clinic.id) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = clinic.name,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = WatchTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (clinic.oneWayMiles > 0.0) {
                            Text(
                                text = "${clinic.oneWayMiles * 2.0} mi RT · ${if (clinic.reimbursable) "Reimb" else "$0 Local"}",
                                fontSize = 9.sp,
                                color = WatchTextMuted,
                            )
                        }
                    }
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = WatchGold,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// REUSABLE ROUND WATCH STADIUM COMPONENTS
// =============================================================================

@Composable
private fun WatchCard(
    bgColor: Color = WatchForestSurface,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun WatchPrimaryPillButton(
    text: String,
    bgColor: Color,
    textColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textColor,
            )
        }
    }
}

@Composable
private fun WatchMiniTabPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) WatchGold else Color.Transparent,
        modifier = modifier
            .height(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) WatchInkDark else WatchTextMuted,
            )
        }
    }
}

@Composable
private fun WatchScoreChip(
    label: String,
    bg: Color,
    modifier: Modifier = Modifier,
    textColor: Color = WatchTextPrimary,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = modifier
            .height(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textColor,
            )
        }
    }
}

@Composable
private fun WatchScoutCampDeck(
    snapshot: WatchSnapshot,
    isActivePage: Boolean,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences("geist_watch_scout_camp", android.content.Context.MODE_PRIVATE)
    }
    var scoutKey by remember { mutableStateOf("aubree") }
    var tentNights by remember(scoutKey) {
        mutableStateOf(prefs.getInt("${scoutKey}_tent", 0))
    }
    var trailMiles by remember(scoutKey) {
        mutableStateOf(prefs.getFloat("${scoutKey}_miles", 0f))
    }
    var serviceHours by remember(scoutKey) {
        mutableStateOf(prefs.getFloat("${scoutKey}_svc", 0f))
    }
    var earnedMbCount by remember(scoutKey) {
        mutableStateOf(prefs.getInt("${scoutKey}_mbs", 0))
    }
    val rankCycle = remember { listOf("Unranked", "Scout", "Tenderfoot", "2nd Class", "1st Class", "Star", "Life", "Eagle") }
    var rankIdx by remember(scoutKey) {
        mutableStateOf(prefs.getInt("${scoutKey}_rank_idx", 0).coerceIn(0, rankCycle.lastIndex))
    }

    // Wave 10.7: 60-Second Personal Fitness & Athletics Benchmark Wrist Timer
    var fitRunning by remember { mutableStateOf(false) }
    var fitSecondsLeft by remember { mutableStateOf(60) }
    var fitReps by remember { mutableStateOf(0) }

    LaunchedEffect(fitRunning) {
        while (fitRunning) {
            kotlinx.coroutines.delay(1000L)
            if (fitSecondsLeft > 1) {
                fitSecondsLeft -= 1
            } else {
                fitSecondsLeft = 0
                fitRunning = false
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
        }
    }

    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(WatchSlateSurface)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WatchMiniTabPill(
                    label = "Aubree (Star)",
                    selected = scoutKey == "aubree",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scoutKey = "aubree"
                    },
                )
                WatchMiniTabPill(
                    label = "Chase",
                    selected = scoutKey == "chase",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        scoutKey = "chase"
                    },
                )
            }
        }

        // Wave 11: Wrist Scoutbook Rank & Merit Badge Counter
        item {
            WatchCard(bgColor = WatchSlateSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                rankIdx = (rankIdx + 1) % rankCycle.size
                                prefs.edit().putInt("${scoutKey}_rank_idx", rankIdx).apply()
                            }
                    ) {
                        Text("SCOUTBOOK RANK", fontSize = 8.sp, color = WatchGold, fontWeight = FontWeight.ExtraBold)
                        Text(rankCycle[rankIdx], fontSize = 13.sp, color = WatchTextPrimary, fontWeight = FontWeight.ExtraBold)
                    }
                    WatchScoreChip(
                        label = "$earnedMbCount/21 MB +1",
                        bg = WatchForestElevated,
                        textColor = WatchEmerald,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            earnedMbCount += 1
                            prefs.edit().putInt("${scoutKey}_mbs", earnedMbCount).apply()
                        },
                    )
                }
            }
        }

        item {
            WatchCard(bgColor = WatchForestElevated) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (tentNights >= 15) "OA 15-NT ✓" else "$tentNights/15 OA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (tentNights >= 15) WatchEmerald else WatchGold,
                    )
                    Text(
                        text = snapshot.guardrailShort,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (snapshot.guardrailAllowed) WatchEmerald else WatchCoral,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$tentNights/20", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = WatchEmerald)
                        Text("TENT NTS", fontSize = 8.sp, color = WatchTextMuted)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(String.format(Locale.US, "%.1f", trailMiles), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = WatchGold)
                        Text("TRAIL MI", fontSize = 8.sp, color = WatchTextMuted)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(String.format(Locale.US, "%.1fh", serviceHours), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = WatchTextPrimary)
                        Text("SERVICE", fontSize = 8.sp, color = WatchTextMuted)
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (tentNights / 20f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = WatchEmerald,
                    trackColor = WatchBlack.copy(alpha = 0.45f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                WatchScoreChip(
                    label = "+1 Tent",
                    bg = WatchEmerald,
                    textColor = WatchInkDark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        tentNights += 1
                        prefs.edit().putInt("${scoutKey}_tent", tentNights).apply()
                    },
                )
                WatchScoreChip(
                    label = "+3 Mi",
                    bg = WatchGold,
                    textColor = WatchInkDark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        trailMiles += 3f
                        prefs.edit().putFloat("${scoutKey}_miles", trailMiles).apply()
                    },
                )
                WatchScoreChip(
                    label = "+1h Svc",
                    bg = WatchForestSurface,
                    textColor = WatchTextPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        serviceHours += 1f
                        prefs.edit().putFloat("${scoutKey}_svc", serviceHours).apply()
                    },
                )
            }
        }

        // Wave 10.7: 60s Personal Fitness & Athletics Benchmark Timer on Wrist
        item {
            WatchCard(bgColor = WatchSlateSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "60s FITNESS TEST",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGold,
                    )
                    Text(
                        text = "${fitSecondsLeft}s · $fitReps reps",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchTextPrimary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    WatchScoreChip(
                        label = if (fitRunning) "Pause" else "Start",
                        bg = WatchGold,
                        textColor = WatchInkDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            if (!fitRunning && fitSecondsLeft == 0) fitSecondsLeft = 60
                            fitRunning = !fitRunning
                        },
                    )
                    WatchScoreChip(
                        label = "+1 Rep",
                        bg = WatchEmerald,
                        textColor = WatchInkDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            fitReps += 1
                        },
                    )
                    WatchScoreChip(
                        label = "Clr",
                        bg = WatchForestSurface,
                        textColor = WatchTextMuted,
                        modifier = Modifier.weight(0.7f),
                        onClick = {
                            fitRunning = false
                            fitSecondsLeft = 60
                            fitReps = 0
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchPs5CouchScoreDeck(
    isActivePage: Boolean,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember(context) {
        context.getSharedPreferences("geist_watch_ps5_couch_v70", android.content.Context.MODE_PRIVATE)
    }
    val games = remember { listOf("CFB 27", "Madden 27", "MLB 26", "NBA 2K", "EA NHL") }

    var gameTitle by remember { mutableStateOf(prefs.getString("game", "CFB 27") ?: "CFB 27") }
    var myScore by remember { mutableStateOf(prefs.getInt("myScore", 0)) }
    var oppScore by remember { mutableStateOf(prefs.getInt("oppScore", 0)) }
    var period by remember { mutableStateOf(prefs.getString("period", "Q4") ?: "Q4") }
    var secLeft by remember { mutableStateOf(prefs.getInt("secLeft", 105)) }
    var oppTo by remember { mutableStateOf(prefs.getInt("oppTo", 1)) }

    fun persistPs5() {
        prefs.edit()
            .putString("game", gameTitle)
            .putInt("myScore", myScore)
            .putInt("oppScore", oppScore)
            .putString("period", period)
            .putInt("secLeft", secLeft)
            .putInt("oppTo", oppTo)
            .apply()
    }

    val isFootball = gameTitle.contains("CFB") || gameTitle.contains("Madden")
    val pointsRow = when {
        isFootball -> listOf(7, 3, 2, 1)
        gameTitle.contains("NBA") -> listOf(3, 2, 1)
        else -> listOf(1, 2, 4)
    }

    val kneelVerdict = remember(gameTitle, myScore, oppScore, secLeft, oppTo, period) {
        if (!isFootball) {
            val diff = myScore - oppScore
            when {
                diff > 0 -> "🟢 Up +$diff ($period)"
                diff == 0 -> "🟡 Tied $myScore-$oppScore ($period)"
                else -> "🔴 Trail $diff ($period)"
            }
        } else if (myScore <= oppScore) {
            "🔴 Trail/Tied · 2-Min Drill"
        } else {
            var burned = 0
            var remTo = oppTo.coerceIn(0, 3)
            var kneels = 0
            for (k in 1..3) {
                kneels = k
                burned += 2
                if (burned >= secLeft) break
                if (remTo > 0) remTo -= 1 else burned += 40
                if (burned >= secLeft) break
            }
            if (burned >= secLeft) "🟢 KNEEL OUT 0:00 (${kneels}x)" else "🟡 NEED 1ST DOWN (${secLeft - burned}s left)"
        }
    }

    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        item {
            WatchCard(bgColor = Color(0xFF132238)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "🎮 $gameTitle",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGold,
                        modifier = Modifier.clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            val nextIdx = (games.indexOf(gameTitle) + 1) % games.size
                            gameTitle = games[nextIdx]
                            period = if (gameTitle.contains("MLB")) "1st" else if (gameTitle.contains("NHL")) "P1" else "Q1"
                            persistPs5()
                        },
                    )
                    Text(
                        text = period,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchEmerald,
                        modifier = Modifier.clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            val seq = if (gameTitle.contains("MLB")) {
                                listOf("1st", "2nd", "3rd", "4th", "5th", "6th", "7th", "8th", "9th", "Ext")
                            } else if (gameTitle.contains("NHL")) {
                                listOf("P1", "P2", "P3", "OT")
                            } else {
                                listOf("Q1", "Q2", "Q3", "Q4", "OT")
                            }
                            period = seq[(seq.indexOf(period) + 1) % seq.size]
                            persistPs5()
                        },
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "$myScore  —  $oppScore",
                    fontSize = 24.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = kneelVerdict,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchGoldSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            WatchCard(bgColor = WatchForestSurface) {
                Text("YOU (+SCORE)", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = WatchGold)
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    pointsRow.forEach { pts ->
                        WatchScoreChip(
                            label = "+$pts",
                            bg = WatchGold,
                            textColor = WatchInkDark,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                myScore += pts
                                persistPs5()
                            },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("RIVAL (+SCORE)", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = WatchTextMuted)
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    pointsRow.forEach { pts ->
                        WatchScoreChip(
                            label = "+$pts",
                            bg = WatchSlateSurface,
                            textColor = WatchTextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                oppScore += pts
                                persistPs5()
                            },
                        )
                    }
                }
            }
        }

        if (isFootball) {
            item {
                WatchCard(bgColor = WatchSlateSurface) {
                    val fmtClock = String.format(Locale.US, "%d:%02d", secLeft / 60, secLeft % 60)
                    Text(
                        text = "2-MIN KNEEL LAB · $fmtClock · ${oppTo} TO",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGold,
                    )
                    Spacer(Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        WatchScoreChip(
                            label = "-15s",
                            bg = WatchForestSurface,
                            textColor = WatchTextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                secLeft = (secLeft - 15).coerceAtLeast(5)
                                persistPs5()
                            },
                        )
                        WatchScoreChip(
                            label = "+15s",
                            bg = WatchForestSurface,
                            textColor = WatchTextPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                secLeft = (secLeft + 15).coerceAtMost(300)
                                persistPs5()
                            },
                        )
                        WatchScoreChip(
                            label = "TO:$oppTo",
                            bg = WatchEmerald,
                            textColor = WatchInkDark,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                oppTo = (oppTo + 1) % 4
                                persistPs5()
                            },
                        )
                    }
                }
            }
        }

        item {
            WatchPrimaryPillButton(
                text = "Reset Couch Match",
                bgColor = WatchSlateSurface,
                textColor = WatchCoral,
                icon = Icons.Default.Refresh,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    myScore = 0
                    oppScore = 0
                    secLeft = 105
                    oppTo = 1
                    persistPs5()
                },
            )
        }
    }
}

@Composable
private fun WatchMultiPageCarouselDeck(
    snapshot: WatchSnapshot,
    nowEpochMs: Long,
    isActivePage: Boolean,
    onOpenFullClock: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var parkedToast by remember { mutableStateOf("") }
    val topPinnedTask = snapshot.checklist.firstOrNull { !it.completed } ?: snapshot.checklist.firstOrNull()

    RotaryWatchLazyColumn(isActivePage = isActivePage) {
        // Card 1: Shift Clock Glance
        item {
            WatchCard(bgColor = WatchForestElevated) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "1/4 · SHIFT CLOCK",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGold,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fh wk", snapshot.weekTotalHours(nowEpochMs)),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = WatchEmerald,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (snapshot.isClockedIn) {
                        "${if (snapshot.isOnBreak) "⏸ BREAK" else "● IN"} · ${snapshot.activeClinicName}"
                    } else if (snapshot.nextShiftClinicName.isNotBlank()) {
                        "Next: ${snapshot.nextShiftClinicName}"
                    } else {
                        "Off Clock · Ready"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (snapshot.isClockedIn) {
                        WatchFormatters.formatHhMmSs(snapshot.activeNetSeconds(nowEpochMs))
                    } else if (snapshot.nextShiftLeaveBy12h.isNotBlank()) {
                        "Leave by ${snapshot.nextShiftLeaveBy12h}"
                    } else {
                        "Tap below to open Time Clock"
                    },
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = WatchGoldSoft,
                )
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    WatchScoreChip(
                        label = if (snapshot.isClockedIn) (if (snapshot.isOnBreak) "End Brk" else "Break") else "Clock In",
                        bg = WatchGold,
                        textColor = WatchInkDark,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            if (snapshot.isClockedIn) {
                                WatchLocalStore.toggleBreak(context)
                            } else {
                                WatchLocalStore.clockIn(context)
                            }
                        },
                    )
                    WatchScoreChip(
                        label = "Clock →",
                        bg = WatchSlateSurface,
                        textColor = WatchTextPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFullClock,
                    )
                }
            }
        }

        // Card 2: Next Event & Frontier / Hawk Mountain #528 Guardrail
        item {
            WatchCard(bgColor = WatchForestSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "2/4 · NEXT EVENT",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WatchGold,
                    )
                    Text(
                        text = snapshot.guardrailShort,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (snapshot.guardrailAllowed) WatchEmerald else WatchGoldSoft,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = snapshot.nextEventTitle.ifBlank { snapshot.guardrailLabel },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (snapshot.nextEventTimeLabel.isNotBlank()) {
                    Text(
                        text = snapshot.nextEventTimeLabel,
                        fontSize = 10.sp,
                        color = WatchTextMuted,
                    )
                }
            }
        }

        // Card 3: Family Pin w/ 1-Tap Checkoff
        item {
            WatchCard(bgColor = WatchSlateSurface) {
                Text(
                    text = "3/4 · FAMILY PIN",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchGold,
                )
                Spacer(Modifier.height(3.dp))
                if (topPinnedTask != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                WatchLocalStore.toggleChecklistItem(context, topPinnedTask.id)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (topPinnedTask.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (topPinnedTask.completed) WatchEmerald else WatchGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Column {
                            Text(
                                text = topPinnedTask.title,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = WatchTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Lane: ${topPinnedTask.lane.uppercase(Locale.US)} · Tap to toggle",
                                fontSize = 9.sp,
                                color = WatchTextMuted,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "All Family Hub items caught up!",
                        fontSize = 11.sp,
                        color = WatchTextMuted,
                    )
                }
            }
        }

        // Card 4: Quick Car Parked Pin (Beams straight to Pixel v50LastParkedKiaJson)
        item {
            WatchCard(bgColor = WatchForestSurface) {
                Text(
                    text = "4/4 · QUICK KIA PARKED PIN",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WatchGold,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (snapshot.parkedKiaPlace.isNotBlank()) {
                        "🅿️ ${snapshot.parkedKiaPlace} (${snapshot.parkedKiaTime12h.ifBlank { "Pinned" }})"
                    } else {
                        "Tap a spot below to stamp Parked Kia:"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WatchTextPrimary,
                )
                Spacer(Modifier.height(5.dp))
                val spotsRow1 = listOf("Clinic Lot", "Ballfield")
                val spotsRow2 = listOf("HMSR #528", "Garage L2")
                listOf(spotsRow1, spotsRow2).forEach { rowSpots ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowSpots.forEach { spot ->
                            WatchScoreChip(
                                label = spot,
                                bg = if (snapshot.parkedKiaPlace == spot) WatchEmerald else WatchSlateSurface,
                                textColor = if (snapshot.parkedKiaPlace == spot) WatchInkDark else WatchTextPrimary,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    WatchLocalStore.stampParkedKiaFromWrist(context, spot) { msg ->
                                        parkedToast = msg
                                    }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                if (parkedToast.isNotBlank()) {
                    Text(
                        text = parkedToast,
                        fontSize = 9.sp,
                        color = WatchEmerald,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}




