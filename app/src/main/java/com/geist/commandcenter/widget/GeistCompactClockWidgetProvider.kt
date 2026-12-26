package com.geist.commandcenter.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.geist.commandcenter.MainActivity
import com.geist.commandcenter.R
import com.geist.commandcenter.autopilot.GeistAlarmReceiver
import com.geist.commandcenter.autopilot.GeistNotificationScheduler
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine
import com.geist.commandcenter.data.OrganizationSectionEngine
import com.geist.commandcenter.data.TimeClockMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

class GeistCompactClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                renderCompactWidgets(context, appWidgetManager, appWidgetIds)
            }
            pending.finish()
        }
    }

    companion object {
        fun refreshAllWidgets(context: Context) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    DynamicShortcutPublisher.refreshDynamicShortcuts(context)
                    GeistVisualRingsWidgetProvider.refreshAllVisualWidgets(context)
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, GeistCompactClockWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        renderCompactWidgets(context, mgr, ids)
                    }
                }
            }
        }

        private fun buildActivityPi(context: Context, reqCode: Int, uri: String): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(uri)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private suspend fun renderCompactWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val dao = GeistDatabase.getInstance(context).dao()
            val today = LocalDate.now()
            val todayIso = today.toString()
            val clinics = dao.observeClinics().first().associateBy { it.id }
            val shifts = dao.observeShifts().first()
            val timeEntries = dao.observeTimeEntries().first()
            val vehicles = dao.observeVehicles().first()
            val settings = dao.observeSettings().first().associate { it.key to it.value }

            val activeEntry = timeEntries.firstOrNull { it.isActive }
            val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
            val isWorkDayToday = OrganizationSectionEngine.isScheduledToWorkOnDate(
                dateIso = todayIso,
                shifts = shifts,
                timeEntries = timeEntries,
            )

            val monday = TimeClockMath.mondayOfWeek(today)
            val sunday = monday.plusDays(6)
            val nowMs = System.currentTimeMillis()
            val weekSeconds = timeEntries
                .filter { e ->
                    val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                    !d.isBefore(monday) && !d.isAfter(sunday)
                }
                .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
            val weekDecimal = TimeClockMath.decimalHours(weekSeconds)
            val weekHrsStr = String.format(Locale.US, "%.1f", weekDecimal)
            val progressVal = (weekDecimal * 10.0).toInt().coerceIn(0, 400)

            val openWorkPi = buildActivityPi(context, 9200, "com.geist.commandcenter://tab/WORK")
            val openDrivingPi = buildActivityPi(context, 9204, "com.geist.commandcenter://action/pin-kia")

            val activeVehicle = vehicles.firstOrNull { it.id == (settings["activeVehicleId"] ?: "kia-2023") }
                ?: vehicles.firstOrNull()
            val oilProgress = activeVehicle?.let {
                val used = (it.odometer - it.lastOilOdometer).coerceAtLeast(0)
                val remRatio = (1.0 - (used.toDouble() / it.oilIntervalMiles.coerceAtLeast(1).toDouble())).coerceIn(0.0, 1.0)
                (remRatio * 400.0).toInt()
            } ?: 350
            val oilMilesLeft = activeVehicle?.let { (it.lastOilOdometer + it.oilIntervalMiles) - it.odometer } ?: 3500
            val parkedPin = KiaCockpitAndParkedPinEngine.parseParkedPinJson(
                settings[KiaCockpitAndParkedPinEngine.SETTINGS_KEY_LAST_PARKED_KIA_JSON]
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_geist_compact_clock)

                if (activeEntry != null) {
                    views.setOnClickPendingIntent(R.id.compact_widget_root, openWorkPi)
                    views.setProgressBar(R.id.compact_widget_progress, 400, progressVal, false)
                    val locName = if (activeEntry.clinicId == "admin") "Admin" else clinics[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                    val netSec = TimeClockMath.netWorkedSeconds(activeEntry, nowMs)
                    val baseElapsed = SystemClock.elapsedRealtime() - (netSec * 1000L)

                    views.setTextViewText(
                        R.id.compact_widget_eyebrow,
                        if (activeEntry.isOnBreak) "⏸ BREAK · ${locName.uppercase()}" else "● ${locName.uppercase()}",
                    )
                    views.setViewVisibility(R.id.compact_widget_primary_text, View.GONE)
                    views.setViewVisibility(R.id.compact_widget_chrono, View.VISIBLE)
                    views.setChronometer(R.id.compact_widget_chrono, baseElapsed, null, !activeEntry.isOnBreak)
                    views.setTextViewText(R.id.compact_widget_subtext, "${weekHrsStr}h / 40h wk")
                    views.setTextViewText(R.id.compact_widget_btn, "Clock Out")

                    val outIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                        action = GeistNotificationScheduler.ACTION_CLOCK_OUT
                        putExtra("entryId", activeEntry.id)
                    }
                    val outPi = PendingIntent.getBroadcast(
                        context,
                        9202,
                        outIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.compact_widget_btn, outPi)
                } else if (isWorkDayToday) {
                    views.setOnClickPendingIntent(R.id.compact_widget_root, openWorkPi)
                    views.setProgressBar(R.id.compact_widget_progress, 400, progressVal, false)
                    views.setViewVisibility(R.id.compact_widget_chrono, View.GONE)
                    views.setViewVisibility(R.id.compact_widget_primary_text, View.VISIBLE)

                    val targetClinicId = todayShift?.clinicId ?: timeEntries.firstOrNull()?.clinicId ?: "exeter"
                    val cName = if (targetClinicId == "admin") "Admin" else clinics[targetClinicId]?.name ?: targetClinicId

                    views.setTextViewText(
                        R.id.compact_widget_eyebrow,
                        if (todayShift != null) "WORK · LEAVE ${CommuteMath.formatTime12h(todayShift.leaveBy)}" else "WORK SHIFT",
                    )
                    views.setTextViewText(R.id.compact_widget_primary_text, cName)
                    views.setTextViewText(R.id.compact_widget_subtext, "${weekHrsStr}h / 40h this wk")
                    views.setTextViewText(R.id.compact_widget_btn, "Clock In")

                    val clockInIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                        action = GeistNotificationScheduler.ACTION_CLOCK_IN
                        putExtra("clinicId", targetClinicId)
                    }
                    val clockInPi = PendingIntent.getBroadcast(
                        context,
                        9201,
                        clockInIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.compact_widget_btn, clockInPi)
                } else {
                    // OFF-DAY DRIVING & PARKED KIA QUICK-ACTION PILL
                    views.setOnClickPendingIntent(R.id.compact_widget_root, openDrivingPi)
                    views.setProgressBar(R.id.compact_widget_progress, 400, oilProgress, false)
                    views.setViewVisibility(R.id.compact_widget_chrono, View.GONE)
                    views.setViewVisibility(R.id.compact_widget_primary_text, View.VISIBLE)

                    views.setTextViewText(R.id.compact_widget_eyebrow, "OFF-DAY · DRIVING")
                    views.setTextViewText(
                        R.id.compact_widget_primary_text,
                        if (parkedPin != null && parkedPin.placeLabel.isNotBlank()) parkedPin.placeLabel else "2023 Kia Soul",
                    )
                    views.setTextViewText(R.id.compact_widget_subtext, "Oil ${oilMilesLeft} mi left")
                    views.setTextViewText(R.id.compact_widget_btn, "🅿️ Kia & Pin")
                    views.setOnClickPendingIntent(R.id.compact_widget_btn, openDrivingPi)
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}

