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
import com.geist.commandcenter.data.GeistDatabase
import com.geist.commandcenter.data.HomeScreenWidgetV70BriefEngine
import com.geist.commandcenter.data.TimeClockMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class GeistQuickStrip4x1WidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                renderStripWidgets(context, appWidgetManager, appWidgetIds)
            }
            pending.finish()
        }
    }

    companion object {
        fun refreshAllStripWidgets(context: Context) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, GeistQuickStrip4x1WidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        renderStripWidgets(context, mgr, ids)
                    }
                }
            }
        }

        private fun buildTabPi(context: Context, reqCode: Int, uriString: String): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(uriString)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private suspend fun renderStripWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val dao = GeistDatabase.getInstance(context).dao()
            val todayIso = LocalDate.now().toString()
            val clinics = dao.observeClinics().first()
            val shifts = dao.observeShifts().first()
            val timeEntries = dao.observeTimeEntries().first()
            val vehicles = dao.observeVehicles().first()
            val familyItems = dao.observeFamilyItems().first()
            val settings = dao.observeSettings().first().associate { it.key to it.value }
            val nowMs = System.currentTimeMillis()

            val snap = HomeScreenWidgetV70BriefEngine.buildSnapshot(
                todayIso = todayIso,
                clinics = clinics,
                shifts = shifts,
                timeEntries = timeEntries,
                vehicles = vehicles,
                familyItems = familyItems,
                settings = settings,
                nowEpochMs = nowMs,
            )
            val activeEntry = timeEntries.firstOrNull { it.isActive }
            val todayShift = shifts.firstOrNull { it.dateIso == todayIso }

            val openTodayPi = buildTabPi(context, 9400, "com.geist.commandcenter://tab/RHYTHM")
            val openDrivingPi = buildTabPi(context, 9401, "com.geist.commandcenter://tab/DRIVING")

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_geist_strip_4x1)
                views.setOnClickPendingIntent(R.id.strip4x1_root, openTodayPi)
                views.setOnClickPendingIntent(R.id.strip4x1_kia_btn, openDrivingPi)
                views.setTextViewText(R.id.strip4x1_status_title, snap.fourByOneStatusTitle)
                views.setTextViewText(
                    R.id.strip4x1_kia_odo,
                    "${snap.fourByOneKiaOdoLine} · ${snap.fourByTwoBedtimeBadge}",
                )
                views.setTextViewText(R.id.strip4x1_clock_btn, snap.fourByOneButtonLabel)

                if (activeEntry != null) {
                    val netSec = TimeClockMath.netWorkedSeconds(activeEntry, nowMs)
                    val baseElapsed = SystemClock.elapsedRealtime() - (netSec * 1000L)
                    views.setViewVisibility(R.id.strip4x1_chrono, View.VISIBLE)
                    views.setChronometer(R.id.strip4x1_chrono, baseElapsed, null, !activeEntry.isOnBreak)

                    val outIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                        action = GeistNotificationScheduler.ACTION_CLOCK_OUT
                        putExtra("entryId", activeEntry.id)
                    }
                    val outPi = PendingIntent.getBroadcast(
                        context,
                        9402,
                        outIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.strip4x1_clock_btn, outPi)
                } else {
                    views.setViewVisibility(R.id.strip4x1_chrono, View.GONE)
                    val targetClinic = todayShift?.clinicId ?: timeEntries.firstOrNull()?.clinicId ?: "exeter"
                    val inIntent = Intent(context, GeistAlarmReceiver::class.java).apply {
                        action = GeistNotificationScheduler.ACTION_CLOCK_IN
                        putExtra("clinicId", targetClinic)
                    }
                    val inPi = PendingIntent.getBroadcast(
                        context,
                        9403,
                        inIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    views.setOnClickPendingIntent(R.id.strip4x1_clock_btn, inPi)
                }

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
