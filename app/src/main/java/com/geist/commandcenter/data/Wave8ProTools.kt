package com.geist.commandcenter.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

// ============================================================================
// WAVE 8 (v3.3.0 — PRO CLINIC & SCOUTING EDITION)
// 1. Multi-Stop "Split / Float Day" 3-Leg Triangle Route Calculator
// 2. "Forgot to Clock Out" 9.5-Hour Smart Guardrail & 1-Tap Backdate Fix
// 3. Paystub & Expense Check Reconciler ("Expected vs. Deposited" @ $21.96/hr + $0.76/mi)
// 4. Today View "Clinic Provider & Rooming Quick-Card" Resolver
// 5. "Partial Blue Cards Waiting on Scouts" Follow-Up Queue (YPT Two-Deep Ready)
// 6. Scouting America Volunteer Tax-Deduction Mileage Ledger ($0.14/mi IRS Charitable)
// ============================================================================

// ============================================================================
// 1. MULTI-STOP "SPLIT / FLOAT DAY" 3-LEG TRIANGLE ROUTE CALCULATOR
//    (Birdsboro 19508 -> Office A -> Office B -> Birdsboro 19508)
// ============================================================================

data class SplitFloatRouteEvaluation(
    val clinicA: ClinicEntity,
    val clinicB: ClinicEntity,
    val leg1HomeToAMiles: Double,
    val leg2AToBMiles: Double,
    val leg3BToHomeMiles: Double,
    val totalCarMiles: Double,
    val estMiddayTransferMinutes: Int,
    val isReimbursable: Boolean,
    val deductionMiles: Double,
    val reimbursableMiles: Double,
    val payoutUsd: Double,
    val singleOfficeAPayoutUsd: Double,
    val extraCarMilesVsSingleA: Double,
)

object SplitFloatDayCalculator {

    // Standard PA road-network winding multiplier from straight-line Haversine distance
    private const val PA_ROAD_WINDING_FACTOR = 1.28
    const val SPLIT_ELIGIBLE_TAG = "[SPLIT_ELIGIBLE]"

    fun computeInterClinicRoadMiles(clinicA: ClinicEntity, clinicB: ClinicEntity): Double {
        if (clinicA.id == clinicB.id) return 0.0
        val coordA = ClinicGeoRadar.coordForClinic(clinicA.id)
        val coordB = ClinicGeoRadar.coordForClinic(clinicB.id)
        val straightMiles = ClinicGeoRadar.milesBetween(coordA.lat, coordA.lon, coordB.lat, coordB.lon)
        return round1((straightMiles * PA_ROAD_WINDING_FACTOR).coerceAtLeast(1.5))
    }

    fun evaluate(
        clinicA: ClinicEntity,
        clinicB: ClinicEntity,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        ratePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
        customLeg2Miles: Double? = null,
    ): SplitFloatRouteEvaluation {
        val leg1 = round1(clinicA.oneWayMiles.coerceAtLeast(0.0))
        val leg2 = customLeg2Miles?.takeIf { it >= 0.0 }?.let { round1(it) }
            ?: computeInterClinicRoadMiles(clinicA, clinicB)
        val leg3 = round1(clinicB.oneWayMiles.coerceAtLeast(0.0))
        val totalCar = round1(leg1 + leg2 + leg3)

        // Reimbursement policy: local $0.00 only when BOTH Stop 1 AND Stop 2 are inside the 5 local offices.
        // If either Stop 1 or Stop 2 is outside the 5 local offices, apply single daily -6.9 mi deduction @ $0.76/mi.
        val eligible = CommuteMath.isClinicReimbursable(clinicA.id) || CommuteMath.isClinicReimbursable(clinicB.id)
        val reimbMi = if (eligible) round1((totalCar - deductionMiles).coerceAtLeast(0.0)) else 0.0
        val payout = if (eligible) round2(reimbMi * ratePerMile) else 0.0

        val singleARt = CommuteMath.roundTripMiles(clinicA.oneWayMiles)
        val singleAPayout = CommuteMath.reimbursementDollars(singleARt, deductionMiles, ratePerMile, clinicA.id)
        val transferMins = if (leg2 <= 0.0) 0 else Math.round(leg2 * 1.45 + 4.0).toInt().coerceAtLeast(5)

        return SplitFloatRouteEvaluation(
            clinicA = clinicA,
            clinicB = clinicB,
            leg1HomeToAMiles = leg1,
            leg2AToBMiles = leg2,
            leg3BToHomeMiles = leg3,
            totalCarMiles = totalCar,
            estMiddayTransferMinutes = transferMins,
            isReimbursable = eligible,
            deductionMiles = if (eligible) deductionMiles else 0.0,
            reimbursableMiles = reimbMi,
            payoutUsd = payout,
            singleOfficeAPayoutUsd = singleAPayout,
            extraCarMilesVsSingleA = round1(totalCar - singleARt),
        )
    }

