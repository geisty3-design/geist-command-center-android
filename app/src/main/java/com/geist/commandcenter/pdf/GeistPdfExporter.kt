package com.geist.commandcenter.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.geist.commandcenter.data.ClinicEntity
import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.MbSessionEntity
import com.geist.commandcenter.data.MeritBadgeEntity
import com.geist.commandcenter.data.ScoutProgressEntity
import com.geist.commandcenter.data.ServiceLogEntity
import com.geist.commandcenter.data.ShiftEntity
import com.geist.commandcenter.data.TimeClockMath
import com.geist.commandcenter.data.TimeEntryEntity
import com.geist.commandcenter.data.VehicleEntity
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale

/**
 * Native Android Vector PDF Generator (`android.graphics.pdf.PdfDocument`).
 * Produces crisp, multi-page 8.5x11" PDFs ready to share, email, save to Google Drive, or print.
 */
object GeistPdfExporter {

    private const val PAGE_W = 612 // 8.5 in * 72 pt
    private const val PAGE_H = 792 // 11 in * 72 pt
    private const val MARGIN = 40f

    private val COLOR_FOREST = Color.parseColor("#142D21")
    private val COLOR_FOREST_SOFT = Color.parseColor("#EAF2EE")
    private val COLOR_GOLD = Color.parseColor("#C89432")
    private val COLOR_GOLD_SOFT = Color.parseColor("#FBF4E2")
    private val COLOR_INK = Color.parseColor("#182320")
    private val COLOR_MUTED = Color.parseColor("#54655E")
    private val COLOR_BORDER = Color.parseColor("#D5DDD8")

    /**
     * 1. Printable / Shareable Merit Badge Counselor Blue-Card Worksheet & Progress Summary PDF
     */
    fun exportScoutBlueCardSummaryPdf(
        context: Context,
        badge: MeritBadgeEntity,
        progress: ScoutProgressEntity,
        sessions: List<MbSessionEntity>,
        datedReqMap: Map<String, String> = emptyMap(),
        completedDateIso: String = "",
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3CE7A")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FOREST
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_BORDER
        }

        // Top Eagle Patrol / Scouting America Banner
        fillPaint.color = COLOR_FOREST
        c.drawRoundRect(RectF(MARGIN, 32f, PAGE_W - MARGIN, 106f), 12f, 12f, fillPaint)
        c.drawText("SCOUTING AMERICA · HAWK MOUNTAIN COUNCIL · FRONTIER DISTRICT", MARGIN + 18f, 54f, subHeaderPaint)
        c.drawText("Merit Badge Progress & Blue-Card Summary", MARGIN + 18f, 77f, titlePaint)
        val eagleBadgeTag = if (badge.isEagle) "EAGLE-REQUIRED MERIT BADGE" else "ELECTIVE MERIT BADGE"
        c.drawText("${badge.name}  ·  $eagleBadgeTag", MARGIN + 18f, 94f, subHeaderPaint)

