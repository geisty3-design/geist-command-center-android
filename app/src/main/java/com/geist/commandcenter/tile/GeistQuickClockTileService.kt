package com.geist.commandcenter.tile

import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.geist.commandcenter.MainActivity
import com.geist.commandcenter.R
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine
import com.geist.commandcenter.data.OrganizationSectionEngine
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.wear.PhoneWatchSyncManager
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * v5.3.0 Day-Aware Pixel Pull-Down Shade Quick Settings Tile ("Geist Command").
 * - On Workdays / Active Shifts: Shows clinic + leave-by or live timer, 1-tap Clock In / Clock Out.
 * - On Off-Days: Automatically switches to "Off-Day · Kia" and opens Driving & Parked Kia in 1 tap.
 */
class GeistQuickClockTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    @Suppress("DEPRECATION")
    private fun launchDrivingSectionFromShade() {
        val driveIntent = Intent(applicationContext, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("com.geist.commandcenter://action/pin-kia")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                applicationContext,
                9753,
                driveIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            startActivityAndCollapse(driveIntent)
        }
    }

    override fun onClick() {
        super.onClick()
        val appCtx = applicationContext
        scope.launch {
            runCatching {
                val dao = GeistDatabase.getInstance(appCtx).dao()
                val clinics = dao.observeClinics().first().associateBy { it.id }
                val shifts = dao.observeShifts().first()
                val timeEntries = dao.observeTimeEntries().first()
                val todayIso = LocalDate.now().toString()
                val nowMs = System.currentTimeMillis()
                val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                val active = dao.getActiveTimeEntry()
                val isWorkDayToday = OrganizationSectionEngine.isScheduledToWorkOnDate(
                    dateIso = todayIso,
                    shifts = shifts,
                    timeEntries = timeEntries,
                )

                if (active == null && !isWorkDayToday) {
                    withContext(Dispatchers.Main) {
                        runCatching { launchDrivingSectionFromShade() }
                    }
                    return@launch
                }

                if (active == null) {
                    val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
                    val cid = todayShift?.clinicId?.ifBlank { "exeter" } ?: "exeter"
                    val created = TimeEntryEntity(
                        id = UUID.randomUUID().toString(),
                        dateIso = todayIso,
                        clinicId = cid,
                        clockInTime = nowHhMm,
                        clockOutTime = "",
                        clockInEpochMs = nowMs,
                        clockOutEpochMs = 0L,
                        breakMinutes = 0,
                        breakStartEpochMs = 0L,
                        notes = "Clocked in via Pixel Quick Settings Tile",
                    )
                    dao.upsertTimeEntry(created)
                    val locName = if (cid == "admin") "Admin" else clinics[cid]?.name ?: cid
                    GeistNotificationScheduler.syncActiveTimeClockNotification(appCtx, created, locName)
                } else {
                    val extraBreak = if (active.breakStartEpochMs > 0L && nowMs > active.breakStartEpochMs) {
                        (((nowMs - active.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                    } else {
                        0
                    }
                    val completed = active.copy(
                        clockOutTime = nowHhMm,
                        clockOutEpochMs = nowMs,
                        breakMinutes = active.breakMinutes + extraBreak,
                        breakStartEpochMs = 0L,
                    )
                    dao.upsertTimeEntry(completed)
                    GeistNotificationScheduler.syncActiveTimeClockNotification(appCtx, null, "")

                    if (completed.clinicId != "admin") {
                        val clinic = clinics[completed.clinicId]
                        val existingShift = shifts.firstOrNull {
                            it.dateIso == completed.dateIso && it.clinicId == completed.clinicId
                        }
                        val settings = dao.observeSettings().first().associate { it.key to it.value }
                        val vehicleId = settings["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }

                        if (existingShift != null && !existingShift.mileageApplied) {
                            dao.getVehicleById(existingShift.vehicleId)?.let { veh ->
                                dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(existingShift.roundTripMiles).toInt()))
                            }
                            dao.upsertShift(existingShift.copy(mileageApplied = true))
                        } else if (existingShift == null && clinic != null) {
                            val rt = CommuteMath.roundTripMiles(clinic.oneWayMiles)
                            val leaveBy = CommuteMath.computeLeaveBy24(completed.clockInTime, clinic.estDriveMinutes, 15)
                            dao.getVehicleById(vehicleId)?.let { veh ->
                                dao.updateVehicle(veh.copy(odometer = veh.odometer + Math.round(rt).toInt()))
                            }
                            dao.upsertShift(
                                ShiftEntity(
                                    id = UUID.randomUUID().toString(),
                                    dateIso = completed.dateIso,
                                    clinicId = clinic.id,
                                    startTime = completed.clockInTime,
                                    endTime = completed.clockOutTime,
                                    bufferMinutes = 15,
                                    vehicleId = vehicleId,
                                    roundTripMiles = rt,
                                    leaveBy = leaveBy,
                                    mileageApplied = true,
                                    notes = "Auto-logged via Quick Settings Clock Out",
                                )
                            )
                        }
                    }
                }

                GeistCommandWidgetProvider.refreshAllWidgets(appCtx)
                PhoneWatchSyncManager.pushLatestFromDbAsync(appCtx)
            }
            refreshTileState()
        }
    }

    private fun refreshTileState() {
        val appCtx = applicationContext
        scope.launch {
            runCatching {
                val dao = GeistDatabase.getInstance(appCtx).dao()
                val todayIso = LocalDate.now().toString()
                val clinics = dao.observeClinics().first().associateBy { it.id }
                val shifts = dao.observeShifts().first()
                val timeEntries = dao.observeTimeEntries().first()
                val vehicles = dao.observeVehicles().first()
                val settings = dao.observeSettings().first().associate { it.key to it.value }
                val active = dao.getActiveTimeEntry()
                val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
                val isWorkDayToday = OrganizationSectionEngine.isScheduledToWorkOnDate(
                    dateIso = todayIso,
                    shifts = shifts,
                    timeEntries = timeEntries,
                )
                val parkedPin = KiaCockpitAndParkedPinEngine.parseParkedPinJson(
                    settings[KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON]
                )
                val activeVehicle = vehicles.firstOrNull { it.id == (settings["activeVehicleId"] ?: "kia-2023") }
                    ?: vehicles.firstOrNull()
                val oilLeft = activeVehicle?.let { (it.lastOilOdometer + it.oilIntervalMiles) - it.odometer } ?: 3500

                withContext(Dispatchers.Main) {
                    val tile = qsTile ?: return@withContext
                    tile.icon = Icon.createWithResource(appCtx, R.drawable.ic_qs_geist_tile)
                    when {
                        active != null -> {
                            val loc = if (active.clinicId == "admin") "Admin" else clinics[active.clinicId]?.name ?: active.clinicId
                            val worked = TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(active))
                            tile.state = Tile.STATE_ACTIVE
                            tile.label = if (active.isOnBreak) "Break · $loc" else "In · $loc"
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                tile.subtitle = "$worked · Tap Out"
                            }
                        }
                        isWorkDayToday -> {
                            val nextLoc = todayShift?.let { clinics[it.clinicId]?.name ?: it.clinicId } ?: "Clinic"
                            val leaveTxt = todayShift?.let { "Leave ${CommuteMath.formatTime12h(it.leaveBy)}" } ?: "Tap Clock In"
                            tile.state = Tile.STATE_INACTIVE
                            tile.label = "Work · $nextLoc"
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                tile.subtitle = leaveTxt
                            }
                        }
                        else -> {
                            tile.state = Tile.STATE_INACTIVE
                            tile.label = "Off-Day · Kia"
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                tile.subtitle = if (parkedPin != null && parkedPin.placeLabel.isNotBlank()) {
                                    "Parked ${parkedPin.placeLabel}"
                                } else {
                                    "Oil ${oilLeft} mi · Open"
                                }
                            }
                        }
                    }
                    tile.updateTile()
                }
            }
        }
    }

    companion object {
        fun requestListeningUpdate(context: Context) {
            runCatching {
                requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, GeistQuickClockTileService::class.java),
                )
            }
        }

        fun promptAddTileToPixelShade(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val sbm = context.getSystemService(StatusBarManager::class.java)
                if (sbm != null) {
                    sbm.requestAddTileService(
                        ComponentName(context, GeistQuickClockTileService::class.java),
                        "Geist Command",
                        Icon.createWithResource(context, R.drawable.ic_qs_geist_tile),
                        context.mainExecutor,
                    ) { result ->
                        val msg = when (result) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                                "Added Geist Command tile to your Pixel pull-down shade!"
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                                "Geist Command tile is already in your Pixel pull-down shade!"
                            else ->
                                "Swipe down twice on your Pixel shade and tap Edit (pencil) to place Geist Command."
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                    return
                }
            }
            Toast.makeText(
                context,
                "Swipe down twice on your Pixel shade and tap Edit (pencil) to add Geist Command.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }
}
