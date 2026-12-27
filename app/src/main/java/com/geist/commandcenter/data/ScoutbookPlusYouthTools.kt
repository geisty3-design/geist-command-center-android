package com.geist.commandcenter.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

// ============================================================================
// WAVE 11 (v3.6.0) — FULL SCOUTBOOK PLUS / INTERNET ADVANCEMENT 2.0 YOUTH SUITE
// For Aubree, Chase, & Family Scouts — 100% Offline, Pure Kotlin (Zero org.json
// dependency so 100% of codecs, Eagle 21-slot resolver, POR tenure math, Camping
// MB / OA night rules, and Scoutbook Plus CSV/Text Importer run in JVM JUnit
// AND share an identical JSON schema with Web PWA via Google Drive sync!).
// ============================================================================

data class BsaMeritBadgeCatalogEntry(
    val id: String,
    val name: String,
    val isEagleRequired: Boolean,
    val eagleGroup: String = "", // "" | "eprep-life" | "env-sust" | "swim-hike-cyc" | "single:<id>"
)

data class YouthRankRecord(
    val rankId: String,          // scout | tenderfoot | second-class | first-class | star | life | eagle | palm-bronze | palm-gold | palm-silver
    val status: String,          // "NOT_STARTED" | "IN_PROGRESS" | "EARNED" | "AWARDED"
    val smcDateIso: String = "", // Scoutmaster Conference date
    val earnedDateIso: String = "", // Board of Review date (official BSA advancement date!)
    val awardedDateIso: String = "", // Court of Honor date
    val notes: String = "",
)

data class YouthMeritBadgeRecord(
    val id: String,
    val badgeId: String,
    val badgeName: String,
    val isEagleRequired: Boolean,
    val status: String,           // "IN_PROGRESS" | "COMPLETED" | "AWARDED"
    val completedDateIso: String = "",
    val awardedDateIso: String = "",
    val counselorName: String = "",
    val notes: String = "",       // Partial reqs or notes
)

data class YouthLeadershipPositionRecord(
    val id: String,
    val positionTitle: String,
    val unitName: String = "",
    val patrolName: String = "",
    val startDateIso: String,
    val endDateIso: String = "",  // Blank = "Current / Active"
    val appliesToRank: String = "", // "Star" | "Life" | "Eagle" | ""
    val notes: String = "",
) {
    fun tenureDays(today: LocalDate = LocalDate.now()): Long {
        val start = runCatching { LocalDate.parse(startDateIso) }.getOrNull() ?: return 0L
        val end = if (endDateIso.isBlank()) {
            today
        } else {
            runCatching { LocalDate.parse(endDateIso) }.getOrDefault(today)
        }
        return (ChronoUnit.DAYS.between(start, end) + 1L).coerceAtLeast(0L)
    }

    fun tenureMonthsApprox(today: LocalDate = LocalDate.now()): Double =
        Math.round((tenureDays(today) / 30.4375) * 10.0) / 10.0
}

data class YouthCampingTripRecord(
    val id: String,
    val tripName: String,
    val location: String = "",
    val startDateIso: String,
    val endDateIso: String = "",
    val tentNights: Int = 1,
    val cabinNights: Int = 0,
    val isLongTermSummerCamp: Boolean = false,
    val notes: String = "",
) {
    val totalNights: Int get() = tentNights.coerceAtLeast(0) + cabinNights.coerceAtLeast(0)
}

data class YouthHikingRecord(
    val id: String,
    val trailName: String,
    val location: String = "",
    val dateIso: String,
    val miles: Double,
    val elevationGainFeet: Int = 0,
    val notes: String = "",
)

data class YouthServiceRecord(
    val id: String,
    val projectTitle: String,
    val organization: String = "",
    val dateIso: String,
    val hours: Double,
    val isConservation: Boolean = false,
    val isEagleProject: Boolean = false,
    val notes: String = "",
)

data class YouthSpecialAwardRecord(
    val id: String,
    val awardName: String,
    val category: String = "Award", // Totin/Firem'n | Outdoor | Training | Aquatics | Honor
    val earnedDateIso: String = "",
    val awardedDateIso: String = "",
    val notes: String = "",
)

data class ScoutbookYouthProfile(
    val scoutKey: String,        // "aubree" | "chase"
    val displayName: String,
    val bsaMemberId: String = "",
    val unitLabel: String = "",
    val patrolName: String = "",
    val dateJoinedIso: String = "",
    val swimClassification: String = "", // "" | "Non-Swimmer" | "Beginner" | "Swimmer"
    val swimTestDateIso: String = "",
    val oaStatus: String = "",           // "" | "Candidate" | "Ordeal" | "Brotherhood" | "Vigil"
    val oaLodgeName: String = "",
    val oaOrdealDateIso: String = "",
    val oaBrotherhoodDateIso: String = "",
    val eagleProjectTitle: String = "",
    val eagleProjectBeneficiary: String = "",
    val manualTentNightsAdjust: Int = 0,
    val manualCabinNightsAdjust: Int = 0,
    val manualSummerCampNightsAdjust: Int = 0,
    val manualHikingMilesAdjust: Double = 0.0,
    val manualServiceHoursAdjust: Double = 0.0,
    val manualConservationHoursAdjust: Double = 0.0,
    val manualLeadershipDaysAdjust: Int = 0,
    val ranks: List<YouthRankRecord> = emptyList(),
    val meritBadges: List<YouthMeritBadgeRecord> = emptyList(),
    val positions: List<YouthLeadershipPositionRecord> = emptyList(),
    val campingTrips: List<YouthCampingTripRecord> = emptyList(),
    val hikes: List<YouthHikingRecord> = emptyList(),
    val serviceProjects: List<YouthServiceRecord> = emptyList(),
    val awards: List<YouthSpecialAwardRecord> = emptyList(),
)

data class ScoutbookCalculatedAudit(
    val currentRankName: String,
    val currentRankEarnedIso: String,
    val nextRankName: String,
    val monthsInCurrentRank: Double,
    val completedBadgesCount: Int,
    val inProgressBadgesCount: Int,
    val eagleRequiredSlotsFilled: Int, // out of 14
    val electiveSlotsFilled: Int,      // out of 7 (includes overflow from alternative Eagle groups!)
    val totalBadgesTowardEagle21: Int, // out of 21
    val eaglePalmsEarnedPotential: Int, // every 5 completed badges beyond 21!
    val totalTentNights: Int,
    val totalCabinNights: Int,
    val totalCampingNights: Int,
    val campingMbQualifyingNights: Int, // out of 20 (caps long-term camp at 6 nights per BSA Camping MB Req 9a)
    val oaEligible15Nights: Boolean,
    val totalHikingMiles: Double,
    val totalServiceHours: Double,
    val totalConservationHours: Double,
    val totalEagleProjectHours: Double,
    val totalLeadershipDays: Long,
    val totalLeadershipMonths: Double,
    val activePositionLabel: String,
    val needsAwardingAtNextCoh: List<String>, // Ranks, Badges, & Awards earned but not yet awarded!
    val shortTermTentNights: Int = 0,
    val summerCampTentNights: Int = 0,
)

object ScoutbookPlusYouthEngine {

    const val SETTINGS_KEY_PROFILES_JSON = "scoutbookPlusYouthProfilesJson"

    fun settingsKeyFor(scoutKey: String): String = "scoutbookPlus_${scoutKey.lowercase(Locale.US)}_json"

    data class RankCatalogSpec(
        val rankId: String,
        val rankName: String,
        val emoji: String,
        val tenureMonthsRequired: Int, // 0 for Scout..First Class, 4 for Star, 6 for Life & Eagle
    )

    val RANK_SPECS: List<RankCatalogSpec> = listOf(
        RankCatalogSpec("scout", "Scout", "⚜️", 0),
        RankCatalogSpec("tenderfoot", "Tenderfoot", "🏕️", 0),
        RankCatalogSpec("second-class", "Second Class", "🧭", 0),
        RankCatalogSpec("first-class", "First Class", "🦅", 0),
        RankCatalogSpec("star", "Star", "⭐", 4),
        RankCatalogSpec("life", "Life", "❤️", 6),
        RankCatalogSpec("eagle", "Eagle Scout", "🏅", 6),
        RankCatalogSpec("palm-bronze", "Eagle Palm (Bronze)", "🥉", 0),
        RankCatalogSpec("palm-gold", "Eagle Palm (Gold)", "🥇", 0),
        RankCatalogSpec("palm-silver", "Eagle Palm (Silver)", "🥈", 0),
    )

    val QUALIFYING_POSITIONS: List<Pair<String, Boolean>> = listOf(
        // Pair(Position Title, Qualifies for Eagle Rank too — Bugler qualifies for Star/Life only)
        "Senior Patrol Leader (SPL)" to true,
        "Assistant Senior Patrol Leader (ASPL)" to true,
        "Patrol Leader" to true,
        "Troop Guide" to true,
        "Quartermaster" to true,
        "Scribe" to true,
        "Den Chief" to true,
        "Chaplain Aide" to true,
        "Historian" to true,
        "Instructor" to true,
        "Librarian" to true,
        "Webmaster" to true,
        "Outdoor Ethics Guide" to true,
        "Order of the Arrow Troop Representative" to true,
        "Junior Assistant Scoutmaster (JASM)" to true,
        "Bugler (Star/Life Only)" to false,
        "Assistant Patrol Leader (Patrol Role)" to false,
    )

