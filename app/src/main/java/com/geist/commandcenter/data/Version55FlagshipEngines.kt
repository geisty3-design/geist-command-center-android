package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// VERSION 5.5.0 (WAVE 3) FLAGSHIP ENGINES — PAYCHECK PRECISION & FAMILY COSTS
// 1. PayRateHistoryLedgerEngine          (Work Pay -> Effective-Date Raise Ledger)
// 2. MileageDepositMatcherEngine         (Work Pay -> Mileage Check Submitted vs Deposited)
// 3. DualKiaTrueCostAnalyzerEngine       (Driving -> True Cost-Per-Mile & $0.76 Margin)
// 4. KidsDuesAndFundraiserEngine         (Family -> Kids' Sports, Band & Scouting Dues)
// 5. ScoutingVolunteerReceiptVaultEngine (Scouting -> Out-of-Pocket Receipt + $0.14/mi Vault)
// 6. BiweeklyPaydayAndDuesRadarEngine    (Today & Pay -> Biweekly Payday & Renewal Markers)
// ============================================================================

private fun cleanV55Token(raw: String): String =
    raw.replace("|", "/").replace(";;", ";").replace("\n", " ").replace("\r", " ").trim()

private fun roundUsd2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

// ============================================================================
// 1. WORK -> PAY: PAY-RATE HISTORY & EFFECTIVE-DATE RAISE LEDGER
// ============================================================================

data class PayRateHistoryRecord(
    val id: String,
    val effectiveDateIso: String,
    val hourlyRateUsd: Double,
    val note: String,
) {
    val overtimeRateUsd: Double
        get() = roundUsd2(hourlyRateUsd * 1.5)
}

data class HistoricalPayAuditSummary(
    val activeRateTodayUsd: Double,
    val activeOvertimeRateUsd: Double,
    val totalWorkedHoursYtd: Double,
    val totalOvertimeHoursYtd: Double,
    val exactHistoricalGrossUsdYtd: Double,
)

object PayRateHistoryLedgerEngine {
    const val SETTINGS_KEY = "v55PayRateHistory"
    const val BASELINE_RATE_USD = 21.96

    val DEFAULT_BASELINE = PayRateHistoryRecord(
        id = "base-2196",
        effectiveDateIso = "2026-01-01",
        hourlyRateUsd = BASELINE_RATE_USD,
        note = "Travel CCMA Baseline Rate ($21.96/hr · 1.5x OT $32.94/hr)",
    )

