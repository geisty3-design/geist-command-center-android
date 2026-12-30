package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// ============================================================================
// GEIST COMMAND CENTER — WAVE 6 (v5.8.0): CCMA CREDENTIAL & CEU VAULT,
// ZERO-PHI EXAM ROOM PAR & COURIER HANDOFF, SCOUTER TRAINING & WOOD BADGE KNOTS,
// BIRDSBORO + MOM (DONNA) HOME MAINTENANCE, KIDS' SEASON STATS & CORRIDOR STOPS
// Pure-Kotlin Offline Engines (Zero org.json dependency for 100% JVM JUnit +
// 1:1 Web PWA & Alyssa iPhone 15 Plus JSON compatibility):
//   1. [Work -> Pay & Planners]  CcmaCredentialAndCeuVaultEngine
//   2. [Work -> Clock & Shifts]  DermRoomConsumablesAndSpecimenParEngine (Zero-PHI)
//   3. [Scouting -> Frontier/MB] AdultScouterTrainingAndKnotVaultEngine
//   4. [Family -> Home & Mom]    HomeAndDonnaMaintenanceVaultEngine
//   5. [Family -> Sports]        YouthSeasonHighlightAndStatsEngine
//   6. [Driving -> GPS & Stops]  BerksCorridorFuelAndPitStopEngine
// ============================================================================

private fun roundHalf(v: Double): Double = (v * 10.0).roundToInt() / 10.0

private fun parseBoolField(rawObj: String, field: String, defaultVal: Boolean): Boolean {
    val hit = Regex("\"${Regex.escape(field)}\"\\s*:\\s*(true|false)").find(rawObj)?.groupValues?.get(1)
    return when (hit) {
        "true" -> true
        "false" -> false
        else -> defaultVal
    }
}

// ============================================================================
// 1. WORK -> PAY & PLANNERS: CCMA CREDENTIAL, BLS/CPR, CLEARANCES & CEU VAULT
// ============================================================================

data class CcmaCredentialItem(
    val id: String,
    val title: String,
    val issuingBody: String,
    val credentialNumber: String = "",
    val effectiveDateIso: String = "",
    val expiresDateIso: String = "",
    val notes: String = "",
)

data class CcmaCredentialAuditRow(
    val item: CcmaCredentialItem,
    val daysUntilExpiry: Long?,
    val statusBadge: String, // ACTIVE | RENEW_90D | EXPIRED | NO_EXPIRY
)

data class CcmaCredentialVaultState(
    val ceuEarned: Double = 4.0,
    val ceuGoal: Double = 10.0,
    val ceuCycleNotes: String = "NHA CCMA 2-Year Recertification Cycle (10.0 CEUs required)",
    val credentials: List<CcmaCredentialItem> = emptyList(),
)

object CcmaCredentialAndCeuVaultEngine {
    const val SETTINGS_KEY = "v58CcmaCredentialsJson"

    fun defaultCredentials(): List<CcmaCredentialItem> = listOf(
        CcmaCredentialItem(
            id = "nha-ccma",
            title = "NHA Certified Clinical Medical Assistant (CCMA)",
            issuingBody = "National Healthcareer Association",
            credentialNumber = "CCMA-Active",
            effectiveDateIso = "2025-06-01",
            expiresDateIso = "2027-05-31",
            notes = "2-year cycle · 10.0 continuing education credits",
        ),
        CcmaCredentialItem(
            id = "aha-bls",
            title = "AHA BLS Healthcare Provider CPR & AED",
            issuingBody = "American Heart Association",
            credentialNumber = "BLS-Provider",
            effectiveDateIso = "2025-08-15",
            expiresDateIso = "2027-08-31",
            notes = "Covers Dermatology Partners clinics + Scouting America First Aid/Lifesaving MBC",
        ),
        CcmaCredentialItem(
            id = "osha-hipaa",
            title = "OSHA Bloodborne Pathogens & HIPAA Privacy Annual",
            issuingBody = "Dermatology Partners Compliance",
            credentialNumber = "DP-Annual",
            effectiveDateIso = "2026-03-10",
            expiresDateIso = "2027-03-10",
            notes = "Annual clinical compliance module",
        ),
        CcmaCredentialItem(
            id = "pa-clearances",
            title = "PA Child Abuse, PA State Police PATCH & FBI Clearances",
            issuingBody = "Commonwealth of Pennsylvania",
            credentialNumber = "PA-Volunteer/Youth",
            effectiveDateIso = "2024-09-01",
            expiresDateIso = "2029-09-01",
            notes = "60-month PA youth clearance cycle · Hawk Mountain Council #528 & BICYFL Youth Sports",
        ),
    )

