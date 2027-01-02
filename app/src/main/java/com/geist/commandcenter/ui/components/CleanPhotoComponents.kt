package com.geist.commandcenter.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Compresses any gallery/camera image Uri into a crisp, portable JPEG data-URI (~45-65 KB)
 * so personal photos persist across reboots, .geistbackup snapshots, and Google Drive family sync.
 */
fun encodeGalleryUriToDataUri(
    context: Context,
    uri: Uri,
    maxDimensionPx: Int = 720,
    jpegQuality: Int = 76,
): String? = runCatching {
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
    if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

    var sample = 1
    while (max(boundsOpts.outWidth / sample, boundsOpts.outHeight / sample) > maxDimensionPx * 2) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

    val maxSide = max(decoded.width, decoded.height)
    val scaled = if (maxSide > maxDimensionPx) {
        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
        val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
        val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(decoded, w, h, true)
    } else {
        decoded
    }

    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    "data:image/jpeg;base64,$b64"
}.getOrNull()

/**
 * Decodes a `data:image/...;base64,...` string into a cached Compose [ImageBitmap].
 */
@Composable
fun rememberDecodedPhotoBitmap(dataUri: String?): ImageBitmap? =
    remember(dataUri) {
        val clean = dataUri?.trim().orEmpty()
        if (clean.isBlank()) return@remember null
        runCatching {
            val payload = if (clean.contains(",")) clean.substringAfter(",") else clean
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
