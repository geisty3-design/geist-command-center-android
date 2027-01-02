package com.geist.commandcenter.wear

import android.content.Context
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.FamilyItemEntity
import com.geist.commandcenter.data.GeistDao
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.JournalMath
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Collections
import java.util.UUID

data class ConnectedWatchNode(
    val id: String,
    val displayName: String,
    val isNearby: Boolean,
)

object PhoneWatchSyncManager {
    const val PATH_SNAPSHOT = "/geist/watch_snapshot"
    const val PATH_COMMAND = "/geist/watch_command"
    const val LAN_PORT = 19508

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handledCommands = Collections.synchronizedSet(LinkedHashSet<String>())
    @Volatile private var lanServerRunning = false
    @Volatile private var latestCachedSnapshotJson: String = ""
    @Volatile private var stagedWatchOtaVersion: String = ""

    fun markStagedWatchOtaVersion(versionClean: String) {
        stagedWatchOtaVersion = versionClean.trim().removePrefix("v").removePrefix("V")
    }

    fun detectLocalWifiIpv4(): String {
        return runCatching {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces() ?: return ""
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                for (addr in nif.inetAddresses) {
                    if (addr is java.net.Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip
                        }
                    }
                }
            }
            ""
        }.getOrDefault("")
    }

    fun startLanSyncServerIfNeeded(context: Context) {
        if (lanServerRunning) return
        synchronized(this) {
            if (lanServerRunning) return
            lanServerRunning = true
            val appCtx = context.applicationContext
            ioScope.launch {
                runCatching {
                    java.net.ServerSocket(LAN_PORT).use { server ->
                        while (lanServerRunning) {
                            val client = runCatching { server.accept() }.getOrNull() ?: continue
                            ioScope.launch {
                                handleLanClient(appCtx, client)
                            }
                        }
                    }
                }.onFailure {
                    lanServerRunning = false
                }
            }
        }
    }

    private suspend fun handleLanClient(context: Context, socket: java.net.Socket) {
        runCatching {
            socket.soTimeout = 20_000
            socket.use { s ->
                val reader = java.io.BufferedReader(java.io.InputStreamReader(s.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine() ?: return
                var contentLength = 0
                while (true) {
                    val header = reader.readLine()
                    if (header.isNullOrEmpty()) break
                    if (header.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = header.substringAfter(":").trim().toIntOrNull() ?: 0
                    }
                }
                var body = ""
                if (contentLength > 0 && contentLength < 65_536) {
                    val buf = CharArray(contentLength)
                    var offset = 0
                    while (offset < contentLength) {
                        val r = reader.read(buf, offset, contentLength - offset)
                        if (r <= 0) break
                        offset += r
                    }
                    body = String(buf, 0, offset)
                }

                val out = s.getOutputStream()
                val stagedApkFile = java.io.File(java.io.File(context.cacheDir, "updates"), "Watch-GeistCommandCenter-PixelWatch4.apk")

                // Endpoint 1: Watch OTA Relay Metadata
                if (requestLine.startsWith("GET /geist/watch-ota-meta")) {
                    val hasApk = stagedApkFile.exists() && stagedApkFile.length() > 50_000L
                    val ver = stagedWatchOtaVersion.ifBlank { com.geist.commandcenter.BuildConfig.VERSION_NAME }
                    val metaJson = "{\"staged\":$hasApk,\"version\":\"$ver\",\"sizeBytes\":${if (hasApk) stagedApkFile.length() else 0L}}"
                    val metaBytes = metaJson.toByteArray(Charsets.UTF_8)
                    val headers = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: application/json; charset=utf-8\r\n" +
                        "X-Geist-Bridge: 1\r\n" +
                        "Content-Length: ${metaBytes.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    out.write(headers.toByteArray(Charsets.UTF_8))
                    out.write(metaBytes)
                    out.flush()
                    return
                }

                // Endpoint 2: Watch OTA Binary APK Fast Wi-Fi Stream
                if (requestLine.startsWith("GET /geist/watch-latest.apk")) {
                    if (!stagedApkFile.exists() || stagedApkFile.length() <= 50_000L) {
                        val err = "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        out.write(err.toByteArray(Charsets.UTF_8))
                        out.flush()
                        return
                    }
                    val headers = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: application/vnd.android.package-archive\r\n" +
                        "X-Geist-Bridge: 1\r\n" +
                        "Content-Length: ${stagedApkFile.length()}\r\n" +
                        "Connection: close\r\n\r\n"
                    out.write(headers.toByteArray(Charsets.UTF_8))
                    java.io.FileInputStream(stagedApkFile).use { fis ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = fis.read(buf)
                            if (r <= 0) break
                            out.write(buf, 0, r)
                        }
                    }
                    out.flush()
                    return
                }

                if (requestLine.startsWith("POST /geist/command") && body.isNotBlank()) {
                    executeWatchCommand(context, body)
                }

                val dao = GeistDatabase.getInstance(context).dao()
                val respJson = latestCachedSnapshotJson.ifBlank { buildSnapshotJsonFromDao(dao) }
                val respBytes = respJson.toByteArray(Charsets.UTF_8)
                val headers = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: application/json; charset=utf-8\r\n" +
                    "X-Geist-Bridge: 1\r\n" +
                    "Content-Length: ${respBytes.size}\r\n" +
                    "Connection: close\r\n\r\n"
                out.write(headers.toByteArray(Charsets.UTF_8))
                out.write(respBytes)
                out.flush()
            }
        }
    }

    fun pushLatestFromDbAsync(
        context: Context,
        weatherSummaryOverride: String = "",
        nextCalendarEventTitleOverride: String = "",
        nextCalendarEventTimeOverride: String = "",
    ) {
        val appCtx = context.applicationContext
        startLanSyncServerIfNeeded(appCtx)
        ioScope.launch {
            runCatching {
                val dao = GeistDatabase.getInstance(appCtx).dao()
                val json = buildSnapshotJsonFromDao(
                    dao = dao,
                    weatherSummary = weatherSummaryOverride,
                    nextCalendarEventTitle = nextCalendarEventTitleOverride,
                    nextCalendarEventTime = nextCalendarEventTimeOverride,
                    context = appCtx,
                )
                latestCachedSnapshotJson = json
                PhoneWearTransport.pushSnapshotToWatch(appCtx, json)
            }
        }
    }

    suspend fun pushLatestFromDbNow(
        context: Context,
        weatherSummaryOverride: String = "",
        nextCalendarEventTitleOverride: String = "",
        nextCalendarEventTimeOverride: String = "",
    ): Int {
        val appCtx = context.applicationContext
        startLanSyncServerIfNeeded(appCtx)
        val dao = GeistDatabase.getInstance(appCtx).dao()
        val json = buildSnapshotJsonFromDao(
            dao = dao,
            weatherSummary = weatherSummaryOverride,
            nextCalendarEventTitle = nextCalendarEventTitleOverride,
            nextCalendarEventTime = nextCalendarEventTimeOverride,
            context = appCtx,
        )
        latestCachedSnapshotJson = json
        return PhoneWearTransport.pushSnapshotToWatch(appCtx, json)
    }

    suspend fun buildSnapshotJsonFromDao(
        dao: GeistDao,
        weatherSummary: String = "",
        nextCalendarEventTitle: String = "",
        nextCalendarEventTime: String = "",
        context: Context? = null,
    ): String {
        val nowMs = System.currentTimeMillis()
        val today = LocalDate.now()
        val todayIso = today.toString()
        val mondayIso = TimeClockMath.mondayOfWeek(today).toString()

        val clinics = dao.observeClinics().first()
        val clinicMap = clinics.associateBy { it.id }
        val shifts = dao.observeShifts().first()
        val timeEntries = dao.observeTimeEntries().first()
        val familyItems = dao.observeFamilyItems().first()
        val journalEntries = dao.observeJournalEntries().first()
        val mbSessions = dao.observeMbSessions().first()
        val councilEvents = dao.observeCouncilEvents().first()
        val settings = dao.observeSettings().first().associate { it.key to it.value }

        val active = timeEntries.firstOrNull { it.isActive }
        val activeClinicName = when {
            active == null -> "Exeter"
            active.clinicId == "admin" -> "Admin / Training"
            else -> clinicMap[active.clinicId]?.name ?: active.clinicId
        }

        val todayCompletedSec = timeEntries
            .filter { !it.isActive && it.dateIso == todayIso }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }

        val weekCompletedSec = timeEntries
            .filter { !it.isActive && it.dateIso >= mondayIso && it.dateIso <= todayIso }
            .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }

        val guardrail = WeeklyGuardrails.ruleFor(today.dayOfWeek)

        val upcomingShift = shifts
            .filter { it.dateIso >= todayIso }
            .sortedWith(compareBy<ShiftEntity> { it.dateIso }.thenBy { it.startTime })
            .firstOrNull()

        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        val nextShiftClinicName = upcomingShift?.let { clinicMap[it.clinicId]?.name ?: it.clinicId }.orEmpty()
        val nextShiftLeaveBy12h = upcomingShift?.let { CommuteMath.formatTime12h(it.leaveBy) }.orEmpty()
        val nextShiftReimbLabel = upcomingShift?.let { sh ->
            if (!CommuteMath.isClinicReimbursable(sh.clinicId)) {
                "$0.00 (5-Office Local Rule)"
            } else {
                "${CommuteMath.formatUsd(CommuteMath.reimbursementDollars(sh.roundTripMiles, deduct, rate, sh.clinicId))} Reimb"
            }
        }.orEmpty()

        // Resolve next upcoming event (Google Calendar override -> Merit Badge session -> Frontier Council event)
        var resolvedEventTitle = nextCalendarEventTitle
        var resolvedEventTime = nextCalendarEventTime
        if (resolvedEventTitle.isBlank()) {
            val nextMb = mbSessions.firstOrNull { it.dateIso >= todayIso }
            val nextCouncil = councilEvents.firstOrNull { it.dateIso >= todayIso }
            if (nextMb != null) {
                resolvedEventTitle = "MB: ${nextMb.scoutName} (${nextMb.format})"
                resolvedEventTime = "${nextMb.dateIso} · ${CommuteMath.formatTime12h(nextMb.startTime)}"
            } else if (nextCouncil != null) {
                resolvedEventTitle = nextCouncil.title
                resolvedEventTime = "${nextCouncil.dateIso} · ${nextCouncil.time}"
            }
        }

        val streaks = JournalMath.computeStreaks(journalEntries.map { it.entryDateIso }, today)
        val morningDone = journalEntries.any { it.entryDateIso == todayIso && it.mode == "morning" }
        val eveningDone = journalEntries.any { it.entryDateIso == todayIso && it.mode == "evening" }

        // Favorite & rotating clinics prioritized for wrist selection
        val priorityClinicIds = listOf(
            upcomingShift?.clinicId.orEmpty(),
            active?.clinicId.orEmpty(),
            "exeter", "wyomissing", "pottstown", "douglassville", "west-lawn",
            "kutztown", "lancaster", "macungie", "schnecksville", "lewisburg", "hanover",
        ).filter { it.isNotBlank() }.distinct()

        val orderedClinics = buildList {
            priorityClinicIds.forEach { pid ->
                clinicMap[pid]?.let { add(it) }
            }
            clinics.forEach { c ->
                if (none { it.id == c.id } && size < 24) {
                    add(c)
                }
            }
        }

        val arrivedMatch = if (active == null && context != null) {
            GeistNotificationScheduler.detectPassiveArrivedClinic(context, clinics)
        } else {
            null
        }

        val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
        val obj = JSONObject()
        obj.put("updatedAtEpochMs", nowMs)
        obj.put("syncLabel", "Pixel synced $stamp")
        obj.put("isClockedIn", active != null)
        obj.put("isOnBreak", active?.isOnBreak == true)
        obj.put("activeEntryId", active?.id.orEmpty())
        obj.put("activeClinicId", active?.clinicId ?: upcomingShift?.clinicId ?: "exeter")
        obj.put("activeClinicName", activeClinicName)
        obj.put("clockInTime24", active?.clockInTime.orEmpty())
        obj.put("clockInEpochMs", active?.clockInEpochMs ?: 0L)
        obj.put("accumulatedBreakMinutes", active?.breakMinutes ?: 0)
        obj.put("breakStartEpochMs", active?.breakStartEpochMs ?: 0L)
        obj.put("todayCompletedSeconds", todayCompletedSec)
        obj.put("weekCompletedSeconds", weekCompletedSec)
        obj.put("guardrailAllowed", guardrail.allowed)
        obj.put("guardrailShort", guardrail.shortLabel)
        obj.put("guardrailLabel", guardrail.label)
        obj.put("nextShiftDateIso", upcomingShift?.dateIso.orEmpty())
        obj.put("nextShiftClinicId", upcomingShift?.clinicId.orEmpty())
        obj.put("nextShiftClinicName", nextShiftClinicName)
        obj.put("nextShiftStart24", upcomingShift?.startTime.orEmpty())
        obj.put("nextShiftEnd24", upcomingShift?.endTime.orEmpty())
        obj.put("nextShiftLeaveBy24", upcomingShift?.leaveBy.orEmpty())
        obj.put("nextShiftLeaveBy12h", nextShiftLeaveBy12h)
        obj.put("nextShiftRoundTripMiles", upcomingShift?.roundTripMiles ?: 0.0)
        obj.put("nextShiftReimbLabel", nextShiftReimbLabel)
        obj.put("arrivedClinicId", arrivedMatch?.clinicId.orEmpty())
        obj.put("arrivedClinicName", arrivedMatch?.clinicName.orEmpty())
        obj.put("nextEventTitle", resolvedEventTitle)
        obj.put("nextEventTimeLabel", resolvedEventTime)
        obj.put("weatherSummary", weatherSummary)
        obj.put("currentStreak", streaks.currentStreak)
        obj.put("morningDoneToday", morningDone)
        obj.put("eveningDoneToday", eveningDone)

        val liveDrive = com.geist.commandcenter.commute.KiaGpsTripTrackerService.activeTripFlow.value
        val parkedPin = com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.parseParkedPinJson(
            settings[com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON]
        )
        val isWorkDayToday = com.geist.commandcenter.data.OrganizationSectionEngine.isScheduledToWorkOnDate(
            dateIso = todayIso,
            shifts = shifts,
            timeEntries = timeEntries,
        )
        obj.put("isGpsDriving", liveDrive != null)
        obj.put("activeGpsDriveMiles", liveDrive?.totalMiles ?: 0.0)
        obj.put("activeGpsSpeedMph", liveDrive?.currentSpeedMph ?: 0.0)
        obj.put("parkedKiaLabel", parkedPin?.vehicleLabel.orEmpty())
        obj.put("parkedKiaPlace", parkedPin?.placeLabel.orEmpty())
        obj.put("isScheduledWorkDayToday", isWorkDayToday)
        obj.put("parkedKiaTime12h", parkedPin?.parkedTime12h.orEmpty())
        obj.put("parkedKiaLat", parkedPin?.lat ?: 0.0)
        obj.put("parkedKiaLon", parkedPin?.lon ?: 0.0)

        val clArr = JSONArray()
        familyItems
            .sortedWith(compareBy<FamilyItemEntity> { it.completed }.thenByDescending { it.createdAt })
            .take(12)
            .forEach { item ->
                clArr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("lane", item.lane)
                        .put("title", item.title)
                        .put("completed", item.completed)
                )
            }
        obj.put("checklist", clArr)

        val clinArr = JSONArray()
        orderedClinics.forEach { c ->
            clinArr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("oneWayMiles", c.oneWayMiles)
                    .put("driveMinutes", c.estDriveMinutes)
                    .put("reimbursable", CommuteMath.isClinicReimbursable(c.id))
            )
        }
        clinArr.put(
            JSONObject()
                .put("id", "admin")
                .put("name", "Admin / Training")
                .put("oneWayMiles", 0.0)
                .put("driveMinutes", 0)
                .put("reimbursable", false)
        )
        obj.put("clinics", clinArr)
        return obj.toString()
    }

    fun handleIncomingWatchCommandAsync(context: Context, rawCommandJson: String) {
        val appCtx = context.applicationContext
        ioScope.launch {
            runCatching {
                executeWatchCommand(appCtx, rawCommandJson)
            }
        }
    }

    suspend fun executeWatchCommand(context: Context, rawCommandJson: String) {
        if (rawCommandJson.isBlank()) return
        val obj = JSONObject(rawCommandJson)
        val cmdId = obj.optString("commandId")
        val type = obj.optString("type")
        if (type.isBlank()) return

        if (cmdId.isNotBlank() && type != "REQUEST_SNAPSHOT") {
            synchronized(handledCommands) {
                if (cmdId in handledCommands) return
                handledCommands.add(cmdId)
                while (handledCommands.size > 200) {
                    val it = handledCommands.iterator()
                    if (it.hasNext()) {
                        it.next()
                        it.remove()
                    }
                }
            }
        }

        val dao = GeistDatabase.getInstance(context).dao()
        val clinics = dao.observeClinics().first().associateBy { it.id }
        val nowMs = System.currentTimeMillis()
        val todayIso = LocalDate.now().toString()
        val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

        when (type) {
            "CLOCK_IN" -> {
                if (dao.getActiveTimeEntry() == null) {
                    val cid = obj.optString("clinicId", "exeter").ifBlank { "exeter" }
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
                        notes = "Clocked in from Pixel Watch 4",
                    )
                    dao.upsertTimeEntry(created)
                    val locName = if (cid == "admin") "Admin" else clinics[cid]?.name ?: cid
                    GeistNotificationScheduler.syncActiveTimeClockNotification(context, created, locName)
                    GeistCommandWidgetProvider.refreshAllWidgets(context)
                }
            }

            "TOGGLE_BREAK" -> {
                val active = dao.getActiveTimeEntry()
                if (active != null && active.isActive) {
                    val updated = if (active.breakStartEpochMs > 0L) {
                        val addedMin = (((nowMs - active.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                        active.copy(
                            breakMinutes = active.breakMinutes + addedMin,
                            breakStartEpochMs = 0L,
                        )
                    } else {
                        active.copy(breakStartEpochMs = nowMs)
                    }
                    dao.upsertTimeEntry(updated)
                    val locName = if (updated.clinicId == "admin") "Admin" else clinics[updated.clinicId]?.name ?: updated.clinicId
                    GeistNotificationScheduler.syncActiveTimeClockNotification(context, updated, locName)
                    GeistCommandWidgetProvider.refreshAllWidgets(context)
                }
            }

            "CLOCK_OUT" -> {
                val active = dao.getActiveTimeEntry()
                if (active != null && active.isActive) {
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
                    GeistNotificationScheduler.syncActiveTimeClockNotification(context, null, "")
                    GeistCommandWidgetProvider.refreshAllWidgets(context)

                    val applyMileage = obj.optBoolean("applyMileage", true)
                    if (applyMileage && completed.clinicId != "admin") {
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
                                    notes = "Auto-logged from Pixel Watch 4 Clock Out",
                                )
                            )
                        }
                    }
                }
            }

            "TOGGLE_FAMILY_ITEM" -> {
                val itemId = obj.optString("itemId")
                val done = obj.optBoolean("completed", false)
                val existing = dao.observeFamilyItems().first().firstOrNull { it.id == itemId }
                if (existing != null) {
                    dao.upsertFamilyItem(existing.copy(completed = done))
                }
            }

            "ADD_SIDELINE_RECAP" -> {
                val lane = obj.optString("lane", "football").ifBlank { "football" }
                val title = obj.optString("title").trim()
                val subtag = obj.optString("subtag", "Pixel Watch 4").trim()
                val notes = obj.optString("notes").trim()
                if (title.isNotBlank()) {
                    dao.upsertFamilyItem(
                        FamilyItemEntity(
                            id = cmdId.ifBlank { UUID.randomUUID().toString() },
                            lane = lane,
                            title = title,
                            subtag = subtag,
                            dueDateIso = todayIso,
                            completed = false,
                            notes = notes,
                            createdAt = nowMs,
                        )
                    )
                }
            }

            "WRIST_BRAIN_DUMP" -> {
                val transcript = obj.optString("notes").trim().ifBlank { obj.optString("title").trim() }
                if (transcript.isNotBlank()) {
                    val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
                    val (wristBucket, cleanedBody) = com.geist.commandcenter.data.WristAutoRouterAndKiaBearingMath.classifyTranscript(transcript)
                    if (wristBucket == com.geist.commandcenter.data.WristAutoRouteBucket.GROCERY) {
                        val existingGroceries = com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine.parseGroceries(
                            settingsMap[com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES]
                        )
                        val addedItem = com.geist.commandcenter.data.SharedGroceryItem(
                            id = UUID.randomUUID().toString(),
                            title = cleanedBody,
                            category = "Produce & Meat",
                            storeTag = "Giant",
                            completed = false,
                        )
                        dao.upsertSetting(
                            com.geist.commandcenter.data.SettingEntity(
                                com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine.SETTINGS_KEY_GROCERIES,
                                com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine.encodeGroceries(listOf(addedItem) + existingGroceries),
                            )
                        )
                    } else if (wristBucket == com.geist.commandcenter.data.WristAutoRouteBucket.TELL_DANNY) {
                        val existingDanny = com.geist.commandcenter.data.MomRideAndTellDannyEngine.parseDannyQueue(
                            settingsMap[com.geist.commandcenter.data.MomRideAndTellDannyEngine.SETTINGS_KEY_DANNY_QUEUE]
                        )
                        val addedTopic = com.geist.commandcenter.data.TellDannyTopic(
                            id = UUID.randomUUID().toString(),
                            addedDateIso = todayIso,
                            category = "Family",
                            topicText = cleanedBody,
                            discussed = false,
                        )
                        dao.upsertSetting(
                            com.geist.commandcenter.data.SettingEntity(
                                com.geist.commandcenter.data.MomRideAndTellDannyEngine.SETTINGS_KEY_DANNY_QUEUE,
                                com.geist.commandcenter.data.MomRideAndTellDannyEngine.encodeDannyQueue(listOf(addedTopic) + existingDanny),
                            )
                        )
                    } else {
                    val activeEntry = dao.getActiveTimeEntry()
                    val todayShift = dao.observeShifts().first().firstOrNull { it.dateIso == todayIso }
                    val defaultCid = activeEntry?.clinicId ?: todayShift?.clinicId ?: "exeter"
                    val allClinics = clinics.values.toList()
                    val actions = com.geist.commandcenter.data.BrainDumpSmartRouterEngine.parseTranscript(
                        rawTranscript = transcript,
                        clinics = allClinics,
                        defaultClinicId = defaultCid,
                    )
                    val playbooksMap = dao.observeClinicPlaybooks().first().associateBy { it.clinicId }.toMutableMap()
                    val shelfList = com.geist.commandcenter.data.DreambeansPixelJournalBridge
                        .parseShelfJson(settingsMap[com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON])
                        .toMutableList()
                    var shelfDirty = false

                    fun appendLineClean(cur: String, add: String): String {
                        val t = add.trim()
                        if (t.isBlank()) return cur
                        return if (cur.isBlank()) t else if (cur.contains(t)) cur else "$cur\n$t"
                    }

                    for (act in actions) {
                        when (act.kind) {
                            com.geist.commandcenter.data.RoutedActionKind.CLINIC_PLAYBOOK -> {
                                val cid = act.targetKey.ifBlank { defaultCid }
                                val existingPb = playbooksMap[cid] ?: com.geist.commandcenter.data.ClinicPlaybookEntity(
                                    clinicId = cid,
                                    doorCodes = "",
                                    parkingNote = "",
                                    providerPrefs = "",
                                    wifiInfo = "",
                                    lunchSpot = "",
                                    notes = "",
                                    updatedAt = nowMs,
                                )
                                val updatedPb = when (act.secondaryField) {
                                    "doorCodes" -> existingPb.copy(doorCodes = appendLineClean(existingPb.doorCodes, act.detailText), updatedAt = nowMs)
                                    "parkingNote" -> existingPb.copy(parkingNote = appendLineClean(existingPb.parkingNote, act.detailText), updatedAt = nowMs)
                                    "wifiInfo" -> existingPb.copy(wifiInfo = appendLineClean(existingPb.wifiInfo, act.detailText), updatedAt = nowMs)
                                    "lunchSpot" -> existingPb.copy(lunchSpot = appendLineClean(existingPb.lunchSpot, act.detailText), updatedAt = nowMs)
                                    "providerPrefs" -> existingPb.copy(providerPrefs = appendLineClean(existingPb.providerPrefs, act.detailText), updatedAt = nowMs)
                                    else -> existingPb.copy(notes = appendLineClean(existingPb.notes, act.detailText), updatedAt = nowMs)
                                }
                                playbooksMap[cid] = updatedPb
                                dao.upsertClinicPlaybook(updatedPb)
                            }
                            com.geist.commandcenter.data.RoutedActionKind.FAMILY_ITEM -> {
                                dao.upsertFamilyItem(
                                    FamilyItemEntity(
                                        id = UUID.randomUUID().toString(),
                                        lane = act.targetKey.ifBlank { "alyssa" },
                                        title = act.summaryTitle.ifBlank { act.detailText.take(72) },
                                        subtag = "Watch Brain Dump",
                                        dueDateIso = todayIso,
                                        completed = false,
                                        notes = if (act.detailText.length > act.summaryTitle.length) act.detailText else "",
                                        createdAt = nowMs,
                                    )
                                )
                            }
                            com.geist.commandcenter.data.RoutedActionKind.ANCHOR_PROMPT -> {
                                val parts = act.targetKey.split(":")
                                val mode = parts.getOrNull(0)?.takeIf { it == "morning" || it == "evening" } ?: "evening"
                                val slot = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 5) ?: 1
                                val existing = dao.getJournalEntry(todayIso, mode)
                                val base = existing ?: com.geist.commandcenter.data.JournalEntryEntity(
                                    id = UUID.randomUUID().toString(),
                                    entryDateIso = todayIso,
                                    mode = mode,
                                    prompt1 = "",
                                    prompt2 = "",
                                    prompt3 = "",
                                    prompt4 = "",
                                    prompt5 = "",
                                    updatedAt = nowMs,
                                )
                                val nextEntry = when (slot) {
                                    1 -> base.copy(prompt1 = appendLineClean(base.prompt1, act.detailText), updatedAt = nowMs)
                                    2 -> base.copy(prompt2 = appendLineClean(base.prompt2, act.detailText), updatedAt = nowMs)
                                    3 -> base.copy(prompt3 = appendLineClean(base.prompt3, act.detailText), updatedAt = nowMs)
                                    4 -> base.copy(prompt4 = appendLineClean(base.prompt4, act.detailText), updatedAt = nowMs)
                                    else -> base.copy(prompt5 = appendLineClean(base.prompt5, act.detailText), updatedAt = nowMs)
                                }
                                dao.upsertJournalEntry(nextEntry)
                            }
                            com.geist.commandcenter.data.RoutedActionKind.SCOUTING_NOTE -> {
                                shelfList.add(
                                    0,
                                    com.geist.commandcenter.data.DreambeansIdeaItem(
                                        id = UUID.randomUUID().toString(),
                                        dateIso = todayIso,
                                        title = act.summaryTitle.ifBlank { "Watch Scouting Note" },
                                        body = act.detailText,
                                        source = "Pixel Watch 4",
                                        categoryTag = "Scouting",
                                    )
                                )
                                shelfDirty = true
                            }
                        }
                    }
                    if (shelfDirty) {
                        dao.upsertSetting(
                            com.geist.commandcenter.data.SettingEntity(
                                com.geist.commandcenter.data.DreambeansPixelJournalBridge.SETTINGS_KEY_SHELF_JSON,
                                com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(shelfList),
                            )
                        )
                    }
                    }
                }
            }

            "STAMP_PARKED_KIA_PIN" -> {
                val spotLabel = obj.optString("title", "Clinic Lot").trim().ifBlank { "Clinic Lot" }
                val settingsMap = dao.observeSettings().first().associate { it.key to it.value }
                val existingPin = com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.parseParkedPinJson(
                    settingsMap[com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON]
                )
                val vehId = settingsMap["activeVehicleId"].orEmpty().ifBlank { "kia-2023" }
                val vehLabel = if (vehId == "kia-2016") "Alyssa's 2016 Kia Soul" else "2023 Kia Soul"
                val lat = existingPin?.lat?.takeIf { it != 0.0 } ?: 40.2645
                val lon = existingPin?.lon?.takeIf { it != 0.0 } ?: -75.8041
                val time12h = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US))
                val updatedPin = com.geist.commandcenter.data.ParkedKiaPin(
                    vehicleId = vehId,
                    vehicleLabel = vehLabel,
                    lat = lat,
                    lon = lon,
                    placeLabel = spotLabel,
                    parkedAtEpochMs = nowMs,
                    parkedTime12h = time12h,
                    lastTripMiles = existingPin?.lastTripMiles ?: 0.0,
                )
                dao.upsertSetting(
                    com.geist.commandcenter.data.SettingEntity(
                        key = com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON,
                        value = com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.encodeParkedPinJson(updatedPin),
                    )
                )
                GeistCommandWidgetProvider.refreshAllWidgets(context)
            }

            "REQUEST_SNAPSHOT" -> {
                // Handled immediately below by pushing authoritative snapshot back to Pixel Watch 4
            }
        }

        // Always push refreshed authoritative snapshot back to Pixel Watch 4
        val refreshedJson = buildSnapshotJsonFromDao(dao)
        PhoneWearTransport.pushSnapshotToWatch(context, refreshedJson)
    }
}