    fun parseState(rawJson: String?): CcmaCredentialVaultState {
        val defaults = defaultCredentials()
        if (rawJson.isNullOrBlank()) {
            return CcmaCredentialVaultState(credentials = defaults)
        }
        val ceuEarned = Wave10JsonCodec.getDouble(rawJson, "ceuEarned", 4.0).coerceAtLeast(0.0)
        val ceuGoal = Wave10JsonCodec.getDouble(rawJson, "ceuGoal", 10.0).coerceAtLeast(1.0)
        val ceuNotes = Wave10JsonCodec.getString(
            rawJson,
            "ceuCycleNotes",
            "NHA CCMA 2-Year Recertification Cycle (10.0 CEUs required)",
        )
        val credsIdx = rawJson.indexOf("\"credentials\"")
        val bracketIdx = if (credsIdx >= 0) rawJson.indexOf('[', credsIdx) else -1
        val credsSub = if (bracketIdx >= 0) rawJson.substring(bracketIdx) else ""
        val parsedCreds = Wave10JsonCodec.splitTopLevelObjects(credsSub).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "title")
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            CcmaCredentialItem(
                id = id,
                title = title,
                issuingBody = Wave10JsonCodec.getString(obj, "issuingBody"),
                credentialNumber = Wave10JsonCodec.getString(obj, "credentialNumber"),
                effectiveDateIso = Wave10JsonCodec.getString(obj, "effectiveDateIso"),
                expiresDateIso = Wave10JsonCodec.getString(obj, "expiresDateIso"),
                notes = Wave10JsonCodec.getString(obj, "notes"),
            )
        }
        return CcmaCredentialVaultState(
            ceuEarned = roundHalf(ceuEarned),
            ceuGoal = roundHalf(ceuGoal),
            ceuCycleNotes = ceuNotes,
            credentials = parsedCreds.ifEmpty { defaults },
        )
    }

    fun encodeState(state: CcmaCredentialVaultState): String {
        val credsJson = state.credentials.joinToString(",", "[", "]") { c ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(c.id)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(c.title)}\"," +
                "\"issuingBody\":\"${Wave10JsonCodec.esc(c.issuingBody)}\"," +
                "\"credentialNumber\":\"${Wave10JsonCodec.esc(c.credentialNumber)}\"," +
                "\"effectiveDateIso\":\"${Wave10JsonCodec.esc(c.effectiveDateIso)}\"," +
                "\"expiresDateIso\":\"${Wave10JsonCodec.esc(c.expiresDateIso)}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(c.notes)}\"" +
                "}"
        }
        return "{" +
            "\"ceuEarned\":${String.format(Locale.US, "%.1f", roundHalf(state.ceuEarned))}," +
            "\"ceuGoal\":${String.format(Locale.US, "%.1f", roundHalf(state.ceuGoal))}," +
            "\"ceuCycleNotes\":\"${Wave10JsonCodec.esc(state.ceuCycleNotes)}\"," +
            "\"credentials\":$credsJson" +
            "}"
    }

    fun adjustCeuCredits(
        state: CcmaCredentialVaultState,
        delta: Double,
        exactOverride: Double? = null,
    ): CcmaCredentialVaultState {
        val next = exactOverride ?: (state.ceuEarned + delta)
        return state.copy(ceuEarned = roundHalf(next.coerceIn(0.0, 100.0)))
    }

    fun upsertCredential(
        state: CcmaCredentialVaultState,
        updated: CcmaCredentialItem,
    ): CcmaCredentialVaultState {
        val exists = state.credentials.any { it.id == updated.id }
        val nextList = if (exists) {
            state.credentials.map { if (it.id == updated.id) updated else it }
        } else {
            state.credentials + updated
        }
        return state.copy(credentials = nextList)
    }

    fun auditCredentials(
        state: CcmaCredentialVaultState,
        todayIso: String = LocalDate.now().toString(),
    ): List<CcmaCredentialAuditRow> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        return state.credentials.map { c ->
            val exp = runCatching { LocalDate.parse(c.expiresDateIso) }.getOrNull()
            if (exp == null) {
                CcmaCredentialAuditRow(c, null, "NO_EXPIRY")
            } else {
                val days = ChronoUnit.DAYS.between(today, exp)
                val badge = when {
                    days < 0 -> "EXPIRED"
                    days <= 90 -> "RENEW_90D"
                    else -> "ACTIVE"
                }
                CcmaCredentialAuditRow(c, days, badge)
            }
        }
    }

    fun buildVerificationPacket(
        state: CcmaCredentialVaultState,
        todayIso: String = LocalDate.now().toString(),
    ): String {
        val rows = auditCredentials(state, todayIso)
        return buildString {
            appendLine("Chad Geist, CCMA — Clinical & Volunteer Credential Summary ($todayIso)")
            appendLine("CEU Progress: ${state.ceuEarned} / ${state.ceuGoal} CEUs (${state.ceuCycleNotes})")
            rows.forEach { r ->
                val expLabel = if (r.item.expiresDateIso.isNotBlank()) "Exp ${r.item.expiresDateIso}" else "Active"
                appendLine("• ${r.item.title} (${r.item.issuingBody}) — $expLabel [${r.statusBadge}]")
            }
        }.trim()
    }
}

// ============================================================================
// 2. WORK -> CLOCK & SHIFTS: ZERO-PHI EXAM ROOM PAR & PATH COURIER HANDOFF
// ============================================================================

