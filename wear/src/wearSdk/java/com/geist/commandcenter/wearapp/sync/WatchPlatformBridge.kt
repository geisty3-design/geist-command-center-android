package com.geist.commandcenter.wearapp.sync

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.geist.commandcenter.wearapp.complication.GeistClockComplicationService
import com.geist.commandcenter.wearapp.complication.GeistLeaveByComplicationService
import com.geist.commandcenter.wearapp.model.WatchActionCommand
import com.geist.commandcenter.wearapp.model.WatchSnapshot
import com.geist.commandcenter.wearapp.store.WatchLocalStore
import com.geist.commandcenter.wearapp.tile.GeistWatchTileService
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import java.util.concurrent.TimeUnit

object WatchPlatformBridge {
    const val PATH_SNAPSHOT = "/geist/watch_snapshot"
    const val PATH_COMMAND = "/geist/watch_command"

    fun sendCommandToPhone(context: Context, command: WatchActionCommand): Boolean {
        val json = command.toJson()
        val bytes = json.toByteArray(Charsets.UTF_8)
        var delivered = false

        // 1. Low-latency Bluetooth MessageClient to connected Pixel phone node
        runCatching {
            val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes, 4, TimeUnit.SECONDS)
            for (node in nodes) {
                Tasks.await(
                    Wearable.getMessageClient(context).sendMessage(node.id, PATH_COMMAND, bytes),
                    4,
                    TimeUnit.SECONDS,
                )
                delivered = true
            }
        }

        // 2. Guaranteed queued DataClient fallback so if phone is briefly out of range, it syncs on reconnect
        runCatching {
            val req = PutDataMapRequest.create("$PATH_COMMAND/${command.commandId}").apply {
                dataMap.putString("json", json)
                dataMap.putLong("ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Tasks.await(Wearable.getDataClient(context).putDataItem(req), 4, TimeUnit.SECONDS)
            if (!delivered) {
                WatchLocalStore.updateConnectionStatus("Queued for Pixel Phone")
            } else {
                WatchLocalStore.updateConnectionStatus("Synced with Pixel Phone")
            }
        }
        return delivered
    }

    fun requestSnapshotFromPhone(context: Context): Boolean {
        // First read any cached DataItem already replicated to the watch's Data Layer
        runCatching {
            val items = Tasks.await(Wearable.getDataClient(context).dataItems, 3, TimeUnit.SECONDS)
            try {
                for (i in 0 until items.count) {
                    val item = items.get(i)
                    if (item.uri.path == PATH_SNAPSHOT) {
                        val json = DataMapItem.fromDataItem(item).dataMap.getString("json").orEmpty()
                        if (json.isNotBlank()) {
                            WatchLocalStore.applyPhoneSnapshot(context, json)
                        }
                    }
                }
            } finally {
                items.release()
            }
        }
        return sendCommandToPhone(context, WatchActionCommand(type = "REQUEST_SNAPSHOT"))
    }

    fun refreshWatchSurfaces(context: Context, snapshot: WatchSnapshot) {
        val appCtx = context.applicationContext
        runCatching {
            TileService.getUpdater(appCtx).requestUpdate(GeistWatchTileService::class.java)
        }
        runCatching {
            ComplicationDataSourceUpdateRequester.create(
                appCtx,
                ComponentName(appCtx, GeistClockComplicationService::class.java),
            ).requestUpdateAll()
        }
        runCatching {
            ComplicationDataSourceUpdateRequester.create(
                appCtx,
                ComponentName(appCtx, GeistLeaveByComplicationService::class.java),
            ).requestUpdateAll()
        }
    }

    fun decorateOngoingShiftNotification(
        context: Context,
        notifId: Int,
        builder: NotificationCompat.Builder,
        touchIntent: PendingIntent,
        snapshot: WatchSnapshot,
    ) {
        runCatching {
            val statusText = if (snapshot.isOnBreak) {
                "Break · ${snapshot.activeClinicName}"
            } else {
                "Clocked In · ${snapshot.activeClinicName}"
            }
            val status = Status.Builder()
                .addTemplate(statusText)
                .build()
            val ongoing = OngoingActivity.Builder(context, notifId, builder)
                .setAnimatedIcon(android.R.drawable.ic_menu_recent_history)
                .setStaticIcon(android.R.drawable.ic_menu_recent_history)
                .setTouchIntent(touchIntent)
                .setStatus(status)
                .build()
            ongoing.apply(context)
        }
    }
}

class WatchWearableListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        try {
            for (i in 0 until dataEvents.count) {
                val event = dataEvents.get(i)
                if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WatchPlatformBridge.PATH_SNAPSHOT) {
                    val json = DataMapItem.fromDataItem(event.dataItem).dataMap.getString("json").orEmpty()
                    if (json.isNotBlank()) {
                        WatchLocalStore.applyPhoneSnapshot(applicationContext, json)
                    }
                }
            }
        } finally {
            dataEvents.release()
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == WatchPlatformBridge.PATH_SNAPSHOT) {
            val json = messageEvent.data.toString(Charsets.UTF_8)
            if (json.isNotBlank()) {
                WatchLocalStore.applyPhoneSnapshot(applicationContext, json)
            }
        }
    }
}
