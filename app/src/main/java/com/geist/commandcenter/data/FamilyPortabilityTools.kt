package com.geist.commandcenter.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter

// ============================================================================
// 1. ROLE-BASED FAMILY PROFILES ("Who's Using Geist Command Center?")
// ============================================================================

enum class FamilyProfile(
    val id: String,
    val shortLabel: String,
    val badgeTitle: String,
    val subtitle: String,
    val isVaultOwner: Boolean,
    val defaultLaneId: String,
) {
    YOU(
        id = "you",
        shortLabel = "You",
        badgeTitle = "Full Command (Admin)",
        subtitle = "Travel CCMA · Frontier District · Full Private Vault & Family Hub",
        isVaultOwner = true,
        defaultLaneId = "all",
    ),
    ALYSSA(
        id = "alyssa",
        shortLabel = "Alyssa",
        badgeTitle = "Alyssa · Co-Captain Mode",
        subtitle = "Shared Family Plans · 2016 Kia Soul Garage · Kids' Sports & Today's Clinic Town",
        isVaultOwner = false,
        defaultLaneId = "alyssa",
    ),
    AUBREE(
        id = "aubree",
        shortLabel = "Aubree",
        badgeTitle = "Aubree · Star Scout, Softball & Band",
        subtitle = "Star-to-Life/Eagle Advancement · Softball · Marching Band & Checklist",
        isVaultOwner = false,
        defaultLaneId = "aubree",
    ),
    CHASE(
        id = "chase",
        shortLabel = "Chase",
        badgeTitle = "Chase · Scout Rank, Baseball & Football",
        subtitle = "Trail-to-First-Class Rank Tracker · Baseball Pitch Counter & BICYFL Football",
        isVaultOwner = false,
        defaultLaneId = "chase",
    ),
    DONNA(
        id = "donna",
        shortLabel = "Mom",
        badgeTitle = "Mom (Donna) · Simple Support View",
        subtitle = "Big-Button Grocery & Errand Requests · Upcoming Visits & Family Contacts",
        isVaultOwner = false,
        defaultLaneId = "donna",
    );

    companion object {
        fun fromId(raw: String?): FamilyProfile =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: YOU
    }
}

// ============================================================================
// 2. YOUTH SCOUTING AMERICA ADVANCEMENT CHECKLISTS (AUBREE & CHASE)
// ============================================================================

data class YouthAdvancementMilestone(
    val id: String,
    val rankTag: String,
    val title: String,
    val detail: String,
)

object YouthScoutAdvancement {
    val aubreeStarToEagleMilestones: List<YouthAdvancementMilestone> = listOf(
        YouthAdvancementMilestone(
            id = "aubree-life-1",
            rankTag = "Life Req 1",
            title = "Active in Troop for 6 Months as a Star Scout",
            detail = "Participate consistently in troop meetings, campouts, and service events.",
        ),
        YouthAdvancementMilestone(
            id = "aubree-life-2",
            rankTag = "Life Req 2",
            title = "Demonstrate Scout Spirit (Scout Oath & Scout Law)",
            detail = "Live the Scout Oath and Law daily at home, school, marching band, softball, and troop.",
        ),
        YouthAdvancementMilestone(
            id = "aubree-life-3",
            rankTag = "Life Req 3",
            title = "Earn 5 More Merit Badges (11 Total, incl. 7 Eagle-Required)",
            detail = "At least 3 of the 5 additional badges for Life must be from the Eagle-required list.",
        ),
        YouthAdvancementMilestone(
            id = "aubree-life-4",
            rankTag = "Life Req 4",
            title = "6 Hours Approved Service (incl. 3+ Hours Conservation)",
            detail = "Scoutmaster-approved service projects, with at least 3 hours conservation-related.",
        ),
        YouthAdvancementMilestone(
            id = "aubree-life-5",
            rankTag = "Life Req 5",
            title = "Serve 4 Months in a Troop Position of Responsibility",
            detail = "SPL, ASPL, Patrol Leader, Troop Guide, Scribe, Quartermaster, or approved role.",
        ),
        YouthAdvancementMilestone(
            id = "aubree-life-6",
            rankTag = "Life Req 6",
            title = "Use Teaching EDGE to Teach a Younger Scout",
            detail = "Explain, Demonstrate, Guide, and Enable a Tenderfoot/Second/First Class skill.",
        ),
        YouthAdvancementMilestone(
            id = "aubree-life-7",
            rankTag = "Life Req 7–8",
            title = "Complete Scoutmaster Conference & Life Board of Review",
            detail = "Schedule conference and troop committee Board of Review for Life Rank.",
        ),
        YouthAdvancementMilestone(
            id = "aubree-eagle-1",
            rankTag = "Eagle Prep",
            title = "Map Remaining Eagle-Required Merit Badges (14 Eagle / 21 Total)",
            detail = "Track multi-month badges early (Personal Fitness, Family Life, Personal Management).",
        ),
        YouthAdvancementMilestone(
            id = "aubree-eagle-2",
            rankTag = "Eagle Project",
            title = "Brainstorm Eagle Scout Service Project Beneficiary & Proposal",
            detail = "Download current Scouting America Eagle Scout Service Project Workbook after Life BOR.",
        ),
    )

