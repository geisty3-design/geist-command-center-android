package com.geist.commandcenter.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
import com.geist.commandcenter.data.WeeklyGuardrails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

class GeistCommandWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                renderWidgetsInternal(context, appWidgetManager, appWidgetIds)
            }
            pending.finish()
        }
    }

    companion object {
        fun refreshAllWidgets(context: Context) {
            GeistCompactClockWidgetProvider.refreshAllWidgets(context)
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, GeistCommandWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        renderWidgetsInternal(context, mgr, ids)
                    }
                }
            }
        }

        private suspend fun renderWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val dao = GeistDatabase.getInstance(context).dao()
            val today = LocalDate.now()
            val todayIso = today.toString()
            val guardrail = WeeklyGuardrails.ruleFor(today.dayOfWeek)
            val clinics = dao.observeClinics().first().associateBy { it.id }
            val shifts = dao.observeShifts().first()
            val timeEntries = dao.observeTimeEntries().first()
            val activeEntry = timeEntries.firstOrNull { it.isActive }

            val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
            val nextShift = shifts
                .filter { it.dateIso > todayIso }
                .minByOrNull { it.dateIso }

            val monday = TimeClockMath.mondayOfWeek(today)
            val sunday = monday.plusDays(6)
            val nowMs = System.currentTimeMillis()
            val weekSeconds = timeEntries
                .filter { e ->
                    val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                    !d.isBefore(monday) && !d.isAfter(sunday)
                }
                .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
            val weekHrs = String.format(Locale.US, "%.2f", TimeClockMath.decimalHours(weekSeconds))

            val headline = when {
                todayShift != null -> {
                    val cName = clinics[todayShift.clinicId]?.name ?: todayShift.clinicId
                    "Today: $cName"
                }
                activeEntry != null -> {
                    val cName = if (activeEntry.clinicId == "admin") "Admin" else clinics[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                    "Active Shift · $cName"
                }
                nextShift != null -> {
                    val cName = clinics[nextShift.clinicId]?.name ?: nextShift.clinicId
                    "Next: $cName (${nextShift.dateIso})"
                }
                else -> "Geist Command Center · Ready"
            }

            val subline = when {
                todayShift != null ->
                    "Leave 19508 by ${CommuteMath.formatTime12h(todayShift.leaveBy)} · ${CommuteMath.formatTime12h(todayShift.startTime)}–${CommuteMath.formatTime12h(todayShift.endTime)}"
                else -> "${guardrail.label} · Week: ${weekHrs}h / 40h"
            }

            val openClockIntent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse("com.geist.commandcenter://tab/CLOCK")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openClockPi = PendingIntent.getActivity(
                context,
                9100,
                openClockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_geist_command)
                views.setTextViewText(R.id.widget_eyebrow, "GEIST · ${today.dayOfWeek.name.take(3)}")
                views.setTextViewText(R.id.widget_guardrail_pill, guardrail.shortLabel)
                views.setTextViewText(R.id.widget_shift_headline, headline)
                views.setTextViewText(R.id.widget_shift_subline, subline)
                views.setOnClickPendingIntent(R.id.widget_root, openClockPi)

                if (activeEntry == null) {
                    views.setViewVisibility(R.id.widget_chronometer, View.GONE)
                    views.setViewVisibility(R.id.widget_secondary_btn, View.GONE)
                    views.setTextViewText(R.id.widget_clock_status, "Off Clock · ${weekHrs}h wk")
                    views.setTextViewText(R.id.widget_primary_btn, "Clock In")

                    val targetClinic = todayShift?.clinicId ?: timeEntries.firstOrNull()?.clinicId ?: "exeter"
                    val clockInIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                        action = GeistNotificationScheduler.ACTION_CLOCK_IN
                        putExtra("clinicId", targetClinic)
                    }
                    val clockInPi = PendingIntent.getBroadcast(
                        context,
                        9101,
                        clockInIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.widget_primary_btn, clockInPi)
                } else {
                    val netSec = TimeClockMath.netWorkedSeconds(activeEntry, nowMs)
                    val baseElapsed = SystemClock.elapsedRealtime() - (netSec * 1000L)
                    views.setViewVisibility(R.id.widget_chronometer, View.VISIBLE)
                    views.setChronometer(R.id.widget_chronometer, baseElapsed, null, !activeEntry.isOnBreak)

                    val locName = if (activeEntry.clinicId == "admin") "Admin" else clinics[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                    views.setTextViewText(
                        R.id.widget_clock_status,
                        if (activeEntry.isOnBreak) "⏸ On Break · $locName" else "● Clocked In · $locName",
                    )

                    views.setViewVisibility(R.id.widget_secondary_btn, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_secondary_btn,
                        if (activeEntry.isOnBreak) "Resume" else "Break",
                    )
                    val breakIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                        action = GeistNotificationScheduler.ACTION_CLOCK_TOGGLE_BREAK
                        putExtra("entryId", activeEntry.id)
                    }
                    val breakPi = PendingIntent.getBroadcast(
                        context,
                        9102,
                        breakIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.widget_secondary_btn, breakPi)

                    views.setTextViewText(R.id.widget_primary_btn, "Clock Out")
                    val outIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                        action = GeistNotificationScheduler.ACTION_CLOCK_OUT
                        putExtra("entryId", activeEntry.id)
                    }
                    val outPi = PendingIntent.getBroadcast(
                        context,
                        9103,
                        outIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.widget_primary_btn, outPi)
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