    fun parseRecords(raw: String?): List<PayRateHistoryRecord> {
        if (raw.isNullOrBlank()) return listOf(DEFAULT_BASELINE)
        val parsed = raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 4 || p[1].isBlank()) return@mapNotNull null
            val rate = p[2].toDoubleOrNull() ?: return@mapNotNull null
            if (rate <= 0.0) return@mapNotNull null
            PayRateHistoryRecord(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                effectiveDateIso = p[1].trim(),
                hourlyRateUsd = roundUsd2(rate),
                note = p[3].trim(),
            )
        }.sortedBy { it.effectiveDateIso }
        return if (parsed.isEmpty()) listOf(DEFAULT_BASELINE) else parsed
    }

    fun encodeRecords(items: List<PayRateHistoryRecord>): String =
        items.sortedBy { it.effectiveDateIso }.joinToString(";;") { r ->
            listOf(
                cleanV55Token(r.id),
                cleanV55Token(r.effectiveDateIso),
                String.format(Locale.US, "%.2f", r.hourlyRateUsd),
                cleanV55Token(r.note),
            ).joinToString("|")
        }

    fun resolveRateForDate(
        dateIso: String,
        records: List<PayRateHistoryRecord>,
        fallbackRateUsd: Double = BASELINE_RATE_USD,
    ): Double {
        val sorted = records.sortedBy { it.effectiveDateIso }
        val match = sorted.lastOrNull { it.effectiveDateIso <= dateIso }
        return match?.hourlyRateUsd ?: sorted.firstOrNull()?.hourlyRateUsd ?: fallbackRateUsd
    }

    fun auditYearToDate(
        year: Int,
        timeEntries: List<TimeEntryEntity>,
        records: List<PayRateHistoryRecord>,
        todayIso: String = LocalDate.now().toString(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): HistoricalPayAuditSummary {
        val activeToday = resolveRateForDate(todayIso, records)
        val yearPrefix = "$year-"
        val yearEntries = timeEntries
            .filter { it.dateIso.startsWith(yearPrefix) }
            .sortedWith(compareBy<TimeEntryEntity> { it.dateIso }.thenBy { it.clockInTime })

        // Group by Monday of workweek for FLSA 40-hour overtime accuracy while honoring per-day effective raises
        val byWeek = yearEntries.groupBy { e ->
            val d = runCatching { LocalDate.parse(e.dateIso) }.getOrNull()
            d?.let { TimeClockMath.mondayOfWeek(it).toString() } ?: e.dateIso
        }

        var totalHrs = 0.0
        var totalOtHrs = 0.0
        var totalGross = 0.0

        byWeek.values.forEach { weekList ->
            var runningWeekHrs = 0.0
            weekList.forEach { entry ->
                val hrs = TimeClockMath.decimalHours(TimeClockMath.netWorkedSeconds(entry, nowEpochMs))
                val rate = resolveRateForDate(entry.dateIso, records)
                val before = runningWeekHrs
                val after = runningWeekHrs + hrs
                val otInThisShift = (after - 40.0).coerceAtLeast(0.0) - (before - 40.0).coerceAtLeast(0.0)
                val regInThisShift = (hrs - otInThisShift).coerceAtLeast(0.0)

                totalHrs += hrs
                totalOtHrs += otInThisShift
                totalGross += (regInThisShift * rate) + (otInThisShift * rate * 1.5)
                runningWeekHrs = after
            }
        }

        return HistoricalPayAuditSummary(
            activeRateTodayUsd = activeToday,
            activeOvertimeRateUsd = roundUsd2(activeToday * 1.5),
            totalWorkedHoursYtd = roundUsd2(totalHrs),
            totalOvertimeHoursYtd = roundUsd2(totalOtHrs),
            exactHistoricalGrossUsdYtd = roundUsd2(totalGross),
        )
    }
}

// ============================================================================
// 2. WORK -> PAY: MILEAGE CHECK DEPOSIT MATCHER (SUBMITTED VS DEPOSITED)
// ============================================================================

data class MileageClaimDepositRecord(
    val id: String,
    val periodLabel: String, // e.g. "2026-12 Expense Sheet"
    val submittedDateIso: String,
    val claimedReimbMiles: Double,
    val expectedPayoutUsd: Double,
    val status: String, // Submitted | Deposited
    val depositedDateIso: String = "",
    val depositedAmountUsd: Double = 0.0,
) {
    val varianceUsd: Double
        get() = if (status == "Deposited") roundUsd2(depositedAmountUsd - expectedPayoutUsd) else 0.0
}

data class MileageDepositReconciliation(
    val totalLedgerEligibleUsd: Double,
    val totalSubmittedPendingUsd: Double,
    val totalDepositedUsd: Double,
    val totalVarianceUsd: Double,
    val unsubmittedBalanceUsd: Double,
)

object MileageDepositMatcherEngine {
    const val SETTINGS_KEY = "v55MileageDeposits"

