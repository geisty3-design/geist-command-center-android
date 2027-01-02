package com.geist.commandcenter.wearapp.store

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.geist.commandcenter.wearapp.R
import com.geist.commandcenter.wearapp.WatchClockActionReceiver
import com.geist.commandcenter.wearapp.WatchMainActivity
import com.geist.commandcenter.wearapp.model.WatchActionCommand
import com.geist.commandcenter.wearapp.model.WatchFormatters
import com.geist.commandcenter.wearapp.model.WatchSidelineState
import com.geist.commandcenter.wearapp.model.WatchSnapshot
import com.geist.commandcenter.wearapp.sync.WatchPlatformBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

object WatchLocalStore {
    private const val PREFS_NAME = "geist_pixel_watch_store"
    private const val KEY_SNAPSHOT = "watch_snapshot_json"
    private const val KEY_SIDELINE = "watch_sideline_json"
    private const val KEY_SELECTED_CLINIC = "selected_clinic_id"

    const val WATCH_NOTIF_CHANNEL = "geist_watch_active_shift"
    const val WATCH_NOTIF_ID = 9494

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow(WatchSnapshot())
    val snapshot: StateFlow<WatchSnapshot> = _snapshot.asStateFlow()

    private val _sideline = MutableStateFlow(WatchSidelineState())
    val sideline: StateFlow<WatchSidelineState> = _sideline.asStateFlow()

    private val _selectedClinicId = MutableStateFlow("exeter")
    val selectedClinicId: StateFlow<String> = _selectedClinicId.asStateFlow()

    private val _connectionStatus = MutableStateFlow("Ready · Standalone + Pixel Sync")
    val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

