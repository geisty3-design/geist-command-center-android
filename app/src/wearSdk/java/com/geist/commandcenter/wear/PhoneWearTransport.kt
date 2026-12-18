package com.geist.commandcenter.wear

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import java.util.concurrent.TimeUnit

object PhoneWearTransport {

    fun listConnectedWatchNodes(context: Context): List<ConnectedWatchNode> {
        return runCatching {
            val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes, 3, TimeUnit.SECONDS)
            nodes.map { n ->
                ConnectedWatchNode(
                    id = n.id,
                    displayName = n.displayName.ifBlank { "Pixel Watch 4" },
                    isNearby = n.isNearby,
                )
            }
        }.getOrDefault(emptyList())
    }

    fun pushSnapshotToWatch(context: Context, snapshotJson: String): Int {
        var sentNodes = 0
        val bytes = snapshotJson.toByteArray(Charsets.UTF_8)

        // 1. Replicated DataClient payload (persists across Bluetooth reconnects)
        runCatching {
            val req = PutDataMapRequest.create(PhoneWatchSyncManager.PATH_SNAPSHOT).apply {
                dataMap.putString("json", snapshotJson)
                dataMap.putLong("ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Tasks.await(Wearable.getDataClient(context).putDataItem(req), 4, TimeUnit.SECONDS)
        }

        // 2. Instant MessageClient delivery to all currently connected watches
        runCatching {
            val nodes = Tasks.await(Wearable.getNodeClient(context).connectedNodes, 3, TimeUnit.SECONDS)
            for (node in nodes) {
                Tasks.await(
                    Wearable.getMessageClient(context).sendMessage(
                        node.id,
                        PhoneWatchSyncManager.PATH_SNAPSHOT,
                        bytes,
                    ),
                    4,
                    TimeUnit.SECONDS,
                )
                sentNodes++
            }
        }
        return sentNodes
    }
}

class PhoneWearableListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == PhoneWatchSyncManager.PATH_COMMAND) {
            val raw = messageEvent.data.toString(Charsets.UTF_8)
            PhoneWatchSyncManager.handleIncomingWatchCommandAsync(applicationContext, raw)
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        try {
            for (i in 0 until dataEvents.count) {
                val event = dataEvents.get(i)
                val path = event.dataItem.uri.path.orEmpty()
                if (event.type == DataEvent.TYPE_CHANGED &&
                    path.startsWith(PhoneWatchSyncManager.PATH_COMMAND)
                ) {
                    val raw = DataMapItem.fromDataItem(event.dataItem).dataMap.getString("json").orEmpty()
                    if (raw.isNotBlank()) {
                        PhoneWatchSyncManager.handleIncomingWatchCommandAsync(applicationContext, raw)
                        runCatching {
                            Wearable.getDataClient(applicationContext).deleteDataItems(event.dataItem.uri)
                        }
                    }
                }
            }
        } finally {
            dataEvents.release()
        }
    }
}
