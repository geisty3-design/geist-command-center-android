package com.geist.commandcenter.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ============================================================================
// 1. WAVE 5.1: 51-CLINIC PA–DE–MD GEOGRAPHIC PIN CATALOG & PROJECTION ENGINE
// ============================================================================

data class ClinicGeoPin(
    val clinicId: String,
    val lat: Double,
    val lon: Double,
)

data class ProjectedClinicPin(
    val clinic: ClinicEntity,
    val normX: Float, // 0f..1f across map canvas
    val normY: Float, // 0f..1f down map canvas
    val isReimbursable: Boolean,
)

object ClinicGeoCatalog {
    const val BIRDSBORO_LAT = 40.2644
    const val BIRDSBORO_LON = -75.8041

    // Real geographic coordinates for all 51 Dermatology Partners offices (PA, DE, MD)
    private val coords: Map<String, Pair<Double, Double>> = mapOf(
        // Local $0.00 Berks / Pottstown Home Cluster (5)
        "douglassville" to (40.2548 to -75.7330),
        "exeter" to (40.3282 to -75.8625),
        "pottstown" to (40.2454 to -75.6115),
        "wyomissing" to (40.3304 to -75.9660),
        "west-lawn" to (40.3235 to -75.9972),
        // Pennsylvania Reimbursable Travel Clinics (35)
        "exton" to (40.0440 to -75.6350),
        "oaks" to (40.1292 to -75.4543),
        "kutztown" to (40.5180 to -75.7775),
        "king-of-prussia" to (40.0890 to -75.3960),
        "west-chester" to (39.9696 to -75.5933),
        "macungie" to (40.5285 to -75.5450),
        "lansdale" to (40.2415 to -75.2838),
        "plymouth-meeting" to (40.1030 to -75.2740),
        "lancaster" to (40.0560 to -76.3480),
        "bryn-mawr" to (40.0155 to -75.3160),
        "roxborough" to (40.0320 to -75.2180),
        "whitehall" to (40.6350 to -75.4920),
        "schnecksville" to (40.6690 to -75.6080),
        "drexel-hill" to (39.9470 to -75.2920),
        "laurys-station" to (40.7220 to -75.5340),
        "hatboro" to (40.1780 to -75.1050),
        "annville" to (40.3295 to -76.5150),
        "ridley-park" to (39.8820 to -75.3240),
        "doylestown" to (40.3350 to -75.1120),
        "south-philly" to (39.9260 to -75.1690),
        "port-richmond" to (39.9880 to -75.1110),
        "lexington-park" to (40.0530 to -75.0480),
        "nephi" to (40.0810 to -75.0250),
        "bensalem-bristol" to (40.1280 to -74.9520),
        "torresdale" to (40.0780 to -74.9880),
        "bensalem-street" to (40.1050 to -74.9450),
        "newtown" to (40.2290 to -74.9360),
        "york-pine-grove" to (39.9320 to -76.6850),
        "oxford-valley" to (40.1840 to -74.8720),
        "york-powder-mill" to (39.9180 to -76.7010),
        "yardley-floral-vale" to (40.2190 to -74.8640),
        "hanover" to (39.8120 to -76.9830),
        "east-stroudsburg" to (41.0010 to -75.1810),
        "lewisburg" to (40.9640 to -76.8840),
        "chambersburg" to (39.9530 to -77.6480),
        // Delaware Clinics (7)
        "hockessin-de" to (39.7840 to -75.6910),
        "north-wilmington-de" to (39.8060 to -75.5420),
        "newark-de" to (39.6780 to -75.7120),
        "middletown-de" to (39.4490 to -75.7160),
        "dover-governors-de" to (39.1450 to -75.5280),
        "dover-wolf-creek-de" to (39.1720 to -75.5050),
        "lewes-de" to (38.7690 to -75.1490),
        // Maryland Clinics (4)
        "sparks-md" to (39.5380 to -76.6520),
        "westminster-md" to (39.5750 to -76.9960),
        "owings-mills-md" to (39.4190 to -76.7820),
        "catonsville-md" to (39.2720 to -76.7320),
    )

    // Highway skeleton polylines (lat, lon) radiating from/around Birdsboro 19508
    val highwayCorridors: List<List<Pair<Double, Double>>> = listOf(
        // US-422 Corridor: Annville -> Reading -> Birdsboro -> Pottstown -> KoP
        listOf(40.329 to -76.515, 40.330 to -75.966, BIRDSBORO_LAT to BIRDSBORO_LON, 40.245 to -75.611, 40.089 to -75.396, 39.952 to -75.165),
        // US-222 Corridor: Allentown/Schnecksville -> Kutztown -> Reading -> Lancaster
        listOf(40.669 to -75.608, 40.518 to -75.777, 40.330 to -75.966, 40.056 to -76.348),
        // US-30 / I-83 South-West Corridor: Lancaster -> York -> Sparks MD -> Baltimore Beltway
        listOf(40.056 to -76.348, 39.932 to -76.685, 39.538 to -76.652, 39.272 to -76.732),
        // PA-100 / US-202 / DE-1 South Corridor: Macungie -> Birdsboro/Exton -> West Chester -> Wilmington -> Dover -> Lewes
        listOf(40.528 to -75.545, 40.044 to -75.635, 39.969 to -75.593, 39.806 to -75.542, 39.449 to -75.716, 39.145 to -75.528, 38.769 to -75.149),
        // Northern I-80 / Susquehanna Reach: Reading -> Lewisburg & Whitehall -> East Stroudsburg
        listOf(40.330 to -75.966, 40.964 to -76.884),
        listOf(40.635 to -75.492, 41.001 to -75.181),
    )