data class ClinicRoomParState(
    val clinicId: String,
    val checkedParIdsPipe: String = "",
    val specimenBagCount: Int = 0,
    val jarsMatchRequisitions: Boolean = false,
    val courierLockboxLatched: Boolean = false,
    val instrumentsDispatched: Boolean = false,
    val roomNotes: String = "",
) {
    fun checkedSet(): Set<String> =
        checkedParIdsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

object DermRoomConsumablesAndSpecimenParEngine {
    const val SETTINGS_KEY = "v58ClinicRoomRestockJson"

    val MORNING_PAR_ITEMS: List<Pair<String, String>> = listOf(
        "formalin_jars" to "10% Formalin Biopsy Jars & Fresh Hazard Labels",
        "michels_dif" to "Michel's Transport Medium Tubes (DIF) Checked",
        "punch_blades" to "3mm / 4mm / 6mm Punch & DermaBlade / #15 Blades",
        "lido_epi" to "1% & 2% Lidocaine (Plain + w/ Epi) & 30G Needles",
        "ln2_cryo" to "LN2 Cryo Flasks Topped Off & Tips Staged",
        "hemostasis" to "Aluminum Chloride / Monsel's, Cautery Tips & Gauze",
        "sutures" to "4-0 / 5-0 Ethilon, Prolene & Absorbable Suture Packs",
        "wound_care" to "Petrolatum Packets, Telfa, Spot Bandages & Gloves",
    )

    fun parseAll(rawJson: String?): Map<String, ClinicRoomParState> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, ClinicRoomParState>()
        Wave10JsonCodec.splitTopLevelObjects(rawJson).forEach { obj ->
            val cid = Wave10JsonCodec.getString(obj, "clinicId")
            if (cid.isNotBlank()) {
                out[cid] = ClinicRoomParState(
                    clinicId = cid,
                    checkedParIdsPipe = Wave10JsonCodec.getString(obj, "checkedParIdsPipe"),
                    specimenBagCount = Wave10JsonCodec.getInt(obj, "specimenBagCount", 0).coerceAtLeast(0),
                    jarsMatchRequisitions = parseBoolField(obj, "jarsMatchRequisitions", false),
                    courierLockboxLatched = parseBoolField(obj, "courierLockboxLatched", false),
                    instrumentsDispatched = parseBoolField(obj, "instrumentsDispatched", false),
                    roomNotes = Wave10JsonCodec.getString(obj, "roomNotes"),
                )
            }
        }
        return out
    }

    fun encodeAll(map: Map<String, ClinicRoomParState>): String {
        return map.values.joinToString(",", "[", "]") { s ->
            "{" +
                "\"clinicId\":\"${Wave10JsonCodec.esc(s.clinicId)}\"," +
                "\"checkedParIdsPipe\":\"${Wave10JsonCodec.esc(s.checkedParIdsPipe)}\"," +
                "\"specimenBagCount\":${s.specimenBagCount.coerceAtLeast(0)}," +
                "\"jarsMatchRequisitions\":${s.jarsMatchRequisitions}," +
                "\"courierLockboxLatched\":${s.courierLockboxLatched}," +
                "\"instrumentsDispatched\":${s.instrumentsDispatched}," +
                "\"roomNotes\":\"${Wave10JsonCodec.esc(s.roomNotes)}\"" +
                "}"
        }
    }

    fun forClinic(map: Map<String, ClinicRoomParState>, clinicId: String): ClinicRoomParState =
        map[clinicId] ?: ClinicRoomParState(clinicId = clinicId)

    fun toggleMorningParItem(state: ClinicRoomParState, itemId: String): ClinicRoomParState {
        val next = state.checkedSet().toMutableSet()
        if (itemId in next) next.remove(itemId) else next.add(itemId)
        return state.copy(checkedParIdsPipe = next.joinToString("||"))
    }

    fun markAllMorningParOrReset(state: ClinicRoomParState, checkAll: Boolean): ClinicRoomParState {
        return if (checkAll) {
            state.copy(checkedParIdsPipe = MORNING_PAR_ITEMS.joinToString("||") { it.first })
        } else {
            ClinicRoomParState(clinicId = state.clinicId, roomNotes = state.roomNotes)
        }
    }

    fun adjustSpecimenBags(
        state: ClinicRoomParState,
        delta: Int,
        exactOverride: Int? = null,
    ): ClinicRoomParState {
        val next = exactOverride ?: (state.specimenBagCount + delta)
        return state.copy(specimenBagCount = next.coerceIn(0, 500))
    }

    fun isCourierCloseoutComplete(state: ClinicRoomParState): Boolean =
        state.jarsMatchRequisitions && state.courierLockboxLatched && state.instrumentsDispatched
}

// ============================================================================
// 3. SCOUTING -> FRONTIER & 18 BADGES: ADULT SCOUTER TRAINING & KNOT VAULT
// ============================================================================

