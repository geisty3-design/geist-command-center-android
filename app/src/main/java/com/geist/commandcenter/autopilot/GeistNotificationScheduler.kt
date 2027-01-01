package com.geist.commandcenter.autopilot

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.geist.commandcenter.MainActivity
import com.geist.commandcenter.R
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.JournalEntryEntity
import com.geist.commandcenter.data.SettingEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.network.GmailMessageSummary
import com.geist.commandcenter.network.GoogleDeviceBridge
import com.geist.commandcenter.network.GoogleWorkspaceRestClient
import com.geist.commandcenter.network.UnifiedGoogleEvent
import com.geist.commandcenter.widget.GeistCommandWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

object GeistNotificationScheduler {
    const val CHANNEL_COMMUTE = "geist_commute_alerts"
    const val CHANNEL_ANCHOR = "geist_anchor_reminders"
    // Android 16 Live Updates / Promoted Ongoing Notifications require IMPORTANCE_DEFAULT (configured silent)
    const val CHANNEL_TIME_CLOCK = "geist_live_shift_pill_v2"

    const val ACTION_LEAVE_BY = "com.geist.commandcenter.ACTION_LEAVE_BY_ALERT"
    const val ACTION_ANCHOR = "com.geist.commandcenter.ACTION_ANCHOR_REMINDER"
    const val ACTION_CLOCK_IN = "com.geist.commandcenter.ACTION_CLOCK_IN"
    const val ACTION_CLOCK_TOGGLE_BREAK = "com.geist.commandcenter.ACTION_CLOCK_TOGGLE_BREAK"
    const val ACTION_CLOCK_OUT = "com.geist.commandcenter.ACTION_CLOCK_OUT"
    const val ACTION_LUNCH_BREAK_3MIN_BUZZ = "com.geist.commandcenter.ACTION_LUNCH_BREAK_3MIN_BUZZ"