    fun buildShiftNotes(eval: SplitFloatRouteEvaluation, extraNote: String = ""): String {
        val base = "Split/Float: ${eval.clinicA.name} → ${eval.clinicB.name} " +
            "(${eval.leg1HomeToAMiles} + ${eval.leg2AToBMiles} + ${eval.leg3BToHomeMiles} = ${eval.totalCarMiles} mi)"
        val tagPart = if (eval.isReimbursable && !CommuteMath.isClinicReimbursable(eval.clinicA.id)) {
            " $SPLIT_ELIGIBLE_TAG"
        } else {
            ""
        }
        val cleanExtra = extraNote.trim()
        return if (cleanExtra.isNotEmpty()) "$base · $cleanExtra$tagPart" else "$base$tagPart"
    }

    fun buildMultiStopGoogleMapsUrl(clinicA: ClinicEntity, clinicB: ClinicEntity): String {
        val home = "Birdsboro, PA 19508"
        val stopA = clinicA.address.ifBlank { "Dermatology Partners ${clinicA.name}, ${clinicA.state}" }
        val stopB = clinicB.address.ifBlank { "Dermatology Partners ${clinicB.name}, ${clinicB.state}" }
        return "https://www.google.com/maps/dir/?api=1" +
            "&origin=${java.net.URLEncoder.encode(home, "UTF-8")}" +
            "&waypoints=${java.net.URLEncoder.encode(stopA, "UTF-8")}%7C${java.net.URLEncoder.encode(stopB, "UTF-8")}" +
            "&destination=${java.net.URLEncoder.encode(home, "UTF-8")}"
    }

    private fun round1(v: Double): Double = Math.round(v * 10.0) / 10.0
    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 2. "FORGOT TO CLOCK OUT" 9.5-HOUR SMART GUARDRAIL & 1-TAP BACKDATE FIX
// ============================================================================

data class ForgotClockOutAlert(
    val entry: TimeEntryEntity,
    val elapsedWallHours: Double,
    val elapsedNetHours: Double,
    val suggestedEndTime24: String,
    val suggestedBreakMinutes: Int,
    val correctedNetHours: Double,
    val hasMatchingScheduledShift: Boolean,
)

object ForgotClockOutGuardrailEngine {

    const val THRESHOLD_HOURS = 9.5
    const val THRESHOLD_SECONDS = 34_200L // 9.5 * 3600

