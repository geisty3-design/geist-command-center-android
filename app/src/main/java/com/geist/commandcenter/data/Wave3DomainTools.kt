package com.geist.commandcenter.data

import java.util.Locale

// ============================================================================
// 1. SIDELINE VOICE-COMMAND SCOREKEEPER & COACHING DICTATION PARSER
// ============================================================================

sealed class SidelineVoiceAction {
    data class ScoreDelta(val isHome: Boolean, val delta: Int, val summary: String) : SidelineVoiceAction()
    data class UseTimeout(val isHome: Boolean, val summary: String) : SidelineVoiceAction()
    data class SetDown(val down: Int, val summary: String) : SidelineVoiceAction()
    data class DiamondCount(val kind: String, val summary: String) : SidelineVoiceAction() // pitch | ball | strike | out
    data class AdvancePeriod(val summary: String) : SidelineVoiceAction()
    data class ResetGame(val summary: String) : SidelineVoiceAction()
    data class CoachingNote(val text: String, val summary: String) : SidelineVoiceAction()
    data class Unrecognized(val raw: String) : SidelineVoiceAction()
}

object SidelineVoiceParser {

    private val notePrefixRegex = Regex(
        """^(?:coaching\s+note|coach\s+note|press\s+box\s+note|game\s+note|note|log|reminder)\s*[:,-]?\s*(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(
        rawTranscript: String,
        mode: String = "bicyfl", // bicyfl | diamond
        homeTeamName: String = "Home",
        awayTeamName: String = "Visitor",
    ): SidelineVoiceAction {
        val trimmed = rawTranscript.trim()
        if (trimmed.isBlank()) return SidelineVoiceAction.Unrecognized("")

        // 1. Explicit Coaching Note Dictation ("Coaching note: work on weak-side contain Thursday")
        notePrefixRegex.find(trimmed)?.let { m ->
            val body = m.groupValues[1].trim()
            if (body.isNotBlank()) {
                val cap = body.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
                return SidelineVoiceAction.CoachingNote(cap, "Saved coaching note: \"$cap\"")
            }
        }

        val lower = trimmed.lowercase(Locale.US)
        val homeClean = homeTeamName.trim().lowercase(Locale.US)
        val awayClean = awayTeamName.trim().lowercase(Locale.US)

        val targetsAway = lower.contains("away") ||
            lower.contains("visitor") ||
            lower.contains("guest") ||
            lower.contains("opponent") ||
            lower.contains("them") ||
            (awayClean.length >= 3 && lower.contains(awayClean))

        val targetsHome = !targetsAway ||
            lower.contains("home") ||
            lower.contains("our") ||
            lower.contains("us") ||
            (homeClean.length >= 3 && lower.contains(homeClean) && !targetsAway)

        val teamLabel = if (targetsHome && !targetsAway) homeTeamName else awayTeamName
        val isHome = targetsHome && !targetsAway

        if (lower.contains("reset score") || lower.contains("reset game") || lower.contains("new game")) {
            return SidelineVoiceAction.ResetGame("Scoreboard reset for new game")
        }

        if (lower.contains("next quarter") || lower.contains("advance quarter") ||
            lower.contains("next inning") || lower.contains("advance inning") ||
            lower.contains("next period")
        ) {
            return SidelineVoiceAction.AdvancePeriod(
                if (mode == "diamond") "Advanced to next inning" else "Advanced to next quarter"
            )
        }

        if (mode == "bicyfl") {
            when {
                lower.contains("touchdown") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 6, "Touchdown $teamLabel (+6)")
                lower.contains("two point") || lower.contains("2 point") || lower.contains("2-point") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 2, "2-Pt Conversion $teamLabel (+2)")
                lower.contains("extra point") || lower.contains("pat ") || lower.endsWith(" pat") || lower == "pat" ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 1, "Extra Point $teamLabel (+1)")
                lower.contains("field goal") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 3, "Field Goal $teamLabel (+3)")
                lower.contains("safety") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 2, "Safety $teamLabel (+2)")
                lower.contains("undo score") || lower.contains("minus one") || lower.contains("subtract one") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, -1, "Adjusted $teamLabel (-1)")
                lower.contains("timeout") || lower.contains("time out") ->
                    return SidelineVoiceAction.UseTimeout(isHome, "Timeout charged to $teamLabel")
                lower.contains("first down") || lower.contains("1st down") ->
                    return SidelineVoiceAction.SetDown(1, "1st Down")
                lower.contains("second down") || lower.contains("2nd down") ->
                    return SidelineVoiceAction.SetDown(2, "2nd Down")
                lower.contains("third down") || lower.contains("3rd down") ->
                    return SidelineVoiceAction.SetDown(3, "3rd Down")
                lower.contains("fourth down") || lower.contains("4th down") ->
                    return SidelineVoiceAction.SetDown(4, "4th Down")
                lower.contains("next down") ->
                    return SidelineVoiceAction.SetDown(-1, "Advanced Down")
            }
        } else {
            // Softball / Baseball Diamond Voice Commands
            when {
                lower.contains("grand slam") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 4, "Grand Slam $teamLabel (+4)")
                lower.contains("home run") && lower.contains("two") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 2, "2-Run Homer $teamLabel (+2)")
                lower.contains("home run") && lower.contains("three") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 3, "3-Run Homer $teamLabel (+3)")
                lower.contains("run") || lower.contains("score") ->
                    return SidelineVoiceAction.ScoreDelta(isHome, 1, "Run scored ($teamLabel +1)")
                lower.contains("strike") ->
                    return SidelineVoiceAction.DiamondCount("strike", "Strike (+1 pitch)")
                lower.contains("ball") ->
                    return SidelineVoiceAction.DiamondCount("ball", "Ball (+1 pitch)")
                lower.contains("out") ->
                    return SidelineVoiceAction.DiamondCount("out", "Out recorded")
                lower.contains("pitch") || lower.contains("foul") ->
                    return SidelineVoiceAction.DiamondCount("pitch", "Pitch counted (+1)")
            }
        }

        // If spoken sentence is >= 4 words and wasn't a score trigger, treat as dictated coaching note
        if (trimmed.split(Regex("""\s+""")).size >= 4) {
            val cap = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
            return SidelineVoiceAction.CoachingNote(cap, "Dictated coaching note: \"$cap\"")
        }

        return SidelineVoiceAction.Unrecognized(trimmed)
    }
}

// ============================================================================
// 2. SMART FLOAT-SHIFT & SWAP "WHAT-IF" NET PROFIT CALCULATOR
// ============================================================================

data class FloatShiftEvaluation(
    val clinicId: String,
    val clinicName: String,
    val isReimbursable: Boolean,
    val shiftHours: Double,
    val roundTripDriveMinutes: Int,
    val totalDoorToDoorHours: Double,
    val regularHoursAdded: Double,
    val overtimeHoursAdded: Double,
    val grossWagesUsd: Double,
    val roundTripMiles: Double,
    val reimbursableMiles: Double,
    val mileagePayoutUsd: Double,
    val estimatedGasGallons: Double,
    val estimatedFuelCostUsd: Double,
    val totalNetTakeHomeUsd: Double,
    val effectiveNetPerDoorToDoorHourUsd: Double,
    val verdictLabel: String,
)

object FloatShiftCalculator {

    fun evaluate(
        clinic: ClinicEntity,
        shiftHours: Double = 8.0,
        currentWeekHours: Double = 32.0,
        hourlyRate: Double = 24.0,
        otMultiplier: Double = 1.5,
        kiaMpg: Double = 31.0,
        gasPricePerGal: Double = 3.29,
        deductionMiles: Double = CommuteMath.DEFAULT_DEDUCTION_MILES,
        reimbRatePerMile: Double = CommuteMath.DEFAULT_RATE_PER_MILE,
    ): FloatShiftEvaluation {
        val cleanShiftHrs = shiftHours.coerceAtLeast(0.5)
        val cleanWeekBefore = currentWeekHours.coerceAtLeast(0.0)
        val cleanRate = hourlyRate.coerceAtLeast(0.0)
        val cleanMpg = kiaMpg.coerceAtLeast(10.0)
        val cleanGas = gasPricePerGal.coerceAtLeast(0.0)

        // Exact Regular vs >40h Overtime split caused by adding this shift
        val regRemainingBeforeOt = (40.0 - cleanWeekBefore).coerceAtLeast(0.0)
        val regAdded = cleanShiftHrs.coerceAtMost(regRemainingBeforeOt)
        val otAdded = (cleanShiftHrs - regAdded).coerceAtLeast(0.0)

        val grossWages = round2((regAdded * cleanRate) + (otAdded * cleanRate * otMultiplier))

        val rtMiles = CommuteMath.roundTripMiles(clinic.oneWayMiles)
        val reimbEligible = CommuteMath.isClinicReimbursable(clinic.id)
        val reimbMi = CommuteMath.reimbursableMiles(rtMiles, deductionMiles, clinic.id)
        val reimbUsd = CommuteMath.reimbursementDollars(rtMiles, deductionMiles, reimbRatePerMile, clinic.id)

        val gallons = Math.round((rtMiles / cleanMpg) * 100.0) / 100.0
        val fuelCost = round2((rtMiles / cleanMpg) * cleanGas)

        val netTakeHome = round2(grossWages + reimbUsd - fuelCost)
        val rtDriveMin = (clinic.estDriveMinutes * 2).coerceAtLeast(10)
        val doorToDoorHrs = Math.round((cleanShiftHrs + (rtDriveMin / 60.0)) * 100.0) / 100.0
        val effectiveHourly = if (doorToDoorHrs > 0.0) round2(netTakeHome / doorToDoorHrs) else 0.0

        val verdict = when {
            otAdded > 0.0 && reimbEligible ->
                "High-Yield OT + Reimbursable Travel (+${CommuteMath.formatUsd(reimbUsd - fuelCost)} net mileage over gas)"
            reimbEligible && reimbUsd > fuelCost * 2.2 ->
                "Strong Mileage Margin (Reimb covers ${String.format(Locale.US, "%.1fx", if (fuelCost > 0) reimbUsd / fuelCost else 1.0)} Kia gas)"
            !reimbEligible && otAdded > 0.0 ->
                "Close-to-Home Overtime ($0 Reimb · Minimal Kia wear)"
            !reimbEligible ->
                "Local 5-Office Cluster ($0.00 Reimb · Fast Birdsboro commute)"
            else ->
                "Standard Travel Coverage"
        }

        return FloatShiftEvaluation(
            clinicId = clinic.id,
            clinicName = clinic.name,
            isReimbursable = reimbEligible,
            shiftHours = cleanShiftHrs,
            roundTripDriveMinutes = rtDriveMin,
            totalDoorToDoorHours = doorToDoorHrs,
            regularHoursAdded = round2(regAdded),
            overtimeHoursAdded = round2(otAdded),
            grossWagesUsd = grossWages,
            roundTripMiles = rtMiles,
            reimbursableMiles = reimbMi,
            mileagePayoutUsd = reimbUsd,
            estimatedGasGallons = gallons,
            estimatedFuelCostUsd = fuelCost,
            totalNetTakeHomeUsd = netTakeHome,
            effectiveNetPerDoorToDoorHourUsd = effectiveHourly,
            verdictLabel = verdict,
        )
    }

    private fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
}

// ============================================================================
// 3. 18-MERIT-BADGE COUNSELOR LESSON DECK & PRACTICAL SCENARIO CARDS
// ============================================================================

data class BadgeLessonPlan(
    val badgeId: String,
    val openingIcebreaker: String,
    val scenarios: List<String>,
    val verificationCheckpoints: List<String>,
)

object MeritBadgeLessonCatalog {

    private val plansById: Map<String, BadgeLessonPlan> = listOf(
        BadgeLessonPlan(
            badgeId = "first-aid",
            openingIcebreaker = "Ask the Scout to open their personal Tenderfoot/First Class first-aid kit and explain which item they would reach for first on a trail injury.",
            scenarios = listOf(
                "Hurry Cases Triage: A fellow Scout collapses at Hawk Mountain camp — walk through scene safety, checking responsiveness/breathing, calling 911, and severe bleeding control.",
                "Clinical Wound & Blister Care: Connect real clinic sterile technique — cleaning a deep scrape, dressing selection, and recognizing signs of infection.",
                "Splinting & Transport: Improvise an ankle or forearm splint using patrol gear and decide when NOT to move an injured person.",
            ),
            verificationCheckpoints = listOf(
                "Inspect physical personal & home/patrol first-aid kits (Req 5).",
                "Hands-on demonstration of CPR compressions, AED steps, and tourniquet/direct pressure.",
                "Confirm First Class first-aid knowledge baseline.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "emergency-preparedness",
            openingIcebreaker = "What is the most realistic emergency that could hit Berks County (ice storm power outage, flash flood on the Schuylkill, house fire), and what happens in the first 15 minutes?",
            scenarios = listOf(
                "4-Phase Cycle Drill: Pick a winter grid outage and break down Prevention, Protection, Mitigation, Response, and Recovery for their household.",
                "72-Hour Family Pack Audit: Review water math (1 gal/person/day), prescriptions, flashlights, and family out-of-area check-in contact.",
                "Troop Mobilization Exercise: How a patrol organizes lost-person search or community shelter support safely under adult leadership.",
            ),
            verificationCheckpoints = listOf(
                "Verify First Aid Merit Badge completion (Req 1 — Eagle prerequisite).",
                "Review written family emergency plan & escape chart.",
                "Confirm participation in an emergency service project or troop mobilization drill.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "lifesaving",
            openingIcebreaker = "Recite the Order of Methods ('Reach, Throw, Row, Go with support') and explain why swimming out without gear is always the last resort.",
            scenarios = listOf(
                "Shore-Based Rescue Decision: Active panicking swimmer 15 feet off a dock — choosing reaching pole vs. ring buoy throw.",
                "Spinal Injury in Shallow Water: How to stabilize head-and-neck alignment while waiting for EMS without worsening injury.",
                "Escape & Defensive Block: Demonstrating wrist/front-head-hold release when a panicked swimmer grabs the rescuer.",
            ),
            verificationCheckpoints = listOf(
                "Confirm BSA Swimmer Test + 400-yard continuous swim prerequisite.",
                "Verify all wet-water rescues observed by certified Aquatics Instructor / Lifeguard.",
                "CPR & rescue breathing sequence review.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "personal-fitness",
            openingIcebreaker = "Fitness isn't about beating someone else's score — looking at your Day-1 baseline, which habit (sleep, hydration, strength, or cardio) felt hardest to keep consistent?",
            scenarios = listOf(
                "12-Week Trend Review: Compare Week 1, Week 4, Week 8, and Week 12 logs for push-ups, sit-reach, pull-ups/plank, and 1-mile run/walk.",
                "Preventive Healthcare Tie-In: Why medical & dental checkups, vaccines, and recovery days matter just as much as workouts.",
                "Nutrition Plate Breakdown: Designing a realistic pre-campout or game-day meal plan without energy-drink crashes.",
            ),
            verificationCheckpoints = listOf(
                "Verify physical & dental exam confirmation prior to starting program.",
                "Audit full written 12-week exercise & nutrition log for consistency.",
                "Review Scout's personal fitness plan going forward.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "communication",
            openingIcebreaker = "Give me a 60-second introduction of a hobby you love — without using filler words ('um', 'like') — while holding steady eye contact.",
            scenarios = listOf(
                "5-Minute Speech Coaching: Review hook, 3 core points, body language, and memorable closing story.",
                "Campfire Master of Ceremonies: Walk through their scripted opening, song/skit transitions, and quiet closing ember thought.",
                "Active Listening & Town-Hall Observation: What made speakers persuasive (or ineffective) at the public meeting they attended?",
            ),
            verificationCheckpoints = listOf(
                "Confirm public/municipal/school board meeting attendance notes (Req 5).",
                "Deliver live 5-minute speech during session.",
                "Review Court of Honor or campfire script & teaching plan (Teaching EDGE).",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "family-life",
            openingIcebreaker = "Over your 90-day chore log, which household task gave you a new appreciation for what your parents handle every week?",
            scenarios = listOf(
                "90-Day Duty Chart Debrief: Review consistency across all 13 weeks, including duties done without needing reminders.",
                "Solo vs. Family Project Impact: Contrast the individual home improvement project with the collaborative family project.",
                "Running the Family Meeting: How they prepared the agenda, handled disagreements respectfully, and tracked follow-through.",
            ),
            verificationCheckpoints = listOf(
                "Inspect signed 90-day home duty log (at least 5 regular chores).",
                "Verify completion & parent sign-off of both Solo and Family projects.",
                "Review written Family Meeting agenda and outcomes.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "healthcare-professions",
            openingIcebreaker = "When a patient walks into a dermatology or primary-care clinic, how many different healthcare professionals touch their care before they head home?",
            scenarios = listOf(
                "Real Travel CCMA Clinic Walkthrough: Share how a Certified Clinical Medical Assistant rooms patients, takes vitals, assists Mohs/biopsy procedures, and coordinates with MDs, DOs, PAs, and NPs.",
                "Scope of Practice & Licensing: Compare training paths, state licensure/certification, and continuing education (CEUs) across 3 chosen roles.",
                "HIPAA & Bedside Ethics: A neighbor asks if their friend was seen at your clinic today — walk through patient confidentiality and trust.",
            ),
            verificationCheckpoints = listOf(
                "Review research across the required breadth of medical, nursing, allied-health, and diagnostic roles.",
                "Discuss clinic/interview observation takeaways.",
                "Verify understanding of HIPAA privacy, ethics, and teamwork.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "disabilities-awareness",
            openingIcebreaker = "Why does 'person-first' awareness start with looking at barriers in the environment rather than assuming someone can't participate?",
            scenarios = listOf(
                "Troop Meeting Accessibility Audit: Walk through your troop meeting hall or camp — ramps, doorways, signage, acoustics, and sensory considerations.",
                "Visible vs. Invisible Disabilities: Understanding mobility, hearing/vision, neurodiversity, and chronic medical conditions with respect.",
                "Inclusive Patrol Leadership: Adapting a campout game or advancement station so every Scout participates meaningfully.",
            ),
            verificationCheckpoints = listOf(
                "Confirm agency/organization visit or interview notes.",
                "Review accessibility inspection of school, church, or Scout facility (Req 4).",
                "Discuss disability advocacy careers and respectful etiquette.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "athletics",
            openingIcebreaker = "What sport or training focus did you pick for your 3-month improvement log, and how do you warm up differently now than 3 months ago?",
            scenarios = listOf(
                "4-Group Event Progress: Compare baseline vs. final marks across sprinting, endurance, jumping/throwing, and agility.",
                "Sportsmanship Under Pressure: Handling a bad officiating call or tough loss while modeling the Scout Law on the field.",
                "Hydration, Concussion & Heat Safety: Recognizing heat exhaustion and concussion red flags on a hot game day.",
            ),
            verificationCheckpoints = listOf(
                "Verify physical exam clearance and 3-month training chart.",
                "Review rules & officiating knowledge for chosen sports.",
                "Check before/after performance benchmarks across athletic event groups.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "artificial-intelligence",
            openingIcebreaker = "Where did you interact with AI today without even thinking about it, and how is generative AI different from traditional rule-based code?",
            scenarios = listOf(
                "Hallucination & Verification Lab: Test an AI prompt on a factual Scouting or medical question — how do you verify sources and spot confident errors?",
                "Privacy, Bias & Academic Integrity: Using AI to brainstorm vs. having AI write your Communication speech — where is the Scout Law line ('A Scout is Trustworthy')?",
                "Human-in-the-Loop Workflows: Why AI helps spot patterns in skin imaging or scheduling, yet a trained clinician or leader still makes the accountable decision.",
            ),
            verificationCheckpoints = listOf(
                "Explain machine learning, training data, neural networks, and generative models clearly.",
                "Review hands-on prompt engineering / AI project demonstration.",
                "Verify deep discussion of ethics, deepfakes, privacy, and career impacts.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "astronomy",
            openingIcebreaker = "If you step outside on a clear winter night in Pennsylvania with no compass, how do you find True North using only the stars?",
            scenarios = listOf(
                "Night-Sky Sketching Review: Walk through their 4-hour star/Moon movement sketches and 5 visible constellations.",
                "Optics & Light Pollution: Refractors vs. reflectors, Bortle dark-sky scale, and protecting night vision with red headlamps.",
                "Stellar Lifecycle: From nebula to main-sequence star to red giant, white dwarf, neutron star, or black hole.",
            ),
            verificationCheckpoints = listOf(
                "Inspect multi-night observation sketches (Big Dipper/Polaris, Moon phases, planets).",
                "Verify binocular/telescope handling & solar-viewing safety rules.",
                "Review astronomy career / observatory or planetarium requirement.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "space-exploration",
            openingIcebreaker = "Why do multi-stage rockets still obey the same Newton's Third Law as a model rocket on a launch rod?",
            scenarios = listOf(
                "Model Rocket Flight Analysis: Inspect their built rocket — center of pressure vs. center of gravity, recovery wadding, and NAR safety code.",
                "Living Off-Earth: Designing a lunar or Mars habitat — radiation shielding, closed-loop water/oxygen, and crew psychology.",
                "Robotic vs. Crewed Missions: Comparing James Webb / Mars rovers with Artemis crewed exploration.",
            ),
            verificationCheckpoints = listOf(
                "Verify model rocket build and 2 successful launches & recoveries (NAR Safety Code).",
                "Review off-world base design drawings and mission objectives.",
                "Discuss space pioneers, propulsion physics, and spinoff technologies.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "competitive-gaming",
            openingIcebreaker = "What separates a disciplined esports competitor from casual couch gaming when things go sideways mid-match?",
            scenarios = listOf(
                "Tilt Control & Team Comms: How to give clear, respectful callouts and reset mentally after a lost round without blaming teammates.",
                "Ergonomics, Eye Strain & Balance: Wrist posture, 20-20-20 eye rule, sleep cutoffs, and keeping school/Scouts/fitness first.",
                "Tournament Bracket Organization: Running a fair double-elimination or Swiss troop game night with clear rules of conduct.",
            ),
            verificationCheckpoints = listOf(
                "Confirm parent-approved game selection & balanced screen-time schedule.",
                "Review tournament organization or logged match VOD/performance analysis.",
                "Verify sportsmanship, online safety, and physical wellness habits.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "geocaching",
            openingIcebreaker = "Why does GPS accuracy drop in a steep wooded ravine or next to tall buildings, and when do you still need a paper map and compass?",
            scenarios = listOf(
                "Leave No Trace & Cache Etiquette: Avoiding 'geo-trails', re-hiding caches exactly as found, CITO (Cache In Trash Out), and respecting private property.",
                "Coordinate Formats & Waypoints: Reading degrees/decimal minutes, setting a waypoint, and estimating distance/bearing.",
                "Travel Bug / Geocoins & Geotour Planning: Designing a multi-stop troop geocaching course for younger Cub Scouts.",
            ),
            verificationCheckpoints = listOf(
                "Verify GPS receiver setup, waypoint test, and logged public geocache finds.",
                "Review Leave No Trace & outdoor hazard preparation.",
                "Confirm CITO service or troop Travel Bug / cache leadership activity.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "journalism",
            openingIcebreaker = "What is the difference between a straight news lead ('5 Ws & H'), an opinion column, and clickbait?",
            scenarios = listOf(
                "Inverted Pyramid Edit: Take their drafted event article and check if a reader gets the core facts in the first two sentences.",
                "On-the-Record Interviewing: Preparing open-ended questions, quoting accurately, and checking two independent sources.",
                "First Amendment & Media Ethics: Fact-checking rumors before publishing when breaking news moves fast.",
            ),
            verificationCheckpoints = listOf(
                "Compare print, broadcast, and digital news coverage of the same day's story.",
                "Inspect Scout's written hard-news story and feature/interview article.",
                "Review newsroom visit or journalist interview notes.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "music",
            openingIcebreaker = "Whether it's marching band on Friday nights, choir, or acoustic guitar at camp — how does music change the energy of a group?",
            scenarios = listOf(
                "Live Performance / Technique Check: Have the Scout play or sing their prepared piece and explain tempo, dynamics, and phrasing.",
                "5 Instrument Families: Brass, woodwinds, strings, percussion, and electronic/keyboard — how each produces vibration and pitch.",
                "Composing / Leading a Song: Teaching a patrol song or composing an original 8-to-16 bar melody.",
            ),
            verificationCheckpoints = listOf(
                "Listen to live solo/ensemble performance or verify band/choir participation (Req 3).",
                "Confirm musical history & American music genres discussion.",
                "Verify song-leading, composition, or handmade traditional instrument project.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "american-labor",
            openingIcebreaker = "Look at a standard 8-hour shift, overtime pay after 40 hours, and workplace safety — how did those rules come to exist in the United States?",
            scenarios = listOf(
                "Labor History Milestones: Connect child-labor reforms, OSHA workplace safety, and collective bargaining to modern jobs today.",
                "Paycheck & Fair Labor Standards: Regular vs. 1.5x overtime math, workers' compensation, and employee vs. independent contractor rights.",
                "Balanced Negotiation Roleplay: Resolving a scheduling or safety concern constructively between workers and management.",
            ),
            verificationCheckpoints = listOf(
                "Review timeline of key U.S. labor history events and leaders.",
                "Confirm union hall, trade association, or labor-relations interview/research.",
                "Verify clear understanding of workplace safety laws, wages, and arbitration.",
            ),
        ),
        BadgeLessonPlan(
            badgeId = "truck-transportation",
            openingIcebreaker = "Almost everything in a clinic supply room and grocery store arrived on a truck — what happens to a town within 48 hours if freight stops moving?",
            scenarios = listOf(
                "Pre-Trip Inspection & No-Zones: Walk through a tractor-trailer's 4 massive blind spots ('No-Zones'), air-brake stopping distance, and DOT hours-of-service rest rules.",
                "Cold-Chain & Hazmat Logistics: How temperature-sensitive medical supplies or perishables move from port/rail intermodal hubs to Birdsboro.",
                "Bill of Lading & Dispatch Math: Planning a legal route accounting for bridge heights, weigh stations, fuel MPG, and driver rest windows.",
            ),
            verificationCheckpoints = listOf(
                "Review carrier visit or professional CDL driver/dispatcher interview.",
                "Verify knowledge of DOT safety regulations, Hours of Service, and logbooks.",
                "Check understanding of intermodal freight, freight classes, and supply-chain careers.",
            ),
        ),
    ).associateBy { it.badgeId }

    fun planFor(badgeId: String): BadgeLessonPlan {
        return plansById[badgeId] ?: BadgeLessonPlan(
            badgeId = badgeId,
            openingIcebreaker = "Ask the Scout what drew them to this Merit Badge and which requirement taught them something unexpected.",
            scenarios = listOf(
                "Hands-On Demonstration: Have the Scout walk through their favorite practical requirement step by step.",
                "Scout Oath & Law Connection: Discuss safety, ethics, and real-world stewardship tied to this field.",
                "Career & Hobby Next Steps: Explore how skills from this badge connect to future service or careers.",
            ),
            verificationCheckpoints = listOf(
                "Verify each prerequisite item individually ('no more, no less' than official requirements).",
                "Confirm Youth Protection two-deep / parent-present counseling guidelines.",
                "Record completed items and next steps for Blue Card sign-off.",
            ),
        )
    }

    fun allPlansCount(): Int = plansById.size
}