    private const val AUTOPILOT_JOB_ID = 19508
    private const val ACTIVE_CLOCK_NOTIF_ID = 9191
    private const val LUNCH_3MIN_BUZZ_REQ_CODE = 9199

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val commuteChannel = NotificationChannel(
            CHANNEL_COMMUTE,
            "Clinic Leave-By & Kia Hop-In Alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Leave-By alerts from Birdsboro (19508) and Kia Soul Bluetooth Hop-In Commute prompts"
        }
        val anchorChannel = NotificationChannel(
            CHANNEL_ANCHOR,
            "Morning & Evening Anchor Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Gentle daily Morning Anchor & Evening Reflection check-ins"
        }
        val clockChannel = NotificationChannel(
            CHANNEL_TIME_CLOCK,
            "Android 16 Live Shift Status-Bar Pill",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Promoted live shift pill in the Pixel status bar & lock screen with 1-tap Break, Clock Out & ETA"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        nm.createNotificationChannel(commuteChannel)
        nm.createNotificationChannel(anchorChannel)
        nm.createNotificationChannel(clockChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun detectPassiveArrivedClinic(
        context: Context,
        clinics: List<ClinicEntity>,
    ): com.geist.commandcenter.data.NearbyClinicMatch? {
        if (clinics.isEmpty()) return null
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager ?: return null
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val nowMs = System.currentTimeMillis()
        val recentFix = providers
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .filter { nowMs - it.time <= 45 * 60_000L } // fresh within last 45m
            .maxByOrNull { it.time }
            ?: return null

        val nearest = com.geist.commandcenter.data.ClinicGeoRadar.findNearestClinic(
            recentFix.latitude,
            recentFix.longitude,
            clinics,
        ) ?: return null

        return if (nearest.distanceMiles <= com.geist.commandcenter.data.ClinicGeoRadar.ARRIVAL_RADIUS_MILES) {
            nearest
        } else {
            null
        }
    }

    suspend fun checkAndPostClinicArrivalPrompt(context: Context, dao: com.geist.commandcenter.data.GeistDao) {
        if (dao.getActiveTimeEntry() != null) return
        val clinics = dao.observeClinics().first()
        val arrived = detectPassiveArrivedClinic(context, clinics) ?: return
        val dedupeTag = "${LocalDate.now()}_${arrived.clinicId}"
        val settings = dao.observeSettings().first().associate { it.key to it.value }
        if (settings["lastArrivalPromptTag"] == dedupeTag) return
        dao.upsertSetting(SettingEntity("lastArrivalPromptTag", dedupeTag))

        ensureChannels(context)
        if (hasNotificationPermission(context)) {
            val clockInIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                action = ACTION_CLOCK_IN
                putExtra("clinicId", arrived.clinicId)
            }
            val clockPi = PendingIntent.getBroadcast(
                context,
                9610,
                clockInIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val openClockIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("com.geist.commandcenter://tab/CLOCK")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                9611,
                openClockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_COMMUTE)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("📍 Arrived at ${arrived.clinicName}")
                .setContentText("Within ${String.format(java.util.Locale.US, "%.2f", arrived.distanceMiles)} mi — tap Clock In to start your shift.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .addAction(0, "Clock In · ${arrived.clinicName.take(14)}", clockPi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(9612, notif) }
        }
        com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(context)
    }

    fun scheduleOrCancelLunchBreakThreeMinBuzz(
        context: Context,
        triggerAtEpochMs: Long,
        targetMinutes: Int = 30,
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, GeistAlarmReceiver::class.java).apply {
            action = ACTION_LUNCH_BREAK_3MIN_BUZZ
            putExtra("targetMinutes", targetMinutes)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            LUNCH_3MIN_BUZZ_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching { am.cancel(pi) }
        val nowMs = System.currentTimeMillis()
        if (triggerAtEpochMs > nowMs + 1_000L) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pi)
                }
            }
        }
    }

    fun syncActiveTimeClockNotification(
        context: Context,
        activeEntry: TimeEntryEntity?,
        clinicName: String,
        weekHoursSoFar: Double = -1.0,
    ) {
        ensureChannels(context)
        com.geist.commandcenter.widget.GeistCompactClockWidgetProvider.refreshAllWidgets(context)
        val nm = NotificationManagerCompat.from(context)
        if (activeEntry == null || !activeEntry.isActive) {
            scheduleOrCancelLunchBreakThreeMinBuzz(context, 0L)
            runCatching { nm.cancel(ACTIVE_CLOCK_NOTIF_ID) }
            return
        }
        if (activeEntry.isOnBreak && activeEntry.breakStartEpochMs > 0L) {
            val warnMs = com.geist.commandcenter.data.QuickLunchBreakCountdownEngine
                .computeThreeMinWarningTriggerEpochMs(activeEntry.breakStartEpochMs, 30)
            scheduleOrCancelLunchBreakThreeMinBuzz(context, warnMs, 30)
        } else {
            scheduleOrCancelLunchBreakThreeMinBuzz(context, 0L)
        }
        if (!hasNotificationPermission(context)) return

        val nowMs = System.currentTimeMillis()
        val netSec = TimeClockMath.netWorkedSeconds(activeEntry, nowMs)
        val brkMin = TimeClockMath.totalBreakMinutes(activeEntry, nowMs)
        val shiftDecimalHrs = TimeClockMath.decimalHours(netSec)

        val openClockIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("com.geist.commandcenter://tab/CLOCK")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            9190,
            openClockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val breakIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
            action = ACTION_CLOCK_TOGGLE_BREAK
            putExtra("entryId", activeEntry.id)
        }
        val breakPi = PendingIntent.getBroadcast(
            context,
            9192,
            breakIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val outIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
            action = ACTION_CLOCK_OUT
            putExtra("entryId", activeEntry.id)
        }
        val outPi = PendingIntent.getBroadcast(
            context,
            9193,
            outIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val hopHomeIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("com.geist.commandcenter://hop-in/home")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val hopHomePi = PendingIntent.getActivity(
            context,
            9194,
            hopHomeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when {
            activeEntry.isOnBreak -> "⏸ On Break · $clinicName"
            shiftDecimalHrs >= 9.5 -> "⚠️ 9.5h+ Active · $clinicName (Still on shift?)"
            else -> "● $clinicName · Live Shift"
        }
        val shortChip = if (activeEntry.isOnBreak) {
            "Break"
        } else {
            clinicName.take(9).trim()
        }
        val subtitle = if (activeEntry.isOnBreak) {
            "Worked ${TimeClockMath.formatHoursMinutes(netSec)} · Break ${brkMin}m · Tap End Break to resume"
        } else {
            val wkPart = if (weekHoursSoFar >= 0.0) {
                String.format(java.util.Locale.US, " · %.1fh / 40h wk", weekHoursSoFar)
            } else {
                ""
            }
            "In ${CommuteMath.formatTime12h(activeEntry.clockInTime)}${if (brkMin > 0) " · Break ${brkMin}m" else ""}$wkPart"
        }

        val breakLabel = if (activeEntry.isOnBreak) "End Break" else "Start Break"
        val wearableExtender = NotificationCompat.WearableExtender()
            .addAction(NotificationCompat.Action(0, breakLabel, breakPi))
            .addAction(NotificationCompat.Action(0, "Clock Out", outPi))

        // Android 16 Baklava Promoted Ongoing Live-Update extras
        val promotedExtras = android.os.Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
            putString("android.shortCriticalText", shortChip)
        }

        // Progress toward 8h shift (or 40h week if provided)
        val progressMax = if (weekHoursSoFar >= 0.0) 4000 else 800
        val progressCur = if (weekHoursSoFar >= 0.0) {
            (weekHoursSoFar * 100.0).toInt().coerceIn(0, 4000)
        } else {
            (shiftDecimalHrs * 100.0).toInt().coerceIn(0, 800)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_TIME_CLOCK)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setColor(if (activeEntry.isOnBreak) 0xFFC89432.toInt() else 0xFF183829.toInt())
            .setColorized(false)
            .setProgress(progressMax, progressCur, false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPi)
            .addExtras(promotedExtras)
            .addAction(0, breakLabel, breakPi)
            .addAction(0, "Clock Out", outPi)
            .addAction(0, "ETA Home", hopHomePi)
            .extend(wearableExtender)

        // Invoke Android 16 setShortCriticalText(CharSequence) when running on API 36+
        runCatching {
            val m = builder.javaClass.getMethod("setShortCriticalText", CharSequence::class.java)
            m.invoke(builder, shortChip)
        }

        if (!activeEntry.isOnBreak) {
            builder.setWhen(nowMs - (netSec * 1000L))
            builder.setUsesChronometer(true)
        } else {
            builder.setUsesChronometer(false)
        }

        val built = builder.build()
        runCatching {
            // Also apply directly on platform Notification extras for Android 16 status-bar chip
            built.extras.putBoolean("android.requestPromotedOngoing", true)
            nm.notify(ACTIVE_CLOCK_NOTIF_ID, built)
        }
    }

    fun schedulePeriodicAutopilotJob(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (scheduler.allPendingJobs.any { it.id == AUTOPILOT_JOB_ID }) return
        val jobInfo = JobInfo.Builder(
            AUTOPILOT_JOB_ID,
            ComponentName(context, GeistAutopilotJobService::class.java),
        )
            .setPeriodic(15 * 60 * 1000L)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .build()
        runCatching { scheduler.schedule(jobInfo) }
    }

    fun refreshSmartAlarms(
        context: Context,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        journalEntries: List<JournalEntryEntity>,
        settings: Map<String, String>,
    ) {
        ensureChannels(context)
        GeistCommandWidgetProvider.refreshAllWidgets(context)
        val alertsEnabled = settings["autopilotNotificationsEnabled"] != "false"
        if (!alertsEnabled) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val clinicMap = clinics.associateBy { it.id }
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        val today = LocalDate.now()
        shifts.filter { it.dateIso >= today.toString() && it.dateIso <= today.plusDays(14).toString() }
            .forEach { shift ->
                val clinic = clinicMap[shift.clinicId]
                val cName = clinic?.name ?: shift.clinicId
                val leaveDate = runCatching { LocalDate.parse(shift.dateIso) }.getOrNull() ?: return@forEach
                val leaveTime = runCatching { LocalTime.parse(shift.leaveBy) }.getOrNull() ?: return@forEach
                val alertDt = LocalDateTime.of(leaveDate, leaveTime).minusMinutes(15)
                val triggerAt = alertDt.atZone(zone).toInstant().toEpochMilli()
                if (triggerAt <= nowMillis) return@forEach

                val payout = CommuteMath.formatUsd(CommuteMath.reimbursementDollars(shift.roundTripMiles, deduct, rate, shift.clinicId))
                val intent = Intent(context, GeistAlarmReceiver::class.java).apply {
                    action = ACTION_LEAVE_BY
                    putExtra("shiftId", shift.id)
                    putExtra("title", "Leave by ${CommuteMath.formatTime12h(shift.leaveBy)} for $cName")
                    putExtra(
                        "body",
                        "Depart Birdsboro (19508) in 15 min for your ${CommuteMath.formatTime12h(shift.startTime)} shift (${shift.roundTripMiles} mi RT · Reimb $payout).",
                    )
                }
                val reqCode = ("leave_" + shift.id).hashCode()
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                runCatching {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            }

        val todayStr = today.toString()
        val hasMorningToday = journalEntries.any { it.entryDateIso == todayStr && it.mode == "morning" }
        val morningTargetDate = if (hasMorningToday || LocalTime.now().isAfter(LocalTime.of(7, 15))) {
            today.plusDays(1)
        } else {
            today
        }
        val morningTrigger = LocalDateTime.of(morningTargetDate, LocalTime.of(7, 15))
            .atZone(zone).toInstant().toEpochMilli()
        if (morningTrigger > nowMillis) {
            val mIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                action = ACTION_ANCHOR
                putExtra("title", "Morning Anchor Ready")
                putExtra("body", "Take 60 seconds for your 5 Morning Anchor prompts before starting the day.")
                putExtra("reqCode", 7001)
            }
            val mPi = PendingIntent.getBroadcast(
                context,
                7001,
                mIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching { alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, morningTrigger, mPi) }
        }

        val hasEveningToday = journalEntries.any { it.entryDateIso == todayStr && it.mode == "evening" }
        val eveningTargetDate = if (hasEveningToday || LocalTime.now().isAfter(LocalTime.of(20, 30))) {
            today.plusDays(1)
        } else {
            today
        }
        val eveningTrigger = LocalDateTime.of(eveningTargetDate, LocalTime.of(20, 30))
            .atZone(zone).toInstant().toEpochMilli()
        if (eveningTrigger > nowMillis) {
            val eIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                action = ACTION_ANCHOR
                putExtra("title", "Evening Reflection Check-In")
                putExtra("body", "Close out today with your 5 Evening Reflection prompts and keep your streak alive.")
                putExtra("reqCode", 7002)
            }
            val ePi = PendingIntent.getBroadcast(
                context,
                7002,
                eIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching { alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, eveningTrigger, ePi) }
        }
    }
}

class GeistAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action.orEmpty()
        GeistNotificationScheduler.ensureChannels(context)

        if (action == Intent.ACTION_BOOT_COMPLETED) {
            GeistNotificationScheduler.schedulePeriodicAutopilotJob(context)
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    val dao = GeistDatabase.getInstance(context).dao()
                    val shifts = dao.observeShifts().first()
                    val clinics = dao.observeClinics().first()
                    val journal = dao.observeJournalEntries().first()
                    val settings = dao.observeSettings().first().associate { it.key to it.value }
                    val active = dao.getActiveTimeEntry()
                    val locName = if (active?.clinicId == "admin") {
                        "Admin"
                    } else {
                        clinics.firstOrNull { it.id == active?.clinicId }?.name ?: active?.clinicId.orEmpty()
                    }
                    GeistNotificationScheduler.syncActiveTimeClockNotification(context, active, locName)
                    GeistNotificationScheduler.refreshSmartAlarms(context, shifts, clinics, journal, settings)
                }
                pending.finish()
            }
            return
        }

        // Direct Time Clock actions from Pixel Home-Screen Widget or Lock-Screen Notification
        if (action == GeistNotificationScheduler.ACTION_CLOCK_IN ||
            action == GeistNotificationScheduler.ACTION_CLOCK_TOGGLE_BREAK ||
            action == GeistNotificationScheduler.ACTION_CLOCK_OUT
        ) {
            val pending = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    val dao = GeistDatabase.getInstance(context).dao()
                    val clinics = dao.observeClinics().first().associateBy { it.id }
                    val nowMs = System.currentTimeMillis()
                    val nowHhMm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

                    when (action) {
                        GeistNotificationScheduler.ACTION_CLOCK_IN -> {
                            if (dao.getActiveTimeEntry() == null) {
                                val cid = intent?.getStringExtra("clinicId")?.ifBlank { "exeter" } ?: "exeter"
                                val note = intent?.getStringExtra("punchNote")?.ifBlank { "Clocked in from Pixel Widget" }
                                    ?: "Clocked in from Pixel Widget"
                                val created = TimeEntryEntity(
                                    id = UUID.randomUUID().toString(),
                                    dateIso = LocalDate.now().toString(),
                                    clinicId = cid,
                                    clockInTime = nowHhMm,
                                    clockOutTime = "",
                                    clockInEpochMs = nowMs,
                                    clockOutEpochMs = 0L,
                                    breakMinutes = 0,
                                    breakStartEpochMs = 0L,
                                    notes = note,
                                )
                                dao.upsertTimeEntry(created)
                                val locName = if (cid == "admin") "Admin" else clinics[cid]?.name ?: cid
                                GeistNotificationScheduler.syncActiveTimeClockNotification(context, created, locName)
                            }
                            runCatching {
                                NotificationManagerCompat.from(context).cancel(19543)
                                NotificationManagerCompat.from(context).cancel(19509)
                            }
                        }
                        GeistNotificationScheduler.ACTION_CLOCK_TOGGLE_BREAK -> {
                            val target = intent?.getStringExtra("entryId")?.let { dao.getTimeEntryById(it) }
                                ?: dao.getActiveTimeEntry()
                            if (target != null && target.isActive) {
                                val updated = if (target.breakStartEpochMs > 0L) {
                                    val added = (((nowMs - target.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                                    target.copy(breakMinutes = target.breakMinutes + added, breakStartEpochMs = 0L)
                                } else {
                                    target.copy(breakStartEpochMs = nowMs)
                                }
                                dao.upsertTimeEntry(updated)
                                val locName = if (updated.clinicId == "admin") "Admin" else clinics[updated.clinicId]?.name ?: updated.clinicId
                                GeistNotificationScheduler.syncActiveTimeClockNotification(context, updated, locName)
                            }
                        }
                        GeistNotificationScheduler.ACTION_CLOCK_OUT -> {
                            val target = intent?.getStringExtra("entryId")?.let { dao.getTimeEntryById(it) }
                                ?: dao.getActiveTimeEntry()
                            if (target != null && target.isActive) {
                                val extraBreak = if (target.breakStartEpochMs > 0L && nowMs > target.breakStartEpochMs) {
                                    (((nowMs - target.breakStartEpochMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
                                } else {
                                    0
                                }
                                val completed = target.copy(
                                    clockOutTime = nowHhMm,
                                    clockOutEpochMs = nowMs,
                                    breakMinutes = target.breakMinutes + extraBreak,
                                    breakStartEpochMs = 0L,
                                )
                                dao.upsertTimeEntry(completed)
                                GeistNotificationScheduler.syncActiveTimeClockNotification(context, null, "")
                            }
                            runCatching { NotificationManagerCompat.from(context).cancel(19509) }
                        }
                    }
                    GeistCommandWidgetProvider.refreshAllWidgets(context)
                    com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(context)
                }
                pending.finish()
            }
            return
        }

        if (!GeistNotificationScheduler.hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        when (action) {
            GeistNotificationScheduler.ACTION_LEAVE_BY -> {
                val title = intent?.getStringExtra("title") ?: "Clinic Commute Alert"
                val body = intent?.getStringExtra("body") ?: "Time to head out from Birdsboro (19508)."
                val notifId = (intent?.getStringExtra("shiftId") ?: "leave").hashCode()
                val notif = NotificationCompat.Builder(context, GeistNotificationScheduler.CHANNEL_COMMUTE)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(contentPi)
                    .build()
                runCatching { NotificationManagerCompat.from(context).notify(notifId, notif) }
            }
            GeistNotificationScheduler.ACTION_ANCHOR -> {
                val title = intent?.getStringExtra("title") ?: "Anchor Journal"
                val body = intent?.getStringExtra("body") ?: "Your daily reflection is ready."
                val notifId = intent?.getIntExtra("reqCode", 7001) ?: 7001
                val notif = NotificationCompat.Builder(context, GeistNotificationScheduler.CHANNEL_ANCHOR)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(contentPi)
                    .build()
                runCatching { NotificationManagerCompat.from(context).notify(notifId, notif) }
            }
            GeistNotificationScheduler.ACTION_LUNCH_BREAK_3MIN_BUZZ -> {
                val mins = intent?.getIntExtra("targetMinutes", 30) ?: 30
                val body = "3 minutes remaining on your $mins-minute lunch break — walk back to punch in on time!"
                val endBreakIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                    this.action = GeistNotificationScheduler.ACTION_CLOCK_TOGGLE_BREAK
                }
                val endBreakPi = PendingIntent.getBroadcast(
                    context,
                    9198,
                    endBreakIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val notif = NotificationCompat.Builder(context, GeistNotificationScheduler.CHANNEL_COMMUTE)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("🔔 3 Min Left on Lunch Break")
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setVibrate(longArrayOf(0L, 280L, 140L, 280L, 140L, 400L))
                    .setAutoCancel(true)
                    .setContentIntent(contentPi)
                    .addAction(0, "▶ Punch Back In Now", endBreakPi)
                    .build()
                runCatching { NotificationManagerCompat.from(context).notify(9199, notif) }
                com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(context)
            }
        }
    }
}

class GeistAutopilotJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            runCatching {
                val appCtx = applicationContext
                val dao = GeistDatabase.getInstance(appCtx).dao()
                val settings = dao.observeSettings().first().associate { it.key to it.value }
                if (settings["autopilotSyncEnabled"] != "false") {
                    val accounts = dao.getAllGoogleAccounts()
                    val onlyOwned = settings["onlyOwnedCalendars"] == "true"
                    val clientId = settings["googleOAuthClientId"].orEmpty()
                    val calEmails = accounts.filter { it.syncCalendar }.map { it.email }.toSet()

                    val events = mutableListOf<UnifiedGoogleEvent>()
                    events.addAll(GoogleDeviceBridge.readUpcomingPixelEvents(appCtx, calEmails, onlyOwned))

                    val gmail = mutableListOf<GmailMessageSummary>()
                    for (acc in accounts) {
                        if (acc.source == "oauth" && acc.accessToken.isNotBlank()) {
                            val fresh = GoogleWorkspaceRestClient.ensureFreshAccessToken(clientId, acc, appCtx)
                            if (fresh != null) {
                                if (fresh.accessToken != acc.accessToken) dao.upsertGoogleAccount(fresh)
                                if (fresh.syncGmail) {
                                    gmail.addAll(GoogleWorkspaceRestClient.fetchRecentGmailThreads(fresh, fresh.accessToken))
                                }
                            }
                        }
                    }

                    val summary = AutopilotEngine.runFullCycle(dao, events, gmail)

                    if (summary.totalActions > 0) {
                        val persistedUri = settings["persistedDriveUri"].orEmpty()
                        if (persistedUri.isNotBlank()) {
                            runCatching {
                                val stateSnap = com.geist.commandcenter.ui.GeistUiState(
                                    isReady = true,
                                    settings = dao.observeSettings().first().associate { it.key to it.value },
                                    meritBadges = dao.observeMeritBadges().first(),
                                    scoutProgress = dao.observeScoutProgress().first(),
                                    mbSessions = dao.observeMbSessions().first(),
                                    councilEvents = dao.observeCouncilEvents().first(),
                                    clinics = dao.observeClinics().first(),
                                    shifts = dao.observeShifts().first(),
                                    vehicles = dao.observeVehicles().first(),
                                    serviceLogs = dao.observeServiceLogs().first(),
                                    familyItems = dao.observeFamilyItems().first(),
                                    journalEntries = dao.observeJournalEntries().first(),
                                    downtimeGames = dao.observeDowntimeGames().first(),
                                    phillyTeams = dao.observePhillyTeams().first(),
                                    googleAccounts = dao.getAllGoogleAccounts(),
                                    timeEntries = dao.observeTimeEntries().first(),
                                    clinicPlaybooks = dao.observeClinicPlaybooks().first(),
                                    credentials = dao.observeCredentials().first(),
                                    commissionerLogs = dao.observeCommissionerLogs().first(),
                                )
                                val payload = GoogleDeviceBridge.exportUniversalSyncJson(stateSnap)
                                appCtx.contentResolver.openOutputStream(Uri.parse(persistedUri), "wt")?.use {
                                    it.write(payload.toByteArray(Charsets.UTF_8))
                                }
                                val stamp = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
                                dao.upsertSetting(SettingEntity("lastDriveSyncLabel", "Auto-saved to Drive at $stamp"))
                            }
                        }
                    }

                    GeistNotificationScheduler.refreshSmartAlarms(
                        context = appCtx,
                        shifts = dao.observeShifts().first(),
                        clinics = dao.observeClinics().first(),
                        journalEntries = dao.observeJournalEntries().first(),
                        settings = settings,
                    )
                }
                GeistNotificationScheduler.checkAndPostClinicArrivalPrompt(appCtx, dao)
                GeistCommandWidgetProvider.refreshAllWidgets(appCtx)
                com.geist.commandcenter.wear.PhoneWatchSyncManager.pushLatestFromDbAsync(appCtx)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true
}