/**
 * Publishes live day-aware Pixel Home-Screen Long-Press Shortcuts
 * (Workday: Quick Punch + Work Hub; Off-Day: Driving & Parked Kia + Scouting & Kids).
 */
object DynamicShortcutPublisher {
    suspend fun refreshDynamicShortcuts(context: Context) {
        val sm = context.getSystemService(ShortcutManager::class.java) ?: return
        val dao = GeistDatabase.getInstance(context).dao()
        val todayIso = LocalDate.now().toString()
        val clinics = dao.observeClinics().first().associateBy { it.id }
        val shifts = dao.observeShifts().first()
        val timeEntries = dao.observeTimeEntries().first()
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val activeEntry = dao.getActiveTimeEntry()
        val isWorkDay = OrganizationSectionEngine.isScheduledToWorkOnDate(todayIso, shifts, timeEntries)

        val shortcuts = mutableListOf<ShortcutInfo>()

        if (isWorkDay || activeEntry != null) {
            val (shortLbl, longLbl) = if (activeEntry != null && activeEntry.isActive) {
                val cName = if (activeEntry.clinicId == "admin") "Admin" else clinics[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                "Clock Out · $cName" to "Clock Out of $cName Shift"
            } else {
                val targetId = todayShift?.clinicId ?: "exeter"
                val cName = clinics[targetId]?.name ?: "Clinic"
                "Clock In · $cName" to "1-Tap Clock In at $cName"
            }
            shortcuts.add(
                ShortcutInfo.Builder(context, "dyn_quick_punch")
                    .setShortLabel(shortLbl.take(22))
                    .setLongLabel(longLbl.take(32))
                    .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher_round))
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            data = Uri.parse("com.geist.commandcenter://action/quick-punch")
                        }
                    )
                    .setRank(0)
                    .build()
            )
        } else {
            shortcuts.add(
                ShortcutInfo.Builder(context, "dyn_offday_driving")
                    .setShortLabel("Driving & Kia Pin")
                    .setLongLabel("Open Off-Day Driving & Parked Kia")
                    .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher_round))
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            data = Uri.parse("com.geist.commandcenter://action/pin-kia")
                        }
                    )
                    .setRank(0)
                    .build()
            )
        }

        shortcuts.add(
            ShortcutInfo.Builder(context, "dyn_scouting_hub")
                .setShortLabel("Scouting & Kids")
                .setLongLabel("Open 18 Badges & Kids' Scouting")
                .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher_round))
                .setIntent(
                    Intent(context, MainActivity::class.java).apply {
                        action = Intent.ACTION_VIEW
                        data = Uri.parse("com.geist.commandcenter://tab/SCOUTING")
                    }
                )
                .setRank(1)
                .build()
        )

        runCatching {
            sm.dynamicShortcuts = shortcuts
        }
    }
}
