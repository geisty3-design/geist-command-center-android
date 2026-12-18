package com.geist.commandcenter.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

object SeedData {
    private fun nextDay(base: LocalDate, target: DayOfWeek): LocalDate =
        base.with(TemporalAdjusters.next(target))

    fun meritBadges(): List<MeritBadgeEntity> = listOf(
        MeritBadgeEntity("first-aid", "First Aid", true, "Safety & Emergency", "Req 1: Demonstrate first aid knowledge||Req 5a: Prepare & inspect home/patrol first aid kit", "Core life-saving skills; great for hands-on Saturday troop sessions."),
        MeritBadgeEntity("emergency-preparedness", "Emergency Preparedness", true, "Safety & Emergency", "Req 1: Earn First Aid Merit Badge||Req 2c: Family emergency plan & meeting||Req 8b: Personal emergency service pack", "Review home kit readiness before final sign-off."),
        MeritBadgeEntity("lifesaving", "Lifesaving", true, "Aquatics & Safety", "Req 1a: Second Class 5a–5d & First Class 6a, 6e||Req 2a: Current BSA Swimmer test", "Coordinate pool session for reach/throw/row rescues."),
        MeritBadgeEntity("personal-fitness", "Personal Fitness", true, "Health & Wellness", "Req 1a–1b: Current medical & dental exam||Req 7–8: 12-week personal fitness program log", "Check in every 4 weeks on Scout fitness logs."),
        MeritBadgeEntity("communication", "Communication", true, "Leadership & Civic", "Req 5: Attend a public meeting||Req 7: Write letter/blog/newsletter||Req 8: Plan & emcee a Court of Honor or campfire", "Encourage Scouts to draft speech outline ahead of session."),
        MeritBadgeEntity("family-life", "Family Life", true, "Home & Community", "Req 3: 90-day home duties log||Req 4: Individual home project||Req 5: Family project||Req 6b: Hold family meeting", "Ensure parent/guardian approval before starting project."),
        MeritBadgeEntity("healthcare-professions", "Healthcare Professions", false, "Health & Wellness", "Req 5: Interview a healthcare professional||Req 9: Community healthcare service exploration", "Easy to connect with clinical experience and CCMA insights."),
        MeritBadgeEntity("disabilities-awareness", "Disabilities Awareness", false, "Community & Citizenship", "Req 2: Visit agency serving people with disabilities||Req 4: Accessibility visit at school or meeting place", "Emphasize respectful people-first language and practical awareness."),
        MeritBadgeEntity("athletics", "Athletics", false, "Sports & Fitness", "Req 3: 4-month athletic activity log||Req 5: Participate in competitive athletic events", "Pairs nicely with spring/fall youth sports seasons."),
        MeritBadgeEntity("artificial-intelligence", "Artificial Intelligence", false, "STEM & Innovation", "Req 2: Review AI concepts & responsible use||Req 5: Complete practical AI workflow project", "Focus on verification, privacy, and honest academic use."),
        MeritBadgeEntity("astronomy", "Astronomy", false, "STEM & Outdoor", "Req 4c & 5b: Night sky observation log||Req 6b: Sketch Moon phases over 4+ days||Req 8: Visit planetarium or star party", "Check clear-sky forecast for evening observation check-ins."),
        MeritBadgeEntity("space-exploration", "Space Exploration", false, "STEM & Outdoor", "Req 3: Build, launch, and recover model rocket||Req 5: Research historic & future space missions", "Confirm safe launch field and model rocket safety code."),
        MeritBadgeEntity("competitive-gaming", "Competitive Gaming", false, "Technology & Sportsmanship", "Req 2: Personal Safety Awareness & healthy play plan||Req 5: Practice & sportsmanship reflection log", "Highlight teamwork, communication, and screen-time balance."),
        MeritBadgeEntity("geocaching", "Geocaching", false, "Outdoor Skills", "Req 7: Find 3 geocaches with parent/buddy||Req 8: Participate in CITO or cache activity", "Great fit for French Creek State Park / Hopewell trails."),
        MeritBadgeEntity("journalism", "Journalism", false, "Communication & Arts", "Req 2a/2b: Visit local newsroom or station||Req 4: Attend and report on a community event", "Review fact-checking and interviewing basics."),
        MeritBadgeEntity("music", "Music", false, "Communication & Arts", "Req 3: Attend concert, interview musician, or perform||Req 4: Teach songs or lead musical group", "Great tie-in for school band and marching band Scouts."),
        MeritBadgeEntity("american-labor", "American Labor", false, "Citizenship & Heritage", "Req 2: Visit labor site or interview representative||Req 5: Analyze current workplace/labor news", "Discuss workplace safety, history, and PA industrial heritage."),
        MeritBadgeEntity("truck-transportation", "Truck Transportation", false, "Trades & Logistics", "Req 1: List major truck lines in community||Req 4: Visit truck terminal or distribution center", "Discuss highway safety, logistics, and PA freight corridors."),
    )

