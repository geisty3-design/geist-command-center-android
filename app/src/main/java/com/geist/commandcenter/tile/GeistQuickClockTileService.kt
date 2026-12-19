package com.geist.commandcenter.tile

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.geist.commandcenter.R
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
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
 * First-party Pixel Notification-Shade Quick Settings Tile ("Geist Clock").
 * Swipe down from anywhere on your Pixel and tap once to Clock In or Clock Out.
 */
class GeistQuickClockTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val appCtx = applicationContext
        scope.launch {
            runCatching {
                val dao = GeistDatabase.getInstance(appCtx).dao()
                val clinics = dao.observeClinics().first().associateBy { it.id }
                val todayIso = LocalDate.now().toString()
                val nowMs = System.currentTimeMillis()
                val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                val active = dao.getActiveTimeEntry()

                if (active == null) {
                    val todayShift = dao.observeShifts().first()
                        .firstOrNull { it.dateIso == todayIso }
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

                    // Auto-apply clinic round-trip mileage to active Kia Soul odometer
                    if (completed.clinicId != "admin") {
                        val clinic = clinics[completed.clinicId]
                        val allShifts = dao.observeShifts().first()
                        val existingShift = allShifts.firstOrNull {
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
                val clinics = dao.observeClinics().first().associateBy { it.id }
                val active = dao.getActiveTimeEntry()
                val todayShift = dao.observeShifts().first()
                    .firstOrNull { it.dateIso == LocalDate.now().toString() }

                withContext(Dispatchers.Main) {
                    val tile = qsTile ?: return@withContext
                    tile.icon = Icon.createWithResource(appCtx, android.R.drawable.ic_menu_recent_history)
                    if (active != null) {
                        val loc = if (active.clinicId == "admin") "Admin" else clinics[active.clinicId]?.name ?: active.clinicId
                        val worked = TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(active))
                        tile.state = Tile.STATE_ACTIVE
                        tile.label = if (active.isOnBreak) "Break · $loc" else "In · $loc"
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "$worked · Tap Out"
                        }
                    } else {
                        val nextLoc = todayShift?.let { clinics[it.clinicId]?.name ?: it.clinicId } ?: "Exeter"
                        tile.state = Tile.STATE_INACTIVE
                        tile.label = "Geist Clock"
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            tile.subtitle = "Clock In · $nextLoc"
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
    }
}
