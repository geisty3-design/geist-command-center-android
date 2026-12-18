package com.geist.commandcenter.wear

import android.content.Context

object PhoneWearTransport {
    fun listConnectedWatchNodes(context: Context): List<ConnectedWatchNode> = emptyList()

    fun pushSnapshotToWatch(context: Context, snapshotJson: String): Int = 0
}