    fun parseRecords(raw: String?): List<MileageClaimDepositRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 8 || p[1].isBlank()) return@mapNotNull null
            MileageClaimDepositRecord(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                periodLabel = p[1],
                submittedDateIso = p[2],
                claimedReimbMiles = p[3].toDoubleOrNull() ?: 0.0,
                expectedPayoutUsd = p[4].toDoubleOrNull() ?: 0.0,
                status = p[5].ifBlank { "Submitted" },
                depositedDateIso = p[6],
                depositedAmountUsd = p[7].toDoubleOrNull() ?: 0.0,
            )
        }.sortedByDescending { it.submittedDateIso }
    }

    fun encodeRecords(items: List<MileageClaimDepositRecord>): String =
        items.joinToString(";;") { r ->
            listOf(
                cleanV55Token(r.id),
                cleanV55Token(r.periodLabel),
                cleanV55Token(r.submittedDateIso),
                String.format(Locale.US, "%.1f", r.claimedReimbMiles),
                String.format(Locale.US, "%.2f", r.expectedPayoutUsd),
                cleanV55Token(r.status),
                cleanV55Token(r.depositedDateIso),
                String.format(Locale.US, "%.2f", r.depositedAmountUsd),
            ).joinToString("|")
        }

    fun reconcile(
        records: List<MileageClaimDepositRecord>,
        totalEligibleFromShiftsUsd: Double,
    ): MileageDepositReconciliation {
        val pending = records.filter { it.status != "Deposited" }.sumOf { it.expectedPayoutUsd }
        val depositedExpected = records.filter { it.status == "Deposited" }.sumOf { it.expectedPayoutUsd }
        val depositedActual = records.filter { it.status == "Deposited" }.sumOf { it.depositedAmountUsd }
        val variance = depositedActual - depositedExpected
        val unsubmitted = (totalEligibleFromShiftsUsd - (pending + depositedExpected)).coerceAtLeast(0.0)

        return MileageDepositReconciliation(
            totalLedgerEligibleUsd = roundUsd2(totalEligibleFromShiftsUsd),
            totalSubmittedPendingUsd = roundUsd2(pending),
            totalDepositedUsd = roundUsd2(depositedActual),
            totalVarianceUsd = roundUsd2(variance),
            unsubmittedBalanceUsd = roundUsd2(unsubmitted),
        )
    }
}

// ============================================================================
// 3. DRIVING: TRUE DUAL-KIA COST-PER-MILE & REIMBURSEMENT MARGIN ANALYZER
// ============================================================================

data class KiaCostAssumption(
    val vehicleId: String,
    val monthlyInsuranceUsd: Double, // State Farm monthly premium
    val annualRegAndInspectionUsd: Double, // PA Reg + PA Safety/Emissions
    val oilChangeCostUsd: Double, // Grease & full-synthetic oil change cost
    val tireAndBrakeReservePerMileUsd: Double, // e.g. $0.035/mi
    val fallbackMpg: Double,
    val fallbackGasPriceUsd: Double,
)

data class KiaTrueCostBreakdown(
    val vehicleId: String,
    val vehicleName: String,
    val weeklyMilesPace: Int,
    val annualProjectedMiles: Int,
    val effectiveMpg: Double,
    val fuelCostPerMileUsd: Double,
    val greaseOilCostPerMileUsd: Double,
    val tireMaintenancePerMileUsd: Double,
    val fixedInsRegPerMileUsd: Double,
    val variableCostPerMileUsd: Double,
    val trueAllInCostPerMileUsd: Double,
    val reimbRatePerMileUsd: Double,
    val netVariableMarginPerReimbMileUsd: Double,
    val netAllInMarginPerReimbMileUsd: Double,
)

object DualKiaTrueCostAnalyzerEngine {
    const val SETTINGS_KEY = "v55KiaCostAssumptions"

    fun defaultAssumptionFor(vehicleId: String): KiaCostAssumption =
        if (vehicleId.contains("2016")) {
            KiaCostAssumption(
                vehicleId = vehicleId,
                monthlyInsuranceUsd = 95.0,
                annualRegAndInspectionUsd = 135.0,
                oilChangeCostUsd = 68.0,
                tireAndBrakeReservePerMileUsd = 0.04,
                fallbackMpg = 28.0,
                fallbackGasPriceUsd = 3.19,
            )
        } else {
            KiaCostAssumption(
                vehicleId = vehicleId,
                monthlyInsuranceUsd = 118.0,
                annualRegAndInspectionUsd = 135.0,
                oilChangeCostUsd = 75.0,
                tireAndBrakeReservePerMileUsd = 0.035,
                fallbackMpg = 31.0,
                fallbackGasPriceUsd = 3.19,
            )
        }