data class ScouterTrainingVaultState(
    val bsaMemberId: String = "Hawk Mtn #528 · Frontier",
    val yptCompletedIso: String = "2025-09-15",
    val yptExpiresIso: String = "2027-09-15",
    val completedCourseCodesPipe: String = "Y01||D20||D76",
    val woodBadgePatrol: String = "Eagle Patrol",
    val woodBadgeCourseId: String = "Hawk Mountain Council #528",
    val woodBadgeTicketDonePipe: String = "ticket-1||ticket-2",
    val woodBadgeGoal1: String = "1. Serve Frontier District units with consistent monthly Commissioner visits",
    val woodBadgeGoal2: String = "2. Counsel 18 Merit Badges on protected Mon/Tue/Sat schedule with YPT Two-Deep",
    val woodBadgeGoal3: String = "3. Support Frontier District Wednesday Roundtable & new unit Key-3 onboarding",
    val woodBadgeGoal4: String = "4. Mentor youth trail-to-Eagle & Kittatinny Lodge #5 OA outdoor participation",
    val woodBadgeGoal5: String = "5. Build zero-double-entry Scoutbook Plus / IA 2.0 counselor & unit reporting",
    val commissionerTenureMonths: Int = 18,
    val roundtablesAttended: Int = 14,
    val earnedKnotsPipe: String = "scouters-training",
) {
    fun completedCourses(): Set<String> =
        completedCourseCodesPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()

    fun ticketDoneSet(): Set<String> =
        woodBadgeTicketDonePipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()

    fun earnedKnots(): Set<String> =
        earnedKnotsPipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

data class ScouterTrainingAudit(
    val yptDaysRemaining: Long,
    val yptStatusBadge: String, // CURRENT | RENEW_60D | EXPIRED
    val ticketDoneCount: Int,
    val commissionerKeyProgressPct: Int, // 36 months tenure target for Commissioner's Key
    val arrowheadReady: Boolean,
)

object AdultScouterTrainingAndKnotVaultEngine {
    const val SETTINGS_KEY = "v58ScouterTrainingVaultJson"

    val TRAINING_MODULES: List<Pair<String, String>> = listOf(
        "Y01" to "Youth Protection Training (Y01 · 2-Yr Mandatory)",
        "D20" to "Unit Commissioner Basic Training (D20)",
        "D76" to "Merit Badge Counselor Position-Specific (D76)",
        "BCS" to "Bachelor of Commissioner Science (BCS)",
        "MCS" to "Master of Commissioner Science (MCS)",
        "SSD_SA" to "Safe Swim Defense & Safety Afloat (Lifesaving MBC)",
        "IOLS_BALOO" to "Outdoor Leader Skills & Weather Hazards (WS81)",
    )

    val SQUARE_KNOTS: List<Pair<String, String>> = listOf(
        "scouters-training" to "Scouter's Training Award (Green/White)",
        "arrowhead-honor" to "Commissioner Arrowhead Honor",
        "commissioners-key" to "Commissioner's Key (3-Yr Tenure + Training)",
        "distinguished-comm" to "Distinguished Commissioner Award",
        "wood-badge-beads" to "Wood Badge 2-Bead Recognition (Eagle Patrol)",
    )

    fun parseState(rawJson: String?): ScouterTrainingVaultState {
        if (rawJson.isNullOrBlank()) return ScouterTrainingVaultState()
        val def = ScouterTrainingVaultState()
        return ScouterTrainingVaultState(
            bsaMemberId = Wave10JsonCodec.getString(rawJson, "bsaMemberId", def.bsaMemberId),
            yptCompletedIso = Wave10JsonCodec.getString(rawJson, "yptCompletedIso", def.yptCompletedIso),
            yptExpiresIso = Wave10JsonCodec.getString(rawJson, "yptExpiresIso", def.yptExpiresIso),
            completedCourseCodesPipe = Wave10JsonCodec.getString(rawJson, "completedCourseCodesPipe", def.completedCourseCodesPipe),
            woodBadgePatrol = Wave10JsonCodec.getString(rawJson, "woodBadgePatrol", def.woodBadgePatrol),
            woodBadgeCourseId = Wave10JsonCodec.getString(rawJson, "woodBadgeCourseId", def.woodBadgeCourseId),
            woodBadgeTicketDonePipe = Wave10JsonCodec.getString(rawJson, "woodBadgeTicketDonePipe", def.woodBadgeTicketDonePipe),
            woodBadgeGoal1 = Wave10JsonCodec.getString(rawJson, "woodBadgeGoal1", def.woodBadgeGoal1),
            woodBadgeGoal2 = Wave10JsonCodec.getString(rawJson, "woodBadgeGoal2", def.woodBadgeGoal2),
            woodBadgeGoal3 = Wave10JsonCodec.getString(rawJson, "woodBadgeGoal3", def.woodBadgeGoal3),
            woodBadgeGoal4 = Wave10JsonCodec.getString(rawJson, "woodBadgeGoal4", def.woodBadgeGoal4),
            woodBadgeGoal5 = Wave10JsonCodec.getString(rawJson, "woodBadgeGoal5", def.woodBadgeGoal5),
            commissionerTenureMonths = Wave10JsonCodec.getInt(rawJson, "commissionerTenureMonths", def.commissionerTenureMonths).coerceAtLeast(0),
            roundtablesAttended = Wave10JsonCodec.getInt(rawJson, "roundtablesAttended", def.roundtablesAttended).coerceAtLeast(0),
            earnedKnotsPipe = Wave10JsonCodec.getString(rawJson, "earnedKnotsPipe", def.earnedKnotsPipe),
        )
    }

    fun encodeState(s: ScouterTrainingVaultState): String =
        "{" +
            "\"bsaMemberId\":\"${Wave10JsonCodec.esc(s.bsaMemberId)}\"," +
            "\"yptCompletedIso\":\"${Wave10JsonCodec.esc(s.yptCompletedIso)}\"," +
            "\"yptExpiresIso\":\"${Wave10JsonCodec.esc(s.yptExpiresIso)}\"," +
            "\"completedCourseCodesPipe\":\"${Wave10JsonCodec.esc(s.completedCourseCodesPipe)}\"," +
            "\"woodBadgePatrol\":\"${Wave10JsonCodec.esc(s.woodBadgePatrol)}\"," +
            "\"woodBadgeCourseId\":\"${Wave10JsonCodec.esc(s.woodBadgeCourseId)}\"," +
            "\"woodBadgeTicketDonePipe\":\"${Wave10JsonCodec.esc(s.woodBadgeTicketDonePipe)}\"," +
            "\"woodBadgeGoal1\":\"${Wave10JsonCodec.esc(s.woodBadgeGoal1)}\"," +
            "\"woodBadgeGoal2\":\"${Wave10JsonCodec.esc(s.woodBadgeGoal2)}\"," +
            "\"woodBadgeGoal3\":\"${Wave10JsonCodec.esc(s.woodBadgeGoal3)}\"," +
            "\"woodBadgeGoal4\":\"${Wave10JsonCodec.esc(s.woodBadgeGoal4)}\"," +
            "\"woodBadgeGoal5\":\"${Wave10JsonCodec.esc(s.woodBadgeGoal5)}\"," +
            "\"commissionerTenureMonths\":${s.commissionerTenureMonths.coerceAtLeast(0)}," +
            "\"roundtablesAttended\":${s.roundtablesAttended.coerceAtLeast(0)}," +
            "\"earnedKnotsPipe\":\"${Wave10JsonCodec.esc(s.earnedKnotsPipe)}\"" +
            "}"

    fun togglePipeItem(pipe: String, code: String): String {
        val set = pipe.split("||").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        if (code in set) set.remove(code) else set.add(code)
        return set.joinToString("||")
    }

    fun evaluateAudit(
        state: ScouterTrainingVaultState,
        todayIso: String = LocalDate.now().toString(),
    ): ScouterTrainingAudit {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        val exp = runCatching { LocalDate.parse(state.yptExpiresIso) }.getOrDefault(today.plusDays(365))
        val days = ChronoUnit.DAYS.between(today, exp)
        val yptBadge = when {
            days < 0 -> "EXPIRED"
            days <= 60 -> "RENEW_60D"
            else -> "CURRENT"
        }
        val ticketDone = state.ticketDoneSet().size.coerceIn(0, 5)
        val keyPct = ((state.commissionerTenureMonths.coerceAtMost(36) / 36.0) * 100.0).roundToInt()
        val arrowheadReady = "D20" in state.completedCourses() && state.commissionerTenureMonths >= 12
        return ScouterTrainingAudit(
            yptDaysRemaining = days,
            yptStatusBadge = yptBadge,
            ticketDoneCount = ticketDone,
            commissionerKeyProgressPct = keyPct,
            arrowheadReady = arrowheadReady,
        )
    }
}

// ============================================================================
// 4. FAMILY -> HOME & MOM: BIRDSBORO (19508) & DONNA'S HOME MAINTENANCE VAULT
// ============================================================================

data class PropertyMaintTask(
    val id: String,
    val propertyKey: String, // "home-19508" | "donna-mom"
    val title: String,
    val specNote: String = "",
    val intervalDays: Int = 90,
    val lastDoneIso: String = "2026-10-15",
)

data class PropertyMaintAuditRow(
    val task: PropertyMaintTask,
    val nextDueIso: String,
    val daysRemaining: Long,
    val statusBadge: String, // GOOD | DUE_14D | OVERDUE
)

object HomeAndDonnaMaintenanceVaultEngine {
    const val SETTINGS_KEY = "v58HomeDonnaMaintJson"

    fun defaultTasks(): List<PropertyMaintTask> = listOf(
        PropertyMaintTask(
            id = "h-hvac",
            propertyKey = "home-19508",
            title = "HVAC Furnace / AC Air Filter Swap",
            specNote = "Filter size: 16x25x1 MERV 8/11",
            intervalDays = 90,
            lastDoneIso = "2026-10-15",
        ),
        PropertyMaintTask(
            id = "h-smoke",
            propertyKey = "home-19508",
            title = "Smoke & CO Detector Batteries + Test",
            specNote = "Hallways, bedrooms & basement",
            intervalDays = 180,
            lastDoneIso = "2026-10-01",
        ),
        PropertyMaintTask(
            id = "h-gutters",
            propertyKey = "home-19508",
            title = "Gutters, Downspouts & Exterior Hose Bibs",
            specNote = "Clear fall leaves & verify winter shutoff",
            intervalDays = 180,
            lastDoneIso = "2026-11-08",
        ),
        PropertyMaintTask(
            id = "h-dryer",
            propertyKey = "home-19508",
            title = "Dryer Exhaust Vent & Washer Drain Filter",
            specNote = "Lint trap duct & exterior louver",
            intervalDays = 120,
            lastDoneIso = "2026-09-20",
        ),
        PropertyMaintTask(
            id = "d-hvac",
            propertyKey = "donna-mom",
            title = "Mom's (Donna) Furnace / Air Filter Check",
            specNote = "Keep spare filter in utility closet",
            intervalDays = 90,
            lastDoneIso = "2026-10-12",
        ),
        PropertyMaintTask(
            id = "d-smoke",
            propertyKey = "donna-mom",
            title = "Mom's Smoke/CO Detectors & Porch Bulb Check",
            specNote = "Test alarms + front/back entry lights",
            intervalDays = 180,
            lastDoneIso = "2026-10-12",
        ),
        PropertyMaintTask(
            id = "d-seasonal",
            propertyKey = "donna-mom",
            title = "Mom's Sidewalk Salt Bucket, Hose Bibs & Yard",
            specNote = "Stage ice melt by porch & check handrails",
            intervalDays = 120,
            lastDoneIso = "2026-11-15",
        ),
    )

    fun parseTasks(rawJson: String?): List<PropertyMaintTask> {
        val defaults = defaultTasks()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val title = Wave10JsonCodec.getString(obj, "title")
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            PropertyMaintTask(
                id = id,
                propertyKey = Wave10JsonCodec.getString(obj, "propertyKey", "home-19508"),
                title = title,
                specNote = Wave10JsonCodec.getString(obj, "specNote"),
                intervalDays = Wave10JsonCodec.getInt(obj, "intervalDays", 90).coerceIn(7, 730),
                lastDoneIso = Wave10JsonCodec.getString(obj, "lastDoneIso", "2026-10-15"),
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodeTasks(tasks: List<PropertyMaintTask>): String =
        tasks.joinToString(",", "[", "]") { t ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(t.id)}\"," +
                "\"propertyKey\":\"${Wave10JsonCodec.esc(t.propertyKey)}\"," +
                "\"title\":\"${Wave10JsonCodec.esc(t.title)}\"," +
                "\"specNote\":\"${Wave10JsonCodec.esc(t.specNote)}\"," +
                "\"intervalDays\":${t.intervalDays.coerceIn(7, 730)}," +
                "\"lastDoneIso\":\"${Wave10JsonCodec.esc(t.lastDoneIso)}\"" +
                "}"
        }

    fun markDone(
        tasks: List<PropertyMaintTask>,
        taskId: String,
        doneDateIso: String = LocalDate.now().toString(),
    ): List<PropertyMaintTask> =
        tasks.map { if (it.id == taskId) it.copy(lastDoneIso = doneDateIso.trim()) else it }

    fun adjustIntervalDays(
        tasks: List<PropertyMaintTask>,
        taskId: String,
        deltaDays: Int,
    ): List<PropertyMaintTask> =
        tasks.map {
            if (it.id == taskId) it.copy(intervalDays = (it.intervalDays + deltaDays).coerceIn(14, 730)) else it
        }

    fun auditProperty(
        tasks: List<PropertyMaintTask>,
        propertyKey: String,
        todayIso: String = LocalDate.now().toString(),
    ): List<PropertyMaintAuditRow> {
        val today = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
        return tasks
            .filter { it.propertyKey == propertyKey }
            .map { t ->
                val last = runCatching { LocalDate.parse(t.lastDoneIso) }.getOrDefault(today)
                val due = last.plusDays(t.intervalDays.toLong())
                val rem = ChronoUnit.DAYS.between(today, due)
                val badge = when {
                    rem < 0 -> "OVERDUE"
                    rem <= 14 -> "DUE_14D"
                    else -> "GOOD"
                }
                PropertyMaintAuditRow(
                    task = t,
                    nextDueIso = due.toString(),
                    daysRemaining = rem,
                    statusBadge = badge,
                )
            }
            .sortedBy { it.daysRemaining }
    }
}

// ============================================================================
// 5. FAMILY -> SPORTS: AUBREE & CHASE SEASON STATS & BAND/GAME HIGHLIGHTS
// ============================================================================

data class YouthSeasonTrack(
    val id: String, // "aubree-softball" | "aubree-band" | "chase-baseball" | "chase-football"
    val youthName: String,
    val activityTitle: String,
    val seasonLabel: String = "2026–2027 Season",
    val metric1Label: String,
    val metric1Value: Int = 0,
    val metric2Label: String,
    val metric2Value: Int = 0,
    val metric3Label: String,
    val metric3Value: Int = 0,
    val metric4Label: String,
    val metric4Value: Int = 0,
    val highlightNote: String = "",
)

object YouthSeasonHighlightAndStatsEngine {
    const val SETTINGS_KEY = "v58YouthSeasonStatsJson"

    fun defaultTracks(): List<YouthSeasonTrack> = listOf(
        YouthSeasonTrack(
            id = "aubree-softball",
            youthName = "Aubree",
            activityTitle = "Fastpitch Softball",
            seasonLabel = "Spring / Summer Fastpitch",
            metric1Label = "Games",
            metric1Value = 0,
            metric2Label = "Hits",
            metric2Value = 0,
            metric3Label = "RBIs",
            metric3Value = 0,
            metric4Label = "Runs",
            metric4Value = 0,
            highlightNote = "Game highlights & personal bests",
        ),
        YouthSeasonTrack(
            id = "aubree-band",
            youthName = "Aubree",
            activityTitle = "Marching Band",
            seasonLabel = "Fall Field Show & Parades",
            metric1Label = "Halftime Shows",
            metric1Value = 0,
            metric2Label = "Competitions",
            metric2Value = 0,
            metric3Label = "Parades",
            metric3Value = 0,
            metric4Label = "Section Rehearsals",
            metric4Value = 0,
            highlightNote = "Show music & competition placements",
        ),
        YouthSeasonTrack(
            id = "chase-baseball",
            youthName = "Chase",
            activityTitle = "Youth Baseball",
            seasonLabel = "Spring / Fall Diamond",
            metric1Label = "Games",
            metric1Value = 0,
            metric2Label = "Hits",
            metric2Value = 0,
            metric3Label = "RBIs",
            metric3Value = 0,
            metric4Label = "Runs / Outs",
            metric4Value = 0,
            highlightNote = "Plate appearances & defensive gems",
        ),
        YouthSeasonTrack(
            id = "chase-football",
            youthName = "Chase",
            activityTitle = "Youth Football & BICYFL",
            seasonLabel = "Fall BICYFL Gridiron",
            metric1Label = "Games",
            metric1Value = 0,
            metric2Label = "Tackles / Blocks",
            metric2Value = 0,
            metric3Label = "TDs / Big Plays",
            metric3Value = 0,
            metric4Label = "Chad Booth Games",
            metric4Value = 0,
            highlightNote = "Chase game notes + Chad BICYFL scorekeeping log",
        ),
    )

    fun parseTracks(rawJson: String?): List<YouthSeasonTrack> {
        val defaults = defaultTracks()
        if (rawJson.isNullOrBlank()) return defaults
        val byId = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            if (id.isBlank()) return@mapNotNull null
            val def = defaults.firstOrNull { it.id == id }
            id to YouthSeasonTrack(
                id = id,
                youthName = Wave10JsonCodec.getString(obj, "youthName", def?.youthName ?: "Youth"),
                activityTitle = Wave10JsonCodec.getString(obj, "activityTitle", def?.activityTitle ?: id),
                seasonLabel = Wave10JsonCodec.getString(obj, "seasonLabel", def?.seasonLabel ?: "2026–2027"),
                metric1Label = Wave10JsonCodec.getString(obj, "metric1Label", def?.metric1Label ?: "Games"),
                metric1Value = Wave10JsonCodec.getInt(obj, "metric1Value", def?.metric1Value ?: 0).coerceAtLeast(0),
                metric2Label = Wave10JsonCodec.getString(obj, "metric2Label", def?.metric2Label ?: "Stat 2"),
                metric2Value = Wave10JsonCodec.getInt(obj, "metric2Value", def?.metric2Value ?: 0).coerceAtLeast(0),
                metric3Label = Wave10JsonCodec.getString(obj, "metric3Label", def?.metric3Label ?: "Stat 3"),
                metric3Value = Wave10JsonCodec.getInt(obj, "metric3Value", def?.metric3Value ?: 0).coerceAtLeast(0),
                metric4Label = Wave10JsonCodec.getString(obj, "metric4Label", def?.metric4Label ?: "Stat 4"),
                metric4Value = Wave10JsonCodec.getInt(obj, "metric4Value", def?.metric4Value ?: 0).coerceAtLeast(0),
                highlightNote = Wave10JsonCodec.getString(obj, "highlightNote", def?.highlightNote ?: ""),
            )
        }.toMap()
        return defaults.map { byId[it.id] ?: it }
    }

    fun encodeTracks(tracks: List<YouthSeasonTrack>): String =
        tracks.joinToString(",", "[", "]") { t ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(t.id)}\"," +
                "\"youthName\":\"${Wave10JsonCodec.esc(t.youthName)}\"," +
                "\"activityTitle\":\"${Wave10JsonCodec.esc(t.activityTitle)}\"," +
                "\"seasonLabel\":\"${Wave10JsonCodec.esc(t.seasonLabel)}\"," +
                "\"metric1Label\":\"${Wave10JsonCodec.esc(t.metric1Label)}\"," +
                "\"metric1Value\":${t.metric1Value.coerceAtLeast(0)}," +
                "\"metric2Label\":\"${Wave10JsonCodec.esc(t.metric2Label)}\"," +
                "\"metric2Value\":${t.metric2Value.coerceAtLeast(0)}," +
                "\"metric3Label\":\"${Wave10JsonCodec.esc(t.metric3Label)}\"," +
                "\"metric3Value\":${t.metric3Value.coerceAtLeast(0)}," +
                "\"metric4Label\":\"${Wave10JsonCodec.esc(t.metric4Label)}\"," +
                "\"metric4Value\":${t.metric4Value.coerceAtLeast(0)}," +
                "\"highlightNote\":\"${Wave10JsonCodec.esc(t.highlightNote)}\"" +
                "}"
        }

    fun adjustTrackMetric(
        tracks: List<YouthSeasonTrack>,
        trackId: String,
        metricIndex: Int, // 1..4
        delta: Int,
        exactOverride: Int? = null,
    ): List<YouthSeasonTrack> =
        tracks.map { t ->
            if (t.id != trackId) return@map t
            fun calc(curr: Int): Int = (exactOverride ?: (curr + delta)).coerceIn(0, 999)
            when (metricIndex) {
                1 -> t.copy(metric1Value = calc(t.metric1Value))
                2 -> t.copy(metric2Value = calc(t.metric2Value))
                3 -> t.copy(metric3Value = calc(t.metric3Value))
                4 -> t.copy(metric4Value = calc(t.metric4Value))
                else -> t
            }
        }

    fun buildDannyUpdateMessage(track: YouthSeasonTrack): String =
        "Hey Danny! Quick ${track.youthName} ${track.activityTitle} update (${track.seasonLabel}): " +
            "${track.metric1Label}: ${track.metric1Value}, ${track.metric2Label}: ${track.metric2Value}, " +
            "${track.metric3Label}: ${track.metric3Value}, ${track.metric4Label}: ${track.metric4Value}." +
            if (track.highlightNote.isNotBlank()) " Highlight: ${track.highlightNote}" else ""
}

