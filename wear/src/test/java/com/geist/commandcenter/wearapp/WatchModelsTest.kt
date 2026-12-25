package com.geist.commandcenter.wearapp

import com.geist.commandcenter.wearapp.model.WatchChecklistItem
import com.geist.commandcenter.wearapp.model.WatchFormatters
import com.geist.commandcenter.wearapp.model.WatchSidelineState
import com.geist.commandcenter.wearapp.model.WatchSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WatchModelsTest {

    @Test
    fun watchTimerAndWeeklyHoursComputeNetWorkedAndBreaksAccurately() {
        val snap = WatchSnapshot(
            isClockedIn = true,
            isOnBreak = false,
            activeEntryId = "entry-123",
            activeClinicId = "lancaster",
            activeClinicName = "Lancaster",
            clockInTime24 = "07:45",
            clockInEpochMs = 1_000_000L,
            accumulatedBreakMinutes = 30,
            todayCompletedSeconds = 3600L,
            weekCompletedSeconds = 72_000L,
            nextShiftClinicName = "Lancaster",
            nextShiftLeaveBy12h = "6:42 AM",
            currentStreak = 12,
            morningDoneToday = true,
            checklist = listOf(
                WatchChecklistItem("item-1", "aubree", "Star Scout Board Review", false),
            ),
        )

        // Net worked: 2 hours elapsed (7,200s) minus 30m break (1,800s) = 5,400s (1h 30m)
        val nowMs = 1_000_000L + 7_200_000L
        val net = snap.activeNetSeconds(nowMs)
        assertEquals(5_400L, net)
        assertEquals("01:30:00", WatchFormatters.formatHhMmSs(net))
        assertEquals("1h 30m", WatchFormatters.formatShortHm(net))
        assertEquals("1h30m", WatchFormatters.formatCompactHm(net))
        assertEquals(9_000L, snap.todayTotalSeconds(nowMs))
        assertEquals(21.5f, snap.weekTotalHours(nowMs), 0.01f)
    }

    @Test
    fun weeklyGuardrailsMatchScoutingAmericaSchedule() {
        // Wednesday must block Merit Badges for Frontier District Roundtable
        val wed = WatchSnapshot.computeGuardrailForToday(LocalDate.of(2026, 12, 16))
        assertFalse(wed.first)
        assertEquals("Roundtable", wed.second)

        // Thursday locked for Scouts Night
        val thu = WatchSnapshot.computeGuardrailForToday(LocalDate.of(2026, 12, 17))
        assertFalse(thu.first)
        assertEquals("Scouts Night", thu.second)

        // Friday locked as Rest Day
        val fri = WatchSnapshot.computeGuardrailForToday(LocalDate.of(2026, 12, 18))
        assertFalse(fri.first)
        assertEquals("Rest Day", fri.second)

        // Saturday must open Merit Badges
        val sat = WatchSnapshot.computeGuardrailForToday(LocalDate.of(2026, 12, 19))
        assertTrue(sat.first)
        assertEquals("MB Open", sat.second)
    }

    @Test
    fun sidelineStateAndClinicReimbursementDefaultsMatchFiveOfficeRule() {
        val sideline = WatchSidelineState(
            sportMode = "bicyfl",
            quarterIdx = 3,
            down = 2,
            homeScore = 21,
            awayScore = 14,
        )
        assertEquals("Q4", sideline.quarterLabel())
        assertEquals("2nd", sideline.downLabel())

        val clinics = WatchSnapshot.defaultClinics().associateBy { it.id }
        assertFalse(clinics.getValue("exeter").reimbursable)
        assertFalse(clinics.getValue("wyomissing").reimbursable)
        assertFalse(clinics.getValue("pottstown").reimbursable)
        assertFalse(clinics.getValue("douglassville").reimbursable)
        assertFalse(clinics.getValue("west-lawn").reimbursable)
        assertTrue(clinics.getValue("lancaster").reimbursable)
        assertTrue(clinics.getValue("kutztown").reimbursable)
    }

    @Test
    fun watchOtaUpdaterVersionComparisonGitHubAssetExtractionAndPhoneLanRelayWork() {
        // 1. Semantic version comparison
        assertTrue(com.geist.commandcenter.wearapp.ota.WatchOtaUpdater.isRemoteVersionNewer("4.3.1", "4.3.0"))
        assertTrue(com.geist.commandcenter.wearapp.ota.WatchOtaUpdater.isRemoteVersionNewer("v4.4.0", "4.3.0"))
        assertFalse(com.geist.commandcenter.wearapp.ota.WatchOtaUpdater.isRemoteVersionNewer("4.3.0", "4.3.0"))
        assertFalse(com.geist.commandcenter.wearapp.ota.WatchOtaUpdater.isRemoteVersionNewer("4.2.0", "4.3.0"))

        // 2. GitHub Releases JSON Watch APK asset extraction (must pick Watch APK, not Phone APK!)
        val sampleReleaseJson = """
            {
              "tag_name": "v4.4.0",
              "assets": [
                {
                  "name": "GeistCommandCenter.apk",
                  "browser_download_url": "https://github.com/geisty3-design/geist-command-center-android/releases/download/v4.4.0/GeistCommandCenter.apk"
                },
                {
                  "name": "Watch-GeistCommandCenter-PixelWatch4.apk",
                  "browser_download_url": "https://github.com/geisty3-design/geist-command-center-android/releases/download/v4.4.0/Watch-GeistCommandCenter-PixelWatch4.apk"
                }
              ]
            }
        """.trimIndent()
        val (ver, url) = com.geist.commandcenter.wearapp.ota.WatchOtaUpdater.extractWatchApkUrlFromReleaseJson(sampleReleaseJson)
        assertEquals("4.4.0", ver)
        assertTrue(url.endsWith("Watch-GeistCommandCenter-PixelWatch4.apk"))

        // 3. Phone Wi-Fi LAN Relay metadata parser
        val relay = com.geist.commandcenter.wearapp.ota.WatchOtaUpdater.parsePhoneRelayMetaJson(
            metaJson = """{"staged":true,"version":"4.4.0","sizeBytes":8450000}""",
            phoneIp = "192.168.1.42",
        )
        assertTrue(relay != null)
        assertEquals("4.4.0", relay!!.first)
        assertEquals("http://192.168.1.42:19508/geist/watch-latest.apk", relay.second)

        val unstaged = com.geist.commandcenter.wearapp.ota.WatchOtaUpdater.parsePhoneRelayMetaJson(
            metaJson = """{"staged":false,"version":"4.4.0","sizeBytes":0}""",
            phoneIp = "192.168.1.42",
        )
        assertEquals(null, unstaged)
    }
}