    val COMMON_AWARD_PRESETS: List<Pair<String, String>> = listOf(
        "Totin' Chip" to "Woods Tools",
        "Firem'n Chit" to "Woods Tools",
        "Cyber Chip / Digital Safety" to "Safety",
        "Paul Bunyan Woodsman" to "Woods Tools",
        "Mile Swim BSA" to "Aquatics",
        "BSA Lifeguard" to "Aquatics",
        "Snorkeling BSA" to "Aquatics",
        "Kayaking BSA" to "Aquatics",
        "50-Miler Award" to "High Adventure",
        "Historic Trails Award" to "Outdoor",
        "World Conservation Award" to "Conservation",
        "National Outdoor Award — Camping" to "National Outdoor",
        "National Outdoor Award — Hiking" to "National Outdoor",
        "National Outdoor Award — Aquatics" to "National Outdoor",
        "National Outdoor Award — Conservation" to "National Outdoor",
        "NYLT (National Youth Leadership Training)" to "Leadership",
        "Den Chief Service Award" to "Leadership",
        "Interpreter Strip" to "Honor",
        "Religious Emblem" to "Faith",
        "Recruiter Strip" to "Service",
    )

    // Complete Official Scouting America Merit Badge Library (Eagle-Required + Electives)
    val ALL_BSA_MERIT_BADGES: List<BsaMeritBadgeCatalogEntry> = listOf(
        // 14 Eagle-Required Tracks (18 total badges counting alternatives)
        BsaMeritBadgeCatalogEntry("camping", "Camping", true, "single:camping"),
        BsaMeritBadgeCatalogEntry("cit-community", "Citizenship in the Community", true, "single:cit-community"),
        BsaMeritBadgeCatalogEntry("cit-nation", "Citizenship in the Nation", true, "single:cit-nation"),
        BsaMeritBadgeCatalogEntry("cit-society", "Citizenship in Society", true, "single:cit-society"),
        BsaMeritBadgeCatalogEntry("cit-world", "Citizenship in the World", true, "single:cit-world"),
        BsaMeritBadgeCatalogEntry("communication", "Communication", true, "single:communication"),
        BsaMeritBadgeCatalogEntry("cooking", "Cooking", true, "single:cooking"),
        BsaMeritBadgeCatalogEntry("cycling", "Cycling", true, "swim-hike-cyc"),
        BsaMeritBadgeCatalogEntry("emergency-preparedness", "Emergency Preparedness", true, "eprep-life"),
        BsaMeritBadgeCatalogEntry("environmental-science", "Environmental Science", true, "env-sust"),
        BsaMeritBadgeCatalogEntry("family-life", "Family Life", true, "single:family-life"),
        BsaMeritBadgeCatalogEntry("first-aid", "First Aid", true, "single:first-aid"),
        BsaMeritBadgeCatalogEntry("hiking", "Hiking", true, "swim-hike-cyc"),
        BsaMeritBadgeCatalogEntry("lifesaving", "Lifesaving", true, "eprep-life"),
        BsaMeritBadgeCatalogEntry("personal-fitness", "Personal Fitness", true, "single:personal-fitness"),
        BsaMeritBadgeCatalogEntry("personal-management", "Personal Management", true, "single:personal-management"),
        BsaMeritBadgeCatalogEntry("sustainability", "Sustainability", true, "env-sust"),
        BsaMeritBadgeCatalogEntry("swimming", "Swimming", true, "swim-hike-cyc"),
        // Official Elective Merit Badges (A–Z)
        BsaMeritBadgeCatalogEntry("american-business", "American Business", false),
        BsaMeritBadgeCatalogEntry("american-cultures", "American Cultures", false),
        BsaMeritBadgeCatalogEntry("american-heritage", "American Heritage", false),
        BsaMeritBadgeCatalogEntry("american-labor", "American Labor", false),
        BsaMeritBadgeCatalogEntry("animal-science", "Animal Science", false),
        BsaMeritBadgeCatalogEntry("animation", "Animation", false),
        BsaMeritBadgeCatalogEntry("archaeology", "Archaeology", false),
        BsaMeritBadgeCatalogEntry("archery", "Archery", false),
        BsaMeritBadgeCatalogEntry("architecture", "Architecture", false),
        BsaMeritBadgeCatalogEntry("art", "Art", false),
        BsaMeritBadgeCatalogEntry("artificial-intelligence", "Artificial Intelligence", false),
        BsaMeritBadgeCatalogEntry("astronomy", "Astronomy", false),
        BsaMeritBadgeCatalogEntry("athletics", "Athletics", false),
        BsaMeritBadgeCatalogEntry("automotive-maintenance", "Automotive Maintenance", false),
        BsaMeritBadgeCatalogEntry("aviation", "Aviation", false),
        BsaMeritBadgeCatalogEntry("backpacking", "Backpacking", false),
        BsaMeritBadgeCatalogEntry("basketry", "Basketry", false),
        BsaMeritBadgeCatalogEntry("bird-study", "Bird Study", false),
        BsaMeritBadgeCatalogEntry("bugling", "Bugling", false),
        BsaMeritBadgeCatalogEntry("canoeing", "Canoeing", false),
        BsaMeritBadgeCatalogEntry("chemistry", "Chemistry", false),
        BsaMeritBadgeCatalogEntry("chess", "Chess", false),
        BsaMeritBadgeCatalogEntry("climbing", "Climbing", false),
        BsaMeritBadgeCatalogEntry("coin-collecting", "Coin Collecting", false),
        BsaMeritBadgeCatalogEntry("collections", "Collections", false),
        BsaMeritBadgeCatalogEntry("competitive-gaming", "Competitive Gaming", false),
        BsaMeritBadgeCatalogEntry("composite-materials", "Composite Materials", false),
        BsaMeritBadgeCatalogEntry("crime-prevention", "Crime Prevention", false),
        BsaMeritBadgeCatalogEntry("cybersecurity", "Cybersecurity", false),
        BsaMeritBadgeCatalogEntry("dentistry", "Dentistry", false),
        BsaMeritBadgeCatalogEntry("digital-technology", "Digital Technology", false),
        BsaMeritBadgeCatalogEntry("disabilities-awareness", "Disabilities Awareness", false),
        BsaMeritBadgeCatalogEntry("dog-care", "Dog Care", false),
        BsaMeritBadgeCatalogEntry("drafting", "Drafting", false),
        BsaMeritBadgeCatalogEntry("electricity", "Electricity", false),
        BsaMeritBadgeCatalogEntry("electronics", "Electronics", false),
        BsaMeritBadgeCatalogEntry("energy", "Energy", false),
        BsaMeritBadgeCatalogEntry("engineering", "Engineering", false),
        BsaMeritBadgeCatalogEntry("entrepreneurship", "Entrepreneurship", false),
        BsaMeritBadgeCatalogEntry("exploration", "Exploration", false),
        BsaMeritBadgeCatalogEntry("farm-mechanics", "Farm Mechanics", false),
        BsaMeritBadgeCatalogEntry("fingerprinting", "Fingerprinting", false),
        BsaMeritBadgeCatalogEntry("fire-safety", "Fire Safety", false),
        BsaMeritBadgeCatalogEntry("fish-and-wildlife-management", "Fish and Wildlife Management", false),
        BsaMeritBadgeCatalogEntry("fishing", "Fishing", false),
        BsaMeritBadgeCatalogEntry("fly-fishing", "Fly-Fishing", false),
        BsaMeritBadgeCatalogEntry("forestry", "Forestry", false),
        BsaMeritBadgeCatalogEntry("game-design", "Game Design", false),
        BsaMeritBadgeCatalogEntry("gardening", "Gardening", false),
        BsaMeritBadgeCatalogEntry("genealogy", "Genealogy", false),
        BsaMeritBadgeCatalogEntry("geocaching", "Geocaching", false),
        BsaMeritBadgeCatalogEntry("geology", "Geology", false),
        BsaMeritBadgeCatalogEntry("golf", "Golf", false),
        BsaMeritBadgeCatalogEntry("graphic-arts", "Graphic Arts", false),
        BsaMeritBadgeCatalogEntry("healthcare-professions", "Healthcare Professions", false),
        BsaMeritBadgeCatalogEntry("home-repairs", "Home Repairs", false),
        BsaMeritBadgeCatalogEntry("horsemanship", "Horsemanship", false),
        BsaMeritBadgeCatalogEntry("indian-lore", "Indian Lore", false),
        BsaMeritBadgeCatalogEntry("insect-study", "Insect Study", false),
        BsaMeritBadgeCatalogEntry("inventing", "Inventing", false),
        BsaMeritBadgeCatalogEntry("journalism", "Journalism", false),
        BsaMeritBadgeCatalogEntry("kayaking", "Kayaking", false),
        BsaMeritBadgeCatalogEntry("landscape-architecture", "Landscape Architecture", false),
        BsaMeritBadgeCatalogEntry("law", "Law", false),
        BsaMeritBadgeCatalogEntry("leatherwork", "Leatherwork", false),
        BsaMeritBadgeCatalogEntry("mammal-study", "Mammal Study", false),
        BsaMeritBadgeCatalogEntry("metalwork", "Metalwork", false),
        BsaMeritBadgeCatalogEntry("mining-in-society", "Mining in Society", false),
        BsaMeritBadgeCatalogEntry("model-design-and-building", "Model Design and Building", false),
        BsaMeritBadgeCatalogEntry("motorboating", "Motorboating", false),
        BsaMeritBadgeCatalogEntry("moviemaking", "Moviemaking", false),
        BsaMeritBadgeCatalogEntry("multisport", "Multisport", false),
        BsaMeritBadgeCatalogEntry("music", "Music", false),
        BsaMeritBadgeCatalogEntry("nature", "Nature", false),
        BsaMeritBadgeCatalogEntry("nuclear-science", "Nuclear Science", false),
        BsaMeritBadgeCatalogEntry("oceanography", "Oceanography", false),
        BsaMeritBadgeCatalogEntry("orienteering", "Orienteering", false),
        BsaMeritBadgeCatalogEntry("painting", "Painting", false),
        BsaMeritBadgeCatalogEntry("pets", "Pets", false),
        BsaMeritBadgeCatalogEntry("photography", "Photography", false),
        BsaMeritBadgeCatalogEntry("pioneering", "Pioneering", false),
        BsaMeritBadgeCatalogEntry("plant-science", "Plant Science", false),
        BsaMeritBadgeCatalogEntry("plumbing", "Plumbing", false),
        BsaMeritBadgeCatalogEntry("pottery", "Pottery", false),
        BsaMeritBadgeCatalogEntry("programming", "Programming", false),
        BsaMeritBadgeCatalogEntry("public-health", "Public Health", false),
        BsaMeritBadgeCatalogEntry("public-speaking", "Public Speaking", false),
        BsaMeritBadgeCatalogEntry("pulp-and-paper", "Pulp and Paper", false),
        BsaMeritBadgeCatalogEntry("radio", "Radio", false),
        BsaMeritBadgeCatalogEntry("railroading", "Railroading", false),
        BsaMeritBadgeCatalogEntry("reading", "Reading", false),
        BsaMeritBadgeCatalogEntry("reptile-and-amphibian-study", "Reptile and Amphibian Study", false),
        BsaMeritBadgeCatalogEntry("rifle-shooting", "Rifle Shooting", false),
        BsaMeritBadgeCatalogEntry("robotics", "Robotics", false),
        BsaMeritBadgeCatalogEntry("rowing", "Rowing", false),
        BsaMeritBadgeCatalogEntry("safety", "Safety", false),
        BsaMeritBadgeCatalogEntry("salesmanship", "Salesmanship", false),
        BsaMeritBadgeCatalogEntry("scholarship", "Scholarship", false),
        BsaMeritBadgeCatalogEntry("scouting-heritage", "Scouting Heritage", false),
        BsaMeritBadgeCatalogEntry("scuba-diving", "Scuba Diving", false),
        BsaMeritBadgeCatalogEntry("sculpture", "Sculpture", false),
        BsaMeritBadgeCatalogEntry("search-and-rescue", "Search and Rescue", false),
        BsaMeritBadgeCatalogEntry("shotgun-shooting", "Shotgun Shooting", false),
        BsaMeritBadgeCatalogEntry("igns-signals-and-codes", "Signs, Signals, and Codes", false),
        BsaMeritBadgeCatalogEntry("skating", "Skating", false),
        BsaMeritBadgeCatalogEntry("small-boat-sailing", "Small-Boat Sailing", false),
        BsaMeritBadgeCatalogEntry("snow-sports", "Snow Sports", false),
        BsaMeritBadgeCatalogEntry("soil-and-water-conservation", "Soil and Water Conservation", false),
        BsaMeritBadgeCatalogEntry("space-exploration", "Space Exploration", false),
        BsaMeritBadgeCatalogEntry("sports", "Sports", false),
        BsaMeritBadgeCatalogEntry("stamp-collecting", "Stamp Collecting", false),
        BsaMeritBadgeCatalogEntry("surveying", "Surveying", false),
        BsaMeritBadgeCatalogEntry("textile", "Textile", false),
        BsaMeritBadgeCatalogEntry("theater", "Theater", false),
        BsaMeritBadgeCatalogEntry("traffic-safety", "Traffic Safety", false),
        BsaMeritBadgeCatalogEntry("truck-transportation", "Truck Transportation", false),
        BsaMeritBadgeCatalogEntry("veterinary-medicine", "Veterinary Medicine", false),
        BsaMeritBadgeCatalogEntry("water-sports", "Water Sports", false),
        BsaMeritBadgeCatalogEntry("weather", "Weather", false),
        BsaMeritBadgeCatalogEntry("welding", "Welding", false),
        BsaMeritBadgeCatalogEntry("whitewater", "Whitewater", false),
        BsaMeritBadgeCatalogEntry("wilderness-survival", "Wilderness Survival", false),
        BsaMeritBadgeCatalogEntry("wood-carving", "Wood Carving", false),
        BsaMeritBadgeCatalogEntry("woodwork", "Woodwork", false),
    )