    fun parseAssumptions(raw: String?): Map<String, KiaCostAssumption> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = linkedMapOf<String, KiaCostAssumption>()
        raw.split(";;").forEach { row ->
            val p = row.split("|")
            if (p.size >= 7 && p[0].isNotBlank()) {
                val def = defaultAssumptionFor(p[0])
                out[p[0]] = KiaCostAssumption(
                    vehicleId = p[0],
                    monthlyInsuranceUsd = p[1].toDoubleOrNull() ?: def.monthlyInsuranceUsd,
                    annualRegAndInspectionUsd = p[2].toDoubleOrNull() ?: def.annualRegAndInspectionUsd,
                    oilChangeCostUsd = p[3].toDoubleOrNull() ?: def.oilChangeCostUsd,
                    tireAndBrakeReservePerMileUsd = p[4].toDoubleOrNull() ?: def.tireAndBrakeReservePerMileUsd,
                    fallbackMpg = (p[5].toDoubleOrNull() ?: def.fallbackMpg).coerceAtLeast(10.0),
                    fallbackGasPriceUsd = (p[6].toDoubleOrNull() ?: def.fallbackGasPriceUsd).coerceAtLeast(1.0),
                )
            }
        }
        return out
    }

    fun encodeAssumptions(map: Map<String, KiaCostAssumption>): String =
        map.values.joinToString(";;") { a ->
            listOf(
                cleanV55Token(a.vehicleId),
                String.format(Locale.US, "%.2f", a.monthlyInsuranceUsd),
                String.format(Locale.US, "%.2f", a.annualRegAndInspectionUsd),
                String.format(Locale.US, "%.2f", a.oilChangeCostUsd),
                String.format(Locale.US, "%.3f", a.tireAndBrakeReservePerMileUsd),
                String.format(Locale.US, "%.1f", a.fallbackMpg),
                String.format(Locale.US, "%.2f", a.fallbackGasPriceUsd),
            ).joinToString("|")
        }

    fun analyzeVehicle(
        vehicle: VehicleEntity,
        assumption: KiaCostAssumption?,
        weeklyMilesPace: Int,
        fuelEntries: List<KiaFuelFillUpEntry>,
        reimbRatePerMileUsd: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): KiaTrueCostBreakdown {
        val cfg = assumption ?: defaultAssumptionFor(vehicle.id)
        val safeWeekly = weeklyMilesPace.coerceAtLeast(50)
        val annualMiles = safeWeekly * 52

        val mpgStats = KiaGloveboxAndFuelEngine.computeMpgAnalytics(
            entries = fuelEntries,
            vehicleId = vehicle.id,
            reimbRatePerMile = reimbRatePerMileUsd,
        )
        val effMpg = if (mpgStats.measuredMpg > 0.0) mpgStats.measuredMpg else cfg.fallbackMpg
        val effGasPrice = if (mpgStats.averagePricePerGallonUsd > 0.0) mpgStats.averagePricePerGallonUsd else cfg.fallbackGasPriceUsd

        val fuelPerMi = effGasPrice / effMpg.coerceAtLeast(10.0)
        val oilInterval = vehicle.oilIntervalMiles.coerceAtLeast(2500).toDouble()
        val oilPerMi = cfg.oilChangeCostUsd / oilInterval
        val tireMaintPerMi = cfg.tireAndBrakeReservePerMileUsd
        val annualFixedUsd = (cfg.monthlyInsuranceUsd * 12.0) + cfg.annualRegAndInspectionUsd
        val fixedPerMi = annualFixedUsd / annualMiles.toDouble()

        val variablePerMi = fuelPerMi + oilPerMi + tireMaintPerMi
        val allInPerMi = variablePerMi + fixedPerMi

        fun r3(v: Double): Double = (v * 1000.0).roundToInt() / 1000.0

        return KiaTrueCostBreakdown(
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            weeklyMilesPace = safeWeekly,
            annualProjectedMiles = annualMiles,
            effectiveMpg = (effMpg * 10.0).roundToInt() / 10.0,
            fuelCostPerMileUsd = r3(fuelPerMi),
            greaseOilCostPerMileUsd = r3(oilPerMi),
            tireMaintenancePerMileUsd = r3(tireMaintPerMi),
            fixedInsRegPerMileUsd = r3(fixedPerMi),
            variableCostPerMileUsd = r3(variablePerMi),
            trueAllInCostPerMileUsd = r3(allInPerMi),
            reimbRatePerMileUsd = reimbRatePerMileUsd,
            netVariableMarginPerReimbMileUsd = r3(reimbRatePerMileUsd - variablePerMi),
            netAllInMarginPerReimbMileUsd = r3(reimbRatePerMileUsd - allInPerMi),
        )
    }
}