        // Scout & Status Summary Box
        var y = 124f
        fillPaint.color = COLOR_FOREST_SOFT
        c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 66f), 10f, 10f, fillPaint)
        c.drawText("Scout Name:", MARGIN + 14f, y + 22f, mutedPaint)
        c.drawText(progress.scoutName, MARGIN + 82f, y + 22f, bodyBoldPaint)

        c.drawText("Unit / Troop:", MARGIN + 260f, y + 22f, mutedPaint)
        c.drawText(progress.troop.ifBlank { "Frontier District" }, MARGIN + 332f, y + 22f, bodyBoldPaint)

        val catalogReqs = com.geist.commandcenter.data.MeritBadgeRequirementCatalog.requirementsFor(badge.id)
        val isCompleteCard = progress.status == "Completed" || completedDateIso.isNotBlank() || (catalogReqs.isNotEmpty() && datedReqMap.size >= catalogReqs.size)
        val cardKind = if (isCompleteCard) "Completed Blue Card" else "Partial (${datedReqMap.size}/${catalogReqs.size} reqs)"

        c.drawText("Blue-Card State:", MARGIN + 14f, y + 46f, mutedPaint)
        c.drawText(cardKind, MARGIN + 104f, y + 46f, bodyBoldPaint)

        val dateHeader = if (completedDateIso.isNotBlank()) "Date Completed:" else "Report Date:"
        val dateVal = completedDateIso.ifBlank { LocalDate.now().toString() }
        c.drawText(dateHeader, MARGIN + 260f, y + 46f, mutedPaint)
        c.drawText(dateVal, MARGIN + 340f, y + 46f, bodyBoldPaint)

        y += 84f
        if (datedReqMap.isNotEmpty()) {
            c.drawText("Numbered Requirement Sign-Offs (${datedReqMap.size}/${catalogReqs.size} Dated)", MARGIN, y, sectionPaint)
            y += 12f
            val summaryChunks = catalogReqs.map { spec ->
                val dt = datedReqMap[spec.code]
                if (!dt.isNullOrBlank()) "[✓ Req ${spec.code}: $dt]" else "[  Req ${spec.code}]"
            }.chunked(4)
            summaryChunks.take(3).forEach { rowItems ->
                fillPaint.color = COLOR_FOREST_SOFT
                c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 21f), 5f, 5f, fillPaint)
                c.drawText(rowItems.joinToString("    "), MARGIN + 10f, y + 14f, bodyBoldPaint)
                y += 25f
            }
            y += 6f
        }

        c.drawText("Prerequisite & Key Requirement Checklist", MARGIN, y, sectionPaint)
        y += 12f

        val allPrereqs = badge.prerequisitesList()
        val doneSet = progress.doneList().toSet()
        if (allPrereqs.isEmpty()) {
            c.drawText("• All general badge requirements reviewed directly during counseling sessions.", MARGIN + 8f, y + 14f, bodyPaint)
            y += 26f
        } else {
            allPrereqs.forEach { req ->
                val isDone = req in doneSet
                fillPaint.color = if (isDone) COLOR_FOREST_SOFT else COLOR_GOLD_SOFT
                c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 22f), 6f, 6f, fillPaint)
                val mark = if (isDone) "[COMPLETED]" else "[PENDING]"
                c.drawText(mark, MARGIN + 10f, y + 15f, bodyBoldPaint)
                c.drawText(req.take(78), MARGIN + 92f, y + 15f, bodyPaint)
                y += 26f
            }
        }

        // Counseling Sessions Table
        y += 10f
        c.drawText("Logged Counseling Sessions (${sessions.size})", MARGIN, y, sectionPaint)
        y += 10f
        val matchingSessions = sessions.filter {
            it.badgeId == badge.id &&
                (it.scoutName.equals(progress.scoutName, ignoreCase = true) || progress.scoutName.isBlank())
        }.sortedBy { it.dateIso }

        if (matchingSessions.isEmpty()) {
            c.drawText("No individual session dates recorded yet.", MARGIN + 8f, y + 15f, mutedPaint)
            y += 26f
        } else {
            matchingSessions.take(5).forEach { sess ->
                c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 22f), 6f, 6f, strokePaint)
                val line = "${sess.dateIso}   ${CommuteMath.formatTime12h(sess.startTime)}–${CommuteMath.formatTime12h(sess.endTime)}   ·   ${sess.format}   ·   ${sess.notes.ifBlank { sess.locationOrLink }.take(44)}"
                c.drawText(line, MARGIN + 10f, y + 15f, bodyPaint)
                y += 25f
            }
        }

        // Counselor Notes
        if (progress.notes.isNotBlank() && y < 595f) {
            y += 8f
            c.drawText("Counselor Notes & Next Steps", MARGIN, y, sectionPaint)
            y += 15f
            progress.notes.chunked(88).take(2).forEach { chunk ->
                c.drawText(chunk, MARGIN + 8f, y, bodyPaint)
                y += 14f
            }
        }

        // Bottom Counselor Sign-Off Block + Scannable Vector ISO QR Code Stamp
        val signTop = 644f
        val signBottom = 754f
        fillPaint.color = COLOR_GOLD_SOFT
        c.drawRoundRect(RectF(MARGIN, signTop, PAGE_W - MARGIN, signBottom), 10f, 10f, fillPaint)
        c.drawRoundRect(RectF(MARGIN, signTop, PAGE_W - MARGIN, signBottom), 10f, 10f, strokePaint)
        c.drawText("MERIT BADGE COUNSELOR VERIFICATION & SCOUTBOOK QR", MARGIN + 14f, signTop + 20f, sectionPaint)
        c.drawText("Counselor: Chad Geist   ·   Frontier District, Hawk Mountain Council", MARGIN + 14f, signTop + 40f, bodyBoldPaint)
        c.drawText("Signature: ______________________________   Date: ____________", MARGIN + 14f, signTop + 68f, bodyPaint)
        c.drawText("Scan QR to verify signed requirements for Scoutbook Plus / IA 2.0.", MARGIN + 14f, signTop + 90f, mutedPaint)

        // Vector Scannable ISO/IEC 18004 QR Code on bottom-right of sign-off block
        val qrPayload = com.geist.commandcenter.data.ScoutbookIa2Exporter.buildBlueCardQrPayload(
            badge = badge,
            progress = progress,
            datedReqMap = datedReqMap,
        )
        val qrMatrix = com.geist.commandcenter.data.IsoQrCodeGenerator.encode(qrPayload)
        val qrBoxSize = 86f
        val qrLeft = PAGE_W - MARGIN - qrBoxSize - 12f
        val qrTop = signTop + 12f
        fillPaint.color = Color.WHITE
        c.drawRoundRect(RectF(qrLeft, qrTop, qrLeft + qrBoxSize, qrTop + qrBoxSize), 6f, 6f, fillPaint)
        val pad = 6f
        val n = qrMatrix.size
        if (n > 0) {
            val cell = (qrBoxSize - pad * 2f) / n.toFloat()
            fillPaint.color = COLOR_FOREST
            for (r in 0 until n) {
                for (col in 0 until n) {
                    if (qrMatrix[r][col]) {
                        val rx = qrLeft + pad + col * cell
                        val ry = qrTop + pad + r * cell
                        c.drawRect(rx, ry, rx + cell + 0.15f, ry + cell + 0.15f, fillPaint)
                    }
                }
            }
        }

        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeScout = progress.scoutName.replace(Regex("""[^A-Za-z0-9]+"""), "_").trim('_').ifBlank { "Scout" }
        val safeBadge = badge.name.replace(Regex("""[^A-Za-z0-9]+"""), "_").trim('_')
        val outFile = File(dir, "BlueCard_${safeBadge}_${safeScout}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * 2. Travel CCMA Period & Year-End Mileage, 5-Office Non-Reimbursable Split & Payroll Hours Packet PDF
     */
    fun exportTravelCcmaAnnualPacketPdf(
        context: Context,
        periodTitle: String,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        timeEntries: List<TimeEntryEntity>,
        vehicles: List<VehicleEntity>,
        serviceLogs: List<ServiceLogEntity>,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        settings: Map<String, String> = emptyMap(),
        datePredicate: (String) -> Boolean = { true },
    ): File {
        val clinicMap = clinics.associateBy { it.id }
        val sortedShifts = shifts.sortedByDescending { it.dateIso }

        val reimbSummary = com.geist.commandcenter.data.ReimbursementLedgerEngine.summarizeScope(
            shifts = sortedShifts,
            settings = settings,
            datePredicate = datePredicate,
        )

        var reimbShiftsCount = reimbSummary.countedShiftCount + reimbSummary.manualEntryCount
        var localShiftsCount = 0
        var totalCarMiles = 0.0
        var totalReimbMiles = reimbSummary.totalReimbMiles
        var totalLocalNonReimbMiles = 0.0
        var totalReimbDollars = reimbSummary.totalPayoutUsd

        sortedShifts.forEach { s ->
            totalCarMiles += s.roundTripMiles
            if (!CommuteMath.isClinicReimbursable(s.clinicId)) {
                localShiftsCount++
                totalLocalNonReimbMiles += s.roundTripMiles
            }
        }

        val nowMs = System.currentTimeMillis()
        val totalWorkedSec = timeEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) }
        val totalHours = TimeClockMath.decimalHours(totalWorkedSec)
        val byWeek = timeEntries.groupBy { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrDefault(LocalDate.now())
            TimeClockMath.mondayOfWeek(d)
        }
        var totalRegHours = 0.0
        var totalOtHours = 0.0
        byWeek.values.forEach { wkEntries ->
            val wkHrs = TimeClockMath.decimalHours(wkEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowMs) })
            val (reg, ot) = TimeClockMath.splitRegularAndOvertimeHours(wkHrs)
            totalRegHours += reg
            totalOtHours += ot
        }

        val doc = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val goldLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3CE7A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FOREST
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FOREST
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.5f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Page 1: Executive Summary + Kia Soul Garage + First Ledger Rows
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var c: Canvas = page.canvas

        fillPaint.color = COLOR_FOREST
        c.drawRoundRect(RectF(MARGIN, 30f, PAGE_W - MARGIN, 100f), 12f, 12f, fillPaint)
        c.drawText("DERMATOLOGY PARTNERS TRAVEL CCMA · BIRDSBORO, PA (19508)", MARGIN + 16f, 51f, goldLabelPaint)
        c.drawText("Mileage Reimbursement, Tax & Payroll Hours Packet", MARGIN + 16f, 73f, titlePaint)
        c.drawText("Scope: $periodTitle   ·   Generated ${LocalDate.now()}   ·   Rate ${CommuteMath.formatUsd(ratePerMile)}/mi (-${deductionMiles} mi RT base)", MARGIN + 16f, 90f, goldLabelPaint)

        // 4 Executive KPI Cards
        val boxW = (PAGE_W - MARGIN * 2 - 24f) / 4f
        val kpis = listOf(
            Triple("EST. REIMB PAYOUT", CommuteMath.formatUsd(totalReimbDollars), "$reimbShiftsCount reimb shifts"),
            Triple("NET REIMB MILES", String.format(Locale.US, "%.1f mi", totalReimbMiles), "-$deductionMiles mi/shift applied"),
            Triple("LOCAL 5-OFFICE ($0)", String.format(Locale.US, "%.1f mi", totalLocalNonReimbMiles), "$localShiftsCount local shifts"),
            Triple("WORKED HOURS", String.format(Locale.US, "%.2f h", totalHours), String.format(Locale.US, "Reg %.1fh · OT %.1fh", totalRegHours, totalOtHours)),
        )
        kpis.forEachIndexed { idx, (lbl, big, sub) ->
            val left = MARGIN + idx * (boxW + 8f)
            fillPaint.color = if (idx == 0) COLOR_GOLD_SOFT else COLOR_FOREST_SOFT
            c.drawRoundRect(RectF(left, 114f, left + boxW, 174f), 8f, 8f, fillPaint)
            c.drawText(lbl, left + 10f, 130f, mutedPaint)
            c.drawText(big, left + 10f, 151f, kpiValPaint)
            c.drawText(sub, left + 10f, 166f, mutedPaint)
        }

        var y = 196f
        c.drawText("100% Actual Car Miles & Kia Soul Fleet Maintenance (${String.format(Locale.US, "%.1f", totalCarMiles)} shift mi)", MARGIN, y, sectionPaint)
        y += 12f
        vehicles.forEach { v ->
            val oilLeft = (v.oilIntervalMiles - (v.odometer - v.lastOilOdometer)).coerceAtLeast(0)
            val tireLeft = (v.tireIntervalMiles - (v.odometer - v.lastTireOdometer)).coerceAtLeast(0)
            fillPaint.color = COLOR_FOREST_SOFT
            c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 22f), 6f, 6f, fillPaint)
            val vLogs = serviceLogs.count { it.vehicleId == v.id }
            c.drawText("${v.name} (${v.year})   ·   Odometer: ${String.format(Locale.US, "%,d", v.odometer)} mi   ·   Oil left: ${String.format(Locale.US, "%,d", oilLeft)} mi   ·   Tire rot left: ${String.format(Locale.US, "%,d", tireLeft)} mi   ·   $vLogs logged services", MARGIN + 10f, y + 14.5f, rowPaint)
            y += 26f
        }

        y += 10f
        c.drawText("5-Office Policy Note: Pottstown, Douglassville, Exeter, Wyomissing & West Lawn = $0.00 Reimb (100% Car Miles kept).", MARGIN, y, mutedPaint)
        y += 18f
        c.drawText("Itemized Clinic Shift & Mileage Ledger (${sortedShifts.size} shifts)", MARGIN, y, sectionPaint)
        y += 10f

        fun drawTableHeader(canvas: Canvas, topY: Float): Float {
            fillPaint.color = COLOR_FOREST
            canvas.drawRoundRect(RectF(MARGIN, topY, PAGE_W - MARGIN, topY + 20f), 5f, 5f, fillPaint)
            canvas.drawText("DATE", MARGIN + 8f, topY + 13.5f, goldLabelPaint)
            canvas.drawText("CLINIC LOCATION", MARGIN + 80f, topY + 13.5f, goldLabelPaint)
            canvas.drawText("HOURS", MARGIN + 250f, topY + 13.5f, goldLabelPaint)
            canvas.drawText("CAR RT", MARGIN + 335f, topY + 13.5f, goldLabelPaint)
            canvas.drawText("REIMB MI", MARGIN + 395f, topY + 13.5f, goldLabelPaint)
            canvas.drawText("PAYOUT", MARGIN + 468f, topY + 13.5f, goldLabelPaint)
            return topY + 25f
        }

        y = drawTableHeader(c, y)

        sortedShifts.forEachIndexed { index, s ->
            if (y > PAGE_H - 56f) {
                c.drawText("Page $pageNum · Geist Command Center Offline Digest", MARGIN, PAGE_H - 22f, mutedPaint)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                c = page.canvas
                y = drawTableHeader(c, 40f)
            }
            if (index % 2 == 1) {
                fillPaint.color = Color.parseColor("#F5F7F5")
                c.drawRect(MARGIN, y - 2f, PAGE_W - MARGIN, y + 15f, fillPaint)
            }
            val cName = clinicMap[s.clinicId]?.name ?: s.clinicId
            val isReimb = CommuteMath.isClinicReimbursable(s.clinicId)
            val rMi = CommuteMath.reimbursableMiles(s.roundTripMiles, deductionMiles, s.clinicId)
            val rUsd = CommuteMath.reimbursementDollars(s.roundTripMiles, deductionMiles, ratePerMile, s.clinicId)

            c.drawText(s.dateIso, MARGIN + 8f, y + 10.5f, rowPaint)
            c.drawText(cName.take(26), MARGIN + 80f, y + 10.5f, rowBoldPaint)
            c.drawText("${s.startTime}–${s.endTime}", MARGIN + 250f, y + 10.5f, rowPaint)
            c.drawText(String.format(Locale.US, "%.1f mi", s.roundTripMiles), MARGIN + 335f, y + 10.5f, rowPaint)
            c.drawText(if (isReimb) String.format(Locale.US, "%.1f mi", rMi) else "Local ($0)", MARGIN + 395f, y + 10.5f, rowPaint)
            c.drawText(CommuteMath.formatUsd(rUsd), MARGIN + 468f, y + 10.5f, rowBoldPaint)
            y += 18f
        }

        c.drawText("Page $pageNum · Geist Command Center Offline Digest · Birdsboro, PA (19508)", MARGIN, PAGE_H - 22f, mutedPaint)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeScope = periodTitle.replace(Regex("""[^A-Za-z0-9]+"""), "_").trim('_').ifBlank { "Annual" }
        val outFile = File(dir, "Geist_CCMA_Mileage_Hours_${safeScope}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * 3. Wave 10.6: Year-End Tax & Annual Dossier PDF ("Command Center Wrapped")
     * Consolidates CCMA Work Hours ($21.96/hr + FLSA OT + Paid Leave), $0.76/mi Work Mileage & Kia Souls,
     * $0.14/mi Scouting America IRS Charitable Volunteer Mileage, and Frontier District / Family / Anchor stats.
     */
    fun exportAnnualCommandDossierPdf(
        context: Context,
        dossier: com.geist.commandcenter.data.AnnualCommandDossierSummary,
        vehicles: List<VehicleEntity>,
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3CE7A")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FOREST
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bigStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FOREST
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_BORDER
        }

        // Top Eagle Patrol / Wood Badge Header Banner
        fillPaint.color = COLOR_FOREST
        c.drawRoundRect(RectF(MARGIN, 32f, PAGE_W - MARGIN, 110f), 12f, 12f, fillPaint)
        c.drawText("GEIST COMMAND CENTER · BIRDSBORO, PA (19508)", MARGIN + 18f, 54f, subHeaderPaint)
        c.drawText("${dossier.year} Annual Tax, Mileage & Command Dossier", MARGIN + 18f, 77f, titlePaint)
        c.drawText(
            "Travel CCMA ($${String.format(Locale.US, "%.2f", dossier.hourlyRateUsd)}/hr · $0.76/mi)  ·  Frontier District Scouting ($${String.format(Locale.US, "%.2f", dossier.scoutingIrsRatePerMile)}/mi IRS)  ·  Generated ${LocalDate.now()}",
            MARGIN + 18f,
            96f,
            subHeaderPaint,
        )

        var y = 128f
        val colGap = 14f
        val boxW = (PAGE_W - (MARGIN * 2) - colGap) / 2f

        // Quadrant 1 (Top-Left): CCMA Work Hours & Payroll Summary
        val q1 = RectF(MARGIN, y, MARGIN + boxW, y + 148f)
        fillPaint.color = COLOR_FOREST_SOFT
        c.drawRoundRect(q1, 10f, 10f, fillPaint)
        c.drawRoundRect(q1, 10f, 10f, strokePaint)
        c.drawText("1. CCMA HOURS & PAYROLL (${dossier.year})", q1.left + 14f, q1.top + 22f, sectionPaint)
        c.drawText(CommuteMath.formatUsd(dossier.estimatedAnnualGrossWagesUsd), q1.left + 14f, q1.top + 46f, bigStatPaint)
        c.drawText("Est. Gross Wages (Worked + FLSA OT + Paid Leave)", q1.left + 14f, q1.top + 60f, mutedPaint)
        c.drawText("• Worked Clinic Hours: ${String.format(Locale.US, "%.2f", dossier.workedHours)} hrs", q1.left + 14f, q1.top + 82f, bodyBoldPaint)
        c.drawText("• Holiday / PTO / Sick Leave: ${String.format(Locale.US, "%.2f", dossier.paidLeaveHours)} hrs", q1.left + 14f, q1.top + 100f, bodyPaint)
        c.drawText("• Total Compensated: ${String.format(Locale.US, "%.2f", dossier.totalCompensatedHours)} hrs", q1.left + 14f, q1.top + 118f, bodyPaint)
        c.drawText("• Offices Covered: ${dossier.distinctClinicsCoveredCount} of 51 (${dossier.shiftsCompletedCount} shifts)", q1.left + 14f, q1.top + 136f, bodyPaint)

        // Quadrant 2 (Top-Right): Work Mileage Reimbursement ($0.76/mi)
        val q2 = RectF(MARGIN + boxW + colGap, y, PAGE_W - MARGIN, y + 148f)
        fillPaint.color = COLOR_GOLD_SOFT
        c.drawRoundRect(q2, 10f, 10f, fillPaint)
        c.drawRoundRect(q2, 10f, 10f, strokePaint)
        c.drawText("2. WORK MILEAGE REIMBURSEMENT", q2.left + 14f, q2.top + 22f, sectionPaint)
        c.drawText(CommuteMath.formatUsd(dossier.workMileagePayoutUsd), q2.left + 14f, q2.top + 46f, bigStatPaint)
        c.drawText("Reimbursable Travel Payout ($0.76/mi after -6.9 mi)", q2.left + 14f, q2.top + 60f, mutedPaint)
        c.drawText("• Reimbursable Miles: ${String.format(Locale.US, "%.1f", dossier.reimbursableWorkMiles)} mi", q2.left + 14f, q2.top + 82f, bodyBoldPaint)
        c.drawText("• Actual Car Miles Driven: ${String.format(Locale.US, "%.1f", dossier.actualWorkCarMiles)} mi", q2.left + 14f, q2.top + 100f, bodyPaint)
        c.drawText("• Top Clinic: ${dossier.topClinicLabel.take(26)}", q2.left + 14f, q2.top + 118f, bodyPaint)
        c.drawText("• Local $0.00 Rule: Pottstown/Doug/Exeter/Wyo/West Lawn", q2.left + 14f, q2.top + 136f, mutedPaint)

        y += 164f

        // Quadrant 3 (Mid-Left): IRS Charitable Scouting Volunteer Tax Log ($0.14/mi)
        val q3 = RectF(MARGIN, y, MARGIN + boxW, y + 142f)
        fillPaint.color = COLOR_GOLD_SOFT
        c.drawRoundRect(q3, 10f, 10f, fillPaint)
        c.drawRoundRect(q3, 10f, 10f, strokePaint)
        c.drawText("3. IRS SCOUTING TAX LOG ($0.14/MI)", q3.left + 14f, q3.top + 22f, sectionPaint)
        c.drawText(CommuteMath.formatUsd(dossier.scoutingCharitableDeductionUsd), q3.left + 14f, q3.top + 46f, bigStatPaint)
        c.drawText("Charitable Volunteer Mileage Deduction (IRS Pub. 526)", q3.left + 14f, q3.top + 60f, mutedPaint)
        c.drawText("• Volunteer Miles: ${String.format(Locale.US, "%.1f", dossier.scoutingVolunteerMiles)} mi (${dossier.scoutingTaxTripCount} trips)", q3.left + 14f, q3.top + 82f, bodyBoldPaint)
        c.drawText("• Org: Scouting America — Hawk Mtn Council #528", q3.left + 14f, q3.top + 100f, bodyPaint)
        c.drawText("• Roles: Frontier District UC, Roundtable & MBC", q3.left + 14f, q3.top + 118f, bodyPaint)
        c.drawText("• Origin: Birdsboro, PA 19508", q3.left + 14f, q3.top + 133f, mutedPaint)

        // Quadrant 4 (Mid-Right): Frontier Scouting, Sidelines & Anchor Reflections
        val q4 = RectF(MARGIN + boxW + colGap, y, PAGE_W - MARGIN, y + 142f)
        fillPaint.color = COLOR_FOREST_SOFT
        c.drawRoundRect(q4, 10f, 10f, fillPaint)
        c.drawRoundRect(q4, 10f, 10f, strokePaint)
        c.drawText("4. SCOUTING, FAMILY & WELLNESS", q4.left + 14f, q4.top + 22f, sectionPaint)
        c.drawText("${dossier.blueCardsCompletedCount} Completed  ·  ${dossier.blueCardsActiveCount} Active Blue Cards", q4.left + 14f, q4.top + 46f, bodyBoldPaint)
        c.drawText("• Merit Badge Counseling Sessions: ${dossier.meritBadgeSessionsCount}", q4.left + 14f, q4.top + 66f, bodyPaint)
        c.drawText("• Frontier Commissioner Touchpoints: ${dossier.commissionerTouchpointsCount}", q4.left + 14f, q4.top + 84f, bodyPaint)
        c.drawText("• BICYFL & Family Season Games Archived: ${dossier.seasonGamesLoggedCount}", q4.left + 14f, q4.top + 102f, bodyPaint)
        c.drawText("• Anchor Reflections: ${dossier.anchorEntriesCount} (Best Streak: ${dossier.bestAnchorStreakDays}d)", q4.left + 14f, q4.top + 120f, bodyPaint)
        val stepMiles = com.geist.commandcenter.data.WellnessAndFitnessTimerEngine.stepsToMiles(dossier.totalLoggedSteps.toInt())
        c.drawText("• Logged Clinic/Trail Steps: ${dossier.totalLoggedSteps} (~${String.format(Locale.US, "%.1f", stepMiles)} mi)", q4.left + 14f, q4.top + 135f, mutedPaint)

        y += 162f

        // Fleet Garage & Kia Soul Odometer / Maintenance Snapshot
        c.drawText("Fleet Maintenance Snapshot (2023 & 2016 Kia Souls · ${dossier.kiaServiceLogsCount} Services Logged in ${dossier.year})", MARGIN, y, sectionPaint)
        y += 12f
        vehicles.forEach { v ->
            val vRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 42f)
            fillPaint.color = Color.parseColor("#F6F8F6")
            c.drawRoundRect(vRect, 8f, 8f, fillPaint)
            c.drawRoundRect(vRect, 8f, 8f, strokePaint)
            val oilRem = (v.lastOilOdometer + v.oilIntervalMiles) - v.odometer
            val tireRem = (v.lastTireOdometer + v.tireIntervalMiles) - v.odometer
            c.drawText("${v.name} (${v.owner})", MARGIN + 12f, y + 17f, bodyBoldPaint)
            c.drawText("Odometer: ${String.format(Locale.US, "%,d", v.odometer)} mi", MARGIN + 250f, y + 17f, bodyBoldPaint)
            c.drawText("Inspection Due: ${v.inspectionDue.ifBlank { "—" }}", MARGIN + 400f, y + 17f, bodyPaint)
            c.drawText(
                "Next Oil Change in ${String.format(Locale.US, "%,d", oilRem)} mi  ·  Next Tire Rotation in ${String.format(Locale.US, "%,d", tireRem)} mi",
                MARGIN + 12f,
                y + 33f,
                mutedPaint,
            )
            y += 50f
        }

        // Verification Footer Box
        y += 10f
        val footRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 66f)
        fillPaint.color = COLOR_FOREST_SOFT
        c.drawRoundRect(footRect, 8f, 8f, fillPaint)
        c.drawText("Offline Audit Verification Record", MARGIN + 12f, y + 20f, bodyBoldPaint)
        c.drawText(
            "Prepared locally on Pixel by Geist Command Center (100% offline SQLite ledger, zero third-party cloud telemetry).",
            MARGIN + 12f,
            y + 37f,
            bodyPaint,
        )
        c.drawText(
            "Audit Stamp: ${com.geist.commandcenter.data.AnnualCommandDossierEngine.buildCompactQrSummary(dossier)}",
            MARGIN + 12f,
            y + 53f,
            mutedPaint,
        )

        c.drawText("Page 1 · Geist Command Center ${dossier.year} Annual Dossier · Birdsboro, PA (19508)", MARGIN, PAGE_H - 22f, mutedPaint)
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val outFile = File(dir, "Geist_Command_Center_${dossier.year}_Annual_Dossier.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * 4. Wave 11 (v3.6.0): Scoutbook Plus Individual Advancement & Activity History Report PDF
     * Multi-page 8.5x11" report covering Ranks (SMC / BOR Earned / COH Awarded), Eagle-Required & Elective
     * Merit Badges, Youth Leadership Positions of Responsibility (POR), Camping Trips, Hikes, Service & Awards.
     */
    fun exportYouthIndividualHistoryPdf(
        context: Context,
        profile: com.geist.commandcenter.data.ScoutbookYouthProfile,
        audit: com.geist.commandcenter.data.ScoutbookCalculatedAudit,
    ): File {
        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var c = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3CE7A")
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FOREST
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = COLOR_BORDER
        }

        fun ensureSpace(neededHeight: Float, curY: Float): Float {
            if (curY + neededHeight <= PAGE_H - 44f) return curY
            c.drawText(
                "Page $pageNum · ${profile.displayName} Individual History Report · Scouting America / Hawk Mountain Council",
                MARGIN,
                PAGE_H - 20f,
                mutedPaint,
            )
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            c = page.canvas
            return 40f
        }

        // Top Scouting America Banner
        fillPaint.color = COLOR_FOREST
        c.drawRoundRect(RectF(MARGIN, 30f, PAGE_W - MARGIN, 106f), 12f, 12f, fillPaint)
        c.drawText("SCOUTING AMERICA · INDIVIDUAL ADVANCEMENT & ACTIVITY HISTORY", MARGIN + 16f, 51f, subHeaderPaint)
        c.drawText("${profile.displayName}  ·  Rank: ${audit.currentRankName}", MARGIN + 16f, 73f, titlePaint)
        val metaLine = buildString {
            append("BSA ID: ${profile.bsaMemberId.ifBlank { "—" }}")
            append("  ·  Unit: ${profile.unitLabel.ifBlank { "Troop" }}")
            if (profile.patrolName.isNotBlank()) append(" (${profile.patrolName})")
            if (profile.swimClassification.isNotBlank()) append("  ·  Swim: ${profile.swimClassification}")
            if (profile.oaStatus.isNotBlank()) append("  ·  OA: ${profile.oaStatus}")
        }
        c.drawText(metaLine.take(86), MARGIN + 16f, 92f, subHeaderPaint)

        // Summary KPI Strip
        var y = 120f
        fillPaint.color = COLOR_FOREST_SOFT
        c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 48f), 8f, 8f, fillPaint)
        c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 48f), 8f, 8f, strokePaint)
        c.drawText(
            "Eagle Slots: ${audit.totalBadgesTowardEagle21}/21 (${audit.eagleRequiredSlotsFilled}/14 Eagle + ${audit.electiveSlotsFilled} Elec)  ·  Completed Badges: ${audit.completedBadgesCount}",
            MARGIN + 12f,
            y + 19f,
            bodyBoldPaint,
        )
        c.drawText(
            "Camping: ${audit.totalTentNights} Tent / ${audit.totalCabinNights} Cabin (${audit.campingMbQualifyingNights}/20 Camping MB)  ·  Hikes: ${audit.totalHikingMiles} mi  ·  Service: ${audit.totalServiceHours}h (${audit.totalConservationHours}h Conserv.)  ·  POR: ${audit.totalLeadershipMonths} mo",
            MARGIN + 12f,
            y + 36f,
            bodyPaint,
        )
        y += 64f

        // 1. Ranks History Table
        c.drawText("1. Rank Advancement History (SMC · BOR Earned · COH Awarded)", MARGIN, y, sectionPaint)
        y += 10f
        val rankMap = profile.ranks.associateBy { it.rankId }
        com.geist.commandcenter.data.ScoutbookPlusYouthEngine.RANK_SPECS.forEach { spec ->
            val rec = rankMap[spec.rankId]
            if (spec.rankId.startsWith("palm-") && rec == null) return@forEach
            y = ensureSpace(20f, y)
            fillPaint.color = if (rec != null && (rec.status == "EARNED" || rec.status == "AWARDED")) COLOR_FOREST_SOFT else Color.parseColor("#F8F9F8")
            c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 17f), 4f, 4f, fillPaint)
            c.drawText(spec.rankName, MARGIN + 8f, y + 12f, bodyBoldPaint)
            c.drawText(rec?.status ?: "NOT_STARTED", MARGIN + 150f, y + 12f, bodyPaint)
            c.drawText("SMC: ${rec?.smcDateIso?.ifBlank { "—" } ?: "—"}", MARGIN + 245f, y + 12f, mutedPaint)
            c.drawText("BOR Earned: ${rec?.earnedDateIso?.ifBlank { "—" } ?: "—"}", MARGIN + 335f, y + 12f, bodyBoldPaint)
            c.drawText("COH: ${rec?.awardedDateIso?.ifBlank { "—" } ?: "—"}", MARGIN + 455f, y + 12f, mutedPaint)
            y += 20f
        }

        // 2. Merit Badges
        y = ensureSpace(36f, y + 10f)
        c.drawText("2. Merit Badges (${audit.completedBadgesCount} Completed · ${audit.inProgressBadgesCount} In Progress)", MARGIN, y, sectionPaint)
        y += 10f
        if (profile.meritBadges.isEmpty()) {
            c.drawText("• No Merit Badges recorded yet.", MARGIN + 8f, y + 12f, mutedPaint)
            y += 20f
        } else {
            profile.meritBadges.forEach { mb ->
                y = ensureSpace(19f, y)
                fillPaint.color = if (mb.isEagleRequired) COLOR_GOLD_SOFT else COLOR_FOREST_SOFT
                c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 16f), 4f, 4f, fillPaint)
                val tag = if (mb.isEagleRequired) "[Eagle]" else "[Elec]"
                c.drawText("$tag ${mb.badgeName.take(26)}", MARGIN + 8f, y + 11.5f, bodyBoldPaint)
                c.drawText(mb.status, MARGIN + 215f, y + 11.5f, bodyPaint)
                c.drawText("Earned: ${mb.completedDateIso.ifBlank { "—" }}", MARGIN + 295f, y + 11.5f, bodyPaint)
                c.drawText("COH: ${mb.awardedDateIso.ifBlank { "—" }}", MARGIN + 400f, y + 11.5f, mutedPaint)
                if (mb.counselorName.isNotBlank()) {
                    c.drawText(mb.counselorName.take(12), MARGIN + 472f, y + 11.5f, mutedPaint)
                }
                y += 18.5f
            }
        }

        // 3. Youth Positions of Responsibility (POR)
        y = ensureSpace(36f, y + 10f)
        c.drawText("3. Youth Leadership Positions of Responsibility (${audit.totalLeadershipDays} days / ~${audit.totalLeadershipMonths} mo)", MARGIN, y, sectionPaint)
        y += 10f
        if (profile.positions.isEmpty()) {
            c.drawText("• No leadership positions recorded yet.", MARGIN + 8f, y + 12f, mutedPaint)
            y += 20f
        } else {
            profile.positions.forEach { pos ->
                y = ensureSpace(19f, y)
                fillPaint.color = COLOR_FOREST_SOFT
                c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 16f), 4f, 4f, fillPaint)
                c.drawText(pos.positionTitle.take(32), MARGIN + 8f, y + 11.5f, bodyBoldPaint)
                val range = "${pos.startDateIso} -> ${pos.endDateIso.ifBlank { "Current" }}"
                c.drawText(range, MARGIN + 230f, y + 11.5f, bodyPaint)
                c.drawText("${pos.tenureDays()}d (~${pos.tenureMonthsApprox()} mo)", MARGIN + 390f, y + 11.5f, bodyBoldPaint)
                if (pos.appliesToRank.isNotBlank()) {
                    c.drawText("[${pos.appliesToRank}]", MARGIN + 485f, y + 11.5f, mutedPaint)
                }
                y += 18.5f
            }
        }

        // 4. Camping Trips, Hikes, Service Projects & Special Awards
        y = ensureSpace(36f, y + 10f)
        c.drawText("4. Activity Logs — Camping (${profile.campingTrips.size}), Hikes (${profile.hikes.size}), Service (${profile.serviceProjects.size}) & Awards (${profile.awards.size})", MARGIN, y, sectionPaint)
        y += 10f
        profile.campingTrips.forEach { camp ->
            y = ensureSpace(18f, y)
            val kind = if (camp.isLongTermSummerCamp) "Long-Term" else "Short-Term"
            c.drawText("• [Camp] ${camp.startDateIso} · ${camp.tripName.take(28)} (${camp.tentNights} tent / ${camp.cabinNights} cabin · $kind)", MARGIN + 8f, y + 11f, bodyPaint)
            y += 16f
        }
        profile.hikes.forEach { h ->
            y = ensureSpace(18f, y)
            c.drawText("• [Hike] ${h.dateIso} · ${h.trailName.take(32)} — ${h.miles} miles", MARGIN + 8f, y + 11f, bodyPaint)
            y += 16f
        }
        profile.serviceProjects.forEach { s ->
            y = ensureSpace(18f, y)
            val tag = if (s.isEagleProject) "Eagle Project" else if (s.isConservation) "Conservation" else "Service"
            c.drawText("• [$tag] ${s.dateIso} · ${s.projectTitle.take(32)} — ${s.hours} hrs", MARGIN + 8f, y + 11f, bodyPaint)
            y += 16f
        }
        profile.awards.forEach { aw ->
            y = ensureSpace(18f, y)
            c.drawText("• [Award] ${aw.awardName} — Earned: ${aw.earnedDateIso.ifBlank { "—" }} · COH: ${aw.awardedDateIso.ifBlank { "Pending" }}", MARGIN + 8f, y + 11f, bodyPaint)
            y += 16f
        }

        if (audit.needsAwardingAtNextCoh.isNotEmpty()) {
            y = ensureSpace(44f, y + 8f)
            fillPaint.color = COLOR_GOLD_SOFT
            val cohText = audit.needsAwardingAtNextCoh.take(6).joinToString("  ·  ")
            c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + 34f), 6f, 6f, fillPaint)
            c.drawText("Needs Purchasing / Awarding at Next Court of Honor (${audit.needsAwardingAtNextCoh.size}):", MARGIN + 10f, y + 14f, bodyBoldPaint)
            c.drawText(cohText.take(92), MARGIN + 10f, y + 27f, bodyPaint)
        }

        c.drawText(
            "Page $pageNum · ${profile.displayName} Individual History Report · Generated ${LocalDate.now()} by Geist Command Center",
            MARGIN,
            PAGE_H - 20f,
            mutedPaint,
        )
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeName = profile.displayName.replace(Regex("""[^A-Za-z0-9]+"""), "_")
        val outFile = File(dir, "ScoutbookPlus_${safeName}_Individual_History.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * 6. v5.0.0: CPA-Ready Annual Tax, Payroll, Dual-Kia Mileage & Scouting Charitable Master Packet PDF
     */
    fun exportYearEndMasterTaxPacketPdf(
        context: Context,
        report: com.geist.commandcenter.data.YearEndMasterTaxReport,
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GOLD
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_FOREST
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 8.8f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER
            strokeWidth = 1f
        }

        // Header banner
        fillPaint.color = COLOR_FOREST
        c.drawRoundRect(RectF(MARGIN, 34f, PAGE_W - MARGIN, 102f), 10f, 10f, fillPaint)
        c.drawText("GEIST COMMAND CENTER — ${report.taxYear} ANNUAL TAX & PAYROLL PACKET", MARGIN + 16f, 62f, titlePaint)
        c.drawText(
            "Chad Geist · Travel CCMA (Dermatology Partners) & Scouting America Frontier District Volunteer",
            MARGIN + 16f,
            84f,
            subPaint,
        )

        var y = 126f
        fun drawSectionCard(title: String, rows: List<Pair<String, String>>, accentBg: Int = COLOR_FOREST_SOFT) {
            c.drawText(title, MARGIN, y, secPaint)
            y += 8f
            val boxH = (rows.size * 22f) + 14f
            fillPaint.color = accentBg
            c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + boxH), 8f, 8f, fillPaint)
            c.drawRoundRect(RectF(MARGIN, y, PAGE_W - MARGIN, y + boxH), 8f, 8f, strokePaint)
            var ry = y + 18f
            rows.forEachIndexed { idx, (label, value) ->
                val isLast = idx == rows.lastIndex
                c.drawText(label, MARGIN + 12f, ry, if (isLast) boldPaint else bodyPaint)
                val valW = boldPaint.measureText(value)
                c.drawText(value, PAGE_W - MARGIN - 14f - valW, ry, boldPaint)
                ry += 22f
            }
            y += boxH + 18f
        }

        drawSectionCard(
            "1. W-2 Payroll & FLSA Weekly Overtime Audit ($21.96/hr Base · $32.94/hr 1.5x OT)",
            listOf(
                "Regular Worked Hours (<= 40.0 hrs/wk)" to String.format(Locale.US, "%.2f hrs", report.regularWorkedHours),
                "FLSA Weekly Overtime Hours (> 40.0 hrs/wk)" to String.format(Locale.US, "%.2f hrs", report.overtimeWorkedHours),
                "Paid Leave / PTO / Holiday Straight-Time Hours" to String.format(Locale.US, "%.2f hrs", report.paidLeaveHours),
                "Total Logged Shift Days / Distinct Clinics Worked" to "${report.totalShiftCount} days · ${report.distinctClinicsWorked} clinics",
                "Estimated Annual W-2 Gross Wages" to String.format(Locale.US, "$%,.2f", report.estimatedW2GrossWagesUsd),
            ),
        )

        val bizRows = mutableListOf(
            "Total Kia Work Miles Driven (Birdsboro 19508 Base)" to String.format(Locale.US, "%,.1f mi", report.totalWorkKiaMiles),
            "Employer Reimbursed Miles ($0.76/mi · -6.9 mi/day · 5 local excluded)" to String.format(Locale.US, "%,.1f mi", report.reimbursedWorkMiles),
            "Unreimbursed Local & Daily-Deducted Work Miles" to String.format(Locale.US, "%,.1f mi", report.unreimbursedWorkMiles),
            "PA Turnpike Tolls & Clinic Parking Receipts" to String.format(Locale.US, "$%,.2f", report.tollsAndParkingUsd),
        )
        if (report.kia2023BusinessUsePercent != null) {
            bizRows.add("2023 Kia Soul Annual Business-Use Odometer Share" to "${report.kia2023BusinessUsePercent}%")
        }
        bizRows.add("Total Tax-Free Employer Mileage Reimbursement" to String.format(Locale.US, "$%,.2f", report.totalEmployerMileageReimbUsd))
        drawSectionCard("2. Travel CCMA Clinic Mileage, Tolls & 2023 Kia Soul Odometer Ledger", bizRows)

        drawSectionCard(
            "3. IRS Schedule A Scouting America Volunteer Charitable Deduction ($0.14/mi)",
            listOf(
                "Volunteer Scouting America Driving Miles (Hawk Mountain Council)" to String.format(Locale.US, "%,.1f mi", report.scoutingVolunteerMiles),
                "IRS Charitable Mileage Valuation ($0.14/mi Statutory Rate)" to String.format(Locale.US, "$%,.2f", report.scoutingIrsMileageDeductionUsd),
                "Unreimbursed Out-of-Pocket Scouting Volunteer Supplies & Uniforms" to String.format(Locale.US, "$%,.2f", report.scoutingOutOfPocketExpensesUsd),
                "Total Schedule A Scouting America Charitable Deduction" to String.format(Locale.US, "$%,.2f", report.totalScoutingCharitableDeductionUsd),
            ),
            accentBg = COLOR_GOLD_SOFT,
        )

        c.drawText(
            "Prepared ${LocalDate.now()} by Geist Command Center v5.0 · Zero patient/PHI data · Keep with W-2 & receipts for CPA review.",
            MARGIN,
            PAGE_H - 26f,
            mutedPaint,
        )
        doc.finishPage(page)

        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val outFile = File(dir, "Geist_${report.taxYear}_Annual_Tax_Payroll_Scouting_Packet.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * 7. v5.0.0: Printable Landscape 3-Part Perforated BSA Application for Merit Badge ("Blue Card") PDF
     *    Columns: (1) Application / Unit Leader Copy · (2) Applicant's (Scout's) Record · (3) Counselor's Record
     */
    fun exportThreePartBlueCardPdf(
        context: Context,
        badge: MeritBadgeEntity,
        scoutName: String,
        troop: String,
        completedReqs: List<String>,
        isComplete: Boolean,
        dateIso: String = LocalDate.now().toString(),
    ): File {
        val doc = PdfDocument()
        val landW = 792
        val landH = 612
        val pageInfo = PdfDocument.PageInfo.Builder(landW, landH, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val blueHeader = Color.parseColor("#164A84")
        val blueTint = Color.parseColor("#EBF3FC")
        val blueBorder = Color.parseColor("#8FB5DE")

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = blueBorder
            strokeWidth = 1.4f
        }
        val perfPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#7A9CC2")
            strokeWidth = 1f
        }
        val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CFE4FF")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#35557A")
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 9.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 8.5f
        }

        // Outer card background
        fill.color = blueTint
        c.drawRoundRect(RectF(24f, 24f, landW - 24f, landH - 24f), 10f, 10f, fill)
        c.drawRoundRect(RectF(24f, 24f, landW - 24f, landH - 24f), 10f, 10f, border)

        val colW = (landW - 48f) / 3f
        val panels = listOf(
            "PART 1 · UNIT / ADVANCEMENT COPY" to "Retained by Troop Advancement Chair",
            "PART 2 · APPLICANT'S (SCOUT) RECORD" to "Retained by Scout until Eagle BOR",
            "PART 3 · COUNSELOR'S RECORD" to "Retained by Chad Geist (Frontier District)",
        )

        panels.forEachIndexed { idx, (panelTitle, panelSub) ->
            val left = 24f + (idx * colW)
            val right = left + colW
            if (idx > 0) {
                // Dashed perforation fold line
                var py = 30f
                while (py < landH - 30f) {
                    c.drawLine(left, py, left, (py + 6f).coerceAtMost(landH - 30f), perfPaint)
                    py += 11f
                }
            }

            fill.color = blueHeader
            c.drawRoundRect(RectF(left + 10f, 34f, right - 10f, 84f), 6f, 6f, fill)
            c.drawText(panelTitle, left + 18f, 54f, hPaint)
            c.drawText(panelSub, left + 18f, 71f, subHPaint)

            var y = 104f
            fun field(lbl: String, value: String) {
                c.drawText(lbl.uppercase(Locale.US), left + 16f, y, labelPaint)
                c.drawText(value.take(34), left + 16f, y + 13f, valPaint)
                c.drawLine(left + 16f, y + 17f, right - 16f, y + 17f, border)
                y += 32f
            }

            field("Merit Badge", "${badge.name}${if (badge.isEagle) " (Eagle Required)" else ""}")
            field("Applicant (Scout)", scoutName.ifBlank { "Scout Candidate" })
            field("Unit & District / Council", "${troop.ifBlank { "Troop" }} · Frontier / Hawk Mountain")
            field("Status & Date", "${if (isComplete) "COMPLETED BLUE CARD" else "PARTIAL RECORD"} · $dateIso")

            c.drawText("VERIFIED REQUIREMENTS (${completedReqs.size})", left + 16f, y + 4f, labelPaint)
            y += 18f
            val shown = if (completedReqs.isEmpty()) listOf("In counseling — requirements in progress") else completedReqs.take(10)
            for (req in shown) {
                c.drawText("✓ ${req.take(38)}", left + 16f, y, bodyPaint)
                y += 15f
            }
            if (completedReqs.size > 10) {
                c.drawText("+ ${completedReqs.size - 10} additional requirement(s) initialed", left + 16f, y, bodyPaint)
            }

            // Counselor & Unit Leader signature boxes at bottom of each stub
            val sigY = landH - 108f
            c.drawText("MERIT BADGE COUNSELOR", left + 16f, sigY, labelPaint)
            c.drawText("Chad Geist · Hawk Mountain Council #528", left + 16f, sigY + 13f, valPaint)
            c.drawText("Counselor Signature: ______________________", left + 16f, sigY + 32f, bodyPaint)
            c.drawText("Unit Leader Sig: __________________________", left + 16f, sigY + 52f, bodyPaint)
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val safeScout = scoutName.ifBlank { "Scout" }.replace(Regex("""[^A-Za-z0-9]+"""), "_")
        val safeBadge = badge.name.replace(Regex("""[^A-Za-z0-9]+"""), "_")
        val outFile = File(dir, "BlueCard_3Part_${safeBadge}_${safeScout}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun sharePdfFile(context: Context, pdfFile: File, chooserTitle: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}