    val chaseTrailToFirstClassMilestones: List<YouthAdvancementMilestone> = listOf(
        YouthAdvancementMilestone(
            id = "chase-scout-1",
            rankTag = "Scout",
            title = "Scout Oath, Scout Law, Motto, Slogan & Outdoor Code",
            detail = "Repeat from memory and explain their meaning in your own words.",
        ),
        YouthAdvancementMilestone(
            id = "chase-scout-2",
            rankTag = "Safety",
            title = "Personal Safety Awareness & Youth Protection Exercises",
            detail = "Complete the pamphlet exercises with a parent/guardian.",
        ),
        YouthAdvancementMilestone(
            id = "chase-scout-3",
            rankTag = "Knots & Woods",
            title = "Square Knot, Two Half-Hitches, Taut-Line Hitch & Pocketknife Safety",
            detail = "Whip and fuse rope ends and earn Totin' Chip / pocketknife safety pledge.",
        ),
        YouthAdvancementMilestone(
            id = "chase-tf-1",
            rankTag = "Tenderfoot",
            title = "Patrol Campout: Pitch Tent & Help Cook a Camp Meal",
            detail = "Sleep in a tent you helped pitch on a troop/patrol campout and assist with cooking.",
        ),
        YouthAdvancementMilestone(
            id = "chase-tf-2",
            rankTag = "Tenderfoot",
            title = "30-Day Physical Fitness Benchmark & Improvement Check",
            detail = "Record baseline push-ups, curl-ups, sit-and-reach, and 1-mile walk/run, then improve after 30 days.",
        ),
        YouthAdvancementMilestone(
            id = "chase-tf-3",
            rankTag = "First Aid",
            title = "Personal First-Aid Kit & Common Camp First Aid",
            detail = "Assemble personal hiking first-aid kit and demonstrate care for cuts, blisters, burns & bites.",
        ),
        YouthAdvancementMilestone(
            id = "chase-2c-1",
            rankTag = "Second Class",
            title = "Compass & Map 5-Mile Hike + Firem'n Chit Campfire",
            detail = "Use compass and map together on a 5-mile hike and safely prepare/light a cooking fire.",
        ),
        YouthAdvancementMilestone(
            id = "chase-2c-2",
            rankTag = "Aquatics",
            title = "Safe Swim Defense & Beginner/Swimmer Water Check",
            detail = "Demonstrate water rescue reaching/throwing methods and complete swim check.",
        ),
        YouthAdvancementMilestone(
            id = "chase-1c-1",
            rankTag = "First Class",
            title = "Patrol Menu Planning, Lashings & Scoutmaster Conference / BOR",
            detail = "Lead patrol camp meal menu/gear list, demonstrate lashings, and complete rank conference.",
        ),
    )

    fun parseDoneIds(pipeStr: String?): Set<String> =
        pipeStr.orEmpty().split("||").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun toggleDoneId(pipeStr: String?, id: String): String {
        val next = parseDoneIds(pipeStr).toMutableSet()
        if (!next.add(id)) next.remove(id)
        return next.joinToString("||")
    }
}

// ============================================================================
// 3. SHARED HOUSEHOLD & EMERGENCY "FRIDGE DOOR" BINDER
// ============================================================================

data class HouseholdBinderCardItem(
    val id: String,
    val category: String,
    val title: String,
    val detail: String,
)

