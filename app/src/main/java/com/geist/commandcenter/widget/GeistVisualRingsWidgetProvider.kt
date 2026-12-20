package com.geist.commandcenter.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.widget.RemoteViews
import com.geist.commandcenter.MainActivity
import com.geist.commandcenter.R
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

/**
 * Wave 5.3: Designer 4x2 Material You Visual Radial-Ring Home-Screen Widget.
 * Draws crisp anti-aliased radial gauges (Leave-By, 40h Weekly Hours, 2023 Kia Soul Oil)
 * + Mon–Sun Guardrail Day Dots with zero paragraphs of text.
 */
class GeistVisualRingsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                renderVisualWidgets(context, appWidgetManager, appWidgetIds)
            }
            pending.finish()
        }
    }

    companion object {
        fun refreshAllVisualWidgets(context: Context) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, GeistVisualRingsWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        renderVisualWidgets(context, mgr, ids)
                    }
                }
            }
        }

        private suspend fun renderVisualWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val dao = GeistDatabase.getInstance(context).dao()
            val today = LocalDate.now()
            val todayIso = today.toString()
            val clinics = dao.observeClinics().first().associateBy { it.id }
            val shifts = dao.observeShifts().first()
            val vehicles = dao.observeVehicles().first()
            val timeEntries = dao.observeTimeEntries().first()
            val familyItems = dao.observeFamilyItems().first()

            val activeEntry = timeEntries.firstOrNull { it.isActive }
            val nextShift = shifts.filter { it.dateIso >= todayIso }.minByOrNull { it.dateIso }

            val monday = TimeClockMath.mondayOfWeek(today)
            val sunday = monday.plusDays(6)
            val nowMs = System.currentTimeMillis()
            val weekSeconds = timeEntries
                .filter { e ->
                    val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull() ?: return@filter false
                    !d.isBefore(monday) && !d.isAfter(sunday)
                }
                .sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
            val weekHours = TimeClockMath.decimalHours(weekSeconds)

            val kia = vehicles.firstOrNull { it.id == "kia-2023" } ?: vehicles.firstOrNull()
            val hasOdo = kia != null && kia.odometer > 0
            val oilLeft = if (hasOdo) (kia!!.oilIntervalMiles - (kia.odometer - kia.lastOilOdometer)).coerceAtLeast(0) else 0
            val oilInterval = (kia?.oilIntervalMiles ?: 5000).coerceAtLeast(1)
            val oilFrac = if (hasOdo) (oilLeft.toFloat() / oilInterval.toFloat()).coerceIn(0f, 1f) else 0f
            val openFamily = familyItems.count { !it.completed }

            val headline = when {
                activeEntry != null -> {
                    val cName = clinics[activeEntry.clinicId]?.name ?: activeEntry.clinicId
                    "ON SHIFT · ${cName.uppercase(Locale.US)}"
                }
                nextShift != null -> {
                    val cName = clinics[nextShift.clinicId]?.name ?: nextShift.clinicId
                    val dayTag = if (nextShift.dateIso == todayIso) "TODAY" else nextShift.dateIso.takeLast(5)
                    "$dayTag · ${cName.uppercase(Locale.US)}"
                }
                else -> WeeklyGuardrails.ruleFor(today.dayOfWeek).shortLabel.uppercase(Locale.US)
            }

            val leaveBig = when {
                activeEntry != null -> TimeClockMath.formatHoursMinutes(TimeClockMath.netWorkedSeconds(activeEntry, nowMs))
                nextShift != null -> CommuteMath.formatTime12h(nextShift.leaveBy)
                else -> "$openFamily Open"
            }
            val leaveSub = when {
                activeEntry != null -> if (activeEntry.isOnBreak) "ON BREAK" else "LIVE SHIFT"
                nextShift != null -> "LEAVE 19508 BY"
                else -> "FAMILY & SCOUTS"
            }

            val shiftDatesThisWeek = shifts
                .filter { it.dateIso >= monday.toString() && it.dateIso <= sunday.toString() }
                .map { it.dateIso }
                .toSet()

            val bmp = drawVisualRingsBitmap(
                headline = headline,
                leftPrimary = leaveBig,
                leftSecondary = leaveSub,
                weekHours = weekHours,
                oilMilesLeft = oilLeft,
                oilFraction = oilFrac,
                hasOdometerSet = hasOdo,
                todayDowIndex = today.dayOfWeek.value - 1, // 0 Mon .. 6 Sun
                shiftDayIndices = (0..6).filter { monday.plusDays(it.toLong()).toString() in shiftDatesThisWeek }.toSet(),
            )

            fun tabPendingIntent(tabName: String, reqCode: Int): PendingIntent {
                val intent = Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse("com.geist.commandcenter://tab/$tabName")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                return PendingIntent.getActivity(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }

            val todayPi = tabPendingIntent("RHYTHM", 9510)
            val clockPi = tabPendingIntent("CLOCK", 9511)
            val kiaPi = tabPendingIntent("CLINIC", 9512)

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_geist_visual_rings)
                views.setImageViewBitmap(R.id.visual_rings_canvas_image, bmp)
                views.setOnClickPendingIntent(R.id.visual_zone_today, todayPi)
                views.setOnClickPendingIntent(R.id.visual_zone_clock, clockPi)
                views.setOnClickPendingIntent(R.id.visual_zone_kia, kiaPi)
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }

        private fun drawVisualRingsBitmap(
            headline: String,
            leftPrimary: String,
            leftSecondary: String,
            weekHours: Double,
            oilMilesLeft: Int,
            oilFraction: Float,
            hasOdometerSet: Boolean,
            todayDowIndex: Int,
            shiftDayIndices: Set<Int>,
        ): Bitmap {
            val w = 900
            val h = 400
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(0xFF091B13.toInt(), 0xFF122E21.toInt(), 0xFF0B1F16.toInt()),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 48f, 48f, bgPaint)

            // Top Frosted Header Pill + Mon..Sun Day Dots
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF3CE7A.toInt()
                textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(headline.take(30), 42f, 54f, headerPaint)

            val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
            val dotTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 18f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            dayLetters.forEachIndexed { idx, letter ->
                val cx = 632f + idx * 36f
                val cy = 46f
                val isToday = idx == todayDowIndex
                val hasShift = idx in shiftDayIndices
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = when {
                        isToday -> 0xFFE3B65B.toInt()
                        hasShift -> 0xFF34D399.toInt()
                        else -> 0x26FFFFFF
                    }
                }
                canvas.drawCircle(cx, cy, 14f, dotPaint)
                dotTextPaint.color = if (isToday || hasShift) 0xFF081711.toInt() else 0xFFD5E6DC.toInt()
                canvas.drawText(letter, cx, cy + 6f, dotTextPaint)
            }

            // Left Block: Leave-By / Live Shift Big Readout
            val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44040D09 }
            canvas.drawRoundRect(RectF(36f, 88f, 344f, 362f), 36f, 36f, boxPaint)

            val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFF3CE7A.toInt()
                textSize = 20f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(leftSecondary, 62f, 144f, subLabelPaint)

            val bigValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 56f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(leftPrimary.take(10), 62f, 232f, bigValuePaint)

            val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFB5CEC1.toInt()
                textSize = 20f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText("Tap → Today", 62f, 326f, hintPaint)

            // Center Radial Ring: 40h Weekly Hours
            drawGauge(
                canvas = canvas,
                cx = 486f,
                cy = 228f,
                radius = 96f,
                fraction = (weekHours / 40.0).toFloat().coerceIn(0f, 1f),
                arcColor = if (weekHours > 40.0) 0xFFF3CE7A.toInt() else 0xFF34D399.toInt(),
                primary = String.format(Locale.US, "%.1fh", weekHours),
                secondary = "40H WEEK",
            )

            // Right Radial Ring: 2023 Kia Soul Oil Remaining
            drawGauge(
                canvas = canvas,
                cx = 748f,
                cy = 228f,
                radius = 96f,
                fraction = oilFraction,
                arcColor = if (hasOdometerSet && oilMilesLeft < 600) 0xFFF87171.toInt() else 0xFFE3B65B.toInt(),
                primary = if (hasOdometerSet) String.format(Locale.US, "%,d", oilMilesLeft) else "Set",
                secondary = if (hasOdometerSet) "KIA OIL MI" else "KIA ODO",
            )

            return bmp
        }

        private fun drawGauge(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            radius: Float,
            fraction: Float,
            arcColor: Int,
            primary: String,
            secondary: String,
        ) {
            val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x26FFFFFF
                style = Paint.Style.STROKE
                strokeWidth = 18f
                strokeCap = Paint.Cap.ROUND
            }
            val activePaint = Paint(trackPaint).apply {
                color = arcColor
            }
            canvas.drawArc(rect, 135f, 270f, false, trackPaint)
            if (fraction > 0f) {
                canvas.drawArc(rect, 135f, 270f * fraction, false, activePaint)
            }

            val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 36f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFB8D0C3.toInt()
                textSize = 18f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(primary, cx, cy + 6f, pPaint)
            canvas.drawText(secondary, cx, cy + 36f, sPaint)
        }
    }
}
