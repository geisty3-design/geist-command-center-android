package com.geist.commandcenter.wearapp.store

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.geist.commandcenter.wearapp.R
import com.geist.commandcenter.wearapp.WatchClockActionReceiver
import com.geist.commandcenter.wearapp.WatchMainActivity
import com.geist.commandcenter.wearapp.model.WatchSnapshot
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pixel Watch 4 Tactile Wrist Alert Engine:
 * 1. Pre-Leave 15-Minute Double-Pulse Wrist Tap before departing Birdsboro (19508).
 * 2. Automatic 51-Clinic Arrival Geofence Triple-Tick Wrist Buzz with 1-tap Clock In.
 */
object WatchWristAlertEngine {
    private const val CHANNEL_WRIST_ALERTS = "geist_watch_wrist_taps"
    private const val PREFS_ALERTS = "geist_watch_alert_dedupe"
    private const val NOTIF_ID_PRE_LEAVE = 9551
    private const val NOTIF_ID_ARRIVAL = 9552

    private fun ensureAlertChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val ch = NotificationChannel(
            CHANNEL_WRIST_ALERTS,
            "Leave-By & Clinic Arrival Wrist Taps",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Gentle double-pulse wrist tap 15m before Leave-By and 1-tap Clock In prompt on clinic arrival"
            enableVibration(true)
        }
        nm.createNotificationChannel(ch)
    }

    private fun hasNotifPerm(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun pulseDoubleWristTap(context: Context) {
        runCatching {
            resolveVibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 140L, 110L, 220L), -1)
            )
        }
    }

    fun pulseTripleArrivalBuzz(context: Context) {
        runCatching {
            resolveVibrator(context)?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0L, 90L, 70L, 90L, 70L, 185L), -1)
            )
        }
    }

    fun syncWristAlerts(context: Context, snapshot: WatchSnapshot) {
        ensureAlertChannel(context)
        schedulePreLeaveWristTap(context, snapshot)
        maybeFireClinicArrivalBuzz(context, snapshot)
    }

    private fun schedulePreLeaveWristTap(context: Context, snapshot: WatchSnapshot) {
        if (snapshot.nextShiftDateIso.isBlank() || snapshot.nextShiftLeaveBy24.isBlank()) return
        val shiftDate = runCatching { LocalDate.parse(snapshot.nextShiftDateIso) }.getOrNull() ?: return
        val leaveTime = runCatching { LocalTime.parse(snapshot.nextShiftLeaveBy24) }.getOrNull() ?: return
        val triggerAt = LocalDateTime.of(shiftDate, leaveTime)
            .minusMinutes(15)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        if (triggerAt <= System.currentTimeMillis()) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, WatchClockActionReceiver::class.java).apply {
            action = WatchClockActionReceiver.ACTION_PRE_LEAVE_TAP
            putExtra("clinicName", snapshot.nextShiftClinicName.ifBlank { snapshot.nextShiftClinicId })
            putExtra("leaveBy12h", snapshot.nextShiftLeaveBy12h)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            9550,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun firePreLeaveWristTapNow(context: Context, clinicName: String, leaveBy12h: String) {
        ensureAlertChannel(context)
        pulseDoubleWristTap(context)
        if (!hasNotifPerm(context)) return

        val openWatch = Intent(context, WatchMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            9553,
            openWatch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_WRIST_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("🚗 Leave 19508 in 15m")
            .setContentText("$clinicName · Leave by $leaveBy12h")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_PRE_LEAVE, notif) }
    }

    private fun maybeFireClinicArrivalBuzz(context: Context, snapshot: WatchSnapshot) {
        if (snapshot.isClockedIn || snapshot.arrivedClinicId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_ALERTS, Context.MODE_PRIVATE)
        val dedupeKey = "${LocalDate.now()}_${snapshot.arrivedClinicId}"
        if (prefs.getString("last_arrival_buzz", "") == dedupeKey) return
        prefs.edit().putString("last_arrival_buzz", dedupeKey).apply()

        val clinicLabel = snapshot.arrivedClinicName.ifBlank { snapshot.arrivedClinicId }
        pulseTripleArrivalBuzz(context)
        if (!hasNotifPerm(context)) return

        val clockInIntent = Intent(context, WatchClockActionReceiver::class.java).apply {
            action = WatchClockActionReceiver.ACTION_CLOCK_IN
            putExtra("clinicId", snapshot.arrivedClinicId)
        }
        val clockInPi = PendingIntent.getBroadcast(
            context,
            9554,
            clockInIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val openWatch = Intent(context, WatchMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            9555,
            openWatch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_WRIST_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("📍 Arrived · $clinicLabel")
            .setContentText("Tap Clock In to start your shift")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, "Clock In", clockInPi)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_ARRIVAL, notif) }
    }
}
