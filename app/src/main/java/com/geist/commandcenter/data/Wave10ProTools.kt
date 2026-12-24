package com.geist.commandcenter.data

import java.time.LocalDate
import java.util.Locale

// ============================================================================
// WAVE 10 (v3.5.0) — 7 PRO DAILY-DRIVER & CLINICAL / SCOUTING / TAX ENGINES
// 100% Pure Kotlin (zero org.json dependency so 100% of JSON codecs, FLSA PTO math,
// Brain-Dump Smart Router, Derm Clinical Reference, Chase Scouting Rank Board,
// Sideline Game Vault, Annual Command Dossier, and Step/Fitness Benchmark engines
// execute natively in host-JVM JUnit AND share exact JSON schemas with Web PWA!).
// ============================================================================

internal object Wave10JsonCodec {

    fun esc(s: String): String = buildString(s.length + 8) {
        for (ch in s) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    fun splitTopLevelObjects(arrayJson: String?): List<String> {
        if (arrayJson.isNullOrBlank()) return emptyList()
        val trimmed = arrayJson.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        val out = ArrayList<String>()
        var depth = 0
        var inStr = false
        var escNext = false
        var objStart = -1
        for (i in trimmed.indices) {
            val c = trimmed[i]
            if (inStr) {
                if (escNext) {
                    escNext = false
                } else if (c == '\\') {
                    escNext = true
                } else if (c == '"') {
                    inStr = false
                }
            } else {
                when (c) {
                    '"' -> inStr = true
                    '{' -> {
                        if (depth == 0) objStart = i
                        depth++
                    }
                    '}' -> {
                        depth--
                        if (depth == 0 && objStart >= 0) {
                            out.add(trimmed.substring(objStart, i + 1))
                            objStart = -1
                        }
                    }
                }
            }
        }
        return out
    }

    fun getString(objJson: String, key: String, fallback: String = ""): String {
        val needle = "\"$key\""
        var idx = objJson.indexOf(needle)
        if (idx < 0) return fallback
        idx += needle.length
        while (idx < objJson.length && objJson[idx] != ':') idx++
        idx++
        while (idx < objJson.length && objJson[idx].isWhitespace()) idx++
        if (idx >= objJson.length || objJson[idx] != '"') return fallback
        idx++
        val sb = StringBuilder()
        var escNext = false
        while (idx < objJson.length) {
            val c = objJson[idx]
            if (escNext) {
                when (c) {
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    else -> sb.append(c)
                }
                escNext = false
            } else if (c == '\\') {
                escNext = true
            } else if (c == '"') {
                break
            } else {
                sb.append(c)
            }
            idx++
        }
        return sb.toString()
    }

    fun getDouble(objJson: String, key: String, fallback: Double = 0.0): Double {
        val m = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").find(objJson)
        return m?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: fallback
    }

    fun getInt(objJson: String, key: String, fallback: Int = 0): Int {
        val m = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(-?\\d+)").find(objJson)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: fallback
    }

    fun getBool(objJson: String, key: String, fallback: Boolean = false): Boolean {
        val m = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(true|false)").find(objJson)
        return m?.groupValues?.getOrNull(1)?.let { it == "true" } ?: fallback
    }
}

// ============================================================================
// 1. WAVE 10.1 — PTO, HOLIDAY PAY & SICK-TIME LEDGER (EXACT FLSA RULES @ $21.96/hr)
// - Holiday / PTO / Sick hours pay straight-time ($21.96/hr) and NEVER count
//   toward the 40.00 hr/wk worked overtime threshold ($32.94/hr applies strictly
//   to worked clinic hours > 40.0h/wk).
// ============================================================================

data class PaidLeaveEntry(
    val id: String,
    val dateIso: String,
    val leaveType: String, // "HOLIDAY" | "PTO" | "SICK"
    val hours: Double,
    val notes: String = "",
)

data class PaidLeaveWindowSummary(
    val holidayHours: Double,
    val ptoHours: Double,
    val sickHours: Double,
    val totalPaidLeaveHours: Double,
    val straightTimePayUsd: Double,
)

data class PtoBankStatus(
    val startingBankHours: Double,
    val accruedOrAddedHours: Double,
    val usedPtoHoursYtd: Double,
    val remainingPtoHours: Double,
    val usedHolidayHoursYtd: Double,
    val usedSickHoursYtd: Double,
)

object PaidLeaveLedgerEngine {

    const val SETTINGS_KEY_ENTRIES_JSON = "paidLeaveEntriesJson"
    const val SETTINGS_KEY_PTO_BANK_HOURS = "ptoStartingBankHours"

    val LEAVE_TYPES = listOf(
        "HOLIDAY" to "Holiday Pay",
        "PTO" to "PTO / Vacation",
        "SICK" to "Sick Time",
    )