object HouseholdBinderCatalog {
    fun defaultCards(): List<HouseholdBinderCardItem> = listOf(
        HouseholdBinderCardItem(
            id = "binder-kia-specs",
            category = "Garage",
            title = "2023 & 2016 Kia Soul Quick Specs",
            detail = "2023 Kia Soul: 0W-20 Full Synthetic · 33 PSI F/R · 5,000 mi oil interval.\nAlyssa's 2016 Kia Soul: 5W-20 · 33 PSI F/R · 5,000 mi oil interval.",
        ),
        HouseholdBinderCardItem(
            id = "binder-birdsboro-home",
            category = "Home (19508)",
            title = "Birdsboro House & Weekly Home Rhythm",
            detail = "Wed: Frontier Roundtable · Thu: Scouts Night · Fri: Rest Day · Sun: Family Day.\nAdd trash/recycling day, HVAC filter size, or guest Wi-Fi here.",
        ),
        HouseholdBinderCardItem(
            id = "binder-youth-contacts",
            category = "Kids & Troop",
            title = "Troop, Band, Softball, Baseball & BICYFL Contacts",
            detail = "Store Scoutmaster / Band Director / BICYFL & Diamond coach contacts and field locations here so both parents have them offline.",
        ),
        HouseholdBinderCardItem(
            id = "binder-donna-family",
            category = "Family Support",
            title = "Mom (Donna) Errands, Pharmacy & Emergency Notes",
            detail = "Preferred grocery/pharmacy notes, emergency contacts, and family sizes/gift reminders.",
        ),
    )

    fun parseCards(jsonStr: String?): List<HouseholdBinderCardItem> {
        if (jsonStr.isNullOrBlank()) return defaultCards()
        return runCatching {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<HouseholdBinderCardItem>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                if (id.isNotBlank() && title.isNotBlank()) {
                    list.add(
                        HouseholdBinderCardItem(
                            id = id,
                            category = o.optString("category", "Household"),
                            title = title,
                            detail = o.optString("detail"),
                        )
                    )
                }
            }
            if (list.isEmpty()) defaultCards() else list
        }.getOrDefault(defaultCards())
    }

    fun serializeCards(cards: List<HouseholdBinderCardItem>): String =
        JSONArray().apply {
            cards.forEach { c ->
                put(
                    JSONObject().apply {
                        put("id", c.id)
                        put("category", c.category)
                        put("title", c.title)
                        put("detail", c.detail)
                    }
                )
            }
        }.toString()
}

// ============================================================================
// 4. 1-TAP "HEADING HOME TO BIRDSBORO (19508) ETA" MESSAGE BUILDER
// ============================================================================

data class HeadingHomeEtaSummary(
    val clinicName: String,
    val driveMinutes: Int,
    val etaLabel12h: String,
    val smsBody: String,
)

object HeadingHomeEtaBuilder {
    private val fmt12 = DateTimeFormatter.ofPattern("h:mm a")

    fun build(clinic: ClinicEntity?, now: LocalTime = LocalTime.now()): HeadingHomeEtaSummary {
        val name = clinic?.name ?: "the clinic"
        val mins = (clinic?.estDriveMinutes ?: 25).coerceAtLeast(5)
        val eta = now.plusMinutes(mins.toLong()).format(fmt12)
        val msg = "Hey! Just wrapped up at Dermatology Partners $name — heading home to Birdsboro now. ETA ~$eta (~${mins}m drive)."
        return HeadingHomeEtaSummary(
            clinicName = name,
            driveMinutes = mins,
            etaLabel12h = eta,
            smsBody = msg,
        )
    }
}

// ============================================================================
// 5. PURE ZERO-DEPENDENCY OFFLINE QR CODE ENCODER (ISO/IEC 18004 Version 5-L)
//    37x37 matrix, 108 data codewords + 26 RS EC codewords (up to 106 UTF-8 bytes)
// ============================================================================

object QrMatrixEncoder {
    private const val SIZE = 37
    private const val DATA_CODEWORDS = 108
    private const val EC_CODEWORDS = 26
    private const val FORMAT_L_MASK_0 = 0x77C4 // BCH(15,5) for Level L (01) + Mask 0 (000)

    fun encode(content: String): Array<BooleanArray> {
        val raw = content.toByteArray(Charsets.UTF_8)
        val payload = if (raw.size <= 106) raw else raw.copyOf(106)

        // 1. Build 108 data codewords in Byte Mode (0100 + 8-bit length + bytes + 0000 + 0xEC/0x11)
        val bits = ArrayList<Int>(DATA_CODEWORDS * 8)
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }
        pushBits(0b0100, 4)
        pushBits(payload.size, 8)
        for (b in payload) {
            pushBits(b.toInt() and 0xFF, 8)
        }
        val remBits = DATA_CODEWORDS * 8 - bits.size
        pushBits(0, minOf(4, remBits))
        while (bits.size % 8 != 0) bits.add(0)

        val dataBytes = IntArray(DATA_CODEWORDS)
        for (i in 0 until bits.size / 8) {
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            dataBytes[i] = v
        }
        var padToggle = true
        for (i in (bits.size / 8) until DATA_CODEWORDS) {
            dataBytes[i] = if (padToggle) 0xEC else 0x11
            padToggle = !padToggle
        }

