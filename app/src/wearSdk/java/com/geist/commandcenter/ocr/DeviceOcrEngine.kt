package com.geist.commandcenter.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 100% On-Device Offline Google ML Kit Latin Text Recognition Engine.
 * Runs locally on Pixel NPU/CPU with zero cloud calls and zero API keys.
 */
object DeviceOcrEngine {
    val isAvailable: Boolean = true

    suspend fun recognizeBitmap(bitmap: Bitmap): Result<String> = suspendCancellableCoroutine { cont ->
        runCatching {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(Result.success(visionText.text))
                }
                .addOnFailureListener { err ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }.onFailure { err ->
            if (cont.isActive) cont.resume(Result.failure(err))
        }
    }

    suspend fun recognizeUri(context: Context, uri: Uri): Result<String> = suspendCancellableCoroutine { cont ->
        runCatching {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromFilePath(context, uri)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(Result.success(visionText.text))
                }
                .addOnFailureListener { err ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }.onFailure { err ->
            if (cont.isActive) cont.resume(Result.failure(err))
        }
    }
}