// ============================================================================
// 6. DRIVING -> GPS & STOPS: 51-CLINIC CORRIDOR PIT-STOP & EARLY-AM FUEL DIRECTORY
// ============================================================================

data class CorridorPitStop(
    val id: String,
    val corridorTag: String, // "US-422" | "US-222 North" | "US-222 South" | "US-15 / I-80" | "PA-61 / HMSR"
    val name: String,
    val townAndExit: String,
    val perksNote: String,
    val mapsQuery: String,
    val isFavorite: Boolean = true,
)

object BerksCorridorFuelAndPitStopEngine {
    const val SETTINGS_KEY = "v58CorridorPitStopsJson"

    fun defaultPitStops(): List<CorridorPitStop> = listOf(
        CorridorPitStop(
            id = "pit-422-doug",
            corridorTag = "US-422",
            name = "Wawa · Douglassville US-422",
            townAndExit = "Douglassville, PA (5 min from 19508)",
            perksNote = "Open 24/7 · Top-Tier gas, coffee & air pump before Pottstown / KOP / Exton runs",
            mapsQuery = "Wawa Benjamin Franklin Hwy Douglassville PA",
            isFavorite = true,
        ),
        CorridorPitStop(
            id = "pit-222n-kutz",
            corridorTag = "US-222 North",
            name = "Sheetz · Kutztown / Maxatawny US-222",
            townAndExit = "Kutztown, PA (US-222 N corridor)",
            perksNote = "Open 24/7 · Fast restroom & fuel stop for Kutztown, Macungie & Schnecksville shifts",
            mapsQuery = "Sheetz Kutztown PA 19530",
            isFavorite = true,
        ),
        CorridorPitStop(
            id = "pit-222s-ephrata",
            corridorTag = "US-222 South",
            name = "Sheetz · Ephrata / US-222 Exit",
            townAndExit = "Ephrata, PA (Midpoint to Lancaster & Hanover)",
            perksNote = "Open 24/7 · Easy on/off US-222 South for Lancaster & Hanover long-haul mornings",
            mapsQuery = "Sheetz Ephrata PA",
            isFavorite = true,
        ),
        CorridorPitStop(
            id = "pit-15n-selinsgrove",
            corridorTag = "US-15 / I-80",
            name = "Sheetz · Selinsgrove US-11/15",
            townAndExit = "Selinsgrove, PA (15 min south of Lewisburg)",
            perksNote = "Open 24/7 · Ideal midpoint pit stop & cheap gas on Lewisburg float days",
            mapsQuery = "Sheetz Selinsgrove PA",
            isFavorite = true,
        ),
        CorridorPitStop(
            id = "pit-61n-hmsr",
            corridorTag = "PA-61 / HMSR",
            name = "Sheetz · Schuylkill Haven PA-61",
            townAndExit = "Schuylkill Haven, PA (12 min from Hawk Mountain Scout Reservation)",
            perksNote = "Open 24/7 · Last ice, coffee & fuel stop before HMSR / Kittatinny Lodge #5 weekends",
            mapsQuery = "Sheetz Schuylkill Haven PA",
            isFavorite = true,
        ),
    )