// ============================================================================
// 4. FAMILY: KIDS' SPORTS, BAND & SCOUTING DUES / FUNDRAISER TRACKER
// ============================================================================

data class KidDuesFundraiserItem(
    val id: String,
    val kidKey: String, // aubree | chase
    val programTag: String, // Scouting | Softball | Marching Band | Baseball | BICYFL Football
    val title: String,
    val dueDateIso: String,
    val grossFeeUsd: Double,
    val fundraiserCreditUsd: Double,
    val amountPaidUsd: Double,
) {
    val netRemainingUsd: Double
        get() = roundUsd2((grossFeeUsd - fundraiserCreditUsd - amountPaidUsd).coerceAtLeast(0.0))

    val isPaidInFull: Boolean
        get() = netRemainingUsd <= 0.009
}

object KidsDuesAndFundraiserEngine {
    const val SETTINGS_KEY = "v55KidsDuesLedger"

    val PROGRAM_TAGS = listOf(
        "Scouting",
        "Softball",
        "Marching Band",
        "Baseball",
        "BICYFL Football",
    )

    fun parseItems(raw: String?): List<KidDuesFundraiserItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 8 || p[3].isBlank()) return@mapNotNull null
            KidDuesFundraiserItem(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                kidKey = p[1].ifBlank { "aubree" },
                programTag = p[2].ifBlank { "Scouting" },
                title = p[3],
                dueDateIso = p[4],
                grossFeeUsd = p[5].toDoubleOrNull() ?: 0.0,
                fundraiserCreditUsd = p[6].toDoubleOrNull() ?: 0.0,
                amountPaidUsd = p[7].toDoubleOrNull() ?: 0.0,
            )
        }.sortedWith(compareBy<KidDuesFundraiserItem> { it.isPaidInFull }.thenBy { it.dueDateIso.ifBlank { "9999-12-31" } })
    }

    fun encodeItems(items: List<KidDuesFundraiserItem>): String =
        items.joinToString(";;") { d ->
            listOf(
                cleanV55Token(d.id),
                cleanV55Token(d.kidKey),
                cleanV55Token(d.programTag),
                cleanV55Token(d.title),
                cleanV55Token(d.dueDateIso),
                String.format(Locale.US, "%.2f", d.grossFeeUsd),
                String.format(Locale.US, "%.2f", d.fundraiserCreditUsd),
                String.format(Locale.US, "%.2f", d.amountPaidUsd),
            ).joinToString("|")
        }
}

// ============================================================================
// 5. SCOUTING: VOLUNTEER RECEIPT & OUT-OF-POCKET TAX VAULT (+ $0.14/MI)
// ============================================================================

data class ScoutingVolunteerReceipt(
    val id: String,
    val dateIso: String,
    val category: String, // Merit Badge Supplies | Campout & Unit Support | Commissioner & Roundtable | Uniform & Training
    val itemOrVendor: String,
    val amountUsd: Double,
    val notes: String,
)

object ScoutingVolunteerReceiptVaultEngine {
    const val SETTINGS_KEY = "v55ScoutingReceipts"
    const val IRS_CHARITABLE_RATE_PER_MILE = 0.14

    val CATEGORIES = listOf(
        "Merit Badge Supplies",
        "Campout & Unit Support",
        "Commissioner & Roundtable",
        "Uniform & Training",
    )

