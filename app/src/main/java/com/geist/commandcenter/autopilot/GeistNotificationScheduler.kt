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
import com.geist.commandcenter.network.GmailMessageSummary
import com.geist.commandcenter.network.GoogleDeviceBridge
import com.geist.commandcenter.network.GoogleWorkspaceRestClient
import com.geist.commandcenter.network.UnifiedGoogleEvent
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

object GeistNotificationScheduler {
    const val CHANNEL_COMMUTE = "geist_commute_alerts"
    const val CHANNEL_ANCHOR = "geist_anchor_reminders"

    const val ACTION_LEAVE_BY = "com.geist.commandcenter.ACTION_LEAVE_BY_ALERT"
    const val ACTION_ANCHOR = "com.geist.commandcenter.ACTION_ANCHOR_REMINDER"

    private const val AUTOPILOT_JOB_ID = 19508

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val commuteChannel = NotificationChannel(
            CHANNEL_COMMUTE,
            "Clinic Leave-By Commute Alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts 15 minutes before your Leave-By time from Birdsboro (19508)"
        }
        val anchorChannel = NotificationChannel(
            CHANNEL_ANCHOR,
            "Morning & Evening Anchor Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Gentle daily Morning Anchor & Evening Reflection check-ins"
        }
        nm.createNotificationChannel(commuteChannel)
        nm.createNotificationChannel(anchorChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun schedulePeriodicAutopilotJob(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (scheduler.allPendingJobs.any { it.id == AUTOPILOT_JOB_ID }) return
        val jobInfo = JobInfo.Builder(
            AUTOPILOT_JOB_ID,
            ComponentName(context, GeistAutopilotJobService::class.java),
        )
            .setPeriodic(15 * 60 * 1000L) // Every 15 minutes (Android minimum periodic interval)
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
        val alertsEnabled = settings["autopilotNotificationsEnabled"] != "false"
        if (!alertsEnabled) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nowMillis = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val clinicMap = clinics.associateBy { it.id }
        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE

        // 1. Schedule Leave-By Commute Alerts (15 minutes prior to leaveBy) for upcoming 14 days of shifts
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
                        "Shift starts ${CommuteMath.formatTime12h(shift.startTime)} · ${clinic?.estDriveMinutes ?: 20}m drive · Net reimb: $payout",
                    )
                }
                val reqCode = ("shift:${shift.id}").hashCode()
                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                // 5-minute window alarm requires zero exact-alarm special permission on Android 14–18
                runCatching {
                    alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, 5 * 60 * 1000L, pi)
                }
            }

        // 2. Schedule next Morning Anchor (7:00 AM) and Evening Reflection (8:30 PM)
        val todayStr = today.toString()
        val hasMorningToday = journalEntries.any { it.entryDateIso == todayStr && it.mode == "morning" }
        val hasEveningToday = journalEntries.any { it.entryDateIso == todayStr && it.mode == "evening" }

        val morningTargetDate = if (!hasMorningToday && LocalTime.now().isBefore(LocalTime.of(7, 0))) today else today.plusDays(1)
        val morningTrigger = LocalDateTime.of(morningTargetDate, LocalTime.of(7, 0)).atZone(zone).toInstant().toEpochMilli()
        scheduleAnchorWindow(
            context = context,
            alarmManager = alarmManager,
            reqCode = 7001,
            triggerAt = morningTrigger,
            title = "Morning Anchor Ready",
            body = "Take 2 quiet minutes for your 5 Morning Anchor prompts & check today's command briefing.",
        )

        val eveningTargetDate = if (!hasEveningToday && LocalTime.now().isBefore(LocalTime.of(20, 30))) today else today.plusDays(1)
        val eveningTrigger = LocalDateTime.of(eveningTargetDate, LocalTime.of(20, 30)).atZone(zone).toInstant().toEpochMilli()
        scheduleAnchorWindow(
            context = context,
            alarmManager = alarmManager,
            reqCode = 20301,
            triggerAt = eveningTrigger,
            title = "Evening Reflection Check-In",
            body = "Close out the day with your 5 Evening Reflection prompts & keep your streak going.",
        )
    }

    private fun scheduleAnchorWindow(
        context: Context,
        alarmManager: AlarmManager,
        reqCode: Int,
        triggerAt: Long,
        title: String,
        body: String,
    ) {
        if (triggerAt <= System.currentTimeMillis()) return
        val intent = Intent(context, GeistAlarmReceiver::class.java).apply {
            action = ACTION_ANCHOR
            putExtra("reqCode", reqCode)
            putExtra("title", title)
            putExtra("body", body)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, 10 * 60 * 1000L, pi)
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
                    GeistNotificationScheduler.refreshSmartAlarms(context, shifts, clinics, journal, settings)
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

                    // Hands-free Drive cloud backup if anything changed or persisted Drive target exists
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
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true
}
