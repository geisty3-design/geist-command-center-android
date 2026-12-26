package com.geist.commandcenter.wearapp.complication

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.geist.commandcenter.wearapp.WatchMainActivity
import com.geist.commandcenter.wearapp.model.WatchFormatters
import com.geist.commandcenter.wearapp.store.WatchLocalStore
import java.util.Locale

class GeistClockComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return buildClockData(
            type = type,
            shortText = "● 4h15m",
            title = "Exeter",
            longText = "Clocked In · Exeter (4h 15m)",
            weeklyHours = 28.5f,
            tapIntent = null,
        )
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        WatchLocalStore.ensureLoaded(applicationContext)
        val snap = WatchLocalStore.snapshot.value
        val nowMs = System.currentTimeMillis()
        val weekHours = snap.weekTotalHours(nowMs).coerceIn(0f, 40f)

        val (shortText, title, longText) = if (snap.isClockedIn) {
            val activeCompact = WatchFormatters.formatCompactHm(snap.activeNetSeconds(nowMs))
            val prefix = if (snap.isOnBreak) "⏸" else "●"
            Triple(
                "$prefix $activeCompact",
                snap.activeClinicName.take(8),
                "${if (snap.isOnBreak) "Break" else "In"} · ${snap.activeClinicName} ($activeCompact)",
            )
        } else {
            val wkStr = String.format(Locale.US, "%.1fh", snap.weekTotalHours(nowMs))
            Triple(
                wkStr,
                "Week",
                "Geist Hours: $wkStr / 40h",
            )
        }

        val openIntent = Intent(applicationContext, WatchMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("startDeck", "clock")
        }
        val tapPi = PendingIntent.getActivity(
            applicationContext,
            9501,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return buildClockData(
            type = request.complicationType,
            shortText = shortText,
            title = title,
            longText = longText,
            weeklyHours = weekHours,
            tapIntent = tapPi,
        )
    }

    private fun buildClockData(
        type: ComplicationType,
        shortText: String,
        title: String,
        longText: String,
        weeklyHours: Float,
        tapIntent: PendingIntent?,
    ): ComplicationData? {
        val desc = PlainComplicationText.Builder(longText).build()
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                text = PlainComplicationText.Builder(shortText).build(),
                contentDescription = desc,
            )
                .setTitle(PlainComplicationText.Builder(title).build())
                .setTapAction(tapIntent)
                .build()

            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                text = PlainComplicationText.Builder(longText).build(),
                contentDescription = desc,
            )
                .setTitle(PlainComplicationText.Builder("Geist Clock").build())
                .setTapAction(tapIntent)
                .build()

            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = weeklyHours.coerceIn(0f, 40f),
                min = 0f,
                max = 40f,
                contentDescription = desc,
            )
                .setText(PlainComplicationText.Builder(shortText).build())
                .setTitle(PlainComplicationText.Builder(title).build())
                .setTapAction(tapIntent)
                .build()

            else -> null
        }
    }
}

class GeistLeaveByComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return buildBriefingData(
            type = type,
            shortText = "6:50 AM",
            title = "Leave",
            longText = "Leave 6:50 AM · Lancaster",
            tapIntent = null,
        )
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        WatchLocalStore.ensureLoaded(applicationContext)
        val snap = WatchLocalStore.snapshot.value

        val (shortText, title, longText) = if (
            snap.isScheduledWorkDayToday &&
            snap.nextShiftLeaveBy12h.isNotBlank() &&
            snap.nextShiftClinicName.isNotBlank()
        ) {
            Triple(
                snap.nextShiftLeaveBy12h,
                snap.nextShiftClinicName.take(8),
                "Leave ${snap.nextShiftLeaveBy12h} · ${snap.nextShiftClinicName}",
            )
        } else if (!snap.isScheduledWorkDayToday && snap.parkedKiaPlace.isNotBlank()) {
            Triple(
                "Parked",
                snap.parkedKiaPlace.take(8),
                "Off-Day · Kia at ${snap.parkedKiaPlace}",
            )
        } else if (!snap.isScheduledWorkDayToday) {
            Triple(
                snap.guardrailShort,
                "Off-Day",
                "Off-Day Driving · ${snap.guardrailLabel}",
            )
        } else {
            Triple(
                snap.guardrailShort,
                "Geist",
                snap.guardrailLabel,
            )
        }

        val openIntent = Intent(applicationContext, WatchMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("startDeck", "briefing")
        }
        val tapPi = PendingIntent.getActivity(
            applicationContext,
            9502,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return buildBriefingData(
            type = request.complicationType,
            shortText = shortText,
            title = title,
            longText = longText,
            tapIntent = tapPi,
        )
    }

    private fun buildBriefingData(
        type: ComplicationType,
        shortText: String,
        title: String,
        longText: String,
        tapIntent: PendingIntent?,
    ): ComplicationData? {
        val desc = PlainComplicationText.Builder(longText).build()
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                text = PlainComplicationText.Builder(shortText).build(),
                contentDescription = desc,
            )
                .setTitle(PlainComplicationText.Builder(title).build())
                .setTapAction(tapIntent)
                .build()

            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                text = PlainComplicationText.Builder(longText).build(),
                contentDescription = desc,
            )
                .setTitle(PlainComplicationText.Builder("Geist Briefing").build())
                .setTapAction(tapIntent)
                .build()

            else -> null
        }
    }
}