    fun evaluate(
        activeEntry: TimeEntryEntity?,
        shifts: List<ShiftEntity>,
        snoozedEntryId: String?,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ForgotClockOutAlert? {
        if (activeEntry == null || !activeEntry.isActive) return null
        if (activeEntry.id == snoozedEntryId) return null
        if (activeEntry.clockInEpochMs <= 0L) return null

        val wallSeconds = ((nowEpochMs - activeEntry.clockInEpochMs) / 1000L).coerceAtLeast(0L)
        val netSeconds = TimeClockMath.netWorkedSeconds(activeEntry, nowEpochMs)
        if (wallSeconds < THRESHOLD_SECONDS && netSeconds < THRESHOLD_SECONDS) return null

        val matchingShift = shifts.firstOrNull {
            it.dateIso == activeEntry.dateIso && it.clinicId == activeEntry.clinicId
        } ?: shifts.firstOrNull { it.dateIso == activeEntry.dateIso }

        val suggestedEnd = matchingShift?.endTime?.takeIf { it.length >= 4 } ?: "16:30"
        val suggestedBreak = if (activeEntry.breakMinutes > 0) activeEntry.breakMinutes else 30

        val inEpoch = TimeClockMath.parseDateAndHhMmToEpochMs(activeEntry.dateIso, activeEntry.clockInTime.ifBlank { "08:00" })
        var outEpoch = TimeClockMath.parseDateAndHhMmToEpochMs(activeEntry.dateIso, suggestedEnd)
        if (outEpoch <= inEpoch) outEpoch += 24L * 3600_000L
        val correctedSec = (((outEpoch - inEpoch) / 1000L) - (suggestedBreak * 60L)).coerceAtLeast(0L)

        return ForgotClockOutAlert(
            entry = activeEntry,
            elapsedWallHours = TimeClockMath.decimalHours(wallSeconds),
            elapsedNetHours = TimeClockMath.decimalHours(netSeconds),
            suggestedEndTime24 = suggestedEnd,
            suggestedBreakMinutes = suggestedBreak,
            correctedNetHours = TimeClockMath.decimalHours(correctedSec),
            hasMatchingScheduledShift = matchingShift != null,
        )
    }
}

// ============================================================================
// 3. PAYSTUB & EXPENSE CHECK RECONCILER ("EXPECTED VS. DEPOSITED")
// ============================================================================

data class PaystubDepositRecord(
    val periodKey: String,
    val wagesDepositedUsd: Double,
    val mileageDepositedUsd: Double,
    val wagesEntered: Boolean,
    val mileageEntered: Boolean,
    val note: String = "",
)

data class PaystubReconcileResult(
    val period: BiweeklyPayAuditSummary,
    val deposit: PaystubDepositRecord?,
    val wageVarianceUsd: Double, // deposited - expected (negative = underpaid / tax withholding)
    val mileageVarianceUsd: Double, // deposited - expected (negative = missing shift claim!)
    val mileageStatus: String, // NOT_ENTERED | MATCHED | UNDERPAID | OVER
    val wageStatus: String, // NOT_ENTERED | MATCHED | WITHHELD_OR_UNDER | OVER
)

object PaystubReconcilerEngine {

