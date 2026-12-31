package com.geist.commandcenter.car

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Lightweight offline compilation stub for GeistCarMediaBrowserService when running local `--offline` JUnit tests.
 * Production GitHub Actions release builds compile `src/wearSdk/.../GeistCarMediaBrowserService.kt` against `androidx.media:media:1.7.0`.
 */
class GeistCarMediaBrowserService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