        // 2. Compute 26 Reed-Solomon EC codewords over GF(256) with primitive poly 0x11D
        val ecBytes = reedSolomonRemainder(dataBytes, EC_CODEWORDS)
        val allStreamBits = ArrayList<Int>((DATA_CODEWORDS + EC_CODEWORDS) * 8 + 7)
        for (cw in dataBytes) {
            for (i in 7 downTo 0) allStreamBits.add((cw ushr i) and 1)
        }
        for (cw in ecBytes) {
            for (i in 7 downTo 0) allStreamBits.add((cw ushr i) and 1)
        }
        repeat(7) { allStreamBits.add(0) } // 7 remainder bits for Version 5

        // 3. Place function patterns on 37x37 grid
        val modules = Array(SIZE) { BooleanArray(SIZE) }
        val isFunction = Array(SIZE) { BooleanArray(SIZE) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until SIZE && c in 0 until SIZE) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        fun placeFinder(topR: Int, leftC: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = topR + dr
                    val c = leftC + dc
                    if (r !in 0 until SIZE || c !in 0 until SIZE) continue
                    val inOuter = dr in 0..6 && dc in 0..6 && (dr == 0 || dr == 6 || dc == 0 || dc == 6)
                    val inCenter = dr in 2..4 && dc in 2..4
                    setFunc(r, c, inOuter || inCenter)
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(0, SIZE - 7)
        placeFinder(SIZE - 7, 0)

        // Version 5 alignment pattern centered at (30, 30)
        for (dr in -2..2) {
            for (dc in -2..2) {
                val dark = kotlin.math.max(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                setFunc(30 + dr, 30 + dc, dark)
            }
        }

        // Timing patterns on row 6 and col 6
        for (i in 8 until SIZE - 8) {
            if (!isFunction[6][i]) setFunc(6, i, i % 2 == 0)
            if (!isFunction[i][6]) setFunc(i, 6, i % 2 == 0)
        }

        // Dark module at (29, 8) and reserve format info areas
        setFunc(4 * 5 + 9, 8, true)
        for (i in 0..8) {
            if (!isFunction[8][i]) setFunc(8, i, false)
            if (!isFunction[i][8]) setFunc(i, 8, false)
        }
        for (i in 0..7) {
            if (!isFunction[8][SIZE - 1 - i]) setFunc(8, SIZE - 1 - i, false)
        }
        for (i in 0..6) {
            if (!isFunction[SIZE - 1 - i][8]) setFunc(SIZE - 1 - i, 8, false)
        }

        // 4. Zigzag data bit placement + Mask 0 ((r + c) % 2 == 0)
        var bitIdx = 0
        var upward = true
        var rightCol = SIZE - 1
        while (rightCol >= 1) {
            if (rightCol == 6) rightCol -= 1 // skip vertical timing column
            for (step in 0 until SIZE) {
                val r = if (upward) SIZE - 1 - step else step
                for (offset in 0..1) {
                    val c = rightCol - offset
                    if (!isFunction[r][c]) {
                        val rawDark = bitIdx < allStreamBits.size && allStreamBits[bitIdx] == 1
                        bitIdx++
                        val masked = if ((r + c) % 2 == 0) !rawDark else rawDark
                        modules[r][c] = masked
                    }
                }
            }
            upward = !upward
            rightCol -= 2
        }

        // 5. Write 15-bit BCH Format Info (0x77C4)
        fun fmtBit(posFromLsb: Int): Boolean = ((FORMAT_L_MASK_0 ushr posFromLsb) and 1) == 1
        val topLeftCoords = arrayOf(
            0 to 8, 1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8, 7 to 8, 8 to 8,
            8 to 7, 8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0,
        )
        for (bit in 0..14) {
            val (r, c) = topLeftCoords[bit]
            modules[r][c] = fmtBit(bit)
        }
        for (bit in 0..7) {
            modules[8][SIZE - 1 - bit] = fmtBit(bit)
        }
        for (bit in 8..14) {
            modules[SIZE - 15 + bit][8] = fmtBit(bit)
        }

        return modules
    }

    private fun reedSolomonRemainder(data: IntArray, degree: Int): IntArray {
        val exp = IntArray(512)
        val log = IntArray(256)
        var x = 1
        for (i in 0 until 255) {
            exp[i] = x
            log[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) exp[i] = exp[i - 255]
        fun mul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else exp[log[a] + log[b]]

        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = exp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor mul(poly[j], root)
            }
            poly = next
        }

        val rem = IntArray(degree)
        for (b in data) {
            val factor = b xor rem[0]
            for (k in 0 until degree - 1) rem[k] = rem[k + 1]
            rem[degree - 1] = 0
            for (j in 0 until degree) {
                rem[j] = rem[j] xor mul(poly[j + 1], factor)
            }
        }
        return rem
    }
}