    fun parseDeposits(rawJson: String?): Map<String, PaystubDepositRecord> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(rawJson)
            val out = LinkedHashMap<String, PaystubDepositRecord>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val pk = keys.next()
                val o = root.optJSONObject(pk) ?: continue
                out[pk] = PaystubDepositRecord(
                    periodKey = pk,
                    wagesDepositedUsd = o.optDouble("wagesDepositedUsd", 0.0).coerceAtLeast(0.0),
                    mileageDepositedUsd = o.optDouble("mileageDepositedUsd", 0.0).coerceAtLeast(0.0),
                    wagesEntered = o.optBoolean("wagesEntered", false),
                    mileageEntered = o.optBoolean("mileageEntered", false),
                    note = o.optString("note", ""),
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveDeposit(
        rawJson: String?,
        periodKey: String,
        wagesDepositedUsd: Double?,
        mileageDepositedUsd: Double?,
        note: String = "",
    ): String {
        val root = runCatching {
            if (rawJson.isNullOrBlank()) JSONObject() else JSONObject(rawJson)
        }.getOrDefault(JSONObject())

        if (wagesDepositedUsd == null && mileageDepositedUsd == null && note.isBlank()) {
            root.remove(periodKey)
            return root.toString()
        }

        root.put(
            periodKey,
            JSONObject()
                .put("wagesDepositedUsd", round2((wagesDepositedUsd ?: 0.0).coerceAtLeast(0.0)))
                .put("mileageDepositedUsd", round2((mileageDepositedUsd ?: 0.0).coerceAtLeast(0.0)))
                .put("wagesEntered", wagesDepositedUsd != null)
                .put("mileageEntered", mileageDepositedUsd != null)
                .put("note", note.trim())
        )
        return root.toString()
    }

    fun reconcile(
        period: BiweeklyPayAuditSummary,
        depositsMap: Map<String, PaystubDepositRecord>,
    ): PaystubReconcileResult {
        val dep = depositsMap[period.periodKey]
        val wageVar = if (dep?.wagesEntered == true) {
            round2(dep.wagesDepositedUsd - period.expectedGrossWagesUsd)
        } else 0.0
        val mileageVar = if (dep?.mileageEntered == true) {
            round2(dep.mileageDepositedUsd - period.expectedMileagePayoutUsd)
        } else 0.0

        val mileageStatus = when {
            dep == null || !dep.mileageEntered -> "NOT_ENTERED"
            kotlin.math.abs(mileageVar) <= 0.50 -> "MATCHED"
            mileageVar < -0.50 -> "UNDERPAID"
            else -> "OVER"
        }
        val wageStatus = when {
            dep == null || !dep.wagesEntered -> "NOT_ENTERED"
            kotlin.math.abs(wageVar) <= 1.00 -> "MATCHED"
            wageVar < -1.00 -> "WITHHELD_OR_UNDER"
            else -> "OVER"
        }

        return PaystubReconcileResult(
            period = period,
            deposit = dep,
            wageVarianceUsd = wageVar,
            mileageVarianceUsd = mileageVar,
            mileageStatus = mileageStatus,
            wageStatus = wageStatus,
        )
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 4. TODAY VIEW "CLINIC PROVIDER & ROOMING QUICK-CARD" RESOLVER
// ============================================================================

data class TodayClinicFocus(
    val clinic: ClinicEntity,
    val shift: ShiftEntity?,
    val playbook: ClinicPlaybookEntity?,
    val contextBadge: String, // "ACTIVE SHIFT NOW" | "TODAY'S CLINIC" | "TOMORROW'S CLINIC PREP"
    val isReimbursable: Boolean,
    val estimatedPayoutUsd: Double,
)

object TodayClinicQuickCardResolver {

    fun resolve(
        clinics: List<ClinicEntity>,
        shifts: List<ShiftEntity>,
        timeEntries: List<TimeEntryEntity>,
        playbooks: List<ClinicPlaybookEntity>,
        settings: Map<String, String>,
        today: LocalDate = LocalDate.now(),
    ): TodayClinicFocus? {
        if (clinics.isEmpty()) return null
        val clinicMap = clinics.associateBy { it.id }
        val pbMap = playbooks.associateBy { it.clinicId }
        val todayIso = today.toString()
        val tomorrowIso = today.plusDays(1).toString()

        val activePunch = timeEntries.firstOrNull { it.isActive && it.clinicId != "admin" }
        val todayShift = shifts.firstOrNull { it.dateIso == todayIso }
        val tomorrowShift = shifts.firstOrNull { it.dateIso == tomorrowIso }

        val (targetClinic, targetShift, badge) = when {
            activePunch != null && clinicMap[activePunch.clinicId] != null -> {
                Triple(clinicMap.getValue(activePunch.clinicId), todayShift, "● ON SHIFT NOW")
            }
            todayShift != null && clinicMap[todayShift.clinicId] != null -> {
                Triple(clinicMap.getValue(todayShift.clinicId), todayShift, "TODAY'S CLINIC")
            }
            tomorrowShift != null && clinicMap[tomorrowShift.clinicId] != null -> {
                Triple(clinicMap.getValue(tomorrowShift.clinicId), tomorrowShift, "TOMORROW'S PREP")
            }
            else -> return null
        }

        val deduct = settings["reimbDeductionMiles"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_DEDUCTION_MILES
        val rate = settings["reimbRatePerMile"]?.toDoubleOrNull() ?: CommuteMath.DEFAULT_RATE_PER_MILE
        val rt = targetShift?.roundTripMiles ?: CommuteMath.roundTripMiles(targetClinic.oneWayMiles)
        val splitEligible = targetShift?.notes?.contains(SplitFloatDayCalculator.SPLIT_ELIGIBLE_TAG) == true
        val eligible = CommuteMath.isClinicReimbursable(targetClinic.id) || splitEligible
        val estUsd = if (eligible) {
            CommuteMath.reimbursementDollars(rt, deduct, rate, if (splitEligible) null else targetClinic.id)
        } else 0.0

        return TodayClinicFocus(
            clinic = targetClinic,
            shift = targetShift,
            playbook = pbMap[targetClinic.id],
            contextBadge = badge,
            isReimbursable = eligible,
            estimatedPayoutUsd = estUsd,
        )
    }
}

// ============================================================================
// 5. "PARTIAL BLUE CARDS WAITING ON SCOUTS" FOLLOW-UP QUEUE (YPT TWO-DEEP)
// ============================================================================

data class BlueCardFollowUpItem(
    val progress: ScoutProgressEntity,
    val badge: MeritBadgeEntity,
    val daysSinceTouch: Int,
    val completedReqCount: Int,
    val totalReqCount: Int,
    val habitWeeksDone: Int,
    val habitWeeksTotal: Int,
    val yptContact: YptTwoDeepContact,
    val isAging30Days: Boolean,
    val nextSessionDateIso: String?,
)

object BlueCardFollowUpQueueEngine {

    fun buildQueue(
        scoutProgress: List<ScoutProgressEntity>,
        meritBadges: List<MeritBadgeEntity>,
        mbSessions: List<MbSessionEntity>,
        settings: Map<String, String>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<BlueCardFollowUpItem> {
        if (scoutProgress.isEmpty()) return emptyList()
        val badgeMap = meritBadges.associateBy { it.id }
        val signoffsAll = MeritBadgeRequirementCatalog.parseAllSignoffs(settings["mbReqSignoffsJson"])
        val contactsAll = YptTwoDeepContactGuard.parseContacts(settings["yptTwoDeepJson"])
        val habitRaw = settings["mbHabitWeeksJson"]
        val todayIso = today.toString()

        return scoutProgress
            .filter { sp ->
                !sp.status.equals("Completed", ignoreCase = true) &&
                    !sp.status.equals("Signed", ignoreCase = true)
            }
            .mapNotNull { sp ->
                val badge = badgeMap[sp.badgeId] ?: return@mapNotNull null
                val totalReqs = MeritBadgeRequirementCatalog.requirementsFor(badge.id).size
                val datedMap = signoffsAll[sp.id].orEmpty()
                val doneReqs = if (datedMap.isNotEmpty()) datedMap.size else sp.doneList().size
                val habitTotal = MeritBadgeRequirementCatalog.habitWeeksCount(badge.id)
                val habitDone = if (habitTotal > 0) {
                    MeritBadgeRequirementCatalog.parseHabitWeeks(habitRaw, sp.id).size
                } else 0

                val lastTouchDate = if (sp.updatedAt > 0L) {
                    runCatching { Instant.ofEpochMilli(sp.updatedAt).atZone(zoneId).toLocalDate() }
                        .getOrDefault(today)
                } else today
                val daysSince = ChronoUnit.DAYS.between(lastTouchDate, today).toInt().coerceAtLeast(0)

                val nextSess = mbSessions
                    .filter {
                        it.dateIso >= todayIso &&
                            (it.badgeId == sp.badgeId && it.scoutName.equals(sp.scoutName, ignoreCase = true))
                    }
                    .minByOrNull { it.dateIso }

                BlueCardFollowUpItem(
                    progress = sp,
                    badge = badge,
                    daysSinceTouch = daysSince,
                    completedReqCount = doneReqs.coerceAtMost(totalReqs),
                    totalReqCount = totalReqs,
                    habitWeeksDone = habitDone,
                    habitWeeksTotal = habitTotal,
                    yptContact = contactsAll[sp.id] ?: YptTwoDeepContact(),
                    isAging30Days = daysSince >= 21,
                    nextSessionDateIso = nextSess?.dateIso,
                )
            }
            .sortedWith(
                compareByDescending<BlueCardFollowUpItem> { it.daysSinceTouch }
                    .thenBy { it.progress.scoutName }
            )
    }
}

// ============================================================================
// 6. SCOUTING AMERICA VOLUNTEER TAX-DEDUCTION MILEAGE LEDGER ($0.14/MI IRS)
// ============================================================================

data class ScoutingTaxPreset(
    val id: String,
    val label: String,
    val category: String, // Roundtable | Commissioner | Campout | Merit Badge | Council
    val destination: String,
    val defaultRoundTripMiles: Double,
)

data class ScoutingTaxTrip(
    val id: String,
    val dateIso: String,
    val purpose: String,
    val category: String,
    val destination: String,
    val roundTripMiles: Double,
    val vehicleId: String,
    val odometerApplied: Boolean,
    val notes: String = "",
)

data class ScoutingTaxYtdSummary(
    val year: Int,
    val irsRatePerMile: Double,
    val tripCount: Int,
    val totalVolunteerMiles: Double,
    val totalCharitableDeductionUsd: Double,
    val milesByCategory: Map<String, Double>,
)

object ScoutingVolunteerTaxMileageEngine {

    // Statutory IRS charitable volunteer mileage rate (26 U.S.C. § 170(i))
    const val DEFAULT_IRS_CHARITABLE_RATE = 0.14

    val PRESETS: List<ScoutingTaxPreset> = listOf(
        ScoutingTaxPreset(
            id = "rt-frontier",
            label = "Frontier District Roundtable",
            category = "Roundtable",
            destination = "Frontier District Roundtable (from Birdsboro 19508)",
            defaultRoundTripMiles = 18.0,
        ),
        ScoutingTaxPreset(
            id = "uc-visit",
            label = "Unit Commissioner Visit",
            category = "Commissioner",
            destination = "Frontier District Unit Meeting Visit",
            defaultRoundTripMiles = 14.0,
        ),
        ScoutingTaxPreset(
            id = "hmc-center",
            label = "Hawk Mtn Council Service Center",
            category = "Council",
            destination = "5027 Pottsville Pike, Reading, PA 19605",
            defaultRoundTripMiles = 26.0,
        ),
        ScoutingTaxPreset(
            id = "hmsr-camp",
            label = "Hawk Mountain Scout Reservation",
            category = "Campout",
            destination = "402 Blue Mountain Rd, Schuylkill Haven, PA 17972",
            defaultRoundTripMiles = 74.0,
        ),
        ScoutingTaxPreset(
            id = "mb-inperson",
            label = "In-Person Merit Badge Session",
            category = "Merit Badge",
            destination = "Frontier District Merit Badge Counseling",
            defaultRoundTripMiles = 12.0,
        ),
    )

    fun parseTrips(rawJson: String?): List<ScoutingTaxTrip> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ScoutingTaxTrip(
                            id = o.optString("id", "st-$i"),
                            dateIso = o.optString("dateIso", LocalDate.now().toString()),
                            purpose = o.optString("purpose", "Scouting Volunteer Service"),
                            category = o.optString("category", "Commissioner"),
                            destination = o.optString("destination", ""),
                            roundTripMiles = o.optDouble("roundTripMiles", 0.0).coerceAtLeast(0.0),
                            vehicleId = o.optString("vehicleId", "kia-2023"),
                            odometerApplied = o.optBoolean("odometerApplied", false),
                            notes = o.optString("notes", ""),
                        )
                    )
                }
            }.sortedByDescending { it.dateIso }
        }.getOrDefault(emptyList())
    }

