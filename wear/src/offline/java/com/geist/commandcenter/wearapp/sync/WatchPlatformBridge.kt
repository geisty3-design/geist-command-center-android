package com.geist.commandcenter.wearapp.sync

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.geist.commandcenter.wearapp.model.WatchActionCommand
import com.geist.commandcenter.wearapp.model.WatchSnapshot

object WatchPlatformBridge {
    fun sendCommandToPhone(context: Context, command: WatchActionCommand): Boolean = false

    fun requestSnapshotFromPhone(context: Context): Boolean = false

    fun refreshWatchSurfaces(context: Context, snapshot: WatchSnapshot) {}

    fun decorateOngoingShiftNotification(
        context: Context,
        notifId: Int,
        builder: NotificationCompat.Builder,
        touchIntent: PendingIntent,
        snapshot: WatchSnapshot,
    ) {}
}

class WatchWearableListenerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
