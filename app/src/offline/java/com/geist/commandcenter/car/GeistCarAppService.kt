package com.geist.commandcenter.car

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Lightweight offline compilation stub for GeistCarAppService when building locally with `--offline`.
 * Production GitHub Actions release builds compile `src/wearSdk/.../GeistCarAppService.kt` against `androidx.car.app:app:1.4.0`.
 */
class GeistCarAppService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
