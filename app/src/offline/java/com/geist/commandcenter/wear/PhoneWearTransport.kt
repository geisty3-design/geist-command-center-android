package com.geist.commandcenter.wear

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder

object PhoneWearTransport {
    fun listConnectedWatchNodes(context: Context): List<ConnectedWatchNode> = emptyList()

    fun pushSnapshotToWatch(context: Context, snapshotJson: String): Int = 0
}

class PhoneWearableListenerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