    fun parseReceipts(raw: String?): List<ScoutingVolunteerReceipt> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { row ->
            val p = row.split("|")
            if (p.size < 6 || p[3].isBlank()) return@mapNotNull null
            ScoutingVolunteerReceipt(
                id = p[0].ifBlank { UUID.randomUUID().toString() },
                dateIso = p[1],
                category = p[2].ifBlank { "Merit Badge Supplies" },
                itemOrVendor = p[3],
                amountUsd = p[4].toDoubleOrNull() ?: 0.0,
                notes = p[5],
            )
        }.sortedByDescending { it.dateIso }
    }

    fun encodeReceipts(items: List<ScoutingVolunteerReceipt>): String =
        items.joinToString(";;") { r ->
            listOf(
                cleanV55Token(r.id),
                cleanV55Token(r.dateIso),
                cleanV55Token(r.category),
                cleanV55Token(r.itemOrVendor),
                String.format(Locale.US, "%.2f", r.amountUsd),
                cleanV55Token(r.notes),
            ).joinToString("|")
        }

    fun buildTaxVaultExportText(
        year: Int,
        receipts: List<ScoutingVolunteerReceipt>,
        scoutingCharitableMiles: Double,
    ): String {
        val yearReceipts = receipts.filter { it.dateIso.startsWith("$year-") }
        val receiptsTotal = roundUsd2(yearReceipts.sumOf { it.amountUsd })
        val mileageTotal = roundUsd2(scoutingCharitableMiles * IRS_CHARITABLE_RATE_PER_MILE)
        val combinedTotal = roundUsd2(receiptsTotal + mileageTotal)

        return buildString {
            appendLine("SCOUTING AMERICA VOLUNTEER TAX DEDUCTION SUMMARY ($year)")
            appendLine("Hawk Mountain Council #528 · Frontier District")
            appendLine("--------------------------------------------------")
            appendLine(String.format(Locale.US, "Charitable Mileage: %.1f mi @ $0.14/mi = $%.2f", scoutingCharitableMiles, mileageTotal))
            appendLine(String.format(Locale.US, "Unreimbursed Volunteer Receipts (%d): $%.2f", yearReceipts.size, receiptsTotal))
            appendLine(String.format(Locale.US, "COMBINED VOLUNTEER DEDUCTION: $%.2f", combinedTotal))
            if (yearReceipts.isNotEmpty()) {
                appendLine()
                appendLine("Itemized Out-of-Pocket Volunteer Receipts:")
                yearReceipts.sortedBy { it.dateIso }.forEach { r ->
                    appendLine(String.format(Locale.US, "• %s | %s | %s | $%.2f", r.dateIso, r.category, r.itemOrVendor, r.amountUsd))
                }
            }
        }.trimEnd()
    }
}

// ============================================================================
// 6. TODAY & PAY: BIWEEKLY PAYDAY, KIDS' DUES & PA KIA RENEWAL RADAR
// ============================================================================

data class FinancialCalendarMarker(
    val dateIso: String,
    val daysFromToday: Long,
    val kind: String, // PAYDAY | KIDS_DUES | STATE_FARM | PA_REGISTRATION | PA_INSPECTION
    val title: String,
    val detail: String,
)

object BiweeklyPaydayAndDuesRadarEngine {
    const val SETTINGS_KEY_ANCHOR_PAYDAY = "v55PaydayAnchorIso"
    const val DEFAULT_ANCHOR_PAYDAY_ISO = "2026-12-18" // Biweekly Friday anchor (editable in 1 tap)