    fun parseEntries(rawJson: String?): List<PaidLeaveEntry> {
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapIndexedNotNull { idx, obj ->
            val hrs = Wave10JsonCodec.getDouble(obj, "hours", 0.0)
            if (hrs <= 0.0) null
            else PaidLeaveEntry(
                id = Wave10JsonCodec.getString(obj, "id", "pl-$idx"),
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", LocalDate.now().toString()),
                leaveType = Wave10JsonCodec.getString(obj, "leaveType", "HOLIDAY").uppercase(Locale.US),
                hours = round2(hrs),
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }.sortedByDescending { it.dateIso }
    }

    fun encodeEntries(entries: List<PaidLeaveEntry>): String {
        if (entries.isEmpty()) return "[]"
        return entries.sortedByDescending { it.dateIso }.joinToString(prefix = "[", postfix = "]", separator = ",") { e ->
            "{\"id\":\"${Wave10JsonCodec.esc(e.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(e.dateIso)}\"," +
                "\"leaveType\":\"${Wave10JsonCodec.esc(e.leaveType.uppercase(Locale.US))}\"," +
                "\"hours\":${String.format(Locale.US, "%.2f", e.hours.coerceAtLeast(0.0))}," +
                "\"notes\":\"${Wave10JsonCodec.esc(e.notes.trim())}\"}"
        }
    }

    fun summarizeWindow(
        entries: List<PaidLeaveEntry>,
        startIso: String,
        endIso: String,
        hourlyRate: Double = CommuteMath.DEFAULT_HOURLY_RATE_USD,
    ): PaidLeaveWindowSummary {
        val matching = entries.filter { it.dateIso in startIso..endIso }
        val hol = round2(matching.filter { it.leaveType == "HOLIDAY" }.sumOf { it.hours })
        val pto = round2(matching.filter { it.leaveType == "PTO" }.sumOf { it.hours })
        val sick = round2(matching.filter { it.leaveType == "SICK" }.sumOf { it.hours })
        val total = round2(hol + pto + sick)
        // FLSA exact rule: non-worked paid leave pays straight-time rate (never 1.5x OT)
        val payUsd = round2(total * hourlyRate.coerceAtLeast(0.0))
        return PaidLeaveWindowSummary(
            holidayHours = hol,
            ptoHours = pto,
            sickHours = sick,
            totalPaidLeaveHours = total,
            straightTimePayUsd = payUsd,
        )
    }

    fun computeBankStatus(
        entries: List<PaidLeaveEntry>,
        settings: Map<String, String>,
        year: Int = LocalDate.now().year,
    ): PtoBankStatus {
        val startBank = settings[SETTINGS_KEY_PTO_BANK_HOURS]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val prefix = "$year-"
        val ytd = entries.filter { it.dateIso.startsWith(prefix) }
        val usedPto = round2(ytd.filter { it.leaveType == "PTO" }.sumOf { it.hours })
        val usedHol = round2(ytd.filter { it.leaveType == "HOLIDAY" }.sumOf { it.hours })
        val usedSick = round2(ytd.filter { it.leaveType == "SICK" }.sumOf { it.hours })
        return PtoBankStatus(
            startingBankHours = round2(startBank),
            accruedOrAddedHours = 0.0,
            usedPtoHoursYtd = usedPto,
            remainingPtoHours = round2((startBank - usedPto).coerceAtLeast(0.0)),
            usedHolidayHoursYtd = usedHol,
            usedSickHoursYtd = usedSick,
        )
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 2. WAVE 10.2 — "DRIVE-HOME BRAIN DUMP" SMART ROUTER (1 TRANSCRIPT -> 4 MODULES)
// - Offline deterministic clause splitter & classifier for Pixel Recorder /
//   voice dictation / typed drive-home brain dumps.
// ============================================================================

enum class RoutedActionKind {
    CLINIC_PLAYBOOK,
    FAMILY_ITEM,
    ANCHOR_PROMPT,
    SCOUTING_NOTE,
}

data class RoutedBrainDumpAction(
    val id: String,
    val kind: RoutedActionKind,
    val targetKey: String,     // clinicId | familyLane | "morning:1".."evening:5" | "Scouting"
    val targetLabel: String,   // Human-readable badge, e.g. "Clinic Playbook · Lancaster"
    val summaryTitle: String,
    val detailText: String,
    val secondaryField: String = "", // e.g. "providerPrefs" | "doorCodes" | "parkingNote" | "notes"
)

object BrainDumpSmartRouterEngine {

    const val PIXEL_RECORDER_PACKAGE = "com.google.android.apps.recorder"

    private val clinicClinicalKeywords = listOf(
        "glove", "gloves", "suture", "nylon", "prolene", "vicryl", "monocryl",
        "lidocaine", "epi", "epinephrine", "biopsy", "shave", "punch", "mohs",
        "excision", "cryo", "ln2", "tray", "blade", "needle", "gauge", "door code",
        "keypad", "alarm", "parking", "scrub", "rooming", "ma station", "autoclave",
        "formalin", "michel", "provider", "derm",
    )

    private val doctorHonorificRegex = Regex("""\b(dr\.?|doctor|pa-c|crnp|np)\s+[a-z]{2,}""", RegexOption.IGNORE_CASE)

    private val scoutingKeywords = listOf(
        "troop", "pack", "crew", "roundtable", "frontier district", "merit badge",
        "blue card", "commissioner", "hawk mountain", "campout", "camporee",
        "court of honor", "eagle project", "board of review", "scoutmaster", "totin",
    )

    fun parseTranscript(
        rawTranscript: String,
        clinics: List<ClinicEntity>,
        defaultClinicId: String = "exeter",
    ): List<RoutedBrainDumpAction> {
        val cleaned = rawTranscript.trim()
        if (cleaned.isBlank()) return emptyList()

        // Protect "Dr." / "Mr." / "Mrs." / "Ms." / "St." / "PA." before splitting on sentence boundaries
        val protectedText = cleaned
            .replace(Regex("""\b(Dr|Mr|Mrs|Ms|St|Mt|vs)\.\s+""", RegexOption.IGNORE_CASE)) { m ->
                "${m.groupValues[1]}__DOT__ "
            }

        val rawClauses = protectedText
            .split(Regex("""[\r\n;]+|(?<=[.!?])\s+(?=[A-Z0-9"“])"""))
            .map { it.replace("__DOT__", ".").trim().trimStart('-', '•', '*', ' ') }
            .filter { it.length >= 4 }

        if (rawClauses.isEmpty()) return emptyList()

        // Sort clinics longest-name-first so "West Lawn" matches before "West"
        val clinicsSorted = clinics.sortedByDescending { it.name.length }

        return rawClauses.mapIndexed { index, clause ->
            classifyClause(
                id = "bd-$index",
                clause = clause,
                clinicsSorted = clinicsSorted,
                defaultClinicId = defaultClinicId,
            )
        }
    }

    private fun classifyClause(
        id: String,
        clause: String,
        clinicsSorted: List<ClinicEntity>,
        defaultClinicId: String,
    ): RoutedBrainDumpAction {
        val lower = clause.lowercase(Locale.US)

        // 1. Check Clinic Playbook match (clinic name + clinical/site clue OR strong clinical preference clue)
        val matchedClinic = clinicsSorted.firstOrNull { c ->
            val shortName = c.name
                .removePrefix("Dermatology Partners - ")
                .removePrefix("Dermatology Partners ")
                .trim()
                .lowercase(Locale.US)
            (shortName.length >= 4 && lower.contains(shortName)) ||
                lower.contains(c.id.replace("-", " "))
        }
        val hasClinicalClue = doctorHonorificRegex.containsMatchIn(clause) ||
            clinicClinicalKeywords.any { kw -> lower.contains(kw) }

        if (hasClinicalClue || (matchedClinic != null && (lower.contains("code") || lower.contains("park") || lower.contains("lunch") || lower.contains("wifi") || lower.contains("prefer") || lower.contains("likes") || lower.contains("room")))) {
            val clinicId = matchedClinic?.id ?: defaultClinicId.ifBlank { "exeter" }
            val clinicLabel = matchedClinic?.name ?: clinicsSorted.firstOrNull { it.id == clinicId }?.name ?: clinicId.replaceFirstChar { it.uppercase() }
            val fieldKey = when {
                lower.contains("door code") || lower.contains("keypad") || lower.contains("alarm") -> "doorCodes"
                lower.contains("park") || lower.contains("lot") || lower.contains("garage") -> "parkingNote"
                lower.contains("wifi") || lower.contains("wi-fi") -> "wifiInfo"
                lower.contains("lunch") || lower.contains("coffee") -> "lunchSpot"
                doctorHonorificRegex.containsMatchIn(clause) || lower.contains("glove") || lower.contains("suture") || lower.contains("tray") || lower.contains("prefer") || lower.contains("likes") -> "providerPrefs"
                else -> "notes"
            }
            val fieldHuman = when (fieldKey) {
                "doorCodes" -> "Door / Alarm"
                "parkingNote" -> "Parking"
                "wifiInfo" -> "Wi-Fi"
                "lunchSpot" -> "Lunch"
                "providerPrefs" -> "Provider Prefs"
                else -> "Site Notes"
            }
            return RoutedBrainDumpAction(
                id = id,
                kind = RoutedActionKind.CLINIC_PLAYBOOK,
                targetKey = clinicId,
                targetLabel = "Clinic Playbook · $clinicLabel ($fieldHuman)",
                summaryTitle = clause.take(72),
                detailText = clause,
                secondaryField = fieldKey,
            )
        }

        // 2. Check Family & Support Hub lanes before general scouting/journal so "Chase", "Aubree", "Mom", "Danny", "Alyssa", "BICYFL" route straight to their lane!
        val familyLane: Pair<String, String>? = when {
            lower.contains("bicyfl") || lower.contains("scorekeep") || lower.contains("youth football") || lower.contains("coaching") ->
                "football" to "Football & BICYFL"
            lower.contains("danny") || lower.contains("south carolina") || lower.contains("brother") ->
                "danny" to "Danny (SC)"
            lower.contains("donna") || Regex("""\bmom'?s?\b""").containsMatchIn(lower) ->
                "donna" to "Mom (Donna)"
            lower.contains("aubree") || lower.contains("softball") || lower.contains("marching band") ->
                "aubree" to "Aubree"
            lower.contains("chase") || lower.contains("baseball") ->
                "chase" to "Chase"
            lower.contains("alyssa") || lower.contains("date night") || lower.contains("family dinner") || lower.contains("grocery") || lower.contains("errand") ->
                "alyssa" to "Alyssa & Family"
            else -> null
        }

        if (familyLane != null) {
            return RoutedBrainDumpAction(
                id = id,
                kind = RoutedActionKind.FAMILY_ITEM,
                targetKey = familyLane.first,
                targetLabel = "Family Hub · ${familyLane.second}",
                summaryTitle = clause.take(80),
                detailText = clause,
                secondaryField = "Brain Dump",
            )
        }

        // 3. Check Scouting / Frontier District / Merit Badge notes
        if (scoutingKeywords.any { lower.contains(it) }) {
            return RoutedBrainDumpAction(
                id = id,
                kind = RoutedActionKind.SCOUTING_NOTE,
                targetKey = "Scouting",
                targetLabel = "Scouting & Frontier Shelf",
                summaryTitle = clause.take(76),
                detailText = clause,
                secondaryField = "Brain Dump",
            )
        }

        // 4. Default / Anchor Journal classification (maps exact prompt slot!)
        val (anchorKey, anchorBadge) = when {
            lower.contains("grateful") || lower.contains("thankful") || lower.contains("blessed") ->
                "evening:4" to "Evening Reflection · #4 Grateful For"
            lower.contains("challenge") || lower.contains("learned") ->
                "evening:2" to "Evening Reflection · #2 Challenged & Learned"
            lower.contains("let go") || lower.contains("release") ->
                "evening:3" to "Evening Reflection · #3 Let Go Of"
            lower.contains("tomorrow") || lower.contains("differently") ->
                "evening:5" to "Evening Reflection · #5 Improve Tomorrow"
            lower.contains("looking forward") ->
                "morning:5" to "Morning Anchor · #5 Looking Forward To"
            lower.contains("accomplish") || lower.contains("goal today") ->
                "morning:2" to "Morning Anchor · #2 Accomplish Today"
            else ->
                "evening:1" to "Evening Reflection · #1 What Went Well"
        }

        return RoutedBrainDumpAction(
            id = id,
            kind = RoutedActionKind.ANCHOR_PROMPT,
            targetKey = anchorKey,
            targetLabel = anchorBadge,
            summaryTitle = clause.take(80),
            detailText = clause,
        )
    }
}

// ============================================================================
// 3. WAVE 10.3 — TRAVEL CCMA DERM TRAY & CLINICAL POCKET REFERENCE
// - 100% Offline, Zero Patient Data / Zero PHI.
// ============================================================================

data class DermProcedureTraySpec(
    val id: String,
    val title: String,
    val shortBadge: String,
    val specimenMedia: String,
    val defaultItems: List<String>,
)

data class DermQuickReferenceRow(
    val label: String,
    val primaryValue: String,
    val clinicalNote: String,
)

data class DermCustomTrayItem(
    val trayId: String,
    val item: String,
)

object DermClinicalPocketCatalog {

    const val SETTINGS_KEY_CUSTOM_TRAY_JSON = "dermTrayCustomJson"

    val TRAYS: List<DermProcedureTraySpec> = listOf(
        DermProcedureTraySpec(
            id = "shave-biopsy",
            title = "Shave Biopsy Setup",
            shortBadge = "Shave Bx",
            specimenMedia = "10% Neutral Buffered Formalin (confirm label & site diagram)",
            defaultItems = listOf(
                "Alcohol prep pad + surgical skin marker (mark BEFORE lidocaine blanching)",
                "1% Lidocaine w/ Epinephrine 1:100,000 drawn in 3mL syringe + 30G ½\" needle",
                "Flexible Dermablade / sterile #15 blade + toothed forceps (if requested)",
                "Dry Aluminum Chloride 20% (Drysol) + sterile cotton-tipped applicators",
                "4×4 non-woven sterile gauze + petrolatum / Aquaphor + spot bandage",
                "Pre-labeled 10% Formalin bottle + pathology requisition site check",
            ),
        ),
        DermProcedureTraySpec(
            id = "punch-biopsy",
            title = "Punch Biopsy (2mm–8mm)",
            shortBadge = "Punch Bx",
            specimenMedia = "10% Formalin for H&E — OR Michel's Medium if Direct Immunofluorescence (DIF)",
            defaultItems = listOf(
                "Alcohol / Hibiclens (chlorhexidine) skin prep + surgical marker",
                "1% Lidocaine w/ Epi (plain 1% Lidocaine w/o Epi for digits/tip of nose if specified)",
                "Requested sterile Punch tool (3mm / 4mm standard) + Adson toothed forceps + iris scissors",
                "Needle driver + Nylon or Prolene non-absorbable cuticular suture (4-0 trunk/ext, 5-0/6-0 face)",
                "4×4 sterile gauze + petrolatum ointment + pressure dressing",
                "10% Formalin jar (or Michel's Medium tube for DIF — NEVER put DIF specimen in formalin!)",
            ),
        ),
        DermProcedureTraySpec(
            id = "excision",
            title = "Standard Excision & Layered Closure",
            shortBadge = "Excision",
            specimenMedia = "10% Formalin jar (orient suture tag at 12 o'clock if margin-marked)",
            defaultItems = listOf(
                "Surgical marker + ruler (measure lesion + surgical margins pre-injection)",
                "ChloraPrep / Hibiclens (avoid eyes/ears; Betadine alternative) + sterile fenestrated drape",
                "1% Lidocaine w/ Epi (buffered w/ 8.4% sodium bicarb 1:10 if provider prefers)",
                "#15 scalpel blade on #3 handle + Adson 1×2 toothed forceps + undermining scissors",
                "Hyfrecator / electrocautery tip + grounding pad/sleeve + sterile 4×4 gauze stack",
                "Deep absorbable suture (Vicryl / Monocryl 3-0 or 4-0) + superficial Nylon/Prolene + Steri-Strips",
                "Pressure dressing (Telfa + folded 4×4 + Hypafix/Coban) + written wound-care instructions",
            ),
        ),
        DermProcedureTraySpec(
            id = "mohs",
            title = "Mohs Micrographic Layer & Repair",
            shortBadge = "Mohs Stage",
            specimenMedia = "Saline-moistened gauze on oriented Mohs map tray (chromogens / nick marks)",
            defaultItems = listOf(
                "Pre-op lesion photo in chart + patient confirmation of exact biopsy site w/ mirror",
                "Surgical marker + 1% Lidocaine w/ Epi (long-acting Marcaine 0.25–0.5% for multi-stage repairs)",
                "#15 blade + Mohs map sheet + tissue orientation dyes / gauze transfer dish",
                "Bipolar or monopolar cautery + temporary pressure bandage between stages",
                "Repair tray ready: fine Adson forceps, Castroviejo/Webster needle driver, 5-0/6-0 Vicryl & Nylon/Fast-Absorbing Gut",
            ),
        ),
        DermProcedureTraySpec(
            id = "cryo",
            title = "Cryotherapy (Liquid Nitrogen LN2)",
            shortBadge = "Cryo LN2",
            specimenMedia = "No specimen (document lesion count & freeze-thaw cycles for AK / verruca)",
            defaultItems = listOf(
                "Filled Cry-Ac LN2 canister + verify correct spray tip aperture (A / B / C tip) or cryo-cones",
                "Body-map AK count tracker ready for accurate CPT lesion tiering (1, 2–14, 15+ AKs)",
                "#15 blade paring setup if hyperkeratotic plantar/common verruca",
                "Aquaphor / Vaseline + bandages if blistering expected + cryo aftercare sheet",
            ),
        ),
        DermProcedureTraySpec(
            id = "incision-drainage",
            title = "I&D (Abscess / Inflamed Cyst) & Culture",
            shortBadge = "I&D + C&S",
            specimenMedia = "Aerobic/Anaerobic Bacterial Culture Swab (eSwab)",
            defaultItems = listOf(
                "PPE: Face shield / eye protection + gown/gloves + absorbent chux pad",
                " antiseptic prep + 1% Lidocaine field/ring block + #11 pointed scalpel blade",
                "Sterile culture swab (collect purulent material immediately on entry)",
                "Hemostat / Kelly clamp for loculations + sterile normal saline flush syringe",
                "Iodoform or plain sterile packing strip (¼\" or ½\") + super-absorbent 4×4 dressing",
            ),
        ),
        DermProcedureTraySpec(
            id = "patch-test",
            title = "Allergic Contact Patch Testing (T.R.U.E. / NACDG)",
            shortBadge = "Patch Test",
            specimenMedia = "No specimen (48h removal + 72–96h delayed reading schedule confirmed)",
            defaultItems = listOf(
                "Confirm upper back is free of topical steroids/UV & wipe oil gently w/ alcohol (let dry fully)",
                "Numbered allergen panels + surgical skin marker / hypoallergenic Hypafix border tape",
                "Map panel coordinates in chart + verify 48-hr dry-back instructions & final read appointment",
            ),
        ),
    )

    val SUTURE_REMOVAL_TIMELINE: List<DermQuickReferenceRow> = listOf(
        DermQuickReferenceRow("Face & Eyelid", "5 – 7 Days", "Low tension, rich vascularity — consider Steri-Strips at removal to prevent track marks."),
        DermQuickReferenceRow("Neck", "7 Days", "Moderate mobility; check tension vector."),
        DermQuickReferenceRow("Scalp", "7 – 10 Days", "Sutures or surgical staples (galea closures hold tension)."),
        DermQuickReferenceRow("Trunk & Upper Extremity", "10 – 14 Days", "Anterior chest/deltoid keloid-prone zones often stay full 12–14 days."),
        DermQuickReferenceRow("Back, Lower Ext & Hands/Joints", "14 Days", "High skin tension & movement — removing early risks dehiscence."),
    )

    val SPECIMEN_MEDIA_GUIDE: List<DermQuickReferenceRow> = listOf(
        DermQuickReferenceRow("Routine H&E Pathology", "10% Neutral Buffered Formalin", "Standard shave, punch, & excision biopsies (room temp; verify 2 patient identifiers on bottle)."),
        DermQuickReferenceRow("Direct Immunofluorescence (DIF)", "Michel's Transport Medium", "Bullous pemphigoid, pemphigus, lupus, vasculitis (perilesional skin — NEVER put in formalin!)."),
        DermQuickReferenceRow("Wound / Abscess Culture", "Sterile eSwab / Culturette", "Swab deep purulent base after skin prep; label exact anatomic site & current antibiotics."),
        DermQuickReferenceRow("Nail / Skin Fungal PAS + KOH", "Dry Sterile Jar / DTM Media", "Clip subungual debris proximal-most area; dry sterile container for PAS nail clipping."),
    )

    val ANESTHETIC_NEEDLE_GUIDE: List<DermQuickReferenceRow> = listOf(
        DermQuickReferenceRow("1% Lidocaine w/ Epi (1:100k)", "Red-Label / Standard Derm", "Onset <2 min, duration 2–4h + hemostasis. Max ~7 mg/kg (plain Lido max ~4.5 mg/kg)."),
        DermQuickReferenceRow("1% Plain Lidocaine (No Epi)", "Blue-Label / Plain", "Used when provider avoids epinephrine (severe sensitivity, specific acral/periorbital cases)."),
        DermQuickReferenceRow("30G ½\" Needle vs. 18G/20G Draw", "Draw w/ 18–20G · Inject w/ 30G", "Fresh sharp 30G needle minimizes patient pinch (swap dull draw needle before tray setup)."),
        DermQuickReferenceRow("Sodium Bicarbonate 8.4% Buffer", "1:10 Ratio (e.g. 1mL : 9mL Lido+Epi)", "Neutralizes acidic pH of premixed Lido+Epi to reduce injection sting."),
    )

    fun parseCustomItems(rawJson: String?): List<DermCustomTrayItem> {
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapNotNull { obj ->
            val trayId = Wave10JsonCodec.getString(obj, "trayId", "")
            val item = Wave10JsonCodec.getString(obj, "item", "").trim()
            if (trayId.isBlank() || item.isBlank()) null
            else DermCustomTrayItem(trayId = trayId, item = item)
        }
    }

    fun encodeCustomItems(items: List<DermCustomTrayItem>): String {
        if (items.isEmpty()) return "[]"
        return items.joinToString(prefix = "[", postfix = "]", separator = ",") { c ->
            "{\"trayId\":\"${Wave10JsonCodec.esc(c.trayId)}\",\"item\":\"${Wave10JsonCodec.esc(c.item.trim())}\"}"
        }
    }
}

// ============================================================================
// 4. WAVE 10.4 — CHASE'S VISUAL SCOUTING RANK ADVANCEMENT BOARD
// - Sits right alongside Aubree's Eagle Trail Binder in Family Hub.
// - Starts clean at 0 checked items & 0 outdoor counters until tapped by Chad.
// ============================================================================

data class ScoutingRankMilestone(
    val key: String,
    val label: String,
)

data class ScoutingRankSpec(
    val rankId: String,
    val rankName: String,
    val badgeEmoji: String,
    val milestones: List<ScoutingRankMilestone>,
)

data class ChaseRankBoardState(
    val completedKeys: Set<String> = emptySet(),
    val campingNights: Int = 0,
    val hikingMiles: Double = 0.0,
    val serviceHours: Double = 0.0,
    val notes: String = "",
)

object ChaseRankBoardEngine {

    const val SETTINGS_KEY_JSON = "chaseRankBoardJson"

    val RANKS: List<ScoutingRankSpec> = listOf(
        ScoutingRankSpec(
            rankId = "scout",
            rankName = "Scout",
            badgeEmoji = "⚜️",
            milestones = listOf(
                ScoutingRankMilestone("scout:oath-law", "1a–f. Scout Oath, Scout Law, Motto, Slogan & Outdoor Code"),
                ScoutingRankMilestone("scout:sign-salute", "2–3. Scout Sign, Salute, Handshake & Patrol Method"),
                ScoutingRankMilestone("scout:knots", "4a–b. Square Knot, Two Half-Hitches, Taut-Line Hitch & Whip/Fuse Rope"),
                ScoutingRankMilestone("scout:knife-safety", "5. Pocket Knife Safety Pledge & Totin' Chip Prep"),
                ScoutingRankMilestone("scout:cyber-ypt", "6. Youth Protection Pamphlet Exercises & Cyber Chip / Personal Safety"),
                ScoutingRankMilestone("scout:smc", "7. Scoutmaster Conference Completed"),
            ),
        ),
        ScoutingRankSpec(
            rankId = "tenderfoot",
            rankName = "Tenderfoot",
            badgeEmoji = "🏕️",
            milestones = listOf(
                ScoutingRankMilestone("tf:campout", "1a–c. Overnight Patrol Campout, Pitch Tent & Outdoor Code"),
                ScoutingRankMilestone("tf:cooking", "2a–c. Assist Camp Meal Prep, Safe Food Handling & Dish Cleanup"),
                ScoutingRankMilestone("tf:woods-tools", "3a–d. Square/Two-Half-Hitches/Taut-Line Practical + Knife/Saw/Ax Totin' Chip"),
                ScoutingRankMilestone("tf:first-aid", "4a–d. First Aid for Cuts, Blisters, Minor Burns, Bites, Choking & Personal First-Aid Kit"),
                ScoutingRankMilestone("tf:hike-buddy", "5a–c. Buddy System & Rules for Safe Hiking / Lost-On-Trail Steps"),
                ScoutingRankMilestone("tf:fitness", "6a–c. Baseline Fitness Benchmark + 30-Day Improvement Plan & Retest"),
                ScoutingRankMilestone("tf:flag-service", "7–8. Flag Folding/Raising, EDGE Teaching & 1+ Hour Conservation/Community Service"),
                ScoutingRankMilestone("tf:smc-bor", "10–11. Scoutmaster Conference & Board of Review"),
            ),
        ),
        ScoutingRankSpec(
            rankId = "second-class",
            rankName = "Second Class",
            badgeEmoji = "🧭",
            milestones = listOf(
                ScoutingRankMilestone("2c:camp-nights", "1a–c. 5+ Patrol/Troop Activities (3+ Overnight Tent Campouts) & Leave No Trace"),
                ScoutingRankMilestone("2c:fire-cook", "2a–g. Firem'n Chit, Tinder/Kindling Lay, Camp Stove & Plan/Cook Hot Camp Meal"),
                ScoutingRankMilestone("2c:map-compass", "3a–d. Compass & Topographic Map Orientation + 5-Mile Compass Hike"),
                ScoutingRankMilestone("2c:wildlife", "4. Identify Evidence of 10 Wild Animals in Local PA Woods"),
                ScoutingRankMilestone("2c:swimming", "5a–d. Safe Swim Defense & Beginner Swim Test (Jump Feetfirst + 50 ft Swim)"),
                ScoutingRankMilestone("2c:first-aid", "6a–e. Hurry Cases, Object in Eye, Splinting, Shock & Emergency Transport"),
                ScoutingRankMilestone("2c:fitness-service", "7–8. 4-Week Physical Activity Log, Flag Ceremony, Thrift Plan & 2+ Hrs Service"),
                ScoutingRankMilestone("2c:smc-bor", "11–12. Scoutmaster Conference & Board of Review"),
            ),
        ),
        ScoutingRankSpec(
            rankId = "first-class",
            rankName = "First Class",
            badgeEmoji = "🦅",
            milestones = listOf(
                ScoutingRankMilestone("1c:camp-activities", "1a–b. 10+ Patrol/Troop Activities (6+ Outdoor) & Tread Lightly! Principles"),
                ScoutingRankMilestone("1c:patrol-menu", "2a–e. Patrol Camp Menu, Budget/Shopping List, Utensil Gear & Lead Patrol Cook"),
                ScoutingRankMilestone("1c:lashings", "3a–d. Timber Hitch, Clove Hitch, Square/Shear/Diagonal Lashings & Camp Gadget"),
                ScoutingRankMilestone("1c:orienteering", "4a–b. 1-Mile Map-and-Compass Orienteering Course & GPS Usage"),
                ScoutingRankMilestone("1c:plants-weather", "5a–d. Identify 10 Native PA Plants/Trees & Extreme-Weather Hazard Prep"),
                ScoutingRankMilestone("1c:swimmer", "6a–e.BSA Swimmer Test (100 yds), Safety Afloat & Line/Reach Water Rescue"),
                ScoutingRankMilestone("1c:first-aid-cpr", "7a–f. Bandages, Sprains, Heart Attack/CPR Steps, Utility Shutoffs & Potable Water"),
                ScoutingRankMilestone("1c:citizenship-service", "8–9. 4-Week Fitness Log, Civic Leader Conversation & 3+ Hrs Service"),
                ScoutingRankMilestone("1c:smc-bor", "12–13. Scoutmaster Conference & Board of Review"),
            ),
        ),
        ScoutingRankSpec(
            rankId = "star",
            rankName = "Star",
            badgeEmoji = "⭐",
            milestones = listOf(
                ScoutingRankMilestone("star:tenure", "1. Active in Troop & Patrol for 4+ Months as a First Class Scout"),
                ScoutingRankMilestone("star:badges", "3. Earn 6 Merit Badges total (4 Eagle-Required + 2 Elective)"),
                ScoutingRankMilestone("star:service", "4. Complete 6+ Hours of Approved Service Projects"),
                ScoutingRankMilestone("star:leadership", "5. Serve Actively 4+ Months in a Troop Position of Responsibility"),
                ScoutingRankMilestone("star:smc-bor", "7–8. Scoutmaster Conference & Board of Review"),
            ),
        ),
        ScoutingRankSpec(
            rankId = "life",
            rankName = "Life",
            badgeEmoji = "❤️",
            milestones = listOf(
                ScoutingRankMilestone("life:tenure", "1. Active in Troop for 6+ Months as a Star Scout"),
                ScoutingRankMilestone("life:badges", "3. Earn 11 Merit Badges total (7 Eagle-Required + 4 Elective)"),
                ScoutingRankMilestone("life:service", "4. Complete 6+ Hours Service (3+ Hours Conservation-Related)"),
                ScoutingRankMilestone("life:leadership-edge", "5–6. 6+ Months Position of Responsibility & Teach Younger Scouts via EDGE"),
                ScoutingRankMilestone("life:smc-bor", "8–9. Scoutmaster Conference & Board of Review"),
            ),
        ),
        ScoutingRankSpec(
            rankId = "eagle",
            rankName = "Eagle",
            badgeEmoji = "🏅",
            milestones = listOf(
                ScoutingRankMilestone("eagle:tenure", "1. Active in Troop for 6+ Months as a Life Scout"),
                ScoutingRankMilestone("eagle:badges", "3. Earn 21 Merit Badges (All 14 Eagle-Required + 7 Elective)"),
                ScoutingRankMilestone("eagle:leadership", "4. Serve 6+ Months in Qualifying Eagle Position of Responsibility"),
                ScoutingRankMilestone("eagle:project", "5. Plan, Develop & Give Leadership to Eagle Scout Service Project"),
                ScoutingRankMilestone("eagle:smc-ebor", "6–7. Scoutmaster Conference, Eagle Application & District Eagle Board of Review"),
            ),
        ),
    )

    fun parseState(rawJson: String?): ChaseRankBoardState {
        if (rawJson.isNullOrBlank()) return ChaseRankBoardState()
        val pipe = Wave10JsonCodec.getString(rawJson, "completedKeysPipe", "")
        val keys = if (pipe.isBlank()) emptySet() else pipe.split("||").filter { it.isNotBlank() }.toSet()
        return ChaseRankBoardState(
            completedKeys = keys,
            campingNights = Wave10JsonCodec.getInt(rawJson, "campingNights", 0).coerceAtLeast(0),
            hikingMiles = Wave10JsonCodec.getDouble(rawJson, "hikingMiles", 0.0).coerceAtLeast(0.0),
            serviceHours = Wave10JsonCodec.getDouble(rawJson, "serviceHours", 0.0).coerceAtLeast(0.0),
            notes = Wave10JsonCodec.getString(rawJson, "notes", ""),
        )
    }

    fun encodeState(state: ChaseRankBoardState): String {
        val pipe = state.completedKeys.sorted().joinToString("||")
        return "{\"completedKeysPipe\":\"${Wave10JsonCodec.esc(pipe)}\"," +
            "\"campingNights\":${state.campingNights.coerceAtLeast(0)}," +
            "\"hikingMiles\":${String.format(Locale.US, "%.1f", state.hikingMiles.coerceAtLeast(0.0))}," +
            "\"serviceHours\":${String.format(Locale.US, "%.1f", state.serviceHours.coerceAtLeast(0.0))}," +
            "\"notes\":\"${Wave10JsonCodec.esc(state.notes.trim())}\"}"
    }

    fun currentAndNextRank(state: ChaseRankBoardState): Pair<String, String> {
        var highestCompleted = "Joining Scout"
        for (spec in RANKS) {
            val allDone = spec.milestones.all { it.key in state.completedKeys }
            if (allDone) {
                highestCompleted = spec.rankName
            } else {
                return highestCompleted to spec.rankName
            }
        }
        return "Eagle" to "Eagle Palms"
    }
}

// ============================================================================
// 5. WAVE 10.5 — BICYFL & BALLFIELD SEASON GAME VAULT + SHAREABLE FAMILY RECAPS
// - Starts empty (0 games) until logged from Phone, Pixel Watch 4, or Web PWA.
// ============================================================================

data class SidelineGameRecord(
    val id: String,
    val dateIso: String,
    val sportCategory: String, // "BICYFL Football" | "Chase Baseball" | "Chase Football" | "Aubree Softball" | "Aubree Marching Band"
    val teamLabel: String,
    val opponent: String,
    val ourScore: Int,
    val oppScore: Int,
    val highlights: String,
)

data class SeasonRecordSummary(
    val wins: Int,
    val losses: Int,
    val ties: Int,
    val pointsFor: Int,
    val pointsAgainst: Int,
) {
    val recordLabel: String
        get() = if (ties > 0) "$wins-$losses-$ties" else "$wins-$losses"
}

object SidelineGameVaultEngine {

    const val SETTINGS_KEY_GAMES_JSON = "sidelineGamesJson"

    val CATEGORIES = listOf(
        "BICYFL Football",
        "Chase Baseball",
        "Chase Football",
        "Aubree Softball",
        "Aubree Marching Band",
    )

    fun parseGames(rawJson: String?): List<SidelineGameRecord> {
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapIndexedNotNull { idx, obj ->
            val cat = Wave10JsonCodec.getString(obj, "sportCategory", "")
            val opp = Wave10JsonCodec.getString(obj, "opponent", "")
            if (cat.isBlank() && opp.isBlank()) null
            else SidelineGameRecord(
                id = Wave10JsonCodec.getString(obj, "id", "sg-$idx"),
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", LocalDate.now().toString()),
                sportCategory = cat.ifBlank { "BICYFL Football" },
                teamLabel = Wave10JsonCodec.getString(obj, "teamLabel", "Birdsboro"),
                opponent = opp.ifBlank { "Opponent" },
                ourScore = Wave10JsonCodec.getInt(obj, "ourScore", 0).coerceAtLeast(0),
                oppScore = Wave10JsonCodec.getInt(obj, "oppScore", 0).coerceAtLeast(0),
                highlights = Wave10JsonCodec.getString(obj, "highlights", ""),
            )
        }.sortedByDescending { it.dateIso }
    }

    fun encodeGames(games: List<SidelineGameRecord>): String {
        if (games.isEmpty()) return "[]"
        return games.sortedByDescending { it.dateIso }.joinToString(prefix = "[", postfix = "]", separator = ",") { g ->
            "{\"id\":\"${Wave10JsonCodec.esc(g.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(g.dateIso)}\"," +
                "\"sportCategory\":\"${Wave10JsonCodec.esc(g.sportCategory.trim())}\"," +
                "\"teamLabel\":\"${Wave10JsonCodec.esc(g.teamLabel.trim())}\"," +
                "\"opponent\":\"${Wave10JsonCodec.esc(g.opponent.trim())}\"," +
                "\"ourScore\":${g.ourScore.coerceAtLeast(0)}," +
                "\"oppScore\":${g.oppScore.coerceAtLeast(0)}," +
                "\"highlights\":\"${Wave10JsonCodec.esc(g.highlights.trim())}\"}"
        }
    }

    fun computeRecord(games: List<SidelineGameRecord>, categoryFilter: String? = null): SeasonRecordSummary {
        val scoped = if (categoryFilter.isNullOrBlank() || categoryFilter == "All") {
            games
        } else {
            games.filter { it.sportCategory.equals(categoryFilter, ignoreCase = true) }
        }
        var w = 0
        var l = 0
        var t = 0
        var pf = 0
        var pa = 0
        for (g in scoped) {
            if (g.sportCategory.contains("Band", ignoreCase = true) && g.ourScore == 0 && g.oppScore == 0) {
                continue
            }
            pf += g.ourScore
            pa += g.oppScore
            when {
                g.ourScore > g.oppScore -> w++
                g.ourScore < g.oppScore -> l++
                else -> t++
            }
        }
        return SeasonRecordSummary(wins = w, losses = l, ties = t, pointsFor = pf, pointsAgainst = pa)
    }

    fun buildFamilyShareRecap(game: SidelineGameRecord, seasonRecord: SeasonRecordSummary? = null): String {
        val isBand = game.sportCategory.contains("Band", ignoreCase = true) && game.oppScore == 0
        val emoji = when {
            game.sportCategory.contains("Football", ignoreCase = true) -> "🏈"
            game.sportCategory.contains("Baseball", ignoreCase = true) -> "⚾"
            game.sportCategory.contains("Softball", ignoreCase = true) -> "🥎"
            game.sportCategory.contains("Band", ignoreCase = true) -> "🎺"
            else -> "🏆"
        }
        return buildString {
            if (isBand) {
                appendLine("$emoji ${game.sportCategory} Recap (${game.dateIso})")
                appendLine("${game.teamLabel} @ ${game.opponent}" + if (game.ourScore > 0) " · Score: ${game.ourScore}" else "")
            } else {
                val outcome = when {
                    game.ourScore > game.oppScore -> "FINAL — WIN!"
                    game.ourScore < game.oppScore -> "FINAL"
                    else -> "FINAL — TIE"
                }
                appendLine("$emoji ${game.sportCategory} · $outcome (${game.dateIso})")
                appendLine("${game.teamLabel} ${game.ourScore} — ${game.opponent} ${game.oppScore}")
                if (seasonRecord != null && (seasonRecord.wins + seasonRecord.losses + seasonRecord.ties) > 0) {
                    appendLine("Season Record: ${seasonRecord.recordLabel}")
                }
            }
            if (game.highlights.isNotBlank()) {
                appendLine("Highlights: ${game.highlights.trim()}")
            }
        }.trim()
    }
}

// ============================================================================
// 6. WAVE 10.6 — YEAR-END TAX & ANNUAL DOSSIER ("COMMAND CENTER WRAPPED")
// - Consolidates Work Hours ($21.96/hr + FLSA OT + Paid Leave), $0.76/mi Work
//   Mileage, Kia Soul Miles & Maintenance, $0.14/mi Scouting Volunteer IRS Tax
//   Log, Frontier District Scouting impact, Season Games, and Anchor Journal.
// ============================================================================

data class AnnualCommandDossierSummary(
    val year: Int,
    val workedHours: Double,
    val paidLeaveHours: Double,
    val totalCompensatedHours: Double,
    val hourlyRateUsd: Double,
    val estimatedAnnualGrossWagesUsd: Double,
    val shiftsCompletedCount: Int,
    val distinctClinicsCoveredCount: Int,
    val topClinicLabel: String,
    val actualWorkCarMiles: Double,
    val reimbursableWorkMiles: Double,
    val workMileagePayoutUsd: Double,
    val kiaServiceLogsCount: Int,
    val scoutingTaxTripCount: Int,
    val scoutingVolunteerMiles: Double,
    val scoutingIrsRatePerMile: Double,
    val scoutingCharitableDeductionUsd: Double,
    val meritBadgeSessionsCount: Int,
    val blueCardsCompletedCount: Int,
    val blueCardsActiveCount: Int,
    val commissionerTouchpointsCount: Int,
    val seasonGamesLoggedCount: Int,
    val anchorEntriesCount: Int,
    val bestAnchorStreakDays: Int,
    val totalLoggedSteps: Long,
)

object AnnualCommandDossierEngine {

    fun buildAnnualDossier(
        year: Int,
        shifts: List<ShiftEntity>,
        clinics: List<ClinicEntity>,
        timeEntries: List<TimeEntryEntity>,
        serviceLogs: List<ServiceLogEntity>,
        scoutProgress: List<ScoutProgressEntity>,
        mbSessions: List<MbSessionEntity>,
        commissionerLogs: List<CommissionerLogEntity>,
        journalEntries: List<JournalEntryEntity>,
        settings: Map<String, String>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): AnnualCommandDossierSummary {
        val prefix = "$year-"
        val clinicMap = clinics.associateBy { it.id }

        val rate = (settings["ccmaHourlyRateUsd"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: settings["hourlyPayRate"]?.toDoubleOrNull()?.takeIf { it > 0.0 })
            ?: CommuteMath.DEFAULT_HOURLY_RATE_USD

        // Group worked punches by Monday-start FLSA workweek for exact annual regular + 1.5x OT
        val yearPunches = timeEntries.filter { it.dateIso.startsWith(prefix) }
        val punchesByWeek = yearPunches.groupBy { entry ->
            runCatching { TimeClockMath.mondayOfWeek(LocalDate.parse(entry.dateIso)).toString() }
                .getOrDefault(entry.dateIso)
        }
        var totalRegHrs = 0.0
        var totalOtHrs = 0.0
        for ((_, weekEntries) in punchesByWeek) {
            val sec = weekEntries.sumOf { TimeClockMath.netWorkedSeconds(it, nowEpochMs) }
            val (r, o) = TimeClockMath.splitRegularAndOvertimeHours(TimeClockMath.decimalHours(sec))
            totalRegHrs += r
            totalOtHrs += o
        }
        val workedHrs = round2(totalRegHrs + totalOtHrs)

        // Paid Leave (Holiday / PTO / Sick @ straight-time $21.96/hr)
        val leaveEntries = PaidLeaveLedgerEngine.parseEntries(settings[PaidLeaveLedgerEngine.SETTINGS_KEY_ENTRIES_JSON])
        val leaveWindow = PaidLeaveLedgerEngine.summarizeWindow(
            entries = leaveEntries,
            startIso = "$year-01-01",
            endIso = "$year-12-31",
            hourlyRate = rate,
        )

        val estAnnualWages = round2((totalRegHrs * rate) + (totalOtHrs * rate * 1.5) + leaveWindow.straightTimePayUsd)

        // Shifts & $0.76/mi Work Reimbursement
        val yearShifts = shifts.filter { it.dateIso.startsWith(prefix) }
        val distinctClinics = (yearShifts.map { it.clinicId } + yearPunches.map { it.clinicId })
            .filter { it.isNotBlank() && it != "admin" }
            .toSet()

        val topClinicId = (yearShifts.map { it.clinicId } + yearPunches.map { it.clinicId })
            .filter { it.isNotBlank() && it != "admin" }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        val topClinicName = topClinicId?.let { clinicMap[it]?.name ?: it } ?: "None logged yet"

        val reimbSummary = ReimbursementLedgerEngine.summarizeScope(
            shifts = shifts,
            settings = settings,
            datePredicate = { d -> d.startsWith(prefix) },
        )

        val yearServices = serviceLogs.count { it.dateIso.startsWith(prefix) }

        // Pure-Kotlin parse of scoutingTaxTripsJson so JUnit & Android both compute exact $0.14/mi IRS totals!
        val irsRate = settings["scoutingIrsRatePerMile"]?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: ScoutingVolunteerTaxMileageEngine.DEFAULT_IRS_CHARITABLE_RATE
        val taxObjs = Wave10JsonCodec.splitTopLevelObjects(settings["scoutingTaxTripsJson"])
        var taxTripCount = 0
        var taxMiles = 0.0
        for (obj in taxObjs) {
            val dt = Wave10JsonCodec.getString(obj, "dateIso", "")
            if (dt.startsWith(prefix)) {
                taxTripCount++
                taxMiles += Wave10JsonCodec.getDouble(obj, "roundTripMiles", 0.0).coerceAtLeast(0.0)
            }
        }
        val cleanTaxMiles = Math.round(taxMiles * 10.0) / 10.0
        val cleanTaxUsd = round2(cleanTaxMiles * irsRate)

        val yearMbSessions = mbSessions.count { it.dateIso.startsWith(prefix) }
        val completedCards = scoutProgress.count {
            it.status.equals("Completed", ignoreCase = true) || it.status.equals("Signed", ignoreCase = true)
        }
        val activeCards = (scoutProgress.size - completedCards).coerceAtLeast(0)
        val yearCommLogs = commissionerLogs.count { it.contactDateIso.startsWith(prefix) }

        val yearGames = SidelineGameVaultEngine
            .parseGames(settings[SidelineGameVaultEngine.SETTINGS_KEY_GAMES_JSON])
            .count { it.dateIso.startsWith(prefix) }

        val yearJournal = journalEntries.filter {
            it.entryDateIso.startsWith(prefix) &&
                (it.prompt1.isNotBlank() || it.prompt2.isNotBlank() || it.prompt3.isNotBlank() || it.prompt4.isNotBlank() || it.prompt5.isNotBlank())
        }
        val streakStats = JournalMath.computeStreaks(yearJournal.map { it.entryDateIso })

        val yearSteps = WellnessAndFitnessTimerEngine
            .parseStepEntries(settings[WellnessAndFitnessTimerEngine.SETTINGS_KEY_STEPS_JSON])
            .filter { it.dateIso.startsWith(prefix) }
            .sumOf { it.steps.toLong() }

        return AnnualCommandDossierSummary(
            year = year,
            workedHours = workedHrs,
            paidLeaveHours = leaveWindow.totalPaidLeaveHours,
            totalCompensatedHours = round2(workedHrs + leaveWindow.totalPaidLeaveHours),
            hourlyRateUsd = rate,
            estimatedAnnualGrossWagesUsd = estAnnualWages,
            shiftsCompletedCount = yearShifts.size,
            distinctClinicsCoveredCount = distinctClinics.size,
            topClinicLabel = topClinicName,
            actualWorkCarMiles = reimbSummary.totalActualCarMiles,
            reimbursableWorkMiles = reimbSummary.totalReimbMiles,
            workMileagePayoutUsd = reimbSummary.totalPayoutUsd,
            kiaServiceLogsCount = yearServices,
            scoutingTaxTripCount = taxTripCount,
            scoutingVolunteerMiles = cleanTaxMiles,
            scoutingIrsRatePerMile = irsRate,
            scoutingCharitableDeductionUsd = cleanTaxUsd,
            meritBadgeSessionsCount = yearMbSessions,
            blueCardsCompletedCount = completedCards,
            blueCardsActiveCount = activeCards,
            commissionerTouchpointsCount = yearCommLogs,
            seasonGamesLoggedCount = yearGames,
            anchorEntriesCount = yearJournal.size,
            bestAnchorStreakDays = streakStats.bestStreak,
            totalLoggedSteps = yearSteps,
        )
    }

    fun buildCompactQrSummary(dossier: AnnualCommandDossierSummary): String {
        // <= 120 UTF-8 bytes so ISO QR Version 6-L encodes cleanly on PDF
        return "GEIST-${dossier.year}|Hrs:${dossier.totalCompensatedHours}|Clinics:${dossier.distinctClinicsCoveredCount}|Reimb:${dossier.workMileagePayoutUsd}|IRS14:${dossier.scoutingCharitableDeductionUsd}"
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 7. WAVE 10.7 — CLINIC-FLOOR & TRAIL STEP LOG + MERIT BADGE FITNESS BENCHMARK TIMER
// - Daily step/mile tracker (starts clean at 0) + Scouting America Personal
//   Fitness & Athletics 60-second benchmark presets.
// ============================================================================

data class DailyStepEntry(
    val id: String,
    val dateIso: String,
    val steps: Int,
    val contextTag: String, // "Clinic Floor" | "Scout Trail" | "Daily Total"
    val notes: String = "",
)

data class FitnessBenchmarkPreset(
    val id: String,
    val title: String,
    val badgeName: String,
    val countdownSeconds: Int, // 60 for 60s tests, 0 for count-up stopwatch
    val unitLabel: String,
)

object WellnessAndFitnessTimerEngine {

    const val SETTINGS_KEY_STEPS_JSON = "wellnessStepsJson"
    const val STEPS_PER_MILE = 2150.0

    val BENCHMARK_PRESETS: List<FitnessBenchmarkPreset> = listOf(
        FitnessBenchmarkPreset("pushups-60s", "60s Push-Ups Test", "Personal Fitness Req 7", 60, "reps"),
        FitnessBenchmarkPreset("curlups-60s", "60s Sit-Ups / Curl-Ups", "Personal Fitness Req 7", 60, "reps"),
        FitnessBenchmarkPreset("pullups", "Pull-Ups Max Set", "Personal Fitness / Athletics", 0, "reps"),
        FitnessBenchmarkPreset("mile-run", "1-Mile Run / Walk Stopwatch", "Personal Fitness Req 7", 0, "laps"),
    )

    fun stepsToMiles(steps: Int): Double =
        Math.round((steps.coerceAtLeast(0) / STEPS_PER_MILE) * 100.0) / 100.0

    fun parseStepEntries(rawJson: String?): List<DailyStepEntry> {
        return Wave10JsonCodec.splitTopLevelObjects(rawJson).mapIndexedNotNull { idx, obj ->
            val steps = Wave10JsonCodec.getInt(obj, "steps", 0)
            if (steps <= 0) null
            else DailyStepEntry(
                id = Wave10JsonCodec.getString(obj, "id", "ws-$idx"),
                dateIso = Wave10JsonCodec.getString(obj, "dateIso", LocalDate.now().toString()),
                steps = steps,
                contextTag = Wave10JsonCodec.getString(obj, "contextTag", "Clinic Floor").ifBlank { "Clinic Floor" },
                notes = Wave10JsonCodec.getString(obj, "notes", ""),
            )
        }.sortedByDescending { it.dateIso }
    }

    fun encodeStepEntries(entries: List<DailyStepEntry>): String {
        if (entries.isEmpty()) return "[]"
        return entries.sortedByDescending { it.dateIso }.joinToString(prefix = "[", postfix = "]", separator = ",") { e ->
            "{\"id\":\"${Wave10JsonCodec.esc(e.id)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(e.dateIso)}\"," +
                "\"steps\":${e.steps.coerceAtLeast(0)}," +
                "\"contextTag\":\"${Wave10JsonCodec.esc(e.contextTag.trim())}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(e.notes.trim())}\"}"
        }
    }
}