    private val badgeById = ALL_BSA_MERIT_BADGES.associateBy { it.id }

    fun findCatalogBadgeByNameOrId(query: String): BsaMeritBadgeCatalogEntry? {
        val norm = query.trim().lowercase(Locale.US)
            .replace("&", "and")
            .replace(Regex("""\s+merit\s+badge$"""), "")
            .trim()
        if (norm.isBlank()) return null
        badgeById[norm]?.let { return it }
        return ALL_BSA_MERIT_BADGES.firstOrNull {
            it.name.lowercase(Locale.US) == norm ||
                it.id == norm.replace(Regex("""[^a-z0-9]+"""), "-").trim('-')
        } ?: ALL_BSA_MERIT_BADGES.firstOrNull {
            it.name.lowercase(Locale.US).startsWith(norm) && norm.length >= 4
        }
    }

    fun emptyProfileFor(scoutKey: String): ScoutbookYouthProfile {
        val key = scoutKey.lowercase(Locale.US)
        val display = when (key) {
            "aubree" -> "Aubree"
            "chase" -> "Chase"
            else -> scoutKey.replaceFirstChar { it.uppercase() }
        }
        return ScoutbookYouthProfile(
            scoutKey = key,
            displayName = display,
        )
    }

    // ========================================================================
    // AUDIT & EAGLE APPLICATION / OA / CAMPING MB CALCULATOR
    // ========================================================================