    data class Bounds(val minLat: Double, val maxLat: Double, val minLon: Double, val maxLon: Double)

    fun boundsForRegion(region: String): Bounds = when (region.uppercase(Locale.US)) {
        "CORE" -> Bounds(minLat = 39.84, maxLat = 40.76, minLon = -76.58, maxLon = -74.82)
        "DE" -> Bounds(minLat = 38.66, maxLat = 40.36, minLon = -76.00, maxLon = -74.98)
        "MD" -> Bounds(minLat = 39.16, maxLat = 40.38, minLon = -77.18, maxLon = -75.68)
        else -> Bounds(minLat = 38.65, maxLat = 41.12, minLon = -77.82, maxLon = -74.74) // ALL 51 PA/DE/MD
    }

    fun latLonFor(clinicId: String): Pair<Double, Double> =
        coords[clinicId] ?: (BIRDSBORO_LAT to BIRDSBORO_LON)

    fun projectPoint(lat: Double, lon: Double, bounds: Bounds): Pair<Float, Float> {
        val x = ((lon - bounds.minLon) / (bounds.maxLon - bounds.minLon)).toFloat().coerceIn(0.04f, 0.96f)
        val y = (1.0 - ((lat - bounds.minLat) / (bounds.maxLat - bounds.minLat))).toFloat().coerceIn(0.06f, 0.94f)
        return x to y
    }

    fun projectClinics(clinics: List<ClinicEntity>, region: String): List<ProjectedClinicPin> {
        val bounds = boundsForRegion(region)
        val filtered = when (region.uppercase(Locale.US)) {
            "CORE" -> clinics.filter { it.state == "PA" && it.oneWayMiles <= 65.0 }
            "PA" -> clinics.filter { it.state == "PA" }
            "DE" -> clinics.filter { it.state == "DE" }
            "MD" -> clinics.filter { it.state == "MD" }
            else -> clinics
        }
        return filtered.map { c ->
            val (lat, lon) = latLonFor(c.id)
            val (nx, ny) = projectPoint(lat, lon, bounds)
            ProjectedClinicPin(
                clinic = c,
                normX = nx,
                normY = ny,
                isReimbursable = CommuteMath.isClinicReimbursable(c.id),
            )
        }
    }
}

// ============================================================================
// 2. WAVE 5.2: OFFLINE PHOTO-BACKED CLINIC DOOR / LOT / RECEIPT ATTACHMENTS
// ============================================================================

data class ClinicPhotoAttachment(
    val fileName: String,
    val clinicId: String,
    val label: String, // Door / Keypad | Staff Lot | Kia Receipt
    val file: File,
    val createdEpochMs: Long,
)

object ClinicPhotoAttachmentStore {
    private const val DIR_NAME = "clinic_photos"

    private fun dir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    fun createTempCameraCaptureUri(context: Context): Pair<File, Uri> {
        val camDir = File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }
        val tempFile = File(camDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
        return tempFile to uri
    }

    fun saveFromUri(
        context: Context,
        sourceUri: Uri,
        clinicId: String,
        label: String,
    ): ClinicPhotoAttachment? = runCatching {
        val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: return null
        saveBitmap(context, rawBitmap, clinicId, label)
    }.getOrNull()

    fun saveFromFile(
        context: Context,
        sourceFile: File,
        clinicId: String,
        label: String,
    ): ClinicPhotoAttachment? = runCatching {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        val rawBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath) ?: return null
        saveBitmap(context, rawBitmap, clinicId, label)
    }.getOrNull()

    private fun saveBitmap(
        context: Context,
        raw: Bitmap,
        clinicId: String,
        label: String,
    ): ClinicPhotoAttachment {
        val maxDim = 1280
        val scale = if (raw.width > maxDim || raw.height > maxDim) {
            maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
        } else {
            1f
        }
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            raw
        }

        val safeClinic = clinicId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val safeTag = label.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val ts = System.currentTimeMillis()
        val fileName = "${safeClinic}__${safeTag}__${ts}.jpg"
        val dest = File(dir(context), fileName)
        FileOutputStream(dest).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        return ClinicPhotoAttachment(
            fileName = fileName,
            clinicId = clinicId,
            label = prettyLabel(safeTag),
            file = dest,
            createdEpochMs = ts,
        )
    }

    fun listForClinic(context: Context, clinicId: String): List<ClinicPhotoAttachment> {
        val safeClinic = clinicId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val files = dir(context).listFiles() ?: return emptyList()
        return files
            .filter { it.isFile && it.name.startsWith("${safeClinic}__") && it.name.endsWith(".jpg") }
            .map { f ->
                val parts = f.name.removeSuffix(".jpg").split("__")
                val rawTag = parts.getOrElse(1) { "door" }
                val ts = parts.getOrNull(2)?.toLongOrNull() ?: f.lastModified()
                ClinicPhotoAttachment(
                    fileName = f.name,
                    clinicId = clinicId,
                    label = prettyLabel(rawTag),
                    file = f,
                    createdEpochMs = ts,
                )
            }
            .sortedByDescending { it.createdEpochMs }
    }

    fun deletePhoto(file: File): Boolean = runCatching { file.delete() }.getOrDefault(false)

    private fun prettyLabel(slug: String): String = when {
        slug.contains("lot") || slug.contains("park") -> "Staff Lot"
        slug.contains("receipt") || slug.contains("kia") -> "Kia Receipt"
        else -> "Door / Keypad"
    }
}

