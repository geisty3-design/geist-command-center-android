package com.geist.commandcenter.wearapp.sync

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import com.geist.commandcenter.wearapp.model.WatchActionCommand
import com.geist.commandcenter.wearapp.model.WatchSnapshot

object WatchPlatformBridge {
    fun sendCommandToPhone(context: Context, command: WatchActionCommand): Boolean = false

    fun requestSnapshotFromPhone(context: Context): Boolean = false

    fun refreshWatchSurfaces(context: Context, snapshot: WatchSnapshot) {
        // Offline verification build stub — Tile & Complication services active in wearSdk release build
    }

    fun decorateOngoingShiftNotification(
        context: Context,
        notifId: Int,
        builder: NotificationCompat.Builder,
        touchIntent: PendingIntent,
        snapshot: WatchSnapshot,
    ) {
        // OngoingActivity watch-face chip attached in wearSdk release build
    }
}
