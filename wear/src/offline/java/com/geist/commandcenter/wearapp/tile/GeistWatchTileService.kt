package com.geist.commandcenter.wearapp.tile

import android.app.Service
import android.content.Intent
import android.os.IBinder

class GeistWatchTileService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
