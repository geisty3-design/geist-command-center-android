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
    fun commuteLeaveByAndRoundTripMathAreAccurate() {
        assertEquals(16.4, CommuteMath.roundTripMiles(8.2), 0.01)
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
        assertTrue(AppUpdater.isRemoteVersionNewer("1.5.0", "1.4.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.4.0", "1.3.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.2.0", "1.1.0"))
        assertTrue(AppUpdater.isRemoteVersionNewer("1.1.1", "v1.1.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("1.5.0", "1.5.0"))
        assertFalse(AppUpdater.isRemoteVersionNewer("1.0.9", "1.1.0"))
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
}
