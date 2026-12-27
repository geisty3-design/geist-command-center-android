package com.geist.commandcenter.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

// ============================================================================
// WAVE 6 ("SCOUTING PRO EDITION") — PURE KOTLIN DOMAIN & ISO QR ENGINE
// 1. Real Scannable ISO/IEC 18004 QR Code Generator (Version 1..6, ECC-L, GF(256))
// 2. Scoutbook Plus / Internet Advancement 2.0 CSV Export Builder
// 3. 18-Merit-Badge Numbered Requirement Matrix + 12-Week / 90-Day Habit Grids
// 4. YPT Two-Deep Digital Guardrail Contact Store & Intent Builder
// 5. Aubree's Visual 21-Badge Eagle Binder & Service Project Tracker
// 6. Offline Outdoor Logs (Camping Tent/Cabin Nights, Hiking Miles, Service Hours)
// 7. Frontier District Unit Health Pulse Radar (Commissioner Tools Upgrade)
// ============================================================================

/**
 * Pure-Kotlin ISO/IEC 18004 Byte-Mode QR Code Matrix Generator (Versions 1..6, ECC Level L).
 * Zero external dependencies — compiles 100% offline and renders crisp scannable vector QR squares
 * onto Android PDFs (`PdfDocument`) and Jetpack Compose `Canvas`.
 */
object IsoQrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecCodewords: Int,
        val alignCenters: IntArray,
    )

    // ISO/IEC 18004 ECC Level L specs for Versions 1..6 (up to 134 UTF-8 bytes)
    private val SPECS = listOf(
        VersionSpec(1, 21, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 108, 26, intArrayOf(6, 30)),
        VersionSpec(6, 41, 136, 36, intArrayOf(6, 34)), // 2 blocks of (68 data, 18 ec)
    )

    fun encode(payload: String): Array<BooleanArray> {
        val bytes = payload.toByteArray(Charsets.UTF_8)
        val trimmed = if (bytes.size > 130) bytes.copyOf(130) else bytes
        val spec = SPECS.first { trimmed.size + 3 <= it.dataCodewords }

        val dataCw = buildByteModeCodewords(trimmed, spec.dataCodewords)
        val fullCodewords = if (spec.version < 6) {
            val ec = reedSolomonRemainder(dataCw, spec.ecCodewords)
            dataCw + ec
        } else {
            // Version 6-L uses 2 interleaved blocks of 68 data + 18 EC codewords
            val b1 = dataCw.copyOfRange(0, 68)
            val b2 = dataCw.copyOfRange(68, 136)
            val ec1 = reedSolomonRemainder(b1, 18)
            val ec2 = reedSolomonRemainder(b2, 18)
            val out = IntArray(172)
            var idx = 0
            for (i in 0 until 68) {
                out[idx++] = b1[i]
                out[idx++] = b2[i]
            }
            for (i in 0 until 18) {
                out[idx++] = ec1[i]
                out[idx++] = ec2[i]
            }
            out
        }

        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val isFunction = Array(n) { BooleanArray(n) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun drawFinder(topR: Int, leftC: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = topR + dr
                    val c = leftC + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val inOuter = dr in 0..6 && dc in 0..6 && (dr == 0 || dr == 6 || dc == 0 || dc == 6)
                    val inCore = dr in 2..4 && dc in 2..4
                    setFunc(r, c, inOuter || inCore)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        // Timing patterns
        for (i in 8 until n - 8) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        // Alignment patterns
        val centers = spec.alignCenters
        for (ar in centers) {
            for (ac in centers) {
                val overlapsFinder = (ar <= 8 && ac <= 8) ||
                    (ar <= 8 && ac >= n - 9) ||
                    (ar >= n - 9 && ac <= 8)
                if (overlapsFinder) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        setFunc(ar + dr, ac + dc, dist != 1)
                    }
                }
            }
        }

        // Dark module + reserve format info cells
        setFunc(4 * spec.version + 9, 8, true)
        for (i in 0..8) {
            if (i != 6) {
                if (!isFunction[8][i]) isFunction[8][i] = true
                if (!isFunction[i][8]) isFunction[i][8] = true
            }
        }
        for (i in 0..7) {
            isFunction[8][n - 1 - i] = true
            isFunction[n - 1 - i][8] = true
        }

        // Zig-zag upward/downward 2-column data placement
        var bitIdx = 0
        val totalBits = fullCodewords.size * 8
        var upward = true
        var rightCol = n - 1
        while (rightCol >= 1) {
            if (rightCol == 6) rightCol = 5
            for (step in 0 until n) {
                val r = if (upward) n - 1 - step else step
                for (offset in 0..1) {
                    val c = rightCol - offset
                    if (!isFunction[r][c]) {
                        val dark = if (bitIdx < totalBits) {
                            val cw = fullCodewords[bitIdx ushr 3]
                            ((cw ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        // Mask pattern 0: (r + c) % 2 == 0
                        modules[r][c] = if ((r + c) % 2 == 0) !dark else dark
                        bitIdx++
                    }
                }
            }
            upward = !upward
            rightCol -= 2
        }

        // Write Format Info for ECC Level L (01) + Mask 0 (000) => 15-bit BCH XOR 0x5412 = 0x77C4
        // Per ISO/IEC 18004 Fig. 25: bit 14 (MSB) goes at (8,0) & (n-1,8); bit 0 (LSB) goes at (0,8) & (8,n-1).
        val formatBits = 0x77C4
        fun fmtBit(bitIndex: Int): Boolean = ((formatBits ushr bitIndex) and 1) != 0

        val tlCoords = arrayOf(
            8 to 0, 8 to 1, 8 to 2, 8 to 3, 8 to 4, 8 to 5,
            8 to 7, 8 to 8, 7 to 8, 5 to 8, 4 to 8, 3 to 8, 2 to 8, 1 to 8, 0 to 8
        )
        for (idx in 0..14) {
            val (r, c) = tlCoords[idx]
            modules[r][c] = fmtBit(14 - idx)
        }
        // Bottom-left vertical (bits 14 down to 8) + top-right horizontal (bits 7 down to 0)
        for (idx in 0..6) {
            modules[n - 1 - idx][8] = fmtBit(14 - idx)
        }
        for (idx in 0..7) {
            modules[8][n - 8 + idx] = fmtBit(7 - idx)
        }

        return modules
    }

    private fun buildByteModeCodewords(bytes: ByteArray, totalDataCw: Int): IntArray {
        val bits = ArrayList<Int>(totalDataCw * 8)
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }
        // Mode 0100 (Byte), 8-bit character count (Versions 1..9)
        pushBits(0b0100, 4)
        pushBits(bytes.size, 8)
        for (b in bytes) {
            pushBits(b.toInt() and 0xFF, 8)
        }
        // Terminator up to 4 zero bits
        val maxBits = totalDataCw * 8
        val term = minOf(4, maxBits - bits.size)
        repeat(term) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val out = IntArray(totalDataCw)
        var cwIdx = 0
        var i = 0
        while (i < bits.size && cwIdx < totalDataCw) {
            var v = 0
            for (b in 0..7) v = (v shl 1) or bits[i + b]
            out[cwIdx++] = v
            i += 8
        }
        var padToggle = true
        while (cwIdx < totalDataCw) {
            out[cwIdx++] = if (padToggle) 0xEC else 0x11
            padToggle = !padToggle
        }
        return out
    }

    private fun gfMul(a: Int, b: Int): Int {
        var x = a
        var y = b
        var res = 0
        repeat(8) {
            if ((y and 1) != 0) res = res xor x
            val hi = x and 0x80
            x = (x shl 1) and 0xFF
            if (hi != 0) x = x xor 0x11D
            y = y ushr 1
        }
        return res
    }

    private fun reedSolomonRemainder(data: IntArray, degree: Int): IntArray {
        var gen = intArrayOf(1)
        var root = 1
        repeat(degree) {
            val next = IntArray(gen.size + 1)
            for (i in gen.indices) {
                next[i] = next[i] xor gen[i]
                next[i + 1] = next[i + 1] xor gfMul(gen[i], root)
            }
            gen = next
            root = gfMul(root, 2)
        }
        val rem = IntArray(degree)
        for (b in data) {
            val factor = b xor rem[0]
            for (i in 0 until degree - 1) rem[i] = rem[i + 1]
            rem[degree - 1] = 0
            for (i in 0 until degree) {
                rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
            }
        }
        return rem
    }
}

// ============================================================================
// 2. SCOUTBOOK PLUS / INTERNET ADVANCEMENT 2.0 EXPORT & BLUE-CARD QR PAYLOAD
// ============================================================================

/**
 * Pure-Kotlin tracker for exact dates when Chad completed a Merit Badge with a counseled Scout.
 * Stored in `app_settings["mbScoutCompletedDatesJson"]` as `{"<scoutProgressId>":"YYYY-MM-DD", ...}`
 * (1:1 identical schema with Web PWA & Google Drive backup).
 */
object CounselorScoutCompletionTracker {
    const val SETTINGS_KEY = "mbScoutCompletedDatesJson"

    internal fun unescJson(s: String): String =
        s.replace("\\\"", "\"").replace("\\n", "\n").replace("\\\\", "\\")

    fun parseCompletedDates(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        Regex("\"((?:\\\\.|[^\"\\\\])+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
            .findAll(rawJson)
            .forEach { m ->
                val id = unescJson(m.groupValues[1]).trim()
                val dateIso = unescJson(m.groupValues[2]).trim()
                if (id.isNotBlank() && dateIso.isNotBlank()) {
                    out[id] = dateIso
                }
            }
        return out
    }

    fun encodeCompletedDates(map: Map<String, String>): String {
        val clean = map.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .sortedBy { it.key }
        return clean.joinToString(
            separator = ",",
            prefix = "{",
            postfix = "}",
        ) { (id, dt) ->
            "\"${Wave10JsonCodec.esc(id)}\":\"${Wave10JsonCodec.esc(dt.trim())}\""
        }
    }

    fun setCompletedDate(
        rawJson: String?,
        scoutProgressId: String,
        completedDateIso: String,
    ): String {
        val next = parseCompletedDates(rawJson).toMutableMap()
        val clean = completedDateIso.trim()
        if (clean.isBlank()) {
            next.remove(scoutProgressId)
        } else {
            next[scoutProgressId] = clean
        }
        return encodeCompletedDates(next)
    }

    fun resolveCompletedDate(
        progress: ScoutProgressEntity,
        completedDatesMap: Map<String, String>,
        datedReqMap: Map<String, String> = emptyMap(),
    ): String {
        val explicit = completedDatesMap[progress.id]?.trim().orEmpty()
        if (explicit.isNotBlank()) return explicit
        if (progress.status == "Completed") {
            return datedReqMap.values.filter { it.isNotBlank() }.maxOrNull().orEmpty()
        }
        return ""
    }
}

object ScoutbookIa2Exporter {

    fun buildBlueCardQrPayload(
        badge: MeritBadgeEntity,
        progress: ScoutProgressEntity,
        datedReqMap: Map<String, String> = emptyMap(),
        completedDateIso: String = "",
    ): String {
        val totalReqs = MeritBadgeRequirementCatalog.requirementsFor(badge.id).size
        val doneCount = if (datedReqMap.isNotEmpty()) datedReqMap.size else progress.doneList().size
        val statusCode = if (progress.status == "Completed" || completedDateIso.isNotBlank() || (totalReqs > 0 && doneCount >= totalReqs)) {
            "COMPLETE"
        } else {
            "PARTIAL($doneCount/$totalReqs)"
        }
        val cleanScout = progress.scoutName.trim().take(24)
        val cleanTroop = progress.troop.trim().ifBlank { "Frontier" }.take(14)
        val cleanBadge = badge.name.trim().take(24)
        val stampDate = completedDateIso.trim().ifBlank {
            datedReqMap.values.maxOrNull() ?: LocalDate.now().toString()
        }
        return "SCOUTING-MB|$cleanScout|$cleanTroop|$cleanBadge|$statusCode|MBC:Chad Geist|HawkMtn-Frontier|$stampDate"
    }

    /**
     * Generates a Scoutbook Plus / Internet Advancement 2.0 leader-ready CSV report
     * covering all tracked Scouts, dated individual requirements, and completed badges.
     */
    fun buildScoutbookPlusCsv(
        badges: List<MeritBadgeEntity>,
        progressList: List<ScoutProgressEntity>,
        reqSignoffsJson: String?,
        reportDateIso: String = LocalDate.now().toString(),
        completedDatesJson: String? = null,
    ): String {
        val badgeMap = badges.associateBy { it.id }
        val signoffs = MeritBadgeRequirementCatalog.parseAllSignoffs(reqSignoffsJson)
        val explicitCompletedDates = CounselorScoutCompletionTracker.parseCompletedDates(completedDatesJson)
        val sb = StringBuilder()
        sb.appendLine("Scout Name,Unit,Advancement Type,Advancement Name,Eagle Required,Requirement,Status,Date Completed,Counselor,Council / District")

        progressList.sortedWith(compareBy({ it.troop }, { it.scoutName }, { it.badgeId })).forEach { sp ->
            val badge = badgeMap[sp.badgeId] ?: return@forEach
            val eagleCol = if (badge.isEagle) "Yes" else "No"
            val scoutDates = signoffs[sp.id].orEmpty()
            val catalogReqs = MeritBadgeRequirementCatalog.requirementsFor(badge.id)
            val explicitDate = explicitCompletedDates[sp.id]?.trim().orEmpty()

            // Overall Merit Badge summary row
            val isComplete = sp.status == "Completed" || explicitDate.isNotBlank() || (catalogReqs.isNotEmpty() && scoutDates.size >= catalogReqs.size)
            val overallStatus = if (isComplete) "Counselor Approved / Complete" else "Partial (${scoutDates.size}/${catalogReqs.size})"
            val overallDate = when {
                explicitDate.isNotBlank() -> explicitDate
                isComplete -> scoutDates.values.maxOrNull() ?: reportDateIso
                else -> ""
            }
            sb.appendLine(
                listOf(
                    csvEscape(sp.scoutName),
                    csvEscape(sp.troop.ifBlank { "Troop 595" }),
                    "Merit Badge",
                    csvEscape(badge.name),
                    eagleCol,
                    "ALL",
                    csvEscape(overallStatus),
                    overallDate,
                    "Chad Geist",
                    "Hawk Mountain Council / Frontier District",
                ).joinToString(",")
            )

            // Granular dated requirement rows for partial & completed upload verification
            scoutDates.entries.sortedBy { it.key }.forEach { (reqCode, dateDone) ->
                sb.appendLine(
                    listOf(
                        csvEscape(sp.scoutName),
                        csvEscape(sp.troop.ifBlank { "Troop 595" }),
                        "Merit Badge Requirement",
                        csvEscape(badge.name),
                        eagleCol,
                        csvEscape("Req $reqCode"),
                        "Completed",
                        dateDone,
                        "Chad Geist",
                        "Hawk Mountain Council / Frontier District",
                    ).joinToString(",")
                )
            }
        }
        return sb.toString()
    }

    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\r", " ").replace("\n", " ").trim()
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}

// ============================================================================
// 3. 18-MERIT-BADGE NUMBERED REQUIREMENT MATRIX + 12-WEEK / 90-DAY HABIT GRIDS
// ============================================================================

data class BadgeReqSpec(
    val code: String,
    val shortLabel: String,
)

object MeritBadgeRequirementCatalog {

    private val catalog: Map<String, List<BadgeReqSpec>> = mapOf(
        "first-aid" to listOf(
            BadgeReqSpec("1", "First Class baseline"),
            BadgeReqSpec("2", "Triage & 911 EMS"),
            BadgeReqSpec("3", "Wounds & bleeding"),
            BadgeReqSpec("4", "CPR & AED demo"),
            BadgeReqSpec("5", "Inspect 2 first-aid kits"),
            BadgeReqSpec("6", "Choking & anaphylaxis"),
            BadgeReqSpec("7", "Burns, blisters & bites"),
            BadgeReqSpec("8", "Splints & transport"),
        ),
        "emergency-preparedness" to listOf(
            BadgeReqSpec("1", "First Aid MB earned"),
            BadgeReqSpec("2a", "5-phase emergency chart"),
            BadgeReqSpec("2b", "Family emergency plan"),
            BadgeReqSpec("3", "Save from 3 hazards"),
            BadgeReqSpec("4", "Signal & rescue safety"),
            BadgeReqSpec("5", "Transport & crowd safety"),
            BadgeReqSpec("6", "Council/NIMS incident org"),
            BadgeReqSpec("7", "Emergency service drill"),
            BadgeReqSpec("8", "72-hr family & personal pack"),
        ),
        "lifesaving" to listOf(
            BadgeReqSpec("1", "Safe Swim & 400-yd swim"),
            BadgeReqSpec("2", "Reach-Throw-Row-Go"),
            BadgeReqSpec("3", "Reaching & throwing assists"),
            BadgeReqSpec("4", "Rowing / watercraft rescue"),
            BadgeReqSpec("5", "Swimming rescues w/ aid"),
            BadgeReqSpec("6", "Unconscious swimmer tow"),
            BadgeReqSpec("7", "Blocks & grip escapes"),
            BadgeReqSpec("8", "Spinal injury management"),
            BadgeReqSpec("9", "CPR & rescue breathing"),
        ),
        "personal-fitness" to listOf(
            BadgeReqSpec("1a", "Physical & dental exam"),
            BadgeReqSpec("1b", "Preventive health review"),
            BadgeReqSpec("2", "Components of fitness"),
            BadgeReqSpec("3", "Nutrition & sleep habits"),
            BadgeReqSpec("4", "Baseline fitness test"),
            BadgeReqSpec("5", "Design 12-wk plan"),
            BadgeReqSpec("6", "12-wk log & 2-wk benchmarks"),
            BadgeReqSpec("7", "Final test & reflection"),
            BadgeReqSpec("8", "Fitness careers research"),
        ),
        "communication" to listOf(
            BadgeReqSpec("1", "1-day communication log"),
            BadgeReqSpec("2", "Creative self-intro"),
            BadgeReqSpec("3", "Deliver 5-min speech"),
            BadgeReqSpec("4", "Interview & introduce guest"),
            BadgeReqSpec("5", "Public meeting notes"),
            BadgeReqSpec("6", "Teach a skill (EDGE)"),
            BadgeReqSpec("7", "Write editor/web layout"),
            BadgeReqSpec("8", "MC campfire / Court of Honor"),
            BadgeReqSpec("9", "Communication careers"),
        ),
        "family-life" to listOf(
            BadgeReqSpec("1", "Why families matter"),
            BadgeReqSpec("2", "Each member's role"),
            BadgeReqSpec("3", "90-day 5-chore duty chart"),
            BadgeReqSpec("4", "Solo home project"),
            BadgeReqSpec("5", "Collaborative family project"),
            BadgeReqSpec("6a", "Plan & lead family meeting"),
            BadgeReqSpec("6b", "Discuss family topics"),
            BadgeReqSpec("7", "Effective parenting"),
        ),
        "healthcare-professions" to listOf(
            BadgeReqSpec("1", "MD/DO/PA/NP roles"),
            BadgeReqSpec("2", "Nursing & CCMA roles"),
            BadgeReqSpec("3", "Allied & diagnostic roles"),
            BadgeReqSpec("4", "Licensure & CEU paths"),
            BadgeReqSpec("5", "Visit clinic / interview"),
            BadgeReqSpec("6", "Technology & EHR records"),
            BadgeReqSpec("7", "HIPAA & medical ethics"),
        ),
        "disabilities-awareness" to listOf(
            BadgeReqSpec("1", "Respectful etiquette"),
            BadgeReqSpec("2", "Visit disability agency"),
            BadgeReqSpec("3", "Myths vs realities"),
            BadgeReqSpec("4", "Accessibility site audit"),
            BadgeReqSpec("5", "Inclusive Scout activity"),
            BadgeReqSpec("6", "Advocacy laws (ADA/IDEA)"),
            BadgeReqSpec("7", "Support professions"),
        ),
        "athletics" to listOf(
            BadgeReqSpec("1a", "Heat, hydration & safety"),
            BadgeReqSpec("1b", "Physical clearance"),
            BadgeReqSpec("2", "Weight & warm-up routine"),
            BadgeReqSpec("3", "4-group 3-mo training log"),
            BadgeReqSpec("4", "Sport rules & officiating"),
            BadgeReqSpec("5", "Organize athletic meet"),
            BadgeReqSpec("6", "Sportsmanship review"),
        ),
        "artificial-intelligence" to listOf(
            BadgeReqSpec("1", "AI, ML & GenAI basics"),
            BadgeReqSpec("2", "Everyday AI examples"),
            BadgeReqSpec("3", "Training data & bias"),
            BadgeReqSpec("4", "Hallucination & fact-check"),
            BadgeReqSpec("5", "Privacy & Scout Law ethics"),
            BadgeReqSpec("6", "Hands-on AI prompt project"),
            BadgeReqSpec("7", "AI careers & human-in-loop"),
        ),
        "astronomy" to listOf(
            BadgeReqSpec("1", "Solar & night hazards"),
            BadgeReqSpec("2", "Light pollution & Bortle"),
            BadgeReqSpec("3", "Binoculars & telescopes"),
            BadgeReqSpec("4", "10 constellations & 4h sketch"),
            BadgeReqSpec("5", "5 visible planets"),
            BadgeReqSpec("6", "Moon 4-night phase sketch"),
            BadgeReqSpec("7", "Sun & stellar lifecycle"),
            BadgeReqSpec("8", "Planetarium / star party"),
            BadgeReqSpec("9", "Astronomy careers"),
        ),
        "space-exploration" to listOf(
            BadgeReqSpec("1", "Purpose of spaceflight"),
            BadgeReqSpec("2", "Space pioneer collector card"),
            BadgeReqSpec("3", "Build & launch model rocket"),
            BadgeReqSpec("4", "Propulsion & orbital physics"),
            BadgeReqSpec("5", "Robotic vs crewed mission"),
            BadgeReqSpec("6", "Design lunar/Mars habitat"),
            BadgeReqSpec("7", "Everyday space spinoffs"),
            BadgeReqSpec("8", "Aerospace careers"),
        ),
        "competitive-gaming" to listOf(
            BadgeReqSpec("1", "Wellness, posture & 20-20-20"),
            BadgeReqSpec("2", "Sportsmanship & tilt control"),
            BadgeReqSpec("3", "Online safety & parent OK"),
            BadgeReqSpec("4", "Match VOD & skill review"),
            BadgeReqSpec("5", "Host or compete in bracket"),
            BadgeReqSpec("6", "Esports & game careers"),
        ),
        "geocaching" to listOf(
            BadgeReqSpec("1", "Outdoor hazards & first aid"),
            BadgeReqSpec("2", "Leave No Trace & CITO"),
            BadgeReqSpec("3", "GPS coords & UTM/Lat-Lon"),
            BadgeReqSpec("4", "Map + compass backup"),
            BadgeReqSpec("5", "Waypoint accuracy test"),
            BadgeReqSpec("6", "Cache etiquette & private land"),
            BadgeReqSpec("7", "Find & log 3 public caches"),
            BadgeReqSpec("8", "Travel Bug / troop course"),
        ),
        "journalism" to listOf(
            BadgeReqSpec("1", "1st Amendment & ethics"),
            BadgeReqSpec("2", "Compare 3 media outlets"),
            BadgeReqSpec("3", "Write hard-news lead"),
            BadgeReqSpec("4", "Conduct & write interview"),
            BadgeReqSpec("5", "Newsroom visit / pro Q&A"),
            BadgeReqSpec("6", "Journalism careers"),
        ),
        "music" to listOf(
            BadgeReqSpec("1", "5 instrument families"),
            BadgeReqSpec("2", "Tempo, pitch & notation"),
            BadgeReqSpec("3", "Band/choir or solo performance"),
            BadgeReqSpec("4", "Lead songs or compose melody"),
            BadgeReqSpec("5", "American music traditions"),
        ),
        "american-labor" to listOf(
            BadgeReqSpec("1", "Workplace concerns & laws"),
            BadgeReqSpec("2", "U.S. labor history timeline"),
            BadgeReqSpec("3", "FLSA wages, OT & OSHA"),
            BadgeReqSpec("4", "Union / trade org visit"),
            BadgeReqSpec("5", "Collective bargaining & arb."),
            BadgeReqSpec("6", "Globalization & workforce"),
        ),
        "truck-transportation" to listOf(
            BadgeReqSpec("1", "Major trucking lines"),
            BadgeReqSpec("2", "4 No-Zones & DOT HOS safety"),
            BadgeReqSpec("3", "Diesel systems & pre-trip"),
            BadgeReqSpec("4", "Intermodal & cold-chain"),
            BadgeReqSpec("5", "Bill of lading & dispatch"),
            BadgeReqSpec("6", "Visit carrier / CDL driver"),
            BadgeReqSpec("7", "5 freight classifications"),
            BadgeReqSpec("8", "Logistics careers"),
        ),
    )

    fun requirementsFor(badgeId: String): List<BadgeReqSpec> =
        catalog[badgeId] ?: listOf(
            BadgeReqSpec("1", "Safety & fundamentals"),
            BadgeReqSpec("2", "Core knowledge"),
            BadgeReqSpec("3", "Hands-on demonstration"),
            BadgeReqSpec("4", "Field application"),
            BadgeReqSpec("5", "Careers & stewardship"),
        )

    fun habitWeeksCount(badgeId: String): Int = when (badgeId) {
        "personal-fitness", "athletics" -> 12 // 12-week fitness / training log
        "family-life" -> 13 // 90-day (13-week) home duty chart
        else -> 0
    }

    fun habitGridTitle(badgeId: String): String = when (badgeId) {
        "personal-fitness" -> "12-Week Personal Fitness Log (W1–W12)"
        "athletics" -> "12-Week Athletic Training Benchmark Grid"
        "family-life" -> "90-Day Home Duty Chart (13 Weeks)"
        else -> ""
    }

    /**
     * Settings JSON format: `{ "<scoutProgressId>": { "1a": "2026-12-19", "2": "2026-12-19" } }`
     * Pure-Kotlin parser/encoder so JVM JUnit tests and Android runtime behave identically.
     */
    fun parseAllSignoffs(rawJson: String?): Map<String, Map<String, String>> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, Map<String, String>>()
        Regex("\"((?:\\\\.|[^\"\\\\])+)\"\\s*:\\s*\\{([^}]*)\\}")
            .findAll(rawJson)
            .forEach { outer ->
                val spId = CounselorScoutCompletionTracker.unescJson(outer.groupValues[1]).trim()
                val inner = outer.groupValues[2]
                val reqMap = LinkedHashMap<String, String>()
                Regex("\"((?:\\\\.|[^\"\\\\])+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
                    .findAll(inner)
                    .forEach { kv ->
                        val code = CounselorScoutCompletionTracker.unescJson(kv.groupValues[1]).trim()
                        val dt = CounselorScoutCompletionTracker.unescJson(kv.groupValues[2]).trim()
                        if (code.isNotBlank() && dt.isNotBlank()) {
                            reqMap[code] = dt
                        }
                    }
                if (spId.isNotBlank()) {
                    out[spId] = reqMap
                }
            }
        return out
    }

    fun encodeAllSignoffs(map: Map<String, Map<String, String>>): String {
        return map.entries
            .filter { it.key.isNotBlank() }
            .joinToString(",", "{", "}") { (spId, inner) ->
                val innerStr = inner.entries
                    .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                    .joinToString(",", "{", "}") { (code, dt) ->
                        "\"${Wave10JsonCodec.esc(code)}\":\"${Wave10JsonCodec.esc(dt)}\""
                    }
                "\"${Wave10JsonCodec.esc(spId)}\":$innerStr"
            }
    }

    fun toggleReqSignoff(
        rawJson: String?,
        scoutProgressId: String,
        reqCode: String,
        dateIso: String = LocalDate.now().toString(),
    ): String {
        val current = parseAllSignoffs(rawJson).toMutableMap()
        val scoutMap = current[scoutProgressId].orEmpty().toMutableMap()
        if (scoutMap.containsKey(reqCode)) {
            scoutMap.remove(reqCode)
        } else {
            scoutMap[reqCode] = dateIso
        }
        current[scoutProgressId] = scoutMap
        return encodeAllSignoffs(current)
    }

    fun setReqSignoffDate(
        rawJson: String?,
        scoutProgressId: String,
        reqCode: String,
        dateIso: String,
    ): String {
        val current = parseAllSignoffs(rawJson).toMutableMap()
        val scoutMap = current[scoutProgressId].orEmpty().toMutableMap()
        val clean = dateIso.trim()
        if (clean.isBlank()) {
            scoutMap.remove(reqCode)
        } else {
            scoutMap[reqCode] = clean
        }
        current[scoutProgressId] = scoutMap
        return encodeAllSignoffs(current)
    }

    fun stampAllReqsWithDate(
        rawJson: String?,
        scoutProgressId: String,
        badgeId: String,
        dateIso: String,
    ): String {
        val clean = dateIso.trim()
        if (clean.isBlank()) return rawJson.orEmpty()
        val current = parseAllSignoffs(rawJson).toMutableMap()
        val scoutMap = current[scoutProgressId].orEmpty().toMutableMap()
        requirementsFor(badgeId).forEach { req ->
            scoutMap[req.code] = clean
        }
        current[scoutProgressId] = scoutMap
        return encodeAllSignoffs(current)
    }

    /**
     * Habit grid JSON format: `{ "<scoutProgressId>": [1, 2, 3, ...] }` (1-indexed weeks checked)
     */
    fun parseHabitWeeks(rawJson: String?, scoutProgressId: String): Set<Int> {
        if (rawJson.isNullOrBlank()) return emptySet()
        return runCatching {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray(scoutProgressId) ?: return emptySet()
            val out = LinkedHashSet<Int>()
            for (i in 0 until arr.length()) out.add(arr.getInt(i))
            out
        }.getOrDefault(emptySet())
    }

    fun toggleHabitWeek(rawJson: String?, scoutProgressId: String, weekNumber: Int): String {
        val root = runCatching {
            if (rawJson.isNullOrBlank()) JSONObject() else JSONObject(rawJson)
        }.getOrDefault(JSONObject())
        val existing = parseHabitWeeks(rawJson, scoutProgressId).toMutableSet()
        if (weekNumber in existing) existing.remove(weekNumber) else existing.add(weekNumber)
        val arr = JSONArray()
        existing.sorted().forEach { arr.put(it) }
        root.put(scoutProgressId, arr)
        return root.toString()
    }
}

// ============================================================================
// 4. AUTOMATIC YPT "TWO-DEEP DIGITAL GUARDRAIL" LAUNCHER
// ============================================================================

data class YptTwoDeepContact(
    val parentName: String = "",
    val parentEmail: String = "",
    val parentPhone: String = "",
    val leaderEmail: String = "",
) {
    val isYptReady: Boolean
        get() = parentEmail.contains("@") || parentPhone.count { it.isDigit() } >= 7 || leaderEmail.contains("@")
}

object YptTwoDeepContactGuard {

    fun parseContacts(rawJson: String?): Map<String, YptTwoDeepContact> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(rawJson)
            val out = LinkedHashMap<String, YptTwoDeepContact>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val spId = keys.next()
                val o = root.optJSONObject(spId) ?: continue
                out[spId] = YptTwoDeepContact(
                    parentName = o.optString("parentName", ""),
                    parentEmail = o.optString("parentEmail", ""),
                    parentPhone = o.optString("parentPhone", ""),
                    leaderEmail = o.optString("leaderEmail", ""),
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveContact(rawJson: String?, scoutProgressId: String, contact: YptTwoDeepContact): String {
        val root = runCatching {
            if (rawJson.isNullOrBlank()) JSONObject() else JSONObject(rawJson)
        }.getOrDefault(JSONObject())
        root.put(
            scoutProgressId,
            JSONObject()
                .put("parentName", contact.parentName.trim())
                .put("parentEmail", contact.parentEmail.trim())
                .put("parentPhone", contact.parentPhone.trim())
                .put("leaderEmail", contact.leaderEmail.trim())
        )
        return root.toString()
    }

    fun buildTwoDeepCcEmails(contact: YptTwoDeepContact): List<String> =
        listOf(contact.parentEmail.trim(), contact.leaderEmail.trim())
            .filter { it.contains("@") }
            .distinct()

    fun buildYptEmailSubject(badgeName: String, scoutName: String): String =
        "[Scouting America YPT Two-Deep] $badgeName Merit Badge — $scoutName"

    fun buildYptMessageBody(
        badge: MeritBadgeEntity,
        progress: ScoutProgressEntity,
        contact: YptTwoDeepContact,
        datedReqs: Map<String, String>,
    ): String {
        val total = MeritBadgeRequirementCatalog.requirementsFor(badge.id).size
        val done = if (datedReqs.isNotEmpty()) datedReqs.size else progress.doneList().size
        val adultLine = contact.parentName.ifBlank { "Parent/Guardian & Unit Leadership" }
        return buildString {
            appendLine("Hi ${progress.scoutName} and $adultLine,")
            appendLine()
            appendLine("Quick update on ${badge.name} Merit Badge (${progress.troop.ifBlank { "Frontier District" }}):")
            appendLine("• Status: ${progress.status} ($done of $total requirements verified)")
            if (datedReqs.isNotEmpty()) {
                appendLine("• Signed Requirements: ${datedReqs.keys.sorted().joinToString(", ")}")
            }
            appendLine("• Open Counseling Days: Monday, Tuesday, or Saturday")
            appendLine()
            appendLine("Yours in Scouting,")
            appendLine("Chad Geist · Merit Badge Counselor · Frontier District, Hawk Mountain Council")
            appendLine("(YPT Two-Deep Leadership Copy: Adult parent/leader CC'd per Scouting America Youth Protection policy.)")
        }
    }
}

// ============================================================================
// 5. AUBREE'S VISUAL 21-BADGE "EAGLE BINDER" & SERVICE PROJECT TRACKER
// ============================================================================

data class EagleSlotSpec(
    val slotNumber: Int,
    val id: String,
    val shortTitle: String,
    val isEagleRequired: Boolean,
)

data class EagleBinderState(
    val earnedSlotIds: Set<String> = emptySet(),
    val porMonthsCompleted: Int = 0, // out of 6 months for Life -> Eagle
    val projectPhaseIndex: Int = 0, // 0..4
    val projectHoursLogged: Double = 0.0,
    val projectTitle: String = "",
)

object EagleBinderEngine {

    val TWENTY_ONE_SLOTS: List<EagleSlotSpec> = listOf(
        EagleSlotSpec(1, "first-aid", "First Aid", true),
        EagleSlotSpec(2, "cit-community", "Cit. Community", true),
        EagleSlotSpec(3, "cit-nation", "Cit. Nation", true),
        EagleSlotSpec(4, "cit-world", "Cit. World", true),
        EagleSlotSpec(5, "cit-society", "Cit. Society", true),
        EagleSlotSpec(6, "communication", "Communication", true),
        EagleSlotSpec(7, "cooking", "Cooking", true),
        EagleSlotSpec(8, "personal-fitness", "Personal Fit.", true),
        EagleSlotSpec(9, "eprep-lifesaving", "E-Prep / Life.", true),
        EagleSlotSpec(10, "enviro-sustain", "Enviro / Sust.", true),
        EagleSlotSpec(11, "personal-mgmt", "Personal Mgmt", true),
        EagleSlotSpec(12, "swimming-hike-cycle", "Swim/Hike/Cyc", true),
        EagleSlotSpec(13, "camping", "Camping", true),
        EagleSlotSpec(14, "family-life", "Family Life", true),
        EagleSlotSpec(15, "elec-1", "Elective 1", false),
        EagleSlotSpec(16, "elec-2", "Elective 2", false),
        EagleSlotSpec(17, "elec-3", "Elective 3", false),
        EagleSlotSpec(18, "elec-4", "Elective 4", false),
        EagleSlotSpec(19, "elec-5", "Elective 5", false),
        EagleSlotSpec(20, "elec-6", "Elective 6", false),
        EagleSlotSpec(21, "elec-7", "Elective 7", false),
    )

    val PROJECT_PHASES: List<String> = listOf(
        "Concept",
        "Proposal",
        "Fundraising",
        "Work Days",
        "Final Sign-Off",
    )

    fun parse(rawJson: String?): EagleBinderState {
        if (rawJson.isNullOrBlank()) return EagleBinderState()
        return runCatching {
            val o = JSONObject(rawJson)
            val arr = o.optJSONArray("earnedSlotIds")
            val earned = if (arr != null) {
                buildSet {
                    for (i in 0 until arr.length()) add(arr.getString(i))
                }
            } else {
                emptySet()
            }
            EagleBinderState(
                earnedSlotIds = earned,
                porMonthsCompleted = o.optInt("porMonthsCompleted", 0).coerceIn(0, 6),
                projectPhaseIndex = o.optInt("projectPhaseIndex", 0).coerceIn(0, PROJECT_PHASES.lastIndex),
                projectHoursLogged = o.optDouble("projectHoursLogged", 0.0).coerceAtLeast(0.0),
                projectTitle = o.optString("projectTitle", ""),
            )
        }.getOrDefault(EagleBinderState())
    }

    fun encode(state: EagleBinderState): String {
        val arr = JSONArray()
        state.earnedSlotIds.forEach { arr.put(it) }
        return JSONObject()
            .put("earnedSlotIds", arr)
            .put("porMonthsCompleted", state.porMonthsCompleted.coerceIn(0, 6))
            .put("projectPhaseIndex", state.projectPhaseIndex.coerceIn(0, PROJECT_PHASES.lastIndex))
            .put("projectHoursLogged", Math.round(state.projectHoursLogged * 10.0) / 10.0)
            .put("projectTitle", state.projectTitle.trim())
            .toString()
    }
}

// ============================================================================
// 6. OFFLINE OUTDOOR LOGS (CAMPING TENT/CABIN NIGHTS, HIKING MILES, SERVICE HRS)
// ============================================================================

data class ScoutOutdoorLogState(
    val tentNights: Int,
    val cabinNights: Int,
    val hikingMiles: Double,
    val serviceHours: Double,
    val conservationHours: Double,
    val recentEntries: List<String>,
) {
    val totalNights: Int get() = tentNights + cabinNights
    val oaCampingEligible: Boolean get() = tentNights >= 15
    val campingMbNightsProgress: Float get() = (tentNights / 20f).coerceIn(0f, 1f)
}

object OutdoorActivityLockerEngine {

    fun defaultFor(@Suppress("UNUSED_PARAMETER") scoutKey: String): ScoutOutdoorLogState =
        ScoutOutdoorLogState(
            tentNights = 0,
            cabinNights = 0,
            hikingMiles = 0.0,
            serviceHours = 0.0,
            conservationHours = 0.0,
            recentEntries = emptyList(),
        )

    fun parse(rawJson: String?, scoutKey: String): ScoutOutdoorLogState {
        val fallback = defaultFor(scoutKey)
        if (rawJson.isNullOrBlank()) return fallback
        return runCatching {
            val root = JSONObject(rawJson)
            val o = root.optJSONObject(scoutKey) ?: return fallback
            val arr = o.optJSONArray("recentEntries")
            val entries = if (arr != null) {
                buildList {
                    for (i in 0 until arr.length()) add(arr.getString(i))
                }
            } else {
                emptyList()
            }
            ScoutOutdoorLogState(
                tentNights = o.optInt("tentNights", 0).coerceAtLeast(0),
                cabinNights = o.optInt("cabinNights", 0).coerceAtLeast(0),
                hikingMiles = o.optDouble("hikingMiles", 0.0).coerceAtLeast(0.0),
                serviceHours = o.optDouble("serviceHours", 0.0).coerceAtLeast(0.0),
                conservationHours = o.optDouble("conservationHours", 0.0).coerceAtLeast(0.0),
                recentEntries = entries.take(6),
            )
        }.getOrDefault(fallback)
    }

    fun update(
        rawJson: String?,
        scoutKey: String,
        transform: (ScoutOutdoorLogState) -> ScoutOutdoorLogState,
    ): String {
        val root = runCatching {
            if (rawJson.isNullOrBlank()) JSONObject() else JSONObject(rawJson)
        }.getOrDefault(JSONObject())
        val updated = transform(parse(rawJson, scoutKey))
        val arr = JSONArray()
        updated.recentEntries.take(6).forEach { arr.put(it) }
        root.put(
            scoutKey,
            JSONObject()
                .put("tentNights", updated.tentNights)
                .put("cabinNights", updated.cabinNights)
                .put("hikingMiles", Math.round(updated.hikingMiles * 10.0) / 10.0)
                .put("serviceHours", Math.round(updated.serviceHours * 10.0) / 10.0)
                .put("conservationHours", Math.round(updated.conservationHours * 10.0) / 10.0)
                .put("recentEntries", arr)
        )
        return root.toString()
    }
}

// ============================================================================
// 7. FRONTIER DISTRICT "UNIT HEALTH PULSE RADAR" (COMMISSIONER TOOLS UPGRADE)
// ============================================================================

data class FrontierUnitPulse(
    val unitId: String,
    val unitName: String,
    val healthStatus: String, // GREEN | GOLD | RED
    val charterRenewalIso: String,
    val lastVisitIso: String,
    val unitLeaderName: String,
    val unitLeaderPhone: String,
    val committeeChairName: String,
    val corName: String,
    val focusNote: String,
) {
    fun daysToCharter(today: LocalDate = LocalDate.now()): Int =
        runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(charterRenewalIso)).toInt() }
            .getOrDefault(0)

    fun daysSinceVisit(today: LocalDate = LocalDate.now()): Int =
        runCatching { ChronoUnit.DAYS.between(LocalDate.parse(lastVisitIso), today).toInt().coerceAtLeast(0) }
            .getOrDefault(0)

    fun pulseScoreFraction(): Float = when (healthStatus) {
        "GREEN" -> 0.92f
        "GOLD" -> 0.62f
        else -> 0.32f
    }
}

object FrontierUnitHealthEngine {

    fun defaultUnits(): List<FrontierUnitPulse> = emptyList()

    fun parseUnits(rawJson: String?): List<FrontierUnitPulse> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            if (arr.length() == 0) return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        FrontierUnitPulse(
                            unitId = o.optString("unitId", "unit-$i"),
                            unitName = o.optString("unitName", "Frontier Unit"),
                            healthStatus = o.optString("healthStatus", "GREEN"),
                            charterRenewalIso = o.optString("charterRenewalIso", "2027-02-28"),
                            lastVisitIso = o.optString("lastVisitIso", LocalDate.now().toString()),
                            unitLeaderName = o.optString("unitLeaderName", "Unit Leader"),
                            unitLeaderPhone = o.optString("unitLeaderPhone", ""),
                            committeeChairName = o.optString("committeeChairName", "Committee Chair"),
                            corName = o.optString("corName", "COR"),
                            focusNote = o.optString("focusNote", ""),
                        )
                    )
                }
            }
        }.getOrDefault(defaultUnits())
    }

    fun encodeUnits(units: List<FrontierUnitPulse>): String {
        val arr = JSONArray()
        units.forEach { u ->
            arr.put(
                JSONObject()
                    .put("unitId", u.unitId)
                    .put("unitName", u.unitName)
                    .put("healthStatus", u.healthStatus)
                    .put("charterRenewalIso", u.charterRenewalIso)
                    .put("lastVisitIso", u.lastVisitIso)
                    .put("unitLeaderName", u.unitLeaderName)
                    .put("unitLeaderPhone", u.unitLeaderPhone)
                    .put("committeeChairName", u.committeeChairName)
                    .put("corName", u.corName)
                    .put("focusNote", u.focusNote)
            )
        }
        return arr.toString()
    }

    fun cycleHealth(status: String): String = when (status) {
        "GREEN" -> "GOLD"
        "GOLD" -> "RED"
        else -> "GREEN"
    }

    fun buildMyScoutingAssessmentSummary(unit: FrontierUnitPulse, today: LocalDate = LocalDate.now()): String {
        val healthWord = when (unit.healthStatus) {
            "GREEN" -> "Strong / Thriving (Green)"
            "GOLD" -> "Support Needed (Gold)"
            else -> "Priority Attention (Red)"
        }
        return buildString {
            appendLine("my.Scouting Commissioner Tools — Simple Unit Assessment")
            appendLine("Council: Hawk Mountain Council (#528) · District: Frontier District")
            appendLine("Unit: ${unit.unitName} · Assessment Date: $today")
            appendLine("Unit Health Pulse: $healthWord")
            appendLine("Charter Renewal Target: ${unit.charterRenewalIso} (${unit.daysToCharter(today)} days)")
            appendLine("Last Contact: ${unit.lastVisitIso} · Key-3: ${unit.unitLeaderName} / ${unit.committeeChairName} / ${unit.corName}")
            appendLine("Notes & Action Plan: ${unit.focusNote.ifBlank { "Routine unit contact completed; advancement and outdoor program active." }}")
            append("Logged by: Chad Geist, Frontier District Unit Commissioner")
        }
    }
}
