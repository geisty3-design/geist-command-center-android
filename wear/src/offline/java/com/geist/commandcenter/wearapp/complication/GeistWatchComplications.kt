package com.geist.commandcenter.wearapp.complication

import android.app.Service
import android.content.Intent
import android.os.IBinder

class GeistClockComplicationService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}

class GeistLeaveByComplicationService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