    private val _recentVoiceRoutes = MutableStateFlow<List<String>>(emptyList())
    val recentVoiceRoutes: StateFlow<List<String>> = _recentVoiceRoutes.asStateFlow()

    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val snapRaw = prefs.getString(KEY_SNAPSHOT, "").orEmpty()
            val sideRaw = prefs.getString(KEY_SIDELINE, "").orEmpty()
            val routesRaw = prefs.getString("recent_voice_routes", "").orEmpty()
            val parsedSnap = WatchSnapshot.fromJson(snapRaw)
            _snapshot.value = parsedSnap
            _sideline.value = WatchSidelineState.fromJson(sideRaw)
            _recentVoiceRoutes.value = routesRaw.split(";;").map { it.trim() }.filter { it.isNotBlank() }
            val initialClinic = prefs.getString(KEY_SELECTED_CLINIC, null)
                ?: parsedSnap.nextShiftClinicId.ifBlank { parsedSnap.activeClinicId.ifBlank { "exeter" } }
            _selectedClinicId.value = initialClinic
            initialized = true
        }
    }

    fun selectClinic(context: Context, clinicId: String) {
        ensureLoaded(context)
        _selectedClinicId.value = clinicId
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_CLINIC, clinicId)
            .apply()
    }

    fun updateConnectionStatus(label: String) {
        _connectionStatus.value = label
    }

    fun applyPhoneSnapshot(context: Context, rawJson: String) {
        ensureLoaded(context)
        val incoming = WatchSnapshot.fromJson(rawJson)
        val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val enriched = incoming.copy(syncLabel = "Phone synced $stamp")
        persistSnapshot(context, enriched)
        _connectionStatus.value = "Connected · Synced $stamp"
        if (!enriched.isClockedIn && enriched.nextShiftClinicId.isNotBlank()) {
            selectClinic(context, enriched.nextShiftClinicId)
        } else if (enriched.isClockedIn && enriched.activeClinicId.isNotBlank()) {
            selectClinic(context, enriched.activeClinicId)
        }
        syncWatchShiftNotification(context, enriched)
        WatchWristAlertEngine.syncWristAlerts(context, enriched)
        WatchPlatformBridge.refreshWatchSurfaces(context, enriched)
    }

    fun clockIn(context: Context, clinicIdOverride: String? = null) {
        ensureLoaded(context)
        val cur = _snapshot.value
        if (cur.isClockedIn) return
        val cid = (clinicIdOverride ?: _selectedClinicId.value).ifBlank { "exeter" }
        val cName = cur.clinics.firstOrNull { it.id == cid }?.name ?: cid.replaceFirstChar { it.uppercase() }
        val nowMs = System.currentTimeMillis()
        val hhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val updated = cur.copy(
            updatedAtEpochMs = nowMs,
            isClockedIn = true,
            isOnBreak = false,
            activeEntryId = UUID.randomUUID().toString(),
            activeClinicId = cid,
            activeClinicName = cName,
            clockInTime24 = hhMm,
            clockInEpochMs = nowMs,
            accumulatedBreakMinutes = 0,
            breakStartEpochMs = 0L,
        )
        persistSnapshot(context, updated)
        syncWatchShiftNotification(context, updated)
        WatchPlatformBridge.refreshWatchSurfaces(context, updated)
        ioScope.launch {
            dispatchToPhone(context.applicationContext, WatchActionCommand(type = "CLOCK_IN", clinicId = cid))
        }
    }

    fun toggleBreak(context: Context) {
        ensureLoaded(context)
        val cur = _snapshot.value
        if (!cur.isClockedIn) return
        val nowMs = System.currentTimeMillis()
        val updated = if (cur.isOnBreak && cur.breakStartEpochMs > 0L) {
            val addedMin = (((nowMs - cur.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
            cur.copy(
                updatedAtEpochMs = nowMs,
                isOnBreak = false,
                accumulatedBreakMinutes = cur.accumulatedBreakMinutes + addedMin,
                breakStartEpochMs = 0L,
            )
        } else {
            cur.copy(
                updatedAtEpochMs = nowMs,
                isOnBreak = true,
                breakStartEpochMs = nowMs,
            )
        }
        persistSnapshot(context, updated)
        syncWatchShiftNotification(context, updated)
        WatchPlatformBridge.refreshWatchSurfaces(context, updated)
        ioScope.launch {
            dispatchToPhone(context.applicationContext, WatchActionCommand(type = "TOGGLE_BREAK", entryId = cur.activeEntryId))
        }
    }

    fun clockOut(context: Context, applyMileage: Boolean = true) {
        ensureLoaded(context)
        val cur = _snapshot.value
        if (!cur.isClockedIn) return
        val nowMs = System.currentTimeMillis()
        val netSec = cur.activeNetSeconds(nowMs)
        val updated = cur.copy(
            updatedAtEpochMs = nowMs,
            isClockedIn = false,
            isOnBreak = false,
            activeEntryId = "",
            clockInTime24 = "",
            clockInEpochMs = 0L,
            accumulatedBreakMinutes = 0,
            breakStartEpochMs = 0L,
            todayCompletedSeconds = cur.todayCompletedSeconds + netSec,
            weekCompletedSeconds = cur.weekCompletedSeconds + netSec,
        )
        persistSnapshot(context, updated)
        syncWatchShiftNotification(context, updated)
        WatchPlatformBridge.refreshWatchSurfaces(context, updated)
        ioScope.launch {
            dispatchToPhone(
                context.applicationContext,
                WatchActionCommand(
                    type = "CLOCK_OUT",
                    entryId = cur.activeEntryId,
                    applyMileage = applyMileage,
                ),
            )
        }
    }

    fun toggleChecklistItem(context: Context, itemId: String) {
        ensureLoaded(context)
        val cur = _snapshot.value
        var targetDone = false
        val nextList = cur.checklist.map { item ->
            if (item.id == itemId) {
                targetDone = !item.completed
                item.copy(completed = targetDone)
            } else {
                item
            }
        }
        val updated = cur.copy(updatedAtEpochMs = System.currentTimeMillis(), checklist = nextList)
        persistSnapshot(context, updated)
        ioScope.launch {
            dispatchToPhone(
                context.applicationContext,
                WatchActionCommand(
                    type = "TOGGLE_FAMILY_ITEM",
                    itemId = itemId,
                    completed = targetDone,
                ),
            )
        }
    }

    fun updateSideline(context: Context, transform: (WatchSidelineState) -> WatchSidelineState) {
        ensureLoaded(context)
        val next = transform(_sideline.value)
        _sideline.value = next
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SIDELINE, next.toJson())
            .apply()
    }

    fun beamSidelineRecapToPhone(context: Context, onSaved: (String) -> Unit) {
        ensureLoaded(context)
        val s = _sideline.value
        val cmd = if (s.sportMode == "bicyfl") {
            WatchActionCommand(
                type = "ADD_SIDELINE_RECAP",
                lane = "football",
                title = "BICYFL Wrist Recap: Home ${s.homeScore} – Visitor ${s.awayScore} (${s.quarterLabel()})",
                subtag = "Pixel Watch 4 Scorekeeper",
                notes = "Logged live from Pixel Watch 4 sideline counter",
            )
        } else {
            val sport = if (s.playerLane == "aubree") "Softball" else "Baseball"
            WatchActionCommand(
                type = "ADD_SIDELINE_RECAP",
                lane = s.playerLane,
                title = "$sport Wrist Log: Us ${s.ourRuns} – ${s.oppRuns} (Inn ${s.inning} · ${s.pitchCount} pitches)",
                subtag = sport,
                notes = "Logged live from Pixel Watch 4 pitch counter",
            )
        }
        val cur = _snapshot.value
        val localItem = com.geist.commandcenter.wearapp.model.WatchChecklistItem(
            id = cmd.commandId,
            lane = cmd.lane,
            title = cmd.title,
            completed = false,
        )
        persistSnapshot(context, cur.copy(checklist = listOf(localItem) + cur.checklist))
        ioScope.launch {
            val delivered = dispatchToPhone(context.applicationContext, cmd)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onSaved(if (delivered) "Sent recap to Pixel Phone!" else "Saved on Watch (will sync to Phone)")
            }
        }
    }

    fun classifyWristRouteBadge(rawTranscript: String): String {
        val low = rawTranscript.trim().lowercase(java.util.Locale.US)
        return when {
            low.startsWith("grocery ") || low.startsWith("groceries ") ||
                low.startsWith("buy ") || low.contains("grocery list") ||
                low.contains("redner") || low.contains("giant ") || low.contains("weis ") -> "Grocery"
            low.contains("tell danny") || low.startsWith("danny ") || low.contains("brother danny") -> "Tell Danny"
            low.startsWith("mom ") || low.startsWith("donna ") || low.contains("for mom") -> "Mom Support"
            low.contains("merit badge") || low.contains("roundtable") || low.contains("troop") ||
                low.contains("pack ") || low.contains("eagle") || low.contains("blue card") || low.contains("scout") -> "Scouting"
            low.contains("biopsy") || low.contains("glove") || low.contains("clinic") ||
                low.contains("door code") || low.contains("rooming") || low.contains("tray") || low.contains("provider") -> "Clinic Work"
            else -> "Anchor Win"
        }
    }

    fun beamWristBrainDumpToPhone(context: Context, transcript: String, onSaved: (String) -> Unit) {
        ensureLoaded(context)
        val cleaned = transcript.trim()
        if (cleaned.isBlank()) return
        val badge = classifyWristRouteBadge(cleaned)
        val summaryLine = "[$badge] ${cleaned.take(36)}"
        val updatedRoutes = (listOf(summaryLine) + _recentVoiceRoutes.value).distinct().take(4)
        _recentVoiceRoutes.value = updatedRoutes
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("recent_voice_routes", updatedRoutes.joinToString(";;"))
            .apply()

        val cmd = WatchActionCommand(
            type = "WRIST_BRAIN_DUMP",
            title = "Wrist Auto-Router ($badge)",
            subtag = "Pixel Watch 4 Voice",
            notes = cleaned,
        )
        ioScope.launch {
            val delivered = dispatchToPhone(context.applicationContext, cmd)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onSaved(if (delivered) "Routed → $badge on Pixel!" else "Queued → $badge (will sync)")
            }
        }
    }

    fun stampParkedKiaFromWrist(context: Context, spotLabel: String, onSaved: (String) -> Unit = {}) {
        ensureLoaded(context)
        val cleanSpot = spotLabel.trim().ifBlank { "Clinic Lot" }
        val cur = _snapshot.value
        val nowMs = System.currentTimeMillis()
        val time12h = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US))
        val updated = cur.copy(
            updatedAtEpochMs = nowMs,
            parkedKiaLabel = cur.parkedKiaLabel.ifBlank { "2023 Kia Soul" },
            parkedKiaPlace = cleanSpot,
            parkedKiaTime12h = time12h,
            parkedKiaLat = if (cur.parkedKiaLat != 0.0) cur.parkedKiaLat else 40.2645,
            parkedKiaLon = if (cur.parkedKiaLon != 0.0) cur.parkedKiaLon else -75.8041,
        )
        persistSnapshot(context, updated)
        WatchPlatformBridge.refreshWatchSurfaces(context, updated)
        val cmd = WatchActionCommand(
            type = "STAMP_PARKED_KIA_PIN",
            title = cleanSpot,
            subtag = "Pixel Watch 4 Parked Pin",
            notes = "Stamped at $time12h from Pixel Watch 4 Carousel",
        )
        ioScope.launch {
            val delivered = dispatchToPhone(context.applicationContext, cmd)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onSaved(if (delivered) "Pinned $cleanSpot ($time12h) → Pixel!" else "Pinned $cleanSpot locally")
            }
        }
    }

    private suspend fun dispatchToPhone(appCtx: Context, command: WatchActionCommand): Boolean {
        val lanResp = com.geist.commandcenter.wearapp.sync.WatchLanClient.sendCommandAuto(appCtx, command)
        if (!lanResp.isNullOrBlank()) {
            applyPhoneSnapshot(appCtx, lanResp)
            return true
        }
        return WatchPlatformBridge.sendCommandToPhone(appCtx, command)
    }

    fun requestFreshSyncFromPhone(context: Context) {
        ensureLoaded(context)
        _connectionStatus.value = "Auto-discovering Pixel Phone…"
        ioScope.launch {
            val appCtx = context.applicationContext
            val lanJson = com.geist.commandcenter.wearapp.sync.WatchLanClient.pullSnapshotAuto(appCtx)
            if (!lanJson.isNullOrBlank()) {
                applyPhoneSnapshot(appCtx, lanJson)
                return@launch
            }
            val ok = WatchPlatformBridge.requestSnapshotFromPhone(appCtx)
            if (!ok) {
                _connectionStatus.value = "Standalone Ready (open Phone app on Wi-Fi to sync)"
            }
        }
    }

    private fun persistSnapshot(context: Context, snapshot: WatchSnapshot) {
        _snapshot.value = snapshot
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SNAPSHOT, snapshot.toJson())
            .apply()
    }

    fun syncWatchShiftNotification(context: Context, snapshot: WatchSnapshot) {
        val appCtx = context.applicationContext
        val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            WATCH_NOTIF_CHANNEL,
            "Active Clinic Shift",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Ongoing Pixel Watch 4 shift timer & watch-face chip"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)

        if (!snapshot.isClockedIn) {
            runCatching { NotificationManagerCompat.from(appCtx).cancel(WATCH_NOTIF_ID) }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appCtx, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val nowMs = System.currentTimeMillis()
        val netSec = snapshot.activeNetSeconds(nowMs)

        val openIntent = Intent(appCtx, WatchMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("startDeck", "clock")
        }
        val openPi = PendingIntent.getActivity(
            appCtx,
            9401,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val breakPi = PendingIntent.getBroadcast(
            appCtx,
            9402,
            Intent(appCtx, WatchClockActionReceiver::class.java).setAction(WatchClockActionReceiver.ACTION_TOGGLE_BREAK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val outPi = PendingIntent.getBroadcast(
            appCtx,
            9403,
            Intent(appCtx, WatchClockActionReceiver::class.java).setAction(WatchClockActionReceiver.ACTION_CLOCK_OUT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(appCtx, WATCH_NOTIF_CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(
                if (snapshot.isOnBreak) "⏸ Break · ${snapshot.activeClinicName}"
                else "● ${snapshot.activeClinicName}"
            )
            .setContentText("Worked ${WatchFormatters.formatShortHm(netSec)}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openPi)
            .addAction(0, if (snapshot.isOnBreak) "Resume" else "Break", breakPi)
            .addAction(0, "Clock Out", outPi)

        if (!snapshot.isOnBreak) {
            builder.setWhen(nowMs - (netSec * 1000L))
            builder.setUsesChronometer(true)
        }

        WatchPlatformBridge.decorateOngoingShiftNotification(
            context = appCtx,
            notifId = WATCH_NOTIF_ID,
            builder = builder,
            touchIntent = openPi,
            snapshot = snapshot,
        )

        runCatching { NotificationManagerCompat.from(appCtx).notify(WATCH_NOTIF_ID, builder.build()) }
    }
}
