package com.geist.commandcenter.wearapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.geist.commandcenter.wearapp.store.WatchLocalStore
import com.geist.commandcenter.wearapp.store.WatchWristAlertEngine

class WatchClockActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        WatchLocalStore.ensureLoaded(context)
        when (action) {
            ACTION_CLOCK_IN -> {
                val cid = intent.getStringExtra("clinicId")
                WatchLocalStore.clockIn(context, cid)
            }
            ACTION_TOGGLE_BREAK -> WatchLocalStore.toggleBreak(context)
            ACTION_CLOCK_OUT -> WatchLocalStore.clockOut(context, applyMileage = true)
            ACTION_PRE_LEAVE_TAP -> {
                val clinicName = intent.getStringExtra("clinicName") ?: "Clinic"
                val leaveBy = intent.getStringExtra("leaveBy12h") ?: "Now"
                WatchWristAlertEngine.firePreLeaveWristTapNow(context, clinicName, leaveBy)
            }
        }
    }

    companion object {
        const val ACTION_CLOCK_IN = "com.geist.commandcenter.wear.ACTION_WATCH_CLOCK_IN"
        const val ACTION_TOGGLE_BREAK = "com.geist.commandcenter.wear.ACTION_WATCH_TOGGLE_BREAK"
        const val ACTION_CLOCK_OUT = "com.geist.commandcenter.wear.ACTION_WATCH_CLOCK_OUT"
        const val ACTION_PRE_LEAVE_TAP = "com.geist.commandcenter.wear.ACTION_WATCH_PRE_LEAVE_TAP"
    }
}