    fun clinics(): List<ClinicEntity> = listOf(
        // Pennsylvania (40 Clinics)
        ClinicEntity("douglassville", "Douglassville (Birdsboro)", 3.5, 10, "US-422 E — closest home clinic", "258 Benjamin Franklin Hwy E, Birdsboro, PA 19508", "PA"),
        ClinicEntity("exeter", "Exeter (Reading)", 8.2, 16, "US-422 W toward Exeter Twp", "6 Hearthstone Ct, Ste 200, Reading, PA 19606", "PA"),
        ClinicEntity("pottstown", "Pottstown", 10.4, 18, "US-422 E to E High St", "2093 E High St, Pottstown, PA 19464", "PA"),
        ClinicEntity("wyomissing", "Wyomissing", 14.5, 24, "US-422 W through Reading bypass", "1134 Penn Ave, Wyomissing, PA 19610", "PA"),
        ClinicEntity("west-lawn", "West Lawn", 16.2, 26, "US-422 W to Penn Ave", "2128 Penn Ave, West Lawn, PA 19609", "PA"),
        ClinicEntity("exton", "Exton", 21.5, 32, "PA-345 S / PA-100 S to Wharton Blvd", "662 Wharton Blvd, Exton, PA 19341", "PA"),
        ClinicEntity("oaks", "Oaks", 22.4, 29, "US-422 E to Oaks exit", "400 Cresson Blvd, Ste 320, Oaks, PA 19456", "PA"),
        ClinicEntity("kutztown", "Kutztown", 23.0, 34, "PA-662 N to US-222 N", "15050 Kutztown Rd, 1st Fl, Kutztown, PA 19530", "PA"),
        ClinicEntity("king-of-prussia", "King of Prussia", 28.0, 36, "US-422 E to Mall Blvd", "200 Mall Blvd, King of Prussia, PA 19406", "PA"),
        ClinicEntity("west-chester", "West Chester", 28.2, 40, "PA-100 S to E Marshall St", "606 E Marshall St, Ste 107, West Chester, PA 19380", "PA"),
        ClinicEntity("macungie", "Macungie", 28.5, 42, "PA-562 E / PA-100 N to Brookside Rd", "3760 Brookside Rd, Macungie, PA 18062", "PA"),
        ClinicEntity("lansdale", "Lansdale", 33.5, 46, "US-422 E to PA-113 N / Broad St", "1709 Broad St, Lansdale, PA 19446", "PA"),
        ClinicEntity("plymouth-meeting", "Plymouth Meeting", 34.8, 44, "US-422 E to I-76 E / I-476 N", "633 W Germantown Pike, Ste 103, Plymouth Meeting, PA 19462", "PA"),
        ClinicEntity("lancaster", "Lancaster", 36.0, 48, "US-222 S to US-30 W / Rohrerstown Rd", "150 Farmington Ln, Ste 4, Lancaster, PA 17601", "PA"),
        ClinicEntity("bryn-mawr", "Bryn Mawr", 37.0, 48, "US-422 E to I-76 E & I-476 S", "945 E Haverford Rd, Ste B, Bryn Mawr, PA 19010", "PA"),
        ClinicEntity("roxborough", "Roxborough (Phila.)", 38.6, 50, "US-422 E to I-76 E (Green Ln / Ridge Ave)", "525 Jamestown St, Ste 205, Philadelphia, PA 19128", "PA"),
        ClinicEntity("whitehall", "Whitehall", 39.8, 52, "PA-100 N to US-22 E & PA-145 N", "3360 MacArthur Rd, Whitehall, PA 18052", "PA"),
        ClinicEntity("schnecksville", "Schnecksville", 41.5, 56, "PA-100 N to PA-309 N", "4110 Independence Dr, Ste 300, Schnecksville, PA 18078", "PA"),
        ClinicEntity("drexel-hill", "Drexel Hill", 42.0, 54, "US-422 E to I-476 S & US-1 S", "2217-2223 Garrett Rd, Drexel Hill, PA 19026", "PA"),
        ClinicEntity("laurys-station", "Laurys Station", 43.2, 57, "PA-100 N to US-22 E & PA-145 N", "5649 Wynnewood Dr, Ste 202, Laurys Station, PA 18059", "PA"),
        ClinicEntity("hatboro", "Hatboro", 44.5, 56, "US-422 E to I-276 E (Willow Grove exit)", "331 N York Rd, Ste C, Hatboro, PA 19040", "PA"),
        ClinicEntity("annville", "Annville", 45.5, 56, "US-422 W through Lebanon to E Main St", "742 E Main St, Annville, PA 17003", "PA"),
        ClinicEntity("ridley-park", "Ridley Park", 46.5, 56, "US-422 E to I-476 S (MacDade Blvd)", "1 Bartol Ave, Ste 103, Ridley Park, PA 19078", "PA"),
        ClinicEntity("doylestown", "Doylestown (Hyde Park)", 47.5, 62, "PA-100 N / PA-663 E to PA-309 S & US-202 N", "3900 Mechanicsville Rd, Bldg 500, Ste 512, Doylestown, PA 18902", "PA"),
        ClinicEntity("south-philly", "South Philly (Phila.)", 48.0, 60, "US-422 E to I-76 E (S Broad St)", "1930 S Broad St, Ste 21, Philadelphia, PA 19145", "PA"),
        ClinicEntity("port-richmond", "Port Richmond (Phila.)", 49.2, 62, "US-422 E to I-76 E & I-676 E / I-95 N", "2310 E Allegheny Ave, Philadelphia, PA 19134", "PA"),
        ClinicEntity("lexington-park", "Lexington Park (Phila.)", 52.0, 64, "US-422 E to I-276 E & US-1 S (Roosevelt Blvd)", "8001 Roosevelt Blvd, Ste 307, Philadelphia, PA 19152", "PA"),
        ClinicEntity("nephi", "Northeast Philly (NEPHI)", 53.5, 64, "US-422 E to I-276 E & US-1 S", "9501 Roosevelt Blvd, Ste 508, Philadelphia, PA 19114", "PA"),
        ClinicEntity("bensalem-bristol", "Bensalem — Bristol Rd", 54.8, 63, "US-422 E to I-276 E (Bensalem exit)", "3101 Bristol Rd, Ste 4, Bensalem, PA 19020", "PA"),
        ClinicEntity("torresdale", "Torresdale (Phila.)", 55.6, 66, "US-422 E to I-276 E & Woodhaven Rd", "10800 Knights Rd, Ste 210, Philadelphia, PA 19114", "PA"),
        ClinicEntity("bensalem-street", "Bensalem — Street Rd", 56.2, 65, "US-422 E to I-276 E to Street Rd E", "1950 Street Rd, Ste 100, Bensalem, PA 19020", "PA"),
        ClinicEntity("newtown", "Newtown", 58.5, 70, "US-422 E to I-276 E & PA-332 E", "509 Washington Ave, Newtown, PA 18940", "PA"),
        ClinicEntity("york-pine-grove", "York — Pine Grove", 59.5, 72, "US-222 S to US-30 W & I-83 S", "400 Pine Grove Commons, York, PA 17403", "PA"),
        ClinicEntity("oxford-valley", "Yardley — Oxford Valley", 60.5, 70, "US-422 E to I-276 E & US-1 N", "385 Oxford Valley Rd, Bldg 400, Ste 420, Yardley, PA 19067", "PA"),
        ClinicEntity("york-powder-mill", "York — Powder Mill", 61.0, 74, "US-222 S to US-30 W & I-83 S (Exit 14)", "1936 Powder Mill Rd, York, PA 17402", "PA"),
        ClinicEntity("yardley-floral-vale", "Yardley — Floral Vale", 62.0, 72, "US-422 E to I-276 E & I-295 E", "209 Floral Vale Blvd, Yardley, PA 19067", "PA"),
        ClinicEntity("hanover", "Hanover", 72.0, 86, "US-222 S to US-30 W & PA-116", "250 Fame Ave, Ste 205, Hanover, PA 17331", "PA"),
        ClinicEntity("east-stroudsburg", "East Stroudsburg", 78.5, 92, "PA-100 N to US-22 E, PA-33 N & I-80 E", "East Stroudsburg Clinic, East Stroudsburg, PA 18301", "PA"),
        ClinicEntity("lewisburg", "Lewisburg", 92.0, 106, "I-78 W to PA-61 N / US-15 N", "55 N 5th St, Lewisburg, PA 17837", "PA"),
        ClinicEntity("chambersburg", "Chambersburg", 112.0, 118, "I-76 W (PA Turnpike) to I-81 S (Exit 17)", "1942 Scotland Ave, Chambersburg, PA 17201", "PA"),

        // Delaware (7 Clinics)
        ClinicEntity("hockessin-de", "Hockessin (DE)", 43.5, 58, "PA-100 S / US-202 S to PA-41 S / DE-7 S", "6300 Limestone Rd, Ste A & B, Hockessin, DE 19707", "DE"),
        ClinicEntity("north-wilmington-de", "North Wilmington (DE)", 44.0, 56, "PA-100 S to US-202 S into N Wilmington", "3569 Silverside Rd, Ste C, Wilmington, DE 19810", "DE"),
        ClinicEntity("newark-de", "Newark (DE)", 52.5, 68, "PA-100 S / PA-82 S to DE-7 S & DE-273", "774 Christiana Rd, Ste 107, Newark, DE 19713", "DE"),
        ClinicEntity("middletown-de", "Middletown (DE)", 66.0, 82, "PA-10 S / US-1 S to DE-896 S / US-301 S", "212 Carter Dr, Ste A, Middletown, DE 19709", "DE"),
        ClinicEntity("dover-governors-de", "Dover — Governors Ave (DE)", 91.0, 108, "US-202 S to I-95 S & DE-1 S to Dover", "1058 S Governors Ave, Unit 101, Dover, DE 19904", "DE"),
        ClinicEntity("dover-wolf-creek-de", "Dover — Wolf Creek (DE)", 92.5, 110, "US-202 S to I-95 S & DE-1 S (Exit 97)", "95 Wolf Creek Blvd, Unit 1, Dover, DE 19901", "DE"),
        ClinicEntity("lewes-de", "Lewes (DE)", 128.0, 148, "US-202 S to DE-1 S & US-9 E / Savannah Rd", "353 Savannah Rd, Lewes, DE 19958", "DE"),

        // Maryland (4 Clinics)
        ClinicEntity("sparks-md", "Sparks (MD)", 84.5, 96, "US-222 S to US-30 W & I-83 S into MD", "10 Fila Way, Ste 205, Sparks Glencoe, MD 21152", "MD"),
        ClinicEntity("westminster-md", "Westminster (MD)", 91.5, 108, "US-222 S to US-30 W, PA-94 S & MD-97 S", "535 Old Westminster Pike, Ste 100, Westminster, MD 21157", "MD"),
        ClinicEntity("owings-mills-md", "Owings Mills (MD)", 98.0, 112, "US-222 S to I-83 S, I-695 W & I-795 N", "21 Crossroads Dr, Ste 255, Owings Mills, MD 21117", "MD"),
        ClinicEntity("catonsville-md", "Catonsville (MD)", 106.0, 118, "US-222 S to I-83 S & I-695 W (Exit 12C)", "716 Maiden Choice Ln, Ste 305, Catonsville, MD 21228", "MD"),
    ).sortedBy { it.oneWayMiles }

