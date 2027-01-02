package com.geist.commandcenter

import com.geist.commandcenter.data.CommuteMath
import com.geist.commandcenter.data.JournalMath
import com.geist.commandcenter.data.JournalPrompts
import com.geist.commandcenter.data.SeedData
import com.geist.commandcenter.data.WeeklyGuardrails
import com.geist.commandcenter.network.AppUpdater
import com.geist.commandcenter.network.GoogleDeviceBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DomainLogicTest {

    @Test
    fun weeklyGuardrailsBlockWedThuFriSunAndAllowMonTueSat() {
        assertTrue(WeeklyGuardrails.ruleFor(DayOfWeek.MONDAY).allowed)
        assertTrue(WeeklyGuardrails.ruleFor(DayOfWeek.TUESDAY).allowed)
        assertTrue(WeeklyGuardrails.ruleFor(DayOfWeek.SATURDAY).allowed)

        val wed = WeeklyGuardrails.ruleFor(DayOfWeek.WEDNESDAY)
        assertFalse(wed.allowed)
        assertTrue(wed.label.contains("Roundtable"))

        assertFalse(WeeklyGuardrails.ruleFor(DayOfWeek.THURSDAY).allowed)
        assertFalse(WeeklyGuardrails.ruleFor(DayOfWeek.FRIDAY).allowed)
        assertFalse(WeeklyGuardrails.ruleFor(DayOfWeek.SUNDAY).allowed)
    }

    @Test
    fun seedDataContainsAll18MeritBadgesAndAll51ClinicsAcrossPaDeMd() {
        assertEquals(18, SeedData.meritBadges().size)
        val clinics = SeedData.clinics()
        assertEquals(51, clinics.size)
        assertEquals(40, clinics.count { it.state == "PA" })
        assertEquals(7, clinics.count { it.state == "DE" })
        assertEquals(4, clinics.count { it.state == "MD" })
        val ids = clinics.map { it.id }.toSet()
        listOf("douglassville", "exeter", "pottstown", "wyomissing", "kutztown", "macungie", "lancaster", "schnecksville", "hanover", "lewisburg").forEach {
            assertTrue("Expected clinic id $it", ids.contains(it))
        }
    }

    @Test
    fun commuteLeaveByRoundTripAndReimbursementMathAreAccurate() {
        // Home-cluster non-reimbursable offices: Pottstown, Douglassville, Exeter, Wyomissing, West Lawn -> $0.00 reimb, full car miles!
        val exeterRt = CommuteMath.roundTripMiles(8.2)
        assertEquals(16.4, exeterRt, 0.01)
        listOf("pottstown", "douglassville", "exeter", "wyomissing", "west-lawn").forEach { nonReimbId ->
            assertFalse("Expected $nonReimbId to be non-reimbursable", CommuteMath.isClinicReimbursable(nonReimbId))
            assertEquals(0.0, CommuteMath.reimbursableMiles(32.4, 6.9, nonReimbId), 0.01)
            assertEquals(0.0, CommuteMath.reimbursementDollars(32.4, 6.9, 0.76, nonReimbId), 0.01)
        }

        // Eligible clinics (e.g. Kutztown 23.0 mi one-way -> 46.0 RT - 6.9 = 39.1 mi * $0.76 = $29.72)
        val kutztownRt = CommuteMath.roundTripMiles(23.0)
        assertEquals(46.0, kutztownRt, 0.01)
        assertTrue(CommuteMath.isClinicReimbursable("kutztown"))
        assertEquals(39.1, CommuteMath.reimbursableMiles(kutztownRt, 6.9, "kutztown"), 0.01)
        assertEquals(29.72, CommuteMath.reimbursementDollars(kutztownRt, 6.9, 0.76, "kutztown"), 0.01)
        assertEquals("$29.72", CommuteMath.formatUsd(29.72))

        assertEquals("07:29", CommuteMath.computeLeaveBy24("08:00", driveMinutes = 16, bufferMinutes = 15))
        assertEquals("7:29 AM", CommuteMath.formatTime12h("07:29"))
    }

    @Test
    fun journalPromptsAndStreakTrackingWorkCorrectly() {
        assertEquals(5, JournalPrompts.morning.size)
        assertEquals(5, JournalPrompts.evening.size)
        val today = LocalDate.of(2026, 12, 16)
        val streaks = JournalMath.computeStreaks(
            listOf("2026-12-13", "2026-12-14", "2026-12-15", "2026-12-16"),
            today = today,
        )
        assertEquals(4, streaks.currentStreak)
        assertEquals(4, streaks.bestStreak)
    }

    @Test
    fun semanticVersionComparisonDetectsNewerReleases() {
        assertTrue(AppUpdater.isRemoteVersionNewer("2.1.0", "2.0.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("2.0.0", "1.9.2"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.9.2", "1.9.1"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.9.1", "1.9.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.9.0", "1.8.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.8.0", "1.7.2"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.7.2", "1.7.1"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.7.1", "1.7.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.7.0", "1.6.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("2.1.0", "2.1.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("1.0.9", "1.1.0"))
        assertEquals("Geisty3@gmail.com", com.geist.commandcenter.ui.GeistViewModel.DEFAULT_GOOGLE_ACCOUNT_EMAIL)
    }

    @Test
    fun timeClockMathCalculatesNetHoursBreakDeductionsAndOvertime() {
        val inMs = 1_700_000_000_000L
        val outMs = inMs + (8L * 3600_000L) + (30L * 60_000L) // 8h 30m gross
        val entry = com.geist.commandcenter.data.TimeEntryEntity(
            id = "te-1",
            dateIso = "2026-12-18",
            clinicId = "exeter",
            clockInTime = "08:00",
            clockOutTime = "16:30",
            clockInEpochMs = inMs,
            clockOutEpochMs = outMs,
            breakMinutes = 30, // 30m lunch -> 8.00 net hrs
            breakStartEpochMs = 0L,
            notes = "Mohs clinic",
        )
        val netSec = com.geist.commandcenter.data.TimeClockMath.netWorkedSeconds(entry, outMs)
        assertEquals(8L * 3600L, netSec)
        assertEquals(8.0, com.geist.commandcenter.data.TimeClockMath.decimalHours(netSec), 0.001)
        assertEquals("08:00:00", com.geist.commandcenter.data.TimeClockMath.formatHhMmSs(netSec))
        assertEquals("8h 00m", com.geist.commandcenter.data.TimeClockMath.formatHoursMinutes(netSec))

        val (reg, ot) = com.geist.commandcenter.data.TimeClockMath.splitRegularAndOvertimeHours(43.75, 40.0)
        assertEquals(40.0, reg, 0.001)
        assertEquals(3.75, ot, 0.001)
    }

    @Test
    fun gpsRadarCredentialsYptBuilderCsvExportsAndWeatherBuffersWork() {
        val clinics = SeedData.clinics()
        val exeterCoord = com.geist.commandcenter.data.ClinicGeoRadar.coordForClinic("exeter")
        val nearest = com.geist.commandcenter.data.ClinicGeoRadar.findNearestClinic(exeterCoord.lat, exeterCoord.lon, clinics)
        assertEquals("exeter", nearest?.clinicId)
        assertEquals(0.0, nearest?.distanceMiles ?: 1.0, 0.05)

        val today = LocalDate.of(2026, 12, 18)
        val (soonStatus, soonDays) = com.geist.commandcenter.data.CredentialMath.evaluateExpiration("2027-01-17", today)
        assertEquals(com.geist.commandcenter.data.CredentialMath.Status.DUE_SOON, soonStatus)
        assertEquals(30L, soonDays)

        val firstAid = SeedData.meritBadges().first { it.id == "first-aid" }
        val yptMsg = com.geist.commandcenter.data.BlueCardMessageBuilder.buildYptCompliantProgressMessage(
            scoutName = "Aubree",
            troop = "Troop 595",
            badge = firstAid,
            donePrereqs = listOf(firstAid.prerequisitesList().first()),
            statusLabel = "Counseling",
            fromDate = today,
        )
        assertTrue(yptMsg.contains("Youth Protection Reminder"))
        assertTrue(yptMsg.contains("First Aid"))

        val (regPay, otPay, totalPay) = com.geist.commandcenter.data.PayrollExportFormatter.estimateGrossPay(40.0, 2.0, 25.0, 1.5)
        assertEquals(1000.0, regPay, 0.01)
        assertEquals(75.0, otPay, 0.01)
        assertEquals(1075.0, totalPay, 0.01)

        val (snowLabel, snowBuf) = com.geist.commandcenter.network.CommuteWeatherClient.decodeWmoWeather(73)
        assertEquals("Snow", snowLabel)
        assertEquals(20, snowBuf)
    }

    @Test
    fun googleOAuthDefaultClientIdRequestsCalendarDriveAndGmailOnly() {
        assertEquals(
            "1060786127983-2prq4en2t2613hntap74nt1k1du98grq.apps.googleusercontent.com",
            com.geist.commandcenter.network.GoogleWorkspaceRestClient.resolveClientId("")
        )
        val scopes = com.geist.commandcenter.network.GoogleWorkspaceRestClient.ANDROID_AUTH_TOKEN_TYPE
        assertTrue(scopes.startsWith("oauth2:https://www.googleapis.com/auth/"))
        assertTrue(scopes.contains("https://www.googleapis.com/auth/calendar.events"))
        assertTrue(scopes.contains("https://www.googleapis.com/auth/drive.file"))
        assertTrue(scopes.contains("https://www.googleapis.com/auth/gmail.readonly"))
        assertFalse(scopes.contains("tasks"))
    }

    @Test
    fun geistGoogleCalendarSyncKeyExtractionHandlesTaggedAndExternalDescriptions() {
        assertEquals(
            "mb:session-123",
            GoogleDeviceBridge.extractGeistSyncKey("Scouting America MB Counseling\n\n[GEIST_ID:mb:session-123]")
        )
        assertEquals(
            "shift:exeter-1",
            GoogleDeviceBridge.extractGeistSyncKey("Leave Birdsboro 19508 by 7:15 AM [GEIST_ID:shift:exeter-1]")
        )
        assertEquals("", GoogleDeviceBridge.extractGeistSyncKey("Dentist appointment at 2pm"))
        assertEquals("", GoogleDeviceBridge.extractGeistSyncKey(null))
    }

    @Test
    fun autopilotEngineDetectsClinicsMeritBadgesAndFamilyEventsWithoutFalsePositives() {
        val clinics = SeedData.clinics()
        val badges = SeedData.meritBadges()

        // Should match Dermatology Partners shift in Exeter
        val exeter = com.geist.commandcenter.autopilot.AutopilotEngine.detectClinicForEvent(
            title = "Derm Partners Shift - Exeter",
            location = "",
            clinics = clinics,
        )
        assertEquals("exeter", exeter?.id)

        // Should NOT falsely match unrelated personal dinner in Lancaster without clinic context
        val dinner = com.geist.commandcenter.autopilot.AutopilotEngine.detectClinicForEvent(
            title = "Dinner in Lancaster",
            location = "Downtown Restaurant",
            clinics = clinics,
        )
        assertEquals(null, dinner)

        // Should match Merit Badge session on Monday (2026-12-21), and reject on Wednesday (2026-12-23)
        val mbMon = com.geist.commandcenter.autopilot.AutopilotEngine.detectMeritBadgeForEvent(
            title = "Merit Badge Counseling: First Aid — Alex T.",
            dateIso = "2026-12-21",
            badges = badges,
        )
        assertEquals("first-aid", mbMon?.first?.id)
        assertEquals("Alex T.", mbMon?.second)

        val mbWed = com.geist.commandcenter.autopilot.AutopilotEngine.detectMeritBadgeForEvent(
            title = "Merit Badge Counseling: First Aid",
            dateIso = "2026-12-23",
            badges = badges,
        )
        assertEquals(null, mbWed)

        // Should match Aubree Softball & BICYFL Scorekeeping
        val softball = com.geist.commandcenter.autopilot.AutopilotEngine.detectFamilyLaneForEvent("Aubree Softball Practice")
        assertEquals("aubree", softball?.first)

        val bicyfl = com.geist.commandcenter.autopilot.AutopilotEngine.detectFamilyLaneForEvent("BICYFL Scorekeeping Press Box")
        assertEquals("football", bicyfl?.first)
    }

    @Test
    fun familyAndPortabilityToolsEncodeQrEtaAndYouthAdvancementCorrectly() {
        assertEquals(com.geist.commandcenter.data.FamilyProfile.YOU, com.geist.commandcenter.data.FamilyProfile.fromId(""))
        assertEquals(com.geist.commandcenter.data.FamilyProfile.ALYSSA, com.geist.commandcenter.data.FamilyProfile.fromId("alyssa"))
        assertFalse(com.geist.commandcenter.data.FamilyProfile.ALYSSA.isVaultOwner)
        assertTrue(com.geist.commandcenter.data.FamilyProfile.YOU.isVaultOwner)

        val toggled = com.geist.commandcenter.data.YouthScoutAdvancement.toggleDoneId("", "aubree-life-1")
        assertEquals(setOf("aubree-life-1"), com.geist.commandcenter.data.YouthScoutAdvancement.parseDoneIds(toggled))
        val untoggled = com.geist.commandcenter.data.YouthScoutAdvancement.toggleDoneId(toggled, "aubree-life-1")
        assertTrue(com.geist.commandcenter.data.YouthScoutAdvancement.parseDoneIds(untoggled).isEmpty())

        val lancaster = SeedData.clinics().first { it.id == "lancaster" }
        val eta = com.geist.commandcenter.data.HeadingHomeEtaBuilder.build(lancaster, java.time.LocalTime.of(16, 30))
        assertTrue(eta.smsBody.contains("Lancaster"))
        assertTrue(eta.smsBody.contains("Birdsboro"))

        val qr = com.geist.commandcenter.data.QrMatrixEncoder.encode("https://geisty3-design.github.io/geist-command-center/?profile=alyssa")
        assertEquals(37, qr.size)
        assertEquals(37, qr[0].size)
        // Finder pattern top-left corner (0,0) and center (3,3) must be dark, separator (7,0) light
        assertTrue(qr[0][0])
        assertTrue(qr[3][3])
        assertFalse(qr[7][0])
        // Dark module at (29, 8)
        assertTrue(qr[29][8])
    }

    @Test
    fun ocrParserExtractsClinicShiftsServiceStickersAndCredentials() {
        val clinics = SeedData.clinics()
        val refDate = LocalDate.of(2026, 12, 18)

        val scheduleOcr = """
            Dermatology Partners Travel CCMA Rotation
            12/21/2026 Lancaster 7:30a - 4:00p
            12/22/2026 Exeter 08:00 - 16:30
            Dec 24 Lewisburg 8:00 AM to 4:30 PM
        """.trimIndent()
        val shifts = com.geist.commandcenter.ocr.OcrScheduleParser.parseClinicShifts(scheduleOcr, clinics, refDate)
        assertEquals(3, shifts.size)
        assertEquals("lancaster", shifts[0].clinicId)
        assertEquals("2026-12-21", shifts[0].dateIso)
        assertEquals("07:30", shifts[0].startTime)
        assertEquals("16:00", shifts[0].endTime)
        assertTrue(shifts[0].isReimbursable)

        assertEquals("exeter", shifts[1].clinicId)
        assertFalse(shifts[1].isReimbursable) // 5-office local rule

        assertEquals("lewisburg", shifts[2].clinicId)
        assertEquals("2026-12-24", shifts[2].dateIso)

        val stickerOcr = """
            KIA SERVICE CENTER - BIRDSBORO 19508
            12/18/2026 Full Synthetic Oil & Tire Rotation
            Current Odometer: 42,850 mi
        """.trimIndent()
        val service = com.geist.commandcenter.ocr.OcrScheduleParser.parseServiceStickerOrReceipt(stickerOcr, refDate)
        assertEquals(42850, service.odometer)
        assertEquals("Oil + Tire Rotation", service.serviceType)
        assertEquals("2026-12-18", service.dateIso)

        val yptOcr = """
            Scouting America Youth Protection Training (YPT)
            Member ID: 138492011
            Valid Thru: 09/30/2028
        """.trimIndent()
        val cred = com.geist.commandcenter.ocr.OcrScheduleParser.parseCredentialCard(yptOcr, refDate)
        assertEquals("Scouting", cred.category)
        assertEquals("138492011", cred.credentialNumber)
        assertEquals("2028-09-30", cred.expirationDateIso)
    }

    @Test
    fun wave3VoiceScorekeeperFloatProfitCalculatorAnd18BadgeLessonDeckWork() {
        // 1. Sideline Voice Scorekeeper & Coaching Dictation
        val tdHome = com.geist.commandcenter.data.SidelineVoiceParser.parse("Touchdown Home", "bicyfl", "Birdsboro", "Exeter")
        assertTrue(tdHome is com.geist.commandcenter.data.SidelineVoiceAction.ScoreDelta)
        assertEquals(6, (tdHome as com.geist.commandcenter.data.SidelineVoiceAction.ScoreDelta).delta)
        assertTrue(tdHome.isHome)

        val fgAway = com.geist.commandcenter.data.SidelineVoiceParser.parse("Field goal visitor", "bicyfl")
        assertTrue(fgAway is com.geist.commandcenter.data.SidelineVoiceAction.ScoreDelta)
        assertEquals(3, (fgAway as com.geist.commandcenter.data.SidelineVoiceAction.ScoreDelta).delta)
        assertFalse(fgAway.isHome)

        val coachNote = com.geist.commandcenter.data.SidelineVoiceParser.parse(
            "Coaching note: work on weak-side contain Thursday",
            "bicyfl",
        )
        assertTrue(coachNote is com.geist.commandcenter.data.SidelineVoiceAction.CoachingNote)
        assertEquals(
            "Work on weak-side contain Thursday",
            (coachNote as com.geist.commandcenter.data.SidelineVoiceAction.CoachingNote).text,
        )

        val strikeCmd = com.geist.commandcenter.data.SidelineVoiceParser.parse("Strike", "diamond")
        assertTrue(strikeCmd is com.geist.commandcenter.data.SidelineVoiceAction.DiamondCount)
        assertEquals("strike", (strikeCmd as com.geist.commandcenter.data.SidelineVoiceAction.DiamondCount).kind)

        // 2. Smart Float-Shift What-If Profit Calculator (Reimbursable Lancaster vs Local Exeter $0 rule + OT split)
        val clinics = SeedData.clinics()
        val lancaster = clinics.first { it.id == "lancaster" }
        val exeter = clinics.first { it.id == "exeter" }

        val evalLancasterOt = com.geist.commandcenter.data.FloatShiftCalculator.evaluate(
            clinic = lancaster,
            shiftHours = 8.0,
            currentWeekHours = 36.0, // 4h Reg + 4h OT!
            hourlyRate = 25.0,
            otMultiplier = 1.5,
            kiaMpg = 31.0,
            gasPricePerGal = 3.25,
        )
        assertEquals(4.0, evalLancasterOt.regularHoursAdded, 0.01)
        assertEquals(4.0, evalLancasterOt.overtimeHoursAdded, 0.01)
        assertEquals(250.0, evalLancasterOt.grossWagesUsd, 0.01) // 4*25 + 4*37.50 = 250
        assertTrue(evalLancasterOt.mileagePayoutUsd > 35.0)
        assertTrue(evalLancasterOt.totalNetTakeHomeUsd > evalLancasterOt.grossWagesUsd)

        val evalExeterLocal = com.geist.commandcenter.data.FloatShiftCalculator.evaluate(
            clinic = exeter,
            shiftHours = 8.0,
            currentWeekHours = 36.0,
            hourlyRate = 25.0,
        )
        assertEquals(0.0, evalExeterLocal.mileagePayoutUsd, 0.01) // 5-office $0 rule strictly enforced!

        // 3. All 18 Pre-Loaded Merit Badges have custom Counselor Lesson Decks
        assertEquals(18, com.geist.commandcenter.data.MeritBadgeLessonCatalog.allPlansCount())
        SeedData.meritBadges().forEach { badge ->
            val plan = com.geist.commandcenter.data.MeritBadgeLessonCatalog.planFor(badge.id)
            assertEquals(3, plan.scenarios.size)
            assertEquals(3, plan.verificationCheckpoints.size)
        }
    }

    @Test
    fun wave4CorridorPairingDannyRingAndWeekAheadReadinessWork() {
        val clinics = SeedData.clinics()
        val vehicles = listOf(
            com.geist.commandcenter.data.VehicleEntity(
                id = "kia-2023",
                name = "2023 Kia Soul",
                owner = "Chad",
                year = 2023,
                odometer = 41500,
                lastOilOdometer = 39000,
                oilIntervalMiles = 5000,
                lastTireOdometer = 39000,
                tireIntervalMiles = 6000,
                inspectionDue = "2027-06",
                notes = "",
            )
        )
        val refSunday = java.time.LocalDate.of(2026, 12, 20) // Sunday -> previews Mon Dec 21 .. Sun Dec 27

        // 1. Route Corridor Classification & Mom (Donna) Errand Pairing
        assertEquals("US-422 East", com.geist.commandcenter.data.CorridorAndCatchUpEngine.classifyCorridor("pottstown"))
        assertEquals("US-422 West · Reading", com.geist.commandcenter.data.CorridorAndCatchUpEngine.classifyCorridor("wyomissing"))
        assertEquals("US-222 North · Lehigh", com.geist.commandcenter.data.CorridorAndCatchUpEngine.classifyCorridor("macungie"))
        assertEquals("US-222 South · Lancaster", com.geist.commandcenter.data.CorridorAndCatchUpEngine.classifyCorridor("lancaster"))

        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-mon",
                dateIso = "2026-12-21",
                clinicId = "lancaster",
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 65.4,
                leaveBy = "06:55",
                mileageApplied = false,
                notes = "",
            ),
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-tue",
                dateIso = "2026-12-22",
                clinicId = "exeter", // $0 non-reimbursable home cluster
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 14.0,
                leaveBy = "07:30",
                mileageApplied = false,
                notes = "",
            ),
        )
        val donnaErrands = listOf(
            com.geist.commandcenter.data.FamilyItemEntity(
                id = "donna-1",
                lane = "donna",
                title = "Pick up pharmacy refill",
                subtag = "Errand",
                dueDateIso = "",
                completed = false,
                notes = "",
                createdAt = 1_797_649_000_000L,
            )
        )
        val pairing = com.geist.commandcenter.data.CorridorAndCatchUpEngine.pairDonnaErrandsWithUpcomingShifts(
            shifts = shifts,
            clinics = clinics,
            familyItems = donnaErrands,
            today = refSunday,
        )
        assertTrue(pairing != null)
        assertEquals("US-222 South · Lancaster", pairing!!.corridorLabel)
        assertEquals(1, pairing.openErrands.size)

        // 2. Danny (South Carolina) Radial Catch-Up Ring
        val dannyDue = com.geist.commandcenter.data.CorridorAndCatchUpEngine.evaluateDannyCatchUp(
            lastCatchUpIso = "2026-12-01",
            today = refSunday,
            cadenceDays = 14,
        )
        assertTrue(dannyDue.isDue)
        assertEquals(19, dannyDue.daysSinceLastCatchUp)

        val dannyRecent = com.geist.commandcenter.data.CorridorAndCatchUpEngine.evaluateDannyCatchUp(
            lastCatchUpIso = "2026-12-18",
            today = refSunday,
            cadenceDays = 14,
        )
        assertFalse(dannyRecent.isDue)
        assertEquals(2, dannyRecent.daysSinceLastCatchUp)

        // 3. Sunday Night Week-Ahead Readiness Snapshot (respects $0 Exeter rule + reimbursable Lancaster)
        val snap = com.geist.commandcenter.data.WeekAheadReadinessEngine.build(
            shifts = shifts,
            clinics = clinics,
            vehicles = vehicles,
            mbSessions = emptyList(),
            commissionerLogs = emptyList(),
            settings = mapOf("shiftPackReadyPipe" to "Scrubs||DP Badge||Stethoscope"),
            referenceDate = refSunday,
        )
        assertEquals(7, snap.days.size)
        assertEquals(2, snap.shiftCount)
        assertEquals(79.4, snap.totalRoundTripMiles, 0.1)
        assertTrue(snap.estReimbursementUsd > 40.0) // Lancaster reimburses, Exeter = $0
        assertEquals(3, snap.openCounselingSlots) // Mon, Tue, Sat open for MB counseling
        assertEquals(3, snap.gearPackedCount)
    }

    @Test
    fun wave5ClinicPinMapAndZeroDuplicateCalendarGuardWork() {
        // 1. Wave 5.1: All 51 PA/DE/MD clinics project cleanly into bounds [0.04..0.96]
        val clinics = SeedData.clinics()
        assertEquals(51, clinics.size)
        val allPins = com.geist.commandcenter.data.ClinicGeoCatalog.projectClinics(clinics, "ALL")
        assertEquals(51, allPins.size)
        assertEquals(46, allPins.count { it.isReimbursable })
        assertEquals(5, allPins.count { !it.isReimbursable })
        allPins.forEach { pin ->
            assertTrue(pin.normX in 0.04f..0.96f)
            assertTrue(pin.normY in 0.06f..0.94f)
        }
        assertEquals(7, com.geist.commandcenter.data.ClinicGeoCatalog.projectClinics(clinics, "DE").size)
        assertEquals(4, com.geist.commandcenter.data.ClinicGeoCatalog.projectClinics(clinics, "MD").size)

        // 2. Zero-Duplicate Google Calendar Guard: Never cluster calendar when event is already on ANY calendar
        val existingGCal = listOf(
            com.geist.commandcenter.network.UnifiedGoogleEvent(
                id = "ev-native-shift",
                accountEmail = "Geisty3@gmail.com",
                calendarName = "Work",
                title = "Work - Wyomissing",
                startMillis = 0L,
                endMillis = 0L,
                dateIso = "2026-12-21",
                timeLabel = "8:00 AM",
                location = "1134 Penn Ave, Wyomissing, PA",
                source = "pixel",
                geistSyncKey = "",
            ),
            com.geist.commandcenter.network.UnifiedGoogleEvent(
                id = "ev-native-softball",
                accountEmail = "Geisty3@gmail.com",
                calendarName = "Family",
                title = "Aubree Softball Practice",
                startMillis = 0L,
                endMillis = 0L,
                dateIso = "2026-12-22",
                timeLabel = "5:30 PM",
                location = "",
                source = "pixel",
                geistSyncKey = "",
            ),
            com.geist.commandcenter.network.UnifiedGoogleEvent(
                id = "ev-native-rt",
                accountEmail = "Geisty3@gmail.com",
                calendarName = "Scouting",
                title = "December Roundtable",
                startMillis = 0L,
                endMillis = 0L,
                dateIso = "2026-12-23",
                timeLabel = "7:00 PM",
                location = "",
                source = "pixel",
                geistSyncKey = "",
            ),
        )

        // Already has native "Work - Wyomissing" on 2026-12-21 -> MUST detect as already on calendar!
        assertTrue(
            com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                existingEvents = existingGCal,
                dateIso = "2026-12-21",
                candidateTitle = "Derm Partners Shift — Wyomissing",
                syncKey = "shift:new-id",
                clinicName = "Wyomissing",
            )
        )

        // Lancaster on 2026-12-24 is NOT on calendar yet -> MUST allow syncing!
        assertFalse(
            com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                existingEvents = existingGCal,
                dateIso = "2026-12-24",
                candidateTitle = "Derm Partners Shift — Lancaster",
                syncKey = "shift:lanc-1",
                clinicName = "Lancaster",
            )
        )

        // Already has native "Aubree Softball Practice" on 2026-12-22 -> MUST detect "[Aubree] Aubree Softball Practice" as duplicate!
        assertTrue(
            com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                existingEvents = existingGCal,
                dateIso = "2026-12-22",
                candidateTitle = "[Aubree] Aubree Softball Practice",
                syncKey = "family:f1",
            )
        )

        // Already has native "December Roundtable" on 2026-12-23 -> MUST detect "[Frontier] Frontier District Roundtable" as duplicate!
        assertTrue(
            com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                existingEvents = existingGCal,
                dateIso = "2026-12-23",
                candidateTitle = "[Frontier] Frontier District Roundtable",
                syncKey = "council:c1",
            )
        )

        // Auto-imported items from Google Calendar must NEVER push back out to Google Calendar
        assertTrue(
            com.geist.commandcenter.data.CalendarDedupeGuard.isAlreadyOnGoogleCalendar(
                existingEvents = emptyList(),
                dateIso = "2026-12-28",
                candidateTitle = "[Chase] Baseball Clinic",
                candidateNotes = "Auto-imported from Google Calendar",
            )
        )
    }

    @Test
    fun wave6IsoQrScoutbookCsvAndScoutingProEnginesWork() {
        val badges = SeedData.meritBadges()
        val firstAid = badges.first { it.id == "first-aid" }
        val scout = com.geist.commandcenter.data.ScoutProgressEntity(
            id = "sp-1",
            badgeId = "first-aid",
            scoutName = "Liam Carter",
            troop = "Troop 595",
            status = "Counseling",
            prereqsDonePipe = "",
            notes = "CPR verified",
            updatedAt = 1L,
        )

        // 1. ISO/IEC 18004 QR Code matrix encodes valid finder patterns & square dimensions
        val qrPayload = com.geist.commandcenter.data.ScoutbookIa2Exporter.buildBlueCardQrPayload(
            badge = firstAid,
            progress = scout,
            datedReqMap = mapOf("1" to "2026-12-19", "2" to "2026-12-19"),
        )
        assertTrue(qrPayload.contains("SCOUTING-MB|Liam Carter|Troop 595|First Aid|PARTIAL(2/8)"))
        val qrMatrix = com.geist.commandcenter.data.IsoQrCodeGenerator.encode(qrPayload)
        assertTrue(qrMatrix.size in setOf(29, 33, 37, 41))
        assertEquals(qrMatrix.size, qrMatrix[0].size)
        // Top-left 7x7 finder outer corners & 3x3 center must be dark
        assertTrue(qrMatrix[0][0] && qrMatrix[0][6] && qrMatrix[6][0] && qrMatrix[3][3])
        // Top-left separator row 7 must be light
        assertFalse(qrMatrix[7][0] || qrMatrix[0][7])

        // 2. Scoutbook Plus / IA 2.0 CSV Export
        val csv = com.geist.commandcenter.data.ScoutbookIa2Exporter.buildScoutbookPlusCsv(
            badges = badges,
            progressList = listOf(scout),
            reqSignoffsJson = null,
            reportDateIso = "2026-12-19",
        )
        assertTrue(csv.contains("Advancement Type,Advancement Name,Eagle Required"))
        assertTrue(csv.contains("Liam Carter,Troop 595,Merit Badge,First Aid,Yes"))

        // 3. All 18 Merit Badges have granular numbered requirement catalogs + time-gated habit grids
        assertEquals(18, badges.size)
        badges.forEach { b ->
            assertTrue(com.geist.commandcenter.data.MeritBadgeRequirementCatalog.requirementsFor(b.id).size >= 5)
        }
        assertEquals(12, com.geist.commandcenter.data.MeritBadgeRequirementCatalog.habitWeeksCount("personal-fitness"))
        assertEquals(13, com.geist.commandcenter.data.MeritBadgeRequirementCatalog.habitWeeksCount("family-life"))

        // 4. YPT Two-Deep Digital Guardrail enforces adult CC
        val emptyYpt = com.geist.commandcenter.data.YptTwoDeepContact()
        assertFalse(emptyYpt.isYptReady)
        val validYpt = com.geist.commandcenter.data.YptTwoDeepContact(
            parentName = "Sarah Carter",
            parentEmail = "sarah@example.com",
            leaderEmail = "sm595@example.com",
        )
        assertTrue(validYpt.isYptReady)
        assertEquals(2, com.geist.commandcenter.data.YptTwoDeepContactGuard.buildTwoDeepCcEmails(validYpt).size)

        // 5. Aubree's 21-Badge Eagle Binder has exact 14 Eagle-Required + 7 Elective slots
        assertEquals(21, com.geist.commandcenter.data.EagleBinderEngine.TWENTY_ONE_SLOTS.size)
        assertEquals(14, com.geist.commandcenter.data.EagleBinderEngine.TWENTY_ONE_SLOTS.count { it.isEagleRequired })
        assertEquals(7, com.geist.commandcenter.data.EagleBinderEngine.TWENTY_ONE_SLOTS.count { !it.isEagleRequired })

        // 6. Clean-Slate Zero Artificial Numbers: Eagle Binder, Outdoor Logs & Frontier Units start at 0 / empty until entered manually
        val defaultBinder = com.geist.commandcenter.data.EagleBinderEngine.parse(null)
        assertTrue(defaultBinder.earnedSlotIds.isEmpty())
        assertEquals(0, defaultBinder.porMonthsCompleted)
        assertEquals(0.0, defaultBinder.projectHoursLogged, 0.001)
        assertEquals("", defaultBinder.projectTitle)

        val aubreeOutdoor = com.geist.commandcenter.data.OutdoorActivityLockerEngine.defaultFor("aubree")
        assertEquals(0, aubreeOutdoor.tentNights)
        assertEquals(0.0, aubreeOutdoor.hikingMiles, 0.001)
        assertEquals(0.0, aubreeOutdoor.serviceHours, 0.001)
        assertFalse(aubreeOutdoor.oaCampingEligible)

        val units = com.geist.commandcenter.data.FrontierUnitHealthEngine.defaultUnits()
        assertTrue(units.isEmpty())

        val manualUnit = com.geist.commandcenter.data.FrontierUnitPulse(
            unitId = "u1",
            unitName = "Troop 595",
            healthStatus = "GREEN",
            charterRenewalIso = "2027-02-28",
            lastVisitIso = "2026-12-20",
            unitLeaderName = "Scoutmaster",
            unitLeaderPhone = "",
            committeeChairName = "Committee Chair",
            corName = "COR",
            focusNote = "Spring camporee prep",
        )
        assertTrue(
            com.geist.commandcenter.data.FrontierUnitHealthEngine
                .buildMyScoutingAssessmentSummary(manualUnit)
                .contains("my.Scouting Commissioner Tools")
        )

        val defaultRings = com.geist.commandcenter.data.ScoutMedAndCampoutEngine.defaultComplianceRings()
        assertTrue(defaultRings.all { !it.isSet && it.expiresIso.isEmpty() })
    }

    @Test
    fun wave7ForwardAndManualReimbursementPlusFlagshipEnginesWork() {
        val priorLancasterShift = com.geist.commandcenter.data.ShiftEntity(
            id = "prior-1",
            dateIso = "2026-12-15",
            clinicId = "lancaster",
            startTime = "08:00",
            endTime = "16:30",
            bufferMinutes = 15,
            vehicleId = "kia-2023",
            roundTripMiles = 76.0,
            leaveBy = "07:00",
            mileageApplied = true,
            notes = "",
        )
        val newFutureLancasterShift = priorLancasterShift.copy(
            id = "future-1",
            dateIso = "2026-12-22",
        )
        val newExeterLocalShift = priorLancasterShift.copy(
            id = "future-local",
            dateIso = "2026-12-23",
            clinicId = "exeter",
            roundTripMiles = 14.0,
        )

        val autoSettings = mapOf(
            "reimbStartDateIso" to "2026-12-20",
            "reimbAutoMode" to com.geist.commandcenter.data.ReimbursementLedgerEngine.MODE_AUTO_FROM_HERE,
            "reimbLegacyPreV3IdsPipe" to "prior-1",
        )

        // 1. Previous shift MUST NOT count toward reimbursement ($0.00, Prior), while new forward shift DOES auto-add!
        val priorDec = com.geist.commandcenter.data.ReimbursementLedgerEngine.evaluateShift(priorLancasterShift, autoSettings)
        assertFalse(priorDec.included)
        assertTrue(priorDec.isPriorHistory)
        assertEquals(0.0, priorDec.payoutUsd, 0.001)

        val futureDec = com.geist.commandcenter.data.ReimbursementLedgerEngine.evaluateShift(newFutureLancasterShift, autoSettings)
        assertTrue(futureDec.included)
        assertEquals(69.1, futureDec.reimbursableMiles, 0.01) // 76.0 - 6.9 = 69.1

        val localDec = com.geist.commandcenter.data.ReimbursementLedgerEngine.evaluateShift(newExeterLocalShift, autoSettings)
        assertFalse(localDec.included)
        assertFalse(localDec.isEligibleClinic)

        // Summary keeps all 166.0 actual Kia Soul car miles, but ONLY 69.1 reimbursable miles from here forward!
        val summary = com.geist.commandcenter.data.ReimbursementLedgerEngine.summarizeScope(
            shifts = listOf(priorLancasterShift, newFutureLancasterShift, newExeterLocalShift),
            settings = autoSettings,
        )
        assertEquals(166.0, summary.totalActualCarMiles, 0.01)
        assertEquals(69.1, summary.totalReimbMiles, 0.01)
        assertEquals(1, summary.countedShiftCount)

        // 2. Manual-Only mode holds even future shifts at $0 until user claims them
        val manualOnlySettings = autoSettings + ("reimbAutoMode" to com.geist.commandcenter.data.ReimbursementLedgerEngine.MODE_MANUAL_ONLY)
        assertFalse(com.geist.commandcenter.data.ReimbursementLedgerEngine.evaluateShift(newFutureLancasterShift, manualOnlySettings).included)
        val (claimsPipe, skipsPipe) = com.geist.commandcenter.data.ReimbursementLedgerEngine.toggleShiftClaimOverride(
            newFutureLancasterShift,
            manualOnlySettings,
        )
        val claimedSettings = manualOnlySettings + ("reimbManualClaimShiftIdsPipe" to claimsPipe) + ("reimbManualSkipShiftIdsPipe" to skipsPipe)
        assertTrue(com.geist.commandcenter.data.ReimbursementLedgerEngine.evaluateShift(newFutureLancasterShift, claimedSettings).included)

        // 3. Frontier Scouter QR Pass encodes cleanly in ISO/IEC 18004 QR
        val passQr = com.geist.commandcenter.data.IsoQrCodeGenerator.encode(
            com.geist.commandcenter.data.FrontierScouterPassBuilder.buildQrPayload()
        )
        assertTrue(passQr.size >= 29 && passQr[0][0] && passQr[3][3])

        // 4. Tabletop diagrams, Kia Margin vs Cost, and Evening Clinic-to-Sideline Handoff Radar
        assertEquals(4, com.geist.commandcenter.data.TabletopVisualAidsCatalog.DIAGRAMS.size)
        val margin = com.geist.commandcenter.data.KiaMarginVsCostEngine.evaluate("2023 Kia Soul", summary)
        assertTrue(margin.reimbursementEarnedUsd > margin.totalOperatingCostUsd)

        val clinics = SeedData.clinics()
        val alerts = com.geist.commandcenter.data.EveningHandoffRadarEngine.scanUpcomingHandoffs(
            shifts = listOf(
                newFutureLancasterShift.copy(dateIso = "2026-12-23", endTime = "18:15") // Wednesday Roundtable at 19:00!
            ),
            clinics = clinics,
            mbSessions = emptyList(),
            councilEvents = emptyList(),
            familyItems = emptyList(),
            today = java.time.LocalDate.of(2026, 12, 20),
        )
        assertEquals(1, alerts.size)
        assertTrue(alerts.first().severity in setOf("TIGHT", "OVERLAP"))

        // 5. Verified User Rates: $21.96/hr (1.5x OT = $32.94/hr) and $0.76/mile (69.1 mi * $0.76 = $52.516 -> $52.52)
        assertEquals(21.96, com.geist.commandcenter.data.CommuteMath.DEFAULT_HOURLY_RATE_USD, 0.001)
        assertEquals(0.76, com.geist.commandcenter.data.CommuteMath.DEFAULT_RATE_PER_MILE, 0.001)
        assertEquals(52.52, summary.totalPayoutUsd, 0.01)
        val biweekly = com.geist.commandcenter.data.BiweeklyPayAuditEngine.evaluateCurrentAndPreviousPeriod(
            timeEntries = emptyList(),
            shifts = emptyList(),
            settings = emptyMap(),
        )
        assertEquals(21.96, biweekly.first().hourlyRate, 0.001)
    }

    @Test
    fun pastShiftEditorOdometerReconciliationAndTimeClockCrossAuditWork() {
        val oldShift = com.geist.commandcenter.data.ShiftEntity(
            id = "sh-past-1",
            dateIso = "2026-12-18",
            clinicId = "lancaster",
            startTime = "08:00",
            endTime = "16:30",
            bufferMinutes = 15,
            vehicleId = "kia-2023",
            roundTripMiles = 72.0,
            leaveBy = "06:57",
            mileageApplied = true,
            notes = "",
        )

        // 1. Editing custom round-trip miles on same vehicle (72 -> 84 mi) adds only the +12 mi net delta
        val editedMilesShift = oldShift.copy(roundTripMiles = 84.0)
        val deltaSameCar = com.geist.commandcenter.data.PastShiftAuditEngine.computeVehicleOdometerAdjustments(
            oldShift = oldShift,
            newShift = editedMilesShift,
        )
        assertEquals(mapOf("kia-2023" to 12), deltaSameCar)

        // 2. Switching vehicle on an already-applied shift backs out -72 from kia-2023 and adds +84 to kia-2016
        val switchedCarShift = editedMilesShift.copy(vehicleId = "kia-2016")
        val deltaSwitchedCar = com.geist.commandcenter.data.PastShiftAuditEngine.computeVehicleOdometerAdjustments(
            oldShift = oldShift,
            newShift = switchedCarShift,
        )
        assertEquals(mapOf("kia-2023" to -72, "kia-2016" to 84), deltaSwitchedCar)

        // 3. Unchecking mileageApplied backs out -72 cleanly
        val unappliedShift = oldShift.copy(mileageApplied = false)
        val deltaUnapplied = com.geist.commandcenter.data.PastShiftAuditEngine.computeVehicleOdometerAdjustments(
            oldShift = oldShift,
            newShift = unappliedShift,
        )
        assertEquals(mapOf("kia-2023" to -72), deltaUnapplied)

        // 4. Cross-audit flags past shifts missing a Time Clock punch and verifies matched punches at $21.96/hr
        val inEpoch = com.geist.commandcenter.data.TimeClockMath.parseDateAndHhMmToEpochMs("2026-12-18", "08:00")
        val outEpoch = com.geist.commandcenter.data.TimeClockMath.parseDateAndHhMmToEpochMs("2026-12-18", "16:30")
        val punch = com.geist.commandcenter.data.TimeEntryEntity(
            id = "te-1",
            dateIso = "2026-12-18",
            clinicId = "lancaster",
            clockInTime = "08:00",
            clockOutTime = "16:30",
            clockInEpochMs = inEpoch,
            clockOutEpochMs = outEpoch,
            breakMinutes = 30, // 8.00 net hours -> 8 * $21.96 = $175.68
            breakStartEpochMs = 0L,
            notes = "",
        )
        val unpunchedPastShift = oldShift.copy(id = "sh-past-2", dateIso = "2026-12-17", mileageApplied = false)
        val rows = com.geist.commandcenter.data.PastShiftAuditEngine.auditShifts(
            shifts = listOf(oldShift, unpunchedPastShift),
            timeEntries = listOf(punch),
            settings = emptyMap(),
            todayIso = "2026-12-20",
        )
        val row18 = rows.first { it.shift.id == "sh-past-1" }
        assertEquals(8.0, row18.clockedHours, 0.01)
        assertEquals(175.68, row18.estimatedWageUsd, 0.01)
        assertFalse(row18.needsAudit)

        val row17 = rows.first { it.shift.id == "sh-past-2" }
        assertTrue(row17.missingTimePunch)
        assertTrue(row17.missingOdometerApply)
        assertTrue(row17.needsAudit)
    }

    @Test
    fun wave8SplitFloatGuardrailReconcilerBlueCardQueueAndScoutingTaxWork() {
        val clinics = SeedData.clinics().associateBy { it.id }
        val exeter = clinics.getValue("exeter") // local $0.00 office (7.0 mi 1-way)
        val wyomissing = clinics.getValue("wyomissing") // local $0.00 office
        val lancaster = clinics.getValue("lancaster") // reimbursable travel office

        // 1. Wave 8.1: Local -> Local split (Exeter -> Wyomissing) keeps 100% 3-leg car miles, $0.00 payout
        val localSplit = com.geist.commandcenter.data.SplitFloatDayCalculator.evaluate(
            clinicA = exeter,
            clinicB = wyomissing,
            deductionMiles = 6.9,
            ratePerMile = 0.76,
        )
        assertFalse(localSplit.isReimbursable)
        assertTrue(localSplit.totalCarMiles > exeter.oneWayMiles + wyomissing.oneWayMiles)
        assertEquals(0.0, localSplit.payoutUsd, 0.001)

        // Local -> Travel split (Exeter -> Lancaster) IS reimbursable with single -6.9 mi deduction @ $0.76/mi
        // AND tags [SPLIT_ELIGIBLE] so ReimbursementLedgerEngine honors it even though clinicId = "exeter"!
        val travelSplit = com.geist.commandcenter.data.SplitFloatDayCalculator.evaluate(
            clinicA = exeter,
            clinicB = lancaster,
            deductionMiles = 6.9,
            ratePerMile = 0.76,
            customLeg2Miles = 30.0,
        )
        assertTrue(travelSplit.isReimbursable)
        val expectedCar = Math.round((exeter.oneWayMiles + 30.0 + lancaster.oneWayMiles) * 10.0) / 10.0
        assertEquals(expectedCar, travelSplit.totalCarMiles, 0.01)
        val expectedReimbMi = Math.round((expectedCar - 6.9) * 10.0) / 10.0
        assertEquals(expectedReimbMi, travelSplit.reimbursableMiles, 0.01)
        assertEquals(Math.round(expectedReimbMi * 0.76 * 100.0) / 100.0, travelSplit.payoutUsd, 0.01)

        val splitShift = com.geist.commandcenter.data.ShiftEntity(
            id = "sh-split-1",
            dateIso = "2026-12-23",
            clinicId = exeter.id,
            startTime = "08:00",
            endTime = "16:30",
            bufferMinutes = 15,
            vehicleId = "kia-2023",
            roundTripMiles = travelSplit.totalCarMiles,
            leaveBy = "07:30",
            mileageApplied = true,
            notes = com.geist.commandcenter.data.SplitFloatDayCalculator.buildShiftNotes(travelSplit),
        )
        assertTrue(splitShift.notes.contains("[SPLIT_ELIGIBLE]"))
        val splitDec = com.geist.commandcenter.data.ReimbursementLedgerEngine.evaluateShift(
            shift = splitShift,
            settings = mapOf("reimbCreatedFromHereIdsPipe" to "sh-split-1"),
        )
        assertTrue(splitDec.included)
        assertEquals(travelSplit.payoutUsd, splitDec.payoutUsd, 0.01)

        // 2. Wave 8.2: 9.5-Hour Forgot-to-Clock-Out Guardrail & Snooze
        val inMs = com.geist.commandcenter.data.TimeClockMath.parseDateAndHhMmToEpochMs("2026-12-23", "07:45")
        val tenHoursLaterMs = inMs + (10L * 3600_000L)
        val forgottenEntry = com.geist.commandcenter.data.TimeEntryEntity(
            id = "te-forgot",
            dateIso = "2026-12-23",
            clinicId = "exeter",
            clockInTime = "07:45",
            clockOutTime = "",
            clockInEpochMs = inMs,
            clockOutEpochMs = 0L,
            breakMinutes = 0,
            breakStartEpochMs = 0L,
            notes = "",
        )
        val guardAlert = com.geist.commandcenter.data.ForgotClockOutGuardrailEngine.evaluate(
            activeEntry = forgottenEntry,
            shifts = listOf(splitShift.copy(endTime = "16:15")),
            snoozedEntryId = null,
            nowEpochMs = tenHoursLaterMs,
        )
        assertTrue(guardAlert != null)
        assertEquals("16:15", guardAlert!!.suggestedEndTime24)
        assertEquals(30, guardAlert.suggestedBreakMinutes)
        assertEquals(8.0, guardAlert.correctedNetHours, 0.01) // 07:45 -> 16:15 (8.5h) - 0.5h break = 8.0h

        // Snoozing suppresses alert for that entry ID
        val snoozedAlert = com.geist.commandcenter.data.ForgotClockOutGuardrailEngine.evaluate(
            activeEntry = forgottenEntry,
            shifts = listOf(splitShift),
            snoozedEntryId = "te-forgot",
            nowEpochMs = tenHoursLaterMs,
        )
        assertEquals(null, snoozedAlert)

        // 3. Wave 8.3: Paystub & Mileage Check Reconciler
        val period = com.geist.commandcenter.data.BiweeklyPayAuditSummary(
            periodKey = "2026-12-21_2027-01-03",
            periodLabel = "Current Biweekly",
            startIso = "2026-12-21",
            endIso = "2027-01-03",
            regularHours = 80.0,
            overtimeHours = 0.0,
            hourlyRate = 21.96,
            expectedGrossWagesUsd = 1756.80,
            reimbursableMiles = 100.0,
            expectedMileagePayoutUsd = 76.00,
            expectedTotalCombinedUsd = 1832.80,
            isMarkedPaid = false,
        )
        val depositRecord = com.geist.commandcenter.data.PaystubDepositRecord(
            periodKey = period.periodKey,
            wagesDepositedUsd = 1756.80,
            mileageDepositedUsd = 52.00, // missing $24.00!
            wagesEntered = true,
            mileageEntered = true,
            note = "Concur #104",
        )
        val recon = com.geist.commandcenter.data.PaystubReconcilerEngine.reconcile(
            period = period,
            depositsMap = mapOf(period.periodKey to depositRecord),
        )
        assertEquals("MATCHED", recon.wageStatus)
        assertEquals("UNDERPAID", recon.mileageStatus)
        assertEquals(-24.00, recon.mileageVarianceUsd, 0.01)

        // 4. Wave 8.4: Today Clinic Provider Quick-Card Resolver
        val focus = com.geist.commandcenter.data.TodayClinicQuickCardResolver.resolve(
            clinics = SeedData.clinics(),
            shifts = listOf(splitShift),
            timeEntries = emptyList(),
            playbooks = listOf(
                com.geist.commandcenter.data.ClinicPlaybookEntity(
                    clinicId = "exeter",
                    doorCodes = "4512#",
                    parkingNote = "Rear staff lot",
                    providerPrefs = "Size 7.0 Biogel, 30g needle",
                    wifiInfo = "DP-Staff",
                    lunchSpot = "",
                    notes = "",
                    updatedAt = 1L,
                )
            ),
            settings = emptyMap(),
            today = java.time.LocalDate.of(2026, 12, 23),
        )
        assertTrue(focus != null)
        assertEquals("exeter", focus!!.clinic.id)
        assertEquals("4512#", focus.playbook?.doorCodes)
        assertTrue(focus.isReimbursable) // because splitShift has [SPLIT_ELIGIBLE]

        // 5. Wave 8.5: Partial Blue Cards Follow-Up Queue
        val today = java.time.LocalDate.of(2026, 12, 23)
        val thirtyDaysAgoMs = today.minusDays(30).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val partialScout = com.geist.commandcenter.data.ScoutProgressEntity(
            id = "sp-partial-1",
            badgeId = "personal-fitness",
            scoutName = "Test Scout",
            troop = "Troop 595",
            status = "Prereqs In Progress",
            prereqsDonePipe = "1a",
            notes = "",
            updatedAt = thirtyDaysAgoMs,
        )
        val completedScout = partialScout.copy(id = "sp-done", status = "Completed")
        val queue = com.geist.commandcenter.data.BlueCardFollowUpQueueEngine.buildQueue(
            scoutProgress = listOf(partialScout, completedScout),
            meritBadges = SeedData.meritBadges(),
            mbSessions = emptyList(),
            settings = emptyMap(),
            today = today,
        )
        assertEquals(1, queue.size)
        assertEquals(30, queue.first().daysSinceTouch)
        assertTrue(queue.first().isAging30Days)
        assertEquals(12, queue.first().habitWeeksTotal) // Personal Fitness 12-week log!

        // 6. Wave 8.6: Scouting Volunteer Tax Mileage ($0.14/mi IRS Charitable)
        val trips = listOf(
            com.geist.commandcenter.data.ScoutingTaxTrip(
                id = "st-1",
                dateIso = "2026-12-10",
                purpose = "Frontier District Roundtable",
                category = "Roundtable",
                destination = "Frontier District",
                roundTripMiles = 18.0,
                vehicleId = "kia-2023",
                odometerApplied = true,
            ),
            com.geist.commandcenter.data.ScoutingTaxTrip(
                id = "st-2",
                dateIso = "2026-12-19",
                purpose = "Hawk Mountain Scout Reservation Campout",
                category = "Campout",
                destination = "HMSR Summit Station",
                roundTripMiles = 74.0,
                vehicleId = "kia-2023",
                odometerApplied = true,
            ),
        )
        val taxSummary = com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine.summarizeYear(trips, 2026, 0.14)
        assertEquals(2, taxSummary.tripCount)
        assertEquals(92.0, taxSummary.totalVolunteerMiles, 0.01)
        assertEquals(12.88, taxSummary.totalCharitableDeductionUsd, 0.01) // 92.0 * $0.14 = $12.88
        val csv = com.geist.commandcenter.data.ScoutingVolunteerTaxMileageEngine.buildTaxCsv(trips, 2026, 0.14)
        assertTrue(csv.contains("TOTAL 2026"))
        assertTrue(csv.contains("12.88"))
    }

    @Test
    fun dreambeansShareClassifierShelfCodecAndPixelJournalZipImporterWork() {
        // 1. Incoming Android Share Sheet Classifier detects Dreambeans (lotus) & Pixel Journal (aurelius)
        val dbShare = com.geist.commandcenter.data.DreambeansPixelJournalBridge.classifyIncomingShare(
            subject = "Winter Night Sky Over French Creek",
            rawText = "Orion & Jupiter peak at 8:15 PM tonight — great Astronomy Merit Badge tie-in! https://labs.google/dreambeans/s/123",
            referrerPackageOrHost = "com.google.android.apps.labs.lotus",
        )
        assertTrue(dbShare != null)
        assertEquals("Dreambeans", dbShare!!.sourceLabel)
        assertEquals("Winter Night Sky Over French Creek", dbShare.title)
        assertTrue(dbShare.rawUrl.startsWith("https://labs.google/dreambeans"))

        val pjShare = com.geist.commandcenter.data.DreambeansPixelJournalBridge.classifyIncomingShare(
            subject = null,
            rawText = "Quiet coffee before Exeter shift\nGrateful for a smooth morning commute.",
            referrerPackageOrHost = "com.google.android.apps.pixel.aurelius",
        )
        assertTrue(pjShare != null)
        assertEquals("Pixel Journal", pjShare!!.sourceLabel)
        assertEquals("Quiet coffee before Exeter shift", pjShare.title)

        // 2. Pure-Kotlin Dreambeans Shelf JSON round-trip preserves quotes, newlines, and flags
        val sampleShelf = listOf(
            com.geist.commandcenter.data.DreambeansIdeaItem(
                id = "idea-1",
                dateIso = "2026-12-23",
                title = "Hawk Mountain \"Sunrise\" Hike",
                body = "Pack thermoses & binoculars\nLeave Birdsboro by 6:45 AM",
                source = "Dreambeans",
                categoryTag = "Scouting",
                promotedToAnchor = true,
                promotedToFamily = false,
            )
        )
        val json = com.geist.commandcenter.data.DreambeansPixelJournalBridge.encodeShelfJson(sampleShelf)
        val decodedShelf = com.geist.commandcenter.data.DreambeansPixelJournalBridge.parseShelfJson(json)
        assertEquals(1, decodedShelf.size)
        assertEquals("Hawk Mountain \"Sunrise\" Hike", decodedShelf.first().title)
        assertTrue(decodedShelf.first().body.contains("Leave Birdsboro by 6:45 AM"))
        assertTrue(decodedShelf.first().promotedToAnchor)

        // 3. Outbound Anchor -> Pixel Journal formatter & round-trip + real journals.zip HTML extraction
        val (_, formattedEvening) = com.geist.commandcenter.data.DreambeansPixelJournalBridge.formatAnchorForPixelJournal(
            dateIso = "2026-12-22",
            mode = "evening",
            p1 = "Finished Mohs clinic right on time",
            p2 = "Busy afternoon schedule — stayed calm and prepped trays early",
            p3 = "Traffic on 422",
            p4 = "Family dinner with Alyssa, Aubree & Chase",
            p5 = "Set scrubs out tonight",
        )

        val baos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            // Pixel Journal exports an index.html TOC + individual entry HTML files
            zos.putNextEntry(java.util.zip.ZipEntry("index.html"))
            zos.write("<html><body><h1>Your Journal Archive</h1><ul><li>Entry 1</li></ul></body></html>".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(java.util.zip.ZipEntry("entries/2026-12-21_morning.html"))
            zos.write(
                """
                <html><head><title>Sunday Coffee Reflection</title></head>
                <body>
                  <time datetime="2026-12-21T08:15:00Z">Dec 21, 2026 8:15 AM</time>
                  <h1>Sunday Coffee Reflection</h1>
                  <p>Rested up before a busy Lancaster &amp; Exeter clinic week.</p>
                  <p>Looking forward to Family Day this afternoon.</p>
                </body></html>
                """.trimIndent().toByteArray()
            )
            zos.closeEntry()

            zos.putNextEntry(java.util.zip.ZipEntry("entries/2026-12-22_evening.txt"))
            zos.write(formattedEvening.toByteArray())
            zos.closeEntry()
        }

        val imported = com.geist.commandcenter.data.DreambeansPixelJournalBridge.parsePixelJournalZipBytes(baos.toByteArray())
        // index.html TOC must be skipped automatically, yielding the 2 real entries!
        assertEquals(2, imported.size)
        val dec21 = imported.first { it.dateIso == "2026-12-21" }
        assertEquals("morning", dec21.mode)
        assertTrue(dec21.prompt1.contains("Rested up before a busy Lancaster & Exeter clinic week."))
        assertEquals("Looking forward to Family Day this afternoon.", dec21.prompt2)

        val dec22 = imported.first { it.dateIso == "2026-12-22" }
        assertEquals("evening", dec22.mode)
        assertEquals("Finished Mohs clinic right on time", dec22.prompt1)
        assertEquals("Set scrubs out tonight", dec22.prompt5)
    }

    @Test
    fun wave10FlsaPtoBrainDumpDermRefChaseBoardGameVaultDossierAndStepsWork() {
        val clinics = SeedData.clinics()

        // 1. Wave 10.1: FLSA Paid Leave (34h worked + 8h Christmas Holiday = 42h total @ straight-time $21.96/hr = $922.32, 0.00h false OT!)
        val christmasLeave = listOf(
            com.geist.commandcenter.data.PaidLeaveEntry(
                id = "pl-xmas",
                dateIso = "2026-12-25",
                leaveType = "HOLIDAY",
                hours = 8.0,
                notes = "Christmas Day Holiday",
            ),
            com.geist.commandcenter.data.PaidLeaveEntry(
                id = "pl-pto1",
                dateIso = "2026-12-26",
                leaveType = "PTO",
                hours = 4.0,
                notes = "Half-day PTO",
            ),
        )
        val encodedLeave = com.geist.commandcenter.data.PaidLeaveLedgerEngine.encodeEntries(christmasLeave)
        val decodedLeave = com.geist.commandcenter.data.PaidLeaveLedgerEngine.parseEntries(encodedLeave)
        assertEquals(2, decodedLeave.size)

        val worked34h = listOf(
            com.geist.commandcenter.data.TimeEntryEntity("t1", "2026-12-21", "exeter", "08:00", "17:00", 0L, 0L, 30, 0L, ""), // 8.5h
            com.geist.commandcenter.data.TimeEntryEntity("t2", "2026-12-22", "exeter", "08:00", "17:00", 0L, 0L, 30, 0L, ""), // 8.5h
            com.geist.commandcenter.data.TimeEntryEntity("t3", "2026-12-23", "exeter", "08:00", "17:00", 0L, 0L, 30, 0L, ""), // 8.5h
            com.geist.commandcenter.data.TimeEntryEntity("t4", "2026-12-24", "exeter", "08:00", "17:00", 0L, 0L, 30, 0L, ""), // 8.5h
        ) // 34.0h worked in week of Dec 21..27 + 12.0h paid leave (8h Holiday + 4h PTO) = 46.0h compensated, 0.0h OT!
        val settingsWithLeave = mapOf(
            "paidLeaveEntriesJson" to encodedLeave,
            "ptoStartingBankHours" to "40.0",
            "scoutingTaxTripsJson" to "[{\"id\":\"st1\",\"dateIso\":\"2026-12-10\",\"roundTripMiles\":50.0}]",
        )
        val periods = com.geist.commandcenter.data.BiweeklyPayAuditEngine.evaluateCurrentAndPreviousPeriod(
            timeEntries = worked34h,
            shifts = emptyList(),
            settings = settingsWithLeave,
            today = java.time.LocalDate.of(2026, 12, 25),
        )
        val currentPeriod = periods.first()
        assertEquals(34.0, currentPeriod.regularHours, 0.01)
        assertEquals(0.0, currentPeriod.overtimeHours, 0.01) // Zero false overtime!
        assertEquals(12.0, currentPeriod.paidLeaveHours, 0.01)
        // 46.0h * $21.96 = $1,010.16
        assertEquals(1010.16, currentPeriod.expectedGrossWagesUsd, 0.01)

        val bank = com.geist.commandcenter.data.PaidLeaveLedgerEngine.computeBankStatus(decodedLeave, settingsWithLeave, 2026)
        assertEquals(36.0, bank.remainingPtoHours, 0.01) // 40h bank - 4h PTO (Holiday does not drain PTO bank!)
        assertEquals(8.0, bank.usedHolidayHoursYtd, 0.01)

        // 2. Wave 10.2: Drive-Home Brain Dump Smart Router splits 4 topics across all 4 modules (preserving "Dr. Miller"!)
        val brainDump = "Lancaster Dr. Miller prefers 4-0 nylon and size 7.5 gloves; Pick up Mom's prescription on Route 422; Troop 595 Blue Card follow-up for First Aid; Grateful for smooth commute home tonight"
        val routed = com.geist.commandcenter.data.BrainDumpSmartRouterEngine.parseTranscript(brainDump, clinics, "exeter")
        assertEquals(4, routed.size)
        assertEquals(com.geist.commandcenter.data.RoutedActionKind.CLINIC_PLAYBOOK, routed[0].kind)
        assertEquals("lancaster", routed[0].targetKey)
        assertEquals("providerPrefs", routed[0].secondaryField)
        assertEquals(com.geist.commandcenter.data.RoutedActionKind.FAMILY_ITEM, routed[1].kind)
        assertEquals("donna", routed[1].targetKey)
        assertEquals(com.geist.commandcenter.data.RoutedActionKind.SCOUTING_NOTE, routed[2].kind)
        assertEquals(com.geist.commandcenter.data.RoutedActionKind.ANCHOR_PROMPT, routed[3].kind)
        assertEquals("evening:4", routed[3].targetKey)

        // 3. Wave 10.3: Derm Clinical Pocket Catalog (7 trays + DIF Michel's safety warning + custom item codec)
        assertEquals(7, com.geist.commandcenter.data.DermClinicalPocketCatalog.TRAYS.size)
        assertTrue(com.geist.commandcenter.data.DermClinicalPocketCatalog.SPECIMEN_MEDIA_GUIDE.any { it.primaryValue.contains("Michel's") })
        val customTrayJson = com.geist.commandcenter.data.DermClinicalPocketCatalog.encodeCustomItems(
            listOf(com.geist.commandcenter.data.DermCustomTrayItem("mohs", "Keep Marcaine 0.5% ready for stage 2+"))
        )
        assertEquals(1, com.geist.commandcenter.data.DermClinicalPocketCatalog.parseCustomItems(customTrayJson).size)

        // 4. Wave 10.4: Chase Rank Board starts clean at 0 and tracks rank progression
        val cleanChase = com.geist.commandcenter.data.ChaseRankBoardEngine.parseState(null)
        assertTrue(cleanChase.completedKeys.isEmpty())
        assertEquals(0, cleanChase.campingNights)
        val scoutKeys = com.geist.commandcenter.data.ChaseRankBoardEngine.RANKS.first().milestones.map { it.key }.toSet()
        val encodedChase = com.geist.commandcenter.data.ChaseRankBoardEngine.encodeState(
            cleanChase.copy(completedKeys = scoutKeys, campingNights = 3, hikingMiles = 5.5, serviceHours = 2.0)
        )
        val decodedChase = com.geist.commandcenter.data.ChaseRankBoardEngine.parseState(encodedChase)
        assertEquals("Scout" to "Tenderfoot", com.geist.commandcenter.data.ChaseRankBoardEngine.currentAndNextRank(decodedChase))
        assertEquals(3, decodedChase.campingNights)

        // 5. Wave 10.5: Sideline Season Game Vault starts empty & computes W-L-T + share recap
        assertTrue(com.geist.commandcenter.data.SidelineGameVaultEngine.parseGames(null).isEmpty())
        val games = listOf(
            com.geist.commandcenter.data.SidelineGameRecord("g1", "2026-10-10", "BICYFL Football", "Birdsboro", "Exeter", 21, 14, "Goal-line stand Q4"),
            com.geist.commandcenter.data.SidelineGameRecord("g2", "2026-10-17", "BICYFL Football", "Birdsboro", "Daniel Boone", 28, 7, "2 rushing TDs"),
        )
        val gamesJson = com.geist.commandcenter.data.SidelineGameVaultEngine.encodeGames(games)
        val parsedGames = com.geist.commandcenter.data.SidelineGameVaultEngine.parseGames(gamesJson)
        val rec = com.geist.commandcenter.data.SidelineGameVaultEngine.computeRecord(parsedGames, "BICYFL Football")
        assertEquals("2-0", rec.recordLabel)
        assertTrue(com.geist.commandcenter.data.SidelineGameVaultEngine.buildFamilyShareRecap(parsedGames.first(), rec).contains("Season Record: 2-0"))

        // 6. Wave 10.6 & 10.7: Annual Command Dossier + Step/Miles engine
        val stepsJson = com.geist.commandcenter.data.WellnessAndFitnessTimerEngine.encodeStepEntries(
            listOf(com.geist.commandcenter.data.DailyStepEntry("s1", "2026-12-24", 10750, "Clinic Floor"))
        )
        assertEquals(5.0, com.geist.commandcenter.data.WellnessAndFitnessTimerEngine.stepsToMiles(10750), 0.01)

        val dossier = com.geist.commandcenter.data.AnnualCommandDossierEngine.buildAnnualDossier(
            year = 2026,
            shifts = emptyList(),
            clinics = clinics,
            timeEntries = worked34h,
            serviceLogs = emptyList(),
            scoutProgress = emptyList(),
            mbSessions = emptyList(),
            commissionerLogs = emptyList(),
            journalEntries = emptyList(),
            settings = settingsWithLeave + mapOf(
                com.geist.commandcenter.data.SidelineGameVaultEngine.SETTINGS_KEY_GAMES_JSON to gamesJson,
                com.geist.commandcenter.data.WellnessAndFitnessTimerEngine.SETTINGS_KEY_STEPS_JSON to stepsJson,
            ),
        )
        assertEquals(34.0, dossier.workedHours, 0.01)
        assertEquals(12.0, dossier.paidLeaveHours, 0.01)
        assertEquals(46.0, dossier.totalCompensatedHours, 0.01)
        assertEquals(1010.16, dossier.estimatedAnnualGrossWagesUsd, 0.01)
        assertEquals(7.00, dossier.scoutingCharitableDeductionUsd, 0.01) // 50.0 mi * $0.14/mi = $7.00
        assertEquals(2, dossier.seasonGamesLoggedCount)
        assertEquals(10750L, dossier.totalLoggedSteps)
    }

    @Test
    fun wave11ScoutbookPlusFullYouthAdvancementActivityAndImporterWork() {
        // 1. Clean-slate zero starter numbers for both Aubree & Chase
        val cleanAubree = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.parseProfileJson(null, "aubree")
        assertEquals("Aubree", cleanAubree.displayName)
        assertTrue(cleanAubree.ranks.isEmpty())
        assertTrue(cleanAubree.meritBadges.isEmpty())
        assertTrue(cleanAubree.positions.isEmpty())
        assertTrue(cleanAubree.campingTrips.isEmpty())
        assertTrue(com.geist.commandcenter.data.ScoutbookPlusYouthEngine.ALL_BSA_MERIT_BADGES.size >= 130)

        // 2. Import pasted Scoutbook Plus / Individual History Report text (Ranks, dual Eagle-alt badges, POR, Campouts, Hikes, Service, Awards)
        val pastedReport = """
            BSA Member ID: 139876543
            Scout - Awarded 2023-05-10
            Tenderfoot - Awarded 2023-09-14
            Second Class - Awarded 2024-03-20
            First Class - Awarded 2024-10-16
            Star - Earned 2025-04-15
            First Aid - Awarded 07/18/2024
            Emergency Preparedness - 2025-07-16
            Lifesaving - 2025-07-18
            Archery - 2025-07-19
            Patrol Leader 2025-04-15 to 2025-10-15
            Campout: Hawk Mountain Summer Camp - 6 nights - 2025-07-13
            Campout: French Creek Fall Weekend - 2 nights - 2025-10-18
            Hike: Pinnacle & Pulpit Rock Trail - 8.5 miles - 2025-11-02
            Service: Blue Mountain Trail Conservation Cleanup - 4.0 hours - 2025-11-09
            Totin' Chip - 2023-06-01
        """.trimIndent()

        val (importedProfile, importedCount) = com.geist.commandcenter.data.ScoutbookPlusYouthEngine
            .importFromScoutbookCsvOrText(cleanAubree, pastedReport)
        assertTrue(importedCount >= 12)
        assertEquals("139876543", importedProfile.bsaMemberId)

        // 3. Round-trip pure-Kotlin JSON codec (100% compatible with Web PWA Google Drive sync)
        val encodedJson = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.encodeProfileJson(importedProfile)
        val decoded = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.parseProfileJson(encodedJson, "aubree")
        assertEquals("139876543", decoded.bsaMemberId)
        assertEquals(5, decoded.ranks.size)
        assertEquals(4, decoded.meritBadges.size)
        assertEquals(1, decoded.positions.size)
        assertEquals(2, decoded.campingTrips.size)
        assertEquals(1, decoded.hikes.size)
        assertEquals(1, decoded.serviceProjects.size)
        assertEquals(1, decoded.awards.size)

        // 4. Verify BSA Eagle 21-Slot allocation:
        // First Aid (Eagle #1) + Emergency Preparedness (Eagle #2: eprep-life group) +
        // Lifesaving (overflows eprep-life group -> automatically counts as Elective #1!) + Archery (Elective #2)
        val audit = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.calculateAudit(
            profile = decoded,
            today = java.time.LocalDate.of(2026, 12, 24),
        )
        assertEquals("Star", audit.currentRankName)
        assertEquals("Life", audit.nextRankName)
        assertEquals(4, audit.completedBadgesCount)
        assertEquals(2, audit.eagleRequiredSlotsFilled)
        assertEquals(2, audit.electiveSlotsFilled)
        assertEquals(4, audit.totalBadgesTowardEagle21)
        assertEquals(8, audit.totalTentNights)
        assertEquals(8, audit.campingMbQualifyingNights)
        assertEquals(8.5, audit.totalHikingMiles, 0.01)
        assertEquals(4.0, audit.totalServiceHours, 0.01)
        assertEquals(4.0, audit.totalConservationHours, 0.01)
        assertTrue(audit.totalLeadershipDays >= 180L)
        // Star rank & non-awarded badges/awards appear in Needs Awarding at Next COH!
        assertTrue(audit.needsAwardingAtNextCoh.any { it.contains("Star") })

        // 5. Export CSV round-trip check
        val csv = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.exportYouthScoutbookCsv(decoded)
        assertTrue(csv.contains("Aubree,139876543,,Rank,Star"))
        assertTrue(csv.contains("Merit Badge,Emergency Preparedness,Yes"))
        assertTrue(csv.contains("Youth Leadership Position"))
    }

    @Test
    fun version4ScoutbookEagleBridgeOcr512728NetPayKiaMpgAndAskWork() {
        val clinics = SeedData.clinics()
        val vehicles = emptyList<com.geist.commandcenter.data.VehicleEntity>()
        val testToday = java.time.LocalDate.of(2026, 12, 24)

        // 1. Live Two-Way Scoutbook Plus <-> Kids' Path to Eagle Readiness & Outdoor Locker (Both Aubree & Chase!)
        var aubreeProfile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine
            .parseProfileJson(null, "aubree")

        // Mark off First Aid, Lifesaving, Emergency Preparedness (overflow alternative -> auto-fills Elective #1!),
        // Environmental Science (alternative for Sustainability), and Art (Elective #2) in Scoutbook Plus:
        aubreeProfile = aubreeProfile.copy(
            ranks = listOf(
                com.geist.commandcenter.data.YouthRankRecord("scout", "AWARDED", "2023-04-01", "2023-04-01", "2023-05-01"),
                com.geist.commandcenter.data.YouthRankRecord("tenderfoot", "AWARDED", "2023-08-01", "2023-08-01", "2023-09-01"),
                com.geist.commandcenter.data.YouthRankRecord("second-class", "AWARDED", "2024-01-10", "2024-01-10", "2024-02-01"),
                com.geist.commandcenter.data.YouthRankRecord("first-class", "AWARDED", "2024-06-15", "2024-06-15", "2024-07-01"),
                com.geist.commandcenter.data.YouthRankRecord("star", "AWARDED", "2025-01-15", "2025-01-15", "2025-02-01"),
                com.geist.commandcenter.data.YouthRankRecord("life", "AWARDED", "2025-08-01", "2025-08-01", "2025-09-01"),
            ),
            meritBadges = listOf(
                com.geist.commandcenter.data.YouthMeritBadgeRecord("mb-1", "first-aid", "First Aid", true, "COMPLETED", completedDateIso = "2024-03-01"),
                com.geist.commandcenter.data.YouthMeritBadgeRecord("mb-2", "lifesaving", "Lifesaving", true, "COMPLETED", completedDateIso = "2024-07-20"),
                com.geist.commandcenter.data.YouthMeritBadgeRecord("mb-3", "emergency-preparedness", "Emergency Preparedness", true, "AWARDED", completedDateIso = "2025-02-10"),
                com.geist.commandcenter.data.YouthMeritBadgeRecord("mb-4", "environmental-science", "Environmental Science", true, "COMPLETED", completedDateIso = "2025-06-18"),
                com.geist.commandcenter.data.YouthMeritBadgeRecord("mb-5", "art", "Art", false, "COMPLETED", completedDateIso = "2025-07-22"),
            ),
            positions = listOf(
                com.geist.commandcenter.data.YouthLeadershipPositionRecord(
                    id = "pos-1",
                    positionTitle = "Senior Patrol Leader (SPL)",
                    startDateIso = "2025-09-01",
                    endDateIso = "2026-04-01",
                    appliesToRank = "Eagle",
                ),
            ),
            campingTrips = listOf(
                com.geist.commandcenter.data.YouthCampingTripRecord("c-1", "Hawk Mountain Summer Camp", "HMSR", "2024-07-07", "", 6, 0, true),
                com.geist.commandcenter.data.YouthCampingTripRecord("c-2", "Pinnacle Fall Weekend", "Hamburg", "2025-10-12", "", 2, 0, false),
            ),
            hikes = listOf(
                com.geist.commandcenter.data.YouthHikingRecord("h-1", "Pinnacle Ridge", "Hamburg", "2025-10-13", 9.5, 1300),
            ),
            serviceProjects = listOf(
                com.geist.commandcenter.data.YouthServiceRecord("s-1", "Birdsboro Park Trail", "Trail Org", "2025-11-04", 6.5, true, true),
            ),
            eagleProjectTitle = "Birdsboro Trailhead Kiosk Build",
        )

        val settings = mutableMapOf(
            com.geist.commandcenter.data.ScoutbookPlusYouthEngine.settingsKeyFor("aubree") to
                com.geist.commandcenter.data.ScoutbookPlusYouthEngine.encodeProfileJson(aubreeProfile),
        )

        val liveAubree = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("aubree", settings, testToday)
        // 3 Eagle slots (First Aid, Lifesaving, Environmental Science) + 2 Elective slots (Emergency Preparedness overflow + Art) = 5 total!
        assertEquals(3, liveAubree.eagleRequiredEarned)
        assertEquals(2, liveAubree.electiveEarned)
        assertEquals(5, liveAubree.earnedTotal)
        assertEquals("Birdsboro Trailhead Kiosk Build", liveAubree.projectTitle)
        assertEquals(6.5, liveAubree.projectHoursLogged, 0.01)
        assertEquals("Life", liveAubree.currentRankName)
        assertTrue(liveAubree.slots.first { it.slotId == "eprep-lifesaving" }.displayTitle.contains("Emergency"))
        assertTrue(liveAubree.slots.first { it.slotId == "elec-1" }.isEarned)
        assertTrue(liveAubree.slots.first { it.slotId == "elec-1" }.displayTitle.contains("Lifesaving"))

        // Two-way toggle FROM Eagle Binder writes directly back into Scoutbook Plus JSON!
        val patchMap = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.toggleMedallionTwoWay("aubree", "communication", settings, "2026-12-24")
        settings.putAll(patchMap)
        val liveAfterToggle = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("aubree", settings, testToday)
        assertEquals(6, liveAfterToggle.earnedTotal)
        assertEquals(4, liveAfterToggle.eagleRequiredEarned)

        // Outdoor Locker auto-reflects Scoutbook camping/hiking/service/conservation!
        val liveOutdoor = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveOutdoorLog("aubree", settings)
        assertEquals(8, liveOutdoor.tentNights)
        assertEquals(9.5, liveOutdoor.hikingMiles, 0.01)
        assertEquals(6.5, liveOutdoor.serviceHours, 0.01)
        assertEquals(6.5, liveOutdoor.conservationHours, 0.01)

        // Chase Rank Board auto-lights up ranks & counters from Chase's Scoutbook Plus!
        val chaseProfile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.parseProfileJson(null, "chase").copy(
            ranks = listOf(
                com.geist.commandcenter.data.YouthRankRecord("scout", "AWARDED", "2026-03-01", "2026-03-01", "2026-03-15"),
                com.geist.commandcenter.data.YouthRankRecord("tenderfoot", "EARNED", "2026-09-10", "2026-09-10", ""),
            ),
            awards = listOf(
                com.geist.commandcenter.data.YouthSpecialAwardRecord("aw-1", "Totin' Chip", "Woods Tools", "2026-04-12", "2026-05-01"),
            ),
        )
        settings[com.geist.commandcenter.data.ScoutbookPlusYouthEngine.settingsKeyFor("chase")] =
            com.geist.commandcenter.data.ScoutbookPlusYouthEngine.encodeProfileJson(chaseProfile)
        val liveChaseBoard = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveChaseRankBoard(settings, testToday)
        assertTrue(liveChaseBoard.completedKeys.contains("scout:smc"))
        assertTrue(liveChaseBoard.completedKeys.contains("tf:smc-bor"))
        assertTrue(liveChaseBoard.completedKeys.contains("tf:woods-tools"))

        // 2. Official Eagle Application (Form 512-728) Chronological Verifier
        val eagleAudit = com.geist.commandcenter.data.CubAdventuresAndEagle512728Engine.auditEagleApplication512728(
            scoutKey = "aubree",
            settings = settings,
            today = testToday,
        )
        assertEquals(0, eagleAudit.warningCount)
        assertEquals("VERIFIED", eagleAudit.checks.first { it.code == "REQ-1A" }.status)
        assertEquals("VERIFIED", eagleAudit.checks.first { it.code == "REQ-1B" }.status)
        assertEquals("VERIFIED", eagleAudit.checks.first { it.code == "REQ-4" }.status)
        assertEquals("VERIFIED", eagleAudit.checks.first { it.code == "REQ-5" }.status)
        assertEquals("IN_PROGRESS", eagleAudit.checks.first { it.code == "REQ-3" }.status) // 6/21 badges so far

        // 3. 3-in-1 Camera & Screenshot OCR Parsers (Work Schedule + Gas/Toll Receipt)
        val parsedShifts = com.geist.commandcenter.data.ThreeInOneOcrParserEngine.parseWorkScheduleOcr(
            rawText = """
                2026-12-28 Dermatology Partners Lancaster 8:00 AM - 4:30 PM
                12/29/2026 Wyomissing 07:45 - 16:15
            """.trimIndent(),
            clinics = clinics,
        )
        assertEquals(2, parsedShifts.size)
        assertEquals("lancaster", parsedShifts[0].clinicId)
        assertEquals("08:00", parsedShifts[0].startTime24)
        assertEquals("16:30", parsedShifts[0].endTime24)
        assertEquals("wyomissing", parsedShifts[1].clinicId)

        val gasReceipt = com.geist.commandcenter.data.ThreeInOneOcrParserEngine.parseReceiptOcr(
            """
                WAWA #8142 BIRDSBORO PA
                2026-12-24
                REGULAR UNL 10.450 GAL @ $3.199/GAL
                TOTAL $33.43
                ODOMETER: 41250
            """.trimIndent()
        )
        assertEquals("FUEL", gasReceipt.kind)
        assertEquals(33.43, gasReceipt.totalAmountUsd, 0.01)
        assertEquals(10.45, gasReceipt.gallons, 0.01)
        assertEquals(41250, gasReceipt.odometer)

        // 4. Net Pay Forecaster + Tolls Add-On
        settings[com.geist.commandcenter.data.NetPayAndExpensePacketEngine.SETTINGS_KEY_WITHHOLDING_PCT] = "20.0"
        settings[com.geist.commandcenter.data.NetPayAndExpensePacketEngine.SETTINGS_KEY_TOLLS_JSON] =
            com.geist.commandcenter.data.NetPayAndExpensePacketEngine.encodeTolls(
                listOf(com.geist.commandcenter.data.TollOrParkingExpense("t1", "2026-12-22", "PA Turnpike / E-ZPass", "lancaster", 14.20, "PA Turnpike"))
            )
        val biweekly = com.geist.commandcenter.data.BiweeklyPayAuditEngine.evaluateCurrentAndPreviousPeriod(
            timeEntries = listOf(
                com.geist.commandcenter.data.TimeEntryEntity(
                    id = "te-1", dateIso = "2026-12-22", clinicId = "lancaster",
                    clockInTime = "08:00", clockOutTime = "16:00",
                    clockInEpochMs = 1_000_000L, clockOutEpochMs = 1_000_000L + (8 * 3600_000L),
                    breakMinutes = 0,
                    breakStartEpochMs = 0L,
                    notes = "",
                )
            ),
            shifts = emptyList(),
            settings = settings,
            today = testToday,
        ).first()
        val forecast = com.geist.commandcenter.data.NetPayAndExpensePacketEngine.forecastPeriod(
            biweekly = biweekly,
            settings = settings,
        )
        assertEquals(175.68, forecast.expectedGrossWagesUsd, 0.01) // 8h * $21.96
        assertEquals(140.54, forecast.estimatedNetTakeHomeWagesUsd, 0.01) // after 20% withholding
        assertEquals(14.20, forecast.tollsAndParkingUsd, 0.01)
        assertEquals(154.74, forecast.estimatedTotalCashInPocketUsd, 0.01)

        // 5. Dual-Kia Fuel Fill-Up & Real MPG Profit Math
        val mpgStats = com.geist.commandcenter.data.KiaGloveboxAndFuelEngine.computeMpgAnalytics(
            entries = listOf(
                com.geist.commandcenter.data.KiaFuelFillUpEntry("f1", "kia-2023", "2026-12-10", 40000, 10.0, 31.00),
                com.geist.commandcenter.data.KiaFuelFillUpEntry("f2", "kia-2023", "2026-12-20", 40310, 10.0, 31.00),
            ),
            vehicleId = "kia-2023",
        )
        assertEquals(31.0, mpgStats.measuredMpg, 0.1) // 310 mi / 10.0 gal = 31.0 MPG
        assertEquals(0.10, mpgStats.realFuelCostPerMileUsd, 0.01) // $3.10/gal / 31.0 MPG = $0.10/mi
        assertEquals(0.66, mpgStats.netProfitPerReimbMileUsd, 0.01) // $0.76 - $0.10 = $0.66/mi net!

        // 6. Selective Kids' Scouting Share Packet MUST strip private journal/pay/door-codes
        settings["paystubDepositsJson"] = "PRIVATE_DO_NOT_LEAK"
        val shareJson = com.geist.commandcenter.data.SnapshotAndSelectiveShareEngine.buildKidsScoutingSharePacketJson(settings)
        assertTrue(shareJson.contains("GEIST_FAMILY_SCOUTING_V4"))
        assertTrue(shareJson.contains("Birdsboro Trailhead Kiosk Build"))
        assertFalse(shareJson.contains("PRIVATE_DO_NOT_LEAK"))

        // 7. Ask Command Center Instant Natural-Language Query Engine
        val askAubree = com.geist.commandcenter.data.AskCommandCenterAndAnalyticsEngine.answerQuery(
            rawQuery = "How many badges until Aubree hits Eagle?",
            clinics = clinics, shifts = emptyList(), timeEntries = emptyList(),
            vehicles = vehicles, playbooks = emptyList(),
            settings = settings,
            today = testToday,
        )
        assertTrue(askAubree.isNotEmpty())
        assertEquals("FAMILY", askAubree.first().targetTab)
        assertTrue(askAubree.first().headline.contains("6/21"))
    }

    @Test
    fun version41BluetoothGpsTripJitterFilterSnappingOncePerDayDeductionAndGpxWork() {
        val clinics = SeedData.clinics()
        val settings = mapOf(
            "kiaBluetoothKeyword" to "Kia",
            "kia2016BluetoothKeyword" to "Alyssa Soul,2016 Kia",
        )

        // 1. Dual-Kia Bluetooth name matching (ignores Pixel Buds / watches, distinguishes 2023 vs 2016 Soul)
        assertEquals(
            "kia-2023",
            com.geist.commandcenter.data.BluetoothGpsTripEngine.resolveVehicleForBluetoothName("Kia Motors Multimedia", settings),
        )
        assertEquals(
            "kia-2016",
            com.geist.commandcenter.data.BluetoothGpsTripEngine.resolveVehicleForBluetoothName("Alyssa Soul HandsFree", settings),
        )
        assertEquals(
            null,
            com.geist.commandcenter.data.BluetoothGpsTripEngine.resolveVehicleForBluetoothName("Pixel Buds Pro", settings),
        )

        // 2. Morning Outbound Leg: Birdsboro 19508 (40.2637, -75.8041) -> Lancaster Clinic (40.0548, -76.3578)
        // Includes a noisy red-light jitter crumb (+0.00001 deg ~ 3 ft) that MUST be filtered out!
        val t0 = 1_766_580_000_000L
        val morningCrumbs = listOf(
            com.geist.commandcenter.data.GpsBreadcrumb(40.2637, -75.8041, t0, accuracyMeters = 6f, speedMph = 0.0),
            com.geist.commandcenter.data.GpsBreadcrumb(40.26371, -75.80411, t0 + 15_000L, accuracyMeters = 6f, speedMph = 0.2), // red-light drift -> rejected!
            com.geist.commandcenter.data.GpsBreadcrumb(40.2000, -75.9800, t0 + 900_000L, accuracyMeters = 8f, speedMph = 52.0),
            com.geist.commandcenter.data.GpsBreadcrumb(40.1200, -76.1800, t0 + 1_800_000L, accuracyMeters = 8f, speedMph = 55.0),
            com.geist.commandcenter.data.GpsBreadcrumb(40.0548, -76.3578, t0 + 2_700_000L, accuracyMeters = 7f, speedMph = 18.0),
        )

        val morningTrip = com.geist.commandcenter.data.BluetoothGpsTripEngine.finalizeTrip(
            tripId = "trip-am",
            vehicleId = "kia-2023",
            triggerSource = "BLUETOOTH_AUTO",
            bluetoothDeviceName = "Kia Motors",
            breadcrumbs = morningCrumbs,
            clinics = clinics,
            existingTrips = emptyList(),
            settings = settings,
        )!!

        assertEquals("Birdsboro Home (19508)", morningTrip.startPlaceLabel)
        assertTrue(morningTrip.endPlaceLabel.contains("Lancaster"))
        assertEquals("lancaster", morningTrip.matchedClinicId)
        assertEquals("WORK_CLINIC", morningTrip.tripCategory)
        assertTrue(morningTrip.gpsMiles > 28.0)
        // Morning leg absorbs the -6.9 mi daily deduction:
        assertEquals(morningTrip.gpsMiles - 6.9, morningTrip.reimbursableMiles, 0.05)

        // 3. Afternoon Return Leg on SAME day: Lancaster -> Birdsboro 19508
        // Because morningTrip ALREADY absorbed the -6.9 mi daily deduction today, return leg gets 100% of its GPS miles!
        val afternoonCrumbs = morningCrumbs.reversed().mapIndexed { idx, c ->
            c.copy(epochMs = t0 + 30_000_000L + idx * 700_000L)
        }
        val afternoonTrip = com.geist.commandcenter.data.BluetoothGpsTripEngine.finalizeTrip(
            tripId = "trip-pm",
            vehicleId = "kia-2023",
            triggerSource = "BLUETOOTH_AUTO",
            bluetoothDeviceName = "Kia Motors",
            breadcrumbs = afternoonCrumbs,
            clinics = clinics,
            existingTrips = listOf(morningTrip),
            settings = settings,
        )!!
        assertEquals("lancaster", afternoonTrip.matchedClinicId)
        assertEquals(afternoonTrip.gpsMiles, afternoonTrip.reimbursableMiles, 0.02)

        // 4. Local 5-Office Rule (Wyomissing = $0.00 reimb, but car odometer still gets GPS miles!)
        val localCrumbs = listOf(
            com.geist.commandcenter.data.GpsBreadcrumb(40.2637, -75.8041, t0, 6f, 0.0),
            com.geist.commandcenter.data.GpsBreadcrumb(40.3304, -75.9660, t0 + 1_200_000L, 6f, 38.0),
        )
        val wyoTrip = com.geist.commandcenter.data.BluetoothGpsTripEngine.finalizeTrip(
            tripId = "trip-wyo",
            vehicleId = "kia-2023",
            triggerSource = "BLUETOOTH_AUTO",
            bluetoothDeviceName = "Kia Motors",
            breadcrumbs = localCrumbs,
            clinics = clinics,
            existingTrips = emptyList(),
            settings = settings,
        )!!
        assertEquals("wyomissing", wyoTrip.matchedClinicId)
        assertEquals(0.0, wyoTrip.reimbursementUsd, 0.001)
        assertTrue(wyoTrip.odometerAppliedMiles >= 8)

        // 5. Reclassify to Scouting ($0.14/mi IRS charitable) + JSON & GPX round-trip
        val scoutTrip = com.geist.commandcenter.data.BluetoothGpsTripEngine.reclassifyTrip(
            trip = wyoTrip,
            newCategory = "SCOUTING",
            allTrips = listOf(wyoTrip),
            settings = settings,
        )
        assertEquals(wyoTrip.gpsMiles * 0.14, scoutTrip.scoutingDeductibleUsd, 0.02)

        val json = com.geist.commandcenter.data.BluetoothGpsTripEngine.encodeTripsJson(listOf(morningTrip, scoutTrip))
        val parsed = com.geist.commandcenter.data.BluetoothGpsTripEngine.parseTripsJson(json)
        assertEquals(2, parsed.size)
        val gpx = com.geist.commandcenter.data.BluetoothGpsTripEngine.exportTripGpx(morningTrip)
        assertTrue(gpx.contains("<trkpt lat=\"40.2637\""))
    }

    @Test
    fun version42CoCaptainSyncAutoClockWeatherCorridorMbRunnerAndGamePlanWork() {
        val clinics = SeedData.clinics()
        val badges = SeedData.meritBadges()
        val vehicles = listOf(
            com.geist.commandcenter.data.VehicleEntity(
                id = "kia-2023",
                name = "2023 Kia Soul",
                owner = "Chad",
                year = 2023,
                odometer = 28500,
                lastOilOdometer = 25000,
                oilIntervalMiles = 5000,
                lastTireOdometer = 25000,
                tireIntervalMiles = 6000,
                inspectionDue = "2027-05",
                notes = "",
            ),
            com.geist.commandcenter.data.VehicleEntity(
                id = "kia-2016",
                name = "Alyssa's 2016 Kia Soul",
                owner = "Alyssa",
                year = 2016,
                odometer = 94200,
                lastOilOdometer = 91000,
                oilIntervalMiles = 5000,
                lastTireOdometer = 90000,
                tireIntervalMiles = 6000,
                inspectionDue = "2027-08",
                notes = "",
            ),
        )

        // 1. Co-Captain Two-Way Sync: privacy enforcement + conflict-free checkoff + max-odometer merge
        val pixelFamily = listOf(
            com.geist.commandcenter.data.FamilyItemEntity(
                id = "fam-shared-1",
                lane = "donna",
                title = "Pick up Mom Rx in Pottstown",
                subtag = "Errands",
                dueDateIso = "2026-12-26",
                completed = false,
                notes = "",
                createdAt = 1000L,
            )
        )
        val alyssaIncomingFamily = listOf(
            pixelFamily.first().copy(completed = true), // Alyssa checked it off on her iPhone 15 Plus!
            com.geist.commandcenter.data.FamilyItemEntity(
                id = "fam-alyssa-new",
                lane = "aubree",
                title = "Marching Band uniform dry cleaning",
                subtag = "Band",
                dueDateIso = "2026-12-27",
                completed = false,
                notes = "Ready after 3pm",
                createdAt = 2000L,
            ),
        )
        val alyssaErrand = com.geist.commandcenter.data.CorridorErrandItem(
            id = "err-1",
            forWho = "Mom (Donna)",
            title = "Redner's grocery pickup",
            storeOrStop = "Douglassville 422",
            corridorId = com.geist.commandcenter.data.PaHighwayCorridor.US422_EAST.id,
            completed = false,
            createdAtMs = 3000L,
        )
        val alyssaSettings = mapOf(
            com.geist.commandcenter.data.CorridorErrandRadarEngine.SETTINGS_KEY_ERRANDS_JSON to
                com.geist.commandcenter.data.CorridorErrandRadarEngine.encodeErrandsJson(listOf(alyssaErrand)),
            "aubreeAdvancementDonePipe" to "aubree-life-1||aubree-life-2",
            "vaultPin" to "9999", // MUST BE STRIPPED FOR PRIVACY!
            "dreambeansShelfJson" to "[{\"id\":\"secret\"}]", // MUST BE STRIPPED FOR PRIVACY!
        )
        val alyssaVehicles = vehicles.map {
            if (it.id == "kia-2016") it.copy(odometer = it.odometer + 145) else it
        }
        val packet = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.buildPacket(
            senderDevice = "alyssa-iphone15plus",
            exportedAtIso = "2026-12-24T19:00:00Z",
            vehicles = alyssaVehicles,
            familyItems = alyssaIncomingFamily,
            shifts = emptyList(),
            settings = alyssaSettings,
            compactForUrlLink = true,
        )
        assertFalse(packet.sharedSafeSettings.containsKey("vaultPin"))
        assertFalse(packet.sharedSafeSettings.containsKey("dreambeansShelfJson"))

        val deepUrl = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.buildAlyssaSyncDeepLinkUrl(packet)
        assertTrue(deepUrl.contains("profile=alyssa&cocaptain_sync="))
        val decoded = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.decodeFromShareInput(deepUrl)!!
        val mergeReport = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.mergePacket(
            incoming = decoded,
            localVehicles = vehicles,
            localFamilyItems = pixelFamily,
            localShifts = emptyList(),
            localSettings = mapOf("aubreeAdvancementDonePipe" to "aubree-life-1||aubree-life-3"),
        )
        assertEquals(2, mergeReport.mergedFamilyItems.size)
        assertTrue(mergeReport.mergedFamilyItems.first { it.id == "fam-shared-1" }.completed)
        assertEquals(1, mergeReport.mergedCorridorErrands.size)
        val orig2016 = vehicles.first { it.id == "kia-2016" }.odometer
        assertEquals(orig2016 + 145, mergeReport.updatedKia2016Odometer)
        assertEquals(
            setOf("aubree-life-1", "aubree-life-2", "aubree-life-3"),
            mergeReport.mergedSafeSettings["aubreeAdvancementDonePipe"]!!.split("||").toSet(),
        )

        // 2. Apple Shortcuts iPhone 15 Plus Kia 2016 Bridge URLs
        assertTrue(com.geist.commandcenter.data.AlyssaIphoneShortcutsBridge.AUTO_START_KIA_2016_URL.contains("autogps=start"))
        assertTrue(com.geist.commandcenter.data.AlyssaIphoneShortcutsBridge.AUTO_STOP_KIA_2016_URL.contains("autogps=stop"))

        // 3. GPS Clinic Arrival Auto-Clock-In Prompt (within 0.45 mi of Lancaster) + Shift-Mileage Linker
        val lancCoords = com.geist.commandcenter.data.ClinicGeoRadar.coordForClinic("lancaster")
        val sampleTrip = com.geist.commandcenter.data.GpsDriveTripRecord(
            id = "gps-lanc-1",
            dateIso = "2026-12-26",
            vehicleId = "kia-2023",
            triggerSource = "BLUETOOTH_AUTO",
            bluetoothDeviceName = "2023 Kia Soul",
            startEpochMs = 1_798_000_000_000L,
            endEpochMs = 1_798_002_640_000L,
            startLat = 40.2637,
            startLon = -75.8041,
            endLat = lancCoords.lat,
            endLon = lancCoords.lon,
            startPlaceLabel = "Birdsboro Home (19508)",
            endPlaceLabel = "Derm Partners Lancaster",
            matchedClinicId = "lancaster",
            gpsMiles = 34.0,
            durationMinutes = 44,
            tripCategory = "WORK_CLINIC",
            reimbursableMiles = 27.1,
            reimbursementUsd = 20.60,
            scoutingDeductibleUsd = 0.0,
            odometerAppliedMiles = 34,
            encodedPolyline = "40.2637,-75.8041;40.0548,-76.3578",
        )
        val prompt = com.geist.commandcenter.data.ClinicArrivalClockLinkerEngine.evaluateParkArrivalPrompt(
            endLat = lancCoords.lat,
            endLon = lancCoords.lon,
            trip = sampleTrip,
            clinics = clinics,
            hasActiveTimeEntry = false,
        )
        assertTrue(prompt != null)
        assertEquals("lancaster", prompt!!.clinicId)
        assertTrue(prompt.headline.contains("21.96"))

        // Suppressed when already clocked in!
        val suppressed = com.geist.commandcenter.data.ClinicArrivalClockLinkerEngine.evaluateParkArrivalPrompt(
            endLat = lancCoords.lat,
            endLon = lancCoords.lon,
            trip = sampleTrip,
            clinics = clinics,
            hasActiveTimeEntry = true,
        )
        assertEquals(null, suppressed)

        val punch = com.geist.commandcenter.data.TimeEntryEntity(
            id = "te-lanc-1",
            dateIso = "2026-12-26",
            clinicId = "lancaster",
            clockInTime = "08:00",
            clockOutTime = "16:30",
            clockInEpochMs = 1_798_003_200_000L,
            clockOutEpochMs = 1_798_003_200_000L + (8L * 3600_000L) + (30L * 60_000L),
            breakMinutes = 30,
            breakStartEpochMs = 0L,
            notes = "Auto-linked GPS arrival",
        )
        val unified = com.geist.commandcenter.data.ClinicArrivalClockLinkerEngine.buildUnifiedShiftMileageSummaries(
            timeEntries = listOf(punch),
            gpsTrips = listOf(sampleTrip),
            clinics = clinics,
        )
        assertEquals(1, unified.size)
        assertEquals(8.0, unified.first().workedHours, 0.01)
        assertEquals(8.0 * 21.96 + 20.60, unified.first().combinedDayValueUsd, 0.05)

        // 4. PA Road Weather Buffer (+20m Snow & Ice) + Learned GPS Drive Time (44m real vs baseline)
        val lancClinic = clinics.first { it.id == "lancaster" }
        val learnedProfile = com.geist.commandcenter.data.LearnedCommuteAndWeatherEngine.computeSmartCommute(
            clinic = lancClinic,
            shiftStartHhMm = "08:00",
            shiftPrepBufferMinutes = 16,
            weatherMode = com.geist.commandcenter.data.PaRoadConditionMode.SNOW_ICE,
            gpsTrips = listOf(sampleTrip),
        )
        assertEquals(44, learnedProfile.learnedAvgMinutes)
        // 44m learned + 20m snow/ice + 16m prep = 80m before 08:00 -> 06:40!
        assertEquals("06:40", learnedProfile.recommendedLeaveByHhMm)

        // 5. Corridor-Smart On-the-Way-Home Errand Radar
        assertEquals(
            com.geist.commandcenter.data.PaHighwayCorridor.US422_EAST,
            com.geist.commandcenter.data.CorridorErrandRadarEngine.corridorForClinic("pottstown"),
        )
        assertEquals(
            com.geist.commandcenter.data.PaHighwayCorridor.US222_SOUTH_TURNPIKE,
            com.geist.commandcenter.data.CorridorErrandRadarEngine.corridorForClinic("lancaster"),
        )
        val matchedPottstown = com.geist.commandcenter.data.CorridorErrandRadarEngine.matchOnRouteErrandsForClinic(
            activeClinicId = "pottstown",
            corridorErrands = listOf(alyssaErrand),
            familyItems = pixelFamily,
        )
        assertEquals(2, matchedPottstown.size) // Both Douglassville 422 errand + Mom Pottstown Rx!

        // 6. Live Merit Badge Counseling Session Runner (all 18 badges have 4+ checkpoints)
        assertEquals(18, badges.size)
        badges.forEach { b ->
            val cps = com.geist.commandcenter.data.MeritBadgeSessionRunnerEngine.checkpointsForBadge(b)
            assertTrue("Expected checkpoints for ${b.id}", cps.size >= 4)
        }
        val aiBadge = badges.first { it.id == "artificial-intelligence" }
        val aiCps = com.geist.commandcenter.data.MeritBadgeSessionRunnerEngine.checkpointsForBadge(aiBadge)
        val runRec = com.geist.commandcenter.data.MbCounselingSessionRunRecord(
            id = "run-1",
            dateIso = "2026-12-26",
            badgeId = aiBadge.id,
            badgeName = aiBadge.name,
            format = "In-Person",
            scoutsRosterPipe = "Liam K. (Troop 537)||Noah R. (Troop 537)",
            checkedCheckpointsPipe = aiCps.joinToString("||"),
            outcomeStatus = "BLUE_CARD_COMPLETE",
            counselorNotes = "Great ethics discussion",
        )
        val chairReport = com.geist.commandcenter.data.MeritBadgeSessionRunnerEngine.buildAdvancementChairExportSummary(runRec)
        assertTrue(chairReport.contains("Artificial Intelligence"))
        assertTrue(chairReport.contains("BLUE CARD"))

        // 7. 1-Tap Family Game Plan SMS Formatter
        val pottstownShift = com.geist.commandcenter.data.ShiftEntity(
            id = "sh-pott",
            dateIso = "2026-12-26",
            clinicId = "pottstown",
            startTime = "08:00",
            endTime = "16:30",
            bufferMinutes = 15,
            vehicleId = "kia-2023",
            roundTripMiles = 26.0,
            leaveBy = "07:20",
            mileageApplied = false,
            notes = "",
        )
        val alyssaSms = com.geist.commandcenter.data.DailyGamePlanSmsEngine.buildDigestText(
            recipient = com.geist.commandcenter.data.GamePlanRecipient.ALYSSA,
            dateIso = "2026-12-26",
            clinics = clinics,
            shifts = listOf(pottstownShift),
            familyItems = pixelFamily,
            mbSessions = emptyList(),
            phillyTeams = emptyList(),
            settings = alyssaSettings,
        )
        assertTrue(alyssaSms.contains("Pottstown"))
        assertTrue(alyssaSms.contains("On my route home"))
    }

    @Test
    fun version50CloudRoomCockpitPainterYearEndEagleWorkbookAndCarpoolSolverWork() {
        val clinics = SeedData.clinics()

        // 1. Co-Captain Cloud Room includes v5.0 shared family-safe keys while still blocking private keys
        assertEquals("geist-cocaptain-v5-room.json", com.geist.commandcenter.data.CoCaptainCloudRoomEngine.DRIVE_ROOM_FILENAME)
        assertTrue("v50CarpoolAssignmentsJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)
        assertTrue("v50EagleWorkbook_aubree_json" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)
        assertTrue("v50LastParkedKiaJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 2. Parked Kia Pin JSON round-trip + Walking Distance & 8-Point Compass Bearing
        val pin = com.geist.commandcenter.data.ParkedKiaPin(
            vehicleId = "kia-2023",
            vehicleLabel = "2023 Kia Soul",
            lat = 40.0417,
            lon = -76.3055,
            placeLabel = "Lancaster Clinic Lot",
            parkedAtEpochMs = 1798200000000L,
            parkedTime12h = "7:46 AM",
            lastTripMiles = 35.2,
        )
        val pinJson = com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.encodeParkedPinJson(pin)
        val parsedPin = com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.parseParkedPinJson(pinJson)!!
        assertEquals("Lancaster Clinic Lot", parsedPin.placeLabel)
        assertEquals(35.2, parsedPin.lastTripMiles, 0.01)
        val (walkDist, compass) = com.geist.commandcenter.data.KiaCockpitAndParkedPinEngine.computeWalkingDistanceAndCompass(
            fromLat = 40.0405,
            fromLon = -76.3055,
            toLat = 40.0417,
            toLon = -76.3055,
        )
        assertTrue(walkDist.contains("ft"))
        assertEquals("N", compass)

        // 3. Batch Monthly Clinic Rotation Painter + Exact FLSA >40h OT & 5-Local-Clinic $0 Rule
        val cells = com.geist.commandcenter.data.MonthlyRotationPainterEngine.buildMonthCalendarCells("2027-01")
        assertEquals(0, cells.size % 7)
        assertEquals(31, cells.count { it != null })

        // Paint 6 shifts in the same Mon-Sun week (Jan 4..Jan 9, 2027):
        // 5 Exeter days ($0 local) + 1 Lancaster day (reimbursable), 6 * 8h = 48h -> 40h regular + 8h FLSA OT!
        val painted = mapOf(
            "2027-01-04" to "exeter",
            "2027-01-05" to "exeter",
            "2027-01-06" to "exeter",
            "2027-01-07" to "exeter",
            "2027-01-08" to "exeter",
            "2027-01-09" to "lancaster",
        )
        val forecast = com.geist.commandcenter.data.MonthlyRotationPainterEngine.forecastPaintedMonth(
            yearMonthStr = "2027-01",
            dateToClinicId = painted,
            clinics = clinics,
            netHoursPerShift = 8.0,
        )
        assertEquals(6, forecast.scheduledShiftDays)
        assertEquals(40.0, forecast.regularHours, 0.01)
        assertEquals(8.0, forecast.overtimeHours, 0.01)
        // Expected gross wages: 40 * 21.96 ($878.40) + 8 * 32.94 ($263.52) = $1,141.92
        assertEquals(1141.92, forecast.projectedGrossWagesUsd, 0.01)
        assertTrue(forecast.projectedMileageReimbUsd > 40.0) // Only Lancaster pays mileage; all 5 Exeter days = $0

        // 4. Year-End Tax, Payroll & Scouting Closeout Wizard (W-2 + Kia Business % + $0.14/mi IRS Scouting)
        val oopJson = com.geist.commandcenter.data.YearEndCloseoutEngine.encodeScoutingExpenses(
            listOf(
                com.geist.commandcenter.data.YearEndCloseoutEngine.ScoutingOutOfPocketItem(
                    id = "oop-1",
                    dateIso = "2026-10-12",
                    description = "Frontier Roundtable & Merit Badge Pamphlets",
                    category = "MB Supplies",
                    amountUsd = 42.50,
                )
            )
        )
        val scoutTripsJson = """[{"id":"st-1","dateIso":"2026-11-04","purpose":"Frontier District Roundtable","destination":"Hawk Mountain Council Center","roundTripMiles":100.0,"category":"Roundtable"}]"""
        val taxShift = com.geist.commandcenter.data.ShiftEntity(
            id = "sh-2026-lanc",
            dateIso = "2026-11-10",
            clinicId = "lancaster",
            startTime = "08:00",
            endTime = "16:30",
            bufferMinutes = 15,
            vehicleId = "kia-2023",
            roundTripMiles = 76.9,
            leaveBy = "06:55",
            mileageApplied = true,
            notes = "",
        )
        val taxReport = com.geist.commandcenter.data.YearEndCloseoutEngine.compileYearReport(
            taxYear = 2026,
            timeEntries = emptyList(),
            shifts = listOf(taxShift),
            settings = mapOf(
                "reimbCreatedFromHereIdsPipe" to "sh-2026-lanc",
                "scoutingTaxTripsJson" to scoutTripsJson,
                com.geist.commandcenter.data.YearEndCloseoutEngine.SETTINGS_KEY_SCOUT_OOP_EXPENSES_JSON to oopJson,
                "v50Kia2023Jan1Odo_2026" to "20000",
                "v50Kia2023Dec31Odo_2026" to "21000",
            ),
        )
        assertEquals(70.0, taxReport.reimbursedWorkMiles, 0.01) // 76.9 - 6.9 = 70.0
        assertEquals(6.9, taxReport.unreimbursedWorkMiles, 0.01)
        assertEquals(14.00, taxReport.scoutingIrsMileageDeductionUsd, 0.01) // 100 mi * $0.14 = $14.00
        assertEquals(56.50, taxReport.totalScoutingCharitableDeductionUsd, 0.01) // $14.00 + $42.50
        assertEquals(7.7, taxReport.kia2023BusinessUsePercent ?: 0.0, 0.1)
        assertTrue(com.geist.commandcenter.data.YearEndCloseoutEngine.exportCsvSummary(taxReport).contains("56.50"))

        // 5. Eagle Scout Service Project Workbook JSON Round-Trip
        val wb = com.geist.commandcenter.data.EagleProjectWorkbookState(
            scoutKey = "aubree",
            projectTitle = "Birdsboro Trailhead Kiosk & Bench Restoration",
            beneficiaryName = "Birdsboro Parks & Recreation",
            unitLeaderApprovalDate = "2026-12-01",
            committeeApprovalDate = "2026-12-05",
            beneficiaryApprovalDate = "2026-12-08",
            councilDistrictApprovalDate = "2026-12-15",
            workdayLogs = listOf(
                com.geist.commandcenter.data.EagleWorkdayLogEntry(
                    id = "wd-1",
                    dateIso = "2026-12-20",
                    activityNote = "Site prep & post installation",
                    candidateHours = 6.5,
                    youthHours = 18.0,
                    adultHours = 12.0,
                )
            ),
            materials = listOf(
                com.geist.commandcenter.data.EagleMaterialCostItem(
                    id = "mat-1",
                    itemName = "Pressure-treated 4x4 posts & hardware",
                    sourceOrDonor = "Home Depot Donor Discount",
                    costUsd = 185.40,
                )
            ),
        )
        val decodedWb = com.geist.commandcenter.data.EagleProjectWorkbookEngine.parseWorkbookJson(
            com.geist.commandcenter.data.EagleProjectWorkbookEngine.encodeWorkbookJson(wb),
            "aubree",
        )
        assertEquals(4, decodedWb.approvalsCompletedCount)
        assertEquals(36.5, decodedWb.grandTotalHours, 0.01)
        assertEquals(185.40, decodedWb.totalMaterialsUsd, 0.01)

        // 6. Family Season Schedule Importer & Double-Booked Evening Carpool Conflict Solver
        val rawEmail = """
            - 4/14/2027 vs Exeter Township Softball 5:30 PM
            - Apr 14, 2027 Chase Baseball @ Daniel Boone 6:00 PM
            - 2027-04-17 BICYFL Spring Clinic 9:00 AM
        """.trimIndent()
        val drafts = com.geist.commandcenter.data.SeasonScheduleAndCarpoolConflictEngine.parseRawSeasonScheduleText(rawEmail)
        assertEquals(3, drafts.size)
        assertEquals("2027-04-14", drafts[0].dateIso)
        assertEquals("aubree", drafts[0].lane)
        assertEquals("chase", drafts[1].lane)
        assertEquals("football", drafts[2].lane)

        val famItems = drafts.mapIndexed { i, d ->
            com.geist.commandcenter.data.FamilyItemEntity(
                id = "ev-$i",
                lane = d.lane,
                title = d.title,
                subtag = d.subtag,
                dueDateIso = d.dateIso,
                completed = false,
                notes = d.notes,
                createdAt = 1000L + i,
            )
        }
        val conflicts = com.geist.commandcenter.data.SeasonScheduleAndCarpoolConflictEngine.detectCarpoolConflicts(
            familyItems = famItems,
            shifts = emptyList(),
            clinics = clinics,
            fromDateIso = "2027-04-01",
        )
        assertEquals(1, conflicts.size) // April 14, 2027 is Wednesday (Frontier Roundtable + 2 overlapping kid games!)
        assertTrue(conflicts[0].guardrailNotice.contains("Roundtable"))
        assertEquals(2, conflicts[0].events.size)

        val assignJson = com.geist.commandcenter.data.SeasonScheduleAndCarpoolConflictEngine.encodeAssignmentsMap(
            mapOf("ev-0" to "ALYSSA_2016", "ev-1" to "DONNA_CARPOOL")
        )
        val parsedAssign = com.geist.commandcenter.data.SeasonScheduleAndCarpoolConflictEngine.parseAssignmentsMap(assignJson)
        assertEquals("ALYSSA_2016", parsedAssign["ev-0"])
        assertEquals("DONNA_CARPOOL", parsedAssign["ev-1"])
    }

    @Test
    fun version51OrganizationSectionIsolationAndOffDayDrivingRuleWork() {
        val scheduledShifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-1",
                dateIso = "2026-12-28",
                clinicId = "lancaster",
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 78.0,
                leaveBy = "07:03",
                mileageApplied = false,
                notes = "",
            )
        )

        // 1. Off-day with zero scheduled clinic shift and zero time-clock punches -> automatically promotes DRIVING!
        assertFalse(
            com.geist.commandcenter.data.OrganizationSectionEngine.isScheduledToWorkOnDate(
                dateIso = "2026-12-27",
                shifts = scheduledShifts,
                timeEntries = emptyList(),
            )
        )
        assertEquals(
            "DRIVING",
            com.geist.commandcenter.data.OrganizationSectionEngine.resolvePrimaryWorkOrDrivingSection(
                dateIso = "2026-12-27",
                shifts = scheduledShifts,
                timeEntries = emptyList(),
            )
        )

        // 2. Scheduled shift day -> promotes WORK!
        assertTrue(
            com.geist.commandcenter.data.OrganizationSectionEngine.isScheduledToWorkOnDate(
                dateIso = "2026-12-28",
                shifts = scheduledShifts,
                timeEntries = emptyList(),
            )
        )
        assertEquals(
            "WORK",
            com.geist.commandcenter.data.OrganizationSectionEngine.resolvePrimaryWorkOrDrivingSection(
                dateIso = "2026-12-28",
                shifts = scheduledShifts,
                timeEntries = emptyList(),
            )
        )

        // 3. Unscheduled day where user clocks in anyway (e.g. float coverage or admin) -> promotes WORK!
        val activePunch = listOf(
            com.geist.commandcenter.data.TimeEntryEntity(
                id = "tc-1",
                dateIso = "2026-12-26",
                clinicId = "exeter",
                clockInTime = "08:00",
                clockOutTime = "",
                clockInEpochMs = 1_700_000_000_000L,
                clockOutEpochMs = 0L,
                breakMinutes = 0,
                breakStartEpochMs = 0L,
                notes = "",
            )
        )
        assertTrue(
            com.geist.commandcenter.data.OrganizationSectionEngine.isScheduledToWorkOnDate(
                dateIso = "2026-12-27",
                shifts = scheduledShifts,
                timeEntries = activePunch,
            )
        )
        assertEquals(
            "WORK",
            com.geist.commandcenter.data.OrganizationSectionEngine.resolvePrimaryWorkOrDrivingSection(
                dateIso = "2026-12-27",
                shifts = scheduledShifts,
                timeEntries = activePunch,
            )
        )
    }

    @Test
    fun version52AllSevenSectionEnginesWork() {
        val clinics = SeedData.clinics()
        val lancaster = clinics.first { it.id == "lancaster" }
        val exeter = clinics.first { it.id == "exeter" }

        // 1. Work Section: Float Shift "Worth It?" Swap Calculator (locked $21.96/hr, 1.5x OT $32.94/hr, $0.76/mi - 6.9 mi)
        val floatEval = com.geist.commandcenter.data.FloatShiftWorthItEngine.evaluateShift(
            clinic = lancaster,
            shiftHours = 8.0,
            existingWeekWorkedHours = 36.0, // 4h regular + 4h OT!
            hourlyRate = 21.96,
            mileRate = 0.76,
            deductionMiles = 6.9,
            kiaMpg = 31.0,
            gasPricePerGallon = 3.35,
            roundTripTollsUsd = 0.0,
        )
        assertEquals(4.0, floatEval.regularHours, 0.001)
        assertEquals(4.0, floatEval.overtimeHours, 0.001)
        assertEquals((4.0 * 21.96) + (4.0 * 32.94), floatEval.grossWageUsd, 0.01)
        assertTrue(floatEval.taxFreeMileageUsd > 30.0)
        assertTrue(floatEval.netMileageProfitUsd > 20.0)

        val localEval = com.geist.commandcenter.data.FloatShiftWorthItEngine.evaluateShift(
            clinic = exeter,
            shiftHours = 8.0,
        )
        assertTrue(localEval.isLocalZeroReimbOffice)
        assertEquals(0.0, localEval.taxFreeMileageUsd, 0.001)

        // 2. Today Section: Sunday Week Lock-In Wizard Engine
        val monday = LocalDate.of(2026, 12, 28)
        val lockIn = com.geist.commandcenter.data.WeekLockInWizardEngine.buildSummary(
            mondayDate = monday,
            shifts = emptyList(),
            clinics = clinics,
            mbSessions = emptyList(),
            familyItems = emptyList(),
            draftOverrides = mapOf("2026-12-28" to "lancaster", "2026-12-29" to "exeter"),
        )
        assertEquals(2, lockIn.scheduledWorkDays)
        assertEquals(3, lockIn.openMbSlotDates.size) // Mon, Tue, Sat open
        assertTrue(lockIn.coCaptainSmsDraft.contains("Lancaster"))

        // 3. Driving Section: PA Turnpike / Fuel Profit & Birdsboro 19508 Corridor Weather
        val rawExpenses = com.geist.commandcenter.data.DrivingFuelTollAndCorridorEngine.encodeEntries(
            listOf(
                com.geist.commandcenter.data.DrivingExpenseEntry(
                    id = "e1",
                    dateIso = "2026-12-26",
                    vehicleId = "kia-2023",
                    kind = "fuel",
                    corridorOrStation = "Sheetz Birdsboro 422",
                    amountUsd = 32.50,
                    gallons = 9.7,
                ),
                com.geist.commandcenter.data.DrivingExpenseEntry(
                    id = "e2",
                    dateIso = "2026-12-26",
                    vehicleId = "kia-2023",
                    kind = "toll",
                    corridorOrStation = "I-176 / PA Turnpike Morgantown",
                    amountUsd = 4.40,
                ),
            )
        )
        val parsedExpenses = com.geist.commandcenter.data.DrivingFuelTollAndCorridorEngine.parseEntries(rawExpenses)
        assertEquals(2, parsedExpenses.size)
        val profit = com.geist.commandcenter.data.DrivingFuelTollAndCorridorEngine.summarizeProfit(
            entries = parsedExpenses,
            totalReimbursementEarnedUsd = 100.00,
            totalCarMilesLogged = 200.0,
        )
        assertEquals(63.10, profit.netTaxFreeSurplusUsd, 0.01)

        val winterCorridors = com.geist.commandcenter.data.DrivingFuelTollAndCorridorEngine.evaluateBirdsboroCorridors(
            tempFahrenheit = 28.0,
            precipProbabilityPct = 70,
            weatherLabel = "Light Snow",
        )
        assertTrue(winterCorridors.all { it.extraBufferMinutes >= 15 })

        // 4. Scouting Section: YPT 2-Deep Prerequisite Message & Campout Packing Loadouts
        val firstAid = SeedData.meritBadges().first { it.id == "first-aid" }
        val yptDraft = com.geist.commandcenter.data.ScoutingYptMessageAndLoadoutEngine.buildTwoDeepPrerequisiteMessage(
            badge = firstAid,
            scoutName = "Evan",
            troopLabel = "Troop 595",
            parentOrLeaderName = "Sarah (Mom)",
            fromDate = LocalDate.of(2026, 12, 27), // Sunday -> next open Mon/Tue/Sat
        )
        assertTrue(yptDraft.messageBody.contains("Hi Evan and Sarah (Mom)"))
        assertTrue(yptDraft.messageBody.contains("Youth Protection two-deep"))
        assertEquals(4, yptDraft.openSlotDates.size)

        var packPipe = com.geist.commandcenter.data.ScoutingYptMessageAndLoadoutEngine.toggleCheckedKey("", "weekend_tent:aubree:0")
        packPipe = com.geist.commandcenter.data.ScoutingYptMessageAndLoadoutEngine.toggleCheckedKey(packPipe, "weekend_tent:chase:0")
        assertEquals(2, com.geist.commandcenter.data.ScoutingYptMessageAndLoadoutEngine.parseCheckedKeys(packPipe).size)

        // 5. Family Section: BICYFL Live Scoreboard & Paste-Any-Schedule Importer
        var game = com.geist.commandcenter.data.BicyflLiveGameState(homeTeam = "Birdsboro", awayTeam = "Exeter")
        game = com.geist.commandcenter.data.BicyflScoreboardAndSchedulePasteEngine.applyScore(game, true, 6, "TD")
        game = com.geist.commandcenter.data.BicyflScoreboardAndSchedulePasteEngine.applyScore(game, true, 2, "2PT")
        val roundTripGame = com.geist.commandcenter.data.BicyflScoreboardAndSchedulePasteEngine.parseGame(
            com.geist.commandcenter.data.BicyflScoreboardAndSchedulePasteEngine.encodeGame(game)
        )
        assertEquals(8, roundTripGame.homeScore)

        val pastedRows = com.geist.commandcenter.data.BicyflScoreboardAndSchedulePasteEngine.parsePastedSchedule(
            rawText = """
                5/12 vs Exeter Fastpitch 6:00 PM
                May 16 @ Twin Valley Doubleheader 10:00 AM
                2027-05-20 Home vs Governor Mifflin 5:30 PM
            """.trimIndent(),
            defaultSubtag = "Softball",
            referenceYear = 2027,
        )
        assertEquals(3, pastedRows.size)
        assertEquals("2027-05-12", pastedRows[0].dateIso)
        assertEquals("2027-05-16", pastedRows[1].dateIso)
        assertEquals("2027-05-20", pastedRows[2].dateIso)
    }

    @Test
    fun version53Wave1AllSixEnginesWork() {
        val clinics = SeedData.clinics()
        val kia2023 = com.geist.commandcenter.data.VehicleEntity(
            id = "kia-2023",
            name = "2023 Kia Soul",
            owner = "Chad",
            year = 2023,
            odometer = 24_500,
            lastOilOdometer = 21_500,
            oilIntervalMiles = 5_000,
            lastTireOdometer = 20_000,
            tireIntervalMiles = 6_000,
            inspectionDue = "2027-04",
            notes = "",
        )

        // 1. Work: Per-Clinic Provider Tray & Rooming Preferences (Zero-PHI)
        val encodedPrefs = com.geist.commandcenter.data.ProviderTrayPreferencesEngine.encodeAll(
            listOf(
                com.geist.commandcenter.data.ProviderTrayPreference(
                    id = "p1",
                    clinicId = "lancaster",
                    providerName = "Dr. Miller",
                    gloveSize = "7.5",
                    traySetupNotes = "Shave biopsy setup + 30g needle",
                    cryoAndPathologyNotes = "Top off LN2 before 8am",
                    roomingFlowNotes = "Paper gown for full-body checks",
                )
            )
        )
        val parsedPrefs = com.geist.commandcenter.data.ProviderTrayPreferencesEngine.parseAll(encodedPrefs)
        assertEquals(1, parsedPrefs.size)
        assertEquals("Dr. Miller", parsedPrefs.first().providerName)

        // 2. Family: Busy-Night Dinner & Shared Grocery Run Board
        val monday = LocalDate.of(2026, 12, 28)
        val dinnerBoard = com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine.buildWeekDinnerBoard(
            mondayDate = monday,
            shifts = listOf(
                com.geist.commandcenter.data.ShiftEntity(
                    id = "s1",
                    dateIso = "2026-12-28",
                    clinicId = "lancaster",
                    startTime = "08:00",
                    endTime = "16:30",
                    bufferMinutes = 15,
                    vehicleId = "kia-2023",
                    roundTripMiles = 70.0,
                    leaveBy = "06:55",
                    mileageApplied = false,
                    notes = "",
                )
            ),
            clinics = clinics,
            familyItems = emptyList(),
            savedMeals = mapOf("2026-12-30" to "Crockpot Chili"),
        )
        assertEquals(7, dinnerBoard.size)
        assertTrue(dinnerBoard[0].isBusyNight) // Monday long Lancaster float (70 mi RT)
        assertTrue(dinnerBoard[2].isBusyNight) // Wednesday Frontier Roundtable
        assertEquals("Crockpot Chili", dinnerBoard[2].plannedMeal)
        assertTrue(dinnerBoard[3].isBusyNight) // Thursday Scouts Night

        val encodedGroceries = com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine.encodeGroceries(
            listOf(
                com.geist.commandcenter.data.SharedGroceryItem(
                    id = "g1",
                    title = "Ground Turkey",
                    category = "Produce & Meat",
                    storeTag = "Giant",
                    completed = false,
                )
            )
        )
        assertEquals(1, com.geist.commandcenter.data.BusyNightDinnerAndGroceryEngine.parseGroceries(encodedGroceries).size)

        // 3. Driving: PA Inspection / Registration Radar & Service Pace Predictor
        val kiaPred = com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.predictForVehicle(
            vehicle = kia2023,
            config = com.geist.commandcenter.data.KiaComplianceConfig(
                vehicleId = "kia-2023",
                inspectionDueYm = "2027-04",
                registrationDueYm = "2027-06",
                estimatedWeeklyMiles = 350,
            ),
            shifts = emptyList(),
            today = LocalDate.of(2026, 12, 26),
        )
        assertEquals(4L, kiaPred.inspectionMonthsLeft)
        assertEquals(350, kiaPred.weeklyMilesPace)
        assertTrue(kiaPred.nextMajorMilestoneMiles > kia2023.odometer)

        // 4. Scouting (Kids): BOR Coach & Eagle Reference Letter Tracker
        assertTrue(com.geist.commandcenter.data.BoardOfReviewAndEagleRefsEngine.questionsForScout("aubree").isNotEmpty())
        assertTrue(com.geist.commandcenter.data.BoardOfReviewAndEagleRefsEngine.questionsForScout("chase").isNotEmpty())
        val defaultRefs = com.geist.commandcenter.data.BoardOfReviewAndEagleRefsEngine.parseRefs("")
        assertEquals(6, defaultRefs.size)
        assertEquals("Requested", com.geist.commandcenter.data.BoardOfReviewAndEagleRefsEngine.nextRefStatus("Not Requested"))

        // 5. Scouting (Frontier): Unit-Visit Rotation Planner
        val unitRows = com.geist.commandcenter.data.FrontierUnitVisitAndRoundtableEngine.evaluateVisitRotation(
            units = listOf(
                com.geist.commandcenter.data.AssignedFrontierUnit("u1", "Troop 595", "Thu 7pm", "Birdsboro", "SM"),
                com.geist.commandcenter.data.AssignedFrontierUnit("u2", "Pack 543", "Tue 6:30pm", "Douglassville", "CM"),
            ),
            logs = listOf(
                com.geist.commandcenter.data.CommissionerLogEntity("l1", "Troop 595", "2026-12-20", "Unit Visit", "Strong", "")
            ),
            today = LocalDate.of(2026, 12, 26),
        )
        assertEquals("Pack 543", unitRows.first().unit.unitName) // Overdue sorts first
        assertTrue(unitRows.first().isOverdue)
        assertFalse(unitRows.last().isOverdue)

        // 6. Journal & Downtime: Weekly Rollup & CFB 26 / Madden 26 Prospect Board
        val digest = com.geist.commandcenter.data.JournalRollupAndDynastyBoardEngine.buildWeeklyDigest(
            entries = listOf(
                com.geist.commandcenter.data.JournalEntryEntity(
                    id = "j1",
                    entryDateIso = "2026-12-25",
                    mode = "evening",
                    prompt1 = "Great Christmas family dinner",
                    prompt2 = "",
                    prompt3 = "",
                    prompt4 = "Alyssa, Aubree & Chase",
                    prompt5 = "",
                    updatedAt = 1L,
                )
            ),
            today = LocalDate.of(2026, 12, 26),
        )
        assertEquals(1, digest.entriesThisWeek)
        assertEquals(1, digest.winsAndHighlights.size)
        assertEquals(1, digest.gratitudes.size)

        val targetsRaw = com.geist.commandcenter.data.JournalRollupAndDynastyBoardEngine.encodeTargets(
            listOf(
                com.geist.commandcenter.data.DynastyProspectTarget("t1", "cfb26", "Marcus Vance", "QB", "5★ PA", "Offered")
            )
        )
        val parsedTargets = com.geist.commandcenter.data.JournalRollupAndDynastyBoardEngine.parseTargets(targetsRaw)
        assertEquals("Marcus Vance", parsedTargets.first().prospectName)
    }

    @Test
    fun version54Wave2AllSevenEnginesWork() {
        val clinics = SeedData.clinics()
        val badges = SeedData.meritBadges()
        val vehicles = listOf(
            com.geist.commandcenter.data.VehicleEntity(
                id = "kia-2023",
                name = "2023 Kia Soul",
                owner = "Chad",
                year = 2023,
                odometer = 29400,
                lastOilOdometer = 25000,
                oilIntervalMiles = 5000,
                lastTireOdometer = 25000,
                tireIntervalMiles = 6000,
                inspectionDue = "2027-05",
                notes = "",
            )
        )

        // 1. Today: First-Unlock Morning Briefing (after 5:00 AM, dismissible per day)
        assertFalse(com.geist.commandcenter.data.FirstUnlockMorningBriefingEngine.shouldSurfaceMorningCard("2026-12-26", 4, null))
        assertTrue(com.geist.commandcenter.data.FirstUnlockMorningBriefingEngine.shouldSurfaceMorningCard("2026-12-26", 6, null))
        assertFalse(com.geist.commandcenter.data.FirstUnlockMorningBriefingEngine.shouldSurfaceMorningCard("2026-12-26", 6, "2026-12-26"))

        val satShift = com.geist.commandcenter.data.ShiftEntity(
            id = "s-lanc",
            dateIso = "2026-12-26",
            clinicId = "lancaster",
            startTime = "08:00",
            endTime = "16:30",
            bufferMinutes = 15,
            vehicleId = "kia-2023",
            roundTripMiles = 68.0,
            leaveBy = "07:01",
            mileageApplied = false,
            notes = "",
        )
        val sunShift = satShift.copy(id = "s-exeter", dateIso = "2026-12-27", clinicId = "exeter", roundTripMiles = 14.0, leaveBy = "07:30")
        val amBrief = com.geist.commandcenter.data.FirstUnlockMorningBriefingEngine.buildDigest(
            todayIso = "2026-12-26",
            clinics = clinics,
            shifts = listOf(satShift),
            vehicles = vehicles,
            activeVehicleId = "kia-2023",
            mbSessions = emptyList(),
            meritBadges = badges,
            familyItems = emptyList(),
            journalEntries = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(amBrief.isWorkDayToday)
        assertTrue(amBrief.headline.contains("Lancaster"))
        assertTrue(amBrief.spokenScript.contains("Good morning Chad"))

        // 2. Work: Clock-Out Wrap-Up ($21.96/hr + $0.76/mi - 6.9 mi) & Tomorrow Prep
        val satPunch = com.geist.commandcenter.data.TimeEntryEntity(
            id = "te-sat",
            dateIso = "2026-12-26",
            clinicId = "lancaster",
            clockInTime = "08:00",
            clockOutTime = "16:30",
            clockInEpochMs = 1_000_000L,
            clockOutEpochMs = 1_000_000L + (8L * 3600_000L) + (30L * 60_000L),
            breakMinutes = 30,
            breakStartEpochMs = 0L,
            notes = "",
        )
        val prepPipe = com.geist.commandcenter.data.ClockOutWrapUpAndTomorrowPrepEngine.togglePrepCheck(null, "2026-12-27", "scrubs")
        val wrapDigest = com.geist.commandcenter.data.ClockOutWrapUpAndTomorrowPrepEngine.buildDigest(
            todayIso = "2026-12-26",
            clinics = clinics,
            shifts = listOf(satShift, sunShift),
            timeEntries = listOf(satPunch),
            settings = mapOf(com.geist.commandcenter.data.ClockOutWrapUpAndTomorrowPrepEngine.SETTINGS_KEY_PREP_PIPE to prepPipe),
        )
        assertEquals(8.0, wrapDigest.todayWorkedHours, 0.01)
        assertEquals(8.0 * 21.96, wrapDigest.todayEstHourlyUsd, 0.01)
        // Lancaster 68.0 mi RT - 6.9 mi = 61.1 mi * $0.76 = $46.436
        assertEquals((68.0 - 6.9) * 0.76, wrapDigest.todayEstMileageUsd, 0.02)
        assertTrue(wrapDigest.isNextShiftTomorrow)
        assertTrue(wrapDigest.nextClinicName.contains("Exeter"))
        assertTrue(wrapDigest.prepChecklist.first { it.key == "scrubs" }.checked)

        // 3 & 4. Off-Day Kia Destinations + Away-Game Field Directory round-trip
        val customField = com.geist.commandcenter.data.AwayGameFieldVenue(
            id = "f-1",
            venueName = "Gov. Mifflin Stadium",
            sportTag = "BICYFL Football",
            addressOrTown = "101 S Waverly St, Shillington, PA",
            fieldNumber = "Main Turf",
            parkingTip = "South lot off Waverly",
            chairCanopyRule = "Home/visitor bleachers",
            estOneWayMiles = 11.0,
        )
        val fieldsRaw = com.geist.commandcenter.data.AwayGameFieldDirectoryEngine.encodeVenues(listOf(customField))
        assertEquals("Gov. Mifflin Stadium", com.geist.commandcenter.data.AwayGameFieldDirectoryEngine.parseVenues(fieldsRaw).first().venueName)
        val mergedStops = com.geist.commandcenter.data.OffDayKiaDestinationsEngine.mergedDestinations(null, fieldsRaw)
        assertTrue(mergedStops.any { it.name.contains("Hawk Mountain Scout Reservation") })
        assertTrue(mergedStops.any { it.name.contains("Gov. Mifflin Stadium") })

        // 5. Scouting -> 18 Badges: YPT 2-Deep Post-Session Summary & Blue Card Sender
        val yptMsg = com.geist.commandcenter.data.PostSessionBlueCardSummaryEngine.buildYptBlueCardSummary(
            scoutFirstName = "Liam K.",
            troopLabel = "Troop 595",
            badgeName = "First Aid",
            isEagleRequired = true,
            sessionDateIso = "2026-12-26",
            sessionFormat = "In-Person",
            statusLabel = "Partial",
            completedReqs = "Req 1, 2, 5",
            remainingReqs = "Req 7 CPR demonstration",
            nextStepNote = "",
        )
        assertTrue(yptMsg.contains("YPT Two-Deep Notice"))
        assertTrue(yptMsg.contains("First Aid (Eagle-Required)"))
        assertTrue(yptMsg.contains("PARTIAL"))

        // 6. Family -> Mom & Danny: Mom Ride Tracker & Tell Danny Queue
        val momRaw = com.geist.commandcenter.data.MomRideAndTellDannyEngine.encodeMomRides(
            listOf(
                com.geist.commandcenter.data.MomAppointmentRide("m1", "2026-12-28", "9:30 AM", "Reading Lab", "West Reading", "Alyssa", 25, false)
            )
        )
        assertEquals("Alyssa", com.geist.commandcenter.data.MomRideAndTellDannyEngine.parseMomRides(momRaw).first().driverAssigned)
        val dannyRaw = com.geist.commandcenter.data.MomRideAndTellDannyEngine.encodeDannyQueue(
            listOf(
                com.geist.commandcenter.data.TellDannyTopic("d1", "2026-12-26", "Philly Sports", "Eagles playoff seeding", false)
            )
        )
        assertEquals("Eagles playoff seeding", com.geist.commandcenter.data.MomRideAndTellDannyEngine.parseDannyQueue(dannyRaw).first().topicText)

        // 7. Pixel Watch 4: Wrist Voice Auto-Router & Walk-to-Kia Distance/Bearing Ring
        val (groceryBucket, groceryClean) = com.geist.commandcenter.data.WristAutoRouterAndKiaBearingMath.classifyTranscript("Grocery buy milk and sourdough bread")
        assertEquals(com.geist.commandcenter.data.WristAutoRouteBucket.GROCERY, groceryBucket)
        assertEquals("milk and sourdough bread", groceryClean)
        val (dannyBucket, dannyClean) = com.geist.commandcenter.data.WristAutoRouterAndKiaBearingMath.classifyTranscript("Tell Danny Chase hit a double")
        assertEquals(com.geist.commandcenter.data.WristAutoRouteBucket.TELL_DANNY, dannyBucket)
        assertEquals("Chase hit a double", dannyClean)

        val walkVec = com.geist.commandcenter.data.WristAutoRouterAndKiaBearingMath.computeWalkToKia(
            currentLat = 40.2637,
            currentLon = -75.8041,
            parkedLat = 40.2647,
            parkedLon = -75.8041,
        )
        assertEquals("N", walkVec.cardinal8)
        assertTrue(walkVec.distanceYards in 115..130)
    }

    @Test
    fun version55Wave3AndKia2023ComplianceGreaseOilStateFarmWork() {
        val kia2023 = com.geist.commandcenter.data.VehicleEntity(
            id = "kia-2023",
            name = "My 2023 Kia Soul",
            owner = "Me",
            year = 2023,
            odometer = 31200,
            lastOilOdometer = 29500,
            oilIntervalMiles = 5000, // Next Grease & Oil due @ 34,500 mi
            lastTireOdometer = 28000,
            tireIntervalMiles = 7500,
            inspectionDue = "",
            notes = "",
        )

        // 0. 2023 Kia Soul automatic defaults: PA Insp 10/2027, PA Reg 10/9/2026-9/30/2027, State Farm Monthly (6-Mo 8/28/2026-2/28/2027), Grease/Oil due @ 34,500 + custom date
        val defaultPred = com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.predictForVehicle(
            vehicle = kia2023,
            config = null,
            shifts = emptyList(),
            today = LocalDate.of(2026, 12, 26),
        )
        assertEquals("2027-10", defaultPred.inspectionDueYm)
        assertEquals(10L, defaultPred.inspectionMonthsLeft)
        assertEquals("2026-10-09", defaultPred.regValidFromIso)
        assertEquals("2027-09-30", defaultPred.regExpiresIso)
        assertTrue(defaultPred.insuranceCarrierCycle.contains("State Farm"))
        assertEquals("2026-08-28", defaultPred.insuranceEffectiveIso)
        assertEquals("2027-02-28", defaultPred.insuranceSixMonthExpiresIso)
        assertEquals(64L, defaultPred.insuranceSixMonthDaysLeft)
        assertEquals(34500, defaultPred.nextGreaseOilDueOdometer)

        val customOilCfg = com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.defaultConfigForKia2023()
            .copy(nextGreaseOilDueDateIso = "2027-03-15")
        val encodedCfg = com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.encodeConfigs(mapOf("kia-2023" to customOilCfg))
        val decodedCfg = com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.parseConfigs(encodedCfg)["kia-2023"]!!
        assertEquals("2027-03-15", decodedCfg.nextGreaseOilDueDateIso)
        val customOilPred = com.geist.commandcenter.data.PaVehicleComplianceAndPaceEngine.predictForVehicle(
            vehicle = kia2023,
            config = decodedCfg,
            shifts = emptyList(),
            today = LocalDate.of(2026, 12, 26),
        )
        assertEquals("2027-03-15", customOilPred.oilProjectedDateIso)

        // 1. Pay-Rate History & Effective-Date Raise Ledger ($21.96 before raise, $23.00 on/after raise)
        val raises = listOf(
            com.geist.commandcenter.data.PayRateHistoryLedgerEngine.DEFAULT_BASELINE,
            com.geist.commandcenter.data.PayRateHistoryRecord("r2", "2026-07-01", 23.00, "Mid-Year Raise"),
        )
        val raisesRaw = com.geist.commandcenter.data.PayRateHistoryLedgerEngine.encodeRecords(raises)
        val parsedRaises = com.geist.commandcenter.data.PayRateHistoryLedgerEngine.parseRecords(raisesRaw)
        assertEquals(21.96, com.geist.commandcenter.data.PayRateHistoryLedgerEngine.resolveRateForDate("2026-06-30", parsedRaises), 0.001)
        assertEquals(23.00, com.geist.commandcenter.data.PayRateHistoryLedgerEngine.resolveRateForDate("2026-07-01", parsedRaises), 0.001)

        val entries = listOf(
            com.geist.commandcenter.data.TimeEntryEntity("e1", "2026-06-15", "exeter", "08:00", "16:00", 1000L, 1000L + 8 * 3600_000L, 0, 0L, ""),
            com.geist.commandcenter.data.TimeEntryEntity("e2", "2026-07-15", "exeter", "08:00", "16:00", 1000L, 1000L + 8 * 3600_000L, 0, 0L, ""),
        )
        val audit = com.geist.commandcenter.data.PayRateHistoryLedgerEngine.auditYearToDate(2026, entries, parsedRaises, "2026-12-26")
        assertEquals(16.0, audit.totalWorkedHoursYtd, 0.01)
        assertEquals((8.0 * 21.96) + (8.0 * 23.00), audit.exactHistoricalGrossUsdYtd, 0.02)

        // 2. Mileage Check Deposit Matcher
        val claims = listOf(
            com.geist.commandcenter.data.MileageClaimDepositRecord("c1", "Nov 2026", "2026-12-01", 100.0, 76.00, "Deposited", "2026-12-12", 76.00),
            com.geist.commandcenter.data.MileageClaimDepositRecord("c2", "Dec 2026", "2026-12-26", 50.0, 38.00, "Submitted"),
        )
        val recon = com.geist.commandcenter.data.MileageDepositMatcherEngine.reconcile(
            com.geist.commandcenter.data.MileageDepositMatcherEngine.parseRecords(
                com.geist.commandcenter.data.MileageDepositMatcherEngine.encodeRecords(claims)
            ),
            totalEligibleFromShiftsUsd = 140.00,
        )
        assertEquals(76.00, recon.totalDepositedUsd, 0.01)
        assertEquals(38.00, recon.totalSubmittedPendingUsd, 0.01)
        assertEquals(26.00, recon.unsubmittedBalanceUsd, 0.01)

        // 3. True Dual-Kia Cost-Per-Mile & $0.76 Margin Analyzer
        val cost = com.geist.commandcenter.data.DualKiaTrueCostAnalyzerEngine.analyzeVehicle(
            vehicle = kia2023,
            assumption = null,
            weeklyMilesPace = 310,
            fuelEntries = emptyList(),
            reimbRatePerMileUsd = 0.76,
        )
        assertTrue(cost.variableCostPerMileUsd in 0.12..0.25)
        assertTrue(cost.netVariableMarginPerReimbMileUsd > 0.50)

        // 4. Kids' Sports, Band & Scouting Dues / Fundraiser Tracker
        val duesRaw = com.geist.commandcenter.data.KidsDuesAndFundraiserEngine.encodeItems(
            listOf(
                com.geist.commandcenter.data.KidDuesFundraiserItem("kd1", "aubree", "Marching Band", "Spring Trip", "2027-01-15", 220.0, 60.0, 40.0)
            )
        )
        val parsedDues = com.geist.commandcenter.data.KidsDuesAndFundraiserEngine.parseItems(duesRaw)
        assertEquals(120.00, parsedDues.first().netRemainingUsd, 0.01)

        // 5. Scouting Volunteer Receipt & $0.14/mi Tax Vault
        val recRaw = com.geist.commandcenter.data.ScoutingVolunteerReceiptVaultEngine.encodeReceipts(
            listOf(
                com.geist.commandcenter.data.ScoutingVolunteerReceipt("sr1", "2026-12-10", "Merit Badge Supplies", "First Aid Gauze Kits", 24.50, "Troop workshop")
            )
        )
        val taxSummary = com.geist.commandcenter.data.ScoutingVolunteerReceiptVaultEngine.buildTaxVaultExportText(
            year = 2026,
            receipts = com.geist.commandcenter.data.ScoutingVolunteerReceiptVaultEngine.parseReceipts(recRaw),
            scoutingCharitableMiles = 100.0,
        )
        assertTrue(taxSummary.contains("$38.50")) // 100 * $0.14 ($14.00) + $24.50 = $38.50

        // 6. Biweekly Payday & State Farm / PA Renewal Radar
        val markers = com.geist.commandcenter.data.BiweeklyPaydayAndDuesRadarEngine.buildUpcomingMarkers(
            today = LocalDate.of(2026, 12, 26),
            anchorPaydayIso = "2026-12-18",
            horizonDays = 70L,
            kidsDues = parsedDues,
            kiaPredictions = listOf(defaultPred),
        )
        assertTrue(markers.any { it.kind == "PAYDAY" && it.dateIso == "2027-01-01" })
        assertTrue(markers.any { it.kind == "KIDS_DUES" })
        assertTrue(markers.any { it.kind == "STATE_FARM" && it.dateIso == "2027-02-28" })
    }

    @Test
    fun version56Wave4AllSixScoutingEnginesWork() {
        val baseProfile = com.geist.commandcenter.data.ScoutbookYouthProfile(
            scoutKey = "aubree",
            displayName = "Aubree",
            ranks = listOf(
                com.geist.commandcenter.data.YouthRankRecord("first-class", "AWARDED", earnedDateIso = "2025-05-10", awardedDateIso = "2025-06-01"),
                com.geist.commandcenter.data.YouthRankRecord("star", "AWARDED", earnedDateIso = "2025-11-12", awardedDateIso = "2025-12-05"),
                com.geist.commandcenter.data.YouthRankRecord("life", "EARNED", earnedDateIso = "2026-11-20", awardedDateIso = ""),
            ),
            meritBadges = (1..24).map { idx ->
                val isEagle = idx <= 12
                val name = when (idx) {
                    1 -> "Camping"
                    2 -> "Hiking"
                    3 -> "Environmental Science"
                    else -> "Badge $idx"
                }
                val id = name.lowercase().replace(" ", "-")
                com.geist.commandcenter.data.YouthMeritBadgeRecord(
                    id = "mb-$idx",
                    badgeId = id,
                    badgeName = name,
                    isEagleRequired = isEagle,
                    status = "COMPLETED",
                    completedDateIso = "2026-10-15",
                    awardedDateIso = if (idx <= 20) "2026-10-30" else "",
                )
            } + listOf(
                com.geist.commandcenter.data.YouthMeritBadgeRecord(
                    id = "mb-ip-1",
                    badgeId = "astronomy",
                    badgeName = "Astronomy",
                    isEagleRequired = false,
                    status = "IN_PROGRESS",
                ),
                com.geist.commandcenter.data.YouthMeritBadgeRecord(
                    id = "mb-ip-2",
                    badgeId = "geocaching",
                    badgeName = "Geocaching",
                    isEagleRequired = false,
                    status = "IN_PROGRESS",
                ),
            ),
            campingTrips = listOf(
                com.geist.commandcenter.data.YouthCampingTripRecord(
                    id = "c-summer",
                    tripName = "Hawk Mountain Summer Camp",
                    startDateIso = "2026-07-12",
                    tentNights = 6,
                    isLongTermSummerCamp = true,
                ),
                com.geist.commandcenter.data.YouthCampingTripRecord(
                    id = "c-short-recent",
                    tripName = "Weekend Troop Campouts",
                    startDateIso = "2026-09-18",
                    tentNights = 11,
                    isLongTermSummerCamp = false,
                ),
                com.geist.commandcenter.data.YouthCampingTripRecord(
                    id = "c-older",
                    tripName = "2024 Fall Camporees",
                    startDateIso = "2024-10-05",
                    tentNights = 10,
                    isLongTermSummerCamp = false,
                ),
            ),
            hikes = listOf(
                com.geist.commandcenter.data.YouthHikingRecord("h1", "Blue Mountain & Pinnacle", "PA", "2026-10-04", 104.5)
            ),
            serviceProjects = listOf(
                com.geist.commandcenter.data.YouthServiceRecord("s1", "French Creek Trail CITO", "DCNR", "2026-11-01", 26.0, isConservation = true)
            ),
            awards = listOf(
                com.geist.commandcenter.data.YouthSpecialAwardRecord("aw1", "Totin' Chip", "Outdoor", earnedDateIso = "2026-11-15", awardedDateIso = "")
            ),
        )

        // 1. Eagle Palm Simulator: 24 completed + 12 simulated = 36 badges -> 3 Palms -> 1 Silver Palm!
        val palmActual = com.geist.commandcenter.data.EaglePalmSimulatorEngine.simulate(baseProfile, whatIfExtraBadges = 0, today = LocalDate.of(2026, 12, 26))
        assertEquals(24, palmActual.actualCompletedBadges)
        assertEquals(0, palmActual.palmsEarnedCount)
        assertEquals(2, palmActual.badgesNeededForNextPalm) // 26 - 24 = 2
        val palmSim36 = com.geist.commandcenter.data.EaglePalmSimulatorEngine.simulate(baseProfile, whatIfExtraBadges = 12, today = LocalDate.of(2026, 12, 26))
        assertEquals(36, palmSim36.simulatedTotalBadges)
        assertEquals(3, palmSim36.palmsEarnedCount)
        assertEquals(1, palmSim36.silverPins)
        assertEquals(0, palmSim36.goldPins)
        assertEquals(0, palmSim36.bronzePins)
        assertTrue(palmSim36.pinWearingLabel.contains("1 Silver Palm"))

        // 2. Kittatinny Lodge #5 OA & National Outdoor Awards Tracker
        val oaNoa = com.geist.commandcenter.data.OaAndNationalOutdoorEligibilityEngine.evaluate(baseProfile, "2026-12-26")
        assertEquals("Kittatinny Lodge #5 · Hawk Mountain Council #528", oaNoa.lodgeLabel)
        assertTrue(oaNoa.isFirstClassOrHigher)
        assertTrue(oaNoa.hasLongTerm5NightCamp2Yr)
        assertEquals(5, oaNoa.longTermCountedNights2Yr)
        assertEquals(11, oaNoa.shortTermTentNights2Yr)
        assertEquals(16, oaNoa.totalQualifyingOaNights2Yr)
        assertTrue(oaNoa.isOaElectionEligible)
        assertEquals(3, oaNoa.noaSegments.count { it.isSegmentEarned }) // 27 camping nights, 104.5 hike mi, 26.0 conservation hrs!

        // 3. Multi-Scout Midway / Troop Workshop Mode round-trip & YPT summary
        var roster = com.geist.commandcenter.data.MultiScoutWorkshopRoster(
            id = "ws-1",
            workshopTitle = "Frontier Merit Badge Midway",
            badgeId = "first-aid",
            badgeName = "First Aid",
            dateIso = "2026-12-26",
            location = "Birdsboro Community Center",
            twoDeepAdultPartner = "SM Dan K.",
            reqColumnsPipe = "Req 1||Req 2||Req 5a",
            scouts = listOf(
                com.geist.commandcenter.data.WorkshopScoutEntry("s-a", "Liam T.", "Troop 595", "Req 1||Req 2"),
                com.geist.commandcenter.data.WorkshopScoutEntry("s-b", "Noah R.", "Troop 595", "Req 1||Req 2||Req 5a"),
            ),
        )
        roster = com.geist.commandcenter.data.MultiScoutWorkshopEngine.toggleScoutRequirement(roster, "s-a", "Req 5a")
        val encodedWs = com.geist.commandcenter.data.MultiScoutWorkshopEngine.encodeRosters(listOf(roster))
        val parsedWs = com.geist.commandcenter.data.MultiScoutWorkshopEngine.parseRosters(encodedWs).single()
        assertEquals(2, parsedWs.scouts.size)
        val yptSummary = com.geist.commandcenter.data.MultiScoutWorkshopEngine.buildAdvancementChairSummary(parsedWs)
        assertTrue(yptSummary.contains("COMPLETED BLUE CARDS (2)"))
        val batchCsv = com.geist.commandcenter.data.MultiScoutWorkshopEngine.buildScoutbookBatchCsv(parsedWs)
        assertTrue(batchCsv.contains("\"Liam T.\""))

        // 4. Per-Badge Counselor Teaching Notes & Berks County Examples (all 18 badges preloaded)
        assertEquals(18, com.geist.commandcenter.data.BadgeCounselorTeachingNotesEngine.BERKS_GUIDES_18.size)
        val truckGuide = com.geist.commandcenter.data.BadgeCounselorTeachingNotesEngine.guideForBadge("truck-transportation")
        assertTrue(truckGuide.berksLocalExample.contains("I-78"))
        val customNotesJson = com.geist.commandcenter.data.BadgeCounselorTeachingNotesEngine.encodeCustomNotes(
            mapOf("first-aid" to com.geist.commandcenter.data.CustomBadgeTeachingNote("first-aid", "Bring SAM splints", "Trauma kit", "French Creek"))
        )
        assertEquals("French Creek", com.geist.commandcenter.data.BadgeCounselorTeachingNotesEngine.parseCustomNotes(customNotesJson)["first-aid"]?.favoriteLocalSpot)

        // 5. Frontier Assigned Units Key-3 Directory & Charter Renewal Checklist
        var unit = com.geist.commandcenter.data.FrontierUnitKey3Record(
            id = "u-1",
            unitName = "Troop 595",
            charteredOrg = "Birdsboro Civic Assoc",
            charterRenewalYm = "2027-01",
            unitLeaderName = "Sam M.",
            unitLeaderEmail = "sm@example.org",
            committeeChairName = "Pat C.",
            committeeChairEmail = "cc@example.org",
            corName = "Jordan R.",
            corEmail = "cor@example.org",
        )
        unit = com.geist.commandcenter.data.FrontierKey3AndRecharterEngine.toggleChecklistStep(unit, "ypt_current")
        val parsedUnit = com.geist.commandcenter.data.FrontierKey3AndRecharterEngine.parseUnits(
            com.geist.commandcenter.data.FrontierKey3AndRecharterEngine.encodeUnits(listOf(unit))
        ).single()
        val unitAudit = com.geist.commandcenter.data.FrontierKey3AndRecharterEngine.auditUnit(parsedUnit, "2026-12-26")
        assertEquals("DUE_SOON", unitAudit.statusBadge)
        assertEquals(1, unitAudit.completedCount)
        assertTrue(unitAudit.key3GroupEmailsCsv.contains("sm@example.org,cc@example.org,cor@example.org"))

        // 6. Seasonal Court of Honor Recognition Summary & 1-Tap Mark Awarded
        val cohBefore = com.geist.commandcenter.data.CourtOfHonorRecognitionEngine.buildReport(listOf(baseProfile))
        // Life rank + 4 un-awarded MBs (21..24) + 1 Totin' Chip = 6 pending items!
        assertEquals(6, cohBefore.pendingToPresent.size)
        assertEquals(1, cohBefore.rankPatchCount)
        assertEquals(4, cohBefore.greenBorderElectiveMbCount)
        assertEquals(1, cohBefore.specialAwardCount)
        val awardedProfile = com.geist.commandcenter.data.CourtOfHonorRecognitionEngine.markAllPendingAsAwarded(baseProfile, "2026-12-26")
        val cohAfter = com.geist.commandcenter.data.CourtOfHonorRecognitionEngine.buildReport(listOf(awardedProfile))
        assertEquals(0, cohAfter.pendingToPresent.size)
    }

    @Test
    fun v562EditableOverallTotalsAndOaPropagation() {
        var profile = com.geist.commandcenter.data.ScoutbookYouthProfile(
            scoutKey = "chase",
            displayName = "Chase",
            ranks = listOf(
                com.geist.commandcenter.data.YouthRankRecord("first-class", "EARNED", earnedDateIso = "2026-06-01"),
            ),
            campingTrips = listOf(
                com.geist.commandcenter.data.YouthCampingTripRecord(
                    id = "c-1",
                    tripName = "Hawk Mountain Weekend",
                    location = "Hawk Mountain",
                    startDateIso = "2026-10-10",
                    tentNights = 2,
                    cabinNights = 0,
                    isLongTermSummerCamp = false,
                )
            ),
        )
        assertEquals(2, com.geist.commandcenter.data.ScoutbookPlusYouthEngine.calculateAudit(profile).totalTentNights)

        // Add +8 weekend tent nights, set Summer Camp tent nights to 6, and set exact hiking miles to 52.5
        profile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.adjustOverallMetricDelta(profile, "tent_nights", 8.0)
        profile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.setExactOverallMetric(profile, "summer_camp_nights", 6.0)
        profile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.setExactOverallMetric(profile, "hiking_miles", 52.5)
        // Subtract 1 weekend tent night -> 2 + 8 - 1 = 9 short-term + 6 summer camp = 15 total tent nights!
        profile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.adjustOverallMetricDelta(profile, "tent_nights", -1.0)
        profile = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.setExactOverallMetric(profile, "conservation_hours", 26.0)

        // Verify JSON round-trip preserves all manual adjustments
        val encoded = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.encodeProfileJson(profile)
        val roundTripped = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.parseProfileJson(encoded, "chase")
        val audit = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.calculateAudit(roundTripped)

        assertEquals(9, audit.shortTermTentNights)
        assertEquals(6, audit.summerCampTentNights)
        assertEquals(15, audit.totalTentNights)
        assertEquals(15, audit.totalCampingNights)
        assertEquals(52.5, audit.totalHikingMiles, 0.01)
        assertEquals(26.0, audit.totalConservationHours, 0.01)

        // Verify Kittatinny Lodge #5 OA eligibility immediately reflects the 6 summer camp (5 counted) + 9 short-term = 14 -> +1 = 15/15 eligible!
        val withOneMore = com.geist.commandcenter.data.ScoutbookPlusYouthEngine.adjustOverallMetricDelta(roundTripped, "tent_nights", 1.0)
        val oaReport = com.geist.commandcenter.data.OaAndNationalOutdoorEligibilityEngine.evaluate(
            profile = withOneMore,
            todayIso = "2026-12-26",
        )
        assertTrue(oaReport.hasLongTerm5NightCamp2Yr)
        assertEquals(15, oaReport.totalQualifyingOaNights2Yr)
        assertTrue(oaReport.isOaElectionEligible)
        assertTrue(oaReport.lodgeLabel.contains("Kittatinny Lodge #5"))
    }

    @Test
    fun version57Wave5AllSixFlagshipEnginesWork() {
        // 1. Clinic Arrival, Scrubs & Access Vault round-trip + preset lookup
        val updatedVaultJson = com.geist.commandcenter.data.ClinicArrivalAndScrubsVaultEngine.upsertEntry(
            rawJson = null,
            updated = com.geist.commandcenter.data.ClinicArrivalVaultEntry(
                clinicId = "lancaster",
                scrubRule = "Navy Derm Scrubs + Jacket",
                doorEntryNote = "Side keypad #2",
                parkingNote = "North staff row",
            ),
        )
        val parsedVault = com.geist.commandcenter.data.ClinicArrivalAndScrubsVaultEngine.parseVault(updatedVaultJson)
        assertEquals("Side keypad #2", parsedVault["lancaster"]?.doorEntryNote)
        assertTrue(parsedVault["exeter"]!!.parkingNote.contains("home cluster"))

        // 2. Zero-PHI Procedure & Specimen Tally +/- & exact override + annual rollup
        var tallies = com.geist.commandcenter.data.ClinicProcedureTallyEngine.adjustCategory(
            records = emptyList(),
            dateIso = "2026-12-27",
            clinicId = "lancaster",
            category = "biopsies",
            delta = 7,
        )
        tallies = com.geist.commandcenter.data.ClinicProcedureTallyEngine.adjustCategory(
            records = tallies,
            dateIso = "2026-12-27",
            clinicId = "lancaster",
            category = "cryo",
            delta = 11,
        )
        tallies = com.geist.commandcenter.data.ClinicProcedureTallyEngine.adjustCategory(
            records = tallies,
            dateIso = "2026-12-27",
            clinicId = "lancaster",
            category = "jars",
            delta = 0,
            exactOverride = 7,
        )
        val roundTrippedTallies = com.geist.commandcenter.data.ClinicProcedureTallyEngine.parseRecords(
            com.geist.commandcenter.data.ClinicProcedureTallyEngine.encodeRecords(tallies)
        )
        val rollup = com.geist.commandcenter.data.ClinicProcedureTallyEngine.summarize(roundTrippedTallies, "2026-12-27")
        assertEquals(18, rollup.todayAssists)
        assertEquals(7, rollup.todayJarsVerified)
        assertEquals(1, rollup.distinctClinicsSupportedYtd)

        // 3. Dual-Kia Seasonal & Wear-Part Lifecycle (PA 2/32" fail vs healthy + battery age)
        var kiaState = com.geist.commandcenter.data.DualKiaSeasonalLifecycleEngine.defaultState("kia-2023", 42_000)
            .copy(treadDepth32nds = 2, batteryInstalledYm = "2022-10")
        kiaState = com.geist.commandcenter.data.DualKiaSeasonalLifecycleEngine.toggleChecklistItem(kiaState, "scraper_brush")
        val kiaRoundTripped = com.geist.commandcenter.data.DualKiaSeasonalLifecycleEngine.parseState(
            com.geist.commandcenter.data.DualKiaSeasonalLifecycleEngine.encodeState(kiaState),
            "kia-2023",
            42_000,
        )
        val kiaReport = com.geist.commandcenter.data.DualKiaSeasonalLifecycleEngine.audit(kiaRoundTripped, 42_000, "2026-12-27")
        assertEquals("PA_FAIL_RISK", kiaReport.treadStatusBadge)
        assertEquals("REPLACE_SOON", kiaReport.batteryStatusBadge)
        assertEquals(3, kiaReport.winterDoneCount)

        // 4. Campout Duty Roster & Patrol Grub Planner per-Scout fee & grocery toggle
        var grubPlan = com.geist.commandcenter.data.CampoutDutyAndGrubPlannerEngine.parsePlans(null).first()
            .copy(headcount = 10, totalGrubBudgetUsd = 145.0)
        assertEquals(14.50, grubPlan.perScoutFeeUsd, 0.01)
        grubPlan = com.geist.commandcenter.data.CampoutDutyAndGrubPlannerEngine.addGroceryItem(grubPlan, "Dutch oven liners")
        grubPlan = com.geist.commandcenter.data.CampoutDutyAndGrubPlannerEngine.toggleGroceryBought(grubPlan, "Dutch oven liners")
        val parsedGrub = com.geist.commandcenter.data.CampoutDutyAndGrubPlannerEngine.parsePlans(
            com.geist.commandcenter.data.CampoutDutyAndGrubPlannerEngine.encodePlans(listOf(grubPlan))
        ).single()
        assertTrue("Dutch oven liners" in parsedGrub.packedSet())

        // 5. Aubree & Chase Youth Gear Bag & Uniform Readiness
        val defaultLockers = com.geist.commandcenter.data.YouthGearAndUniformReadinessEngine.parseLockers(null)
        assertEquals(4, defaultLockers.size)
        val packedBand = com.geist.commandcenter.data.YouthGearAndUniformReadinessEngine.packAllOrReset(
            defaultLockers.first { it.id == "aubree-band" },
            packAll = true,
        )
        assertTrue(packedBand.isReadyToRoll)

        // 6. Household Recurring Bills & Auto-Pay Digest
        var bills = com.geist.commandcenter.data.HouseholdBillsAndAutopayEngine.parseBills(null)
        bills = com.geist.commandcenter.data.HouseholdBillsAndAutopayEngine.togglePaidForMonth(bills, "bill-state-farm", "2026-12")
        bills = com.geist.commandcenter.data.HouseholdBillsAndAutopayEngine.adjustBillAmount(bills, "bill-activities", 10.0)
        val parsedBills = com.geist.commandcenter.data.HouseholdBillsAndAutopayEngine.parseBills(
            com.geist.commandcenter.data.HouseholdBillsAndAutopayEngine.encodeBills(bills)
        )
        val digest = com.geist.commandcenter.data.HouseholdBillsAndAutopayEngine.evaluateDigest(parsedBills, "2026-12-27")
        assertEquals(580.0, digest.totalMonthlyUsd, 0.01)
        assertEquals(185.0, digest.paidThisMonthUsd, 0.01)
        assertEquals(395.0, digest.remainingThisMonthUsd, 0.01)
    }

    @Test
    fun version571EditableMeritBadgeCompletionDatesCounselorAndYouthWork() {
        // 1. Counselor completion date with a Scout: set, edit, stamp reqs, & export IA 2.0 CSV + QR
        var completedJson = com.geist.commandcenter.data.CounselorScoutCompletionTracker.setCompletedDate(
            rawJson = null,
            scoutProgressId = "sp-101",
            completedDateIso = "2026-11-10",
        )
        // Edit completion date to an updated past Tuesday counseling session
        completedJson = com.geist.commandcenter.data.CounselorScoutCompletionTracker.setCompletedDate(
            rawJson = completedJson,
            scoutProgressId = "sp-101",
            completedDateIso = "2026-11-17",
        )
        val parsedDates = com.geist.commandcenter.data.CounselorScoutCompletionTracker.parseCompletedDates(completedJson)
        assertEquals("2026-11-17", parsedDates["sp-101"])

        var reqSignoffs = com.geist.commandcenter.data.MeritBadgeRequirementCatalog.stampAllReqsWithDate(
            rawJson = null,
            scoutProgressId = "sp-101",
            badgeId = "first-aid",
            dateIso = "2026-11-17",
        )
        reqSignoffs = com.geist.commandcenter.data.MeritBadgeRequirementCatalog.setReqSignoffDate(
            rawJson = reqSignoffs,
            scoutProgressId = "sp-101",
            reqCode = "4",
            dateIso = "2026-11-03",
        )
        val parsedReqs = com.geist.commandcenter.data.MeritBadgeRequirementCatalog.parseAllSignoffs(reqSignoffs)
        assertEquals("2026-11-03", parsedReqs["sp-101"]?.get("4"))
        assertEquals("2026-11-17", parsedReqs["sp-101"]?.get("8"))

        val badge = com.geist.commandcenter.data.MeritBadgeEntity(
            id = "first-aid",
            name = "First Aid",
            isEagle = true,
            category = "Eagle",
            prerequisitesPipe = "",
            notes = "",
        )
        val progress = com.geist.commandcenter.data.ScoutProgressEntity(
            id = "sp-101",
            badgeId = "first-aid",
            scoutName = "Liam K.",
            troop = "Troop 595",
            status = "Completed",
            prereqsDonePipe = "",
            notes = "Signed Blue Card",
            updatedAt = 1L,
        )
        val csv = com.geist.commandcenter.data.ScoutbookIa2Exporter.buildScoutbookPlusCsv(
            badges = listOf(badge),
            progressList = listOf(progress),
            reqSignoffsJson = reqSignoffs,
            reportDateIso = "2026-12-27",
            completedDatesJson = completedJson,
        )
        assertTrue(csv.contains("Liam K.,Troop 595,Merit Badge,First Aid,Yes,ALL,Counselor Approved / Complete,2026-11-17"))

        val qr = com.geist.commandcenter.data.ScoutbookIa2Exporter.buildBlueCardQrPayload(
            badge = badge,
            progress = progress,
            datedReqMap = parsedReqs["sp-101"].orEmpty(),
            completedDateIso = "2026-11-17",
        )
        assertTrue(qr.endsWith("|2026-11-17"))

        // 2. Aubree & Chase editable Merit Badge completion dates (two-way Eagle Readiness <-> Scoutbook Plus)
        var settings = mutableMapOf<String, String>()
        settings.putAll(
            com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.saveMedallionBadgeCompletionTwoWay(
                scoutKey = "aubree",
                slotId = "eprep-lifesaving",
                badgeId = "lifesaving",
                completedDateIso = "2025-07-18",
                settings = settings,
                awardedDateIso = "2025-09-25",
                counselorName = "HMSR Aquatics Director",
                status = "AWARDED",
            )
        )
        // Edit Aubree's completion date later
        settings.putAll(
            com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.saveMedallionBadgeCompletionTwoWay(
                scoutKey = "aubree",
                slotId = "eprep-lifesaving",
                badgeId = "lifesaving",
                completedDateIso = "2025-07-19",
                settings = settings,
                awardedDateIso = "2025-09-25",
                counselorName = "HMSR Aquatics Director",
                status = "AWARDED",
            )
        )
        val aubreeLive = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("aubree", settings)
        val eprepSlot = aubreeLive.slots.first { it.slotId == "eprep-lifesaving" }
        assertTrue(eprepSlot.isEarned)
        assertEquals("2025-07-19", eprepSlot.earnedDateIso)
        assertEquals("2025-09-25", eprepSlot.awardedDateIso)

        // Chase elective badge completion date edit
        settings.putAll(
            com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.saveMedallionBadgeCompletionTwoWay(
                scoutKey = "chase",
                slotId = "elec-2",
                badgeId = "athletics",
                completedDateIso = "2026-08-14",
                settings = settings,
                status = "COMPLETED",
            )
        )
        val chaseLive = com.geist.commandcenter.data.ScoutbookEagleReadinessBridge.deriveLiveEagleReadiness("chase", settings)
        val chaseSlot = chaseLive.slots.first { it.slotId == "elec-2" }
        assertTrue(chaseSlot.isEarned)
        assertEquals("2026-08-14", chaseSlot.earnedDateIso)
    }

    @Test
    fun version58Wave6AllSixFlagshipEnginesWork() {
        // 1. CCMA Credential, BLS/CPR, Clearances & CEU Vault
        var vault = com.geist.commandcenter.data.CcmaCredentialAndCeuVaultEngine.parseState(null)
        vault = com.geist.commandcenter.data.CcmaCredentialAndCeuVaultEngine.adjustCeuCredits(vault, 1.5)
        assertEquals(5.5, vault.ceuEarned, 0.01)
        val roundTrippedVault = com.geist.commandcenter.data.CcmaCredentialAndCeuVaultEngine.parseState(
            com.geist.commandcenter.data.CcmaCredentialAndCeuVaultEngine.encodeState(vault)
        )
        val credAudit = com.geist.commandcenter.data.CcmaCredentialAndCeuVaultEngine.auditCredentials(roundTrippedVault, "2026-12-29")
        assertEquals(4, credAudit.size)
        assertEquals("RENEW_90D", credAudit.first { it.item.id == "osha-hipaa" }.statusBadge)
        assertEquals("ACTIVE", credAudit.first { it.item.id == "pa-clearances" }.statusBadge)

        // 2. Zero-PHI Exam Room Par & Pathology Courier Closeout
        var roomPar = com.geist.commandcenter.data.DermRoomConsumablesAndSpecimenParEngine.forClinic(emptyMap(), "lancaster")
        roomPar = com.geist.commandcenter.data.DermRoomConsumablesAndSpecimenParEngine.markAllMorningParOrReset(roomPar, checkAll = true)
        roomPar = com.geist.commandcenter.data.DermRoomConsumablesAndSpecimenParEngine.adjustSpecimenBags(roomPar, 3)
        roomPar = roomPar.copy(jarsMatchRequisitions = true, courierLockboxLatched = true, instrumentsDispatched = true)
        val parsedPar = com.geist.commandcenter.data.DermRoomConsumablesAndSpecimenParEngine.parseAll(
            com.geist.commandcenter.data.DermRoomConsumablesAndSpecimenParEngine.encodeAll(mapOf("lancaster" to roomPar))
        )["lancaster"]!!
        assertEquals(8, parsedPar.checkedSet().size)
        assertEquals(3, parsedPar.specimenBagCount)
        assertTrue(com.geist.commandcenter.data.DermRoomConsumablesAndSpecimenParEngine.isCourierCloseoutComplete(parsedPar))

        // 3. Adult Scouter Training, YPT & Wood Badge Eagle Patrol Ticket Vault
        var scouter = com.geist.commandcenter.data.AdultScouterTrainingAndKnotVaultEngine.parseState(null)
        scouter = scouter.copy(
            woodBadgeTicketDonePipe = com.geist.commandcenter.data.AdultScouterTrainingAndKnotVaultEngine.togglePipeItem(
                scouter.woodBadgeTicketDonePipe,
                "ticket-3",
            ),
            commissionerTenureMonths = 24,
        )
        val parsedScouter = com.geist.commandcenter.data.AdultScouterTrainingAndKnotVaultEngine.parseState(
            com.geist.commandcenter.data.AdultScouterTrainingAndKnotVaultEngine.encodeState(scouter)
        )
        val scouterAudit = com.geist.commandcenter.data.AdultScouterTrainingAndKnotVaultEngine.evaluateAudit(parsedScouter, "2026-12-29")
        assertEquals("CURRENT", scouterAudit.yptStatusBadge)
        assertEquals(3, scouterAudit.ticketDoneCount)
        assertEquals(67, scouterAudit.commissionerKeyProgressPct)
        assertTrue(scouterAudit.arrowheadReady)

        // 4. Birdsboro (19508) & Mom's (Donna) Seasonal Home Maintenance Vault
        var maint = com.geist.commandcenter.data.HomeAndDonnaMaintenanceVaultEngine.parseTasks(null)
        maint = com.geist.commandcenter.data.HomeAndDonnaMaintenanceVaultEngine.markDone(maint, "d-hvac", "2026-12-29")
        val parsedMaint = com.geist.commandcenter.data.HomeAndDonnaMaintenanceVaultEngine.parseTasks(
            com.geist.commandcenter.data.HomeAndDonnaMaintenanceVaultEngine.encodeTasks(maint)
        )
        val donnaAudit = com.geist.commandcenter.data.HomeAndDonnaMaintenanceVaultEngine.auditProperty(parsedMaint, "donna-mom", "2026-12-29")
        assertEquals(3, donnaAudit.size)
        assertEquals("2027-03-29", donnaAudit.first { it.task.id == "d-hvac" }.nextDueIso)

        // 5. Aubree & Chase Season Stats & Danny Update Message
        var tracks = com.geist.commandcenter.data.YouthSeasonHighlightAndStatsEngine.parseTracks(null)
        tracks = com.geist.commandcenter.data.YouthSeasonHighlightAndStatsEngine.adjustTrackMetric(tracks, "aubree-softball", 2, 3)
        tracks = com.geist.commandcenter.data.YouthSeasonHighlightAndStatsEngine.adjustTrackMetric(tracks, "chase-football", 4, 2)
        val parsedTracks = com.geist.commandcenter.data.YouthSeasonHighlightAndStatsEngine.parseTracks(
            com.geist.commandcenter.data.YouthSeasonHighlightAndStatsEngine.encodeTracks(tracks)
        )
        assertEquals(3, parsedTracks.first { it.id == "aubree-softball" }.metric2Value)
        assertEquals(2, parsedTracks.first { it.id == "chase-football" }.metric4Value)
        assertTrue(
            com.geist.commandcenter.data.YouthSeasonHighlightAndStatsEngine
                .buildDannyUpdateMessage(parsedTracks.first { it.id == "aubree-softball" })
                .contains("Hits: 3")
        )

        // 6. Berks & 51-Clinic Corridor Pit-Stop Directory
        var stops = com.geist.commandcenter.data.BerksCorridorFuelAndPitStopEngine.parseStops(null)
        assertEquals(5, stops.size)
        stops = com.geist.commandcenter.data.BerksCorridorFuelAndPitStopEngine.addStop(
            stops,
            "US-422",
            "Wawa · King of Prussia",
            "US-422 & US-202",
            "24/7 coffee & gas",
        )
        val parsedStops = com.geist.commandcenter.data.BerksCorridorFuelAndPitStopEngine.parseStops(
            com.geist.commandcenter.data.BerksCorridorFuelAndPitStopEngine.encodeStops(stops)
        )
        assertEquals(6, parsedStops.size)
    }

    @Test
    fun version59Wave7NextDayOfficeBedtimeAndAllSevenFlagshipEnginesWork() {
        val clinics = listOf(
            com.geist.commandcenter.data.ClinicEntity(
                id = "exeter",
                name = "Exeter",
                oneWayMiles = 6.2,
                estDriveMinutes = 12,
                routeNote = "US-422 W",
            ),
            com.geist.commandcenter.data.ClinicEntity(
                id = "lewisburg",
                name = "Lewisburg",
                oneWayMiles = 94.0,
                estDriveMinutes = 112,
                routeNote = "I-180 / US-15 N",
            ),
        )
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-lewisburg",
                dateIso = "2026-12-30",
                clinicId = "lewisburg",
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 188.0,
                leaveBy = "05:53",
                mileageApplied = false,
                notes = "",
            )
        )

        // 1. Tomorrow's Office Sleep & Bedtime Planner (Lewisburg scheduled tomorrow vs Exeter What-If vs Off-Day)
        val prefs = com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine.parsePrefs(null, "2026-12-29")
            .copy(scrubsReady = true, lunchPacked = true)
        val roundPrefs = com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine.parsePrefs(
            com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine.encodePrefs(prefs),
            "2026-12-29",
        )
        val lewisburgPlan = com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = "2026-12-29",
            clinics = clinics,
            shifts = shifts,
            prefs = roundPrefs,
        )
        assertEquals("SCHEDULED_SHIFT", lewisburgPlan.modeTag)
        assertEquals("Lewisburg", lewisburgPlan.officeName)
        assertEquals("05:53", lewisburgPlan.leaveBy24)
        assertEquals("05:08", lewisburgPlan.wakeAlarm24) // 45m morning prep before 05:53
        assertEquals("21:23", lewisburgPlan.bedtime24)   // 7.5h (450m) + 15m fall-asleep before 05:08
        assertEquals("20:53", lewisburgPlan.windDown24)  // 30m wind-down before 21:23
        assertEquals(2, lewisburgPlan.prepChecklistDoneCount)
        assertTrue(lewisburgPlan.isEarlyMorningCommute)

        val exeterPreview = com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = "2026-12-29",
            clinics = clinics,
            shifts = shifts,
            prefs = roundPrefs,
            previewClinicIdOverride = "exeter",
            previewStart24Override = "08:00",
        )
        assertEquals("WHAT_IF_OFFICE", exeterPreview.modeTag)
        assertEquals("07:33", exeterPreview.leaveBy24)   // 08:00 - (12m drive + 15m buffer)
        assertEquals("06:48", exeterPreview.wakeAlarm24) // 07:33 - 45m prep
        assertEquals("23:03", exeterPreview.bedtime24)   // 06:48 - 465m

        val offDayPlan = com.geist.commandcenter.data.NextDayOfficeBedtimePlannerEngine.computePlanForTomorrow(
            todayIso = "2026-12-30", // tomorrow 2026-12-31 has no scheduled shift
            clinics = clinics,
            shifts = shifts,
            prefs = roundPrefs,
        )
        assertEquals("OFF_DAY", offDayPlan.modeTag)
        assertEquals("07:00", offDayPlan.wakeAlarm24)
        assertEquals("23:15", offDayPlan.bedtime24)

        // 2. Kittatinny Lodge #5 (OA) & Scouting Service Hours Vault
        var oaState = com.geist.commandcenter.data.KittatinnyOaAndServiceHoursEngine.parseState(null)
        oaState = com.geist.commandcenter.data.KittatinnyOaAndServiceHoursEngine.adjustServiceHours(
            state = oaState,
            memberId = "aubree",
            generalDelta = 2.0,
            conservationDelta = 1.5,
        )
        oaState = com.geist.commandcenter.data.KittatinnyOaAndServiceHoursEngine.toggleLodgeEvent(oaState, "kit5-spring")
        val parsedOa = com.geist.commandcenter.data.KittatinnyOaAndServiceHoursEngine.parseState(
            com.geist.commandcenter.data.KittatinnyOaAndServiceHoursEngine.encodeState(oaState)
        )
        val aubOa = parsedOa.members.first { it.memberId == "aubree" }
        assertEquals(11.0, aubOa.generalServiceHours, 0.01)
        assertEquals(5.5, aubOa.conservationHours, 0.01)
        assertEquals(16.5, aubOa.totalServiceHours, 0.01)
        assertTrue(parsedOa.lodgeEvents.first { it.id == "kit5-spring" }.registeredOrAttended)

        // 3. Eagle Scout Service Project & Workbook Planner
        var eagleProjects = com.geist.commandcenter.data.EagleServiceProjectPlannerEngine.parseProjects(null)
        eagleProjects = eagleProjects.map {
            if (it.youthId == "aubree") {
                it.copy(
                    proposalDrafted = true,
                    unitLeaderAndCommitteeSigned = true,
                    beneficiarySigned = true,
                    frontierDistrictApproved = true,
                    candidateHours = 14.0,
                    volunteerHours = 42.5,
                )
            } else it
        }
        val parsedProjects = com.geist.commandcenter.data.EagleServiceProjectPlannerEngine.parseProjects(
            com.geist.commandcenter.data.EagleServiceProjectPlannerEngine.encodeProjects(eagleProjects)
        )
        val aubProj = parsedProjects.first { it.youthId == "aubree" }
        assertEquals(4, aubProj.completedMilestonesCount)
        assertEquals(56.5, aubProj.totalProjectHours, 0.01)

        // 4. Per-Clinic 30-Min Lunch Breakroom & Fast Pickup Directory
        val defLancLunch = com.geist.commandcenter.data.TravelClinicLunchAndBreakSpotEngine.defaultProfileForClinic("lancaster", "Lancaster")
        val savedLunchMap = com.geist.commandcenter.data.TravelClinicLunchAndBreakSpotEngine.parseMap(
            com.geist.commandcenter.data.TravelClinicLunchAndBreakSpotEngine.encodeMap(
                mapOf("lancaster" to defLancLunch.copy(pickupMinutesRoundTrip = 5))
            )
        )
        assertEquals(5, savedLunchMap["lancaster"]!!.pickupMinutesRoundTrip)

        // 5. Dual-Kia Roadside Kit, Cold PSI & Wiper Specs
        var kiaKits = com.geist.commandcenter.data.DualKiaRoadsideAndTireKitEngine.parseProfiles(null)
        kiaKits = com.geist.commandcenter.data.DualKiaRoadsideAndTireKitEngine.stampPsiCheckedToday(kiaKits, "kia-2023", "2026-12-29")
        kiaKits = com.geist.commandcenter.data.DualKiaRoadsideAndTireKitEngine.toggleGearItem(kiaKits, "kia-2023", "blanket")
        val parsedKits = com.geist.commandcenter.data.DualKiaRoadsideAndTireKitEngine.parseProfiles(
            com.geist.commandcenter.data.DualKiaRoadsideAndTireKitEngine.encodeProfiles(kiaKits)
        )
        val chadKiaKit = parsedKits.first { it.vehicleId == "kia-2023" }
        assertEquals("2026-12-29", chadKiaKit.lastPsiCheckIso)
        assertTrue("blanket" in chadKiaKit.checkedGearIds)

        // 6. Family Sports/Camp Physicals & Mom (Donna) Appointment Prep
        var healthPrep = com.geist.commandcenter.data.FamilyPhysicalsAndHealthPrepEngine.parseItems(null)
        val healthAuditBefore = com.geist.commandcenter.data.FamilyPhysicalsAndHealthPrepEngine.auditItems(healthPrep, "2026-12-29")
        assertEquals("DUE_60D", healthAuditBefore.first { it.item.id == "donna-appt-prep" }.statusBadge)
        healthPrep = com.geist.commandcenter.data.FamilyPhysicalsAndHealthPrepEngine.markCompletedOnDate(healthPrep, "donna-appt-prep", "2026-12-29", 6L)
        val parsedHealth = com.geist.commandcenter.data.FamilyPhysicalsAndHealthPrepEngine.parseItems(
            com.geist.commandcenter.data.FamilyPhysicalsAndHealthPrepEngine.encodeItems(healthPrep)
        )
        assertEquals("2027-06-29", parsedHealth.first { it.id == "donna-appt-prep" }.nextDueIso)

        // 7. Downtime Dynasty Trophy Case & Philly Watchlist
        var dtState = com.geist.commandcenter.data.DowntimeTrophyAndWatchlistEngine.parseState(null)
        dtState = com.geist.commandcenter.data.DowntimeTrophyAndWatchlistEngine.addTrophy(
            dtState,
            "CFB 26",
            "Year 2",
            "National Championship",
            "15-0",
            "Heisman QB",
        )
        val parsedDt = com.geist.commandcenter.data.DowntimeTrophyAndWatchlistEngine.parseState(
            com.geist.commandcenter.data.DowntimeTrophyAndWatchlistEngine.encodeState(dtState)
        )
        assertEquals(3, parsedDt.trophies.size)
        assertEquals("National Championship", parsedDt.trophies.first().trophyOrBowlTitle)
    }

    @Test
    fun version60Wave8AllSixMilestoneEnginesWork() {
        // 1. Shift Swaps, Float Coverage ($21.96/hr + $0.76/mi after 6.9 mi; $0 local) & Lead Contacts
        var swapState = com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine.parseState(null)
        swapState = com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine.addSwapEntry(
            state = swapState,
            dateIso = "2027-01-05",
            clinicId = "lancaster",
            clinicName = "Lancaster",
            coworkerName = "Sarah MA",
            coverageKind = "EXTRA_FLOAT",
            shiftHours = 8.0,
            isOvertime = false,
        )
        swapState = com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine.addSwapEntry(
            state = swapState,
            dateIso = "2027-01-07",
            clinicId = "exeter",
            clinicName = "Exeter",
            coworkerName = "Mike MA",
            coverageKind = "SWAP_COVERED",
            shiftHours = 8.0,
            isOvertime = false,
        )
        val parsedSwap = com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine.parseState(
            com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine.encodeState(swapState)
        )
        assertEquals(2, parsedSwap.swaps.size)
        val lancFloat = parsedSwap.swaps.first { it.clinicId == "lancaster" }
        val lancEst = com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine.estimateFloatValue(lancFloat, clinicOneWayMiles = 35.0)
        // Wage: 8.0 * $21.96 = $175.68; Reimb: (70.0 - 6.9) * $0.76 = 63.1 * 0.76 = $47.96 -> Total $223.64
        assertEquals(175.68, lancEst.wageUsd, 0.01)
        assertEquals(47.96, lancEst.mileageReimbUsd, 0.01)
        assertEquals(223.64, lancEst.totalGrossValueUsd, 0.01)
        val exeterSwap = parsedSwap.swaps.first { it.clinicId == "exeter" }
        val exeterEst = com.geist.commandcenter.data.ShiftSwapAndFloatCoverageEngine.estimateFloatValue(exeterSwap, clinicOneWayMiles = 6.2)
        assertEquals(0.0, exeterEst.mileageReimbUsd, 0.01) // Non-reimbursable local clinic

        // 2. Zero-PHI Mohs & Surgical Stage & Autoclave Par Tracker
        var surg = com.geist.commandcenter.data.ZeroPhiMohsAndSurgicalStageEngine.parseState(null, "2026-12-30")
        surg = com.geist.commandcenter.data.ZeroPhiMohsAndSurgicalStageEngine.adjustCounter(surg, "stage1", 4)
        surg = com.geist.commandcenter.data.ZeroPhiMohsAndSurgicalStageEngine.adjustCounter(surg, "stage2", 2)
        surg = com.geist.commandcenter.data.ZeroPhiMohsAndSurgicalStageEngine.adjustCounter(surg, "closures", 3)
        val parsedSurg = com.geist.commandcenter.data.ZeroPhiMohsAndSurgicalStageEngine.parseState(
            com.geist.commandcenter.data.ZeroPhiMohsAndSurgicalStageEngine.encodeState(surg),
            "2026-12-30",
        )
        assertEquals(9, parsedSurg.traysUsedCount)
        assertEquals(1, parsedSurg.estimatedRemainingSterilePacks) // 10 par - 9 used
        assertTrue(parsedSurg.needsAutoclaveTurnaround)

        // 3. Hawk Mountain Scout Reservation (HMSR) Summer Camp Week Planner
        var hmsr = com.geist.commandcenter.data.HmsrSummerCampWeekPlannerEngine.parseState(null)
        hmsr = com.geist.commandcenter.data.HmsrSummerCampWeekPlannerEngine.toggleCampCheck(hmsr, "oa-sash")
        val parsedHmsr = com.geist.commandcenter.data.HmsrSummerCampWeekPlannerEngine.parseState(
            com.geist.commandcenter.data.HmsrSummerCampWeekPlannerEngine.encodeState(hmsr)
        )
        assertEquals(2, parsedHmsr.youthSchedules.size)
        assertTrue(parsedHmsr.campChecklistDonePipe.contains("oa-sash"))

        // 4. 18-Badge Counselor Grab-and-Go Demo Tote
        val defRocketTote = com.geist.commandcenter.data.BadgeCounselorGrabAndGoKitEngine.forBadge(emptyMap(), "space-exploration")
        assertEquals(3, defRocketTote.gearItems.size)
        val packedTote = com.geist.commandcenter.data.BadgeCounselorGrabAndGoKitEngine.togglePackedItem(
            defRocketTote,
            defRocketTote.gearItems.first(),
        )
        val parsedTotes = com.geist.commandcenter.data.BadgeCounselorGrabAndGoKitEngine.parseAll(
            com.geist.commandcenter.data.BadgeCounselorGrabAndGoKitEngine.encodeAll(mapOf("space-exploration" to packedTote))
        )
        assertEquals(1, parsedTotes["space-exploration"]!!.packedItems.size)

        // 5. Winter Weather & PennDOT Corridor Buffer + Leave-By / Bedtime Recalculation
        val snowCorridor = com.geist.commandcenter.data.WinterCorridorState(
            conditionCode = "SNOW_ICE",
            activeCorridor = "I-180 / US-15 (Lewisburg)",
            deIceKiaMinutes = 10,
        )
        val parsedWinter = com.geist.commandcenter.data.WinterCorridorAdvisoryAndBufferEngine.parseState(
            com.geist.commandcenter.data.WinterCorridorAdvisoryAndBufferEngine.encodeState(snowCorridor)
        )
        val adjPlan = com.geist.commandcenter.data.WinterCorridorAdvisoryAndBufferEngine.computeAdjustedCommute(
            state = parsedWinter,
            shiftStart24 = "08:00",
            baseDriveMinutes = 100,
            arrivalBufferMinutes = 15,
            morningPrepMinutes = 45,
            targetSleepHours = 7.5,
        )
        // SNOW_ICE: 25% of 100m (25m) + 20m flat + 10m de-ice = +55m -> 155m safe drive + 15m buffer = 170m before 08:00 -> Leave 05:10
        assertEquals(55, adjPlan.addedWeatherMinutes)
        assertEquals("05:10", adjPlan.safeLeaveBy24)
        assertEquals("04:25", adjPlan.safeWake24)
        assertEquals("20:40", adjPlan.safeBedtime24)

        // 6. Aubree Marching Band Hub & Family Sizes / Gift Vault
        var bandVault = com.geist.commandcenter.data.MarchingBandAndFamilySizeVaultEngine.parseState(null)
        bandVault = com.geist.commandcenter.data.MarchingBandAndFamilySizeVaultEngine.toggleBandUniformItem(bandVault, "shako-plume")
        val parsedBand = com.geist.commandcenter.data.MarchingBandAndFamilySizeVaultEngine.parseState(
            com.geist.commandcenter.data.MarchingBandAndFamilySizeVaultEngine.encodeState(bandVault)
        )
        assertEquals(5, parsedBand.familySizes.size)
        assertTrue(parsedBand.uniformCheckedPipe.contains("shako-plume"))
    }

    @Test
    fun version61Wave9AllSevenFlagshipEnginesWork() {
        // 1. Year-End Tax, W-2 & IRS Charitable Scouting Packet
        val taxEntries = listOf(
            com.geist.commandcenter.data.TimeEntryEntity(
                id = "te-1",
                dateIso = "2026-12-21",
                clinicId = "lancaster",
                clockInTime = "08:00",
                clockOutTime = "16:30",
                clockInEpochMs = 0L,
                clockOutEpochMs = 0L,
                breakMinutes = 30,
                breakStartEpochMs = 0L,
                notes = "",
            )
        )
        val taxShifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-1",
                dateIso = "2026-12-21",
                clinicId = "lancaster",
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 70.0,
                leaveBy = "06:50",
                mileageApplied = true,
                notes = "",
            )
        )
        var taxState = com.geist.commandcenter.data.YearEndTaxAndW2ReadinessEngine.parseState(null)
        taxState = com.geist.commandcenter.data.YearEndTaxAndW2ReadinessEngine.toggleTaxCheck(taxState, "w2-dp")
        val parsedTax = com.geist.commandcenter.data.YearEndTaxAndW2ReadinessEngine.parseState(
            com.geist.commandcenter.data.YearEndTaxAndW2ReadinessEngine.encodeState(taxState)
        )
        val taxReport = com.geist.commandcenter.data.YearEndTaxAndW2ReadinessEngine.computeAnnualRollup(
            state = parsedTax,
            timeEntries = taxEntries,
            shifts = taxShifts,
        )
        assertEquals(8.0, taxReport.totalWorkedHours, 0.01)
        assertEquals(175.68, taxReport.estimatedGrossWagesUsd, 0.01)       // 8.0 * $21.96
        assertEquals(47.96, taxReport.nonTaxableMileageReimbUsd, 0.01)    // (70.0 - 6.9) * $0.76
        assertEquals(33.60, taxReport.scoutingCharitableMilesUsd, 0.01)   // 240.0 * $0.14
        assertEquals(178.60, taxReport.totalScoutingCharitableDeductionUsd, 0.01) // $33.60 + $145.00
        assertEquals(3, taxReport.checklistDoneCount)

        // 2. Zero-PHI Autoclave Spore Strip & Cold-Chain Station Log
        val rec = com.geist.commandcenter.data.ClinicComplianceStationRecord(
            clinicId = "lancaster",
            medFridgeTempF = 40.0,
            lastSporeTestIso = "2026-12-20",
        )
        assertTrue(rec.isFridgeInRange)
        assertTrue(rec.isSporeTestDue("2026-12-30"))
        val parsedCompliance = com.geist.commandcenter.data.DermAutoclaveSporeAndColdChainEngine.parseMap(
            com.geist.commandcenter.data.DermAutoclaveSporeAndColdChainEngine.encodeMap(mapOf("lancaster" to rec))
        )
        assertEquals(40.0, parsedCompliance["lancaster"]!!.medFridgeTempF, 0.01)

        // 3. Wednesday Frontier District Roundtable Planner
        var rt = com.geist.commandcenter.data.FrontierRoundtableProgramAndAgendaEngine.parseState(null)
        rt = com.geist.commandcenter.data.FrontierRoundtableProgramAndAgendaEngine.toggleAgendaStep(rt, "oa-report")
        val parsedRt = com.geist.commandcenter.data.FrontierRoundtableProgramAndAgendaEngine.parseState(
            com.geist.commandcenter.data.FrontierRoundtableProgramAndAgendaEngine.encodeState(rt)
        )
        assertTrue(parsedRt.agendaDonePipe.contains("oa-report"))
        assertTrue(com.geist.commandcenter.data.FrontierRoundtableProgramAndAgendaEngine.buildUnitRecapText(parsedRt).contains("Hawk Mountain Council #528"))

        // 4. Youth Position of Responsibility (POR) Tenure Clock
        val porRecords = com.geist.commandcenter.data.YouthPositionOfResponsibilityTenureEngine.parseRecords(null)
        val parsedPor = com.geist.commandcenter.data.YouthPositionOfResponsibilityTenureEngine.parseRecords(
            com.geist.commandcenter.data.YouthPositionOfResponsibilityTenureEngine.encodeRecords(porRecords)
        )
        val aubEval = com.geist.commandcenter.data.YouthPositionOfResponsibilityTenureEngine.evaluateTenure(
            parsedPor.first { it.youthId == "aubree" },
            "2026-12-30",
        )
        assertEquals(120, aubEval.elapsedDaysTotal) // Sept 1 -> Dec 30
        assertEquals("2027-03-01", aubEval.targetCompletionIso)
        assertTrue(!aubEval.isRequirementMet)

        // 5. Dual-Kia Real-World Pump Fill-Up, MPG & $0.76/mi Fuel Margin
        var fills = com.geist.commandcenter.data.DualKiaFuelFillUpAndMpgLogEngine.parseEntries(null)
        fills = com.geist.commandcenter.data.DualKiaFuelFillUpAndMpgLogEngine.addFillEntry(
            fills,
            "kia-2023",
            "2027-01-04",
            32660,
            10.0,
            3.30,
            "Wawa · Exeter",
        )
        val parsedFills = com.geist.commandcenter.data.DualKiaFuelFillUpAndMpgLogEngine.parseEntries(
            com.geist.commandcenter.data.DualKiaFuelFillUpAndMpgLogEngine.encodeEntries(fills)
        )
        val fuelStats = com.geist.commandcenter.data.DualKiaFuelFillUpAndMpgLogEngine.summarizeVehicleFuel(parsedFills, "kia-2023")
        assertEquals(3, fuelStats.fillCount)
        assertTrue(fuelStats.averageMpg > 30.0)
        assertTrue(fuelStats.netFuelMarginPerReimbMileUsd > 0.60)

        // 6. Family Trip, Danny SC Visit & 19508 Lockup Planner
        var trip = com.geist.commandcenter.data.FamilyTripAndWeekendGetawayPlannerEngine.parseState(null)
        trip = com.geist.commandcenter.data.FamilyTripAndWeekendGetawayPlannerEngine.applyPreset(trip, "SHORE_BEACH")
        trip = trip.copy(
            homeLockupDonePipe = com.geist.commandcenter.data.FamilyTripAndWeekendGetawayPlannerEngine.togglePipe(trip.homeLockupDonePipe, "thermostat")
        )
        val parsedTrip = com.geist.commandcenter.data.FamilyTripAndWeekendGetawayPlannerEngine.parseState(
            com.geist.commandcenter.data.FamilyTripAndWeekendGetawayPlannerEngine.encodeState(trip)
        )
        assertEquals("SHORE_BEACH", parsedTrip.tripPreset)
        assertTrue(parsedTrip.homeLockupDonePipe.contains("thermostat"))

        // 7. Weekly Wins & Gratitude Time Capsule
        var wins = com.geist.commandcenter.data.WeeklyWinsAndGratitudeTimeCapsuleEngine.parsePins(null)
        wins = com.geist.commandcenter.data.WeeklyWinsAndGratitudeTimeCapsuleEngine.addPin(
            wins,
            "2026-12-30",
            "Clinic",
            "Smooth surgical float shift & zero-PHI room closeout",
        )
        val parsedWins = com.geist.commandcenter.data.WeeklyWinsAndGratitudeTimeCapsuleEngine.parsePins(
            com.geist.commandcenter.data.WeeklyWinsAndGratitudeTimeCapsuleEngine.encodePins(wins)
        )
        assertEquals(3, parsedWins.size)
    }

    @Test
    fun version611CalendarPurviewFilterKeepsOnlyHawkMountainFrontierOrAddedByUser() {
        val filter = com.geist.commandcenter.data.CalendarPurviewFilter

        // 1. Events added by Chad on his own Google Calendar (personal, work, family) -> ALWAYS KEPT
        val chadPersonalAdded = filter.computeIsAddedByUserForGoogleEvent(
            accountEmail = "Geisty3@gmail.com",
            ownerAccount = "Geisty3@gmail.com",
            isOwnedCalendar = true,
            organizerEmail = "Geisty3@gmail.com",
        )
        assertTrue(chadPersonalAdded)
        assertTrue(
            filter.isGoogleCalendarEventInPurview(
                title = "Exeter Derm Clinic 8:00-4:30",
                location = "6 Hearthstone Ct, Reading, PA",
                isAddedByUser = chadPersonalAdded,
            )
        )
        assertTrue(
            filter.isGoogleCalendarEventInPurview(
                title = "Aubree Marching Band Competition & Family Dinner",
                isAddedByUser = chadPersonalAdded,
            )
        )
        // Personal hike at Blue Mountain (not a district Scouting event) added by Chad -> KEPT
        assertTrue(
            filter.isGoogleCalendarEventInPurview(
                title = "Blue Mountain Hike with Chase",
                isAddedByUser = chadPersonalAdded,
            )
        )

        // 2. Subscribed / Read-Only External Calendar Feeds (not added by Chad)
        val subscribedCouncilFeed = filter.computeIsAddedByUserForGoogleEvent(
            accountEmail = "Geisty3@gmail.com",
            ownerAccount = "hmc528@group.calendar.google.com",
            isOwnedCalendar = false,
            organizerEmail = "hmc528@group.calendar.google.com",
        )
        assertFalse(subscribedCouncilFeed)

        // Subscribed items saying Frontier or Hawk Mountain -> KEPT
        assertTrue(
            filter.isGoogleCalendarEventInPurview(
                title = "Frontier District Roundtable",
                description = "Monthly Unit Commissioner & Roundtable Staff breakout",
                isAddedByUser = subscribedCouncilFeed,
            )
        )
        assertTrue(
            filter.isGoogleCalendarEventInPurview(
                title = "Hawk Mountain Council Recognition Dinner",
                isAddedByUser = subscribedCouncilFeed,
            )
        )
        assertTrue(
            filter.isGoogleCalendarEventInPurview(
                title = "Spring Beaver Day",
                location = "Hawk Mountain Scout Reservation",
                isAddedByUser = subscribedCouncilFeed,
            )
        )

        // Subscribed items for outside districts (even if description mentions Hawk Mountain Council!) -> DROPPED
        assertFalse(
            filter.isGoogleCalendarEventInPurview(
                title = "Cacoosing District Roundtable",
                description = "Hawk Mountain Council monthly district meeting",
                isAddedByUser = subscribedCouncilFeed,
            )
        )
        assertFalse(
            filter.isGoogleCalendarEventInPurview(
                title = "Appalachian District Klondike Derby",
                description = "Hawk Mountain Council",
                isAddedByUser = subscribedCouncilFeed,
            )
        )
        assertFalse(
            filter.isGoogleCalendarEventInPurview(
                title = "Blue Mountain District Committee Meeting",
                isAddedByUser = subscribedCouncilFeed,
            )
        )

        // Subscribed US Holidays / third-party invites not added by Chad and not Frontier/Hawk Mountain -> DROPPED
        val holidayAdded = filter.computeIsAddedByUserForGoogleEvent(
            accountEmail = "Geisty3@gmail.com",
            ownerAccount = "en.usa#holiday@group.v.calendar.google.com",
            isOwnedCalendar = false,
        )
        assertFalse(holidayAdded)
        assertFalse(
            filter.isGoogleCalendarEventInPurview(
                title = "Arbor Day",
                isAddedByUser = holidayAdded,
            )
        )

        // External Black Pug / 247scouting ICS import into owned calendar -> still requires Frontier or Hawk Mountain
        val importedFeedOnOwned = filter.computeIsAddedByUserForGoogleEvent(
            accountEmail = "Geisty3@gmail.com",
            ownerAccount = "Geisty3@gmail.com",
            isOwnedCalendar = true,
            organizerEmail = "Geisty3@gmail.com",
            description = "Register at https://scoutingevent.com/528-event",
            uidOrSyncId = "ev-99@247scouting.com",
        )
        assertFalse(importedFeedOnOwned)
        assertFalse(
            filter.isGoogleCalendarEventInPurview(
                title = "District Pinewood Derby",
                description = "Register at https://scoutingevent.com/528-event",
                isAddedByUser = importedFeedOnOwned,
            )
        )
        assertTrue(
            filter.isGoogleCalendarEventInPurview(
                title = "Frontier District Pinewood Derby",
                description = "Register at https://scoutingevent.com/528-event",
                isAddedByUser = importedFeedOnOwned,
            )
        )

        // 3. Local CouncilEventEntity purview check
        val userAddedCustom = com.geist.commandcenter.data.CouncilEventEntity(
            id = "user-ce-101",
            title = "Troop 595 Unit Visit",
            dateIso = "2027-01-14",
            time = "19:00",
            location = "Birdsboro",
            district = "Frontier",
            roleTag = "Unit Commissioner",
            notes = "",
        )
        val legacyCacoosing = com.geist.commandcenter.data.CouncilEventEntity(
            id = "ce-4",
            title = "Cacoosing District Roundtable",
            dateIso = "2027-01-14",
            time = "19:00",
            location = "Wyomissing",
            district = "Cacoosing",
            roleTag = "District",
            notes = "",
        )
        val hawkMountainEvent = com.geist.commandcenter.data.CouncilEventEntity(
            id = "ce-hmc",
            title = "Hawk Mountain Council Camporee",
            dateIso = "2027-04-18",
            time = "08:00",
            location = "HMSR",
            district = "Hawk Mountain",
            roleTag = "Council",
            notes = "",
        )
        assertTrue(filter.isCouncilEventInPurview(userAddedCustom))
        assertFalse(filter.isCouncilEventInPurview(legacyCacoosing))
        assertTrue(filter.isCouncilEventInPurview(hawkMountainEvent))

        // 4. Autopilot council detector rejects non-purview items
        assertEquals(
            null,
            com.geist.commandcenter.autopilot.AutopilotEngine.detectCouncilEventKind(
                "Cacoosing District Roundtable",
                "Reading, PA",
            )
        )
        assertEquals(
            "Frontier" to "Roundtable",
            com.geist.commandcenter.autopilot.AutopilotEngine.detectCouncilEventKind(
                "Frontier District Roundtable",
                "Birdsboro, PA",
            )
        )
    }

    @Test
    fun version62Wave10CapstoneAllSevenFlagshipEnginesWork() {
        // 1. Paycheck Stub & Biweekly Deposit Reconciler ($21.96/hr + $32.94/hr OT + $0.76/mi reimb)
        val timeEntries = listOf(
            com.geist.commandcenter.data.TimeEntryEntity(
                id = "te-1",
                dateIso = "2026-12-21",
                clinicId = "exeter",
                clockInTime = "08:00",
                clockOutTime = "18:30", // 10.5h - 0.5h = 10.0h
                clockInEpochMs = 0L,
                clockOutEpochMs = 0L,
                breakMinutes = 30,
                breakStartEpochMs = 0L,
                notes = "",
            ),
            com.geist.commandcenter.data.TimeEntryEntity(
                id = "te-2",
                dateIso = "2026-12-22",
                clinicId = "lancaster",
                clockInTime = "07:00",
                clockOutTime = "22:30", // 15.5h - 0.5h = 15.0h
                clockInEpochMs = 0L,
                clockOutEpochMs = 0L,
                breakMinutes = 30,
                breakStartEpochMs = 0L,
                notes = "",
            ),
            com.geist.commandcenter.data.TimeEntryEntity(
                id = "te-3",
                dateIso = "2026-12-23",
                clinicId = "lancaster",
                clockInTime = "07:00",
                clockOutTime = "24:00".let { "23:30" }, // 16.5h - 0.5h = 16.0h -> week total 41.0h (40 Reg + 1 OT)
                clockInEpochMs = 0L,
                clockOutEpochMs = 0L,
                breakMinutes = 30,
                breakStartEpochMs = 0L,
                notes = "",
            ),
        )
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-home",
                dateIso = "2026-12-21",
                clinicId = "exeter", // Home rule -> $0.00 reimb
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 16.4,
                leaveBy = "07:29",
                mileageApplied = true,
                notes = "",
            ),
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-travel",
                dateIso = "2026-12-22",
                clinicId = "lancaster", // 72.0 - 6.9 = 65.1 mi * 0.76 = $49.48
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 72.0,
                leaveBy = "06:57",
                mileageApplied = true,
                notes = "",
            ),
        )
        val expectedGross = 40.0 * 21.96 + 1.0 * 32.94 // 878.40 + 32.94 = 911.34
        val stubOk = com.geist.commandcenter.data.PaycheckStubEntry(
            id = "stub-1",
            periodStartIso = "2026-12-21",
            periodEndIso = "2027-01-03",
            payDateIso = "2027-01-08",
            actualGrossOnStubUsd = 911.34,
            actualNetDepositUsd = 710.85,
            actualMileageDepositUsd = 49.48,
        )
        val recState = com.geist.commandcenter.data.PaycheckStubAndDepositReconcilerEngine.upsertStub(
            com.geist.commandcenter.data.PaycheckStubAndDepositReconcilerEngine.parseState(null),
            stubOk,
        )
        val recParsed = com.geist.commandcenter.data.PaycheckStubAndDepositReconcilerEngine.parseState(
            com.geist.commandcenter.data.PaycheckStubAndDepositReconcilerEngine.encodeState(recState)
        )
        assertEquals(1, recParsed.stubs.size)
        val recReport = com.geist.commandcenter.data.PaycheckStubAndDepositReconcilerEngine.reconcilePeriod(
            periodStartIso = "2026-12-21",
            periodEndIso = "2027-01-03",
            timeEntries = timeEntries,
            shifts = shifts,
            stub = recParsed.stubs.first(),
        )
        assertEquals(expectedGross, recReport.expectedGrossWagesUsd, 0.01)
        assertEquals(65.1, recReport.reimbursableMiles, 0.05)
        assertEquals(49.48, recReport.expectedMileageReimbursementUsd, 0.02)
        assertEquals("Matched", recReport.statusBadge)

        // 2. Clinic Opening & Closing Room-Turn Checklist (Zero PHI)
        var rt = com.geist.commandcenter.data.ClinicOpeningAndClosingRoomTurnEngine.parseState(null, "2026-12-31")
        rt = com.geist.commandcenter.data.ClinicOpeningAndClosingRoomTurnEngine.toggleItem(rt, "autoclave-power", "opening")
        rt = com.geist.commandcenter.data.ClinicOpeningAndClosingRoomTurnEngine.toggleItem(rt, "specimen-manifest-count", "closing")
        val rtParsed = com.geist.commandcenter.data.ClinicOpeningAndClosingRoomTurnEngine.parseState(
            com.geist.commandcenter.data.ClinicOpeningAndClosingRoomTurnEngine.encodeState(rt),
            "2026-12-31",
        )
        val (openDone, closeDone, _) = com.geist.commandcenter.data.ClinicOpeningAndClosingRoomTurnEngine.completionSummary(rtParsed)
        assertEquals(1, openDone)
        assertEquals(1, closeDone)

        // 3. Eagle Court of Honor & 18th-Birthday Runway
        val profiles = com.geist.commandcenter.data.EagleCourtOfHonorAndBirthdayRunwayEngine.parseProfiles(null).toMutableMap()
        val aubreeNext = com.geist.commandcenter.data.EagleCourtOfHonorAndBirthdayRunwayEngine.toggleCohStep(
            profiles["aubree"]!!.copy(birthDateIso = "2011-05-15"),
            "national-cert-verify",
        )
        profiles["aubree"] = aubreeNext
        val parsedProfiles = com.geist.commandcenter.data.EagleCourtOfHonorAndBirthdayRunwayEngine.parseProfiles(
            com.geist.commandcenter.data.EagleCourtOfHonorAndBirthdayRunwayEngine.encodeProfiles(profiles)
        )
        val runwayEval = com.geist.commandcenter.data.EagleCourtOfHonorAndBirthdayRunwayEngine.evaluateRunway(
            profile = parsedProfiles["aubree"]!!,
            earnedTotalBadges = 15,
            earnedEagleRequiredBadges = 11,
            today = java.time.LocalDate.of(2026, 12, 31),
        )
        assertEquals("2029-05-15", runwayEval.eighteenthBirthdayIso)
        assertEquals(6, runwayEval.remainingBadgesTo21)
        assertEquals(3, runwayEval.remainingEagleRequiredTo14)
        assertEquals(1, runwayEval.cohCompletedCount)

        // 4. Frontier Commissioner Annual Charter Rollup (strictly excludes outside districts!)
        var fState = com.geist.commandcenter.data.FrontierCommissionerAnnualCharterRollupEngine.parseState(null, 2026)
        fState = com.geist.commandcenter.data.FrontierCommissionerAnnualCharterRollupEngine.toggleUnitRecharter(fState, "Troop 595")
        val fParsed = com.geist.commandcenter.data.FrontierCommissionerAnnualCharterRollupEngine.parseState(
            com.geist.commandcenter.data.FrontierCommissionerAnnualCharterRollupEngine.encodeState(fState),
            2026,
        )
        val fReport = com.geist.commandcenter.data.FrontierCommissionerAnnualCharterRollupEngine.buildAnnualRollup(
            state = fParsed,
            commissionerLogs = listOf(
                com.geist.commandcenter.data.CommissionerLogEntity("cl-1", "Troop 595", "2026-11-12", "Unit Visit", "Strong", "Recharter check"),
            ),
            councilEvents = listOf(
                com.geist.commandcenter.data.CouncilEventEntity("user-ce-1", "Frontier District Roundtable", "2026-12-09", "19:00", "Birdsboro", "Frontier", "Roundtable", ""),
                com.geist.commandcenter.data.CouncilEventEntity("ce-out", "Cacoosing District Roundtable", "2026-12-09", "19:00", "Reading", "Cacoosing", "Roundtable", ""),
            ),
        )
        assertEquals(1, fReport.totalTouchpoints)
        assertEquals(1, fReport.purviewCouncilEventsCount)
        assertEquals(1, fReport.recharterReadyCount)

        // 5. Dual-Kia Tire Tread & 12V Battery Health
        val kiaSpecs = com.geist.commandcenter.data.DualKiaTireBatteryAndSeasonalHealthEngine.parseSpecs(null).toMutableMap()
        kiaSpecs["kia-2023"] = kiaSpecs["kia-2023"]!!.copy(treadFront32nds = 6, treadRear32nds = 7)
        val kiaParsed = com.geist.commandcenter.data.DualKiaTireBatteryAndSeasonalHealthEngine.parseSpecs(
            com.geist.commandcenter.data.DualKiaTireBatteryAndSeasonalHealthEngine.encodeSpecs(kiaSpecs)
        )
        val kiaEval = com.geist.commandcenter.data.DualKiaTireBatteryAndSeasonalHealthEngine.evaluateVehicle(
            kiaParsed["kia-2023"]!!,
            java.time.LocalDate.of(2026, 12, 31),
        )
        assertEquals(6, kiaEval.minTread32nds)
        assertTrue(kiaEval.treadStatusBadge.contains("PA Pass"))

        // 6. Household 19508 Emergency & Shutoff Quick-Card
        var hState = com.geist.commandcenter.data.HouseholdEmergencyAndShutoffQuickCardEngine.parseState(null)
        hState = com.geist.commandcenter.data.HouseholdEmergencyAndShutoffQuickCardEngine.toggleStormItem(hState, "sump-backup-ok")
        val hParsed = com.geist.commandcenter.data.HouseholdEmergencyAndShutoffQuickCardEngine.parseState(
            com.geist.commandcenter.data.HouseholdEmergencyAndShutoffQuickCardEngine.encodeState(hState)
        )
        assertTrue(hParsed.stormReadyDonePipe.contains("sump-backup-ok"))

        // 7. Master Global Search & Geist Vault Year Capsule
        val searchHits = com.geist.commandcenter.data.MasterCommandSearchAndVaultCapsuleEngine.searchAllDomains(
            query = "Lancaster",
            clinics = com.geist.commandcenter.data.SeedData.clinics(),
            playbooks = emptyList(),
            shifts = shifts,
            meritBadges = com.geist.commandcenter.data.SeedData.meritBadges(),
            scoutProgress = emptyList(),
            mbSessions = emptyList(),
            councilEvents = emptyList(),
            commissionerLogs = emptyList(),
            serviceLogs = emptyList(),
            familyItems = emptyList(),
            journalEntries = emptyList(),
        )
        assertTrue(searchHits.size >= 2)

        val capsule = com.geist.commandcenter.data.MasterCommandSearchAndVaultCapsuleEngine.buildYearCapsule(
            year = 2026,
            shifts = shifts,
            scoutProgress = emptyList(),
            mbSessions = emptyList(),
            councilEvents = listOf(
                com.geist.commandcenter.data.CouncilEventEntity("user-ce-1", "Frontier Roundtable", "2026-12-09", "19:00", "Birdsboro", "Frontier", "Roundtable", ""),
            ),
            commissionerLogs = emptyList(),
            serviceLogs = emptyList(),
            journalEntries = emptyList(),
        )
        assertEquals(2, capsule.shiftsCompleted)
        assertEquals(49.48, capsule.taxFreeReimbursementUsd, 0.02)
    }

    @Test
    fun version63Season2Wave1AllSevenEnginesAndAndroidAutoMirrorWork() {
        val clinics = com.geist.commandcenter.data.SeedData.clinics()
        val exeter = clinics.first { it.id == "exeter" }
        val wyomissing = clinics.first { it.id == "wyomissing" }

        // 1. Missed-Punch & Split-Shift Inter-Office Transfer Engine (100% $0.76/mi, no -6.9 mi deduction)
        val hopMi = com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.estimateInterOfficeMiles(exeter, wyomissing)
        assertTrue(hopMi >= 4.5)
        val hopReimb = com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.computeTransferReimbursementUsd(10.0, 0.76)
        assertEquals(7.60, hopReimb, 0.001)
        val addedHops = com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.addTransfer(
            existing = emptyList(),
            dateIso = "2026-12-31",
            fromClinicId = "exeter",
            toClinicId = "wyomissing",
            transferMiles = 10.0,
            notes = "Mid-day float hop",
        )
        val encodedHops = com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.encodeTransfers(addedHops)
        val parsedHops = com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.parseTransfers(encodedHops)
        assertEquals(1, parsedHops.size)
        assertEquals("wyomissing", parsedHops.first().toClinicId)

        val staleEntries = listOf(
            com.geist.commandcenter.data.TimeEntryEntity(
                id = "te-stale",
                dateIso = "2026-12-30",
                clinicId = "exeter",
                clockInTime = "07:45",
                clockOutTime = "",
                clockInEpochMs = 1_700_000_000_000L,
                clockOutEpochMs = 0L,
                breakMinutes = 0,
                breakStartEpochMs = 0L,
                notes = "",
            )
        )
        val staleAlerts = com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.detectStaleOrMissedPunches(
            timeEntries = staleEntries,
            todayIso = "2026-12-31",
            nowEpochMs = 1_700_060_000_000L,
        )
        assertEquals(1, staleAlerts.size)

        // 2. Weekday Corridor Buffer Tuner Engine (Mon +8m, Fri +10m)
        val bufProfile = com.geist.commandcenter.data.WeekdayBufferProfile(monExtraMin = 8, friExtraMin = 10)
        val bufJson = com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine.encodeProfile(bufProfile)
        val parsedBuf = com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine.parseProfile(bufJson)
        assertEquals(8, parsedBuf.monExtraMin)
        assertEquals(10, parsedBuf.friExtraMin)
        // 2026-12-28 is a Monday; 08:00 start - (30m drive + 15m base + 8m Mon) = 07:07
        val monTuned = com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine.computeTunedLeaveBy(
            dateIso = "2026-12-28",
            startTime24 = "08:00",
            estDriveMinutes = 30,
            baseBufferMinutes = 15,
            profile = parsedBuf,
        )
        assertEquals("07:15", monTuned.standardLeaveBy24)
        assertEquals("07:07", monTuned.tunedLeaveBy24)
        assertEquals(8, monTuned.weekdayExtraMinutes)

        // 3. Zero-PHI Provider Float Preference Matrix
        val defaultProviders = com.geist.commandcenter.data.ProviderFloatPreferenceMatrixEngine.parseProfiles(null)
        assertTrue(defaultProviders.size >= 2)
        val customProv = com.geist.commandcenter.data.ProviderFloatProfile(
            id = "prov-mohs",
            providerTitle = "Mohs Float Template",
            primaryClinicId = "king-of-prussia",
            biopsyAndTrayPace = "Stage sterile repair packs x4",
            cryoAndLidoPref = "1% Lido w/ Epi buffered",
            emaFlowNote = "Prep pressure dressings",
        )
        val encodedProv = com.geist.commandcenter.data.ProviderFloatPreferenceMatrixEngine.encodeProfiles(
            com.geist.commandcenter.data.ProviderFloatPreferenceMatrixEngine.upsertProfile(defaultProviders, customProv)
        )
        assertEquals("Mohs Float Template", com.geist.commandcenter.data.ProviderFloatPreferenceMatrixEngine.parseProfiles(encodedProv).first().providerTitle)

        // 4. Blue Card Batch Sign-Off & YPT Troop Leader Draft
        val yptDraft = com.geist.commandcenter.data.BlueCardBatchSignOffAndYptDraftEngine.buildYptSafeTroopLeaderDraft(
            badgeName = "First Aid",
            sessionDateIso = "2026-12-31",
            troopLabel = "Troop 595",
            rows = listOf(
                com.geist.commandcenter.data.BatchBlueCardScoutRow("Chase Geist", "Troop 595", "Completed"),
            ),
        )
        assertTrue(yptDraft.contains("YPT Two-Deep Adult Notice"))
        assertTrue(yptDraft.contains("Chase Geist"))
        assertTrue(yptDraft.contains("Hawk Mountain Council #528"))

        // 5. Family Fridge & Co-Captain Pinboard
        val fridge = com.geist.commandcenter.data.FamilyFridgePinboardState(
            kia2023Driver = "Chad (KoP Float)",
            kia2016Driver = "Alyssa (Home / Band)",
            dinnerPlanNote = "Tacos @ 19508",
        )
        val parsedFridge = com.geist.commandcenter.data.FamilyFridgeCoCaptainPinboardEngine.parseState(
            com.geist.commandcenter.data.FamilyFridgeCoCaptainPinboardEngine.encodeState(fridge)
        )
        assertEquals("Tacos @ 19508", parsedFridge.dinnerPlanNote)

        // 6. Wrist 30-Min Break Timer Formatting
        assertEquals("30:00", com.geist.commandcenter.data.WristInterOfficeAndBreakTimerMath.formatCountdownMmSs(1800))
        assertEquals("04:05", com.geist.commandcenter.data.WristInterOfficeAndBreakTimerMath.formatCountdownMmSs(245))

        // 7. Android Auto Mirror (Phase 1) Head-Unit Snapshot + Strict Purview Enforcement
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "s-mon",
                dateIso = "2026-12-28",
                clinicId = "king-of-prussia",
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 56.0,
                leaveBy = "07:09",
                mileageApplied = true,
                notes = "",
            )
        )
        val councilEvents = listOf(
            com.geist.commandcenter.data.CouncilEventEntity("ce-out", "Cradle of Liberty Roundtable", "2026-12-29", "18:00", "Philly", "Cradle of Liberty", "Roundtable", ""),
            com.geist.commandcenter.data.CouncilEventEntity("ce-hm-rt", "Frontier District Roundtable", "2026-12-30", "19:00", "Birdsboro", "Frontier", "Roundtable", ""),
        )
        val aaSnap = com.geist.commandcenter.data.AndroidAutoHeadUnitMirrorEngine.buildHeadUnitSnapshot(
            todayIso = "2026-12-28",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = councilEvents,
            settings = mapOf(com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine.SETTINGS_KEY to bufJson),
        )
        assertTrue(aaSnap.isWorkShiftDay)
        assertEquals(8, aaSnap.weekdayBufferMinutes)
        assertTrue(aaSnap.purviewNextLine.contains("Frontier District Roundtable"))
        assertFalse(aaSnap.purviewNextLine.contains("Cradle of Liberty"))

        // 8. Android Auto MediaBrowserServiceCompat 4-Tab Kia Soul Command Deck (v6.3.2)
        val rootTabs = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.rootTabs()
        assertEquals(4, rootTabs.size)
        assertTrue(rootTabs.all { it.isBrowsable })
        val todayTabItems = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_TODAY,
            todayIso = "2026-12-28",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = councilEvents,
            settings = mapOf(com.geist.commandcenter.data.WeekdayCorridorBufferTunerEngine.SETTINGS_KEY to bufJson),
        )
        assertTrue(todayTabItems.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.CMD_TOGGLE_CLOCK })
        val scoutingTabItems = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_SCOUTING,
            todayIso = "2026-12-28",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = councilEvents,
            settings = emptyMap(),
        )
        assertTrue(scoutingTabItems.any { it.title.contains("Frontier District Roundtable") })
        assertFalse(scoutingTabItems.any { it.title.contains("Cradle of Liberty") })
    }

    @Test
    fun version64Season2Wave2AllSevenEnginesAnd51ClinicAutoBrowserWork() {
        val clinics = com.geist.commandcenter.data.SeedData.clinics()
        assertEquals(51, clinics.size)

        // 1. 90-Day Paycheck & Overtime Forecaster ($21.96/hr + $32.94/hr OT + $0.76/mi tax-free)
        val cfg = com.geist.commandcenter.data.NinetyDayForecastConfig(
            baseWeeklyRegHours = 40.0,
            whatIfExtraOtHoursPerWeek = 2.0,
            whatIfExtraFloatShiftsPerPeriod = 1,
            assumedFloatRoundTripMiles = 56.0, // KoP 56.0 - 6.9 = 49.1 * 0.76 = $37.32
            effectiveWithholdingPct = 20.0,
        )
        val parsedCfg = com.geist.commandcenter.data.NinetyDayPaycheckAndOtForecasterEngine.parseConfig(
            com.geist.commandcenter.data.NinetyDayPaycheckAndOtForecasterEngine.encodeConfig(cfg)
        )
        val forecast = com.geist.commandcenter.data.NinetyDayPaycheckAndOtForecasterEngine.build90DayForecast(
            anchorDate = java.time.LocalDate.of(2026, 12, 28),
            shifts = emptyList(),
            interOfficeTransfers = emptyList(),
            config = parsedCfg,
        )
        assertEquals(6, forecast.periods.size)
        assertEquals(32.94, forecast.overtimeRateUsd, 0.01)
        // Per period: 80h * 21.96 (1756.80) + 4h * 32.94 (131.76) = 1888.56 gross
        assertEquals(1888.56, forecast.periods.first().grossWageUsd, 0.02)
        assertEquals(37.32, forecast.periods.first().taxFreeMileageUsd, 0.02)

        // 2. Derm Suture, Punch & Excision Tray Builder (Zero PHI)
        var trays = com.geist.commandcenter.data.DermSuturePunchExcisionTrayBuilderEngine.parseRecipes(null)
        assertTrue(trays.size >= 5)
        trays = com.geist.commandcenter.data.DermSuturePunchExcisionTrayBuilderEngine.toggleStageCheck(trays, "tray-punch-bx", "suture")
        val parsedTrays = com.geist.commandcenter.data.DermSuturePunchExcisionTrayBuilderEngine.parseRecipes(
            com.geist.commandcenter.data.DermSuturePunchExcisionTrayBuilderEngine.encodeRecipes(trays)
        )
        assertTrue("suture" in parsedTrays.first { it.id == "tray-punch-bx" }.checkedSet())

        // 3. Kids' MBC Contact Directory + Two-Deep YPT Parent-CC Draft
        val mentors = com.geist.commandcenter.data.KidsMbcContactDirectoryEngine.parseEntries(null)
        assertTrue(mentors.isNotEmpty())
        val yptIntro = com.geist.commandcenter.data.KidsMbcContactDirectoryEngine.buildYptParentCcIntroDraft(mentors.first())
        assertTrue(yptIntro.contains("YPT Two-Deep Adult Notice"))
        assertTrue(yptIntro.contains("Hawk Mountain Council #528"))

        // 4. Frontier District 60-Day Charter Radar (Strictly drops outside districts!)
        val rawFrontierUnits = """{"units":[{"id":"u1","unitName":"Troop 595 (Frontier)","charterExpireIso":"2027-01-20","key3YptCurrent":true,"minRosterMet":true,"renewalSubmitted":false,"commissionerNote":""},{"id":"u2","unitName":"Cacoosing District Unit 99","charterExpireIso":"2027-01-10","key3YptCurrent":true,"minRosterMet":true,"renewalSubmitted":false,"commissionerNote":""}]}"""
        val parsedUnits = com.geist.commandcenter.data.FrontierSixtyDayCharterRadarEngine.parseUnits(rawFrontierUnits)
        assertEquals(1, parsedUnits.size)
        val evalUnits = com.geist.commandcenter.data.FrontierSixtyDayCharterRadarEngine.evaluateUnits(
            parsedUnits,
            java.time.LocalDate.of(2026, 12, 31),
        )
        assertEquals("WARNING_30D", evalUnits.first().urgencyTier)

        // 5. PA Turnpike vs. Toll-Free Backroute Comparator
        val hatboro = clinics.first { it.id == "hatboro" }
        val cmp = com.geist.commandcenter.data.TurnpikeVsTollFreeComparatorEngine.compareClinic(hatboro)
        assertTrue(cmp.ezPassRoundTripTollUsd > 0.0)
        assertTrue(cmp.tollFreeNetProfitUsd > cmp.turnpikeNetProfitUsd)

        // 6. School Half-Day & Snow/Closure Alert Strip
        val schoolAlerts = com.geist.commandcenter.data.SchoolHalfDayAndClosureEngine.parseAlerts(null)
        val upcoming = com.geist.commandcenter.data.SchoolHalfDayAndClosureEngine.upcomingWithinDays(
            schoolAlerts,
            todayIso = "2026-12-31",
            horizonDays = 21L,
        )
        assertTrue(upcoming.isNotEmpty())

        // 7. Android Auto Phase 2: All 51 PA/DE/MD Clinics & Inter-Office Hop Browser
        val catalog = com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.buildCatalog(
            clinics = clinics,
            activeOrTodayClinicId = "exeter",
        )
        assertEquals(5, catalog.berksHomeRuleClinics.size)
        assertEquals(35, catalog.paReimbursableClinics.size)
        assertEquals(11, catalog.deMdFloatClinics.size)
        assertEquals(51, catalog.berksHomeRuleClinics.size + catalog.paReimbursableClinics.size + catalog.deMdFloatClinics.size)
        assertTrue(catalog.interOfficeHopPresets.isNotEmpty())

        val clinicSubFolders = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_CLINICS,
            todayIso = "2026-12-31",
            clinics = clinics,
            shifts = emptyList(),
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertEquals(5, clinicSubFolders.size)
        assertTrue(clinicSubFolders.all { it.isBrowsable })
        val deMdRows = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoClinic51AndHopBrowserEngine.FOLDER_DE_MD,
            todayIso = "2026-12-31",
            clinics = clinics,
            shifts = emptyList(),
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertEquals(11, deMdRows.size)
    }

    @Test
    fun version65Season2Wave3AllSevenEnginesAndPhase3AutoVoiceDeckWork() {
        val clinics = com.geist.commandcenter.data.SeedData.clinics()
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-lanc",
                dateIso = "2027-01-04",
                clinicId = "lancaster",
                startTime = "08:00",
                endTime = "16:30",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 68.0,
                leaveBy = "06:55",
                mileageApplied = false,
                notes = "",
            ),
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-exeter-next",
                dateIso = "2027-01-05",
                clinicId = "exeter",
                startTime = "07:30",
                endTime = "16:00",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 14.0,
                leaveBy = "06:50",
                mileageApplied = false,
                notes = "",
            ),
        )

        // 1. 60-Second Out-the-Door Morning Checklist (Travel float adds E-ZPass + Backup Scrubs; auto-resets next day!)
        var otd = com.geist.commandcenter.data.OutTheDoorMorningChecklistEngine.parseState(null)
        otd = com.geist.commandcenter.data.OutTheDoorMorningChecklistEngine.toggleItem(otd, "2027-01-04", "ccma_badge")
        otd = com.geist.commandcenter.data.OutTheDoorMorningChecklistEngine.toggleItem(otd, "2027-01-04", "ezpass_windshield")
        val otdRaw = com.geist.commandcenter.data.OutTheDoorMorningChecklistEngine.encodeState(otd)
        val travelReport = com.geist.commandcenter.data.OutTheDoorMorningChecklistEngine.evaluateChecklist(
            todayIso = "2027-01-04",
            clinics = clinics,
            shifts = shifts,
            rawJson = otdRaw,
        )
        assertTrue(travelReport.isTravelFloatDay)
        assertEquals(7, travelReport.totalCount)
        assertEquals(2, travelReport.readyCount)
        // Next morning ("2027-01-05" local Berks Exeter) auto-resets checked count to 0 and drops travel-only items to 5!
        val nextMorningLocalReport = com.geist.commandcenter.data.OutTheDoorMorningChecklistEngine.evaluateChecklist(
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = shifts,
            rawJson = otdRaw,
        )
        assertFalse(nextMorningLocalReport.isTravelFloatDay)
        assertEquals(5, nextMorningLocalReport.totalCount)
        assertEquals(0, nextMorningLocalReport.readyCount)

        // 2. Scrubs & Sneaker 450-Hour Midsole Cushion Wear Tracker from real TimeEntryEntity punches
        val gear = com.geist.commandcenter.data.ScrubsAndSneakerWearTrackerEngine.parseItems(null)
        val punch = com.geist.commandcenter.data.TimeEntryEntity(
            id = "te-v65-1",
            dateIso = "2026-12-20",
            clinicId = "exeter",
            clockInTime = "08:00",
            clockOutTime = "18:30",
            clockInEpochMs = 1_797_000_000_000L,
            clockOutEpochMs = 1_797_000_000_000L + (10L * 3600_000L) + (30L * 60_000L),
            breakMinutes = 30,
            breakStartEpochMs = 0L,
            notes = "",
        ) // 10.0 net hours
        val wearEval = com.geist.commandcenter.data.ScrubsAndSneakerWearTrackerEngine.evaluateGearWear(
            items = gear,
            timeEntries = listOf(punch),
        )
        val primaryShoe = wearEval.first { it.item.id == "gear-sneaker-primary" }
        assertEquals(10.0, primaryShoe.loggedPunchHoursSinceStart, 0.01)
        assertEquals(130.0, primaryShoe.totalFloorHours, 0.01)
        val resetGear = com.geist.commandcenter.data.ScrubsAndSneakerWearTrackerEngine.rotateFreshPairReset(
            gear,
            "gear-sneaker-primary",
            "2027-01-04",
        )
        assertEquals(0.0, resetGear.first { it.id == "gear-sneaker-primary" }.baselineHours, 0.01)

        // 3. Weather-Tiered Campout & Klondike Packing List (Co-Captain synced)
        var pack = com.geist.commandcenter.data.WeatherTierCampoutPackingEngine.parseState(null)
            .copy(activeTierId = com.geist.commandcenter.data.CampoutWeatherTier.KLONDIKE_SUBFREEZING.id, selectedScoutKey = "chase")
        val klondikeRows = com.geist.commandcenter.data.WeatherTierCampoutPackingEngine.itemsForTier(pack)
        assertEquals(6, klondikeRows.size)
        assertTrue(klondikeRows.any { it.second.contains("ZERO cotton") })
        pack = com.geist.commandcenter.data.WeatherTierCampoutPackingEngine.toggleGearKey(pack, klondikeRows.first().first)
        val decodedPack = com.geist.commandcenter.data.WeatherTierCampoutPackingEngine.parseState(
            com.geist.commandcenter.data.WeatherTierCampoutPackingEngine.encodeState(pack)
        )
        assertTrue(klondikeRows.first().first in decodedPack.checkedSet())
        assertTrue("v65WeatherTierCampoutPackingJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 4. Dual-Kia VIN, Bulb, Filter, Wiper & 79–94 ft-lbs Lug-Torque Glovebox Spec Sheet
        val kiaSpecs = com.geist.commandcenter.data.DualKiaPartsAndTorqueGloveboxEngine.parseSpecs(null)
        assertEquals(2, kiaSpecs.size)
        assertTrue(kiaSpecs.first { it.vehicleId == "kia-2023" }.oilViscosityAndCapacity.contains("0W-20"))
        assertTrue(kiaSpecs.first { it.vehicleId == "kia-2016" }.oilViscosityAndCapacity.contains("5W-20"))
        assertTrue(kiaSpecs.all { it.oilFilterPart.contains("26300-35505") && it.wheelLugTorque.contains("79–94") })
        assertTrue("v65DualKiaPartsGloveboxJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 5. Mom (Donna) Errand & Shift-Corridor Bundler
        val donnaErrands = com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.parseErrands(null)
        val bundled = com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.bundleWithUpcomingShifts(
            todayIso = "2027-01-04",
            errands = donnaErrands,
            shifts = shifts,
            clinics = clinics,
        )
        val exeterRx = bundled.first { it.errand.corridorKey == "US422_WEST_BERKS" }
        assertTrue(exeterRx.isZeroDetourMatch)
        assertEquals("2027-01-05", exeterRx.recommendedShiftDateIso)
        assertTrue(com.geist.commandcenter.data.DonnaErrandAndShiftBundlerEngine.buildDonnaDropOffSmsDraft(exeterRx).contains("Hi Mom!"))
        assertTrue("v65DonnaErrandBundlerJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 6. Late Philly Game vs. Tomorrow Leave-By Sleep Guard
        val lateWestCoastTeams = listOf(
            com.geist.commandcenter.data.PhillyTeamEntity("sixers", "Sixers", "NBA", "22-12", "W", "10:00 PM @ Lakers", ""),
            com.geist.commandcenter.data.PhillyTeamEntity("phillies", "Phillies", "MLB", "90-65", "W", "6:05 PM Home", ""),
        )
        val verdicts = com.geist.commandcenter.data.LatePhillyGameSleepGuardEngine.evaluateTonightGames(
            todayIso = "2027-01-04", // Tomorrow 2027-01-05 is 07:30 Exeter shift!
            phillyTeams = lateWestCoastTeams,
            shifts = shifts,
            clinics = clinics,
            prefs = com.geist.commandcenter.data.PhillySleepGuardPrefs(targetSleepHours = 7.5, morningPrepMinutes = 45),
        )
        assertEquals("DVR_HIGHLIGHTS_ONLY", verdicts[0].verdictCode)
        assertEquals("WATCH_LIVE_CLEAR", verdicts[1].verdictCode)

        // 7. Android Auto Phase 3: 4-Channel Audio Studio & Steering-Wheel Voice Inbox
        var inbox = com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.addVoiceNote(
            existing = emptyList(),
            todayIso = "2027-01-04",
            time12h = "4:45 PM",
            rawTranscript = "capture pick up Mom's prescription at Exeter pharmacy",
        )
        assertEquals(1, inbox.size)
        assertEquals("DONNA_ERRAND", inbox.first().category)
        assertEquals("donna", com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.familyLaneForCategory(inbox.first().category))
        val encodedInbox = com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.encodeNotes(inbox)

        val audioDeckItems = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.FOLDER_AUDIO_CHANNELS,
            todayIso = "2027-01-04",
            clinics = clinics,
            shifts = shifts,
            timeEntries = listOf(punch),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = mapOf(com.geist.commandcenter.data.AndroidAutoVoiceCaptureAndAudioDeckEngine.SETTINGS_KEY to encodedInbox),
            phillyTeams = lateWestCoastTeams,
        )
        assertEquals(4, audioDeckItems.size)
        assertTrue(audioDeckItems.last().spokenScript.contains("Exeter pharmacy"))
    }

    @Test
    fun version651Cfb27AndMadden27UpgradeAndGamedayPlaySuiteWork() {
        // 1. Legacy CFB 26 / Madden 26 labels normalize cleanly to CFB 27 & Madden 27
        assertEquals("CFB 27", com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.normalizeLegacyGameTag("CFB 26"))
        assertEquals("Madden 27", com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.normalizeLegacyGameTag("Madden 26"))
        assertEquals("College Football 27", com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.displayFullTitleForId("College Football 26"))
        assertEquals("Madden 27", com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.displayFullTitleForId("Madden 26"))

        // 2. Live Match Logger + Automatic Record & Week Advancer
        assertEquals(
            "10-1",
            com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.applyMatchResultToRecord("9-1", 34, 24, allowTies = false),
        )
        assertEquals(
            "8-3-1",
            com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.applyMatchResultToRecord("8-3", 20, 20, allowTies = true),
        )
        assertEquals(
            "Year 2 — Week 6",
            com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.advanceWeekInSeasonLabel("Year 2 — Week 5"),
        )

        var suite = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.parseState(null)
        assertTrue(suite.moneyPlays.size >= 6)
        val logged = listOf(
            com.geist.commandcenter.data.PlayedFootballMatchLog(
                id = "m1",
                gameKey = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.KEY_CFB27,
                playedDateIso = "2026-12-31",
                weekOrStageLabel = "Week 5 · White Out",
                opponent = "#3 Ohio State",
                isHome = true,
                userScore = 31,
                oppScore = 24,
                turnoverDiff = 2,
                standoutPlayerLine = "318 pass yds, 3 TD",
            ),
            com.geist.commandcenter.data.PlayedFootballMatchLog(
                id = "m2",
                gameKey = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.KEY_CFB27,
                playedDateIso = "2026-12-30",
                weekOrStageLabel = "Week 4",
                opponent = "Illinois",
                isHome = false,
                userScore = 28,
                oppScore = 17,
                turnoverDiff = 1,
                standoutPlayerLine = "182 rush yds",
            ),
        )
        suite = suite.copy(matchLogs = logged)
        val roundTripped = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.parseState(
            com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.encodeState(suite)
        )
        val stats = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.summarizePlayedGames(
            roundTripped.matchLogs,
            com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.KEY_CFB27,
        )
        assertEquals(2, stats.wins)
        assertEquals("W2", stats.streakLabel)
        assertEquals(3, stats.netTurnoverMargin)

        // 3. 4th-Down & 2-Point Conversion Chart Assistant
        val goGoal = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.evaluateFourthDownAndTwoPoint(
            fieldZone = "GOAL_LINE",
            yardsToGo = 2,
            scoreDiff = -5,
            isFourthQuarter = true,
        )
        assertTrue(goGoal.fourthDownVerdict.contains("GO FOR IT"))
        assertTrue(goGoal.twoPointChartVerdict.contains("GO FOR 2"))

        // 4. One-More-Game Clinic Sleep Guard Window
        val clinics = com.geist.commandcenter.data.SeedData.clinics()
        val earlyShift = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "sh-early",
                dateIso = "2027-01-01",
                clinicId = "lancaster",
                startTime = "07:30",
                endTime = "16:00",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 72.0,
                leaveBy = "06:25",
                mileageApplied = false,
                notes = "",
            )
        )
        val earlyEveningCheck = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.evaluateOneMoreGameWindow(
            todayIso = "2026-12-31",
            nowLocalTime = java.time.LocalTime.of(19, 30),
            quarterMinutes = 8,
            accelClockSeconds = 20,
            shifts = earlyShift,
            clinics = clinics,
        )
        assertEquals("CLEAR_FULL_GAME", earlyEveningCheck.statusTier)
        val lateNightCheck = com.geist.commandcenter.data.Cfb27Madden27GamedayPlayEngine.evaluateOneMoreGameWindow(
            todayIso = "2026-12-31",
            nowLocalTime = java.time.LocalTime.of(22, 45),
            quarterMinutes = 8,
            accelClockSeconds = 20,
            shifts = earlyShift,
            clinics = clinics,
        )
        assertEquals("PAST_CLINIC_CURFEW", lateNightCheck.statusTier)
    }

    @Test
    fun version66Season2Wave4PlayStation16GameHubAndAllWave4EnginesWork() {
        val clinics = com.geist.commandcenter.data.SeedData.clinics()

        // 0A. Dedicated PlayStation Hub Shelf pre-loaded with all 16 of Chad's real PS5 games
        val psShelf = com.geist.commandcenter.data.PlayStationHubLibraryEngine.parseLibrary(null)
        assertEquals(16, psShelf.size)
        val titles = psShelf.map { it.title }
        assertTrue(titles.any { it.contains("MLB The Show 26") })
        assertTrue(titles.any { it.contains("Spider-Man 2") })
        assertTrue(titles.any { it.contains("Miles Morales") })
        assertTrue(titles.any { it.contains("Hogwarts Legacy") })
        assertTrue(titles.any { it.contains("Jurassic World Evolution 3") })
        assertTrue(titles.any { it.contains("Jedi: Survivor") })
        assertTrue(titles.any { it.contains("Jedi: Fallen Order") })
        assertTrue(titles.any { it.contains("Watch Dogs 2") })
        assertTrue(titles.any { it.contains("Watch Dogs: Legion") })
        assertTrue(titles.any { it.contains("NBA 2K") })
        assertTrue(titles.any { it.contains("NHL") })
        val decodedShelf = com.geist.commandcenter.data.PlayStationHubLibraryEngine.parseLibrary(
            com.geist.commandcenter.data.PlayStationHubLibraryEngine.encodeLibrary(psShelf)
        )
        assertEquals(16, decodedShelf.size)

        // 0B. PlayStation Wave 4 Versatility: H2H Rivalry Series + 2-Minute Victory Kneel-Down & Timeout Burn Calculator
        val h2h = com.geist.commandcenter.data.PlayStationH2hAndClockLabEngine.parseSeries(null)
        assertTrue(h2h.any { it.rivalName.contains("Chase") })
        assertTrue(h2h.any { it.rivalName.contains("Danny") })
        // 1:15 (75s) left, opponent has 1 timeout, 1st down, 40s play clock -> 1st kneel (2s, opp TO), 2nd kneel (2+40=42s), 3rd kneel (2+40=42s) = 86s >= 75s -> VICTORY FORMATION!
        val kneelOk = com.geist.commandcenter.data.PlayStationH2hAndClockLabEngine.evaluateVictoryKneelClock(
            secondsRemaining = 75,
            opponentTimeouts = 1,
            playClockSeconds = 40,
            currentDown = 1,
        )
        assertTrue(kneelOk.canKneelOutToZero)
        // 1:55 (115s) left, opponent has 2 timeouts -> 1st kneel (2s, TO1), 2nd kneel (2s, TO2), 3rd kneel (2+40=42s) = 46s < 115s -> NEED 1 FIRST DOWN!
        val kneelShort = com.geist.commandcenter.data.PlayStationH2hAndClockLabEngine.evaluateVictoryKneelClock(
            secondsRemaining = 115,
            opponentTimeouts = 2,
            playClockSeconds = 40,
            currentDown = 1,
        )
        assertFalse(kneelShort.canKneelOutToZero)

        // 1. Monthly Mileage Reimbursement Audit Sheet (-6.9 mi deduction, $0 Berks home rule, 100% $0.76/mi hops)
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity("s1", "2027-01-06", "exeter", "08:00", "16:30", 15, "kia-2023", 16.4, "07:20", true, ""),
            com.geist.commandcenter.data.ShiftEntity("s2", "2027-01-07", "lancaster", "08:00", "16:30", 15, "kia-2023", 76.9, "06:55", true, ""),
        )
        val hops = listOf(
            com.geist.commandcenter.data.InterOfficeTransferEntry("h1", "2027-01-06", "exeter", "wyomissing", 10.0, ""),
        )
        val audit = com.geist.commandcenter.data.MonthlyMileageAuditSheetEngine.compileMonthAudit(
            yearMonth = "2027-01",
            shifts = shifts,
            clinics = clinics,
            interOfficeTransfers = hops,
        )
        assertEquals(1, audit.homeRuleZeroShiftCount)
        assertEquals(1, audit.reimbursableShiftCount)
        assertEquals(1, audit.interOfficeHopCount)
        // Reimbursable miles: 0 (Exeter) + 70.0 (Lancaster 76.9 - 6.9) + 10.0 (100% hop) = 80.0 mi * $0.76 = $60.80
        assertEquals(80.0, audit.totalReimbursableMiles, 0.01)
        assertEquals(60.80, audit.totalTaxFreeReimbursementUsd, 0.02)
        assertTrue(com.geist.commandcenter.data.MonthlyMileageAuditSheetEngine.exportCsvAuditSheet(audit).contains("60.80"))

        // 2. Zero-PHI Topical Steroid Potency Class I–VII Cheat-Sheet
        assertEquals(7, com.geist.commandcenter.data.TopicalSteroidPotencyPocketEngine.CLASSES_I_TO_VII.size)
        assertTrue(com.geist.commandcenter.data.TopicalSteroidPotencyPocketEngine.filterClasses("clobetasol").first().potencyClass.contains("Class I"))

        // 3. Kittatinny Lodge #5 OA Dues & 6-Month Brotherhood Eligibility
        val lodgeMembers = com.geist.commandcenter.data.KittatinnyLodge5DuesAndBrotherhoodEngine.parseMembers(null)
        val evalAfter6Mo = com.geist.commandcenter.data.KittatinnyLodge5DuesAndBrotherhoodEngine.evaluateMembers(
            lodgeMembers,
            java.time.LocalDate.of(2027, 4, 1), // >6 months after Aubree's 2026-09-12 Ordeal!
        )
        assertTrue(evalAfter6Mo.first { it.member.memberKey == "aubree" }.brotherhoodEligible)
        assertTrue("v66KittatinnyLodge5TrackerJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 4. Eagle BOR Mock-Question Deck
        val borDeck = com.geist.commandcenter.data.EagleBorMockDeckEngine.parseDeck(null)
        assertTrue(borDeck.size >= 6)
        assertTrue("v66EagleBorMockDeckJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 5. Dual-Kia 30k/60k/90k/100k Factory Predictor + Family Gift Vault
        val kia2023 = com.geist.commandcenter.data.VehicleEntity("kia-2023", "2023 Kia Soul", "Chad", 2023, 28_500, 25_000, 5000, 25_000, 7500, "2027-10", "")
        val milestones = com.geist.commandcenter.data.KiaFactoryMilestonePredictorEngine.predictMilestones(kia2023)
        assertTrue(milestones.first { it.milestoneMiles == 30_000 }.statusBadge.contains("DUE WINDOW"))
        assertTrue("v66FamilyGiftVaultJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 6. Android Auto Phase 4: Parked Clinic Arrival & Clock-In / Drive-Home Handoff in TAB_TODAY
        val todayDeck = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_TODAY,
            todayIso = "2027-01-07",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = listOf(kia2023),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(todayDeck.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoParkedArrivalHandoffEngine.CMD_PARKED_ARRIVAL_HANDOFF && it.title.contains("Lancaster") })
    }

    @Test
    fun version70Season2Wave5MajorUpgradeWidgetsWatchCareerAuto10Work() {
        val clinics = SeedData.clinics()
        val lancaster = clinics.first { it.id == "lancaster" }
        val kia2023 = com.geist.commandcenter.data.VehicleEntity(
            "kia-2023", "2023 Kia Soul", "Chad", 2023, 38_420, 35_000, 5000, 35_000, 7500, "2027-10", ""
        )
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity("s1", "2027-01-04", "exeter", "08:00", "16:30", 15, "kia-2023", 16.4, "07:20", true, ""),
            com.geist.commandcenter.data.ShiftEntity("s2", "2027-01-05", "lancaster", "08:00", "16:30", 15, "kia-2023", 76.9, "06:55", true, ""),
        )

        // 1. Co-Captain Live Arrival Bar + Shared Weekend Gameplan (2-Way Synced)
        val dispatch = com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.buildHeadingHomeDispatch(
            todayIso = "2027-01-05",
            nowTime24 = "16:30",
            clinic = lancaster,
            corridorStopNote = "Mom Donna RX Pickup",
        )
        assertEquals("CORRIDOR_STOP", dispatch.statusCode)
        assertTrue(dispatch.etaTo19508Time12h.isNotBlank())
        assertTrue(dispatch.smsReadyBody.contains("Lancaster"))
        val roundTripArrival = com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.parseArrival(
            com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.encodeArrival(dispatch)
        )
        assertEquals(dispatch.etaTo19508Time12h, roundTripArrival.etaTo19508Time12h)
        assertEquals(6, com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.defaultWeekendSlots().size)
        assertTrue("v70CoCaptainLiveArrivalJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)
        assertTrue("v70SharedWeekendGameplanJson" in com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS)

        // 2. Native Home-Screen Widgets 2.0 (4x2 Brief w/ Bedtime + 4x1 Clock & Kia Strip)
        val widgetSnap = com.geist.commandcenter.data.HomeScreenWidgetV70BriefEngine.buildSnapshot(
            todayIso = "2027-01-04",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = listOf(kia2023),
            familyItems = emptyList(),
            settings = mapOf(
                com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.ARRIVAL_SETTINGS_KEY to
                    com.geist.commandcenter.data.CoCaptainLiveArrivalAndWeekendEngine.encodeArrival(dispatch)
            ),
        )
        assertTrue(widgetSnap.fourByTwoHeadline.contains("Exeter"))
        assertTrue(widgetSnap.fourByOneKiaOdoLine.contains("38,420"))
        assertTrue(widgetSnap.fourByTwoBedtimeBadge.contains("Bed"))

        // 3. Pixel Watch 4 Wrist Couch Score Tapper & 2-Min Kneel Verdict
        val wristState = com.geist.commandcenter.data.WristCouchMatchState(
            gameTitle = "CFB 27",
            myScore = 28,
            oppScore = 24,
            periodLabel = "Q4",
            secondsLeftInGame = 75,
            oppTimeouts = 1,
        )
        assertTrue(com.geist.commandcenter.data.PixelWatchCouchScoreEngine.evaluateWristVictoryKneel(wristState).contains("KNEEL OUT"))

        // 4. Sunday 1-Switch Week Auto-Arm Engine (enforces -6.9 mi, $0 Berks rule & strict Hawk Mtn/Frontier purview)
        val councilMixed = listOf(
            com.geist.commandcenter.data.CouncilEventEntity("c1", "Frontier Roundtable", "2027-01-06", "19:00", "Exeter", "Frontier", "Commissioner", ""),
            com.geist.commandcenter.data.CouncilEventEntity("c2", "Cacoosing District Roundtable", "2027-01-06", "19:00", "Reading", "Cacoosing", "Guest", ""),
        )
        val armJson = com.geist.commandcenter.data.SundayOneSwitchWeekAutoArmEngine.encodeArmedState("2027-01-04", true, "Sun 8:00 PM")
        val autoArm = com.geist.commandcenter.data.SundayOneSwitchWeekAutoArmEngine.evaluateWeekPlan(
            todayIso = "2027-01-04",
            clinics = clinics,
            shifts = shifts,
            mbSessions = emptyList(),
            councilEvents = councilMixed,
            settings = mapOf(com.geist.commandcenter.data.SundayOneSwitchWeekAutoArmEngine.SETTINGS_KEY to armJson),
            explicitMondayIso = "2027-01-04",
        )
        assertTrue(autoArm.isArmed)
        assertEquals(2, autoArm.scheduledShiftCount)
        assertEquals(1, autoArm.inPurviewScoutingCount) // Only Frontier Roundtable!
        assertEquals(53.20, autoArm.projectedTaxFreeReimbUsd, 0.02) // Exeter $0 + Lancaster (76.9 - 6.9) * $0.76 = $53.20

        // 5. Versioned .geistbackup Diff & Selective Section Filter
        val sampleBackup = """
            {
              "settings": {
                "v70PlayStationCareerStudioJson": "{}",
                "v66KittatinnyLodge5TrackerJson": "{}"
              },
              "shifts": [{"id":"s1","date":"2027-01-05"}],
              "downtimeGames": [{"id":"cfb26","title":"College Football 27"},{"id":"madden26","title":"Madden 27"}]
            }
        """.trimIndent()
        val diff = com.geist.commandcenter.data.VersionedBackupDiffRestoreEngine.computeDiffAgainstLiveState(
            rawBackupJson = sampleBackup,
            liveState = com.geist.commandcenter.ui.GeistUiState(),
        )
        assertEquals(1, diff.first { it.sectionId == "WORK" }.backupItemCount)
        assertEquals(3, diff.first { it.sectionId == "PLAYSTATION" }.backupItemCount)
        val filteredPsOnly = com.geist.commandcenter.data.VersionedBackupDiffRestoreEngine.filterBackupJsonBySections(
            rawBackupJson = sampleBackup,
            selectedSections = setOf("PLAYSTATION"),
        )
        assertTrue(filteredPsOnly.contains("downtimeGames"))
        assertTrue(filteredPsOnly.contains("v70PlayStationCareerStudioJson"))
        assertTrue(!filteredPsOnly.contains("\"shifts\""))

        // 6. PlayStation Career Mode Studio (CFB 27 RTG, Madden 27 Superstar, MLB 26 RTTS)
        val careers = com.geist.commandcenter.data.PlayStationCareerStudioEngine.parseCareers(null)
        assertEquals(3, careers.size)
        assertTrue(careers.any { it.gameTag == "CFB 27" && it.modeTitle.contains("Road to Glory") })
        assertTrue(careers.any { it.gameTag == "Madden 27" && it.modeTitle.contains("Superstar") })
        assertTrue(careers.any { it.gameTag == "MLB The Show 26" && it.modeTitle.contains("RTTS") })

        // 7. Android Auto Mirror 1.0: Heading Home 19508 row in TAB_TODAY & Weekend Gameplan in TAB_KIA
        val autoToday = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_TODAY,
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = listOf(kia2023),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(autoToday.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.CMD_HEADING_HOME_19508 })
        val autoKia = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_KIA,
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = listOf(kia2023),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(autoKia.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoMirrorV1Engine.CMD_SPEAK_WEEKEND_GAMEPLAN })
    }

    @Test
    fun version74Season2Waves6To9AllTwentySixFeaturesWork() {
        // 1. All 7 new Waves 6–9 Family/Youth/Garage Co-Captain 2-way sync keys are registered
        val sharedKeys = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS
        assertTrue("v74FamilyCarpoolMatrixJson" in sharedKeys)
        assertTrue("v74SharedPantryParJson" in sharedKeys)
        assertTrue("v74KidsPamphletProgressJson" in sharedKeys)
        assertTrue("v74KidsRoutineStreaksJson" in sharedKeys)
        assertTrue("v74KiaWiperCabinBulbJson" in sharedKeys)
        assertTrue("v74Home19508SeasonalLogJson" in sharedKeys)
        assertTrue("v74KittatinnyPatchVaultJson" in sharedKeys)

        // 2. Wave 6: Carpool Matrix, Paystub Mileage Variance (-6.9 mi & Berks $0 rule), Biopsy Counter, >30d Blue-Card Aging, Winter Salt, CFB 27 Portal & Madden 53-Cut
        val carpool = com.geist.commandcenter.data.FamilyCarpoolMatrixEngine.parseSlots(null)
        assertTrue(carpool.size >= 5)
        val encodedCarpool = com.geist.commandcenter.data.FamilyCarpoolMatrixEngine.encodeSlots(carpool)
        assertEquals(carpool.size, com.geist.commandcenter.data.FamilyCarpoolMatrixEngine.parseSlots(encodedCarpool).size)

        val testShifts = listOf(
            com.geist.commandcenter.data.ShiftEntity("s-home", "2027-01-04", "exeter", "08:00", "16:30", 15, "kia-2023", 18.0, "07:20", true, ""),
            com.geist.commandcenter.data.ShiftEntity("s-travel", "2027-01-05", "lancaster", "08:00", "16:30", 15, "kia-2023", 76.9, "06:45", true, ""),
        )
        // Exeter = $0 (Berks home rule); Lancaster = (76.9 - 6.9) * $0.76 = $53.20
        val expUsd = com.geist.commandcenter.data.AnnualMileagePaystubVarianceEngine.computeExpectedWindowMileageUsd(
            shifts = testShifts,
            startIso = "2027-01-01",
            endIso = "2027-01-14",
        )
        assertEquals(53.20, expUsd, 0.01)
        val varianceEval = com.geist.commandcenter.data.AnnualMileagePaystubVarianceEngine.evaluateEntries(
            entries = listOf(com.geist.commandcenter.data.PaystubCheckEntry("p1", "2027-01-15", "2027-01-01", "2027-01-14", 20.00)),
            shifts = testShifts,
        )
        assertTrue(varianceEval.first().flaggedShort)

        val biopsy = com.geist.commandcenter.data.BiopsyFormalinCounterState("2027-01-05", "lancaster", 6, 6, 6)
        assertTrue(biopsy.isReconciled)
        assertTrue(!biopsy.copy(courierBagCount = 5).isReconciled)

        val aging = com.geist.commandcenter.data.BlueCardPipelineAgingAlertEngine.evaluatePipeline(
            todayIso = "2027-01-05",
            scoutProgress = listOf(
                com.geist.commandcenter.data.ScoutProgressEntity("sp1", "first-aid", "Liam K.", "Troop 595", "Counseling", "", "", 1_762_776_000_000L),
            ),
            meritBadges = listOf(com.geist.commandcenter.data.MeritBadgeEntity("first-aid", "First Aid", true, "Eagle", "", "")),
            mbSessions = emptyList(),
            touchOverrides = emptyMap(),
        )
        assertTrue(aging.first().isAging30Plus)
        assertTrue(aging.first().yptSafeNudgeDraft.contains("YPT Two-Deep"))

        val portalCuts = com.geist.commandcenter.data.Cfb27PortalAndMadden53CutdownEngine.parse(null)
        assertTrue(portalCuts.totalCapFreedMillions > 5.0)

        // 3. Wave 7: Pantry Par, 51-Clinic Access Strip, Pamphlet Progress, Gas Spread, Open-World Collectibles
        val pantry = com.geist.commandcenter.data.SharedPantryParLevelEngine.parseItems(null)
        assertTrue(pantry.any { it.isBelowPar })
        val gasSavings = com.geist.commandcenter.data.CorridorGasSpreadTopTierEngine.computeTankSpreadSavingsUsd(
            com.geist.commandcenter.data.CorridorGasSpreadTopTierEngine.parseStations(null)
        )
        assertTrue(gasSavings > 2.0)
        val openWorlds = com.geist.commandcenter.data.OpenWorldCollectibleDistrictEngine.parseRows(null)
        assertTrue(openWorlds.any { it.gameTitle.contains("Spider-Man 2") })
        assertTrue(openWorlds.any { it.gameTitle.contains("Hogwarts Legacy") })
        assertTrue(openWorlds.any { it.gameTitle.contains("Jedi: Survivor") })

        // 4. Wave 8: Kids Routine Streaks, LN2 Cryo, Holiday & OT Optimizer ($21.96/$32.94), Commissioner Bullets, Jurassic Architect
        var streakSt = com.geist.commandcenter.data.KidsRoutineStreaksEngine.parse(null, "2027-01-05")
        com.geist.commandcenter.data.KidsRoutineStreaksEngine.AUBREE_ITEMS.forEach { item ->
            streakSt = com.geist.commandcenter.data.KidsRoutineStreaksEngine.toggleCheck(streakSt, "aubree", item, "2027-01-05")
        }
        assertEquals(5, streakSt.aubreeStreakDays)

        val holOt = com.geist.commandcenter.data.HolidayPayAndOtOptimizerEngine.evaluate(
            com.geist.commandcenter.data.HolidayOtOptimizerState(workedClinicHours = 42.0, holidayPaidHours = 8.0, floatingHolidaysRemaining = 2, workedOnHolidayHours = 0.0),
            baseHourlyUsd = 21.96,
        )
        assertEquals(2.0, holOt.trueOvertimeHours, 0.01)
        // 40*21.96 (878.40) + 2*32.94 (65.88) + 8*21.96 (175.68) = 1119.96
        assertEquals(1119.96, holOt.totalGrossUsd, 0.02)

        val bullets = com.geist.commandcenter.data.CommissionerVoiceToBulletEngine.formatToBullets(
            unitName = "Troop 595",
            dateIso = "2027-01-05",
            rawTranscript = "20 Scouts attended. SPL led patrol relay. Key 3 YPT is 100% current. Follow up next month.",
        )
        assertTrue(bullets.contains("FRONTIER DISTRICT · HAWK MOUNTAIN COUNCIL #528"))
        assertTrue(bullets.contains("Youth-Led / Patrol Method"))

        val jwe = com.geist.commandcenter.data.JurassicParkArchitectState(
            dinoAppealPct = 98,
            amenityCoveragePct = 96,
            shelterCoveragePct = 98,
            transportPct = 95,
        )
        assertTrue(jwe.projectedStarRating >= 4.8)

        // 5. Wave 9: 19508 Home Log, Lunch Break 3-Min Watch Buzz Epoch, Lodge #5 Patches, Tire PSI Cold-Snap, Watch Dogs & Philly Franchises
        val warnMs = com.geist.commandcenter.data.QuickLunchBreakCountdownEngine.computeThreeMinWarningTriggerEpochMs(
            breakStartEpochMs = 1_000_000L,
            targetMinutes = 30,
        )
        // 30m = 1,800,000 ms; minus 3m (180,000 ms) = +1,620,000 ms -> 2,620,000
        assertEquals(2_620_000L, warnMs)

        val psiEval = com.geist.commandcenter.data.TirePsiColdSnapDropEngine.evaluate(
            com.geist.commandcenter.data.TirePsiColdSnapState(doorJambTargetPsi = 34.0, lastFilledTempF = 64, morningTempF = 24)
        )
        assertEquals(4.0, psiEval.psiDrop, 0.01)
        assertEquals(30.0, psiEval.estimatedMorningColdPsi, 0.01)

        val wdPhilly = com.geist.commandcenter.data.WatchDogsDedSecAndPhillyFranchiseEngine.parse(null)
        assertEquals(3, wdPhilly.franchises.size)
        assertTrue(wdPhilly.franchises.any { it.teamName.contains("Phillies") })
        assertTrue(wdPhilly.franchises.any { it.teamName.contains("76ers") })
        assertTrue(wdPhilly.franchises.any { it.teamName.contains("Flyers") })

        // 6. Waves 6–9 Android Auto 2023 Kia Soul 10.25" Browse Tree Verification
        val clinics = listOf(
            com.geist.commandcenter.data.ClinicEntity("lancaster", "Lancaster", 38.45, 48, "US-222 S", "Lancaster, PA", "PA"),
        )
        val todayTab = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_TODAY,
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = testShifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(todayTab.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.CMD_MORNING_WEATHER_LEAVE_BY })
        assertTrue(todayTab.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.CMD_RUNNING_10_LATE })

        val scoutingTab = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_SCOUTING,
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = testShifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(scoutingTab.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_SCOUT_SITES_528 })
        val scoutSites = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_SCOUT_SITES_528,
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = testShifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(scoutSites.any { it.title.contains("Hawk Mountain Scout Reservation") })

        val kiaTab = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_KIA,
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = testShifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(kiaTab.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_EVENING_PICKUP })
        val pickupItems = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoWaves6To9Engine.FOLDER_EVENING_PICKUP,
            todayIso = "2027-01-05",
            clinics = clinics,
            shifts = testShifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(pickupItems.size >= 5)
    }

    @Test
    fun version80Season2Wave10MajorUpgrade2CoCaptainClipboardWatchAuto20Work() {
        val clinics = listOf(
            com.geist.commandcenter.data.ClinicEntity("exeter", "Exeter (Reading)", 8.2, 16, "US-422 W", "Exeter, PA", "PA"),
            com.geist.commandcenter.data.ClinicEntity("lancaster", "Lancaster", 36.0, 48, "US-222 S", "Lancaster, PA", "PA"),
        )
        val vehicles = listOf(
            com.geist.commandcenter.data.VehicleEntity("kia-2023", "2023 Kia Soul", "Chad", 2023, 31200, 28000, 5000, 28000, 6000, "2027-10", ""),
            com.geist.commandcenter.data.VehicleEntity("kia-2016", "Alyssa's 2016 Kia Soul", "Alyssa", 2016, 95100, 92000, 5000, 92000, 6000, "2027-08", ""),
        )
        val localFamily = listOf(
            com.geist.commandcenter.data.FamilyItemEntity("fam-1", "alyssa", "Groceries", "Shared", "2027-01-02", false, "", 1000L),
        )

        // 1. Family Co-Captain 2.0: Diff Merge Preview & Role-Tailored Dashboards (Alyssa, Aubree, Chase, Mom Donna)
        val incomingVehicles = vehicles.map { if (it.id == "kia-2016") it.copy(odometer = 95350) else it }
        val incomingFamily = listOf(
            localFamily.first().copy(completed = true),
            com.geist.commandcenter.data.FamilyItemEntity("fam-2", "donna", "Pick up pharmacy", "Errands", "2027-01-03", false, "", 2000L),
        )
        val incomingPacket = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.buildPacket(
            senderDevice = "alyssa-iphone15plus",
            exportedAtIso = "2027-01-02",
            vehicles = incomingVehicles,
            familyItems = incomingFamily,
            shifts = emptyList(),
            settings = mapOf("v80RoleDashboardFocusJson" to "{\"role\":\"alyssa\",\"focusNote\":\"Weekend\"}"),
            compactForUrlLink = true,
        )
        val shareUrl = com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.buildAlyssaSyncDeepLinkUrl(incomingPacket)
        val diff = com.geist.commandcenter.data.CoCaptainSyncV2AndRoleDashboardsEngine.computeDiffPreview(
            rawShareInput = shareUrl,
            localVehicles = vehicles,
            localFamilyItems = localFamily,
            localSettings = emptyMap(),
        )!!
        assertEquals("alyssa-iphone15plus", diff.senderDevice)
        assertEquals(2, diff.newOrChangedFamilyTasks)
        assertEquals(250, diff.kia2016DeltaMiles)
        assertEquals(1, diff.changedSharedBoardsCount)

        for (role in listOf("alyssa", "aubree", "chase", "donna")) {
            val view = com.geist.commandcenter.data.CoCaptainSyncV2AndRoleDashboardsEngine.buildRoleDashboardSummary(
                roleId = role,
                vehicles = vehicles,
                familyItems = incomingFamily,
                settings = emptyMap(),
            )
            assertEquals(role, view.roleId)
            assertTrue(view.headline.isNotBlank())
        }

        // 2. Bi-Weekly Payroll & Mileage Sign-Off Packet ($21.96/hr reg, $32.94/hr OT, -6.9 mi & Berks $0 rule + 100% inter-office hop)
        val shifts = listOf(
            // Exeter = Berks Home-Rule ($0.00 reimb, 16.4 car mi)
            com.geist.commandcenter.data.ShiftEntity("s1", "2027-01-04", "exeter", "08:00", "16:30", 15, "kia-2023", 16.4, "07:25", true, ""),
            // Lancaster = 72.0 RT - 6.9 = 65.1 reimb mi * $0.76 = $49.48
            com.geist.commandcenter.data.ShiftEntity("s2", "2027-01-05", "lancaster", "08:00", "16:30", 15, "kia-2023", 72.0, "06:55", true, ""),
        )
        // Week 1: 42.0h (40h reg + 2h OT), Week 2: 38.0h (38h reg + 0h OT) => 78h reg ($1712.88) + 2h OT ($65.88) = $1778.76
        val entries = listOf(
            com.geist.commandcenter.data.TimeEntryEntity("te1", "2027-01-04", "exeter", "08:00", "18:30", 1_000_000L, 1_000_000L + (42L * 3600_000L), 0, 0L, ""),
            com.geist.commandcenter.data.TimeEntryEntity("te2", "2027-01-12", "lancaster", "08:00", "16:30", 2_000_000L, 2_000_000L + (38L * 3600_000L), 0, 0L, ""),
        )
        val hopTransfers = com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.addTransfer(
            existing = emptyList(),
            dateIso = "2027-01-06",
            fromClinicId = "exeter",
            toClinicId = "lancaster",
            transferMiles = 10.0,
            notes = "Split float",
        )
        val paySettings = mapOf(
            com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.SETTINGS_KEY to
                com.geist.commandcenter.data.MissedPunchAndSplitShiftFixerEngine.encodeTransfers(hopTransfers),
            com.geist.commandcenter.data.BiweeklyPayrollMileageSignoffPacketEngine.SETTINGS_KEY_STAMPS to
                "{\"2027-01-04_2027-01-17\":\"Signed off 2027-01-17\"}",
        )
        val packet = com.geist.commandcenter.data.BiweeklyPayrollMileageSignoffPacketEngine.buildPacket(
            periodStartIso = "2027-01-04",
            periodEndIso = "2027-01-17",
            clinics = clinics,
            shifts = shifts,
            timeEntries = entries,
            settings = paySettings,
        )
        assertEquals(78.0, packet.regularHours, 0.01)
        assertEquals(2.0, packet.overtimeHours, 0.01)
        assertEquals(1778.76, packet.grossWagesUsd, 0.02)
        assertEquals(75.1, packet.totalReimbMiles, 0.1) // 65.1 + 10.0 hop
        assertEquals(57.08, packet.totalMileageReimbUsd, 0.02)
        assertEquals("Signed off 2027-01-17", packet.signedOffStamp)
        val csv = com.geist.commandcenter.data.BiweeklyPayrollMileageSignoffPacketEngine.exportCsvBundle(packet)
        assertTrue(csv.contains("PAYROLL_SUMMARY") && csv.contains("PACKET_TOTAL"))

        // 3. Scouting: Youth Trail-to-Eagle Readiness Timeline Poster (Aubree & Chase)
        val aubreePoster = com.geist.commandcenter.data.YouthEagleTimelinePosterEngine.buildPoster("aubree", emptyMap())
        assertEquals(7, aubreePoster.rankStops.size)
        assertTrue(aubreePoster.councilHeader.contains("Hawk Mountain Council #528"))
        assertTrue(com.geist.commandcenter.data.YouthEagleTimelinePosterEngine.buildShareablePosterText(aubreePoster).contains("Aubree Geist"))

        // 4. PlayStation Hub 2.0: 4-Audible Formation Tree Designer & 12-Team CFP / NFL Playoff Bracket Simulator
        val defClip = com.geist.commandcenter.data.PlayStationCoachClipboardV2Engine.parse(null)
        assertEquals(3, defClip.trees.size)
        val updatedClip = com.geist.commandcenter.data.PlayStationCoachClipboardV2Engine.advanceQuarterfinalWinner(
            current = defClip,
            matchIndex = 0,
            winnerTeam = "#8 Notre Dame",
        )
        val roundTrippedClip = com.geist.commandcenter.data.PlayStationCoachClipboardV2Engine.parse(
            com.geist.commandcenter.data.PlayStationCoachClipboardV2Engine.encode(updatedClip)
        )
        assertEquals("#8 Notre Dame", roundTrippedClip.bracket.quarterfinalWinners[0])
        assertEquals("#8 Notre Dame", roundTrippedClip.bracket.nationalOrSuperBowlChamp)

        // 5. Android Auto Mirror 2.0: Smart Workday vs. Off-Day Family Car Deck, End-of-Week Recap & Voice Errand Triage
        val offDayMode = com.geist.commandcenter.data.AndroidAutoMirrorV2Engine.resolveEffectiveDeckMode(
            todayIso = "2027-01-09", // Saturday off-day
            shifts = shifts,
            timeEntries = emptyList(),
            settings = emptyMap(),
        )
        assertEquals("OFF_DAY_FAMILY", offDayMode)
        val offDayTab = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_TODAY,
            todayIso = "2027-01-09",
            clinics = clinics,
            shifts = shifts,
            timeEntries = entries,
            vehicles = vehicles,
            councilEvents = emptyList(),
            settings = paySettings,
        )
        assertEquals(
            com.geist.commandcenter.data.AndroidAutoMirrorV2Engine.CMD_SPEAK_OFF_DAY_FAMILY_DECK,
            offDayTab.first().mediaId,
        )
        assertTrue(offDayTab.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoMirrorV2Engine.CMD_SPEAK_WEEK_COMMUTE_RECAP })

        val triagedDonna = com.geist.commandcenter.data.AndroidAutoMirrorV2Engine.triageSpokenFamilyErrand(
            rawTranscript = "Mom Donna pick up blood pressure prescription at CVS",
            todayIso = "2027-01-09",
        )!!
        assertEquals("donna", triagedDonna.lane)
        assertEquals("Pick up blood pressure prescription at CVS", triagedDonna.cleanedTitle)

        val triagedAubree = com.geist.commandcenter.data.AndroidAutoMirrorV2Engine.triageSpokenFamilyErrand(
            rawTranscript = "Aubree pack clarinet reeds for marching band",
            todayIso = "2027-01-09",
        )!!
        assertEquals("aubree", triagedAubree.lane)
    }

    @Test
    fun version84Season2Waves11To14KitchenGroceryCoolerTakeoutPs5AndAutoWork() {
        val clinics = listOf(
            com.geist.commandcenter.data.ClinicEntity("exeter", "Exeter (Reading)", 8.2, 16, "US-422 W", "Exeter, PA", "PA"),
            com.geist.commandcenter.data.ClinicEntity("chambersburg", "Chambersburg", 112.0, 118, "I-76 W", "Chambersburg, PA", "PA"),
        )
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity("sh-far", "2027-01-14", "chambersburg", "08:00", "16:30", 15, "kia-2023", 224.0, "05:45", true, ""),
        )

        // 1. Wave 11 & 12 Family: Recipe Box 50+ mi Crockpot matcher + 1-Tap Berks Aisle Grocery Sorter
        val (isFar, recMsg) = com.geist.commandcenter.data.FamilyRecipeBoxAndCrockpotEngine.recommendModeForToday(
            todayIso = "2027-01-14",
            clinics = clinics,
            shifts = shifts,
        )
        assertTrue(isFar)
        assertTrue(recMsg.contains("Long-Commute Crockpot"))

        val recipes = com.geist.commandcenter.data.FamilyRecipeBoxAndCrockpotEngine.parseRecipes(null)
        val sorter0 = com.geist.commandcenter.data.BerksAisleGrocerySorterEngine.parse(null)
        val pushed = com.geist.commandcenter.data.BerksAisleGrocerySorterEngine.pushRecipeIngredients(sorter0, recipes[2])
        assertTrue(pushed.items.any { it.name.contains("Flank steak") && it.aisle == "Meat" })
        assertTrue(pushed.items.any { it.name.contains("Bell peppers") && it.aisle == "Produce" })
        assertTrue(pushed.items.any { it.name.contains("Sour cream") && it.aisle == "Dairy" })

        // 2. Wave 13 & 14 Family: Cooler Grid & Takeout Saver / Pizza Poll
        val cooler = com.geist.commandcenter.data.KidsLunchAndCoolerPackingGridEngine.parseSlots(null)
        assertEquals(3, cooler.size)
        val takeout = com.geist.commandcenter.data.FamilyTakeoutOrdersAndPizzaPollEngine.parse(null)
        assertEquals(5, takeout.orders.size)

        // 3. Waves 11–14 Work: Far-Clinic Meal Prep, Zero-PHI Patch-Testing, Hydration & Clinic Potluck
        assertEquals(4, com.geist.commandcenter.data.FarClinicThermosMealPrepEngine.checklistForDistance(72.0).size)
        assertEquals(3, com.geist.commandcenter.data.FarClinicThermosMealPrepEngine.checklistForDistance(12.0).size)
        assertEquals(5, com.geist.commandcenter.data.PatchTestingRoomPrepEngine.STEPS.size)
        val hyd = com.geist.commandcenter.data.ShiftHydrationAndStandingRecoveryEngine.parseForToday(null, "2027-01-14")
        val hydSaved = com.geist.commandcenter.data.ShiftHydrationAndStandingRecoveryEngine.parseForToday(
            com.geist.commandcenter.data.ShiftHydrationAndStandingRecoveryEngine.encode(hyd.copy(waterOz = 64, compressionSocks = true)),
            "2027-01-14",
        )
        assertEquals(64, hydSaved.waterOz)
        assertTrue(hydSaved.compressionSocks)

        // 4. Waves 11–14 Scouting: Patrol Dutch-Oven Scaler (4–24 Scouts), Grubmaster $4–$5/Meal Splitter, Trail Food cal/oz & COH Potluck
        val dutch16 = com.geist.commandcenter.data.PatrolDutchOvenRecipeScalerEngine.scaleRecipe(16, "do-mountain-man")
        assertEquals(2, dutch16.ovens12InchNeeded)
        assertEquals(24.0, dutch16.scaledIngredients.first { it.item == "Large eggs" }.scaledQty, 0.01)

        val grubOk = com.geist.commandcenter.data.CampoutGrubmasterCostSplitterEngine.evaluate(scouts = 10, meals = 4, totalBudgetUsd = 180.0)
        assertTrue(grubOk.withinFiveDollarTarget)
        assertEquals(4.50, grubOk.perMealUsd, 0.01)
        assertEquals(18.00, grubOk.perScoutUsd, 0.01)

        val trail = com.geist.commandcenter.data.TrailFoodCalorieWeightAndBearBagEngine.parse(null)
        assertTrue(trail.isUltralightReady)

        // 5. Waves 11–14 Driving: Monthly Fuel vs. Mileage Reimbursement Net Profit Chart
        val profitBars = com.geist.commandcenter.data.MonthlyFuelVsReimbursementChartEngine.computeMonthlyBars(shifts, emptyMap())
        assertEquals("2027-01", profitBars.first().yearMonth)
        // 224.0 RT - 6.9 = 217.1 reimb mi * $0.76 = $165.00; fuel ~ (224 / 31.5) * 3.29 = $23.40 => net > $140
        assertTrue(profitBars.first().netTaxFreeProfitUsd > 140.0)

        // 6. Waves 11–14 PlayStation Hub: 30-Min Picker, MLB 26 Lineup/Bullpen, CFB 27 Realignment & Spider-Man 2
        assertTrue(com.geist.commandcenter.data.Ps5ThirtyMinuteWeeknightPickerEngine.matchingSessions(30).size >= 8)
        val mlb = com.geist.commandcenter.data.Mlb26BattingRotationBullpenEngine.parse(null)
        assertEquals(9, mlb.battingOrder.size)
        assertEquals(5, mlb.rotation.size)
        val cfbRealign = com.geist.commandcenter.data.Cfb27ConferenceRealignmentEngine.parse(null)
        assertEquals(9, cfbRealign.confGamesCount)
        assertEquals(8, com.geist.commandcenter.data.SpiderMan2SuitGadgetPhotoEngine.ITEMS.size)

        // 7. Waves 11–14 Android Auto 2023 Kia Soul 10.25" Browse Tree
        val kiaItems = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.TAB_KIA,
            todayIso = "2027-01-14",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertTrue(kiaItems.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.CMD_DINNER_MISSING_GROCERIES_READOUT })
        assertTrue(kiaItems.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.FOLDER_BERKS_GROCERY_DETOURS })
        assertTrue(kiaItems.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.CMD_TOURNAMENT_COOLER_READOUT })
        assertTrue(kiaItems.any { it.mediaId == com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.CMD_TAKEOUT_PICKUP_WINDOW_READBACK })

        val groceryDetours = com.geist.commandcenter.data.AndroidAutoMediaDeckEngine.buildTabItems(
            tabId = com.geist.commandcenter.data.AndroidAutoWaves11To14Engine.FOLDER_BERKS_GROCERY_DETOURS,
            todayIso = "2027-01-14",
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            vehicles = emptyList(),
            councilEvents = emptyList(),
            settings = emptyMap(),
        )
        assertEquals(4, groceryDetours.size)
    }

    @Test
    fun version91Wave16CleanPhotographicPolishAndDynamicCarArtWork() {
        // 1. Home Day/Night Scenic Photo Banner Resolver & Modes
        assertEquals(
            com.geist.commandcenter.data.HomePhotoBannerEngine.MODE_AUTO,
            com.geist.commandcenter.data.HomePhotoBannerEngine.normalizeMode(null),
        )
        assertEquals(
            com.geist.commandcenter.data.HomePhotoBannerEngine.MODE_CUSTOM,
            com.geist.commandcenter.data.HomePhotoBannerEngine.normalizeMode("custom_photo"),
        )
        assertEquals(
            com.geist.commandcenter.data.HomePhotoBannerEngine.MODE_HIDDEN,
            com.geist.commandcenter.data.HomePhotoBannerEngine.normalizeMode("HIDDEN"),
        )
        assertEquals(
            com.geist.commandcenter.data.HomeScenicSlot.MORNING_SUNRISE,
            com.geist.commandcenter.data.HomePhotoBannerEngine.resolveDayNightScene(7, isWorkDay = true),
        )
        assertEquals(
            com.geist.commandcenter.data.HomeScenicSlot.DAYLIGHT_CLINIC,
            com.geist.commandcenter.data.HomePhotoBannerEngine.resolveDayNightScene(13, isWorkDay = true),
        )
        assertEquals(
            com.geist.commandcenter.data.HomeScenicSlot.DAYLIGHT_TRAIL,
            com.geist.commandcenter.data.HomePhotoBannerEngine.resolveDayNightScene(14, isWorkDay = false),
        )
        assertEquals(
            com.geist.commandcenter.data.HomeScenicSlot.TWILIGHT_LAKE,
            com.geist.commandcenter.data.HomePhotoBannerEngine.resolveDayNightScene(21, isWorkDay = false),
        )

        // 2. Keyed Photo Map Codec (Aubree/Chase Rank Photos, 2023/2016 Kia Soul Photos, Custom PS5 Covers)
        val aubreeLifeKey = com.geist.commandcenter.data.KeyedPhotoMapCodec.rankPhotoKey("Aubree", "life")
        assertEquals("aubree:life", aubreeLifeKey)
        var rankJson = com.geist.commandcenter.data.KeyedPhotoMapCodec.setPhoto(
            null,
            aubreeLifeKey,
            "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQ==",
        )
        rankJson = com.geist.commandcenter.data.KeyedPhotoMapCodec.setPhoto(
            rankJson,
            com.geist.commandcenter.data.KeyedPhotoMapCodec.rankPhotoKey("chase", "tenderfoot"),
            "data:image/jpeg;base64,CHASE_COH_PHOTO==",
        )
        val parsedRanks = com.geist.commandcenter.data.KeyedPhotoMapCodec.parseMap(rankJson)
        assertEquals(2, parsedRanks.size)
        assertTrue(parsedRanks["aubree:life"]!!.startsWith("data:image/jpeg;base64,"))
        val afterRemove = com.geist.commandcenter.data.KeyedPhotoMapCodec.parseMap(
            com.geist.commandcenter.data.KeyedPhotoMapCodec.removePhoto(rankJson, "aubree:life"),
        )
        assertEquals(1, afterRemove.size)
        assertFalse(afterRemove.containsKey("aubree:life"))

        // Co-Captain shared family-safe setting keys include Home/Rank/Vehicle photos
        assertTrue(
            com.geist.commandcenter.data.HomePhotoBannerEngine.SETTINGS_KEY_MODE in
                com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS
        )
        assertTrue(
            com.geist.commandcenter.data.KeyedPhotoMapCodec.SETTINGS_KEY_RANK_PHOTOS in
                com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS
        )
        assertTrue(
            com.geist.commandcenter.data.KeyedPhotoMapCodec.SETTINGS_KEY_VEHICLE_PHOTOS in
                com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS
        )

        // 3. PS5 2-Column Poster Cover Palettes across all 16 games
        assertTrue(com.geist.commandcenter.data.Ps5PosterCoverEngine.isGridMode(null))
        assertFalse(com.geist.commandcenter.data.Ps5PosterCoverEngine.isGridMode("LIST"))
        val psGames = com.geist.commandcenter.data.PlayStationHubLibraryEngine.parseLibrary(null)
        assertEquals(16, psGames.size)
        val cfbPoster = com.geist.commandcenter.data.Ps5PosterCoverEngine.resolvePosterPalette(
            psGames.first { it.title.contains("College Football") }
        )
        assertEquals("CFB", cfbPoster.monogram)
        val mlbPoster = com.geist.commandcenter.data.Ps5PosterCoverEngine.resolvePosterPalette(
            psGames.first { it.title.contains("MLB") }
        )
        assertEquals("MLB", mlbPoster.monogram)

        // 4. 2023 Kia Soul 10.25" Android Auto Dynamic Material Now-Playing Artwork Specs
        val morningArt = com.geist.commandcenter.data.AndroidAutoDynamicArtworkEngine.resolveCarArtworkSpec(7, isClockedIn = false)
        assertEquals(com.geist.commandcenter.data.CarArtworkGlyph.SUNRISE, morningArt.glyph)
        val clockedInArt = com.geist.commandcenter.data.AndroidAutoDynamicArtworkEngine.resolveCarArtworkSpec(8, isClockedIn = true)
        assertEquals(com.geist.commandcenter.data.CarArtworkGlyph.CLINIC_PIN, clockedInArt.glyph)
        val eveningArt = com.geist.commandcenter.data.AndroidAutoDynamicArtworkEngine.resolveCarArtworkSpec(20, isClockedIn = false)
        assertEquals(com.geist.commandcenter.data.CarArtworkGlyph.CRESCENT_MOON, eveningArt.glyph)
    }

    @Test
    fun version92Wave17MultiPhotoMemoriesBlueCardsAndTwelveSecBriefingWork() {
        // 1. Multi-photo gallery codec (1..3 photo cap per Journal entry or PS5 game)
        val journalKey = com.geist.commandcenter.data.Wave17PhotoKeys.journalEntryKey("2027-01-02", "Evening")
        assertEquals("2027-01-02:evening", journalKey)

        var galleryJson: String? = null
        galleryJson = com.geist.commandcenter.data.MultiPhotoGalleryCodec.addPhoto(galleryJson, journalKey, "data:image/jpeg;base64,P1==")
        galleryJson = com.geist.commandcenter.data.MultiPhotoGalleryCodec.addPhoto(galleryJson, journalKey, "data:image/jpeg;base64,P2==")
        galleryJson = com.geist.commandcenter.data.MultiPhotoGalleryCodec.addPhoto(galleryJson, journalKey, "data:image/jpeg;base64,P3==")
        galleryJson = com.geist.commandcenter.data.MultiPhotoGalleryCodec.addPhoto(galleryJson, journalKey, "data:image/jpeg;base64,P4==")
        val stored = com.geist.commandcenter.data.MultiPhotoGalleryCodec.photosForKey(galleryJson, journalKey)
        assertEquals(3, stored.size)
        assertEquals("data:image/jpeg;base64,P2==", stored[0])
        assertEquals("data:image/jpeg;base64,P4==", stored[2])

        val afterRemove = com.geist.commandcenter.data.MultiPhotoGalleryCodec.removePhotoAt(galleryJson, journalKey, 1)
        val remaining = com.geist.commandcenter.data.MultiPhotoGalleryCodec.photosForKey(afterRemove, journalKey)
        assertEquals(listOf("data:image/jpeg;base64,P2==", "data:image/jpeg;base64,P4=="), remaining)

        // 2. Blue-Card keys & Family Co-Captain 2-way sync keys
        assertEquals(
            "youth:aubree:first-aid",
            com.geist.commandcenter.data.Wave17PhotoKeys.youthBlueCardKey("Aubree", "First-Aid"),
        )
        assertEquals(
            "counselor:scout-prog-42",
            com.geist.commandcenter.data.Wave17PhotoKeys.counselorBlueCardKey("scout-prog-42"),
        )
        assertTrue(
            com.geist.commandcenter.data.Wave17PhotoKeys.SETTINGS_KEY_BLUE_CARD_PHOTOS in
                com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS
        )
        assertTrue(
            com.geist.commandcenter.data.Wave17PhotoKeys.SETTINGS_KEY_SHARED_LIST_PHOTOS in
                com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS
        )
        assertTrue(
            com.geist.commandcenter.data.Wave17PhotoKeys.SETTINGS_KEY_PS5_PHOTO_MODE in
                com.geist.commandcenter.data.CoCaptainTwoWaySyncEngine.SAFE_SHARED_SETTING_KEYS
        )

        // 3. Crisp ~12-second (<= 35 words) natural Android Auto morning readout
        val clinics = listOf(
            com.geist.commandcenter.data.ClinicEntity(
                id = "annville",
                name = "Annville",
                address = "Annville, PA",
                oneWayMiles = 45.5,
                estDriveMinutes = 56,
                routeNote = "US-422 W",
            )
        )
        val shifts = listOf(
            com.geist.commandcenter.data.ShiftEntity(
                id = "s-1",
                dateIso = "2027-01-02",
                clinicId = "annville",
                startTime = "08:00",
                endTime = "16:30",
                leaveBy = "06:49",
                bufferMinutes = 15,
                vehicleId = "kia-2023",
                roundTripMiles = 91.0,
                mileageApplied = true,
                notes = "",
            )
        )
        val events = listOf(
            com.geist.commandcenter.data.CouncilEventEntity(
                id = "user-ev-1",
                title = "Frontier District Roundtable",
                dateIso = "2027-01-02",
                time = "19:00",
                district = "Frontier District",
                location = "Hawk Mountain Council",
                roleTag = "Counselor",
                notes = "",
            )
        )
        val readout = com.geist.commandcenter.data.CrispMorningCarBriefingEngine.buildTwelveSecondReadout(
            todayIso = "2027-01-02",
            hour24 = 6,
            clinics = clinics,
            shifts = shifts,
            timeEntries = emptyList(),
            councilEvents = events,
        )
        assertTrue(readout.startsWith("Good morning."))
        assertTrue(readout.contains("Annville"))
        assertTrue(readout.contains("Frontier District Roundtable"))
        val wordCount = readout.split(Regex("\\s+")).count { it.isNotBlank() }
        assertTrue("Expected crisp <= 35 word readout, got $wordCount: $readout", wordCount <= 35)
    }
}











