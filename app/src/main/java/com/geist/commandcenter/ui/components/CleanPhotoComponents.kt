package com.geist.commandcenter.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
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
 * Creates a temporary FileProvider Uri inside `cacheDir/camera/` for live Pixel camera snaps
 * (Blue Cards, Journal memories, Shared List items, Shift stubs).
 */
fun createCameraCaptureTempUri(context: Context, prefix: String = "geist_snap"): Uri? = runCatching {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

/**
 * Shares both journal reflection text AND 1-3 attached photos directly to Google Pixel Journal,
 * Google Dreambeans, or any Android share target via FileProvider JPEG streams.
 */
fun shareTextAndPhotosToPixelJournalOrDreambeans(
    context: Context,
    subject: String,
    body: String,
    photoDataUris: List<String>,
) {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val sharedUris = ArrayList<Uri>()
    photoDataUris.take(3).forEachIndexed { idx, dataUri ->
        runCatching {
            val clean = dataUri.trim()
            if (clean.isNotBlank()) {
                val payload = if (clean.contains(",")) clean.substringAfter(",") else clean
                val bytes = Base64.decode(payload, Base64.DEFAULT)
                if (bytes.isNotEmpty()) {
                    val f = File(dir, "journal_memory_${System.currentTimeMillis()}_$idx.jpg")
                    f.writeBytes(bytes)
                    sharedUris += FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                }
            }
        }
    }

    val intent = when {
        sharedUris.size == 1 -> Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, sharedUris.first())
            clipData = ClipData.newRawUri(subject, sharedUris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        sharedUris.size > 1 -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, sharedUris)
            val clip = ClipData.newRawUri(subject, sharedUris.first())
            sharedUris.drop(1).forEach { u -> clip.addItem(ClipData.Item(u)) }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        else -> Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
    }
    context.startActivity(Intent.createChooser(intent, "Share to Pixel Journal or Dreambeans"))
}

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