    fun encodeTrips(trips: List<ScoutingTaxTrip>): String {
        val arr = JSONArray()
        trips.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("dateIso", t.dateIso)
                    .put("purpose", t.purpose.trim())
                    .put("category", t.category.trim())
                    .put("destination", t.destination.trim())
                    .put("roundTripMiles", round1(t.roundTripMiles))
                    .put("vehicleId", t.vehicleId)
                    .put("odometerApplied", t.odometerApplied)
                    .put("notes", t.notes.trim())
            )
        }
        return arr.toString()
    }

    fun summarizeYear(
        trips: List<ScoutingTaxTrip>,
        year: Int = LocalDate.now().year,
        irsRatePerMile: Double = DEFAULT_IRS_CHARITABLE_RATE,
    ): ScoutingTaxYtdSummary {
        val prefix = "$year-"
        val matching = trips.filter { it.dateIso.startsWith(prefix) }
        val totalMi = round1(matching.sumOf { it.roundTripMiles })
        val deduction = round2(totalMi * irsRatePerMile.coerceAtLeast(0.0))
        val byCat = LinkedHashMap<String, Double>()
        matching.groupBy { it.category.ifBlank { "Scouting" } }.forEach { (cat, list) ->
            byCat[cat] = round1(list.sumOf { it.roundTripMiles })
        }
        return ScoutingTaxYtdSummary(
            year = year,
            irsRatePerMile = irsRatePerMile,
            tripCount = matching.size,
            totalVolunteerMiles = totalMi,
            totalCharitableDeductionUsd = deduction,
            milesByCategory = byCat,
        )
    }