    fun buildUpcomingMarkers(
        today: LocalDate,
        anchorPaydayIso: String?,
        horizonDays: Long = 65L,
        kidsDues: List<KidDuesFundraiserItem> = emptyList(),
        kiaPredictions: List<KiaPacePrediction> = emptyList(),
    ): List<FinancialCalendarMarker> {
        val anchor = runCatching {
            LocalDate.parse(anchorPaydayIso?.trim().orEmpty().ifBlank { DEFAULT_ANCHOR_PAYDAY_ISO })
        }.getOrElse { LocalDate.of(2026, 12, 18) }

        val endHorizon = today.plusDays(horizonDays)
        val markers = mutableListOf<FinancialCalendarMarker>()

        // 1. Project biweekly paydays within [today, today + horizonDays]
        val diffDays = ChronoUnit.DAYS.between(anchor, today)
        val kStart = kotlin.math.floor(diffDays / 14.0).toLong() - 1L
        for (k in kStart..(kStart + 8L)) {
            val payday = anchor.plusDays(k * 14L)
            if (!payday.isBefore(today) && !payday.isAfter(endHorizon)) {
                markers.add(
                    FinancialCalendarMarker(
                        dateIso = payday.toString(),
                        daysFromToday = ChronoUnit.DAYS.between(today, payday),
                        kind = "PAYDAY",
                        title = "Dermatology Partners Biweekly Payday",
                        detail = "Check hours ($21.96/hr) & mileage deposit ($0.76/mi)",
                    )
                )
            }
        }

        // 2. Open Kids' Sports / Band / Scouting Dues
        kidsDues.filter { !it.isPaidInFull && it.dueDateIso.isNotBlank() }.forEach { item ->
            val due = runCatching { LocalDate.parse(item.dueDateIso) }.getOrNull() ?: return@forEach
            if (!due.isBefore(today.minusDays(7)) && !due.isAfter(endHorizon)) {
                val kidName = if (item.kidKey == "chase") "Chase" else "Aubree"
                markers.add(
                    FinancialCalendarMarker(
                        dateIso = item.dueDateIso,
                        daysFromToday = ChronoUnit.DAYS.between(today, due),
                        kind = "KIDS_DUES",
                        title = "$kidName · ${item.title} (${item.programTag})",
                        detail = String.format(Locale.US, "$%.2f remaining due", item.netRemainingUsd),
                    )
                )
            }
        }

        // 3. State Farm Monthly Billing + 6-Month Policy Expiration + PA Reg & PA Inspection
        kiaPredictions.forEach { pred ->
            // Monthly State Farm billing day derived from effective/expiration day (e.g. 28th of each month)
            if (pred.insuranceCarrierCycle.contains("Monthly", ignoreCase = true)) {
                val billDay = runCatching { LocalDate.parse(pred.insuranceEffectiveIso).dayOfMonth }.getOrDefault(28)
                for (mOffset in 0L..2L) {
                    val ym = YearMonth.from(today).plusMonths(mOffset)
                    val actualDay = billDay.coerceAtMost(ym.lengthOfMonth())
                    val billDate = ym.atDay(actualDay)
                    if (!billDate.isBefore(today) && !billDate.isAfter(endHorizon)) {
                        markers.add(
                            FinancialCalendarMarker(
                                dateIso = billDate.toString(),
                                daysFromToday = ChronoUnit.DAYS.between(today, billDate),
                                kind = "STATE_FARM",
                                title = "${pred.vehicleName} · State Farm Monthly Renewal",
                                detail = "Monthly cycle (${pred.insuranceCarrierCycle})",
                            )
                        )
                    }
                }
            }

            if (pred.insuranceSixMonthExpiresIso.isNotBlank()) {
                runCatching { LocalDate.parse(pred.insuranceSixMonthExpiresIso) }.getOrNull()?.let { exp ->
                    val dLeft = ChronoUnit.DAYS.between(today, exp)
                    if (dLeft in -7L..120L) {
                        markers.add(
                            FinancialCalendarMarker(
                                dateIso = exp.toString(),
                                daysFromToday = dLeft,
                                kind = "STATE_FARM",
                                title = "${pred.vehicleName} · State Farm 6-Month Policy Expires",
                                detail = "Effective ${pred.insuranceEffectiveIso} → Expires ${pred.insuranceSixMonthExpiresIso}",
                            )
                        )
                    }
                }
            }

            if (pred.regExpiresIso.isNotBlank()) {
                runCatching { LocalDate.parse(pred.regExpiresIso) }.getOrNull()?.let { regExp ->
                    val dLeft = ChronoUnit.DAYS.between(today, regExp)
                    if (dLeft in -14L..365L) {
                        markers.add(
                            FinancialCalendarMarker(
                                dateIso = regExp.toString(),
                                daysFromToday = dLeft,
                                kind = "PA_REGISTRATION",
                                title = "${pred.vehicleName} · PA Vehicle Registration Expires",
                                detail = pred.registrationWindowLabel,
                            )
                        )
                    }
                }
            }

            runCatching { YearMonth.parse(pred.inspectionDueYm).atEndOfMonth() }.getOrNull()?.let { inspEnd ->
                val dLeft = ChronoUnit.DAYS.between(today, inspEnd)
                if (dLeft in -14L..365L) {
                    markers.add(
                        FinancialCalendarMarker(
                            dateIso = inspEnd.toString(),
                            daysFromToday = dLeft,
                            kind = "PA_INSPECTION",
                            title = "${pred.vehicleName} · PA Safety & Emissions Due (${pred.inspectionDueYm})",
                            detail = pred.inspectionStatusBadge,
                        )
                    )
                }
            }
        }

        return markers.sortedWith(compareBy<FinancialCalendarMarker> { it.dateIso }.thenBy { it.kind })
    }
}
