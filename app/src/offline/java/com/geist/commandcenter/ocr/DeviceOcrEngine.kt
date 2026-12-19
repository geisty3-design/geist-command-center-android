package com.geist.commandcenter.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri

/**
 * Offline Gradle compilation stub when building locally without Maven network access.
 * Production GitHub Actions release builds compile `src/wearSdk/.../DeviceOcrEngine.kt` with bundled ML Kit OCR.
 */
object DeviceOcrEngine {
    val isAvailable: Boolean = false

    suspend fun recognizeBitmap(bitmap: Bitmap): Result<String> =
        Result.failure(IllegalStateException("ML Kit OCR is bundled in online CI builds; paste schedule text below."))

    suspend fun recognizeUri(context: Context, uri: Uri): Result<String> =
        Result.failure(IllegalStateException("ML Kit OCR is bundled in online CI builds; paste schedule text below."))
}