// ============================================================================
// 3. WAVE 5.4: GAME-DAY VISUAL SCOREBOARD BROADCAST PNG CARD EXPORTER
// ============================================================================

object ScoreboardBroadcastExporter {

    fun renderAndShareScoreboardPng(
        context: Context,
        sportTitle: String,
        periodLabel: String,
        leftTeam: String,
        leftScore: Int,
        rightTeam: String,
        rightScore: Int,
        telemetryLine: String,
        highlightNote: String,
    ) {
        runCatching {
            val bmp = renderBroadcastBitmap(
                sportTitle = sportTitle,
                periodLabel = periodLabel,
                leftTeam = leftTeam,
                leftScore = leftScore,
                rightTeam = rightTeam,
                rightScore = rightScore,
                telemetryLine = telemetryLine,
                highlightNote = highlightNote,
            )
            val dir = File(context.cacheDir, "BroadcastCards").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, "geist_scoreboard_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "$sportTitle ($periodLabel): $leftTeam $leftScore — $rightTeam $rightScore",
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(share, "Share Game-Day Scoreboard Card")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun renderBroadcastBitmap(
        sportTitle: String,
        periodLabel: String,
        leftTeam: String,
        leftScore: Int,
        rightTeam: String,
        rightScore: Int,
        telemetryLine: String,
        highlightNote: String,
    ): Bitmap {
        val w = 1200
        val h = 675
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Deep stadium emerald-obsidian background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF07150F.toInt(), 0xFF102A1E.toInt(), 0xFF091912.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Gold stadium accent top bar
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE3B65B.toInt() }
        canvas.drawRect(0f, 0f, w.toFloat(), 12f, goldPaint)

        // Header eyebrow pill
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33E3B65B }
        canvas.drawRoundRect(RectF(64f, 48f, 520f, 96f), 24f, 24f, pillBg)

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3CE7A.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(sportTitle.uppercase(Locale.US), 88f, 80f, eyebrowPaint)

        val dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US))
        val rightHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB8D0C3.toInt()
            textSize = 24f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("$periodLabel  ·  $dateStr", (w - 64).toFloat(), 80f, rightHeaderPaint)

        // Two Score Boxes
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66060F0B }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44E3B65B
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val leftRect = RectF(64f, 134f, 574f, 470f)
        val rightRect = RectF(626f, 134f, 1136f, 470f)
        canvas.drawRoundRect(leftRect, 36f, 36f, boxPaint)
        canvas.drawRoundRect(leftRect, 36f, 36f, borderPaint)
        canvas.drawRoundRect(rightRect, 36f, 36f, boxPaint)
        canvas.drawRoundRect(rightRect, 36f, 36f, borderPaint)

        val teamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD5E6DC.toInt()
            textSize = 34f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(leftTeam.take(18).uppercase(Locale.US), leftRect.centerX(), 202f, teamPaint)
        canvas.drawText(rightTeam.take(18).uppercase(Locale.US), rightRect.centerX(), 202f, teamPaint)

        val leftWinning = leftScore >= rightScore
        val scoreWinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3CE7A.toInt()
            textSize = 164f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val scoreNormalPaint = Paint(scoreWinPaint).apply { color = 0xFFFFFFFF.toInt() }

        canvas.drawText(leftScore.toString(), leftRect.centerX(), 385f, if (leftWinning) scoreWinPaint else scoreNormalPaint)
        canvas.drawText(rightScore.toString(), rightRect.centerX(), 385f, if (!leftWinning) scoreWinPaint else scoreNormalPaint)

        // Bottom Telemetry & Highlight Strip
        val footerRect = RectF(64f, 504f, 1136f, 622f)
        canvas.drawRoundRect(footerRect, 26f, 26f, boxPaint)

        val telemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3CE7A.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(telemetryLine.take(64), 94f, 550f, telemPaint)

        val noteText = highlightNote.ifBlank { "Geist Command Center · Birdsboro Sideline Broadcast" }.take(74)
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6F0EB.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(noteText, 94f, 592f, notePaint)

        return bmp
    }
}