    fun calculateAudit(
        profile: ScoutbookYouthProfile,
        today: LocalDate = LocalDate.now(),
    ): ScoutbookCalculatedAudit {
        val rankMap = profile.ranks.associateBy { it.rankId }
        val mainRanks = RANK_SPECS.take(7) // Scout..Eagle

        var highestEarnedSpec: RankCatalogSpec? = null
        var highestEarnedDate = ""
        for (spec in mainRanks) {
            val rec = rankMap[spec.rankId]
            if (rec != null && (rec.status == "EARNED" || rec.status == "AWARDED" || rec.earnedDateIso.isNotBlank())) {
                highestEarnedSpec = spec
                highestEarnedDate = rec.earnedDateIso.ifBlank { rec.awardedDateIso }
            }
        }

        val currentRankName = highestEarnedSpec?.rankName ?: "Joining / Unranked"
        val nextRankSpec = if (highestEarnedSpec == null) {
            mainRanks.first()
        } else {
            val idx = mainRanks.indexOfFirst { it.rankId == highestEarnedSpec.rankId }
            if (idx + 1 < mainRanks.size) mainRanks[idx + 1] else null
        }
        val nextRankName = nextRankSpec?.rankName ?: "Eagle Palms"

        val monthsInRank = if (highestEarnedDate.isNotBlank()) {
            runCatching {
                val d = LocalDate.parse(highestEarnedDate)
                val days = ChronoUnit.DAYS.between(d, today).coerceAtLeast(0L)
                Math.round((days / 30.4375) * 10.0) / 10.0
            }.getOrDefault(0.0)
        } else 0.0

        // Merit Badge & Exact BSA Eagle 21-Slot Allocation:
        // If a Scout earns BOTH Emergency Preparedness AND Lifesaving, 1 fills the Eagle group
        // and the 2nd automatically counts as an Elective! Same for Enviro/Sustainability & Swim/Hike/Cycle!
        val completedBadges = profile.meritBadges.filter {
            it.status == "COMPLETED" || it.status == "AWARDED"
        }
        val inProgressBadges = profile.meritBadges.count { it.status == "IN_PROGRESS" }

        val filledEagleGroups = HashSet<String>()
        var eagleSlotsFilled = 0
        var electiveCount = 0

        for (mb in completedBadges) {
            val cat = badgeById[mb.badgeId] ?: findCatalogBadgeByNameOrId(mb.badgeName)
            val group = when {
                cat != null && cat.isEagleRequired -> cat.eagleGroup.ifBlank { "single:${cat.id}" }
                mb.isEagleRequired -> "single:${mb.badgeId}"
                else -> ""
            }
            if (group.isNotBlank() && filledEagleGroups.add(group) && eagleSlotsFilled < 14) {
                eagleSlotsFilled++
            } else {
                electiveCount++
            }
        }

        val totalToward21 = (eagleSlotsFilled.coerceAtMost(14) + electiveCount.coerceAtMost(7)).coerceAtMost(21)
        val palmsPotential = if (completedBadges.size > 21) (completedBadges.size - 21) / 5 else 0

        // Camping Nights: BSA Camping MB Req 9a allows up to 6 nights from ONE long-term camp + short-term tent nights
        val tripShortTermTent = profile.campingTrips
            .filter { !it.isLongTermSummerCamp }
            .sumOf { it.tentNights.coerceAtLeast(0) }
        val tripSummerCampTent = profile.campingTrips
            .filter { it.isLongTermSummerCamp }
            .sumOf { it.tentNights.coerceAtLeast(0) }
        val tripCabinNights = profile.campingTrips.sumOf { it.cabinNights.coerceAtLeast(0) }

        val shortTermTent = (tripShortTermTent + profile.manualTentNightsAdjust).coerceAtLeast(0)
        val summerCampTent = (tripSummerCampTent + profile.manualSummerCampNightsAdjust).coerceAtLeast(0)
        val tentNights = shortTermTent + summerCampTent
        val cabinNights = (tripCabinNights + profile.manualCabinNightsAdjust).coerceAtLeast(0)

        val bestTripLongTerm = profile.campingTrips
            .filter { it.isLongTermSummerCamp }
            .maxOfOrNull { it.tentNights.coerceAtLeast(0).coerceAtMost(6) } ?: 0
        val bestLongTermCampNights = maxOf(bestTripLongTerm, summerCampTent.coerceAtMost(6)).coerceAtMost(6)
        val campingMbNights = shortTermTent + bestLongTermCampNights

        // OA Eligibility: 15+ camping nights within last 2 years including 1 long-term camp of 5+ nights
        val twoYearsAgoIso = today.minusYears(2).toString()
        val recentTrips = profile.campingTrips.filter { it.startDateIso >= twoYearsAgoIso || it.startDateIso.isBlank() }
        val hasLongTerm5Plus = recentTrips.any { it.isLongTermSummerCamp && it.totalNights >= 5 } || summerCampTent >= 5
        val recentShortTerm = (recentTrips.filter { !it.isLongTermSummerCamp }.sumOf { it.tentNights.coerceAtLeast(0) } + profile.manualTentNightsAdjust).coerceAtLeast(0)
        val oaEligible = hasLongTerm5Plus && (recentShortTerm + 5) >= 15

        val hikingMi = round1((profile.hikes.sumOf { it.miles.coerceAtLeast(0.0) } + profile.manualHikingMilesAdjust).coerceAtLeast(0.0))
        val serviceHrs = round1((profile.serviceProjects.sumOf { it.hours.coerceAtLeast(0.0) } + profile.manualServiceHoursAdjust).coerceAtLeast(0.0))
        val conservationHrs = round1((profile.serviceProjects.filter { it.isConservation }.sumOf { it.hours.coerceAtLeast(0.0) } + profile.manualConservationHoursAdjust).coerceAtLeast(0.0))
        val eagleProjHrs = round1(profile.serviceProjects.filter { it.isEagleProject }.sumOf { it.hours.coerceAtLeast(0.0) })

        val totalPorDays = (profile.positions.sumOf { it.tenureDays(today) } + profile.manualLeadershipDaysAdjust.toLong()).coerceAtLeast(0L)
        val totalPorMonths = Math.round((totalPorDays / 30.4375) * 10.0) / 10.0
        val activePor = profile.positions.firstOrNull { it.endDateIso.isBlank() }?.positionTitle ?: "None active"

        // "Needs Purchasing / Needs Awarding at Next Court of Honor" list (just like Scoutbook Plus!)
        val needsCoh = ArrayList<String>()
        for (r in profile.ranks) {
            if (r.status == "EARNED" && r.awardedDateIso.isBlank()) {
                val specName = RANK_SPECS.firstOrNull { it.rankId == r.rankId }?.rankName ?: r.rankId
                needsCoh.add("Rank: $specName (${r.earnedDateIso.ifBlank { "Earned" }})")
            }
        }
        for (mb in profile.meritBadges) {
            if (mb.status == "COMPLETED" && mb.awardedDateIso.isBlank()) {
                needsCoh.add("MB: ${mb.badgeName}")
            }
        }
        for (aw in profile.awards) {
            if (aw.earnedDateIso.isNotBlank() && aw.awardedDateIso.isBlank()) {
                needsCoh.add("Award: ${aw.awardName}")
            }
        }

        return ScoutbookCalculatedAudit(
            currentRankName = currentRankName,
            currentRankEarnedIso = highestEarnedDate,
            nextRankName = nextRankName,
            monthsInCurrentRank = monthsInRank,
            completedBadgesCount = completedBadges.size,
            inProgressBadgesCount = inProgressBadges,
            eagleRequiredSlotsFilled = eagleSlotsFilled,
            electiveSlotsFilled = electiveCount,
            totalBadgesTowardEagle21 = totalToward21,
            eaglePalmsEarnedPotential = palmsPotential,
            totalTentNights = tentNights,
            totalCabinNights = cabinNights,
            totalCampingNights = tentNights + cabinNights,
            campingMbQualifyingNights = campingMbNights,
            oaEligible15Nights = oaEligible,
            totalHikingMiles = hikingMi,
            totalServiceHours = serviceHrs,
            totalConservationHours = conservationHrs,
            totalEagleProjectHours = eagleProjHrs,
            totalLeadershipDays = totalPorDays,
            totalLeadershipMonths = totalPorMonths,
            activePositionLabel = activePor,
            needsAwardingAtNextCoh = needsCoh,
            shortTermTentNights = shortTermTent,
            summerCampTentNights = summerCampTent,
        )
    }

    /**
     * Sets an exact overall total for any youth Scouting metric so parents/Scouts can add, subtract,
     * or enter an overall baseline directly without having to recreate years of individual trips.
     */
    fun setExactOverallMetric(
        profile: ScoutbookYouthProfile,
        metric: String, // "short_tent"|"tent_nights" | "summer_camp"|"summer_camp_nights" | "cabin"|"cabin_nights" | "hiking"|"hiking_miles" | "service"|"service_hours" | "conservation"|"conservation_hours" | "leadership_days"
        targetValue: Double,
        today: LocalDate = LocalDate.now(),
    ): ScoutbookYouthProfile {
        val clamped = targetValue.coerceAtLeast(0.0)
        return when (metric) {
            "short_tent", "tent_nights" -> {
                val tripSum = profile.campingTrips.filter { !it.isLongTermSummerCamp }.sumOf { it.tentNights.coerceAtLeast(0) }
                profile.copy(manualTentNightsAdjust = clamped.toInt() - tripSum)
            }
            "summer_camp", "summer_camp_nights" -> {
                val tripSum = profile.campingTrips.filter { it.isLongTermSummerCamp }.sumOf { it.tentNights.coerceAtLeast(0) }
                profile.copy(manualSummerCampNightsAdjust = clamped.toInt() - tripSum)
            }
            "cabin", "cabin_nights" -> {
                val tripSum = profile.campingTrips.sumOf { it.cabinNights.coerceAtLeast(0) }
                profile.copy(manualCabinNightsAdjust = clamped.toInt() - tripSum)
            }
            "hiking", "hiking_miles" -> {
                val tripSum = profile.hikes.sumOf { it.miles.coerceAtLeast(0.0) }
                profile.copy(manualHikingMilesAdjust = round1(clamped - tripSum))
            }
            "service", "service_hours" -> {
                val tripSum = profile.serviceProjects.sumOf { it.hours.coerceAtLeast(0.0) }
                profile.copy(manualServiceHoursAdjust = round1(clamped - tripSum))
            }
            "conservation", "conservation_hours" -> {
                val tripSum = profile.serviceProjects.filter { it.isConservation }.sumOf { it.hours.coerceAtLeast(0.0) }
                profile.copy(manualConservationHoursAdjust = round1(clamped - tripSum))
            }
            "leadership_days" -> {
                val tripSum = profile.positions.sumOf { it.tenureDays(today) }.toInt()
                profile.copy(manualLeadershipDaysAdjust = clamped.toInt() - tripSum)
            }
            else -> profile
        }
    }

    fun adjustOverallMetricDelta(
        profile: ScoutbookYouthProfile,
        metric: String,
        delta: Double,
        today: LocalDate = LocalDate.now(),
    ): ScoutbookYouthProfile {
        val audit = calculateAudit(profile, today)
        val current = when (metric) {
            "short_tent", "tent_nights" -> audit.shortTermTentNights.toDouble()
            "summer_camp", "summer_camp_nights" -> audit.summerCampTentNights.toDouble()
            "cabin", "cabin_nights" -> audit.totalCabinNights.toDouble()
            "hiking", "hiking_miles" -> audit.totalHikingMiles
            "service", "service_hours" -> audit.totalServiceHours
            "conservation", "conservation_hours" -> audit.totalConservationHours
            "leadership_days" -> audit.totalLeadershipDays.toDouble()
            else -> 0.0
        }
        return setExactOverallMetric(profile, metric, (current + delta).coerceAtLeast(0.0), today)
    }