    val LEGACY_DEMO_SCOUT_IDS = listOf("sp-1", "sp-2", "sp-3", "sp-4")
    val LEGACY_DEMO_MB_SESSION_IDS = listOf("mb-1", "mb-2")
    val LEGACY_DEMO_SHIFT_IDS = listOf("sh-1", "sh-2", "sh-3", "sh-4")
    val LEGACY_DEMO_COUNCIL_IDS = listOf("ce-4", "ce-5", "ce-6")
    val UNKNOWN_SAMPLE_NAMES = setOf("Mason K.", "Landon R.", "Nolan P.")

    suspend fun populateIfEmpty(dao: GeistDao) {
        if (dao.countMeritBadges() > 0) return

        val today = LocalDate.now()
        val nextWed = nextDay(today, DayOfWeek.WEDNESDAY)

        dao.insertSettings(
            listOf(
                SettingEntity("theme", "system"),
                SettingEntity("frontierFilterMode", "dim"),
                SettingEntity("activeVehicleId", "kia-2023"),
                SettingEntity("updateRepoSlug", "geisty3-design/geist-command-center-android"),
                SettingEntity("onlyOwnedCalendars", "true"),
                SettingEntity("purgedDemoUnknownNames_v180", "true"),
                SettingEntity("dannyLastContact", today.minusDays(6).toString()),
                SettingEntity("dannyCadenceDays", "7"),
                SettingEntity("dannyNotes", "Catch up with Danny in South Carolina — check how work and the weekend went."),
            )
        )

        dao.insertMeritBadges(meritBadges())

        // Keep only real Frontier District Roundtable guardrail anchor — zero made-up Scouts or unknown names
        dao.insertCouncilEvents(
            listOf(
                CouncilEventEntity(
                    "ce-1",
                    "Frontier District Roundtable",
                    nextWed.toString(),
                    "19:00",
                    "Frontier District",
                    "Frontier",
                    "Roundtable",
                    "Monthly Frontier District Roundtable.",
                ),
            )
        )

        dao.insertClinics(clinics())

        dao.insertVehicles(
            listOf(
                VehicleEntity("kia-2023", "My 2023 Kia Soul", "Me", 2023, 38420, 34800, 5000, 33500, 7500, "2027-04", "Primary Travel CCMA commuter — full synthetic 0W-20 every 5,000 mi."),
                VehicleEntity("kia-2016", "Alyssa's 2016 Kia Soul", "Alyssa", 2016, 94150, 90200, 5000, 88000, 7500, "2027-06", "Check wiper blades & cabin air filter at next oil service."),
            )
        )

        dao.insertDowntimeGames(
            listOf(
                DowntimeGameEntity("cfb26", "College Football 26", "Dynasty Mode", "Penn State Nittany Lions", "Year 1 — Week 1", "0-0", "Dynasty recruiting & gameplan scratchpad."),
                DowntimeGameEntity("madden26", "Madden 26", "Franchise Mode", "Philadelphia Eagles", "Season 1 — Week 1", "0-0", "Franchise roster & draft board scratchpad."),
            )
        )

        dao.insertPhillyTeams(
            listOf(
                PhillyTeamEntity("phillies", "Phillies", "MLB", "—", "Tap Live Sync", "Upcoming", "Phillies notes & pitching watch."),
                PhillyTeamEntity("eagles", "Eagles", "NFL", "—", "Tap Live Sync", "Upcoming", "Eagles notes & gameplan watch."),
                PhillyTeamEntity("sixers", "Sixers", "NBA", "—", "Tap Live Sync", "Upcoming", "Sixers notes & rotation watch."),
                PhillyTeamEntity("flyers", "Flyers", "NHL", "—", "Tap Live Sync", "Upcoming", "Flyers notes & lineup watch."),
            )
        )

        dao.insertCredentialsIgnore(defaultCredentials())
    }

