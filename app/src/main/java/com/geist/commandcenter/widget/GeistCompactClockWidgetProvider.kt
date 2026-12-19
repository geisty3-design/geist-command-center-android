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
            val activeEntry = timeEntries.firstOrNull { it.isActive }
            val todayShift = shifts.firstOrNull { it.dateIso == todayIso }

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

            val openClockIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("com.geist.commandcenter://tab/CLOCK")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openClockPi = PendingIntent.getActivity(
                context,
                9200,
                openClockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_geist_compact_clock)
                views.setOnClickPendingIntent(R.id.compact_widget_root, openClockPi)
                views.setProgressBar(R.id.compact_widget_progress, 400, progressVal, false)

                if (activeEntry == null) {
                    views.setViewVisibility(R.id.compact_widget_chrono, View.GONE)
                    views.setViewVisibility(R.id.compact_widget_primary_text, View.VISIBLE)
                    val targetClinicId = todayShift?.clinicId ?: timeEntries.firstOrNull()?.clinicId ?: "exeter"
                    val cName = if (targetClinicId == "admin") "Admin" else clinics[targetClinicId]?.name ?: targetClinicId

                    if (todayShift != null) {
                        views.setTextViewText(R.id.compact_widget_eyebrow, "LEAVE BY ${CommuteMath.formatTime12h(todayShift.leaveBy)}")
                        views.setTextViewText(R.id.compact_widget_primary_text, cName)
                    } else {
                        views.setTextViewText(R.id.compact_widget_eyebrow, "OFF CLOCK")
                        views.setTextViewText(R.id.compact_widget_primary_text, "$cName Ready")
                    }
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
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}

/**
 * Publishes live context-aware Pixel Home-Screen Long-Press Shortcuts
 * (e.g., "Clock In · Lancaster" or "Clock Out · Exeter", "Scan Schedule", "Hop-In Kia").
 */
object DynamicShortcutPublisher {
    suspend fun refreshDynamicShortcuts(context: Context) {
        val sm = context.getSystemService(ShortcutManager::class.java) ?: return
        val dao = GeistDatabase.getInstance(context).dao()
        val todayIso = LocalDate.now().toString()
        val clinics = dao.observeClinics().first().associateBy { it.id }
        val todayShift = dao.observeShifts().first().firstOrNull { it.dateIso == todayIso }
        val activeEntry = dao.getActiveTimeEntry()

        val clockLabelShort: String
        val clockLabelLong: String
        val clockUri: String

        if (activeEntry != null && activeEntry.isActive) {
            val cName = if (activeEntry.clinicId == "admin") "Admin" else clinics[activeEntry.clinicId]?.name ?: activeEntry.clinicId
            clockLabelShort = "Clock Out · $cName"
            clockLabelLong = "Clock Out of $cName Shift"
            clockUri = "com.geist.commandcenter://action/quick-punch"
        } else {
            val targetId = todayShift?.clinicId ?: "exeter"
            val cName = clinics[targetId]?.name ?: "Clinic"
            clockLabelShort = "Clock In · $cName"
            clockLabelLong = "1-Tap Clock In at $cName"
            clockUri = "com.geist.commandcenter://action/quick-punch"
        }

        val quickPunchShortcut = ShortcutInfo.Builder(context, "dyn_quick_punch")
            .setShortLabel(clockLabelShort.take(22))
            .setLongLabel(clockLabelLong.take(32))
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher_round))
            .setIntent(
                Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse(clockUri)
                }
            )
            .setRank(0)
            .build()

        runCatching {
            sm.dynamicShortcuts = listOf(quickPunchShortcut)
        }
    }
}