    // ========================================================================
    // PURE-KOTLIN JSON CODEC (100% JVM JUNIT + WEB PWA JSON.parse COMPATIBLE)
    // ========================================================================

    fun encodeProfileJson(p: ScoutbookYouthProfile): String {
        val ranksJson = p.ranks.joinToString(",", "[", "]") { r ->
            "{\"rankId\":\"${Wave10JsonCodec.esc(r.rankId)}\"," +
                "\"status\":\"${Wave10JsonCodec.esc(r.status)}\"," +
                "\"smcDateIso\":\"${Wave10JsonCodec.esc(r.smcDateIso)}\"," +
                "\"earnedDateIso\":\"${Wave10JsonCodec.esc(r.earnedDateIso)}\"," +
                "\"awardedDateIso\":\"${Wave10JsonCodec.esc(r.awardedDateIso)}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(r.notes)}\"}"
        }
        val mbJson = p.meritBadges.joinToString(",", "[", "]") { m ->
            "{\"id\":\"${Wave10JsonCodec.esc(m.id)}\"," +
                "\"badgeId\":\"${Wave10JsonCodec.esc(m.badgeId)}\"," +
                "\"badgeName\":\"${Wave10JsonCodec.esc(m.badgeName)}\"," +
                "\"isEagleRequired\":${m.isEagleRequired}," +
                "\"status\":\"${Wave10JsonCodec.esc(m.status)}\"," +
                "\"completedDateIso\":\"${Wave10JsonCodec.esc(m.completedDateIso)}\"," +
                "\"awardedDateIso\":\"${Wave10JsonCodec.esc(m.awardedDateIso)}\"," +
                "\"counselorName\":\"${Wave10JsonCodec.esc(m.counselorName)}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(m.notes)}\"}"
        }
        val posJson = p.positions.joinToString(",", "[", "]") { pos ->
            "{\"id\":\"${Wave10JsonCodec.esc(pos.id)}\"," +
                "\"positionTitle\":\"${Wave10JsonCodec.esc(pos.positionTitle)}\"," +
                "\"unitName\":\"${Wave10JsonCodec.esc(pos.unitName)}\"," +
                "\"patrolName\":\"${Wave10JsonCodec.esc(pos.patrolName)}\"," +
                "\"startDateIso\":\"${Wave10JsonCodec.esc(pos.startDateIso)}\"," +
                "\"endDateIso\":\"${Wave10JsonCodec.esc(pos.endDateIso)}\"," +
                "\"appliesToRank\":\"${Wave10JsonCodec.esc(pos.appliesToRank)}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(pos.notes)}\"}"
        }
        val campJson = p.campingTrips.joinToString(",", "[", "]") { c ->
            "{\"id\":\"${Wave10JsonCodec.esc(c.id)}\"," +
                "\"tripName\":\"${Wave10JsonCodec.esc(c.tripName)}\"," +
                "\"location\":\"${Wave10JsonCodec.esc(c.location)}\"," +
                "\"startDateIso\":\"${Wave10JsonCodec.esc(c.startDateIso)}\"," +
                "\"endDateIso\":\"${Wave10JsonCodec.esc(c.endDateIso)}\"," +
                "\"tentNights\":${c.tentNights}," +
                "\"cabinNights\":${c.cabinNights}," +
                "\"isLongTermSummerCamp\":${c.isLongTermSummerCamp}," +
                "\"notes\":\"${Wave10JsonCodec.esc(c.notes)}\"}"
        }
        val hikesJson = p.hikes.joinToString(",", "[", "]") { h ->
            "{\"id\":\"${Wave10JsonCodec.esc(h.id)}\"," +
                "\"trailName\":\"${Wave10JsonCodec.esc(h.trailName)}\"," +
                "\"location\":\"${Wave10JsonCodec.esc(h.location)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(h.dateIso)}\"," +
                "\"miles\":${String.format(Locale.US, "%.2f", h.miles)}," +
                "\"elevationGainFeet\":${h.elevationGainFeet}," +
                "\"notes\":\"${Wave10JsonCodec.esc(h.notes)}\"}"
        }
        val svcJson = p.serviceProjects.joinToString(",", "[", "]") { s ->
            "{\"id\":\"${Wave10JsonCodec.esc(s.id)}\"," +
                "\"projectTitle\":\"${Wave10JsonCodec.esc(s.projectTitle)}\"," +
                "\"organization\":\"${Wave10JsonCodec.esc(s.organization)}\"," +
                "\"dateIso\":\"${Wave10JsonCodec.esc(s.dateIso)}\"," +
                "\"hours\":${String.format(Locale.US, "%.2f", s.hours)}," +
                "\"isConservation\":${s.isConservation}," +
                "\"isEagleProject\":${s.isEagleProject}," +
                "\"notes\":\"${Wave10JsonCodec.esc(s.notes)}\"}"
        }
        val awJson = p.awards.joinToString(",", "[", "]") { a ->
            "{\"id\":\"${Wave10JsonCodec.esc(a.id)}\"," +
                "\"awardName\":\"${Wave10JsonCodec.esc(a.awardName)}\"," +
                "\"category\":\"${Wave10JsonCodec.esc(a.category)}\"," +
                "\"earnedDateIso\":\"${Wave10JsonCodec.esc(a.earnedDateIso)}\"," +
                "\"awardedDateIso\":\"${Wave10JsonCodec.esc(a.awardedDateIso)}\"," +
                "\"notes\":\"${Wave10JsonCodec.esc(a.notes)}\"}"
        }

        return "{" +
            "\"scoutKey\":\"${Wave10JsonCodec.esc(p.scoutKey)}\"," +
            "\"displayName\":\"${Wave10JsonCodec.esc(p.displayName)}\"," +
            "\"bsaMemberId\":\"${Wave10JsonCodec.esc(p.bsaMemberId)}\"," +
            "\"unitLabel\":\"${Wave10JsonCodec.esc(p.unitLabel)}\"," +
            "\"patrolName\":\"${Wave10JsonCodec.esc(p.patrolName)}\"," +
            "\"dateJoinedIso\":\"${Wave10JsonCodec.esc(p.dateJoinedIso)}\"," +
            "\"swimClassification\":\"${Wave10JsonCodec.esc(p.swimClassification)}\"," +
            "\"swimTestDateIso\":\"${Wave10JsonCodec.esc(p.swimTestDateIso)}\"," +
            "\"oaStatus\":\"${Wave10JsonCodec.esc(p.oaStatus)}\"," +
            "\"oaLodgeName\":\"${Wave10JsonCodec.esc(p.oaLodgeName)}\"," +
            "\"oaOrdealDateIso\":\"${Wave10JsonCodec.esc(p.oaOrdealDateIso)}\"," +
            "\"oaBrotherhoodDateIso\":\"${Wave10JsonCodec.esc(p.oaBrotherhoodDateIso)}\"," +
            "\"eagleProjectTitle\":\"${Wave10JsonCodec.esc(p.eagleProjectTitle)}\"," +
            "\"eagleProjectBeneficiary\":\"${Wave10JsonCodec.esc(p.eagleProjectBeneficiary)}\"," +
            "\"manualTentNightsAdjust\":${p.manualTentNightsAdjust}," +
            "\"manualCabinNightsAdjust\":${p.manualCabinNightsAdjust}," +
            "\"manualSummerCampNightsAdjust\":${p.manualSummerCampNightsAdjust}," +
            "\"manualHikingMilesAdjust\":${String.format(Locale.US, "%.2f", p.manualHikingMilesAdjust)}," +
            "\"manualServiceHoursAdjust\":${String.format(Locale.US, "%.2f", p.manualServiceHoursAdjust)}," +
            "\"manualConservationHoursAdjust\":${String.format(Locale.US, "%.2f", p.manualConservationHoursAdjust)}," +
            "\"manualLeadershipDaysAdjust\":${p.manualLeadershipDaysAdjust}," +
            "\"ranks\":$ranksJson," +
            "\"meritBadges\":$mbJson," +
            "\"positions\":$posJson," +
            "\"campingTrips\":$campJson," +
            "\"hikes\":$hikesJson," +
            "\"serviceProjects\":$svcJson," +
            "\"awards\":$awJson" +
            "}"
    }

