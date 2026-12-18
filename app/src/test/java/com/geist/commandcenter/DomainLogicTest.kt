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
        // Exeter: 8.2 mi one-way -> Car gets 16.4 mi RT, Reimbursable takes 6.9 off -> 9.5 mi * $0.76 = $7.22
        val exeterRt = CommuteMath.roundTripMiles(8.2)
        assertEquals(16.4, exeterRt, 0.01)
        assertEquals(9.5, CommuteMath.reimbursableMiles(exeterRt, 6.9), 0.01)
        assertEquals(7.22, CommuteMath.reimbursementDollars(exeterRt, 6.9, 0.76), 0.01)
        assertEquals("$7.22", CommuteMath.formatUsd(7.22))

        // Short trip under 6.9 RT floors reimbursable at 0.0 mi while car still gets actual RT miles
        assertEquals(0.0, CommuteMath.reimbursableMiles(5.0, 6.9), 0.01)
        assertEquals(0.0, CommuteMath.reimbursementDollars(5.0, 6.9, 0.76), 0.01)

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
        assertTrue(AppUpdater.isRemoteVersionNewer("1.9.1", "1.9.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.9.0", "1.8.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.8.0", "1.7.2"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.7.2", "1.7.1"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.7.1", "1.7.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.7.0", "1.6.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("1.9.1", "1.9.1"))
        assertFalse(AppUpdater.isRemoteVersionNewer("1.0.9", "1.1.0"))
        assertEquals("Geisty3@gmail.com", com.geist.commandcenter.ui.GeistViewModel.DEFAULT_GOOGLE_ACCOUNT_EMAIL)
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
}