    fun buildTaxCsv(
        trips: List<ScoutingTaxTrip>,
        year: Int = LocalDate.now().year,
        irsRatePerMile: Double = DEFAULT_IRS_CHARITABLE_RATE,
    ): String {
        val prefix = "$year-"
        val matching = trips.filter { it.dateIso.startsWith(prefix) }.sortedBy { it.dateIso }
        val sb = StringBuilder()
        sb.appendLine("Date,Organization,Category,Volunteer Purpose,Origin,Destination,Round-Trip Miles,IRS Charitable Rate,Deduction USD,Vehicle,Notes")
        matching.forEach { t ->
            val usd = round2(t.roundTripMiles * irsRatePerMile)
            sb.appendLine(
                listOf(
                    t.dateIso,
                    csvEscape("Scouting America — Hawk Mountain Council #528"),
                    csvEscape(t.category),
                    csvEscape(t.purpose),
                    csvEscape("Birdsboro, PA 19508"),
                    csvEscape(t.destination),
                    String.format(Locale.US, "%.1f", t.roundTripMiles),
                    String.format(Locale.US, "%.2f", irsRatePerMile),
                    String.format(Locale.US, "%.2f", usd),
                    t.vehicleId,
                    csvEscape(t.notes),
                ).joinToString(",")
            )
        }
        val summary = summarizeYear(trips, year, irsRatePerMile)
        sb.appendLine(
            "TOTAL $year,Scouting America — Hawk Mountain Council #528,All Volunteer Service,${summary.tripCount} trips,,," +
                "${String.format(Locale.US, "%.1f", summary.totalVolunteerMiles)}," +
                "${String.format(Locale.US, "%.2f", irsRatePerMile)}," +
                "${String.format(Locale.US, "%.2f", summary.totalCharitableDeductionUsd)},,"
        )
        return sb.toString()
    }

    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\"", "\"\"")
        return if (clean.contains(",") || clean.contains("\"") || clean.contains("\n")) "\"$clean\"" else clean
    }

    private fun round1(v: Double): Double = Math.round(v * 10.0) / 10.0
    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}