    fun parseStops(rawJson: String?): List<CorridorPitStop> {
        val defaults = defaultPitStops()
        if (rawJson.isNullOrBlank()) return defaults
        val parsed = Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val id = Wave10JsonCodec.getString(obj, "id")
            val name = Wave10JsonCodec.getString(obj, "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            CorridorPitStop(
                id = id,
                corridorTag = Wave10JsonCodec.getString(obj, "corridorTag", "US-422"),
                name = name,
                townAndExit = Wave10JsonCodec.getString(obj, "townAndExit"),
                perksNote = Wave10JsonCodec.getString(obj, "perksNote"),
                mapsQuery = Wave10JsonCodec.getString(obj, "mapsQuery", name),
                isFavorite = parseBoolField(obj, "isFavorite", true),
            )
        }
        return parsed.ifEmpty { defaults }
    }

    fun encodeStops(stops: List<CorridorPitStop>): String =
        stops.joinToString(",", "[", "]") { s ->
            "{" +
                "\"id\":\"${Wave10JsonCodec.esc(s.id)}\"," +
                "\"corridorTag\":\"${Wave10JsonCodec.esc(s.corridorTag)}\"," +
                "\"name\":\"${Wave10JsonCodec.esc(s.name)}\"," +
                "\"townAndExit\":\"${Wave10JsonCodec.esc(s.townAndExit)}\"," +
                "\"perksNote\":\"${Wave10JsonCodec.esc(s.perksNote)}\"," +
                "\"mapsQuery\":\"${Wave10JsonCodec.esc(s.mapsQuery)}\"," +
                "\"isFavorite\":${s.isFavorite}" +
                "}"
        }

    fun addStop(
        stops: List<CorridorPitStop>,
        corridorTag: String,
        name: String,
        townAndExit: String,
        perksNote: String,
    ): List<CorridorPitStop> {
        if (name.isBlank()) return stops
        val cleanName = name.trim()
        val cleanTown = townAndExit.trim()
        return listOf(
            CorridorPitStop(
                id = "pit-${UUID.randomUUID().toString().take(8)}",
                corridorTag = corridorTag.ifBlank { "US-422" },
                name = cleanName,
                townAndExit = cleanTown,
                perksNote = perksNote.trim(),
                mapsQuery = "$cleanName $cleanTown".trim(),
                isFavorite = true,
            )
        ) + stops
    }
}