    fun parseProfileJson(rawJson: String?, scoutKey: String): ScoutbookYouthProfile {
        val base = emptyProfileFor(scoutKey)
        if (rawJson.isNullOrBlank()) return base

        // Extract top-level scalar strings BEFORE nested arrays so nested keys never collide!
        val headerSlice = rawJson.substringBefore("\"ranks\":").ifBlank { rawJson }

        val ranksArr = extractJsonArrayByKey(rawJson, "ranks")
        val mbArr = extractJsonArrayByKey(rawJson, "meritBadges")
        val posArr = extractJsonArrayByKey(rawJson, "positions")
        val campArr = extractJsonArrayByKey(rawJson, "campingTrips")
        val hikeArr = extractJsonArrayByKey(rawJson, "hikes")
        val svcArr = extractJsonArrayByKey(rawJson, "serviceProjects")
        val awArr = extractJsonArrayByKey(rawJson, "awards")

        val ranks = Wave10JsonCodec.splitTopLevelObjects(ranksArr).mapNotNull { o ->
            val rid = Wave10JsonCodec.getString(o, "rankId", "")
            if (rid.isBlank()) null
            else YouthRankRecord(
                rankId = rid,
                status = Wave10JsonCodec.getString(o, "status", "EARNED"),
                smcDateIso = Wave10JsonCodec.getString(o, "smcDateIso", ""),
                earnedDateIso = Wave10JsonCodec.getString(o, "earnedDateIso", ""),
                awardedDateIso = Wave10JsonCodec.getString(o, "awardedDateIso", ""),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }

        val mbs = Wave10JsonCodec.splitTopLevelObjects(mbArr).mapIndexedNotNull { idx, o ->
            val bname = Wave10JsonCodec.getString(o, "badgeName", "")
            val bid = Wave10JsonCodec.getString(o, "badgeId", "")
            if (bname.isBlank() && bid.isBlank()) null
            else YouthMeritBadgeRecord(
                id = Wave10JsonCodec.getString(o, "id", "ymb-$idx"),
                badgeId = bid.ifBlank { bname.lowercase(Locale.US).replace(Regex("""[^a-z0-9]+"""), "-") },
                badgeName = bname.ifBlank { bid },
                isEagleRequired = Wave10JsonCodec.getBool(o, "isEagleRequired", false),
                status = Wave10JsonCodec.getString(o, "status", "COMPLETED"),
                completedDateIso = Wave10JsonCodec.getString(o, "completedDateIso", ""),
                awardedDateIso = Wave10JsonCodec.getString(o, "awardedDateIso", ""),
                counselorName = Wave10JsonCodec.getString(o, "counselorName", ""),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.sortedWith(compareByDescending<YouthMeritBadgeRecord> { it.isEagleRequired }.thenBy { it.badgeName })

        val positions = Wave10JsonCodec.splitTopLevelObjects(posArr).mapIndexedNotNull { idx, o ->
            val title = Wave10JsonCodec.getString(o, "positionTitle", "")
            if (title.isBlank()) null
            else YouthLeadershipPositionRecord(
                id = Wave10JsonCodec.getString(o, "id", "por-$idx"),
                positionTitle = title,
                unitName = Wave10JsonCodec.getString(o, "unitName", ""),
                patrolName = Wave10JsonCodec.getString(o, "patrolName", ""),
                startDateIso = Wave10JsonCodec.getString(o, "startDateIso", ""),
                endDateIso = Wave10JsonCodec.getString(o, "endDateIso", ""),
                appliesToRank = Wave10JsonCodec.getString(o, "appliesToRank", ""),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.sortedByDescending { it.startDateIso }

        val camps = Wave10JsonCodec.splitTopLevelObjects(campArr).mapIndexedNotNull { idx, o ->
            val name = Wave10JsonCodec.getString(o, "tripName", "")
            if (name.isBlank()) null
            else YouthCampingTripRecord(
                id = Wave10JsonCodec.getString(o, "id", "camp-$idx"),
                tripName = name,
                location = Wave10JsonCodec.getString(o, "location", ""),
                startDateIso = Wave10JsonCodec.getString(o, "startDateIso", ""),
                endDateIso = Wave10JsonCodec.getString(o, "endDateIso", ""),
                tentNights = Wave10JsonCodec.getInt(o, "tentNights", 0).coerceAtLeast(0),
                cabinNights = Wave10JsonCodec.getInt(o, "cabinNights", 0).coerceAtLeast(0),
                isLongTermSummerCamp = Wave10JsonCodec.getBool(o, "isLongTermSummerCamp", false),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.sortedByDescending { it.startDateIso }

        val hikes = Wave10JsonCodec.splitTopLevelObjects(hikeArr).mapIndexedNotNull { idx, o ->
            val trail = Wave10JsonCodec.getString(o, "trailName", "")
            if (trail.isBlank()) null
            else YouthHikingRecord(
                id = Wave10JsonCodec.getString(o, "id", "hike-$idx"),
                trailName = trail,
                location = Wave10JsonCodec.getString(o, "location", ""),
                dateIso = Wave10JsonCodec.getString(o, "dateIso", ""),
                miles = Wave10JsonCodec.getDouble(o, "miles", 0.0).coerceAtLeast(0.0),
                elevationGainFeet = Wave10JsonCodec.getInt(o, "elevationGainFeet", 0).coerceAtLeast(0),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.sortedByDescending { it.dateIso }

        val services = Wave10JsonCodec.splitTopLevelObjects(svcArr).mapIndexedNotNull { idx, o ->
            val title = Wave10JsonCodec.getString(o, "projectTitle", "")
            if (title.isBlank()) null
            else YouthServiceRecord(
                id = Wave10JsonCodec.getString(o, "id", "svc-$idx"),
                projectTitle = title,
                organization = Wave10JsonCodec.getString(o, "organization", ""),
                dateIso = Wave10JsonCodec.getString(o, "dateIso", ""),
                hours = Wave10JsonCodec.getDouble(o, "hours", 0.0).coerceAtLeast(0.0),
                isConservation = Wave10JsonCodec.getBool(o, "isConservation", false),
                isEagleProject = Wave10JsonCodec.getBool(o, "isEagleProject", false),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.sortedByDescending { it.dateIso }

        val awards = Wave10JsonCodec.splitTopLevelObjects(awArr).mapIndexedNotNull { idx, o ->
            val name = Wave10JsonCodec.getString(o, "awardName", "")
            if (name.isBlank()) null
            else YouthSpecialAwardRecord(
                id = Wave10JsonCodec.getString(o, "id", "aw-$idx"),
                awardName = name,
                category = Wave10JsonCodec.getString(o, "category", "Award"),
                earnedDateIso = Wave10JsonCodec.getString(o, "earnedDateIso", ""),
                awardedDateIso = Wave10JsonCodec.getString(o, "awardedDateIso", ""),
                notes = Wave10JsonCodec.getString(o, "notes", ""),
            )
        }.sortedByDescending { it.earnedDateIso }

        return base.copy(
            displayName = Wave10JsonCodec.getString(headerSlice, "displayName", base.displayName).ifBlank { base.displayName },
            bsaMemberId = Wave10JsonCodec.getString(headerSlice, "bsaMemberId", ""),
            unitLabel = Wave10JsonCodec.getString(headerSlice, "unitLabel", ""),
            patrolName = Wave10JsonCodec.getString(headerSlice, "patrolName", ""),
            dateJoinedIso = Wave10JsonCodec.getString(headerSlice, "dateJoinedIso", ""),
            swimClassification = Wave10JsonCodec.getString(headerSlice, "swimClassification", ""),
            swimTestDateIso = Wave10JsonCodec.getString(headerSlice, "swimTestDateIso", ""),
            oaStatus = Wave10JsonCodec.getString(headerSlice, "oaStatus", ""),
            oaLodgeName = Wave10JsonCodec.getString(headerSlice, "oaLodgeName", ""),
            oaOrdealDateIso = Wave10JsonCodec.getString(headerSlice, "oaOrdealDateIso", ""),
            oaBrotherhoodDateIso = Wave10JsonCodec.getString(headerSlice, "oaBrotherhoodDateIso", ""),
            eagleProjectTitle = Wave10JsonCodec.getString(headerSlice, "eagleProjectTitle", ""),
            eagleProjectBeneficiary = Wave10JsonCodec.getString(headerSlice, "eagleProjectBeneficiary", ""),
            manualTentNightsAdjust = Wave10JsonCodec.getInt(headerSlice, "manualTentNightsAdjust", 0),
            manualCabinNightsAdjust = Wave10JsonCodec.getInt(headerSlice, "manualCabinNightsAdjust", 0),
            manualSummerCampNightsAdjust = Wave10JsonCodec.getInt(headerSlice, "manualSummerCampNightsAdjust", 0),
            manualHikingMilesAdjust = Wave10JsonCodec.getDouble(headerSlice, "manualHikingMilesAdjust", 0.0),
            manualServiceHoursAdjust = Wave10JsonCodec.getDouble(headerSlice, "manualServiceHoursAdjust", 0.0),
            manualConservationHoursAdjust = Wave10JsonCodec.getDouble(headerSlice, "manualConservationHoursAdjust", 0.0),
            manualLeadershipDaysAdjust = Wave10JsonCodec.getInt(headerSlice, "manualLeadershipDaysAdjust", 0),
            ranks = ranks,
            meritBadges = mbs,
            positions = positions,
            campingTrips = camps,
            hikes = hikes,
            serviceProjects = services,
            awards = awards,
        )
    }

    private fun extractJsonArrayByKey(objJson: String, key: String): String {
        val needle = "\"$key\""
        var idx = objJson.indexOf(needle)
        if (idx < 0) return "[]"
        idx += needle.length
        while (idx < objJson.length && objJson[idx] != '[') {
            if (objJson[idx] == '{' || objJson[idx] == '}') {
                // safety continue until '['
            }
            idx++
        }
        if (idx >= objJson.length || objJson[idx] != '[') return "[]"
        val start = idx
        var depth = 0
        var inStr = false
        var escNext = false
        while (idx < objJson.length) {
            val c = objJson[idx]
            if (inStr) {
                if (escNext) escNext = false
                else if (c == '\\') escNext = true
                else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> inStr = true
                    '[' -> depth++
                    ']' -> {
                        depth--
                        if (depth == 0) return objJson.substring(start, idx + 1)
                    }
                }
            }
            idx++
        }
        return "[]"
    }

    // ========================================================================
    // SCOUTBOOK PLUS / IA 2.0 CSV & PASTED INDIVIDUAL HISTORY REPORT IMPORTER
    // ========================================================================

    /**
     * Parses either:
     * 1. Scoutbook / Scoutbook Plus Advancement & Activity CSV exports, OR
     * 2. Pasted lines from a Scoutbook Individual History Report / TroopMaster summary
     *    (e.g. "Star Scout - 2025-11-12", "First Aid - 06/15/2025", "Camping: Hawk Mountain - 5 nights - 2025-07-14",
     *     "Patrol Leader: 2025-09-01 to 2026-03-01")
     * Merges cleanly into the existing ScoutbookYouthProfile without duplicating items!
     */
    fun importFromScoutbookCsvOrText(
        existing: ScoutbookYouthProfile,
        rawText: String,
    ): Pair<ScoutbookYouthProfile, Int> {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return existing to 0

        val ranksMap = existing.ranks.associateBy { it.rankId }.toMutableMap()
        val badgesMap = existing.meritBadges.associateBy { it.badgeId }.toMutableMap()
        val positionsList = existing.positions.toMutableList()
        val campsList = existing.campingTrips.toMutableList()
        val hikesList = existing.hikes.toMutableList()
        val serviceList = existing.serviceProjects.toMutableList()
        val awardsList = existing.awards.toMutableList()
        var bsaId = existing.bsaMemberId
        var importedCount = 0

        val firstCols = splitCsvLine(lines.first()).map { it.lowercase(Locale.US) }
        val isCsv = firstCols.size >= 3 && (
            firstCols.any { it.contains("advancement") || it.contains("type") || it.contains("merit badge") || it.contains("bsa") || it.contains("member") }
            )

        val dataLines = if (isCsv) lines.drop(1) else lines

        for (line in dataLines) {
            // Check for BSA Member ID (8-10 digits)
            val bsaMatch = Regex("""\b(?:BSA\s*(?:Member)?\s*ID[:#\s]*)?(1\d{7,9})\b""", RegexOption.IGNORE_CASE).find(line)
            if (bsaMatch != null && bsaId.isBlank()) {
                bsaId = bsaMatch.groupValues[1]
            }

            if (isCsv) {
                val cols = splitCsvLine(line)
                // If CSV contains multiple Scouts, filter to lines matching this Scout's first name when a name column exists
                val joinedLower = cols.joinToString(" ").lowercase(Locale.US)
                val otherScoutGuard = when (existing.scoutKey) {
                    "aubree" -> joinedLower.contains("chase") && !joinedLower.contains("aubree")
                    "chase" -> joinedLower.contains("aubree") && !joinedLower.contains("chase")
                    else -> false
                }
                if (otherScoutGuard) continue

                val datesInRow = cols.mapNotNull { normalizeDateToIso(it) }
                val primaryDate = datesInRow.firstOrNull().orEmpty()
                val secondDate = datesInRow.getOrNull(1).orEmpty()

                // Skip sub-requirement rows ("Req 1a", "Merit Badge Requirement") when importing overall badges/ranks
                if (cols.any { it.equals("Merit Badge Requirement", ignoreCase = true) || Regex("""^Req\s+\d""", RegexOption.IGNORE_CASE).containsMatchIn(it) }) {
                    continue
                }

                // 1. Check Rank match in CSV row
                val matchedRank = RANK_SPECS.firstOrNull { spec ->
                    cols.any { c ->
                        c.equals(spec.rankName, ignoreCase = true) ||
                            c.equals("${spec.rankName} Rank", ignoreCase = true) ||
                            (spec.rankId == "eagle" && c.equals("Eagle", ignoreCase = true))
                    }
                }
                if (matchedRank != null) {
                    val status = if (secondDate.isNotBlank() || joinedLower.contains("awarded")) "AWARDED" else "EARNED"
                    ranksMap[matchedRank.rankId] = YouthRankRecord(
                        rankId = matchedRank.rankId,
                        status = status,
                        earnedDateIso = primaryDate,
                        awardedDateIso = secondDate,
                    )
                    importedCount++
                    continue
                }

                // 2. Check Merit Badge match in CSV row
                val matchedBadge = cols.firstNotNullOfOrNull { col -> findCatalogBadgeByNameOrId(col) }
                if (matchedBadge != null && !joinedLower.contains("camping trip") && !joinedLower.contains("campout")) {
                    val isPartial = joinedLower.contains("partial") || joinedLower.contains("in progress")
                    val status = when {
                        isPartial -> "IN_PROGRESS"
                        secondDate.isNotBlank() || joinedLower.contains("awarded") -> "AWARDED"
                        else -> "COMPLETED"
                    }
                    badgesMap[matchedBadge.id] = YouthMeritBadgeRecord(
                        id = badgesMap[matchedBadge.id]?.id ?: UUID.randomUUID().toString(),
                        badgeId = matchedBadge.id,
                        badgeName = matchedBadge.name,
                        isEagleRequired = matchedBadge.isEagleRequired,
                        status = status,
                        completedDateIso = primaryDate,
                        awardedDateIso = secondDate,
                    )
                    importedCount++
                    continue
                }
            }

            // Free-text / pasted Individual History Report line parser (also handles activity CSV rows!)
            val cleanDate = extractFirstDateIso(line)
            val lower = line.lowercase(Locale.US)

            // Position of Responsibility check
            val matchedPor = QUALIFYING_POSITIONS.firstOrNull { (title, _) ->
                val baseTitle = title.substringBefore(" (").lowercase(Locale.US)
                lower.contains(baseTitle)
            }
            if (matchedPor != null) {
                val allDates = extractAllDatesIso(line)
                val startDt = allDates.getOrNull(0).orEmpty().ifBlank { LocalDate.now().toString() }
                val endDt = allDates.getOrNull(1).orEmpty()
                if (positionsList.none { it.positionTitle == matchedPor.first && it.startDateIso == startDt }) {
                    positionsList.add(
                        YouthLeadershipPositionRecord(
                            id = UUID.randomUUID().toString(),
                            positionTitle = matchedPor.first,
                            startDateIso = startDt,
                            endDateIso = endDt,
                        )
                    )
                    importedCount++
                }
                continue
            }

            // Camping Trip line check ("Campout:", "Camping Trip:", or "<N> nights")
            val nightsMatch = Regex("""(\d+)\s*(?:tent\s*)?nights?""", RegexOption.IGNORE_CASE).find(line)
            if (nightsMatch != null || lower.startsWith("camp:") || lower.startsWith("campout:") || lower.startsWith("camping trip:")) {
                val nights = nightsMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 2
                val titlePart = line
                    .replace(Regex("""^(?:camp(?:out|ing\s+trip)?)\s*[:\-]\s*""", RegexOption.IGNORE_CASE), "")
                    .substringBefore(" - ")
                    .substringBefore(",")
                    .trim()
                    .ifBlank { "Troop Campout" }
                val isSummer = lower.contains("summer camp") || nights >= 5
                val isCabin = lower.contains("cabin")
                if (campsList.none { it.tripName.equals(titlePart, ignoreCase = true) && it.startDateIso == cleanDate }) {
                    campsList.add(
                        YouthCampingTripRecord(
                            id = UUID.randomUUID().toString(),
                            tripName = titlePart,
                            startDateIso = cleanDate.ifBlank { LocalDate.now().toString() },
                            tentNights = if (isCabin) 0 else nights,
                            cabinNights = if (isCabin) nights else 0,
                            isLongTermSummerCamp = isSummer,
                        )
                    )
                    importedCount++
                }
                continue
            }

            // Hiking line check ("<X> miles" + hike/trail)
            val milesMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:mi|miles)\b""", RegexOption.IGNORE_CASE).find(line)
            if (milesMatch != null && (lower.contains("hike") || lower.contains("trail") || lower.contains("backpack"))) {
                val mi = milesMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                if (mi > 0.0) {
                    val trail = line.replace(Regex("""^hike\s*[:\-]\s*""", RegexOption.IGNORE_CASE), "")
                        .substringBefore(" - ")
                        .substringBefore(",")
                        .trim()
                        .ifBlank { "Trail Hike" }
                    hikesList.add(
                        YouthHikingRecord(
                            id = UUID.randomUUID().toString(),
                            trailName = trail,
                            dateIso = cleanDate.ifBlank { LocalDate.now().toString() },
                            miles = mi,
                        )
                    )
                    importedCount++
                    continue
                }
            }

            // Service Project line check ("<X> hours" + service/conservation)
            val hrsMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:hrs?|hours?)\b""", RegexOption.IGNORE_CASE).find(line)
            if (hrsMatch != null && (lower.contains("service") || lower.contains("conservation") || lower.contains("cleanup") || lower.contains("eagle project"))) {
                val hrs = hrsMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                if (hrs > 0.0) {
                    val proj = line.replace(Regex("""^service\s*[:\-]\s*""", RegexOption.IGNORE_CASE), "")
                        .substringBefore(" - ")
                        .substringBefore(",")
                        .trim()
                        .ifBlank { "Service Project" }
                    serviceList.add(
                        YouthServiceRecord(
                            id = UUID.randomUUID().toString(),
                            projectTitle = proj,
                            dateIso = cleanDate.ifBlank { LocalDate.now().toString() },
                            hours = hrs,
                            isConservation = lower.contains("conservation") || lower.contains("trail"),
                            isEagleProject = lower.contains("eagle project"),
                        )
                    )
                    importedCount++
                    continue
                }
            }

            // Rank check in plain text
            val rankTextMatch = RANK_SPECS.firstOrNull { spec ->
                Regex("""\b${Regex.escape(spec.rankName)}(?:\s+Rank|\s+Scout)?\b""", RegexOption.IGNORE_CASE).containsMatchIn(line)
            }
            if (rankTextMatch != null && (cleanDate.isNotBlank() || lower.contains("earned") || lower.contains("awarded"))) {
                ranksMap[rankTextMatch.rankId] = YouthRankRecord(
                    rankId = rankTextMatch.rankId,
                    status = if (lower.contains("awarded")) "AWARDED" else "EARNED",
                    earnedDateIso = cleanDate,
                    awardedDateIso = if (lower.contains("awarded")) cleanDate else "",
                )
                importedCount++
                continue
            }

            // Special Award check
            val awardMatch = COMMON_AWARD_PRESETS.firstOrNull { (awName, _) ->
                lower.contains(awName.lowercase(Locale.US))
            }
            if (awardMatch != null) {
                if (awardsList.none { it.awardName.equals(awardMatch.first, ignoreCase = true) }) {
                    awardsList.add(
                        YouthSpecialAwardRecord(
                            id = UUID.randomUUID().toString(),
                            awardName = awardMatch.first,
                            category = awardMatch.second,
                            earnedDateIso = cleanDate,
                        )
                    )
                    importedCount++
                }
                continue
            }

            // Merit Badge check in plain text (e.g. "First Aid - 2025-07-18" or "Environmental Science (Completed 07/19/2025)")
            val strippedCandidate = line
                .substringBefore(" - ")
                .substringBefore(" — ")
                .substringBefore("(")
                .substringBefore(",")
                .trim()
            val mbMatch = findCatalogBadgeByNameOrId(strippedCandidate)
            if (mbMatch != null) {
                badgesMap[mbMatch.id] = YouthMeritBadgeRecord(
                    id = badgesMap[mbMatch.id]?.id ?: UUID.randomUUID().toString(),
                    badgeId = mbMatch.id,
                    badgeName = mbMatch.name,
                    isEagleRequired = mbMatch.isEagleRequired,
                    status = if (lower.contains("awarded")) "AWARDED" else if (lower.contains("partial")) "IN_PROGRESS" else "COMPLETED",
                    completedDateIso = cleanDate,
                    awardedDateIso = if (lower.contains("awarded")) cleanDate else "",
                )
                importedCount++
            }
        }

        val merged = existing.copy(
            bsaMemberId = bsaId,
            ranks = ranksMap.values.toList(),
            meritBadges = badgesMap.values.sortedWith(compareByDescending<YouthMeritBadgeRecord> { it.isEagleRequired }.thenBy { it.badgeName }),
            positions = positionsList.sortedByDescending { it.startDateIso },
            campingTrips = campsList.sortedByDescending { it.startDateIso },
            hikes = hikesList.sortedByDescending { it.dateIso },
            serviceProjects = serviceList.sortedByDescending { it.dateIso },
            awards = awardsList.sortedByDescending { it.earnedDateIso },
        )
        return merged to importedCount
    }

    /**
     * Exports a complete Scoutbook Plus / IA 2.0 compatible CSV of this Scout's Ranks,
     * Merit Badges, Leadership Positions, Camping Trips, Hikes, Service Hours, and Awards.
     */
    fun exportYouthScoutbookCsv(profile: ScoutbookYouthProfile): String {
        val sb = StringBuilder()
        sb.appendLine("Scout Name,BSA Member ID,Unit,Record Type,Item Name,Eagle Required,Status,Start / Earned Date,End / Awarded Date,Quantity / Units,Location / Counselor,Notes")
        fun esc(s: String): String {
            val c = s.replace("\r", " ").replace("\n", " ").trim()
            return if (c.contains(",") || c.contains("\"")) "\"${c.replace("\"", "\"\"")}\"" else c
        }

        for (r in profile.ranks) {
            val rName = RANK_SPECS.firstOrNull { it.rankId == r.rankId }?.rankName ?: r.rankId
            sb.appendLine(listOf(esc(profile.displayName), esc(profile.bsaMemberId), esc(profile.unitLabel), "Rank", esc(rName), "", r.status, r.earnedDateIso, r.awardedDateIso, "", "", esc(r.notes)).joinToString(","))
        }
        for (m in profile.meritBadges) {
            sb.appendLine(listOf(esc(profile.displayName), esc(profile.bsaMemberId), esc(profile.unitLabel), "Merit Badge", esc(m.badgeName), if (m.isEagleRequired) "Yes" else "No", m.status, m.completedDateIso, m.awardedDateIso, "", esc(m.counselorName), esc(m.notes)).joinToString(","))
        }
        for (p in profile.positions) {
            sb.appendLine(listOf(esc(profile.displayName), esc(profile.bsaMemberId), esc(p.unitName.ifBlank { profile.unitLabel }), "Youth Leadership Position", esc(p.positionTitle), "", if (p.endDateIso.isBlank()) "ACTIVE" else "COMPLETED", p.startDateIso, p.endDateIso, "${p.tenureDays()} days", esc(p.patrolName), esc(p.notes)).joinToString(","))
        }
        for (c in profile.campingTrips) {
            sb.appendLine(listOf(esc(profile.displayName), esc(profile.bsaMemberId), esc(profile.unitLabel), "Camping Log", esc(c.tripName), "", if (c.isLongTermSummerCamp) "Long-Term Camp" else "Short-Term Camp", c.startDateIso, c.endDateIso, "${c.tentNights} tent / ${c.cabinNights} cabin nights", esc(c.location), esc(c.notes)).joinToString(","))
        }
        for (h in profile.hikes) {
            sb.appendLine(listOf(esc(profile.displayName), esc(profile.bsaMemberId), esc(profile.unitLabel), "Hiking Log", esc(h.trailName), "", "COMPLETED", h.dateIso, "", "${h.miles} miles", esc(h.location), esc(h.notes)).joinToString(","))
        }
        for (s in profile.serviceProjects) {
            val tag = when {
                s.isEagleProject -> "Eagle Project"
                s.isConservation -> "Conservation"
                else -> "Community Service"
            }
            sb.appendLine(listOf(esc(profile.displayName), esc(profile.bsaMemberId), esc(profile.unitLabel), "Service Log", esc(s.projectTitle), "", tag, s.dateIso, "", "${s.hours} hours", esc(s.organization), esc(s.notes)).joinToString(","))
        }
        for (a in profile.awards) {
            sb.appendLine(listOf(esc(profile.displayName), esc(profile.bsaMemberId), esc(profile.unitLabel), "Award", esc(a.awardName), "", a.category, a.earnedDateIso, a.awardedDateIso, "", "", esc(a.notes)).joinToString(","))
        }
        return sb.toString()
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length && line[i + 1] == '"') {
                    sb.append('"')
                    i++
                } else if (c == '"') {
                    inQuotes = false
                } else {
                    sb.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        out.add(sb.toString().trim())
                        sb.setLength(0)
                    }
                    else -> sb.append(c)
                }
            }
            i++
        }
        out.add(sb.toString().trim())
        return out
    }

    private fun extractAllDatesIso(text: String): List<String> {
        val out = ArrayList<String>()
        Regex("""\b(20\d{2}|19\d{2})-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])\b""").findAll(text).forEach {
            out.add(it.value)
        }
        Regex("""\b(0?[1-9]|1[0-2])/(0?[1-9]|[12]\d|3[01])/(20\d{2}|\d{2})\b""").findAll(text).forEach { m ->
            val mm = m.groupValues[1].toInt()
            val dd = m.groupValues[2].toInt()
            val yyRaw = m.groupValues[3]
            val yyyy = if (yyRaw.length == 2) 2000 + yyRaw.toInt() else yyRaw.toInt()
            out.add(String.format(Locale.US, "%04d-%02d-%02d", yyyy, mm, dd))
        }
        return out.distinct()
    }

    private fun extractFirstDateIso(text: String): String = extractAllDatesIso(text).firstOrNull().orEmpty()

    private fun normalizeDateToIso(cell: String): String? = extractFirstDateIso(cell).takeIf { it.isNotBlank() }

    private fun round1(v: Double): Double = Math.round(v * 10.0) / 10.0
}