    fun defaultCredentials(): List<CredentialEntity> = listOf(
        CredentialEntity(
            id = "cred-ccma",
            title = "CCMA Certification (NHA)",
            category = "Clinical",
            credentialNumber = "",
            expirationDateIso = "",
            ceuEarned = 0.0,
            ceuTarget = 10.0,
            referenceUrl = "",
            notes = "Track renewal date & 10.0 continuing education (CEU) credits per 2-year cycle.",
        ),
        CredentialEntity(
            id = "cred-bls",
            title = "BLS / CPR Healthcare Provider",
            category = "Clinical",
            credentialNumber = "",
            expirationDateIso = "",
            ceuEarned = 0.0,
            ceuTarget = 0.0,
            referenceUrl = "",
            notes = "2-year CPR / AED renewal card.",
        ),
        CredentialEntity(
            id = "cred-ypt",
            title = "Scouting America Youth Protection (YPT)",
            category = "Scouting",
            credentialNumber = "",
            expirationDateIso = "",
            ceuEarned = 0.0,
            ceuTarget = 0.0,
            referenceUrl = "",
            notes = "Required current YPT for Merit Badge Counselor & Frontier District Unit Commissioner.",
        ),
        CredentialEntity(
            id = "cred-pa-clearances",
            title = "PA Child Abuse & State Clearances",
            category = "Scouting",
            credentialNumber = "",
            expirationDateIso = "",
            ceuEarned = 0.0,
            ceuTarget = 0.0,
            referenceUrl = "",
            notes = "PA volunteer / clinical background clearances.",
        ),
    )
}

